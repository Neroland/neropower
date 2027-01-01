package za.co.neroland.neropower.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerolandcore.sideconfig.Channel;
import za.co.neroland.nerolandcore.sideconfig.SideConfig;
import za.co.neroland.nerolandcore.sideconfig.SidePreset;
import za.co.neroland.nerotech.machine.MachineStatus;

import za.co.neroland.neropower.data.SaveAdapters;
import za.co.neroland.neropower.data.SaveKeys;
import za.co.neroland.neropower.grid.GridReadout;
import za.co.neroland.neropower.machine.NeroPowerMachineBlockEntity;

/**
 * Base of the grid's blocks. Once a second a block works out its figures; what its screen and its model show is one
 * small tag (the <em>view</em>), sent to players nearby only when it changed. No player id is ever part of a view.
 */
public abstract class CityBlockEntity extends NeroPowerMachineBlockEntity {

    /** Ticks between two looks at the grid. */
    public static final int SECOND = 20;

    protected int readout = GridReadout.REST;
    private CompoundTag view = new CompoundTag();
    private CompoundTag syncedView = new CompoundTag();
    private boolean viewed;

    protected CityBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int capacity, int maxTransfer,
            SidePreset energyFaces) {
        super(type, pos, state, 0, capacity, maxTransfer);
        SideConfig config = SideConfig.builder().channel(Channel.ENERGY).defaultPreset(energyFaces).build();
        adjustFaces(config);
        setupSideConfig(config);
    }

    /** Change single faces of the energy channel before it is fixed. Called from the constructor. */
    protected void adjustFaces(SideConfig config) {
    }

    /** What happens every tick, before {@link #tickSecond}. */
    protected void tickFast(ServerLevel level, BlockPos pos, BlockState state) {
    }

    /** What happens once a second. */
    protected abstract void tickSecond(ServerLevel level, BlockPos pos, BlockState state);

    /** Write everything the screen and the model show. */
    protected abstract void writeView(CompoundTag tag);

    /** Read what {@link #writeView} wrote, on the client. */
    protected abstract void readView(ValueInput input);

    /** A button on the block's screen. The menu has checked reach and permission already. */
    public boolean press(ServerLevel level, ServerPlayer player, int action, int value) {
        return false;
    }

    /** The signal a comparator reads. */
    public int comparatorSignal() {
        return 0;
    }

    /** Who put the block down, on the server. */
    protected void placedBy(ServerPlayer player) {
    }

    /** What a player is to this block, for their own open screen only: a number, never an id. 0 is nobody special. */
    protected int role(ServerPlayer player) {
        return 0;
    }

    /** How far away players are sent the view. */
    protected int viewRange() {
        return 16;
    }

    protected abstract void saveCity(SaveKeys.Writer out);

    protected abstract void loadCity(SaveKeys.Reader in);

    @Override
    protected final void tickMachine(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        tickFast(server, pos, state);
        // Each block has its own tick of the second, so a large grid spreads its work.
        if (Math.floorMod(server.getGameTime() + pos.hashCode(), SECOND) == 0) {
            tickSecond(server, pos, state);
            this.viewed = playerNear(server, pos);
            if (this.viewed) {
                refreshView();
            }
        }
    }

    private boolean playerNear(ServerLevel level, BlockPos pos) {
        double range = viewRange();
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= range * range) {
                return true;
            }
        }
        return false;
    }

    /** Work the view out again, after a change a player should see at once. */
    protected final void refreshView() {
        CompoundTag next = new CompoundTag();
        next.putInt("Readout", this.readout);
        writeView(next);
        this.view = next;
    }

    protected final void setReadout(int code, MachineStatus status) {
        this.readout = GridReadout.clampReadout(code);
        if (code != GridReadout.WORK) {
            reportStatus(status);
        }
    }

    public final int readoutCode() {
        return this.readout;
    }

    @Override
    protected boolean renderSyncDirty() {
        if (!this.view.equals(this.syncedView)) {
            this.syncedView = this.view;
            return true;
        }
        return false;
    }

    @Override
    protected void writeRenderExtras(CompoundTag tag) {
        if (this.view.isEmpty()) {
            refreshView();
            this.syncedView = this.view;
        }
        tag.merge(this.view);
    }

    @Override
    protected void readRenderExtras(ValueInput input) {
        this.readout = input.getIntOr("Readout", GridReadout.REST);
        readView(input);
    }

    /** Machines shed by a Grid Controller are working machines; a grid's own blocks never are. */
    @Override
    public boolean shedable() {
        return false;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container." + machineId().replace(':', '.'));
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new CityMenu(containerId, inventory, this, this.data);
    }

    //? if >=1.21.6 {
    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
    //?} else {
    /*@Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ValueOutput output = ValueOutput.of(tag, registries);
    *///?}
        saveCity(SaveAdapters.writer(output));
    }

    //? if >=1.21.6 {
    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
    //?} else {
    /*@Override
    protected void loadAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ValueInput input = ValueInput.of(tag, registries);
    *///?}
        loadCity(SaveAdapters.reader(input));
    }

    /** Take player ids out of the tag that goes to clients. */
    protected void stripForClients(CompoundTag tag) {
    }

    @Override
    //? if >=26.4 {
    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider registries) {
    //?} else {
    /*public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
    *///?}
        CompoundTag tag = super.getUpdateTag(registries);
        stripForClients(tag);
        return tag;
    }
}
