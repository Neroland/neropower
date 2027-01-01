package za.co.neroland.neropower.city;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.ValueInput;

/**
 * What a Substation's screen and a Grid Board show: how short the grid is, what it holds, takes in and gives out, and a
 * line for every district. Numbers and district names only.
 */
public record GridView(boolean formed, GridStage stage, long reserve, long capacity, long supply, long demand,
        int seconds, Line[] districts) {

    /** One district. {@code name} is empty for a preset name. */
    public record Line(boolean present, boolean on, boolean cut, DistrictPriority priority, int preset, String name,
            long demand, long flow) {

        public static final Line NONE =
                new Line(false, false, false, DistrictPriority.NORMAL, 0, "", 0L, 0L);
    }

    public static final GridView NONE = new GridView(false, GridStage.NORMAL, 0, 0, 0, 0, GridLadder.NEVER, none());

    private static Line[] none() {
        Line[] lines = new Line[GridLadder.MAX_DISTRICTS];
        java.util.Arrays.fill(lines, Line.NONE);
        return lines;
    }

    public void write(CompoundTag tag) {
        tag.putBoolean("Formed", this.formed);
        tag.putInt("Stage", this.stage.ordinal());
        tag.putLong("Reserve", this.reserve);
        tag.putLong("ReserveCap", this.capacity);
        tag.putLong("Supply", this.supply);
        tag.putLong("Demand", this.demand);
        tag.putInt("Seconds", this.seconds);
        for (int i = 0; i < this.districts.length; i++) {
            Line line = this.districts[i];
            if (line.present()) {
                tag.putInt("D" + i, 1 | (line.on() ? 2 : 0) | (line.cut() ? 4 : 0)
                        | line.priority().ordinal() << 4 | line.preset() << 8);
                tag.putString("N" + i, line.name());
                tag.putLong("W" + i, line.demand());
                tag.putLong("F" + i, line.flow());
            }
        }
    }

    public static GridView read(ValueInput input) {
        Line[] lines = none();
        for (int i = 0; i < lines.length; i++) {
            int bits = input.getIntOr("D" + i, 0);
            if ((bits & 1) != 0) {
                lines[i] = new Line(true, (bits & 2) != 0, (bits & 4) != 0, DistrictPriority.byId(bits >> 4 & 0xF),
                        bits >> 8 & 0xFF, input.getStringOr("N" + i, ""), input.getLongOr("W" + i, 0L),
                        input.getLongOr("F" + i, 0L));
            }
        }
        return new GridView(input.getBooleanOr("Formed", false), GridStage.byId(input.getIntOr("Stage", 0)),
                input.getLongOr("Reserve", 0L), input.getLongOr("ReserveCap", 0L), input.getLongOr("Supply", 0L),
                input.getLongOr("Demand", 0L), input.getIntOr("Seconds", GridLadder.NEVER), lines);
    }
}
