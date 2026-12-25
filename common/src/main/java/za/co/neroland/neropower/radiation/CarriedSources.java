package za.co.neroland.neropower.radiation;

import java.util.function.Consumer;

//? if >=1.20.5 {
import net.minecraft.core.component.DataComponents;
//?} else {
/*import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
*///?}
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
//? if >=1.20.5 {
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
//?}

import za.co.neroland.neropower.api.CarriedRadiation;
import za.co.neroland.neropower.registry.ModTags;

/**
 * Counts the radioactive items one player carries right now: the inventory, what other mods report through
 * {@link CarriedRadiation}, and what lies inside item containers, a few levels deep. A tally lives for one pass and is
 * then forgotten: nothing about what anyone carries is stored, logged or sent.
 */
final class CarriedSources {

    /** Containers in containers followed (a bundle in a shulker box in a pack), so a cycle can never run away. */
    private static final int MAX_DEPTH = 3;
    /** Stacks looked at for one player in one pass. */
    private static final int MAX_STACKS = 2_048;

    private int strong;
    private int weak;
    private int looked;

    private CarriedSources() {
    }

    static CarriedSources of(ServerPlayer player) {
        CarriedSources out = new CarriedSources();
        Container inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            out.add(inventory.getItem(i), 0);
        }
        CarriedRadiation.forEachCarried(player, stack -> out.add(stack, 0));
        return out;
    }

    /** Hot spent fuel rods and anything else in {@code #neropower:radioactive/strong}. */
    int strong() {
        return this.strong;
    }

    /** Cooled rods, fission residue and anything else in {@code #neropower:radioactive/weak}. */
    int weak() {
        return this.weak;
    }

    private void add(ItemStack stack, int depth) {
        if (stack == null || stack.isEmpty() || this.looked >= MAX_STACKS) {
            return;
        }
        this.looked++;
        if (stack.is(ModTags.RADIOACTIVE_STRONG)) {
            this.strong += stack.getCount();
        } else if (stack.is(ModTags.RADIOACTIVE_WEAK)) {
            this.weak += stack.getCount();
        }
        if (depth < MAX_DEPTH) {
            Consumer<ItemStack> inside = item -> this.add(item, depth + 1);
            vanillaContents(stack, inside);
            CarriedRadiation.forEachInside(stack, inside);
        }
    }

    private static void vanillaContents(ItemStack stack, Consumer<ItemStack> out) {
        //? if >=1.20.5 {
        ItemContainerContents box = stack.get(DataComponents.CONTAINER);
        if (box != null) {
            box.nonEmptyItemCopyStream().forEach(out);
        }
        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            bundle.itemCopies().forEach(out);
        }
        //?} else {
        /*CompoundTag tag = stack.getTag();
        if (tag == null) {
            return;
        }
        items(tag, out);
        if (tag.contains("BlockEntityTag", Tag.TAG_COMPOUND)) {
            items(tag.getCompound("BlockEntityTag"), out);
        }
        *///?}
    }

    //? if <1.20.5 {
    /*private static void items(CompoundTag tag, Consumer<ItemStack> out) {
        ListTag items = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) {
            out.accept(ItemStack.of(items.getCompound(i)));
        }
    }
    *///?}
}
