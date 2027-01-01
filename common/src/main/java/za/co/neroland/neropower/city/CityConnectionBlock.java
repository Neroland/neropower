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

/** The City Connection. See {@link CityConnectionBlockEntity}. */
public class CityConnectionBlock extends CityBlock {

    public static final MapCodec<CityConnectionBlock> CODEC = BlockCodecs.simple(CityConnectionBlock::new);

    public CityConnectionBlock(Properties properties) {
        super(properties);
    }

    protected MapCodec<CityConnectionBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CityConnectionBlockEntity(pos, state);
    }

    @Override
    protected BlockEntityType<? extends AbstractMachineBlockEntity> machineType() {
        return CityContent.CITY_CONNECTION_BE.get();
    }
}
