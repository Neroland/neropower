package za.co.neroland.neropower.city;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.Level;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerotech.machine.NeroTechMachineBlockEntity;
import za.co.neroland.nerotech.menu.MachineMenu;
import za.co.neroland.nerotech.menu.UpgradeSlotHints;

import za.co.neroland.neropower.menu.GaugeTail;
import za.co.neroland.neropower.menu.GaugeTailMenu;
import za.co.neroland.neropower.menu.MenuButtons;
import za.co.neroland.neropower.protection.Protection;
import za.co.neroland.neropower.registry.content.CityContent;

/**
 * The one menu behind every grid block. Its figures come with the block's view; the menu itself only tells the screen
 * where the block is and passes buttons on, after checking reach and permission.
 */
public class CityMenu extends MachineMenu implements GaugeTailMenu {

    public static final int DATA_SIZE = 7;

    private final GaugeTail gaugeTail;
    private final ContainerData place;
    private final Level level;
    private final Player viewer;

    public CityMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, new SimpleContainer(NeroTechMachineBlockEntity.UPGRADE_SLOTS),
                new SimpleContainerData(DATA_SIZE));
    }

    public CityMenu(int containerId, Inventory playerInventory, Container container, ContainerData data) {
        super(CityContent.CITY_MENU.get(), containerId, container, data, 0);
        this.level = playerInventory.player.level();
        this.gaugeTail = GaugeTail.of(container);
        this.addDataSlots(this.gaugeTail);
        this.place = new SimpleContainerData(7);
        this.viewer = playerInventory.player;
        if (container instanceof CityBlockEntity be) {
            BlockPos pos = be.getBlockPos();
            put(0, pos.getX());
            put(2, pos.getY());
            put(4, pos.getZ());
        }
        this.addDataSlots(this.place);
        addUpgradeAndPlayerSlots(playerInventory, 138, 18, 2, 140);
    }

    /** A data slot carries 16 bits, so a coordinate takes two. */
    private void put(int slot, int value) {
        this.place.set(slot, value >>> 16);
        this.place.set(slot + 1, value & 0xFFFF);
    }

    private int get(int slot) {
        return this.place.get(slot) << 16 | this.place.get(slot + 1) & 0xFFFF;
    }

    /** The block behind this screen, on either side; null until the client knows its place. */
    @Nullable
    public CityBlockEntity city() {
        if (this.container instanceof CityBlockEntity be) {
            return be;
        }
        BlockPos pos = new BlockPos(get(0), get(2), get(4));
        return this.level.isLoaded(pos) && this.level.getBlockEntity(pos) instanceof CityBlockEntity be ? be : null;
    }

    /** What the player at this screen is to the block, see {@link CityBlockEntity#role}. */
    public int role() {
        return this.place.get(6);
    }

    @Override
    public void broadcastChanges() {
        if (this.container instanceof CityBlockEntity be && this.viewer instanceof ServerPlayer player) {
            this.place.set(6, be.role(player));
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(this.container instanceof CityBlockEntity be) || !stillValid(player)
                || !(player instanceof ServerPlayer serverPlayer)
                || !(be.getLevel() instanceof ServerLevel serverLevel)
                || !Protection.get().mayInteract(serverPlayer, serverLevel, be.getBlockPos())) {
            return false;
        }
        if (!be.press(serverLevel, serverPlayer, MenuButtons.action(id), MenuButtons.value(id))) {
            return false;
        }
        be.setChanged();
        be.refreshView();
        return true;
    }

    @Override
    public GaugeTail gaugeTail() {
        return this.gaugeTail;
    }

    @Override
    protected List<Component> upgradeSlotHint() {
        return UpgradeSlotHints.noEffect();
    }
}
