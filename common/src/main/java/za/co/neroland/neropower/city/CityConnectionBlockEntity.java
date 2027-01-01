package za.co.neroland.neropower.city;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;

import za.co.neroland.nerolandcore.sideconfig.Channel;
import za.co.neroland.nerolandcore.sideconfig.RelativeFace;
import za.co.neroland.nerolandcore.sideconfig.SideConfig;
import za.co.neroland.nerolandcore.sideconfig.SideMode;
import za.co.neroland.nerolandcore.sideconfig.SidePreset;
import za.co.neroland.nerotech.machine.MachineStatus;

import za.co.neroland.neropower.data.SaveKeys;
import za.co.neroland.neropower.grid.GridReadout;
import za.co.neroland.neropower.machine.NeroPowerMachineBlock;
import za.co.neroland.neropower.machine.NeroPowerMachineBlock.VisualStatus;
import za.co.neroland.neropower.registry.content.CityContent;

/**
 * The City Connection: where a grid's cable meets a town. Power goes in at every side and at the bottom and
 * comes out at the top, so the cables that fill it cannot drain it. NeroColonies shares what it holds when it
 * stands in a colony's Grid Office; it has no owner and knows nobody.
 */
public class CityConnectionBlockEntity extends CityBlockEntity {

    public CityConnectionBlockEntity(BlockPos pos, BlockState state) {
        super(CityContent.CITY_CONNECTION_BE.get(), pos, state, CityConfig.connectionCapacity(),
                CityConfig.connectionCapacity(), SidePreset.ALL_INPUT);
    }

    @Override
    protected void adjustFaces(SideConfig config) {
        config.setMode(Channel.ENERGY, RelativeFace.TOP, SideMode.OUTPUT);
    }

    @Override
    protected void tickSecond(ServerLevel level, BlockPos pos, BlockState state) {
        boolean holds = this.energy.getAmount() > 0L;
        setActive(holds);
        setReadout(holds ? GridReadout.WORK : GridReadout.STALL, holds ? MachineStatus.IDLE : MachineStatus.BLOCKED);
        NeroPowerMachineBlock.applyStatus(level, pos, holds ? VisualStatus.WORKING : VisualStatus.STARVED);
        level.updateNeighbourForOutputSignal(pos, state.getBlock());
    }

    /** How full it is, 0 to 15. */
    @Override
    public int comparatorSignal() {
        long capacity = Math.max(1L, this.energy.getCapacity());
        return (int) Math.min(15L, this.energy.getAmount() * 15L / capacity);
    }

    private long shownHeld;
    private long shownCapacity;

    public long shownHeld() {
        return this.shownHeld;
    }

    public long shownCapacity() {
        return this.shownCapacity;
    }

    @Override
    protected void writeView(CompoundTag tag) {
        tag.putLong("Held", this.energy.getAmount());
        tag.putLong("Room", this.energy.getCapacity());
    }

    @Override
    protected void readView(ValueInput input) {
        this.shownHeld = input.getLongOr("Held", 0L);
        this.shownCapacity = input.getLongOr("Room", 0L);
    }

    @Override
    protected void saveCity(SaveKeys.Writer out) {
    }

    @Override
    protected void loadCity(SaveKeys.Reader in) {
    }
}
