package za.co.neroland.neropower.city;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerotech.machine.MachineStatus;

import za.co.neroland.neropower.grid.GridReadout;
import za.co.neroland.neropower.machine.NeroPowerMachineBlock;
import za.co.neroland.neropower.machine.NeroPowerMachineBlock.VisualStatus;
import za.co.neroland.neropower.registry.content.CityContent;

/**
 * The Street Main: gives the Street Lamps around it light from one district. The lamps ask it, each every two
 * seconds, so a dark or unloaded street costs nothing. Which mains are loaded is memory only.
 */
public class StreetMainBlockEntity extends LinkedCityBlockEntity {

    /** Most lamps one main lights. */
    public static final int MAX_LAMPS = 64;
    /** Seconds over which the lamps that asked are counted. */
    private static final int COUNT_SECONDS = 5;

    private static final Map<GlobalPos, StreetMainBlockEntity> LOADED = new HashMap<>();

    private final Set<BlockPos> asked = new HashSet<>();
    private int lamps;
    private int counted;
    private int light;
    private boolean joined;

    public StreetMainBlockEntity(BlockPos pos, BlockState state) {
        super(CityContent.STREET_MAIN_BE.get(), pos, state);
    }

    @Override
    public boolean needsFeeder() {
        return true;
    }

    public int lamps() {
        return this.lamps;
    }

    public int light() {
        return this.light;
    }

    public boolean joined() {
        return this.joined;
    }

    /** Forget the loaded mains, when a server stops. */
    public static void reset() {
        LOADED.clear();
    }

    /** The nearest loaded main whose lamps may stand at {@code lamp}, or null. */
    @Nullable
    static StreetMainBlockEntity nearest(ServerLevel level, BlockPos lamp) {
        double range = CityConfig.lampRange();
        double best = range * range;
        StreetMainBlockEntity nearest = null;
        for (StreetMainBlockEntity main : LOADED.values()) {
            double away = main.worldPosition.distSqr(lamp);
            if (main.level == level && !main.isRemoved() && away <= best) {
                best = away;
                nearest = main;
            }
        }
        return nearest;
    }

    /** Light for one lamp for the next {@code ticks}: 0 dark to 3 full. */
    int light(ServerLevel level, BlockPos lamp, int ticks) {
        if (!this.asked.contains(lamp)) {
            if (this.asked.size() >= MAX_LAMPS) {
                return 0;
            }
            this.asked.add(lamp.immutable());
        }
        GridFeederBlockEntity feeder = feeder(level);
        if (feeder == null || !feeder.live()) {
            return 0;
        }
        long cost = (long) CityConfig.lampEnergy() * ticks;
        if (cost > 0L && feeder.take(cost, false) < cost) {
            return 0;
        }
        return lightOf(feeder.gridStage());
    }

    private static int lightOf(@Nullable GridStage stage) {
        return stage == null ? 0 : 3 - stage.ordinal();
    }

    @Override
    public void setRemoved() {
        if (this.level != null && !this.level.isClientSide()) {
            LOADED.remove(GlobalPos.of(this.level.dimension(), this.worldPosition), this);
        }
        super.setRemoved();
    }

    @Override
    protected void tickSecond(ServerLevel level, BlockPos pos, BlockState state) {
        LOADED.put(GlobalPos.of(level.dimension(), pos.immutable()), this);
        if (++this.counted >= COUNT_SECONDS) {
            this.counted = 0;
            this.lamps = this.asked.size();
            this.asked.clear();
        }
        GridFeederBlockEntity feeder = feeder(level);
        this.joined = feeder != null && feeder.gridSubstation() != null;
        this.light = feeder != null && feeder.live() ? lightOf(feeder.gridStage()) : 0;
        boolean works = this.light > 0;
        setActive(works);
        setReadout(works ? GridReadout.WORK : GridReadout.STALL, works ? MachineStatus.IDLE : MachineStatus.BLOCKED);
        NeroPowerMachineBlock.applyStatus(level, pos, this.light == 3 ? VisualStatus.WORKING
                : works ? VisualStatus.STARVED : this.joined ? VisualStatus.TRIPPED : VisualStatus.IDLE);
        level.updateNeighbourForOutputSignal(pos, state.getBlock());
    }

    /** 15 with full light, 10 and 5 as it dims, 0 in the dark. */
    @Override
    public int comparatorSignal() {
        return this.light * 5;
    }

    @Override
    protected void writeView(CompoundTag tag) {
        tag.putInt("Lamps", this.lamps);
        tag.putInt("Light", this.light);
        tag.putBoolean("Joined", this.joined);
    }

    @Override
    protected void readView(ValueInput input) {
        this.lamps = input.getIntOr("Lamps", 0);
        this.light = input.getIntOr("Light", 0);
        this.joined = input.getBooleanOr("Joined", false);
    }
}
