package za.co.neroland.neropower.api;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * How another mod takes part in carried radiation (hot rods, spent rods and residue irradiate whoever carries them).
 * NeroPower looks through a player's inventory and through vanilla's item containers (shulker boxes, bundles) by
 * itself. A mod with its own item container or its own equipment slot registers here, so that a box never hides a rod
 * by accident. A container that is meant to shield (a lead-lined pack) simply hands on nothing.
 *
 * <p>Register during mod construction. Callbacks run on the server thread every radiation effect pass, so they must be
 * cheap, must not change the stack or the player and must not keep either. A callback that throws is ignored for that
 * pass.
 */
public final class CarriedRadiation {

    private static final List<BiConsumer<ItemStack, Consumer<ItemStack>>> CONTENTS = new CopyOnWriteArrayList<>();
    private static final List<BiConsumer<ServerPlayer, Consumer<ItemStack>>> CARRIED = new CopyOnWriteArrayList<>();

    private CarriedRadiation() {
    }

    /**
     * Adds a reader for the contents of an item container: given a stack, hand every stack inside it to the consumer,
     * or nothing if the stack is not yours or shields what it holds.
     */
    public static void registerContents(BiConsumer<ItemStack, Consumer<ItemStack>> reader) {
        CONTENTS.add(Objects.requireNonNull(reader, "reader"));
    }

    /** Adds a source of stacks a player carries outside the vanilla inventory (a back slot, a trinket slot). */
    public static void registerCarried(BiConsumer<ServerPlayer, Consumer<ItemStack>> source) {
        CARRIED.add(Objects.requireNonNull(source, "source"));
    }

    /** Hands every registered reader's contents of {@code stack} to {@code out}. */
    public static void forEachInside(ItemStack stack, Consumer<ItemStack> out) {
        for (BiConsumer<ItemStack, Consumer<ItemStack>> reader : CONTENTS) {
            guarded(reader, stack, out);
        }
    }

    /** Hands every stack the registered sources report for {@code player} to {@code out}. */
    public static void forEachCarried(ServerPlayer player, Consumer<ItemStack> out) {
        for (BiConsumer<ServerPlayer, Consumer<ItemStack>> source : CARRIED) {
            guarded(source, player, out);
        }
    }

    private static <T> void guarded(BiConsumer<T, Consumer<ItemStack>> callback, T subject, Consumer<ItemStack> out) {
        try {
            callback.accept(subject, out);
        } catch (RuntimeException | LinkageError ignored) {
            // Another mod's reader failed: what it carries does not count this pass. Nothing is logged, because this
            // runs every pass for every player.
        }
    }
}
