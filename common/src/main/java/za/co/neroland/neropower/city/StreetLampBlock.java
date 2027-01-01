package za.co.neroland.neropower.city;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Street Lamp: a post that stacks, with a lantern on the topmost one. It has no block entity: every two
 * seconds the lantern asks the nearest {@link StreetMainBlockEntity} for light and dims with its grid.
 */
public class StreetLampBlock extends Block {

    /** 0 dark, 1 low, 2 dimmed, 3 full. */
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 3);
    /** Whether the lantern sits here: no other lamp stands on this one. */
    public static final BooleanProperty TOP = BooleanProperty.create("top");

    private static final int ASK_TICKS = 40;
    private static final VoxelShape POST = Block.box(6, 0, 6, 10, 16, 10);
    private static final VoxelShape LANTERN = Block.box(3, 0, 3, 13, 16, 13);

    @SuppressWarnings("this-escape")
    public StreetLampBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(LIGHT, 0).setValue(TOP, true));
    }

    /** Block light of a state: 0, 5, 10 or 15. */
    public static int emission(BlockState state) {
        return state.getValue(TOP) ? state.getValue(LIGHT) * 5 : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIGHT, TOP);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(TOP) ? LANTERN : POST;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean covered = context.getLevel().getBlockState(context.getClickedPos().above()).is(this);
        return defaultBlockState().setValue(TOP, !covered);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            level.scheduleTick(pos, this, 2);
            if (level.getBlockState(pos.below()).is(this)) {
                level.scheduleTick(pos.below(), this, 1);
            }
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean top = !level.getBlockState(pos.above()).is(this);
        int light = 0;
        if (top) {
            StreetMainBlockEntity main = StreetMainBlockEntity.nearest(level, pos);
            light = main == null ? 0 : main.light(level, pos, ASK_TICKS);
        }
        BlockState next = state.setValue(TOP, top).setValue(LIGHT, light);
        if (next != state) {
            level.setBlock(pos, next, Block.UPDATE_CLIENTS);
        }
        level.scheduleTick(pos, this, ASK_TICKS);
    }
}
