package za.co.neroland.neropower.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

//? if <1.20.5 {
/*import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
*///?}
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

import za.co.neroland.nerolandcore.map.MapBounds;
import za.co.neroland.nerolandcore.map.MapFieldResult;
import za.co.neroland.nerolandcore.map.MapFlow;
import za.co.neroland.nerolandcore.map.MapLayerConformance;
import za.co.neroland.nerolandcore.map.MapLayerRegistry;
import za.co.neroland.nerolandcore.map.MapLine;
import za.co.neroland.nerolandcore.map.MapViewer;
import za.co.neroland.neropower.beam.BeamStatus;
import za.co.neroland.neropower.fission.ScorchZones;
import za.co.neroland.neropower.link.LinkScope;
import za.co.neroland.neropower.radiation.ContaminationMap;
import za.co.neroland.neropower.radiation.RadiationMath;

/** Core's map-layer conformance fixture over NeroPower's layers, plus the map-vs-link parity test. */
class NeroPowerMapLayersTest {

    //? if <1.20.5 {
    /*static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }
    *///?}

    static final ResourceKey<Level> OVERWORLD =
            ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("minecraft", "overworld"));
    static final ResourceKey<Level> NETHER =
            ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("minecraft", "the_nether"));

    static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    static final UUID STRANGER = UUID.fromString("00000000-0000-4000-8000-0000000000c3");
    static final UUID THIRD = UUID.fromString("00000000-0000-4000-8000-0000000000d4");
    static final long TODAY = 20_000L;

    /** Seeded machines, beam links, zones and contamination in the overworld; handed over unfiltered. */
    static final class Seeded implements NeroPowerMapSource {
        final List<Machine> machines = new ArrayList<>();
        final List<BeamLink> beams = new ArrayList<>();
        final List<ScorchZones.Zone> zones = new ArrayList<>();
        final ContaminationMap contamination = new ContaminationMap();
        boolean radiation = true;

        @Override
        public Collection<Machine> machines(@Nullable MinecraftServer server, ResourceKey<Level> dimension,
                BlockPos around, int radius) {
            return OVERWORLD.equals(dimension) ? machines : List.of();
        }

        @Override
        public Collection<ScorchZones.Zone> scorchZones(@Nullable MinecraftServer server) {
            return zones;
        }

        @Override
        public long today() {
            return TODAY;
        }

        @Override
        public Collection<BeamLink> beams(@Nullable MinecraftServer server, ResourceKey<Level> dimension,
                BlockPos around, int radius) {
            return OVERWORLD.equals(dimension) ? beams : List.of();
        }

        @Override
        public boolean radiationDeclared() {
            return radiation;
        }

        @Override
        @Nullable
        public ContaminationMap contamination(@Nullable MinecraftServer server, ResourceKey<Level> dimension) {
            return radiation && OVERWORLD.equals(dimension) ? contamination : null;
        }
    }

    static NeroPowerMapSource.BeamLink beam(int fx, int tx, String dim, Optional<UUID> owner, BeamStatus status) {
        return new NeroPowerMapSource.BeamLink(new BlockPos(fx, 64, 3), new BlockPos(tx, 64, 3), dim, owner, status);
    }

    static Seeded seeded() {
        Seeded s = new Seeded();
        s.machines.add(new NeroPowerMapSource.Machine(NeroPowerMapSource.Kind.REACTOR, new BlockPos(10, 64, 10),
                Optional.of(OWNER)));
        s.machines.add(new NeroPowerMapSource.Machine(NeroPowerMapSource.Kind.BEAM, new BlockPos(100, 64, 0),
                Optional.of(OWNER)));
        s.machines.add(new NeroPowerMapSource.Machine(NeroPowerMapSource.Kind.BEAM, new BlockPos(12, 64, -5),
                Optional.of(THIRD)));
        s.machines.add(new NeroPowerMapSource.Machine(NeroPowerMapSource.Kind.REACTOR, new BlockPos(-20, 64, 4),
                Optional.empty()));
        s.machines.add(new NeroPowerMapSource.Machine(NeroPowerMapSource.Kind.BEAM, new BlockPos(90, 64, 0),
                Optional.empty()));
        s.beams.add(beam(20, 60, "minecraft:overworld", Optional.of(OWNER), BeamStatus.TRANSMITTING));
        s.beams.add(beam(21, 61, "minecraft:overworld", Optional.of(OWNER), BeamStatus.BLOCKED));
        s.beams.add(beam(22, 62, "minecraft:the_nether", Optional.of(OWNER), BeamStatus.TRANSMITTING));
        s.beams.add(beam(23, 63, "minecraft:overworld", Optional.of(THIRD), BeamStatus.TRANSMITTING));
        s.beams.add(beam(24, 64, "minecraft:overworld", Optional.empty(), BeamStatus.IDLE));
        s.contamination.add(RadiationMath.chunkKey(0, 0), 300);
        s.contamination.add(RadiationMath.chunkKey(2, -1), 1000);
        s.contamination.add(RadiationMath.chunkKey(400, 400), 50);
        s.zones.add(new ScorchZones.Zone("minecraft:overworld", new BlockPos(120, 60, 0), 12, TODAY + 2));
        s.zones.add(new ScorchZones.Zone("minecraft:overworld", new BlockPos(-30, 60, 0), 12, TODAY - 1));
        s.zones.add(new ScorchZones.Zone("minecraft:the_nether", new BlockPos(0, 60, 0), 12, TODAY + 2));
        s.zones.add(new ScorchZones.Zone("minecraft:overworld", new BlockPos(900, 60, 0), 12, TODAY + 2));
        return s;
    }

    static MapViewer at(UUID who, int x, int z) {
        return MapViewer.forTest(who, null, OVERWORLD, new BlockPos(x, 64, z));
    }

    @Test
    void ownerConforms() {
        MapLayerConformance.create(new NeroPowerMapLayers(seeded()))
                .viewers(at(OWNER, 0, 0), at(STRANGER, 4, 0))
                .dimensions(OVERWORLD, NETHER)
                .bounds(MapBounds.around(0, 0, 512))
                .farBounds(MapBounds.around(20_000, 20_000, 256))
                .forbiddenIds(THIRD)
                .expectEntitledSees(NeroPowerMapLayers.POWER, 4)
                .expectEntitledSees(NeroPowerMapLayers.SCORCH_ZONES, 1)
                .verify();
    }

    @Test
    void anotherPlayersOrAnUnownedMachineNeverShows() {
        NeroPowerMapLayers layers = new NeroPowerMapLayers(seeded());
        za.co.neroland.nerolandcore.map.MapLayerRegistry.register(layers);
        var r = za.co.neroland.nerolandcore.map.MapLayerRegistry.query("neropower", at(STRANGER, 0, 0), OVERWORLD,
                MapBounds.around(0, 0, 4_096));
        List<String> ids = new ArrayList<>();
        r.markers().forEach(m -> ids.add(m.layer().getPath() + "/" + m.id()));
        assertEquals(List.of(), ids,
                "a stranger sees no machine at all: not the owner's, not the third player's, not the unowned ones");
        var own = za.co.neroland.nerolandcore.map.MapLayerRegistry.query("neropower", at(OWNER, 0, 0), OVERWORLD,
                MapBounds.around(0, 0, 4_096));
        List<String> mine = new ArrayList<>();
        own.markers().forEach(m -> mine.add(m.layer().getPath() + "/" + m.id()));
        assertEquals(2, mine.size(), "the owner sees their own two machines");
        assertTrue(mine.stream().allMatch(id -> id.startsWith("power/")), "only on the owner layer: " + mine);
        assertTrue(layers.layers().stream().noneMatch(l -> l.id().getPath().equals("power_nearby")),
                "the proximity layer for unowned machines is gone");
        assertEquals(1, r.areas().size(), "live scorch zone in range only; expired, far and other-dimension skipped");
    }

    /** The map shows exactly the viewer's own machines, a subset of what the link module lists. */
    @Test
    void mapAndLinkAgreeOnMachineVisibility() {
        List<Optional<UUID>> owners = List.of(Optional.of(OWNER), Optional.of(THIRD), Optional.empty());
        for (UUID viewer : new UUID[] { OWNER, STRANGER, THIRD }) {
            for (Optional<UUID> owner : owners) {
                boolean map = NeroPowerMapLayers.ownedBy(owner, viewer);
                assertEquals(LinkScope.isOwner(owner, viewer), map);
                assertTrue(!map || LinkScope.visibleTo(owner, viewer), "never on the map but hidden in the link");
            }
        }
        // An erased owner reads as no owner: proximity-only for everyone, owned by nobody.
        Optional<UUID> erased = Optional.empty();
        assertEquals(false, NeroPowerMapLayers.ownedBy(erased, OWNER));
        assertEquals(LinkScope.isOwner(erased, OWNER), NeroPowerMapLayers.ownedBy(erased, OWNER));
    }

    @Test
    void theViewersOwnBeamLinksAreLinesWithTheirFlow() {
        NeroPowerMapLayers layers = new NeroPowerMapLayers(seeded());
        MapLayerRegistry.register(layers);
        var own = MapLayerRegistry.query("neropower", at(OWNER, 0, 0), OVERWORLD, MapBounds.around(0, 0, 4_096));
        List<String> flows = new ArrayList<>();
        for (MapLine line : own.lines()) {
            flows.add(line.id() + "=" + line.flow());
            assertTrue(line.directed(), "a beam runs from the source to the target");
        }
        assertEquals(List.of("beamline.20.64.3=FLOWING", "beamline.21.64.3=STALLED"), flows,
                "own same-dimension links only; the cross-dimension link is not drawn");
        MapLine first = own.lines().get(0);
        assertEquals(List.of(20, 3, 60, 3), List.of(first.x(0), first.z(0), first.x(1), first.z(1)));
        var stranger = MapLayerRegistry.query("neropower", at(STRANGER, 0, 0), OVERWORLD,
                MapBounds.around(0, 0, 4_096));
        assertEquals(List.of(), stranger.lines(), "nobody else's beam, and no unowned beam, is drawn");
        var third = MapLayerRegistry.query("neropower", at(THIRD, 0, 0), OVERWORLD, MapBounds.around(0, 0, 4_096));
        assertEquals(1, third.lines().size(), "the third player sees exactly their own link");
    }

    @Test
    void lineRule() {
        NeroPowerMapSource.BeamLink own = beam(0, 10, "minecraft:overworld", Optional.of(OWNER), BeamStatus.IDLE);
        assertTrue(NeroPowerMapLayers.lineShown(own, OWNER, "minecraft:overworld"));
        assertTrue(!NeroPowerMapLayers.lineShown(own, STRANGER, "minecraft:overworld"));
        assertTrue(!NeroPowerMapLayers.lineShown(own, null, "minecraft:overworld"));
        assertTrue(!NeroPowerMapLayers.lineShown(own, OWNER, "minecraft:the_nether"));
        assertTrue(!NeroPowerMapLayers.lineShown(
                beam(0, 10, "minecraft:overworld", Optional.empty(), BeamStatus.IDLE), OWNER, "minecraft:overworld"),
                "an erased or unrecorded link owner draws nothing");
        assertTrue(!NeroPowerMapLayers.lineShown(beam(0, MapBounds.MAX_SPAN + 1, "minecraft:overworld",
                Optional.of(OWNER), BeamStatus.IDLE), OWNER, "minecraft:overworld"), "too long for one line");
    }

    @Test
    void everyBeamStatusHasAFlow() {
        for (BeamStatus status : BeamStatus.values()) {
            MapFlow flow = NeroPowerMapLayers.flowOf(status);
            MapFlow expected = switch (status) {
                case TRANSMITTING, RECEIVING -> MapFlow.FLOWING;
                case IDLE, UNLINKED, TARGET_ASLEEP -> MapFlow.IDLE;
                default -> MapFlow.STALLED;
            };
            assertEquals(expected, flow, status.name());
        }
    }

    @Test
    void contaminationIsAMeasuredOnlyWorldField() {
        NeroPowerMapLayers layers = new NeroPowerMapLayers(seeded());
        assertEquals(List.of(NeroPowerMapLayers.CONTAMINATION_INFO), layers.fields());
        assertTrue(NeroPowerMapLayers.CONTAMINATION_INFO.measuredOnly());
        assertEquals(za.co.neroland.nerolandcore.map.MapFieldInfo.Ramp.RADIATION,
                NeroPowerMapLayers.CONTAMINATION_INFO.ramp());
        MapLayerRegistry.register(layers);
        MapFieldResult r = MapLayerRegistry.queryField("neropower", at(STRANGER, 900, 900),
                NeroPowerMapLayers.CONTAMINATION, OVERWORLD, MapBounds.around(0, 0, 64));
        assertEquals(81, r.size(), "every chunk of the bounds, clean ones as 0 (9 x 9 chunks)");
        float centre = -1;
        float hot = -1;
        float sum = 0;
        for (int i = 0; i < r.size(); i++) {
            if (r.chunkX(i) == 0 && r.chunkZ(i) == 0) {
                centre = r.value(i);
            }
            if (r.chunkX(i) == 2 && r.chunkZ(i) == -1) {
                hot = r.value(i);
            }
            sum += r.value(i);
        }
        assertEquals(300F, centre);
        assertEquals(1000F, hot);
        assertEquals(1300F, sum, "the far chunk is outside the bounds");
        assertEquals(0, MapLayerRegistry.queryField("neropower", at(OWNER, 0, 0), NeroPowerMapLayers.CONTAMINATION,
                NETHER, MapBounds.around(0, 0, 64)).size(), "a dimension without data answers nothing");
    }

    @Test
    void noContaminationFieldWhileRadiationIsOff() {
        Seeded off = seeded();
        off.radiation = false;
        NeroPowerMapLayers layers = new NeroPowerMapLayers(off);
        assertEquals(List.of(), layers.fields());
        MapLayerRegistry.register(layers);
        assertEquals(0, MapLayerRegistry.queryField("neropower", at(OWNER, 0, 0), NeroPowerMapLayers.CONTAMINATION,
                OVERWORLD, MapBounds.around(0, 0, 64)).size());
    }
}
