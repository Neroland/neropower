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

/** The Field Booster. See {@link FieldBoosterBlockEntity}. */
public class FieldBoosterBlock extends CityBlock {

    public static final MapCodec<FieldBoosterBlock> CODEC = BlockCodecs.simple(FieldBoosterBlock::new);

    public FieldBoosterBlock(Properties properties) {
        super(properties);
    }

    protected MapCodec<FieldBoosterBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FieldBoosterBlockEntity(pos, state);
    }

    @Override
    protected BlockEntityType<? extends AbstractMachineBlockEntity> machineType() {
        return CityContent.FIELD_BOOSTER_BE.get();
    }

    @Override
    protected boolean links() {
        return true;
    }
}
