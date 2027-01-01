package za.co.neroland.neropower.stellarator;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import za.co.neroland.neropower.multiblock.MultiblockIndex;
import za.co.neroland.neropower.multiblock.MultiblockPartBlock;
import za.co.neroland.neropower.multiblock.StellaratorShape;

/**
 * A vessel or coil of the Stellarator. In a whole ring it shows nothing of its own, because the core draws the ring as
 * one smooth machine, and a vessel gives light while the plasma burns. The core says so; a block that was left behind
 * without one finds out by itself.
 */
public class StellaratorPartBlock extends MultiblockPartBlock {

    /** 0 a block on its own, 1 part of a whole ring, 2 part of a ring whose plasma burns. */
    public static final IntegerProperty RING = IntegerProperty.create("ring", 0, 2);

    private static final int REACH = 2 * StellaratorShape.plan(StellaratorShape.SIZES - 1).radius() + 1;
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    @SuppressWarnings("this-escape")
    public StellaratorPartBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(RING, 0));
    }

    /** Block light of a vessel. */
    public static int emission(BlockState state) {
        return state.getValue(RING) == 2 ? 11 : 0;
    }

    /** Sets what a part shows, where its place is loaded. Anything else there is left alone. */
    static void show(Level level, BlockPos pos, int ring) {
        if (!level.isLoaded(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof StellaratorPartBlock && state.getValue(RING) != ring) {
            level.setBlock(pos, state.setValue(RING, ring), QUIET);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RING);
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return state.getValue(RING) > 0;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.hasChunksAt(pos.offset(-REACH, 0, -REACH), pos.offset(REACH, 0, REACH))
                && !MultiblockIndex.covers(level.dimension(), pos.getX(), pos.getY(), pos.getZ())) {
            show(level, pos, 0);
        }
    }
}
