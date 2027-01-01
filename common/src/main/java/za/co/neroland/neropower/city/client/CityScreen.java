package za.co.neroland.neropower.city.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import za.co.neroland.neropower.city.BackupStarterBlockEntity;
import za.co.neroland.neropower.city.CityBlockEntity;
import za.co.neroland.neropower.city.CityConfig;
import za.co.neroland.neropower.city.CityConnectionBlockEntity;
import za.co.neroland.neropower.city.CityMenu;
import za.co.neroland.neropower.city.DistrictNames;
import za.co.neroland.neropower.city.DistrictPriority;
import za.co.neroland.neropower.city.FieldBoosterBlockEntity;
import za.co.neroland.neropower.city.GridBoardBlockEntity;
import za.co.neroland.neropower.city.GridFeederBlockEntity;
import za.co.neroland.neropower.city.GridLadder;
import za.co.neroland.neropower.city.GridStage;
import za.co.neroland.neropower.city.GridView;
import za.co.neroland.neropower.city.PowerMeterBlockEntity;
import za.co.neroland.neropower.city.StreetMainBlockEntity;
import za.co.neroland.neropower.city.SubstationBlockEntity;
import za.co.neroland.neropower.client.GaugeMath;
import za.co.neroland.neropower.client.PowerMachineScreen;
import za.co.neroland.neropower.grid.client.GridScreenKit;
import za.co.neroland.neropower.menu.MenuButtons;

/**
 * The screen of every grid block: one page for each kind, drawn from the figures the block already sends to players
 * near it. Whatever can be clicked or explained is a {@link Zone} that the page notes while it draws, so the picture,
 * the click and the tooltip always agree.
 */
public class CityScreen extends PowerMachineScreen<CityMenu> {

    private static final int LEFT = 8;
    private static final int WIDTH = 126;
    private static final String KEY = "gui.neropower.city.";

    /** A rectangle of the panel: what it explains, and what a click sends ({@code id} -1 for nothing). */
    private record Zone(int x, int y, int w, int h, int id, Component[] tip) {
    }

    private List<Zone> zones = List.of();
    private List<Zone> drawing = new ArrayList<>();

    private GuiGraphicsExtractor g;
    private int mx;
    private int my;

    public CityScreen(CityMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 222);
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
    protected void extractReadout(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.g = graphics;
        this.mx = mouseX - this.leftPos;
        this.my = mouseY - this.topPos;
        this.drawing = new ArrayList<>();
        CityBlockEntity block = this.menu.city();
        if (block instanceof SubstationBlockEntity substation) {
            grid(substation.shown(), true);
        } else if (block instanceof GridBoardBlockEntity board) {
            grid(board.shown(), false);
        } else if (block instanceof GridFeederBlockEntity feeder) {
            feeder(feeder);
        } else if (block instanceof PowerMeterBlockEntity meter) {
            meter(meter);
        } else if (block instanceof BackupStarterBlockEntity starter) {
            starter(starter);
        } else if (block instanceof FieldBoosterBlockEntity booster) {
            booster(booster);
        } else if (block instanceof StreetMainBlockEntity main) {
            streetMain(main);
        } else if (block instanceof CityConnectionBlockEntity connection) {
            connection(connection);
        }
        this.zones = this.drawing;
    }

    // --- pages ------------------------------------------------------------------------------------

    private void grid(GridView view, boolean controls) {
        if (!view.formed()) {
            words(20, tr(controls ? "substation.incomplete" : "board.unlinked"), GridScreenKit.AMBER);
            words(34, tr(controls ? "substation.incomplete.how" : "board.unlinked.how"), GridScreenKit.SUBTLE);
            return;
        }
        stageLine(18, view.stage());
        if (view.seconds() != GridLadder.NEVER) {
            right(134, 18, Component.literal(GaugeMath.duration(view.seconds() * 20L)), GridScreenKit.VALUE);
        }
        explain(LEFT, 17, WIDTH, 10, Component.translatable("neropower.grid.stage." + id(view.stage())),
                tr("stage." + id(view.stage()) + ".tip"), view.seconds() == GridLadder.NEVER ? tr("reserve.steady")
                        : tr("reserve.lasts", GaugeMath.duration(view.seconds() * 20L)));
        bar(29, permille(view.reserve(), view.capacity()), colour(view.stage()));
        explain(LEFT, 28, WIDTH, 7, tr("reserve"), tr("amount_of", GaugeMath.grouped(view.reserve()),
                GaugeMath.grouped(view.capacity())), tr("reserve.tip"));
        text(LEFT, 37, tr("flows", GaugeMath.compact(view.supply()), GaugeMath.compact(view.demand())),
                GridScreenKit.VALUE);
        explain(LEFT, 36, controls ? 90 : WIDTH, 10, tr("flows.in", GaugeMath.grouped(view.supply())),
                tr("flows.out", GaugeMath.grouped(view.demand())));
        if (controls) {
            button(102, 36, 32, 9, tr("breakers"), true, MenuButtons.encode(SubstationBlockEntity.ACTION_RESET_BREAKERS, 0),
                    tr("breakers.tip"));
        }
        boolean any = false;
        for (int i = 0; i < view.districts().length; i++) {
            GridView.Line line = view.districts()[i];
            if (line.present()) {
                district(48 + i * 10, i, line, controls);
                any = true;
            }
        }
        if (!any) {
            words(52, tr("substation.no_feeders"), GridScreenKit.SUBTLE);
        }
    }

    private void district(int y, int index, GridView.Line line, boolean controls) {
        boolean lit = line.on() && !line.cut();
        int lamp = line.cut() ? GridScreenKit.FAILURE : line.on() ? GridScreenKit.STABLE : GridScreenKit.SUBTLE;
        int x = this.leftPos;
        int top = this.topPos;
        this.g.fill(x + LEFT, top + y, x + LEFT + 8, top + y + 8, GridScreenKit.EDGE);
        this.g.fill(x + LEFT + 1, top + y + 1, x + LEFT + 7, top + y + 7, lamp);
        Component name = DistrictNames.of(line.preset(), line.name());
        text(18, y, fit(name, 62), lit ? GridScreenKit.VALUE : GridScreenKit.SUBTLE);
        right(117, y, Component.literal(GaugeMath.compact(line.demand())), GridScreenKit.ENERGY);
        Component state = tr(line.cut() ? "district.cut" : line.on() ? "district.on" : "district.off");
        explain(18, y, 100, 9, name, state, tr("district.demand", GaugeMath.grouped(line.demand())),
                tr("district.flow", GaugeMath.grouped(line.flow())));
        Component priority = tr("priority", tr("priority." + id(line.priority())));
        if (controls) {
            zone(LEFT, y, 9, 9, MenuButtons.encode(SubstationBlockEntity.ACTION_TOGGLE, index), state,
                    tr("district.switch.tip"));
            button(121, y, 13, 8, rank(line.priority()), true,
                    MenuButtons.encode(SubstationBlockEntity.ACTION_PRIORITY, index), priority,
                    tr("priority." + id(line.priority()) + ".tip"), tr("priority.change"));
        } else {
            text(122, y, rank(line.priority()), GridScreenKit.SUBTLE);
            explain(120, y, 14, 9, priority);
        }
    }

    private void feeder(GridFeederBlockEntity feeder) {
        if (!feeder.shownJoined()) {
            words(20, tr("feeder.alone"), GridScreenKit.AMBER);
            words(34, tr("feeder.alone.how"), GridScreenKit.SUBTLE);
            return;
        }
        GridView.Line line = feeder.shownLine();
        stageLine(18, feeder.shownStage());
        button(LEFT, 30, 12, 12, Component.literal("<"), true, MenuButtons.encode(GridFeederBlockEntity.ACTION_NAME,
                Math.floorMod(line.preset() - 1, DistrictNames.count())), tr("feeder.name.previous"));
        button(122, 30, 12, 12, Component.literal(">"), true, MenuButtons.encode(GridFeederBlockEntity.ACTION_NAME,
                Math.floorMod(line.preset() + 1, DistrictNames.count())), tr("feeder.name.next"));
        centred(32, fit(DistrictNames.of(line.preset(), line.name()), 98), GridScreenKit.VALUE);
        explain(21, 30, 100, 12, tr("feeder.name"), tr("feeder.name.tip"));
        text(LEFT, 50, tr("feeder.demand", GaugeMath.compact(line.demand())), GridScreenKit.VALUE);
        text(LEFT, 61, tr("feeder.flow", GaugeMath.compact(line.flow())), GridScreenKit.VALUE);
        bar(72, permille(line.flow(), Math.max(1L, line.demand())), line.cut() ? GridScreenKit.FAILURE : GridScreenKit.ENERGY);
        explain(LEFT, 49, WIDTH, 30, tr("district.demand", GaugeMath.grouped(line.demand())),
                tr("district.flow", GaugeMath.grouped(line.flow())),
                tr("feeder.most", GaugeMath.grouped(CityConfig.feederMaxRate())));
        button(LEFT, 86, WIDTH, 14, tr("priority", tr("priority." + id(line.priority()))), true,
                MenuButtons.encode(GridFeederBlockEntity.ACTION_PRIORITY, 0),
                tr("priority." + id(line.priority()) + ".tip"), tr("priority.change"));
        button(LEFT, 105, WIDTH, 14, tr(line.on() ? "switch.on" : "switch.off"), true,
                MenuButtons.encode(GridFeederBlockEntity.ACTION_SWITCH, 0), tr("district.switch.tip"));
    }

    private void meter(PowerMeterBlockEntity meter) {
        int role = this.menu.role();
        boolean owner = role == 1;
        boolean customer = role == 2;
        text(LEFT, 18, tr("meter.now", GaugeMath.compact(meter.lastSecond() / CityBlockEntity.SECOND)),
                GridScreenKit.VALUE);
        text(LEFT, 29, tr("meter.today", GaugeMath.compact(meter.today())), GridScreenKit.VALUE);
        text(LEFT, 40, tr("meter.total", GaugeMath.compact(meter.total())), GridScreenKit.VALUE);
        explain(LEFT, 17, 90, 10, tr("meter.now", GaugeMath.grouped(meter.lastSecond() / CityBlockEntity.SECOND)));
        explain(LEFT, 28, 90, 10, tr("meter.today", GaugeMath.grouped(meter.today())), tr("meter.today.tip"));
        explain(LEFT, 39, 90, 10, tr("meter.total", GaugeMath.grouped(meter.total())));
        button(104, 39, 30, 9, tr("meter.zero"), owner, MenuButtons.encode(PowerMeterBlockEntity.ACTION_RESET_TOTAL, 0),
                tr("meter.zero.tip"));
        if (meter.limit() > 0L) {
            bar(51, permille(meter.today(), meter.limit()), meter.today() >= meter.limit() ? GridScreenKit.FAILURE
                    : GridScreenKit.ENERGY);
        }
        Component limit = meter.limit() == 0L ? tr("meter.no_limit")
                : tr("meter.limit", GaugeMath.compact(meter.limit()));
        button(LEFT, 60, 82, 12, limit, owner, MenuButtons.encode(PowerMeterBlockEntity.ACTION_LIMIT, 0),
                tr("meter.limit.tip"));
        button(94, 60, 40, 12, tr(meter.switchedOn() ? "meter.open" : "meter.closed"), owner,
                MenuButtons.encode(PowerMeterBlockEntity.ACTION_SWITCH, 0), tr("meter.switch.tip"));
        if (!meter.priced()) {
            words(80, tr("meter.no_economy"), GridScreenKit.SUBTLE);
            return;
        }
        text(LEFT, 78, meter.price() == 0 ? tr("meter.free") : tr("meter.price", meter.price()),
                GridScreenKit.VALUE);
        explain(LEFT, 77, WIDTH, 10, tr("meter.price.tip"));
        if (owner) {
            Component[] steps = {Component.literal("-10"), Component.literal("-1"), Component.literal("+1"),
                    Component.literal("+10")};
            for (int i = 0; i < steps.length; i++) {
                button(LEFT + i * 32, 89, 30, 12, steps[i], !meter.sold(),
                        MenuButtons.encode(PowerMeterBlockEntity.ACTION_PRICE, i),
                        tr(meter.sold() ? "meter.price.sold" : "meter.price.change"));
            }
        } else if (!meter.sold() && meter.price() > 0) {
            button(LEFT, 89, WIDTH, 12, tr("meter.accept", meter.price()), true,
                    MenuButtons.encode(PowerMeterBlockEntity.ACTION_ACCEPT + meter.price() / 1000, meter.price() % 1000),
                    tr("meter.accept.tip", meter.price()));
        }
        if (meter.sold()) {
            words(106, meter.unpaid() ? tr("meter.unpaid") : tr(customer ? "meter.yours" : "meter.sold",
                    GaugeMath.compact(meter.credit())), meter.unpaid() ? GridScreenKit.FAILURE : GridScreenKit.STABLE);
            if (owner || customer) {
                button(LEFT, 117, WIDTH, 11, tr("meter.cancel"), true,
                        MenuButtons.encode(PowerMeterBlockEntity.ACTION_CANCEL, 0), tr("meter.cancel.tip"));
            }
        }
    }

    private void starter(BackupStarterBlockEntity starter) {
        text(LEFT, 20, tr(starter.running() ? "starter.running" : "starter.ready"),
                starter.running() ? GridScreenKit.AMBER : GridScreenKit.STABLE);
        text(LEFT, 33, tr("starter.generators", starter.present(), BackupStarterBlockEntity.MAX_GENERATORS),
                GridScreenKit.VALUE);
        explain(LEFT, 32, WIDTH, 10, tr("starter.generators.tip"));
        button(LEFT, 46, WIDTH, 14, tr("starter.find"), true, MenuButtons.encode(BackupStarterBlockEntity.ACTION_FIND, 0),
                tr("starter.find.tip", CityConfig.starterRadius()));
        text(LEFT, 68, tr("starter.stop", starter.stopAt()), GridScreenKit.VALUE);
        int span = 100 - BackupStarterBlockEntity.LEAST_STOP;
        GridScreenKit.slider(this.g, this.leftPos, this.topPos, LEFT, 81, WIDTH,
                (starter.stopAt() - BackupStarterBlockEntity.LEAST_STOP) * 1000 / span, GridScreenKit.ENERGY);
        int wanted = BackupStarterBlockEntity.LEAST_STOP
                + Math.round(GridScreenKit.permilleAt(this.mx, LEFT, WIDTH) * span / 1000.0F);
        zone(6, 77, 130, 12, MenuButtons.encode(BackupStarterBlockEntity.ACTION_STOP_LEVEL, wanted),
                tr("starter.stop.tip"));
        if (!starter.joined()) {
            words(96, tr("unlinked"), GridScreenKit.AMBER);
        }
    }

    private void booster(FieldBoosterBlockEntity booster) {
        text(LEFT, 20, tr(booster.boostedMachines() > 0 ? "booster.boosting" : "booster.idle",
                booster.boostedMachines()), booster.boostedMachines() > 0 ? GridScreenKit.STABLE : GridScreenKit.SUBTLE);
        text(LEFT, 33, tr("booster.picked", booster.shownPicked(), CityConfig.boosterMachines()), GridScreenKit.VALUE);
        words(46, tr("booster.factors", factor(CityConfig.boosterSpeed()), factor(CityConfig.boosterEnergy())),
                GridScreenKit.VALUE);
        explain(LEFT, 45, WIDTH, 20, tr("booster.factors.tip"));
        button(LEFT, 70, WIDTH, 14, tr("booster.find"), true, MenuButtons.encode(FieldBoosterBlockEntity.ACTION_FIND, 0),
                tr("booster.find.tip", CityConfig.boosterRadius()));
        button(LEFT, 89, WIDTH, 14, tr(booster.switchedOn() ? "switch.on" : "switch.off"), true,
                MenuButtons.encode(FieldBoosterBlockEntity.ACTION_SWITCH, 0), tr("booster.switch.tip"));
        if (!booster.joined()) {
            words(108, tr("unlinked"), GridScreenKit.AMBER);
        } else if (!booster.powered() && booster.switchedOn()) {
            words(108, tr("no_power"), GridScreenKit.FAILURE);
        }
    }

    private void streetMain(StreetMainBlockEntity main) {
        text(LEFT, 20, tr("lamps.count", main.lamps(), StreetMainBlockEntity.MAX_LAMPS), GridScreenKit.VALUE);
        text(LEFT, 33, tr("lamps.light." + Math.max(0, Math.min(3, main.light()))),
                main.light() == 3 ? GridScreenKit.STABLE : main.light() == 0 ? GridScreenKit.FAILURE : GridScreenKit.AMBER);
        bar(46, main.light() * 1000 / 3, GridScreenKit.ENERGY);
        words(60, tr("lamps.how", CityConfig.lampRange(), CityConfig.lampEnergy()), GridScreenKit.SUBTLE);
        if (!main.joined()) {
            words(100, tr("unlinked"), GridScreenKit.AMBER);
        }
    }

    private void connection(CityConnectionBlockEntity connection) {
        text(LEFT, 20, tr("connection.held"), GridScreenKit.SUBTLE);
        text(LEFT, 32, tr("amount_of", GaugeMath.compact(connection.shownHeld()),
                GaugeMath.compact(connection.shownCapacity())), GridScreenKit.VALUE);
        bar(44, permille(connection.shownHeld(), connection.shownCapacity()), GridScreenKit.ENERGY);
        words(58, tr("connection.how"), GridScreenKit.SUBTLE);
    }

    // --- pieces -----------------------------------------------------------------------------------

    private static Component tr(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    private static String id(Enum<?> value) {
        return value.name().toLowerCase(java.util.Locale.ROOT);
    }

    private static Component rank(DistrictPriority priority) {
        return Component.literal(Integer.toString(priority.ordinal() + 1));
    }

    private static String factor(int permille) {
        return permille % 1000 == 0 ? Integer.toString(permille / 1000)
                : String.format(java.util.Locale.ROOT, "%.1f", permille / 1000.0);
    }

    private static int permille(long part, long whole) {
        return whole <= 0L ? 0 : (int) Math.max(0L, Math.min(1000L, Math.round(1000.0 * part / whole)));
    }

    private static int colour(GridStage stage) {
        return switch (stage) {
            case NORMAL -> GridScreenKit.STABLE;
            case WARNING -> GridScreenKit.AMBER;
            case SHEDDING -> GridScreenKit.HOT;
            case BLACKOUT -> GridScreenKit.FAILURE;
        };
    }

    private void stageLine(int y, GridStage stage) {
        text(LEFT, y, Component.translatable("neropower.grid.stage." + id(stage)), colour(stage));
    }

    private void text(int x, int y, Component line, int colour) {
        this.g.text(this.font, line, this.leftPos + x, this.topPos + y, colour, false);
    }

    private void right(int edge, int y, Component line, int colour) {
        text(edge - this.font.width(line), y, line, colour);
    }

    private void centred(int y, Component line, int colour) {
        text(LEFT + (WIDTH - this.font.width(line)) / 2, y, line, colour);
    }

    /** Words over as many lines as they need. */
    private void words(int y, Component line, int colour) {
        int at = this.topPos + y;
        for (net.minecraft.util.FormattedCharSequence part : this.font.split(line, WIDTH)) {
            this.g.text(this.font, part, this.leftPos + LEFT, at, colour, false);
            at += 9;
        }
    }

    private Component fit(Component line, int width) {
        if (this.font.width(line) <= width) {
            return line;
        }
        return Component.literal(this.font.plainSubstrByWidth(line.getString(), width - this.font.width("...")) + "...");
    }

    private void bar(int y, int permille, int colour) {
        GridScreenKit.hbar(this.g, this.leftPos, this.topPos, LEFT, y, WIDTH, 5, permille, colour);
    }

    private void button(int x, int y, int w, int h, Component label, boolean enabled, int id, Component... tip) {
        GridScreenKit.button(this.g, this.font, this.leftPos, this.topPos, x, y, w, h, fit(label, w - 2), enabled,
                GridScreenKit.in(this.mx, this.my, x, y, w, h));
        zone(x, y, w, h, enabled ? id : -1, tip);
    }

    private void explain(int x, int y, int w, int h, Component... tip) {
        zone(x, y, w, h, -1, tip);
    }

    private void zone(int x, int y, int w, int h, int id, Component... tip) {
        this.drawing.add(new Zone(x, y, w, h, id, tip));
    }

    private Zone at(int x, int y) {
        for (Zone zone : this.zones) {
            if (GridScreenKit.in(x, y, zone.x, zone.y, zone.w, zone.h)) {
                return zone;
            }
        }
        return null;
    }

    @Override
    protected void readoutTooltip(List<Component> lines, int x, int y) {
        Zone zone = at(x, y);
        if (zone != null) {
            for (Component line : zone.tip) {
                lines.add(line);
            }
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
        Zone zone = at((int) mouseX - this.leftPos, (int) mouseY - this.topPos);
        if (zone != null && zone.id >= 0) {
            if (this.minecraft != null && this.minecraft.gameMode != null) {
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, zone.id);
            }
            return true;
        }
        //? if >=1.21.9 {
        return super.mouseClicked(mouseButtonEvent, doubleClick);
        //?} else {
        /*return super.mouseClicked(mouseX, mouseY, button);
        *///?}
    }
}
