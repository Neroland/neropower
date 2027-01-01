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

/** The Substation: the middle of the lower front row of its box. See {@link SubstationBlockEntity}. */
public class SubstationBlock extends CityBlock {

    public static final MapCodec<SubstationBlock> CODEC = BlockCodecs.simple(SubstationBlock::new);

    public SubstationBlock(Properties properties) {
        super(properties);
    }

    protected MapCodec<SubstationBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SubstationBlockEntity(pos, state);
    }

    @Override
    protected BlockEntityType<? extends AbstractMachineBlockEntity> machineType() {
        return CityContent.SUBSTATION_BE.get();
    }

    @Override
    protected boolean links() {
        return true;
    }
}
