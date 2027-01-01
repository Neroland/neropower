package za.co.neroland.neropower.city;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerolandcore.machine.AbstractMachineBlockEntity;
import za.co.neroland.nerolandcore.registry.BlockCodecs;

import za.co.neroland.neropower.registry.content.CityContent;

/** The Power Meter: in at the back, out at the front. See {@link PowerMeterBlockEntity}. */
public class PowerMeterBlock extends CityBlock {

    public static final MapCodec<PowerMeterBlock> CODEC = BlockCodecs.simple(PowerMeterBlock::new);

    public PowerMeterBlock(Properties properties) {
        super(properties);
    }

    protected MapCodec<PowerMeterBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PowerMeterBlockEntity(pos, state);
    }

    @Override
    protected BlockEntityType<? extends AbstractMachineBlockEntity> machineType() {
        return CityContent.POWER_METER_BE.get();
    }
}
