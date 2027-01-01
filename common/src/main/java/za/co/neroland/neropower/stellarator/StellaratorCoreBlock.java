package za.co.neroland.neropower.stellarator;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerolandcore.machine.AbstractMachineBlockEntity;
import za.co.neroland.nerolandcore.registry.BlockCodecs;

import za.co.neroland.neropower.machine.NeroPowerMachineBlock;
import za.co.neroland.neropower.registry.content.StellaratorContent;

/** The controller of a Stellarator. It is part of the ring and looks outward; the ring lies behind it. */
public class StellaratorCoreBlock extends NeroPowerMachineBlock {

    public static final MapCodec<StellaratorCoreBlock> CODEC = BlockCodecs.simple(StellaratorCoreBlock::new);

    public StellaratorCoreBlock(Properties properties) {
        super(properties);
    }

    protected MapCodec<StellaratorCoreBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean hasAlarm() {
        return true;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StellaratorCoreBlockEntity(pos, state);
    }

    @Override
    protected BlockEntityType<? extends AbstractMachineBlockEntity> machineType() {
        return StellaratorContent.CORE_BE.get();
    }

    //? if <1.21.5 {
    /*@Override
    protected void onRemove(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, BlockState newState,
            boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide()
                && level.getBlockEntity(pos) instanceof StellaratorCoreBlockEntity core) {
            core.undress(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
    *///?}
}
