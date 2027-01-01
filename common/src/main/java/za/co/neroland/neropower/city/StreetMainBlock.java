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

/** The Street Main. See {@link StreetMainBlockEntity}. */
public class StreetMainBlock extends CityBlock {

    public static final MapCodec<StreetMainBlock> CODEC = BlockCodecs.simple(StreetMainBlock::new);

    public StreetMainBlock(Properties properties) {
        super(properties);
    }

    protected MapCodec<StreetMainBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StreetMainBlockEntity(pos, state);
    }

    @Override
    protected BlockEntityType<? extends AbstractMachineBlockEntity> machineType() {
        return CityContent.STREET_MAIN_BE.get();
    }

    @Override
    protected boolean links() {
        return true;
    }
}
