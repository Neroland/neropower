package za.co.neroland.neropower.city;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerolandcore.link.LinkAlert;
import za.co.neroland.nerolandcore.link.LinkAlerts;

import za.co.neroland.neropower.NeroPowerCommon;
import za.co.neroland.neropower.registry.ModSounds;

/** Tells a grid's owner, and nobody else, that it runs short. Never says which grid or where: only that one does. */
final class GridAlerts {

    /** Mixed into the alert id, so a stored alert cannot be read back to a place. New at every start. */
    private static final long SALT = new java.security.SecureRandom().nextLong();

    private GridAlerts() {
    }

    static void stageChanged(ServerLevel level, BlockPos pos, @Nullable UUID owner, GridStage before, GridStage now) {
        boolean worse = now.ordinal() > before.ordinal();
        if (now == GridStage.BLACKOUT) {
            level.playSound(null, pos, ModSounds.BREAKER_TRIP.get(), SoundSource.BLOCKS, 1.0F, 0.8F);
        }
        if (owner == null) {
            return;
        }
        MinecraftServer server = level.getServer();
        ServerPlayer player = server.getPlayerList().getPlayer(owner);
        if (player != null) {
            player.sendSystemMessage(Component.translatable("neropower.grid.stage."
                    + (worse || now == GridStage.NORMAL ? now.name().toLowerCase(java.util.Locale.ROOT) : "recovering")), true);
        }
        if (worse) {
            LinkAlerts.get(server).raise(server, owner, LinkAlert.raise(alertId(now, pos.asLong()),
                    NeroPowerCommon.MOD_ID, now == GridStage.BLACKOUT ? LinkAlert.Severity.CRITICAL
                    : LinkAlert.Severity.WARN, text(now)));
        }
    }

    static String text(GridStage stage) {
        return switch (stage) {
            case NORMAL -> "Your power grid is back to normal.";
            case WARNING -> "Your power grid's reserve is running low.";
            case SHEDDING -> "Your power grid is switching districts off.";
            case BLACKOUT -> "Your power grid has blacked out.";
        };
    }

    private static String alertId(GridStage stage, long place) {
        long mixed = (place ^ SALT) * 0x9E3779B97F4A7C15L;
        mixed ^= mixed >>> 32;
        return "grid_" + stage.name().toLowerCase(java.util.Locale.ROOT) + "_" + Long.toHexString(mixed * 0xBF58476D1CE4E5B9L);
    }
}
