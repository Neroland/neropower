package za.co.neroland.neropower.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerotech.api.Configurator;

import za.co.neroland.neropower.machine.NeroPowerMachineBlock;
import za.co.neroland.neropower.multiblock.MultiblockPartBlock;

/**
 * What the grid's machines share: the {@link #STATUS} look, a comparator signal from
 * {@link CityBlockEntity#comparatorSignal()}, linking with a Configurator, and telling a substation around
 * them when they come or go.
 */
public abstract class CityBlock extends NeroPowerMachineBlock {

    protected CityBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean hasStatus() {
        return true;
    }

    /** Whether a click with a Configurator links this block instead of opening its screen. */
    protected boolean links() {
        return false;
    }

    /** Whether a click with this item does something else than open the screen. */
    protected boolean takesItem(ItemStack stack) {
        return links() && Configurator.isConfigurator(stack) && !Configurator.isCopyPasteMode(stack);
    }

    /** A click with an item that {@link #takesItem}, on the server. */
    protected void useCityItem(ServerLevel level, ServerPlayer player, ItemStack stack, CityBlockEntity be) {
        CityLinking.click(level, player, be);
    }

    //? if >=1.21.2 {
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
    //?} else if >=1.20.5 {
    /*@Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
    *///?} else {
    /*@Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
    *///?}
        if (takesItem(stack)) {
            if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer
                    && level.getBlockEntity(pos) instanceof CityBlockEntity be) {
                useCityItem(serverLevel, serverPlayer, stack, be);
            }
            //? if >=1.21.2 || <1.20.5 {
            return InteractionResult.SUCCESS;
            //?} else {
            /*return net.minecraft.world.ItemInteractionResult.SUCCESS;
            *///?}
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof ServerPlayer player && level.getBlockEntity(pos) instanceof CityBlockEntity be) {
            be.placedBy(player);
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    //? if >=1.21.9 {
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
    //?} else {
    /*@Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
    *///?}
        return level.getBlockEntity(pos) instanceof CityBlockEntity be ? be.comparatorSignal() : 0;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(state.getBlock())) {
            MultiblockPartBlock.notifyChanged(level, pos);
        }
    }

    //? if >=1.21.5 {
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos,
            boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        MultiblockPartBlock.notifyChanged(level, pos);
    }
    //?} else {
    /*@Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            MultiblockPartBlock.notifyChanged(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
    *///?}
}
