package za.co.neroland.neropower.map;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import za.co.neroland.neropower.stellarator.StellaratorCoreBlockEntity;
import za.co.neroland.neropower.beam.BeamEndpointBlockEntity;
import za.co.neroland.neropower.beam.BeamTarget;
import za.co.neroland.neropower.beam.BeamTransmitterBlockEntity;
import za.co.neroland.neropower.city.SubstationBlockEntity;
import za.co.neroland.neropower.fission.FissionCoreBlockEntity;
import za.co.neroland.neropower.fission.ScorchZones;
import za.co.neroland.neropower.link.LinkScope;
import za.co.neroland.neropower.machine.NeroPowerMachineBlockEntity;
import za.co.neroland.neropower.platform.IPlatformHelper;
import za.co.neroland.neropower.platform.Services;
import za.co.neroland.neropower.radiation.ContaminationMap;
import za.co.neroland.neropower.radiation.ContaminationState;
import za.co.neroland.neropower.radiation.RadiationConfig;

/**
 * The live source: block entities in chunks that are already loaded, the scorch-zone store and the
 * per-dimension contamination store (loaded every tick by the decay pass while radiation runs).
 */
final class ServerMapSource implements NeroPowerMapSource {

    @Override
    public Collection<Machine> machines(@Nullable MinecraftServer server, ResourceKey<Level> dimension,
            BlockPos around, int radius) {
        List<Machine> out = new ArrayList<>();
        forEachLoaded(server, dimension, around, radius, be -> {
            Machine machine = machine(be);
            if (machine != null) {
                out.add(machine);
            }
        });
        return out;
    }

    @Override
    public Collection<BeamLink> beams(@Nullable MinecraftServer server, ResourceKey<Level> dimension,
            BlockPos around, int radius) {
        List<BeamLink> out = new ArrayList<>();
        forEachLoaded(server, dimension, around, radius, be -> {
            if (be instanceof BeamTransmitterBlockEntity source) { // relays too (a subclass)
                BeamTarget target = source.target();
                if (target != null) {
                    out.add(new BeamLink(source.getBlockPos(), target.pos(), target.dimension(), source.linkOwner(),
                            source.beamStatus()));
                }
            }
        });
        return out;
    }

    /**
     * Visit every live block entity in an already-loaded chunk of {@code dimension} within {@code radius}
     * blocks (horizontal) of {@code around}. Never loads a chunk ({@code getChunkNow}).
     */
    private static void forEachLoaded(@Nullable MinecraftServer server, ResourceKey<Level> dimension,
            BlockPos around, int radius, Consumer<BlockEntity> visitor) {
        ServerLevel level = server == null ? null : server.getLevel(dimension);
        if (level == null) {
            return;
        }
        int chunks = (radius + 15) >> 4;
        int cx = around.getX() >> 4;
        int cz = around.getZ() >> 4;
        long r2 = (long) radius * radius;
        for (int dx = -chunks; dx <= chunks; dx++) {
            for (int dz = -chunks; dz <= chunks; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz); // never loads
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) { // server thread, read-only
                    if (be.isRemoved()) {
                        continue;
                    }
                    long ex = (long) be.getBlockPos().getX() - around.getX();
                    long ez = (long) be.getBlockPos().getZ() - around.getZ();
                    if (ex * ex + ez * ez <= r2) {
                        visitor.accept(be);
                    }
                }
            }
        }
    }

    @Nullable
    private static Machine machine(BlockEntity be) {
        if (be instanceof FissionCoreBlockEntity core) {
            return new Machine(Kind.REACTOR, core.getBlockPos(), ownerOf(core));
        }
        if (be instanceof StellaratorCoreBlockEntity ring) {
            return new Machine(Kind.STELLARATOR, ring.getBlockPos(), ownerOf(ring));
        }
        if (be instanceof SubstationBlockEntity substation) {
            return new Machine(Kind.SUBSTATION, substation.getBlockPos(),
                    Optional.ofNullable(substation.gridOwner().id()));
        }
        if (be instanceof BeamEndpointBlockEntity endpoint) {
            return new Machine(Kind.BEAM, endpoint.getBlockPos(), ownerOf(endpoint));
        }
        return null;
    }

    /**
     * The recorded owner, as the link module reads it: a transmitter's (or relay's) link owner, otherwise the
     * NeroTech machine owner (only set when per-player attribution was on at placement).
     */
    private static Optional<UUID> ownerOf(NeroPowerMachineBlockEntity machine) {
        return LinkScope.ownerOf(machine instanceof BeamTransmitterBlockEntity transmitter
                ? transmitter.linkOwner() : Optional.empty(), machine.owner());
    }

    @Override
    public Collection<ScorchZones.Zone> scorchZones(@Nullable MinecraftServer server) {
        return server == null ? List.of() : ScorchZones.get(server).zones();
    }

    @Override
    public long today() {
        return ScorchZones.todayEpochDay();
    }

    /** {@code radiationMode} resolved for this physical side: {@code auto} is off on a dedicated server. */
    @Override
    public boolean radiationDeclared() {
        try {
            return RadiationConfig.enabled(!Services.load(IPlatformHelper.class).isClient());
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    @Override
    @Nullable
    public ContaminationMap contamination(@Nullable MinecraftServer server, ResourceKey<Level> dimension) {
        if (server == null || !RadiationConfig.enabled(server.isDedicatedServer())) {
            return null;
        }
        ServerLevel level = server.getLevel(dimension);
        return level == null ? null : ContaminationState.get(level).map();
    }
}
