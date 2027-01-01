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
 * The Backup Starter: holds its generators while the grid it is linked to is fine, lets them run from the
 * first warning on, and stops them again once the reserve is back at the stop level.
 *
 * <p>Its generators are found only when a player asks for it, and only where that player may use them; their
 * places are saved, never the player. A hold lapses by itself, so a starter that is unlinked, broken or not
 * loaded leaves its generators running.
 */
public class BackupStarterBlockEntity extends LinkedCityBlockEntity {

    public static final int ACTION_FIND = 1;
    public static final int ACTION_STOP_LEVEL = 2;
    public static final int MAX_GENERATORS = 8;
    public static final int LEAST_STOP = 50;
    /** A hold is asked for once a second and lasts two. */
    private static final int HOLD_TICKS = 2 * SECOND;

    private List<BlockPos> generators = List.of();
    private int stopAt = 80;
    private boolean running;
    private int present;
    private boolean joined;

    public BackupStarterBlockEntity(BlockPos pos, BlockState state) {
        super(CityContent.BACKUP_STARTER_BE.get(), pos, state);
    }

    public int stopAt() {
        return this.stopAt;
    }

    public boolean running() {
        return this.running;
    }

    public int present() {
        return this.present;
    }

    public boolean joined() {
        return this.joined;
    }

    private static boolean generator(BlockEntity be) {
        return be instanceof NeroTechMachineBlockEntity && be.getBlockState().is(CityTags.BACKUP_GENERATORS);
    }

    private void find(ServerLevel level, ServerPlayer player) {
        this.generators = MachineScan.find(level, player, this.worldPosition, CityConfig.starterRadius(),
                MAX_GENERATORS, BackupStarterBlockEntity::generator);
        this.present = this.generators.size();
        setChanged();
    }

    @Override
    public void addMachine(BlockPos at) {
        this.generators = MachineScan.with(this.generators, at, MAX_GENERATORS);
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
        if (action == ACTION_STOP_LEVEL) {
            this.stopAt = this.stopAt >= 100 ? LEAST_STOP : this.stopAt + 10;
            return true;
        }
        return false;
    }

    @Override
    protected void tickSecond(ServerLevel level, BlockPos pos, BlockState state) {
        GridSource source = source(level);
        SubstationBlockEntity substation = source == null ? null : source.gridSubstation();
        this.joined = substation != null;
        boolean before = this.running;
        if (substation == null) {
            this.running = true;
        } else if (substation.stage() != GridStage.NORMAL) {
            this.running = true;
        } else if (this.running) {
            GridView grid = substation.shown();
            this.running = grid.formed() && grid.reserve() * 100L < grid.capacity() * this.stopAt;
        }
        int found = 0;
        for (BlockPos at : this.generators) {
            if (level.hasChunkAt(at) && level.getBlockEntity(at) instanceof NeroTechMachineBlockEntity machine
                    && generator(machine)) {
                found++;
                if (!this.running) {
                    machine.holdUntil(level.getGameTime() + HOLD_TICKS);
                }
            }
        }
        this.present = found;
        if (this.running != before) {
            setChanged();
            if (this.running && substation != null && found > 0 && substation.gridOwner().id() != null) {
                MilestoneGates.record(level, substation.gridOwner().id(), MilestoneGates.BACKUP_STARTED);
            }
        }
        boolean works = this.joined && found > 0;
        setActive(works && this.running);
        setReadout(!works ? GridReadout.STALL : this.running ? GridReadout.HOT : GridReadout.REST,
                works ? MachineStatus.IDLE : MachineStatus.BLOCKED);
        NeroPowerMachineBlock.applyStatus(level, pos, !works ? VisualStatus.IDLE
                : this.running ? VisualStatus.STARVED : VisualStatus.WORKING);
        level.updateNeighbourForOutputSignal(pos, state.getBlock());
    }

    /** 15 while the generators run for the grid. */
    @Override
    public int comparatorSignal() {
        return this.joined && this.running ? 15 : 0;
    }

    @Override
    protected void writeView(CompoundTag tag) {
        tag.putInt("StopAt", this.stopAt);
        tag.putInt("Found", this.present);
        tag.putBoolean("Running", this.running);
        tag.putBoolean("Joined", this.joined);
    }

    @Override
    protected void readView(ValueInput input) {
        this.stopAt = input.getIntOr("StopAt", 80);
        this.present = input.getIntOr("Found", 0);
        this.running = input.getBooleanOr("Running", false);
        this.joined = input.getBooleanOr("Joined", false);
    }

    @Override
    protected void saveCity(SaveKeys.Writer out) {
        super.saveCity(out);
        out.putInt("StopAt", this.stopAt);
        out.putBoolean("Running", this.running);
        MachineScan.save(out, this.generators);
    }

    @Override
    protected void loadCity(SaveKeys.Reader in) {
        super.loadCity(in);
        this.stopAt = Math.max(LEAST_STOP, Math.min(100, in.getInt("StopAt", 80)));
        this.running = in.getBoolean("Running", false);
        this.generators = MachineScan.load(in, MAX_GENERATORS);
    }
}
