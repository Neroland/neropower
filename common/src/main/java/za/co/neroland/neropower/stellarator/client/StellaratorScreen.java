package za.co.neroland.neropower.stellarator.client;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import za.co.neroland.neropower.client.GaugeMath;
import za.co.neroland.neropower.client.GaugeTooltips;
import za.co.neroland.neropower.client.PowerMachineScreen;
import za.co.neroland.neropower.grid.client.GridScreenKit;
import za.co.neroland.neropower.menu.MenuButtons;
import za.co.neroland.neropower.multiblock.StellaratorShape;
import za.co.neroland.neropower.stellarator.StellaratorCore.Phase;
import za.co.neroland.neropower.stellarator.StellaratorCoreBlockEntity;
import za.co.neroland.neropower.stellarator.StellaratorMenu;
import za.co.neroland.neropower.storage.client.StorageScreenKit;

/**
 * The Stellarator Core's screen: how far the output has climbed, the coils' heat and charge, coolant and both fuels, the
 * size of the ring, and the one switch that starts and stops it.
 */
public class StellaratorScreen extends PowerMachineScreen<StellaratorMenu> {

    private static final int BARS = 20;
    private static final int BAR_H = 46;
    private static final int HEAT_X = 62;
    private static final int CHARGE_X = 77;
    private static final int COOLANT_X = 92;
    private static final int DEUTERIUM_X = 107;
    private static final int HELIUM_X = 122;
    private static final int BAR_W = 11;
    private static final int SIDE_X = 140;
    private static final int SIDE_W = 64;
    private static final int SIZE_W = 20;
    private static final int RUN_Y = 50;

    private static final int DEUTERIUM = 0xFF5AA9F0;
    private static final int HELIUM = 0xFFF0B4E6;

    public StellaratorScreen(StellaratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, StellaratorMenu.WIDTH, StellaratorMenu.HEIGHT);
        this.inventoryLabelX = 43;
    }

    @Override
    protected boolean drawsDefaultGauges() {
        return false;
    }

    @Override
    protected boolean drawsDefaultWorkBar() {
        return false;
    }

    @Override
    protected int presetX() {
        return 210;
    }

    @Override
    protected void extractReadout(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos;
        int y = this.topPos;
        StorageScreenKit.ring(extractor, this.font, x + 8, y + BARS, this.menu.power(), StorageScreenKit.VIOLET);
        StorageScreenKit.bar(extractor, x + HEAT_X, y + BARS, BAR_W, BAR_H, this.menu.warmth(), StorageScreenKit.WARMTH);
        StorageScreenKit.bar(extractor, x + CHARGE_X, y + BARS, BAR_W, BAR_H, this.menu.charge(),
                StorageScreenKit.ENERGY);
        StorageScreenKit.bar(extractor, x + COOLANT_X, y + BARS, BAR_W, BAR_H,
                share(this.menu.coolant(), StellaratorCoreBlockEntity.COOLANT_TANK), StorageScreenKit.CRYO);
        StorageScreenKit.bar(extractor, x + DEUTERIUM_X, y + BARS, BAR_W, BAR_H,
                share(this.menu.deuterium(), this.menu.deuteriumCapacity()), DEUTERIUM);
        StorageScreenKit.bar(extractor, x + HELIUM_X, y + BARS, BAR_W, BAR_H,
                share(this.menu.helium3(), this.menu.helium3Capacity()), HELIUM);

        extractor.text(this.font, Component.translatable("gui.neropower.stellarator.size"), x + SIDE_X, y + 21,
                StorageScreenKit.SUBTLE, false);
        for (int size = 0; size < StellaratorShape.SIZES; size++) {
            int bx = SIDE_X + size * (SIZE_W + 2);
            boolean chosen = size == this.menu.size();
            GridScreenKit.button(extractor, this.font, x, y, bx, 31, SIZE_W, 14,
                    Component.literal(Integer.toString(StellaratorShape.plan(size).width())),
                    chosen || !this.menu.running(),
                    !chosen && GridScreenKit.in(mouseX - x, mouseY - y, bx, 31, SIZE_W, 14));
            if (chosen) {
                extractor.fill(x + bx, y + 46, x + bx + SIZE_W, y + 47, StorageScreenKit.VIOLET);
            }
        }
        GridScreenKit.button(extractor, this.font, x, y, SIDE_X, RUN_Y, SIDE_W, 16,
                Component.translatable(this.menu.running() ? "gui.neropower.stellarator.stop"
                        : "gui.neropower.stellarator.start"),
                this.menu.running() || this.menu.formed(),
                GridScreenKit.in(mouseX - x, mouseY - y, SIDE_X, RUN_Y, SIDE_W, 16));

        extractor.text(this.font, phaseLine(), x + 8, y + 72, phaseColor(), false);
        extractor.text(this.font, Component.translatable("gui.neropower.stellarator.output",
                GaugeMath.compact(this.menu.output()), GaugeMath.compact(this.menu.fullOutput())), x + 8, y + 84,
                StorageScreenKit.VALUE, false);
        extractor.text(this.font, detailLine(), x + 8, y + 95, StorageScreenKit.VALUE, false);
        extractor.text(this.font, StorageScreenKit.stallLine(this.menu.readout(), this.menu.stallCause(),
                Component.translatable("gui.neropower.stellarator.idle"),
                Component.translatable("gui.neropower.stellarator.working")), x + 8, y + 112, StorageScreenKit.SUBTLE,
                false);
    }

    private static int share(long amount, long most) {
        return most <= 0L ? 0 : (int) Math.max(0L, Math.min(1000L, amount * 1000L / most));
    }

    private Component phaseLine() {
        if (!this.menu.formed()) {
            return Component.translatable("gui.neropower.stellarator.unformed");
        }
        return Component.translatable("gui.neropower.stellarator.phase."
                + this.menu.phase().name().toLowerCase(java.util.Locale.ROOT));
    }

    private int phaseColor() {
        if (!this.menu.formed()) {
            return StorageScreenKit.WARNING;
        }
        return switch (this.menu.phase()) {
            case OFF -> StorageScreenKit.SUBTLE;
            case COOLING -> StorageScreenKit.CRYO;
            case CHARGING, READY -> StorageScreenKit.ENERGY;
            case BURNING -> StorageScreenKit.VIOLET;
            case COLLAPSED -> StorageScreenKit.FAILURE;
        };
    }

    /** What is missing, or what the ring is doing in numbers. */
    private Component detailLine() {
        if (!this.menu.formed()) {
            return Component.translatable("gui.neropower.stellarator.missing", this.menu.missingCoils(),
                    this.menu.missingVessels());
        }
        if (this.menu.phase() == Phase.BURNING) {
            return this.menu.power() >= 1000 ? Component.translatable("gui.neropower.stellarator.full")
                    : Component.translatable("gui.neropower.stellarator.climb",
                            GaugeMath.duration(this.menu.secondsToFull() * 20));
        }
        return Component.translatable("gui.neropower.stellarator.needs", GaugeMath.compact(this.menu.fullCharge()));
    }

    @Override
    protected void readoutTooltip(List<Component> lines, int mx, int my) {
        if (over(mx, my, 8, BARS, 46, 46) || over(mx, my, 8, 84, 190, 9)) {
            lines.add(GaugeTooltips.tr("gui.neropower.stellarator.tip.output", GaugeMath.grouped(this.menu.output()),
                    GaugeMath.grouped(this.menu.fullOutput())));
            lines.add(GaugeTooltips.tr("gui.neropower.stellarator.tip.climb"));
        } else if (over(mx, my, HEAT_X, BARS, BAR_W, BAR_H)) {
            lines.add(GaugeTooltips.tr("gui.neropower.stellarator.tip.heat",
                    GaugeTooltips.percentOf(this.menu.warmth())));
            lines.add(GaugeTooltips.tr("gui.neropower.stellarator.tip.heat.why"));
        } else if (over(mx, my, CHARGE_X, BARS, BAR_W, BAR_H)) {
            lines.add(GaugeTooltips.tr("gui.neropower.stellarator.tip.charge",
                    GaugeTooltips.percentOf(this.menu.charge()), GaugeMath.grouped(this.menu.fullCharge())));
        } else if (over(mx, my, COOLANT_X, BARS, BAR_W, BAR_H)) {
            lines.add(GaugeTooltips.tr("gui.neropower.stellarator.tip.coolant", GaugeMath.grouped(this.menu.coolant()),
                    GaugeMath.grouped(StellaratorCoreBlockEntity.COOLANT_TANK), this.menu.coolantPerTick()));
        } else if (over(mx, my, DEUTERIUM_X, BARS, BAR_W, BAR_H)) {
            lines.add(GaugeTooltips.tr("gui.neropower.stellarator.tip.deuterium",
                    GaugeMath.grouped(this.menu.deuterium()), GaugeMath.grouped(this.menu.deuteriumCapacity()),
                    this.menu.deuteriumPerSecond()));
        } else if (over(mx, my, HELIUM_X, BARS, BAR_W, BAR_H)) {
            lines.add(GaugeTooltips.tr("gui.neropower.stellarator.tip.helium", GaugeMath.grouped(this.menu.helium3()),
                    GaugeMath.grouped(this.menu.helium3Capacity()), this.menu.helium3PerSecond()));
        } else if (over(mx, my, SIDE_X, 31, SIDE_W, 14)) {
            lines.add(GaugeTooltips.tr("gui.neropower.stellarator.tip.size"));
        } else if (over(mx, my, 8, 112, 190, 9)) {
            GaugeTooltips.stallFix(lines, this.menu.readout(), this.menu.stallCause());
        }
    }

    //? if >=1.21.9 {
    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent mouseButtonEvent, boolean doubleClick) {
        double mouseX = mouseButtonEvent.x();
        double mouseY = mouseButtonEvent.y();
    //?} else {
    /*@Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
    *///?}
        int mx = (int) mouseX - this.leftPos;
        int my = (int) mouseY - this.topPos;
        if (GridScreenKit.in(mx, my, SIDE_X, RUN_Y, SIDE_W, 16) && (this.menu.running() || this.menu.formed())) {
            return send(StellaratorCoreBlockEntity.ACTION_RUN, this.menu.running() ? 0 : 1);
        }
        for (int size = 0; size < StellaratorShape.SIZES; size++) {
            if (!this.menu.running() && size != this.menu.size()
                    && GridScreenKit.in(mx, my, SIDE_X + size * (SIZE_W + 2), 31, SIZE_W, 14)) {
                return send(StellaratorCoreBlockEntity.ACTION_SIZE, size);
            }
        }
        //? if >=1.21.9 {
        return super.mouseClicked(mouseButtonEvent, doubleClick);
        //?} else {
        /*return super.mouseClicked(mouseX, mouseY, button);
        *///?}
    }

    private boolean send(int action, int value) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, MenuButtons.encode(action, value));
        }
        return true;
    }
}
