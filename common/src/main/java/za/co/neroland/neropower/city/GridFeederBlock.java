package za.co.neroland.neropower.city;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerolandcore.machine.AbstractMachineBlockEntity;
import za.co.neroland.nerolandcore.registry.BlockCodecs;

import za.co.neroland.neropower.protection.Protection;
import za.co.neroland.neropower.registry.content.CityContent;

/** A Grid Feeder: its back on a Substation, its district in front. A renamed Name Tag names the district. */
public class GridFeederBlock extends CityBlock {

    public static final MapCodec<GridFeederBlock> CODEC = BlockCodecs.simple(GridFeederBlock::new);

    public GridFeederBlock(Properties properties) {
        super(properties);
    }

    protected MapCodec<GridFeederBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GridFeederBlockEntity(pos, state);
    }

    @Override
    protected BlockEntityType<? extends AbstractMachineBlockEntity> machineType() {
        return CityContent.GRID_FEEDER_BE.get();
    }

    @Override
    protected boolean links() {
        return true;
    }

    private static boolean nameTag(ItemStack stack) {
        return stack.is(Items.NAME_TAG) && !stack.getHoverName().equals(new ItemStack(Items.NAME_TAG).getHoverName());
    }

    @Override
    protected boolean takesItem(ItemStack stack) {
        return nameTag(stack) || super.takesItem(stack);
    }

    @Override
    protected void useCityItem(ServerLevel level, ServerPlayer player, ItemStack stack, CityBlockEntity be) {
        if (!nameTag(stack)) {
            super.useCityItem(level, player, stack, be);
        } else if (be instanceof GridFeederBlockEntity feeder
                && Protection.get().mayInteract(player, level, be.getBlockPos())) {
            feeder.rename(stack.getHoverName().getString());
        }
    }
}
