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

/** The Backup Starter. See {@link BackupStarterBlockEntity}. */
public class BackupStarterBlock extends CityBlock {

    public static final MapCodec<BackupStarterBlock> CODEC = BlockCodecs.simple(BackupStarterBlock::new);

    public BackupStarterBlock(Properties properties) {
        super(properties);
    }

    protected MapCodec<BackupStarterBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BackupStarterBlockEntity(pos, state);
    }

    @Override
    protected BlockEntityType<? extends AbstractMachineBlockEntity> machineType() {
        return CityContent.BACKUP_STARTER_BE.get();
    }

    @Override
    protected boolean links() {
        return true;
    }
}
