package za.co.neroland.neropower.map;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

import org.junit.jupiter.api.Test;

//? if <1.20.5 {
/*import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
*///?}
import net.minecraft.core.BlockPos;

import za.co.neroland.nerolandcore.link.LinkAlert;
import za.co.neroland.nerolandcore.map.MapAlert;
import za.co.neroland.nerolandcore.map.MapAlerts;
import za.co.neroland.neropower.failure.FailureStage;

/** The located failure alert rule: when it is raised, replaced and cleared, what it carries and who gets it. */
class NeroPowerMapAlertsTest {

    //? if <1.20.5 {
    /*static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }
    *///?}

    static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-0000000000a1");

    @Test
    void raisedWhileUnstableOrWorseAndClearedBelow() {
        assertEquals(NeroPowerMapAlerts.Change.NONE, NeroPowerMapAlerts.change(FailureStage.STABLE, FailureStage.WARNING));
        assertEquals(NeroPowerMapAlerts.Change.NONE, NeroPowerMapAlerts.change(FailureStage.WARNING, FailureStage.STABLE));
        assertEquals(NeroPowerMapAlerts.Change.RAISE, NeroPowerMapAlerts.change(FailureStage.WARNING, FailureStage.UNSTABLE));
        assertEquals(NeroPowerMapAlerts.Change.RAISE, NeroPowerMapAlerts.change(FailureStage.UNSTABLE, FailureStage.FAILURE));
        assertEquals(NeroPowerMapAlerts.Change.RAISE, NeroPowerMapAlerts.change(FailureStage.FAILURE, FailureStage.UNSTABLE),
                "falling back to UNSTABLE replaces the CRITICAL alert with a WARN");
        assertEquals(NeroPowerMapAlerts.Change.CLEAR, NeroPowerMapAlerts.change(FailureStage.UNSTABLE, FailureStage.WARNING));
        assertEquals(NeroPowerMapAlerts.Change.CLEAR, NeroPowerMapAlerts.change(FailureStage.FAILURE, FailureStage.STABLE));
        for (FailureStage stage : FailureStage.values()) {
            assertEquals(NeroPowerMapAlerts.Change.NONE, NeroPowerMapAlerts.change(stage, stage));
        }
    }

    @Test
    void theAlertCarriesTheMachinesPlaceAndTheStage() {
        BlockPos pos = new BlockPos(10, 64, -7);
        MapAlert unstable = NeroPowerMapAlerts.alert("failure_ab12", NeroPowerMapLayersTest.OVERWORLD, pos,
                FailureStage.UNSTABLE);
        MapAlert failed = NeroPowerMapAlerts.alert("failure_ab12", NeroPowerMapLayersTest.OVERWORLD, pos,
                FailureStage.FAILURE);
        assertEquals(LinkAlert.Severity.WARN, unstable.severity());
        assertEquals(LinkAlert.Severity.CRITICAL, failed.severity());
        assertEquals("neropower", failed.moduleId());
        assertEquals(List.of(10, 64, -7), List.of(failed.x(), failed.y(), failed.z()));
        assertEquals(MapAlert.MAX_TTL, failed.ttlSeconds());
        assertEquals("map.alert.neropower.failed", failed.label().text());
        assertEquals("map.alert.neropower.unstable", unstable.label().text());
    }

    @Test
    void onlyTheGivenOwnerIsAddressed() {
        List<UUID> raisedFor = new ArrayList<>();
        List<UUID> clearedFor = new ArrayList<>();
        BiConsumer<UUID, MapAlert> onRaise = (who, alert) -> raisedFor.add(who);
        BiConsumer<UUID, MapAlerts.Cleared> onClear = (who, cleared) -> clearedFor.add(who);
        MapAlerts.onAlert(onRaise);
        MapAlerts.onCleared(onClear);
        try {
            BlockPos pos = new BlockPos(1, 2, 3);
            NeroPowerMapAlerts.apply(NeroPowerMapAlerts.Change.RAISE, OWNER, NeroPowerMapLayersTest.OVERWORLD, pos,
                    "failure_01", FailureStage.FAILURE);
            NeroPowerMapAlerts.apply(NeroPowerMapAlerts.Change.NONE, OWNER, NeroPowerMapLayersTest.OVERWORLD, pos,
                    "failure_01", FailureStage.WARNING);
            NeroPowerMapAlerts.apply(NeroPowerMapAlerts.Change.CLEAR, OWNER, NeroPowerMapLayersTest.OVERWORLD, pos,
                    "failure_01", FailureStage.STABLE);
        } finally {
            MapAlerts.removeAlertListener(onRaise);
            MapAlerts.removeClearedListener(onClear);
        }
        assertEquals(List.of(OWNER), raisedFor);
        assertEquals(List.of(OWNER), clearedFor);
    }
}
