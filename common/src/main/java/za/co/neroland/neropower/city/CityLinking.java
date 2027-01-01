package za.co.neroland.neropower.city;

import java.util.Optional;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

import za.co.neroland.neropower.beam.BeamLinkSession;
import za.co.neroland.neropower.beam.BeamMath;
import za.co.neroland.neropower.beam.BeamTarget;
import za.co.neroland.neropower.protection.Protection;

/**
 * Linking a Grid Board, Field Booster, Street Main or Backup Starter to a grid: click one, then the other, in
 * either order, with a Configurator. The player needs permission at both ends. A click on a linked block with
 * nothing else picked unlinks it. What was picked is session memory only.
 */
public final class CityLinking {

    private static final BeamLinkSession PICKED = new BeamLinkSession();

    private CityLinking() {
    }

    /** Forget what one player picked, when their data is erased. */
    public static void forget(java.util.UUID player) {
        PICKED.clear(player);
    }

    /** Forget every pick: a new server starts with none. */
    public static void reset() {
        PICKED.reset();
    }

    static void click(ServerLevel level, ServerPlayer player, CityBlockEntity clicked) {
        BlockPos pos = clicked.getBlockPos();
        if (!Protection.get().mayInteract(player, level, pos)) {
            tell(player, "neropower.beam.link_denied");
            return;
        }
        String dimension = BeamTarget.dimensionId(level);
        long now = level.getGameTime();
        Optional<BeamLinkSession.Pending> before = PICKED.peek(player.getUUID(), now);
        BlockPos first = before.map(pick -> new BlockPos(pick.x(), pick.y(), pick.z())).orElse(null);
        if (first != null && !before.get().at(dimension, pos.getX(), pos.getY(), pos.getZ())
                && before.get().dimension().equals(dimension) && level.isLoaded(first)) {
            BlockEntity other = level.getBlockEntity(first);
            if (other instanceof LinkedCityBlockEntity end && clicked instanceof GridSource source) {
                join(level, player, end, source, pos);
                return;
            }
            if (other instanceof GridSource source && clicked instanceof LinkedCityBlockEntity end) {
                join(level, player, end, source, first);
                return;
            }
        } else if (first == null && clicked instanceof LinkedCityBlockEntity end && end.linked()) {
            end.linkTo(null);
            tell(player, "neropower.beam.link.cleared");
            return;
        }
        PICKED.begin(player.getUUID(), dimension, pos.getX(), pos.getY(), pos.getZ(), now);
        tell(player, clicked instanceof GridSource ? "neropower.grid.link.picked_grid"
                : ((LinkedCityBlockEntity) clicked).needsFeeder() ? "neropower.grid.link.picked_user"
                : "neropower.grid.link.picked_watcher");
    }

    private static void join(ServerLevel level, ServerPlayer player, LinkedCityBlockEntity end, GridSource source,
            BlockPos at) {
        PICKED.clear(player.getUUID());
        BlockPos from = end.getBlockPos();
        if (!Protection.get().mayInteract(player, level, at) || !Protection.get().mayInteract(player, level, from)) {
            tell(player, "neropower.beam.link_denied");
        } else if (end.needsFeeder() && source.gridFeeder() == null) {
            tell(player, "neropower.grid.link.needs_feeder");
        } else if (!BeamMath.withinRange(from.getX(), from.getY(), from.getZ(), at.getX(), at.getY(), at.getZ(),
                CityConfig.linkRange())) {
            tell(player, "neropower.beam.link.too_far", CityConfig.linkRange());
        } else {
            end.linkTo(BeamTarget.of(at, level));
            end.linkedBy(level, player);
            tell(player, "neropower.beam.link.linked");
        }
    }

    private static void tell(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable(key, args), true);
    }

    static boolean gamemaster(ServerPlayer player) {
        //? if >=1.21.6 {
        //? if >=26.4 {
        return Commands.hasPermission(new net.minecraft.server.permissions.PermissionCheck.Require(
                net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)).test(player.createCommandSourceStack());
        //?} else {
        /*return Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(player.createCommandSourceStack());
        *///?}
        //?} else {
        /*return player.createCommandSourceStack().hasPermission(Commands.LEVEL_GAMEMASTERS);
        *///?}
    }
}
