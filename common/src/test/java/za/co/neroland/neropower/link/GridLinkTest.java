package za.co.neroland.neropower.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Arrays;

import com.google.gson.JsonObject;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import za.co.neroland.neropower.city.DistrictPriority;
import za.co.neroland.neropower.city.GridLadder;
import za.co.neroland.neropower.city.GridStage;
import za.co.neroland.neropower.city.GridView;

/** The app's picture of a power grid: numbers for its districts, never a name somebody typed. */
class GridLinkTest {

    @Test
    @DisplayName("a grid lists the districts it has, by slot, without their names")
    void districtsWithoutNames() {
        GridView.Line[] lines = new GridView.Line[GridLadder.MAX_DISTRICTS];
        Arrays.fill(lines, GridView.Line.NONE);
        lines[2] = new GridView.Line(true, true, true, DistrictPriority.ESSENTIAL, 0, "Alex's house", 300L, 0L);
        JsonObject out = new JsonObject();
        NeroPowerLinkModule.writeGrid(new GridView(true, GridStage.SHEDDING, 10L, 100L, 5L, 300L, 90, lines), out);
        assertEquals("shedding", out.get("grid").getAsString());
        assertEquals(90, out.get("secondsLeft").getAsInt());
        assertEquals(1, out.getAsJsonArray("districts").size());
        JsonObject district = out.getAsJsonArray("districts").get(0).getAsJsonObject();
        assertEquals(3, district.get("slot").getAsInt());
        assertEquals("essential", district.get("priority").getAsString());
        assertEquals(300L, district.get("demand").getAsLong());
        assertFalse(out.toString().contains("Alex"), out.toString());
    }

    @Test
    @DisplayName("a reserve that is not shrinking has no time left to show")
    void noTimeWhenFull() {
        JsonObject out = new JsonObject();
        NeroPowerLinkModule.writeGrid(GridView.NONE, out);
        assertFalse(out.has("secondsLeft"));
        assertEquals(0, out.getAsJsonArray("districts").size());
    }
}
