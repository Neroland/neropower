package za.co.neroland.neropower.city;

import java.util.UUID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.neropower.data.NeroPowerErasureState;
import za.co.neroland.neropower.data.SaveKeys;

/**
 * One player id stored on a grid block: the owner of a Substation or Power Meter, or a meter's customer. It follows
 * the beam link owner's rules: kept with the day it was recorded, dropped when that player's data is erased or the
 * retention time is over, never sent to clients and never logged.
 */
public final class CityOwner {

    private final String most;
    private final String least;
    private final String dayKey;

    @Nullable
    private UUID id;
    private long day = NeroPowerErasureState.UNKNOWN_LINK_DAY;
    private int epoch = -1;

    public CityOwner(String prefix) {
        this.most = prefix + "Most";
        this.least = prefix + "Least";
        this.dayKey = prefix + "Day";
    }

    @Nullable
    public UUID id() {
        return this.id;
    }

    public boolean present() {
        return this.id != null;
    }

    public boolean is(ServerPlayer player) {
        return player.getUUID().equals(this.id);
    }

    public void set(ServerPlayer player) {
        this.id = player.getUUID();
        this.day = NeroPowerErasureState.todayEpochDay();
    }

    public void clear() {
        this.id = null;
        this.day = NeroPowerErasureState.UNKNOWN_LINK_DAY;
    }

    /** Drop the id if its player's data was erased since the last look; returns whether it was dropped. */
    public boolean checkErased(MinecraftServer server) {
        int now = NeroPowerErasureState.erasureEpoch();
        if (now == this.epoch) {
            return false;
        }
        this.epoch = now;
        if (this.id != null && NeroPowerErasureState.shouldDropLinkOwner(server, this.id, this.day)) {
            clear();
            return true;
        }
        return false;
    }

    public void save(SaveKeys.Writer out) {
        if (this.id != null) {
            out.putLong(this.most, this.id.getMostSignificantBits());
            out.putLong(this.least, this.id.getLeastSignificantBits());
            out.putLong(this.dayKey, this.day);
        }
    }

    public void load(SaveKeys.Reader in) {
        long high = in.getLong(this.most, 0L);
        long low = in.getLong(this.least, 0L);
        this.id = high == 0L && low == 0L ? null : new UUID(high, low);
        this.day = in.getLong(this.dayKey, NeroPowerErasureState.UNKNOWN_LINK_DAY);
        this.epoch = -1;
    }

    /** Take the id out of a tag that goes to clients. */
    public void strip(CompoundTag tag) {
        tag.remove(this.most);
        tag.remove(this.least);
        tag.remove(this.dayKey);
    }
}
