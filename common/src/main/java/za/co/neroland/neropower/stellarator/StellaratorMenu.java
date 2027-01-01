package za.co.neroland.neropower.stellarator;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;

import za.co.neroland.nerotech.machine.NeroTechMachineBlockEntity;
import za.co.neroland.nerotech.menu.MachineMenu;
import za.co.neroland.nerotech.menu.UpgradeSlotHints;

import za.co.neroland.neropower.menu.GaugeTail;
import za.co.neroland.neropower.menu.GaugeTailMenu;
import za.co.neroland.neropower.menu.MenuButtons;
import za.co.neroland.neropower.protection.Protection;
import za.co.neroland.neropower.registry.content.StellaratorContent;

/** The Stellarator's screen on the server: its readings as data slots, and the size and run buttons. */
public class StellaratorMenu extends MachineMenu implements GaugeTailMenu {

    public static final int WIDTH = 248;
    public static final int HEIGHT = 222;
    private static final int MACHINE_SLOTS = 0;
    private static final int DATA_SIZE = 7 + StellaratorCoreBlockEntity.EXTRA_DATA;

    private final GaugeTail gaugeTail;

    public StellaratorMenu(int id, Inventory playerInventory) {
        this(id, playerInventory, new SimpleContainer(MACHINE_SLOTS + NeroTechMachineBlockEntity.UPGRADE_SLOTS),
                new SimpleContainerData(DATA_SIZE));
    }

    public StellaratorMenu(int id, Inventory playerInventory, Container container, ContainerData data) {
        super(StellaratorContent.MENU.get(), id, container, data, MACHINE_SLOTS);
        this.gaugeTail = GaugeTail.of(container);
        this.addDataSlots(this.gaugeTail);
        addWideSlots(playerInventory);
    }

    private void addWideSlots(Inventory playerInventory) {
        captureStatsTarget(playerInventory);
        int upgrades = this.totalNonPlayer - this.machineSlots;
        for (int i = 0; i < upgrades; i++) {
            this.addSlot(createUpgradeSlot(this.machineSlots + i, 210 + (i % 2) * 18, 18 + (i / 2) * 18));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                //? if >=26.4 {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 43 + col * 18, 140 + row * 18,
                        net.minecraft.world.inventory.Slot.Section.INVENTORY));
                //?} else {
                /*this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 43 + col * 18, 140 + row * 18));
                *///?}
            }
        }
        for (int col = 0; col < 9; col++) {
            //? if >=26.4 {
            this.addSlot(new Slot(playerInventory, col, 43 + col * 18, 198,
                    net.minecraft.world.inventory.Slot.Section.HOTBAR));
            //?} else {
            /*this.addSlot(new Slot(playerInventory, col, 43 + col * 18, 198));
            *///?}
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(this.container instanceof StellaratorCoreBlockEntity be) || !stillValid(player) || be.isGalleryExhibit()
                || !(player instanceof ServerPlayer serverPlayer)
                || !(be.getLevel() instanceof ServerLevel serverLevel)
                || !Protection.get().mayInteract(serverPlayer, serverLevel, be.getBlockPos())) {
            return false;
        }
        return be.press(MenuButtons.action(id), MenuButtons.value(id));
    }

    private long pair(int index) {
        return GaugeTail.join(extraValue(index), extraValue(index + 1));
    }

    public StellaratorCore.Phase phase() {
        return StellaratorCore.Phase.of(extraValue(0));
    }

    public int size() {
        return extraValue(1);
    }

    public boolean running() {
        return (extraValue(2) & 1) != 0;
    }

    public boolean formed() {
        return (extraValue(2) & 2) != 0;
    }

    public int warmth() {
        return extraValue(3);
    }

    /** Output as a share of full output, 0 to 1000. */
    public int power() {
        return extraValue(4);
    }

    public int missingCoils() {
        return extraValue(5);
    }

    public int missingVessels() {
        return extraValue(6);
    }

    public int readout() {
        return extraValue(7);
    }

    public int stallCause() {
        return extraValue(8);
    }

    public long coolant() {
        return pair(9);
    }

    public long deuterium() {
        return pair(11);
    }

    public long helium3() {
        return pair(13);
    }

    public long deuteriumCapacity() {
        return pair(15);
    }

    public long helium3Capacity() {
        return pair(17);
    }

    /** Coil charge, 0 to 1000. */
    public int charge() {
        return extraValue(19);
    }

    public long output() {
        return pair(20);
    }

    public long fullOutput() {
        return pair(22);
    }

    public long fullCharge() {
        return pair(24) * 1000L;
    }

    public int coolantPerTick() {
        return extraValue(26);
    }

    public int deuteriumPerSecond() {
        return extraValue(27);
    }

    public int helium3PerSecond() {
        return extraValue(28);
    }

    public int secondsToFull() {
        return extraValue(29);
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
