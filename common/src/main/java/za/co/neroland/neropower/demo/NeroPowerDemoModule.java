package za.co.neroland.neropower.demo;

//? if >=26.3 {
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import za.co.neroland.nerolandcore.demo.DemoBuildContext;
import za.co.neroland.nerolandcore.demo.DemoFootprint;
import za.co.neroland.nerolandcore.demo.DemoModule;
import za.co.neroland.nerolandcore.demo.DemoRegistry;
import za.co.neroland.nerolandcore.sideconfig.Channel;
import za.co.neroland.nerolandcore.sideconfig.SideMode;

import za.co.neroland.nerotech.machine.MachinePreset;
import za.co.neroland.nerotech.machine.NeroTechMachineBlockEntity;

import za.co.neroland.neropower.NeroPowerCommon;
import za.co.neroland.neropower.command.GalleryPlan;
import za.co.neroland.neropower.command.GalleryPlan.Kind;
import za.co.neroland.neropower.command.GalleryPlan.Place;
import za.co.neroland.neropower.command.GalleryPlan.Setup;
import za.co.neroland.neropower.command.GalleryStation;
import za.co.neroland.neropower.multiblock.Cell;
import za.co.neroland.neropower.multiblock.StellaratorShape;
import za.co.neroland.neropower.storage.SmesControllerBlockEntity;

// NeroPower's exhibit in a Neroland Core Nero Mods Demo world: eight stops facing the path through the middle of the
// plot. North: a steam reactor with its turbine, a Storage Ring and the small generators and a town on its own grid. South: a beam line, a Load
// Bank heating a Stirling Generator, spent fuel under water and a Stellarator. Every machine is a gallery exhibit: no owner, no
// radiation, no meltdown. Every generator feeds a Load Bank, so nothing stops because it is full.
public final class NeroPowerDemoModule implements DemoModule {

    private static final DemoFootprint FOOTPRINT = DemoFootprint.of(52, 34);

    private static final long RING_CHARGE = 700_000_000L;

    private static final String NP = "neropower:";
    private static final String RADIATOR = "nerotech:radiator";
    private static final String ENDLESS = "nerolandcore:creative_battery";
    private static final String POST = NP + "fission_casing";

    private final List<Place> places = new ArrayList<>();
    private final List<Setup> setups = new ArrayList<>();

    public static void register() {
        try {
            DemoRegistry.register(new NeroPowerDemoModule());
        } catch (RuntimeException | LinkageError e) {
            NeroPowerCommon.LOGGER.warn("[NeroPower] demo module not registered: {}", e.getClass().getSimpleName());
        }
    }

    @Override
    public String modId() {
        return NeroPowerCommon.MOD_ID;
    }

    @Override
    public Component displayName() {
        return Component.translatable("demo.neropower.name");
    }

    @Override
    public Identifier icon() {
        return Identifier.fromNamespaceAndPath(NeroPowerCommon.MOD_ID, "textures/item/fuel_rod.png");
    }

    @Override
    public DemoFootprint footprint() {
        return FOOTPRINT;
    }

    @Override
    public List<Component> guide() {
        return List.of(Component.translatable("demo.neropower.guide.1"),
                Component.translatable("demo.neropower.guide.2"),
                Component.translatable("demo.neropower.guide.3"));
    }

    @Override
    public void build(DemoBuildContext ctx) {
        this.places.clear();
        this.setups.clear();
        reactor();
        storageRing();
        smallGenerators();
        beams();
        heat();
        spentFuel();
        grid();
        stellarator();
        GalleryStation.placeExhibit(ctx.level(), ctx.origin(), this.places, this.setups);
        // The slow preset makes the six rods last longer.
        if (ctx.level().getBlockEntity(ctx.at(11, 4, 10)) instanceof NeroTechMachineBlockEntity core) {
            core.setPreset(MachinePreset.ECO);
        }
        // The ring only takes a little power each tick, so it starts part charged.
        if (ctx.level().getBlockEntity(ctx.at(21, 1, 11)) instanceof SmesControllerBlockEntity ring) {
            ring.core().load(RING_CHARGE, 0, 0, false);
            ring.setChanged();
        }
        // The coolant column above the ring controller tops it up for hours.
        if (ctx.level().getBlockEntity(ctx.at(21, 2, 11)) instanceof NeroTechMachineBlockEntity tank) {
            tank.sideConfig().setModeAbsolute(Channel.FLUID, Direction.DOWN, SideMode.PUSH);
            tank.setChanged();
        }
        sign(ctx, "reactor", 9, 5, 13);
        sign(ctx, "ring", 21, 4, 13);
        sign(ctx, "small", 32, 4, 12);
        sign(ctx, "beams", 11, 4, 21);
        sign(ctx, "heat", 25, 4, 22);
        sign(ctx, "waste", 33, 4, 22);
        sign(ctx, "grid", 44, 5, 12);
        sign(ctx, "stellarator", 44, 5, 20);
    }

    private static void sign(DemoBuildContext ctx, String stop, int x, int y, int z) {
        ctx.guide(ctx.at(x, y, z), List.of(Component.translatable("demo.neropower." + stop + ".title"),
                Component.translatable("demo.neropower." + stop + ".try")));
    }

    // --- stops ---------------------------------------------------------------------------------------

    // The gallery's Unit 1 turned a quarter, so the core, the bank and its load face the path from the north:
    // a 7x7x7 reactor in steam mode, a length-8 turbine, the condensate return, a battery bank and a load.
    private void reactor() {
        pad(2, 2, 15, 14);
        for (int x = 8; x <= 14; x++) {
            for (int y = 1; y <= 7; y++) {
                for (int z = 4; z <= 10; z++) {
                    if (x == 8 || x == 14 || y == 1 || y == 7 || z == 4 || z == 10) {
                        put(x, y, z, POST);
                    }
                }
            }
        }
        put(11, 2, 10, NP + "reactor_control_computer", "facing", "south");
        put(8, 3, 7, NP + "reactor_steam_port", "facing", "west");
        put(8, 6, 5, NP + "reactor_steam_port", "facing", "west");
        put(13, 2, 5, NP + "control_rod_assembly");
        put(13, 2, 9, NP + "control_rod_assembly");
        controller(11, 4, 10, "fission_core", "south");
        setup(8, 6, 5, Kind.FLUID, "minecraft:water", 16_000);
        setup(11, 4, 10, Kind.ITEMS, NP + "fuel_rod", 6);
        setup(11, 4, 10, Kind.STEAM_MODE, "", 0);
        setup(11, 2, 10, Kind.AUTO_SCRAM, "", 700);

        for (int x = 3; x <= 7; x++) {
            for (int y = 1; y <= 5; y++) {
                for (int z = 3; z <= 10; z++) {
                    if (x == 3 || x == 7 || y == 1 || y == 5 || z == 3 || z == 10) {
                        put(x, y, z, NP + "turbine_shroud");
                    }
                }
            }
        }
        String[] vanes = {"steel", "cindersteel", "superconducting", "none", "none", "none"};
        for (int i = 0; i < 6; i++) {
            int z = 9 - i;
            put(5, 3, z, NP + "turbine_spindle", "axis", "z", "vanes", vanes[i]);
            for (int x = 4; x <= 6 && i >= 3; x++) {
                for (int y = 2; y <= 4; y++) {
                    if (x != 5 || y != 3) {
                        put(x, y, z, NP + "turbine_stator", "axis", "z", "winding", "tier" + (i - 2));
                    }
                }
            }
        }
        put(7, 3, 7, NP + "turbine_steam_port", "port_mode", "inlet", "facing", "east");
        put(6, 5, 5, NP + "turbine_steam_port", "port_mode", "exhaust", "facing", "east");
        controller(5, 3, 10, "turbine_helm", "south");
        setup(5, 3, 10, Kind.ITEMS, NP + "governor_module", 1);

        put(6, 6, 5, NP + "condenser", "facing", "west");
        put(7, 6, 5, "nerolandcore:fluid_tank");
        put(6, 6, 6, RADIATOR);
        put(6, 6, 4, RADIATOR);
        put(6, 7, 5, RADIATOR);

        // The bank passes the turbine's power straight on to the load beside it.
        put(5, 1, 11, NP + "battery_cell_advanced");
        put(5, 2, 11, NP + "battery_cell_elite");
        controller(5, 3, 11, "battery_bank_controller", "south");
        load(6, 3, 11, "south", 1_000);
        put(7, 3, 11, RADIATOR);
        post(6, 11, 2);
        post(7, 11, 2);
    }

    // A 7x7 Storage Ring kept full by an endless battery under its controller, with a load inside the ring and a
    // column of coolant on top.
    private void storageRing() {
        pad(17, 4, 25, 13);
        for (int x = 18; x <= 24; x++) {
            for (int z = 5; z <= 11; z++) {
                if ((x == 18 || x == 24 || z == 5 || z == 11) && !(x == 21 && z == 11)) {
                    put(x, 1, z, NP + "smes_coil");
                }
            }
        }
        put(21, 0, 11, ENDLESS);
        controller(21, 1, 11, "smes_controller", "south");
        setup(21, 1, 11, Kind.FLUID, "#nerotech:cryo_coolant", 8_000);
        for (int y = 2; y <= 5; y++) {
            put(21, y, 11, "nerotech:process_tank");
        }
        setup(21, 2, 11, Kind.FLUID, "#nerotech:cryo_coolant", 64_000);
        load(21, 1, 10, "north", 1_000);
        put(21, 1, 9, RADIATOR);
        put(21, 1, 12, NP + "power_monitor", "facing", "south");
    }

    // A radioisotope generator and a betavoltaic cell sharing a load, then a flywheel and a surge bank
    // giving their power to a load between them.
    private void smallGenerators() {
        pad(28, 9, 36, 13);
        post(29, 11, 1);
        post(30, 11, 1);
        post(31, 11, 1);
        put(29, 2, 11, NP + "radioisotope_generator", "facing", "south");
        setup(29, 2, 11, Kind.ITEMS, NP + "isotope_pellet", 1);
        load(30, 2, 11, "south", 1_000);
        put(31, 2, 11, NP + "betavoltaic_cell", "facing", "south");
        setup(31, 2, 11, Kind.ITEMS, NP + "beta_capsule", 1);
        for (int x : new int[] {33, 35}) {
            post(x, 11, 1);
            put(x, 1, 10, POST);
            put(x, 2, 10, ENDLESS);
        }
        post(34, 11, 1);
        load(34, 2, 11, "south", 1_000);
        put(33, 2, 11, NP + "momentum_wheel", "facing", "south");
        put(35, 2, 11, NP + "surge_bank", "facing", "south");
    }

    // Two beams meet in a splitter, whose lens shares them between two receivers, each over a load. The beams run at y 4,
    // over the visitor's head and never across the path.
    private void beams() {
        pad(3, 21, 19, 31);
        int y = 4;
        for (int[] at : new int[][] {{4, 23}, {5, 23}, {17, 23}, {18, 23}, {11, 30}}) {
            post(at[0], at[1], 3);
        }
        put(4, y, 23, ENDLESS);
        put(5, y, 23, NP + "beam_transmitter", "facing", "south");
        put(18, y, 23, ENDLESS);
        put(17, y, 23, NP + "beam_transmitter", "facing", "south");
        put(11, y, 30, NP + "beam_splitter", "facing", "north");
        for (int x : new int[] {4, 18}) {
            post(x, 30, 2);
            load(x, 3, 30, "north", 200);
            put(x, 3, 31, RADIATOR);
            put(x, y, 30, NP + "beam_receiver", "facing", x == 4 ? "east" : "west");
        }
        link(5, 23, Kind.BEAM_LINK, 11, 30, 0);
        link(17, 23, Kind.BEAM_LINK, 11, 30, 0);
        setup(11, y, 30, Kind.ITEMS, "nerotech:quartz_focus_lens", 1);
        link(11, 30, Kind.SPLITTER_LINK, 4, 30, 500);
        link(11, 30, Kind.SPLITTER_LINK, 18, 30, 500);
    }

    // A Load Bank turned hot by an endless battery, a Stirling Generator on that heat, and a second load that takes
    // what the generator makes.
    private void heat() {
        pad(22, 21, 28, 25);
        for (int x = 23; x <= 27; x++) {
            post(x, 23, 1);
        }
        put(23, 2, 23, ENDLESS);
        load(24, 2, 23, "north", 2_000);
        put(25, 2, 23, NP + "stirling_generator", "facing", "north");
        put(25, 2, 24, RADIATOR);
        put(25, 1, 24, POST);
        load(26, 2, 23, "north", 1_000);
        put(27, 2, 23, RADIATOR);
    }

    // Spent fuel cooling under water behind shielding glass, and a sealed cask.
    private void spentFuel() {
        pad(30, 21, 36, 29);
        for (int y = 1; y <= 2; y++) {
            for (int x = 31; x <= 35; x++) {
                for (int z = 23; z <= 27; z++) {
                    boolean ring = x == 31 || x == 35 || z == 23 || z == 27;
                    put(x, y, z, ring ? NP + "shielding_glass" : "minecraft:water");
                }
            }
        }
        put(33, 1, 25, NP + "spent_fuel_pool", "facing", "north");
        setup(33, 1, 25, Kind.ITEMS, NP + "hot_spent_fuel_rod", 2);
        setup(33, 1, 25, Kind.ITEMS, NP + "spent_fuel_rod", 2);
    }

    // One Substation with four districts: a metered load, a booster between two machines, a town connection and a street
    // of lamps. An endless battery keeps the reserve up, so the grid stays calm until a visitor breaks it.
    private void grid() {
        pad(38, 2, 50, 13);
        for (int x = 43; x <= 45; x++) {
            for (int y = 1; y <= 2; y++) {
                for (int z = 8; z <= 9; z++) {
                    if (x != 44 || y != 1 || z != 9) {
                        put(x, y, z, NP + "substation_transformer", "facing", "south");
                    }
                }
            }
        }
        controller(44, 1, 9, "substation", "south");
        put(44, 1, 7, ENDLESS);
        for (int x : new int[] {43, 45}) {
            put(x, 1, 7, NP + "battery_cell_elite");
            setup(x, 1, 7, Kind.CHARGE_PERMILLE, "", 700);
        }
        put(44, 3, 9, NP + "grid_board", "facing", "south");
        gridLink(44, 3, 9, 44, 9);

        feeder(42, 9, "west", "Workshops", 1);
        put(41, 1, 9, NP + "power_meter", "facing", "west");
        load(40, 1, 9, "south", 500);
        put(39, 1, 9, RADIATOR);

        feeder(46, 9, "east", "Factory", 1);
        put(48, 1, 11, NP + "field_booster", "facing", "south");
        gridLink(48, 1, 11, 46, 9);
        for (int x : new int[] {47, 49}) {
            put(x, 1, 11, "nerotech:ore_processor", "facing", "south");
            this.setups.add(new Setup(48, 1, 11, Kind.GRID_MACHINE, "", 0, new int[] {x, 1, 11}));
        }

        feeder(46, 8, "east", "Town", 0);
        put(49, 1, 7, NP + "city_connection", "facing", "south");
        gridLink(49, 1, 7, 46, 8);

        feeder(42, 8, "west", "Streets", 2);
        put(39, 1, 11, NP + "street_main", "facing", "south");
        gridLink(39, 1, 11, 42, 8);
        for (int[] at : new int[][] {{38, 13}, {50, 13}, {38, 2}, {50, 2}}) {
            for (int y = 1; y <= 3; y++) {
                put(at[0], y, at[1], NP + "street_lamp", "top", y == 3 ? "true" : "false");
            }
        }

        put(41, 1, 12, NP + "backup_starter", "facing", "south");
        gridLink(41, 1, 12, 44, 9);
        put(42, 1, 12, NP + "fuel_cell", "facing", "south");
        this.setups.add(new Setup(41, 1, 12, Kind.GRID_MACHINE, "", 0, new int[] {42, 1, 12}));
    }

    // The smallest Stellarator, burning for show: as an exhibit it takes nothing and gives nothing.
    private void stellarator() {
        pad(38, 20, 50, 32);
        for (StellaratorShape.Part part : StellaratorShape.plan(0).parts()) {
            if (part.cell() != Cell.STELLARATOR_CORE) {
                put(44 + part.dx(0, -1), 2 + part.up(), 22 + part.dz(0, -1),
                        NP + (part.cell() == Cell.STELLARATOR_COIL ? "stellarator_coil" : "stellarator_vessel"));
            }
        }
        controller(44, 2, 22, "stellarator_core", "north");
        setup(44, 2, 22, Kind.STELLARATOR, "", 0);
    }

    private void feeder(int x, int z, String facing, String name, int priority) {
        put(x, 1, z, NP + "grid_feeder", "facing", facing);
        setup(x, 1, z, Kind.DISTRICT, name, priority);
    }

    private void gridLink(int x, int y, int z, int toX, int toZ) {
        this.setups.add(new Setup(x, y, z, Kind.GRID_LINK, "", 0, new int[] {toX, 1, toZ}));
    }

    // --- plan helpers --------------------------------------------------------------------------------

    private void put(int x, int y, int z, String id, String... props) {
        this.places.add(new Place(x, y, z, id, map(props), GalleryPlan.PHASE_PARTS));
    }

    private void controller(int x, int y, int z, String id, String facing) {
        this.places.add(new Place(x, y, z, NP + id, map("facing", facing), GalleryPlan.PHASE_CONTROLLERS));
    }

    private static Map<String, String> map(String... props) {
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = 0; i + 1 < props.length; i += 2) {
            out.put(props[i], props[i + 1]);
        }
        return out;
    }

    private void load(int x, int y, int z, String facing, int rate) {
        put(x, y, z, NP + "load_bank", "facing", facing);
        setup(x, y, z, Kind.LOAD_RATE, "", rate);
    }

    // Shielding Block under a stop, so each one reads as its own bay.
    private void pad(int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                put(x, 0, z, NP + "shielding_block");
            }
        }
    }

    private void post(int x, int z, int top) {
        for (int y = 1; y <= top; y++) {
            put(x, y, z, POST);
        }
    }

    private void setup(int x, int y, int z, Kind kind, String arg, long count) {
        this.setups.add(new Setup(x, y, z, kind, arg, count, null));
    }

    private void link(int x, int z, Kind kind, int toX, int toZ, long share) {
        this.setups.add(new Setup(x, 4, z, kind, "", share, new int[] {toX, 4, toZ}));
    }
}
//?}
