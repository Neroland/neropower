package za.co.neroland.neropower.map;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import za.co.neroland.nerolandcore.map.MapArea;
import za.co.neroland.nerolandcore.map.MapAreaStyle;
import za.co.neroland.nerolandcore.map.MapBounds;
import za.co.neroland.nerolandcore.map.MapEvents;
import za.co.neroland.nerolandcore.map.MapFieldInfo;
import za.co.neroland.nerolandcore.map.MapFieldSink;
import za.co.neroland.nerolandcore.map.MapFlow;
import za.co.neroland.nerolandcore.map.MapLabel;
import za.co.neroland.nerolandcore.map.MapLayerInfo;
import za.co.neroland.nerolandcore.map.MapLayerProvider;
import za.co.neroland.nerolandcore.map.MapLayerRegistry;
import za.co.neroland.nerolandcore.map.MapLayerSink;
import za.co.neroland.nerolandcore.map.MapLine;
import za.co.neroland.nerolandcore.map.MapMarker;
import za.co.neroland.nerolandcore.map.MapScope;
import za.co.neroland.nerolandcore.map.MapViewer;
import za.co.neroland.neropower.NeroPowerCommon;
import za.co.neroland.neropower.beam.BeamStatus;
import za.co.neroland.neropower.fission.ScorchZones;
import za.co.neroland.neropower.link.LinkScope;
import za.co.neroland.neropower.radiation.ContaminationMap;

/**
 * NeroPower's layers for Neroland Core's map API (NeroMaps and the companion app draw them; NeroPower draws
 * nothing). One scope per layer:
 * <ul>
 *   <li>{@code power} (OWNER): reactors and beam endpoints whose recorded owner is the viewer, among the
 *       machines already loaded within 128 blocks of the online viewer (NeroPower keeps no machine index).
 *       Another player's owned machine is never shown, near or far. Since 0.9.0 the layer also draws the
 *       viewer's beam links as lines (Core 1.27.0): from a transmitter or relay whose recorded <i>link
 *       owner</i> is the viewer to its target in the same dimension, flowing, idle or stalled
 *       ({@link #flowOf}).</li>
 *   <li>There is no layer for other players' or unowned machines (removed in 0.4.0):
 *       a marker carries an exact position, so a machine appears on the map only for its recorded owner.</li>
 *   <li>{@code scorch_zones} (PROXIMITY, 128): live fission scorch zones (a hazard with no owner) as areas,
 *       within 128 blocks of the online viewer.</li>
 * </ul>
 * Since 0.9.0 the provider also offers the {@code contamination} field ({@link #CONTAMINATION}, measured-only):
 * each chunk's contamination level from {@code ContaminationState}, the same for every viewer, declared only when
 * radiation can run under {@code radiationMode}. A held Geiger Counter reports its readings
 * ({@link #measured}).
 * The ownership rule is {@link LinkScope}'s ({@link LinkScope#ownerOf}), so the map and the link module cannot
 * drift; a parity test holds them together. POPIA/GDPR: owners are compared, never shown; no label carries a player's name or UUID.
 */
public final class NeroPowerMapLayers implements MapLayerProvider {

    public static final Identifier POWER = id("power");
    public static final Identifier SCORCH_ZONES = id("scorch_zones");
    /** The contamination field (Core 1.27.0): chunk contamination in pall, measured-only. */
    public static final Identifier CONTAMINATION = id("contamination");

    /** The field declaration: 0..1000 pall on the radiation ramp, shown where the viewer took a reading. */
    static final MapFieldInfo CONTAMINATION_INFO = new MapFieldInfo(CONTAMINATION,
            "map.field.neropower.contamination", "map.unit.neropower.pall", 0.0F, ContaminationMap.MAX_LEVEL,
            MapFieldInfo.Ramp.RADIATION, true, 1);

    /** A Geiger Counter reads the holder's chunk and the eight around it: one chunk of radius. */
    static final int GEIGER_RADIUS_CHUNKS = 1;

    /** How far the owned-machine walk reaches: the link module's proximity radius. */
    static final int OWNED_REACH = MapLayerInfo.MAX_PROXIMITY;
    static final int HAZARD = MapLayerInfo.HAZARD_PROXIMITY;

    private static final Identifier REACTOR_ICON = id("reactor");
    private static final Identifier BEAM_ICON = id("beam_link");
    private static final Identifier SUBSTATION_ICON = id("substation");
    private static final Identifier STELLARATOR_ICON = id("stellarator");
    private static final int SCORCH_FILL = 0x40D55E00;
    private static final int SCORCH_BORDER = 0xCCD55E00;

    private static final List<MapLayerInfo> LAYERS = List.of(
            MapLayerInfo.of(POWER, "map.layer.neropower.power", BEAM_ICON, MapScope.OWNER)
                    .withDefaults(true, true),
            MapLayerInfo.proximityHazard(SCORCH_ZONES, "map.layer.neropower.scorch_zones", id("scorch_zone")));

    private final NeroPowerMapSource source;
    private final List<MapFieldInfo> fields;

    public NeroPowerMapLayers() {
        this(new ServerMapSource());
    }

    /** For tests: the same rules over a seeded source. */
    public NeroPowerMapLayers(NeroPowerMapSource source) {
        this.source = source;
        this.fields = source.radiationDeclared() ? List.of(CONTAMINATION_INFO) : List.of();
    }

    /** Registers the provider with Core. A failure is logged and never takes the mod down. */
    public static void register() {
        try {
            MapLayerRegistry.register(new NeroPowerMapLayers());
        } catch (RuntimeException e) {
            NeroPowerCommon.LOGGER.warn("[NeroPower] map layers not registered: {}", e.getClass().getSimpleName());
        }
    }

    @Override
    public String modId() {
        return NeroPowerCommon.MOD_ID;
    }

    @Override
    public List<MapLayerInfo> layers() {
        return LAYERS;
    }

    /** The contamination field, or none when radiation cannot run under {@code radiationMode}. */
    @Override
    public List<MapFieldInfo> fields() {
        return this.fields;
    }

    /**
     * Chunk contamination for the bounds (clean chunks as 0), nearest the bounds' centre first. The values
     * describe the world and never depend on the viewer; nothing while radiation is off on this server.
     */
    @Override
    public void queryField(MapViewer viewer, Identifier field, ResourceKey<Level> dimension, MapBounds bounds,
            MapFieldSink sink) {
        if (!CONTAMINATION.equals(field)) {
            return;
        }
        ContaminationMap map = this.source.contamination(viewer.server(), dimension);
        if (map == null) {
            return;
        }
        ContaminationField.forEachChunk(bounds, (cx, cz) -> {
            sink.chunk(cx, cz, ContaminationField.value(map, cx, cz));
            return !sink.isFull();
        });
    }

    @Override
    public void query(MapViewer viewer, ResourceKey<Level> dimension, MapBounds bounds, MapLayerSink sink) {
        BlockPos at = viewer.position().orElse(null);
        if (at == null || !viewer.dimension().map(dimension::equals).orElse(false)) {
            return; // every NeroPower layer needs the viewer online in this dimension
        }
        MinecraftServer server = viewer.server();
        for (NeroPowerMapSource.Machine machine : this.source.machines(server, dimension, at, OWNED_REACH)) {
            int x = machine.pos().getX();
            int z = machine.pos().getZ();
            // Owned by the viewer only. Unowned and other players' machines are never drawn (a marker is an
            // exact position).
            if (ownedBy(machine.owner(), viewer.id())
                    && !sink.isFull(POWER) && viewer.within(dimension, x, z, OWNED_REACH)) {
                sink.marker(marker(machine, POWER, dimension, true));
            }
        }
        beams(server, viewer, dimension, at, sink);
        scorch(server, viewer, dimension, sink);
    }

    /** The viewer's own beam links as lines on the power layer (same dimension, link owner = viewer). */
    private void beams(@Nullable MinecraftServer server, MapViewer viewer, ResourceKey<Level> dimension,
            BlockPos at, MapLayerSink sink) {
        String dimId = dimension.identifier().toString();
        for (NeroPowerMapSource.BeamLink link : this.source.beams(server, dimension, at, OWNED_REACH)) {
            if (sink.isFull(POWER)) {
                return;
            }
            if (!lineShown(link, viewer.id(), dimId)
                    || !viewer.within(dimension, link.from().getX(), link.from().getZ(), OWNED_REACH)) {
                continue;
            }
            sink.line(line(link, dimension));
        }
    }

    /**
     * Whether a beam link is drawn for {@code viewer}: the viewer is the source's recorded link owner, the
     * target is in the same dimension, and the line fits Core's span limit. Pure.
     */
    static boolean lineShown(NeroPowerMapSource.BeamLink link, @Nullable UUID viewer, String dimensionId) {
        return viewer != null && link.linkOwner().map(viewer::equals).orElse(false)
                && dimensionId.equals(link.targetDimension())
                && Math.abs((long) link.to().getX() - link.from().getX()) <= MapBounds.MAX_SPAN
                && Math.abs((long) link.to().getZ() - link.from().getZ()) <= MapBounds.MAX_SPAN;
    }

    /**
     * What moves along a beam link: {@code FLOWING} while energy moves ({@code TRANSMITTING}, or a relay that
     * received this pass), {@code IDLE} when linked but nothing to send or the target's chunk is asleep, and
     * {@code STALLED} when the beam is blocked, out of range, refused, looped, the target is full or gone. Pure.
     */
    static MapFlow flowOf(BeamStatus status) {
        return switch (status) {
            case TRANSMITTING, RECEIVING -> MapFlow.FLOWING;
            case IDLE, UNLINKED, TARGET_ASLEEP -> MapFlow.IDLE;
            case BLOCKED, OUT_OF_RANGE, TARGET_MISSING, TARGET_FULL, DENIED, LOOP -> MapFlow.STALLED;
        };
    }

    static MapLine line(NeroPowerMapSource.BeamLink link, ResourceKey<Level> dimension) {
        BlockPos from = link.from();
        return MapLine.builder("beamline." + from.getX() + "." + from.getY() + "." + from.getZ(), POWER, dimension)
                .point(from.getX(), from.getZ())
                .point(link.to().getX(), link.to().getZ())
                .directed(true)
                .flow(flowOf(link.status()))
                .label(MapLabel.translatable("map.line.neropower.beam"))
                .detail(MapLabel.translatable(link.status().translationKey()))
                .build();
    }

    /**
     * A Geiger Counter in {@code player}'s hand took a reading: tell a map consumer that this player measured
     * the contamination field around their chunk ({@link MapEvents#fireMeasured}). Called by the radiation
     * tick, once a second per holder, only while radiation runs. Nothing is stored here; failures are swallowed.
     */
    public static void measured(ServerPlayer player) {
        try {
            BlockPos pos = player.blockPosition();
            MapEvents.fireMeasured(player.getUUID(), CONTAMINATION, player.level().dimension(), pos.getX() >> 4,
                    pos.getZ() >> 4, GEIGER_RADIUS_CHUNKS);
        } catch (RuntimeException | LinkageError e) {
            NeroPowerCommon.LOGGER.debug("[NeroPower] map reading skipped: {}", e.getClass().getSimpleName());
        }
    }

    private void scorch(@Nullable MinecraftServer server, MapViewer viewer, ResourceKey<Level> dimension,
            MapLayerSink sink) {
        String dimId = dimension.identifier().toString();
        long today = this.source.today();
        for (ScorchZones.Zone zone : this.source.scorchZones(server)) {
            if (sink.isFull(SCORCH_ZONES)) {
                return;
            }
            if (zone.expired(today) || !dimId.equals(zone.dimension())) {
                continue;
            }
            BlockPos c = zone.center();
            int r = Math.max(1, Math.min(MapBounds.MAX_SPAN / 2 - 1, zone.radius()));
            MapArea area = new MapArea.Rect(
                    "scorch." + c.getX() + "." + c.getZ(), SCORCH_ZONES, dimension,
                    MapAreaStyle.of(SCORCH_FILL, SCORCH_BORDER)
                            .withLabel(MapLabel.translatable("map.area.neropower.scorch_zone")),
                    c.getX() - r, c.getZ() - r, c.getX() + r, c.getZ() + r);
            if (viewer.within(dimension, area.bounds(), HAZARD)) {
                sink.area(area);
            }
        }
    }

    private static MapMarker marker(NeroPowerMapSource.Machine machine, Identifier layer,
            ResourceKey<Level> dimension, boolean own) {
        String kind = switch (machine.kind()) {
            case REACTOR -> "reactor";
            case BEAM -> "beam";
            case SUBSTATION -> "substation";
            case STELLARATOR -> "stellarator";
        };
        Identifier icon = switch (machine.kind()) {
            case REACTOR -> REACTOR_ICON;
            case BEAM -> BEAM_ICON;
            case SUBSTATION -> SUBSTATION_ICON;
            case STELLARATOR -> STELLARATOR_ICON;
        };
        BlockPos p = machine.pos();
        MapMarker.Builder b = MapMarker.builder(
                kind + "." + p.getX() + "." + p.getY() + "." + p.getZ(), layer, dimension, p)
                .icon(icon)
                .label(MapLabel.translatable("map.marker.neropower." + kind));
        if (own) {
            b.detail(MapLabel.translatable("map.detail.neropower.yours"));
        }
        return b.build();
    }

    /** The viewer is the recorded owner ({@link LinkScope#isOwner}). */
    public static boolean ownedBy(Optional<UUID> owner, @Nullable UUID viewer) {
        return viewer != null && LinkScope.isOwner(owner, viewer);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(NeroPowerCommon.MOD_ID, path);
    }
}
