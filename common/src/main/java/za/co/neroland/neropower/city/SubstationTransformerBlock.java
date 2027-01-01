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

/** The eleven blocks that make a Substation's box. See {@link SubstationTransformerBlockEntity}. */
public class SubstationTransformerBlock extends CityBlock {

    public static final MapCodec<SubstationTransformerBlock> CODEC = BlockCodecs.simple(SubstationTransformerBlock::new);

    public SubstationTransformerBlock(Properties properties) {
        super(properties);
    }

    protected MapCodec<SubstationTransformerBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SubstationTransformerBlockEntity(pos, state);
    }

    @Override
    protected BlockEntityType<? extends AbstractMachineBlockEntity> machineType() {
        return CityContent.SUBSTATION_TRANSFORMER_BE.get();
    }

    @Override
    protected boolean hasStatus() {
        return false;
    }
}
