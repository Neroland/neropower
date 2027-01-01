package za.co.neroland.neropower.city;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
import za.co.neroland.nerolandcore.sideconfig.SidePreset;
import za.co.neroland.nerotech.machine.MachineStatus;
import za.co.neroland.nerotech.machine.NeroTechMachineBlock;

import za.co.neroland.neropower.data.SaveKeys;
import za.co.neroland.neropower.grid.CircuitBreakerBlockEntity;
import za.co.neroland.neropower.grid.GridReadout;
import za.co.neroland.neropower.machine.NeroPowerMachineBlock.VisualStatus;
import za.co.neroland.neropower.multiblock.Bounds;
import za.co.neroland.neropower.multiblock.Cell;
import za.co.neroland.neropower.multiblock.LevelProbe;
import za.co.neroland.neropower.multiblock.MultiblockHost;
import za.co.neroland.neropower.multiblock.MultiblockIndex;
import za.co.neroland.neropower.multiblock.ShapeResult;
import za.co.neroland.neropower.multiblock.SubstationShape;
import za.co.neroland.neropower.progression.MilestoneGates;
import za.co.neroland.neropower.registry.content.CityContent;
import za.co.neroland.neropower.storage.BankControllerBlockEntity;
import za.co.neroland.neropower.storage.PoolMember;
import za.co.neroland.neropower.storage.StorageEnergy;

/**
 * The heart of a grid: takes power in through any of its blocks, keeps the stores that touch it between forty and sixty
 * percent of its own buffer's way, and hands power to up to eight {@linkplain GridFeederBlockEntity feeders}. Once a
 * second it adds up what it has and what its districts want and lets {@link GridLadder} decide who stays on.
 *
 * <p>What comes in is measured as what went out plus what the reserve gained, so it does not matter which side of a
 * battery a generator stands on.
 */
public class SubstationBlockEntity extends CityBlockEntity implements MultiblockHost, GridSource {

    public static final int ACTION_RESET_BREAKERS = 1;
    public static final int ACTION_TOGGLE = 2;
    public static final int ACTION_PRIORITY = 3;

    private final CityOwner owner = new CityOwner("LinkOwner");
    private final GridLadder ladder = new GridLadder();
    private boolean recheckDue = true;
    private boolean formed;
    @Nullable
    private Bounds bounds;
    private List<GridFeederBlockEntity> feeders = List.of();
    /** Stores touching the body, by place, with the side of theirs that touches it. */
    private Map<BlockPos, Direction> stores = Map.of();
    private long reserve;
    private long reserveCap;
    private long lastReserve = -1L;
    private int lastStores;
    private long supply;
    private long demand;
    private long servedThisSecond;
    private GridView shown = GridView.NONE;

    public SubstationBlockEntity(BlockPos pos, BlockState state) {
        super(CityContent.SUBSTATION_BE.get(), pos, state, CityConfig.substationCapacity(),
                CityConfig.substationMaxIo(), SidePreset.ALL_INPUT);
    }

    // --- what other blocks ask ---

    public GridStage stage() {
        return this.ladder.stage();
    }

    public boolean formed() {
        return this.formed && !isRemoved();
    }

    public GridView shown() {
        return this.shown;
    }

    public List<GridFeederBlockEntity> feeders() {
        return this.feeders;
    }

    public CityOwner gridOwner() {
        return this.owner;
    }

    @Nullable
    @Override
    public SubstationBlockEntity gridSubstation() {
        return formed() ? this : null;
    }

    @Nullable
    @Override
    public GridFeederBlockEntity gridFeeder() {
        return null;
    }

    /** Give a feeder up to {@code amount} NE. The last of the buffer is kept for the more important districts. */
    long draw(DistrictPriority priority, long amount, boolean simulate) {
        if (!formed() || amount <= 0L) {
            return 0L;
        }
        long floor = this.energy.getCapacity() * priority.ordinal() / 20L;
        long moved = Math.min(Math.min(amount, this.energy.getAmount() - floor), Integer.MAX_VALUE);
        if (moved <= 0L) {
            return 0L;
        }
        if (!simulate) {
            this.energy.consume((int) moved);
            this.servedThisSecond += moved;
            setChanged();
        }
        return moved;
    }

    // --- the work ---

    @Override
    public void markStructureDirty() {
        this.recheckDue = true;
    }

    static Cell cellOf(BlockState state) {
        if (state.getBlock() instanceof SubstationTransformerBlock) {
            return Cell.SUBSTATION_TRANSFORMER;
        }
        return state.getBlock() instanceof SubstationBlock ? Cell.SUBSTATION : Cell.OTHER;
    }

    private void recheck(ServerLevel level, BlockPos pos, BlockState state) {
        if (!this.recheckDue || !MultiblockIndex.tryRevalidate(level.dimension(), level.getGameTime())) {
            return;
        }
        this.recheckDue = false;
        Direction back = state.getValue(NeroTechMachineBlock.FACING).getOpposite();
        ShapeResult result = SubstationShape.evaluate(new LevelProbe(level, SubstationBlockEntity::cellOf),
                pos.getX(), pos.getY(), pos.getZ(), back.getStepX(), back.getStepZ());
        this.formed = result.valid();
        if (this.formed) {
            this.bounds = result.bounds();
            MultiblockIndex.register(level.dimension(), pos.asLong(), this.bounds, this::markStructureDirty);
            scan(level, pos);
        } else {
            this.bounds = null;
            MultiblockIndex.unregister(level.dimension(), pos.asLong());
            this.feeders = List.of();
            this.stores = Map.of();
        }
    }

    @Override
    public void setRemoved() {
        if (this.level != null && !this.level.isClientSide()) {
            MultiblockIndex.unregister(this.level.dimension(), this.worldPosition.asLong());
        }
        super.setRemoved();
    }

    @Override
    protected void tickFast(ServerLevel level, BlockPos pos, BlockState state) {
        recheck(level, pos, state);
        setActive(this.formed);
        if (this.formed) {
            balance(level);
        }
    }

    /** Keep the buffer near its middle with what the stores hold. */
    private void balance(ServerLevel level) {
        long capacity = this.energy.getCapacity();
        long amount = this.energy.getAmount();
        boolean pull = amount < capacity * 2 / 5;
        if (this.stores.isEmpty() || !pull && amount <= capacity * 3 / 5) {
            return;
        }
        long budget = Math.min(Math.abs(capacity / 2 - amount), CityConfig.substationMaxIo());
        for (Map.Entry<BlockPos, Direction> store : this.stores.entrySet()) {
            if (budget <= 0L) {
                return;
            }
            NeroEnergyStorage target = storeAt(level, store.getKey(), store.getValue());
            if (target == null) {
                continue;
            }
            long moved;
            if (pull) {
                moved = target.canExtract() ? target.extract(budget, false) : 0L;
                this.energy.generate((int) moved);
            } else {
                moved = target.canReceive() ? target.insert(budget, false) : 0L;
                this.energy.consume((int) moved);
            }
            budget -= moved;
        }
    }

    @Nullable
    private static NeroEnergyStorage storeAt(ServerLevel level, BlockPos pos, Direction side) {
        return level.hasChunkAt(pos) ? EnergyLookup.INSTANCE.find(level, pos, side) : null;
    }

    /** Look at every block that touches the body: transformers are told whose they are, feeders and stores noted. */
    private void scan(ServerLevel level, BlockPos pos) {
        Bounds box = this.bounds;
        if (box == null) {
            return;
        }
        List<GridFeederBlockEntity> found = new ArrayList<>();
        Map<BlockPos, Direction> touching = new LinkedHashMap<>();
        Set<BlockPos> pooled = new HashSet<>();
        for (BlockPos cell : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(),
                box.maxZ())) {
            if (level.getBlockEntity(cell) instanceof SubstationTransformerBlockEntity transformer) {
                transformer.attach(this);
            }
            for (Direction side : Direction.values()) {
                BlockPos next = cell.relative(side);
                if (box.contains(next.getX(), next.getY(), next.getZ()) || !level.hasChunkAt(next)) {
                    continue;
                }
                BlockEntity be = level.getBlockEntity(next);
                if (be instanceof GridFeederBlockEntity feeder) {
                    if (feeder.getBlockState().getValue(NeroTechMachineBlock.FACING) == side) {
                        found.add(feeder);
                    }
                } else if (StorageEnergy.isStorage(be) && !(be instanceof CityBlockEntity)) {
                    touching.putIfAbsent(next, side.getOpposite());
                    if (be instanceof BankControllerBlockEntity bank) {
                        bank.pool().members().forEach(member -> pooled.add(member.poolPos()));
                    }
                }
            }
        }
        // A cell that belongs to a bank whose controller also touches the body is counted once, as part of the bank.
        touching.keySet().removeIf(at -> pooled.contains(at) && level.getBlockEntity(at) instanceof PoolMember);
        found.sort(Comparator.comparingLong(feeder -> feeder.getBlockPos().asLong()));
        List<GridFeederBlockEntity> used =
                List.copyOf(found.subList(0, Math.min(found.size(), GridLadder.MAX_DISTRICTS)));
        boolean changed = !used.equals(this.feeders);
        this.feeders = used;
        for (GridFeederBlockEntity feeder : used) {
            feeder.attach(this);
        }
        this.stores = touching;
        if (changed) {
            int mask = 0;
            for (int i = 0; i < used.size(); i++) {
                mask |= used.get(i).cut() ? 1 << i : 0;
            }
            this.ladder.restore(this.ladder.stage(), mask);
        }
    }

    @Override
    protected void tickSecond(ServerLevel level, BlockPos pos, BlockState state) {
        if (this.owner.checkErased(level.getServer())) {
            setChanged();
        }
        if (!this.formed) {
            this.recheckDue = true;
            this.lastReserve = -1L;
            this.shown = GridView.NONE;
            setReadout(GridReadout.STALL, MachineStatus.BLOCKED);
            light(level, pos);
            return;
        }
        scan(level, pos);
        long held = this.energy.getAmount();
        long room = this.energy.getCapacity();
        for (Map.Entry<BlockPos, Direction> store : this.stores.entrySet()) {
            NeroEnergyStorage at = storeAt(level, store.getKey(), store.getValue());
            if (at != null) {
                held += at.getAmount();
                room += at.getCapacity();
            }
        }
        if (this.lastReserve >= 0L && this.lastStores == this.stores.hashCode()) {
            long in = Math.max(0L, (this.servedThisSecond + held - this.lastReserve) / SECOND);
            this.supply += Math.round((in - this.supply) / 4.0);
            if (Math.abs(in - this.supply) < 4) {
                this.supply = in;
            }
        }
        this.lastReserve = held;
        this.lastStores = this.stores.hashCode();
        this.servedThisSecond = 0L;
        this.reserve = held;
        this.reserveCap = room;

        GridLadder.District[] districts = new GridLadder.District[GridLadder.MAX_DISTRICTS];
        java.util.Arrays.fill(districts, GridLadder.District.NONE);
        this.demand = 0L;
        for (int i = 0; i < this.feeders.size(); i++) {
            GridFeederBlockEntity feeder = this.feeders.get(i);
            long wanted = feeder.measure();
            districts[i] = new GridLadder.District(true, feeder.switchedOn(), feeder.priority(), wanted);
            this.demand += feeder.switchedOn() ? wanted : 0L;
        }
        GridStage before = this.ladder.stage();
        boolean changed = this.ladder.step(held, room, this.supply, districts, new GridLadder.Settings(
                CityConfig.blackouts(), CityConfig.warnSeconds(), CityConfig.shedSeconds()));
        for (int i = 0; i < this.feeders.size(); i++) {
            this.feeders.get(i).setCut(this.ladder.cut(i));
        }
        if (changed) {
            setChanged();
            GridStage now = this.ladder.stage();
            if (now != before) {
                GridAlerts.stageChanged(level, pos, this.owner.id(), before, now);
                level.updateNeighborsAt(pos, state.getBlock());
            }
        }
        if (this.owner.id() != null && !this.feeders.isEmpty() && this.demand > 0L) {
            MilestoneGates.record(level, this.owner.id(), MilestoneGates.FIRST_DISTRICT);
        }
        GridView.Line[] lines = new GridView.Line[GridLadder.MAX_DISTRICTS];
        for (int i = 0; i < lines.length; i++) {
            lines[i] = i < this.feeders.size() ? this.feeders.get(i).line() : GridView.Line.NONE;
        }
        this.shown = new GridView(true, this.ladder.stage(), held, room, this.supply, this.demand,
                this.ladder.secondsLeft(), lines);
        switch (this.ladder.stage()) {
            case NORMAL -> setReadout(this.demand > 0L ? GridReadout.WORK : GridReadout.REST, MachineStatus.IDLE);
            case WARNING, SHEDDING -> setReadout(GridReadout.HOT, MachineStatus.THROTTLED);
            case BLACKOUT -> setReadout(GridReadout.TRIP, MachineStatus.BLOCKED);
        }
        light(level, pos);
    }

    private void light(ServerLevel level, BlockPos pos) {
        SubstationBlock.applyStatus(level, pos, switch (this.readout) {
            case GridReadout.TRIP -> VisualStatus.TRIPPED;
            case GridReadout.HOT -> VisualStatus.STARVED;
            default -> this.formed ? VisualStatus.WORKING : VisualStatus.IDLE;
        });
        level.updateNeighbourForOutputSignal(pos, getBlockState().getBlock());
    }

    @Override
    protected void placedBy(ServerPlayer player) {
        this.owner.set(player);
        setChanged();
    }

    /** 0 while all is well, then 5, 10 and 15 as the grid runs short. */
    @Override
    public int comparatorSignal() {
        return this.formed ? this.ladder.stage().ordinal() * 5 : 0;
    }

    @Override
    public boolean press(ServerLevel level, ServerPlayer player, int action, int value) {
        if (action == ACTION_RESET_BREAKERS) {
            int reset = 0;
            for (GridFeederBlockEntity feeder : this.feeders) {
                if (feeder.ahead(level) instanceof CircuitBreakerBlockEntity breaker && breaker.tripped()) {
                    breaker.reset();
                    reset++;
                }
            }
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                    "neropower.grid.breakers_reset", reset), true);
            return true;
        }
        if (value >= this.feeders.size()) {
            return false;
        }
        GridFeederBlockEntity feeder = this.feeders.get(value);
        return switch (action) {
            case ACTION_TOGGLE -> feeder.press(level, player, GridFeederBlockEntity.ACTION_SWITCH, 0);
            case ACTION_PRIORITY -> feeder.press(level, player, GridFeederBlockEntity.ACTION_PRIORITY, 0);
            default -> false;
        };
    }

    @Override
    protected void writeView(CompoundTag tag) {
        this.shown.write(tag);
    }

    @Override
    protected void readView(ValueInput input) {
        this.shown = GridView.read(input);
    }

    @Override
    protected void saveCity(SaveKeys.Writer out) {
        this.owner.save(out);
        out.putInt("GridStage", this.ladder.stage().ordinal());
        out.putInt("GridCut", this.ladder.cutMask());
        out.putLong("GridSupply", this.supply);
    }

    @Override
    protected void loadCity(SaveKeys.Reader in) {
        this.owner.load(in);
        this.ladder.restore(GridStage.byId(in.getInt("GridStage", 0)), in.getInt("GridCut", 0));
        this.supply = Math.max(0L, in.getLong("GridSupply", 0L));
    }

    @Override
    protected void stripForClients(CompoundTag tag) {
        this.owner.strip(tag);
    }
}
