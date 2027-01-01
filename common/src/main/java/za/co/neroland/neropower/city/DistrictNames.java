package za.co.neroland.neropower.city;

import net.minecraft.network.chat.Component;

/** District names: a dozen ready ones, or a name a player wrote on a Name Tag. */
public final class DistrictNames {

    /** Longest name a Name Tag gives a district. */
    public static final int MAX_LENGTH = 20;

    private static final String[] PRESETS = {"homes", "harbour", "smelters", "workshops", "farms", "mines", "market",
            "spaceport", "laboratory", "lights", "trains", "defence"};

    private DistrictNames() {
    }

    public static int count() {
        return PRESETS.length;
    }

    /** What to show for a district: the written name, else the ready one. */
    public static Component of(int preset, String name) {
        return name.isEmpty() ? Component.translatable("neropower.district." + PRESETS[Math.floorMod(preset, PRESETS.length)])
                : Component.literal(name);
    }

    /** A written name without control and formatting characters, cut to {@link #MAX_LENGTH}. */
    public static String clean(String raw) {
        StringBuilder out = new StringBuilder();
        raw.codePoints().filter(c -> !Character.isISOControl(c) && c != 0xA7
                && Character.getType(c) != Character.FORMAT).forEach(out::appendCodePoint);
        String name = out.toString().strip();
        if (name.codePointCount(0, name.length()) > MAX_LENGTH) {
            name = name.substring(0, name.offsetByCodePoints(0, MAX_LENGTH)).strip();
        }
        return name;
    }
}
