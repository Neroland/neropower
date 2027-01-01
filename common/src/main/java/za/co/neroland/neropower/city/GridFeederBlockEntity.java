package za.co.neroland.neropower.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerolandcore.energy.NeroEnergyStorage;
import za.co.neroland.nerolandcore.platform.EnergyLookup;
import za.co.neroland.nerolandcore.sideconfig.Channel;
import za.co.neroland.nerolandcore.sideconfig.RelativeFace;
import za.co.neroland.nerolandcore.sideconfig.SideConfig;
import za.co.neroland.nerolandcore.sideconfig.SideMode;
import za.co.neroland.nerolandcore.sideconfig.SidePreset;
import za.co.neroland.nerotech.machine.MachineStatus;
import za.co.neroland.nerotech.machine.NeroTechMachineBlock;

import za.co.neroland.neropower.data.SaveKeys;
import za.co.neroland.neropower.grid.GridReadout;
import za.co.neroland.neropower.machine.NeroPowerMachineBlock.VisualStatus;
import za.co.neroland.neropower.registry.content.CityContent;

/**
 * One district's way out of a Substation. Its back is on the substation's body, a cable or a machine goes on its front.
 * It stores nothing: what is taken at the front comes straight out of the substation, up to a limit a tick.
 */
public class GridFeederBlockEntity extends CityBlockEntity implements GridSource {

    public static final int ACTION_SWITCH = 1;
    public static final int ACTION_PRIORITY = 2;
    public static final int ACTION_NAME = 3;

    @Nullable
    private SubstationBlockEntity substation;
    private boolean on = true;
    private boolean cut;
    private DistrictPriority priority = DistrictPriority.NORMAL;
    private int preset;
    private String name = "";
    private long demand;
    private long flow;

    private long budgetTick = -1L;
    private long usedThisTick;
    private long servedThisSecond;
    private boolean starved;
    private GridView.Line shown = GridView.Line.NONE;
    private int shownStage;
    private boolean shownJoined;

    private final NeroEnergyStorage front = new NeroEnergyStorage() {
        @Override
        public long getAmount() {
            return available();
        }

        @Override
        public long getCapacity() {
            return CityConfig.feederMaxRate();
        }

        @Override
        public long insert(long maxAmount, boolean simulate) {
            return 0L;
        }

        @Override
        public long extract(long maxAmount, boolean simulate) {
            return take(maxAmount, simulate);
        }

        @Override
        public boolean canReceive() {
            return false;
        }
    };

    public GridFeederBlockEntity(BlockPos pos, BlockState state) {
        super(CityContent.GRID_FEEDER_BE.get(), pos, state, 0, 0, SidePreset.ALL_DISABLED);
        this.preset = Math.floorMod(pos.hashCode(), DistrictNames.count());
    }

    @Override
    protected void adjustFaces(SideConfig config) {
        config.setMode(Channel.ENERGY, RelativeFace.FRONT, SideMode.OUTPUT);
    }

    @Override
    public NeroEnergyStorage getEnergy() {
        return this.front;
    }

    void attach(SubstationBlockEntity to) {
        this.substation = to;
    }

    @Nullable
    @Override
    public SubstationBlockEntity gridSubstation() {
        SubstationBlockEntity to = this.substation;
        return to != null && to.formed() && to.feeders().contains(this) ? to : null;
    }

    @Override
    public GridFeederBlockEntity gridFeeder() {
        return this;
    }

    public boolean live() {
        return this.on && !this.cut && !isRemoved() && gridSubstation() != null;
    }

    public boolean switchedOn() {
        return this.on;
    }

    public boolean cut() {
        return this.cut;
    }

    public DistrictPriority priority() {
        return this.priority;
    }

    public GridView.Line line() {
        return new GridView.Line(true, this.on, this.cut, this.priority, this.preset, this.name, this.demand, this.flow);
    }

    /** The client's copy of {@link #line()}. */
    public GridView.Line shownLine() {
        return this.shown;
    }

    public GridStage shownStage() {
        return GridStage.byId(this.shownStage);
    }

    public boolean shownJoined() {
        return this.shownJoined;
    }

    void setCut(boolean value) {
        if (value != this.cut) {
            this.cut = value;
            setChanged();
        }
    }

    /** Set a district's name and priority at once. */
    public void describe(String written, DistrictPriority to) {
        rename(written);
        this.priority = to;
        setChanged();
    }

    void rename(String written) {
        this.name = DistrictNames.clean(written);
        setChanged();
        refreshView();
    }

    /** What stands in front of the feeder, if it is loaded. */
    @Nullable
    BlockEntity ahead(ServerLevel level) {
        BlockPos at = this.worldPosition.relative(getBlockState().getValue(NeroTechMachineBlock.FACING));
        return level.hasChunkAt(at) ? level.getBlockEntity(at) : null;
    }

    private long allowance() {
        if (this.level == null) {
            return 0L;
        }
        long now = this.level.getGameTime();
        if (now != this.budgetTick) {
            this.budgetTick = now;
            this.usedThisTick = 0L;
        }
        return CityConfig.feederMaxRate() - this.usedThisTick;
    }

    private long available() {
        SubstationBlockEntity from = gridSubstation();
        return !live() || from == null ? 0L : from.draw(this.priority, allowance(), true);
    }

    /** Take power for this district: what a cable pulls at the front, or what a linked block uses. */
    long take(long amount, boolean simulate) {
        SubstationBlockEntity from = gridSubstation();
        if (amount <= 0L || !live() || from == null) {
            return 0L;
        }
        long moved = from.draw(this.priority, Math.min(amount, allowance()), simulate);
        if (moved <= 0L) {
            this.starved = true;
        }
        if (!simulate && moved > 0L) {
            this.usedThisTick += moved;
            this.servedThisSecond += moved;
        }
        return moved;
    }

    /** Once a second, by the substation: how much this district wants, in NE a tick. */
    long measure() {
        long served = this.servedThisSecond / SECOND;
        this.servedThisSecond = 0L;
        this.flow = served;
        if (live()) {
            // A district that was given less than it asked for wants at least what it wanted before.
            long wanted = this.starved ? Math.max(this.demand, served) : served;
            long step = Math.round((wanted - this.demand) / 4.0);
            this.demand = Math.abs(wanted - this.demand) < 4 ? wanted : this.demand + step;
        }
        this.starved = false;
        return this.demand;
    }

    @Override
    protected void tickFast(ServerLevel level, BlockPos pos, BlockState state) {
        boolean live = live();
        setActive(live);
        if (!live) {
            return;
        }
        Direction out = state.getValue(NeroTechMachineBlock.FACING);
        BlockPos at = pos.relative(out);
        NeroEnergyStorage sink = level.hasChunkAt(at)
                ? EnergyLookup.INSTANCE.find(level, at, out.getOpposite()) : null;
        if (sink != null && sink.canReceive()) {
            long wanted = sink.insert(CityConfig.feederMaxRate(), true);
            long offer = take(wanted, true);
            if (offer < wanted) {
                this.starved = true;
            }
            if (offer > 0L) {
                take(sink.insert(offer, false), false);
            }
        }
    }

    @Override
    protected void tickSecond(ServerLevel level, BlockPos pos, BlockState state) {
        if (gridSubstation() == null) {
            setReadout(GridReadout.STALL, MachineStatus.BLOCKED);
        } else if (this.cut) {
            setReadout(GridReadout.TRIP, MachineStatus.BLOCKED);
        } else if (!this.on) {
            setReadout(GridReadout.REST, MachineStatus.IDLE);
        } else {
            setReadout(this.flow > 0L ? GridReadout.WORK : GridReadout.REST, MachineStatus.IDLE);
        }
        GridFeederBlock.applyStatus(level, pos, gridSubstation() == null || !this.on ? VisualStatus.IDLE
                : this.cut ? VisualStatus.TRIPPED
                : gridStage() != GridStage.NORMAL ? VisualStatus.STARVED : VisualStatus.WORKING);
        level.updateNeighbourForOutputSignal(pos, state.getBlock());
    }

    /** 15 while the district has power, 0 while it has none. */
    @Override
    public int comparatorSignal() {
        return live() ? 15 : 0;
    }

    @Override
    public boolean press(ServerLevel level, ServerPlayer player, int action, int value) {
        switch (action) {
            case ACTION_SWITCH -> this.on = !this.on;
            case ACTION_PRIORITY -> this.priority = this.priority.next();
            case ACTION_NAME -> {
                this.name = "";
                this.preset = Math.floorMod(value, DistrictNames.count());
            }
            default -> {
                return false;
            }
        }
        setChanged();
        return true;
    }

    @Override
    protected void writeView(CompoundTag tag) {
        GridView.Line[] lines = new GridView.Line[] {line()};
        GridStage stage = gridStage();
        new GridView(gridSubstation() != null, stage == null ? GridStage.NORMAL : stage, 0, 0, 0, 0, 0, lines).write(tag);
    }

    @Override
    protected void readView(ValueInput input) {
        GridView view = GridView.read(input);
        this.shown = view.districts()[0];
        this.shownStage = view.stage().ordinal();
        this.shownJoined = view.formed();
    }

    @Override
    protected void saveCity(SaveKeys.Writer out) {
        out.putBoolean("DistrictOn", this.on);
        out.putBoolean("DistrictCut", this.cut);
        out.putInt("DistrictPriority", this.priority.ordinal());
        out.putInt("DistrictPreset", this.preset);
        out.putString("DistrictName", this.name);
        out.putLong("DistrictDemand", this.demand);
    }

    @Override
    protected void loadCity(SaveKeys.Reader in) {
        this.on = in.getBoolean("DistrictOn", true);
        this.cut = in.getBoolean("DistrictCut", false);
        this.priority = DistrictPriority.byId(in.getInt("DistrictPriority", DistrictPriority.NORMAL.ordinal()));
        this.preset = Math.floorMod(in.getInt("DistrictPreset", this.preset), DistrictNames.count());
        this.name = DistrictNames.clean(in.getString("DistrictName", ""));
        this.demand = Math.max(0L, in.getLong("DistrictDemand", 0L));
    }
}
