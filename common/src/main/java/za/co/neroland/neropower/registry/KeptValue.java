package za.co.neroland.neropower.registry;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * The value behind a registry entry, kept from the moment it was created. When a Forge client joins a server that lacks
 * a mod, Forge empties that mod's registry objects for as long as the client is connected, and reading one throws. Client
 * code that asks every tick whether the player holds an item would crash the game there; with the created value it simply
 * finds that nobody does.
 */
final class KeptValue<T> {

    private final Supplier<? extends T> factory;
    private volatile T created;

    KeptValue(Supplier<? extends T> factory) {
        this.factory = factory;
    }

    /** Create the value for the registry, and keep it. */
    T create() {
        T value = this.factory.get();
        this.created = value;
        return value;
    }

    /**
     * The registry's own value while it has one (another mod may have replaced ours), else the kept one. Before the value
     * was created this asks the registry anyway, whose error names the missing entry.
     */
    T get(BooleanSupplier registered, Supplier<? extends T> registry) {
        T kept = this.created;
        return kept == null || registered.getAsBoolean() ? registry.get() : kept;
    }
}
