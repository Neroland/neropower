package za.co.neroland.neropower.city;

import za.co.neroland.nerolandcore.config.ConfigValue;

import za.co.neroland.neropower.config.NeroPowerConfig;

/** Server settings of power grids: substations, meters, boosters and street lights. */
public final class CityConfig {

    private static final ConfigValue<Boolean> BLACKOUTS = NeroPowerConfig.schema().bool(
            "gridBlackouts", true, true, "cut districts off when a grid runs short; off = a short grid only slows down");
    private static final ConfigValue<Integer> WARN_SECONDS = NeroPowerConfig.schema().intRange(
            "gridWarnSeconds", 300, 30, 86_400, true, "a grid warns when its reserve lasts less than this many seconds");
    private static final ConfigValue<Integer> SHED_SECONDS = NeroPowerConfig.schema().intRange(
            "gridShedSeconds", 120, 10, 86_400, true, "a grid starts switching districts off when its reserve lasts less than this many "
            + "seconds");
    private static final ConfigValue<Integer> SUBSTATION_CAPACITY = NeroPowerConfig.schema().intRange(
            "substationCapacity", 500_000, 10_000, 1_000_000_000, true, "NE a Substation holds itself");
    private static final ConfigValue<Integer> SUBSTATION_MAX_IO = NeroPowerConfig.schema().intRange(
            "substationMaxIo", 200_000, 1_000, 100_000_000, true, "most NE/t a Substation moves in or out");
    private static final ConfigValue<Integer> FEEDER_MAX_RATE = NeroPowerConfig.schema().intRange(
            "gridFeederMaxRate", 20_000, 100, 10_000_000, true, "most NE/t one Grid Feeder gives its district");
    private static final ConfigValue<Integer> LINK_RANGE = NeroPowerConfig.schema().intRange(
            "gridLinkRange", 128, 8, 512, true, "blocks between a Grid Board, Field Booster, Street Main or Backup Starter and "
            + "the grid it is linked to");
    private static final ConfigValue<Integer> METER_MAX_RATE = NeroPowerConfig.schema().intRange(
            "powerMeterMaxRate", 50_000, 100, 10_000_000, true, "most NE/t through a Power Meter");
    private static final ConfigValue<Boolean> METER_SALES = NeroPowerConfig.schema().bool(
            "powerMeterSales", true, true, "players may sell power through a Power Meter (needs NeroEconomy)");
    private static final ConfigValue<Integer> BOOSTER_RADIUS = NeroPowerConfig.schema().intRange(
            "fieldBoosterRadius", 8, 1, 16, true, "blocks around a Field Booster whose machines it speeds up");
    private static final ConfigValue<Integer> BOOSTER_MACHINES = NeroPowerConfig.schema().intRange(
            "fieldBoosterMachines", 64, 1, 256, true, "most machines one Field Booster speeds up");
    private static final ConfigValue<Integer> BOOSTER_SPEED = NeroPowerConfig.schema().intRange(
            "fieldBoosterSpeedPermille", 2_000, 1_000, 4_000, true, "speed of a boosted machine, 1000 = normal");
    private static final ConfigValue<Integer> BOOSTER_ENERGY = NeroPowerConfig.schema().intRange(
            "fieldBoosterEnergyPermille", 4_000, 1_000, 16_000, true, "energy use of a boosted machine, 1000 = normal");
    private static final ConfigValue<Integer> BOOSTER_UPKEEP = NeroPowerConfig.schema().intRange(
            "fieldBoosterUpkeep", 200, 0, 1_000_000, true, "NE/t a Field Booster takes from its district for itself");
    private static final ConfigValue<Integer> STARTER_RADIUS = NeroPowerConfig.schema().intRange(
            "backupStarterRadius", 8, 1, 16, true, "blocks around a Backup Starter in which it finds generators");
    private static final ConfigValue<Integer> LAMP_RANGE = NeroPowerConfig.schema().intRange(
            "streetMainRange", 48, 4, 128, true, "blocks between a Street Lamp and its Street Main");
    private static final ConfigValue<Integer> LAMP_ENERGY = NeroPowerConfig.schema().intRange(
            "streetLampEnergy", 2, 0, 1_000, true, "NE/t one Street Lamp uses");
    private static final ConfigValue<Integer> CONNECTION_CAPACITY = NeroPowerConfig.schema().intRange(
            "cityConnectionCapacity", 250_000, 1_000, 100_000_000, true, "NE a City Connection holds for its colony");

    private CityConfig() {
    }

    /** Class-load trigger — call before {@code NeroPowerConfig.load()}. */
    public static void init() {
    }

    public static boolean blackouts() {
        return BLACKOUTS.get();
    }

    public static int warnSeconds() {
        return WARN_SECONDS.get();
    }

    public static int shedSeconds() {
        return SHED_SECONDS.get();
    }

    public static int substationCapacity() {
        return SUBSTATION_CAPACITY.get();
    }

    public static int substationMaxIo() {
        return SUBSTATION_MAX_IO.get();
    }

    public static int feederMaxRate() {
        return FEEDER_MAX_RATE.get();
    }

    public static int linkRange() {
        return LINK_RANGE.get();
    }

    public static int meterMaxRate() {
        return METER_MAX_RATE.get();
    }

    public static boolean meterSales() {
        return METER_SALES.get();
    }

    public static int boosterRadius() {
        return BOOSTER_RADIUS.get();
    }

    public static int boosterMachines() {
        return BOOSTER_MACHINES.get();
    }

    public static int boosterSpeed() {
        return BOOSTER_SPEED.get();
    }

    public static int boosterEnergy() {
        return BOOSTER_ENERGY.get();
    }

    public static int starterRadius() {
        return STARTER_RADIUS.get();
    }

    public static int lampRange() {
        return LAMP_RANGE.get();
    }

    public static int lampEnergy() {
        return LAMP_ENERGY.get();
    }

    public static int connectionCapacity() {
        return CONNECTION_CAPACITY.get();
    }

    public static int boosterUpkeep() {
        return BOOSTER_UPKEEP.get();
    }
}
