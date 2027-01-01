package za.co.neroland.neropower.city;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import za.co.neroland.neropower.data.SaveKeys;
import za.co.neroland.neropower.protection.Protection;

/** Finds machines around a block for a player: loaded chunks only, and only where that player may use them. */
final class MachineScan {

    private MachineScan() {
    }

    /** The nearest {@code most} machines that fit, nearest first. */
    static List<BlockPos> find(ServerLevel level, ServerPlayer player, BlockPos centre, int radius, int most,
            Predicate<BlockEntity> fits) {
        List<BlockPos> found = new ArrayList<>();
        for (int cx = centre.getX() - radius >> 4; cx <= centre.getX() + radius >> 4; cx++) {
            for (int cz = centre.getZ() - radius >> 4; cz <= centre.getZ() + radius >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos at = be.getBlockPos();
                    if (Math.abs(at.getX() - centre.getX()) <= radius && Math.abs(at.getY() - centre.getY()) <= radius
                            && Math.abs(at.getZ() - centre.getZ()) <= radius && fits.test(be)) {
                        found.add(at.immutable());
                    }
                }
            }
        }
        found.sort(Comparator.<BlockPos>comparingDouble(at -> at.distSqr(centre)).thenComparingLong(BlockPos::asLong));
        List<BlockPos> allowed = new ArrayList<>();
        for (BlockPos at : found) {
            if (allowed.size() >= most) {
                break;
            }
            if (Protection.get().mayInteract(player, level, at)) {
                allowed.add(at);
            }
        }
        return List.copyOf(allowed);
    }

    /** The places with one more at the end, unless it is there already or the list is full. */
    static List<BlockPos> with(List<BlockPos> places, BlockPos at, int most) {
        if (places.size() >= most || places.contains(at)) {
            return places;
        }
        List<BlockPos> more = new ArrayList<>(places);
        more.add(at.immutable());
        return List.copyOf(more);
    }

    static void save(SaveKeys.Writer out, List<BlockPos> places) {
        out.putInt("Machines", places.size());
        for (int i = 0; i < places.size(); i++) {
            out.putLong("Machine" + i, places.get(i).asLong());
        }
    }

    static List<BlockPos> load(SaveKeys.Reader in, int most) {
        int count = Math.min(in.getInt("Machines", 0), most);
        List<BlockPos> places = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            places.add(BlockPos.of(in.getLong("Machine" + i, 0L)));
        }
        return List.copyOf(places);
    }
}
