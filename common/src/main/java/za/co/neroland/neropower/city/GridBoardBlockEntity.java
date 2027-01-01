package za.co.neroland.neropower.city;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;

import za.co.neroland.nerotech.machine.MachineStatus;

import za.co.neroland.neropower.grid.GridReadout;
import za.co.neroland.neropower.registry.content.CityContent;

/** The Grid Board: shows what the Substation it is linked to shows, on a wall. */
public class GridBoardBlockEntity extends LinkedCityBlockEntity {

    /** Blocks from which the board is drawn and its figures sent. */
    public static final int VIEW_RANGE = 48;

    private GridView shown = GridView.NONE;

    public GridBoardBlockEntity(BlockPos pos, BlockState state) {
        super(CityContent.GRID_BOARD_BE.get(), pos, state);
    }

    public GridView shown() {
        return this.shown;
    }

    @Override
    protected int viewRange() {
        return VIEW_RANGE;
    }

    @Override
    protected void tickSecond(ServerLevel level, BlockPos pos, BlockState state) {
        GridSource source = source(level);
        SubstationBlockEntity substation = source == null ? null : source.gridSubstation();
        this.shown = substation == null ? GridView.NONE : substation.shown();
        if (!this.shown.formed()) {
            setReadout(GridReadout.STALL, MachineStatus.BLOCKED);
        } else {
            switch (this.shown.stage()) {
                case NORMAL -> setReadout(GridReadout.WORK, MachineStatus.IDLE);
                case WARNING, SHEDDING -> setReadout(GridReadout.HOT, MachineStatus.THROTTLED);
                case BLACKOUT -> setReadout(GridReadout.TRIP, MachineStatus.BLOCKED);
            }
        }
        level.updateNeighbourForOutputSignal(pos, state.getBlock());
    }

    /** The same signal as the Substation: 0 while all is well, then 5, 10 and 15. */
    @Override
    public int comparatorSignal() {
        return this.shown.formed() ? this.shown.stage().ordinal() * 5 : 0;
    }

    @Override
    protected void writeView(CompoundTag tag) {
        this.shown.write(tag);
    }

    @Override
    protected void readView(ValueInput input) {
        this.shown = GridView.read(input);
    }
}
