package za.co.neroland.neropower.city;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;

import za.co.neroland.nerotech.machine.MachineStatus;
import za.co.neroland.nerotech.machine.NeroTechMachineBlockEntity;

import za.co.neroland.neropower.data.SaveKeys;
import za.co.neroland.neropower.grid.GridReadout;
import za.co.neroland.neropower.machine.NeroPowerMachineBlock;
import za.co.neroland.neropower.machine.NeroPowerMachineBlock.VisualStatus;
import za.co.neroland.neropower.progression.MilestoneGates;
import za.co.neroland.neropower.registry.content.CityContent;

/**
 * The Field Booster: while its district has power, the working machines around it run faster for much more
 * energy (NeroTech's {@code lendBoost}, which lapses by itself).
 *
 * <p>Like the Backup Starter it takes only machines that a player who may use them picked with it, so it can
 * neither speed up nor drain a neighbour's.
 */
public class FieldBoosterBlockEntity extends LinkedCityBlockEntity {

    public static final int ACTION_FIND = 1;
    public static final int ACTION_SWITCH = 2;
    private static final int MOST_SAVED = 256;
    /** Ten boosted machines are worth a milestone. */
    private static final int MILESTONE = 10;

    private List<BlockPos> machines = List.of();
    private boolean on = true;
    private int boosted;
    private boolean joined;
    private boolean powered;

    public FieldBoosterBlockEntity(BlockPos pos, BlockState state) {
        super(CityContent.FIELD_BOOSTER_BE.get(), pos, state);
    }

    @Override
    public boolean needsFeeder() {
        return true;
    }

    public boolean switchedOn() {
        return this.on;
    }

    public int boostedMachines() {
        return this.boosted;
    }

    public int pickedMachines() {
        return this.machines.size();
    }

    public boolean joined() {
        return this.joined;
    }

    public boolean powered() {
        return this.powered;
    }

    private static boolean machine(BlockEntity be) {
        return be instanceof NeroTechMachineBlockEntity machine && machine.shedable();
    }

    private void find(ServerLevel level, ServerPlayer player) {
        this.machines = MachineScan.find(level, player, this.worldPosition, CityConfig.boosterRadius(),
                CityConfig.boosterMachines(), FieldBoosterBlockEntity::machine);
        setChanged();
    }

    @Override
    public void addMachine(BlockPos at) {
        this.machines = MachineScan.with(this.machines, at, CityConfig.boosterMachines());
        setChanged();
    }

    @Override
    protected void linkedBy(ServerLevel level, ServerPlayer player) {
        find(level, player);
    }

    @Override
    public boolean press(ServerLevel level, ServerPlayer player, int action, int value) {
        if (action == ACTION_FIND) {
            find(level, player);
            return true;
        }
        if (action == ACTION_SWITCH) {
            this.on = !this.on;
            return true;
        }
        return false;
    }

    @Override
    protected void tickSecond(ServerLevel level, BlockPos pos, BlockState state) {
        GridFeederBlockEntity feeder = feeder(level);
        this.joined = feeder != null && feeder.gridSubstation() != null;
        long upkeep = (long) CityConfig.boosterUpkeep() * SECOND;
        this.powered = this.on && feeder != null && feeder.live() && feeder.take(upkeep, true) >= upkeep;
        this.boosted = 0;
        if (this.powered) {
            feeder.take(upkeep, false);
            long until = level.getGameTime() + SECOND + 1;
            int most = CityConfig.boosterMachines();
            for (BlockPos at : this.machines) {
                if (this.boosted < most && level.hasChunkAt(at) && machine(level.getBlockEntity(at))) {
                    ((NeroTechMachineBlockEntity) level.getBlockEntity(at)).lendBoost(until,
                            CityConfig.boosterSpeed(), CityConfig.boosterEnergy());
                    this.boosted++;
                }
            }
            if (this.boosted >= MILESTONE && feeder.gridSubstation() != null
                    && feeder.gridSubstation().gridOwner().id() != null) {
                MilestoneGates.record(level, feeder.gridSubstation().gridOwner().id(), MilestoneGates.FIELD_BOOSTED);
            }
        }
        boolean works = this.boosted > 0;
        setActive(works);
        setReadout(works ? GridReadout.WORK : this.on && !this.powered ? GridReadout.STALL : GridReadout.REST,
                this.on && !this.powered ? MachineStatus.BLOCKED : MachineStatus.IDLE);
        NeroPowerMachineBlock.applyStatus(level, pos, works ? VisualStatus.WORKING
                : this.on && this.joined && !this.powered ? VisualStatus.STARVED : VisualStatus.IDLE);
        level.updateNeighbourForOutputSignal(pos, state.getBlock());
    }

    /** One for each machine it speeds up, up to 15. */
    @Override
    public int comparatorSignal() {
        return Math.min(15, this.boosted);
    }

    @Override
    protected void writeView(CompoundTag tag) {
        tag.putBoolean("On", this.on);
        tag.putBoolean("Joined", this.joined);
        tag.putBoolean("Powered", this.powered);
        tag.putInt("Boosted", this.boosted);
        tag.putInt("Picked", this.machines.size());
    }

    private int shownPicked;

    /** The client's copy of {@link #pickedMachines()}. */
    public int shownPicked() {
        return this.shownPicked;
    }

    @Override
    protected void readView(ValueInput input) {
        this.on = input.getBooleanOr("On", true);
        this.joined = input.getBooleanOr("Joined", false);
        this.powered = input.getBooleanOr("Powered", false);
        this.boosted = input.getIntOr("Boosted", 0);
        this.shownPicked = input.getIntOr("Picked", 0);
    }

    @Override
    protected void saveCity(SaveKeys.Writer out) {
        super.saveCity(out);
        out.putBoolean("BoostOn", this.on);
        MachineScan.save(out, this.machines);
    }

    @Override
    protected void loadCity(SaveKeys.Reader in) {
        super.loadCity(in);
        this.on = in.getBoolean("BoostOn", true);
        this.machines = MachineScan.load(in, MOST_SAVED);
    }
}
