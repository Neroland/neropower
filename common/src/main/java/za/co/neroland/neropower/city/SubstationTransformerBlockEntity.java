package za.co.neroland.neropower.city;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerolandcore.energy.NeroEnergyStorage;
import za.co.neroland.nerolandcore.sideconfig.SidePreset;

import za.co.neroland.neropower.data.SaveKeys;
import za.co.neroland.neropower.registry.content.CityContent;

/** One block of a Substation's body. It holds nothing itself: power put into it goes to the substation. */
public class SubstationTransformerBlockEntity extends CityBlockEntity implements GridSource {

    @Nullable
    private SubstationBlockEntity substation;

    private final NeroEnergyStorage door = new NeroEnergyStorage() {
        @Override
        public long getAmount() {
            SubstationBlockEntity to = gridSubstation();
            return to == null ? 0L : to.getEnergy().getAmount();
        }

        @Override
        public long getCapacity() {
            SubstationBlockEntity to = gridSubstation();
            return to == null ? 0L : to.getEnergy().getCapacity();
        }

        @Override
        public long insert(long maxAmount, boolean simulate) {
            SubstationBlockEntity to = gridSubstation();
            return to == null ? 0L : to.getEnergy().insert(maxAmount, simulate);
        }

        @Override
        public long extract(long maxAmount, boolean simulate) {
            return 0L;
        }

        @Override
        public boolean canExtract() {
            return false;
        }
    };

    public SubstationTransformerBlockEntity(BlockPos pos, BlockState state) {
        super(CityContent.SUBSTATION_TRANSFORMER_BE.get(), pos, state, 0, 0, SidePreset.ALL_INPUT);
    }

    void attach(SubstationBlockEntity to) {
        this.substation = to;
    }

    @Nullable
    @Override
    public SubstationBlockEntity gridSubstation() {
        SubstationBlockEntity to = this.substation;
        return to != null && to.formed() ? to : null;
    }

    @Nullable
    @Override
    public GridFeederBlockEntity gridFeeder() {
        return null;
    }

    @Override
    public NeroEnergyStorage getEnergy() {
        return this.door;
    }

    @Override
    protected void tickSecond(ServerLevel level, BlockPos pos, BlockState state) {
        // Nothing of its own to do.
    }

    /** The whole body opens the substation's screen. */
    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        SubstationBlockEntity to = gridSubstation();
        return to != null ? to.createMenu(containerId, inventory, player) : super.createMenu(containerId, inventory, player);
    }

    @Override
    public Component getDisplayName() {
        return gridSubstation() != null ? Component.translatable("container.neropower.substation") : super.getDisplayName();
    }

    @Override
    protected void writeView(CompoundTag tag) {
    }

    @Override
    protected void readView(ValueInput input) {
    }

    @Override
    protected void saveCity(SaveKeys.Writer out) {
    }

    @Override
    protected void loadCity(SaveKeys.Reader in) {
    }
}
