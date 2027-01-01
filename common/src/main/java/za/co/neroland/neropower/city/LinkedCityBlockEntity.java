package za.co.neroland.neropower.city;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerolandcore.sideconfig.SidePreset;

import za.co.neroland.neropower.beam.BeamMath;
import za.co.neroland.neropower.beam.BeamTarget;
import za.co.neroland.neropower.data.SaveKeys;

/** A block that follows a grid it is linked to with a Configurator. Nothing here loads a chunk. */
public abstract class LinkedCityBlockEntity extends CityBlockEntity {

    @Nullable
    private BeamTarget target;

    protected LinkedCityBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, 0, 0, SidePreset.ALL_DISABLED);
    }

    /** Whether it takes power from a district, and so has to be linked to a Grid Feeder. */
    public boolean needsFeeder() {
        return false;
    }

    public final boolean linked() {
        return this.target != null;
    }

    public void linkTo(@Nullable BeamTarget to) {
        this.target = to;
        setChanged();
        refreshView();
    }

    /** A player who may use both ends has just linked it. */
    protected void linkedBy(ServerLevel level, ServerPlayer player) {
    }

    /** Put one more machine in this block's care, for blocks that look after machines. */
    public void addMachine(BlockPos at) {
    }

    /** The grid block this one is linked to, or null while it is unlinked, not loaded, gone or too far away. */
    @Nullable
    protected final GridSource source(ServerLevel level) {
        BeamTarget to = this.target;
        if (to == null || !to.sameDimension(level) || !level.hasChunkAt(to.pos())) {
            return null;
        }
        BlockPos here = this.worldPosition;
        BlockPos there = to.pos();
        if (!BeamMath.withinRange(here.getX(), here.getY(), here.getZ(), there.getX(), there.getY(), there.getZ(),
                CityConfig.linkRange())) {
            return null;
        }
        return level.getBlockEntity(there) instanceof GridSource source ? source : null;
    }

    /** The feeder this block takes power from, or null. */
    @Nullable
    protected final GridFeederBlockEntity feeder(ServerLevel level) {
        GridSource source = source(level);
        return source == null ? null : source.gridFeeder();
    }

    @Override
    protected void saveCity(SaveKeys.Writer out) {
        BeamTarget.write(out, this.target);
    }

    @Override
    protected void loadCity(SaveKeys.Reader in) {
        this.target = BeamTarget.read(in);
    }
}
