package za.co.neroland.neropower.registry;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.neropower.NeroPowerCommon;
import za.co.neroland.neropower.registry.RegistrationProvider.RegistryEntry;

/**
 * NeroPower's own dedicated creative tab, registered cross-loader via {@link RegistrationProvider} over
 * the vanilla {@code CREATIVE_MODE_TAB} registry (the ecosystem convention: each mod gets its own tab,
 * none pours into Core's shared "Neroland" tab).
 */
public final class ModCreativeTab {

    public static final RegistrationProvider<CreativeModeTab> TABS =
            RegistrationProvider.get(Registries.CREATIVE_MODE_TAB, NeroPowerCommon.MOD_ID);

    // NOTE: vanilla CreativeModeTab.builder takes (Row, column); the no-arg overload and
    // withTabsBefore/After are NeoForge-only extensions, so they are avoided here (common = raw vanilla).
    public static final RegistryEntry<CreativeModeTab> NEROPOWER = TABS.register("neropower",
            key -> CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("itemGroup.neropower"))
                    .icon(() -> {
                        ItemLike icon = resolve(ModItems.CONTROL_ROD::get);
                        return icon != null ? new ItemStack(icon) : ItemStack.EMPTY;
                    })
                    .displayItems((params, output) -> ModItems.creativeContents().forEach(entry -> {
                        ItemLike item = resolve(entry::get);
                        if (item != null) {
                            output.accept(item);
                        }
                    }))
                    .build());

    private ModCreativeTab() {
    }

    /** Logs the "unbound entry skipped" warning once per session, not once per item. */
    private static final AtomicBoolean UNBOUND_LOGGED = new AtomicBoolean();

    /**
     * Resolves a tab entry, or returns {@code null} when its registry object is not bound. On Forge a client that
     * joins a server without NeroPower has every NeroPower id removed by registry sync, so
     * {@code RegistryObject.get()} throws when the tab is built. Skip the entry instead of crashing the creative
     * inventory.
     */
    private static @Nullable ItemLike resolve(Supplier<? extends ItemLike> supplier) {
        try {
            return supplier.get();
        } catch (RuntimeException e) {
            if (UNBOUND_LOGGED.compareAndSet(false, true)) {
                NeroPowerCommon.LOGGER.warn("[NeroPower] Skipping creative-tab entries that are not registered in"
                        + " this session (is the server running without NeroPower?)");
            }
            return null;
        }
    }

    /** Force class-load so the static tab registration runs. */
    public static void init() {
    }
}
