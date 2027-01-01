package za.co.neroland.neropower.stellarator;

import za.co.neroland.nerolandcore.config.ConfigValue;

import za.co.neroland.neropower.config.NeroPowerConfig;

/** Settings of the Stellarator. Every size has its own output, start charge and appetite. */
public final class StellaratorConfig {

    private static final ConfigValue<Integer> OUTPUT_SMALL = output("Small", 8_000, 11);
    private static final ConfigValue<Integer> OUTPUT_MEDIUM = output("Medium", 16_000, 15);
    private static final ConfigValue<Integer> OUTPUT_LARGE = output("Large", 32_000, 19);
    private static final ConfigValue<Integer> CHARGE_SMALL = charge("Small", 5_000_000, 11);
    private static final ConfigValue<Integer> CHARGE_MEDIUM = charge("Medium", 12_000_000, 15);
    private static final ConfigValue<Integer> CHARGE_LARGE = charge("Large", 30_000_000, 19);
    private static final ConfigValue<Integer> CHARGE_SECONDS = NeroPowerConfig.schema().intRange(
            "stellaratorChargeSeconds", 180, 5, 3_600, true, "shortest time in seconds to charge a Stellarator's coils");
    private static final ConfigValue<Integer> CLIMB_SECONDS = NeroPowerConfig.schema().intRange(
            "stellaratorClimbSeconds", 600, 1, 7_200, true, "seconds a Stellarator needs from a quarter to full output");
    private static final ConfigValue<Integer> COOLANT = NeroPowerConfig.schema().intRange(
            "stellaratorCoolantPerTick", 1, 0, 1_000, true, "mB of Cryo Coolant a tick for the smallest Stellarator; the larger "
            + "ones take two and three times as much");
    private static final ConfigValue<Integer> DEUTERIUM = NeroPowerConfig.schema().intRange(
            "stellaratorDeuteriumPerSecond", 40, 1, 100_000, true, "mB of Deuterium a second for the smallest Stellarator; the "
            + "larger ones take two and three times as much");
    private static final ConfigValue<Integer> HELIUM3 = NeroPowerConfig.schema().intRange(
            "stellaratorHelium3PerSecond", 20, 1, 100_000, true, "mB of Helium-3 a second for the smallest Stellarator; the "
            + "larger ones take two and three times as much");

    private StellaratorConfig() {
    }

    private static ConfigValue<Integer> output(String size, int value, int width) {
        return NeroPowerConfig.schema().intRange("stellaratorOutput" + size, value, 1, 10_000_000, true,
                "NE/t of a " + width + " wide Stellarator at full output");
    }

    private static ConfigValue<Integer> charge(String size, int value, int width) {
        return NeroPowerConfig.schema().intRange("stellaratorCharge" + size, value, 1_000, 2_000_000_000, true,
                "NE that charge the coils of a " + width + " wide Stellarator before its plasma can light");
    }

    /** Class-loads the settings before the config file is read. */
    public static void init() {
    }

    /** What a ring of this size (0 to 2) makes and takes. */
    public static StellaratorCore.Numbers numbers(int size) {
        int factor = Math.max(0, Math.min(2, size)) + 1;
        ConfigValue<Integer> output = factor == 1 ? OUTPUT_SMALL : factor == 2 ? OUTPUT_MEDIUM : OUTPUT_LARGE;
        ConfigValue<Integer> charge = factor == 1 ? CHARGE_SMALL : factor == 2 ? CHARGE_MEDIUM : CHARGE_LARGE;
        return new StellaratorCore.Numbers(output.get(), charge.get(), CHARGE_SECONDS.get() * 20,
                CLIMB_SECONDS.get() * 20, COOLANT.get() * factor, DEUTERIUM.get() * factor, HELIUM3.get() * factor);
    }
}
