package za.co.neroland.neropower.stellarator;

import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerolandcore.energy.NeroEnergyStorage;
import za.co.neroland.nerolandcore.fluid.GatedFluidView;
import za.co.neroland.nerolandcore.fluid.NeroFluidStorage;
import za.co.neroland.nerolandcore.gas.NeroGasStorage;
import za.co.neroland.nerolandcore.sideconfig.Channel;
import za.co.neroland.nerolandcore.sideconfig.SideConfig;
import za.co.neroland.nerolandcore.sideconfig.SideConfigComponent;
import za.co.neroland.nerolandcore.sideconfig.SidePreset;
import za.co.neroland.nerotech.gas.NeroTechGases;
import za.co.neroland.nerotech.machine.MachineEnergy;
import za.co.neroland.nerotech.machine.MachineStatus;
import za.co.neroland.nerotech.machine.MediumExchange;

import za.co.neroland.neropower.generation.FuelCellGases;
import za.co.neroland.neropower.menu.GaugeTail;
import za.co.neroland.neropower.multiblock.Cell;
import za.co.neroland.neropower.multiblock.LevelProbe;
import za.co.neroland.neropower.multiblock.MultiblockHost;
import za.co.neroland.neropower.multiblock.MultiblockIndex;
import za.co.neroland.neropower.multiblock.Probe;
import za.co.neroland.neropower.multiblock.ShapeResult;
import za.co.neroland.neropower.multiblock.StellaratorShape;
import za.co.neroland.neropower.progression.MilestoneGates;
import za.co.neroland.neropower.progression.OperatorCredit;
import za.co.neroland.neropower.registry.ModParticles;
import za.co.neroland.neropower.registry.ModSounds;
import za.co.neroland.neropower.registry.content.StellaratorContent;
import za.co.neroland.neropower.storage.CoolantTank;
import za.co.neroland.neropower.storage.StorageBlockEntity;
import za.co.neroland.neropower.turbine.PortTransfer;
import za.co.neroland.neropower.turbine.TurbineConfig;

/**
 * The controller of a Stellarator: it checks the ring of the chosen size, keeps its coils cold, charges them from the
 * storage around it and runs the plasma. {@link StellaratorCore} holds the rules. A plasma that is lost chills the ring
 * and vents some coolant; it never breaks a block.
 */
public class StellaratorCoreBlockEntity extends StorageBlockEntity implements MultiblockHost {

    /** What the renderer last found missing and when it looked. Only used on the client. */
    public int[] marks;
    public long marksAt;

    /** Menu actions: choose a size (value 0 to 2), and start or stop. */
    public static final int ACTION_SIZE = 1;
    public static final int ACTION_RUN = 2;

    /** Most energy it holds before it slows down. */
    public static final int BUFFER = 2_000_000;
    public static final int COOLANT_TANK = 12_000;
    /** Steps of the synced power and charge, for the renderer. */
    public static final int STEPS = 20;
    /** Ints the menu reads after the seven shared ones. */
    public static final int EXTRA_DATA = 30;

    private static final Identifier CRYO_COOLANT = Identifier.fromNamespaceAndPath("nerotech", "cryo_coolant");

    private final StellaratorCore core = new StellaratorCore();
    private final CoolantTank coolant = new CoolantTank(COOLANT_TANK, this::setChanged);
    private final FuelCellGases.Tank deuterium = new FuelCellGases.Tank(4_000, StellaratorCoreBlockEntity::isDeuterium,
            this::setChanged);
    private final FuelCellGases.Tank helium3 = new FuelCellGases.Tank(4_000, StellaratorCoreBlockEntity::isHelium3,
            this::setChanged);
    private final FuelCellGases.Inlets inlets = new FuelCellGases.Inlets(this.deuterium, this.helium3);
    private final int phaseSeed = System.identityHashCode(this);

    /** While the coils charge this is their charge, and otherwise the energy waiting to be taken. */
    private final NeroEnergyStorage view = new NeroEnergyStorage() {
        @Override
        public long getAmount() {
            return charging() ? StellaratorCoreBlockEntity.this.core.charge() : energyBuffer().getAmount();
        }

        @Override
        public long getCapacity() {
            return charging() ? numbers().charge() : energyBuffer().getCapacity();
        }

        @Override
        public long insert(long maxAmount, boolean simulate) {
            if (!charging() || maxAmount <= 0L) {
                return 0L;
            }
            long room = Math.min(maxAmount, StellaratorCoreBlockEntity.this.core.chargeRoom(numbers()));
            if (simulate || room <= 0L) {
                return Math.max(0L, room);
            }
            long taken = StellaratorCoreBlockEntity.this.core.addCharge(numbers(), room);
            if (taken > 0L) {
                setChanged();
            }
            return taken;
        }

        @Override
        public long extract(long maxAmount, boolean simulate) {
            return charging() ? 0L : energyBuffer().extract(maxAmount, simulate);
        }
    };

    private boolean recheckDue = true;
    private boolean formed;
    /** The ring was whole when it was saved, and not all of it has been loaded since. */
    private boolean unsure;
    /** What the blocks of the ring were last told to show, and for which ring. Never saved. */
    private int dressed = -1;
    private int dressedSize;
    @Nullable
    private Direction dressedOut;
    private boolean running;
    private int size;
    private int missingCoils;
    private int missingVessels;
    private boolean litRecorded;
    private boolean fullRecorded;
    @Nullable
    private UUID litTried;
    @Nullable
    private UUID fullTried;

    // What the client is told for drawing.
    private int phaseShown;
    private int powerShown;
    private int chargeShown;
    private int warmthShown;
    private long syncedBuckets = Long.MIN_VALUE;

    @SuppressWarnings("this-escape")
    public StellaratorCoreBlockEntity(BlockPos pos, BlockState state) {
        super(StellaratorContent.CORE_BE.get(), pos, state, 0, BUFFER, BUFFER);
        setupSideConfig(SideConfig.builder()
                .channel(Channel.ENERGY)
                .channel(Channel.GAS)
                .defaultPreset(SidePreset.STORAGE)
                .preset(Channel.GAS, SidePreset.STORAGE)
                .autoEject(Channel.ENERGY, true)
                .autoInput(Channel.GAS, true)
                .build());
        sideConfig().withGas(() -> this.inlets);
    }

    private static boolean isDeuterium(@Nullable Identifier gas) {
        return NeroTechGases.DEUTERIUM.equals(gas);
    }

    private static boolean isHelium3(@Nullable Identifier gas) {
        return NeroTechGases.HELIUM_3.equals(gas);
    }

    public StellaratorCore.Numbers numbers() {
        return StellaratorConfig.numbers(this.size);
    }

    private boolean charging() {
        return this.formed && this.core.phase() == StellaratorCore.Phase.CHARGING;
    }

    @Override
    public NeroEnergyStorage getEnergy() {
        return this.view == null ? energyBuffer() : this.view;
    }

    public StellaratorCore core() {
        return this.core;
    }

    public boolean formed() {
        return this.formed;
    }

    public boolean running() {
        return this.running;
    }

    /** The chosen size, 0 to 2. */
    public int size() {
        return this.size;
    }

    public StellaratorCore.Phase shownPhase() {
        return StellaratorCore.Phase.of(this.phaseShown);
    }

    /** Output for drawing, 0 to 1. */
    public float shownPower() {
        return this.powerShown / (float) STEPS;
    }

    public float shownCharge() {
        return this.chargeShown / (float) STEPS;
    }

    /** 0 is as cold as it gets, 1 is as warm as the room. */
    public float shownWarmth() {
        return this.warmthShown / (float) STEPS;
    }

    @Nullable
    @Override
    public NeroFluidStorage fluidStorage(@Nullable Direction side) {
        return this.coolant;
    }

    @Override
    public List<GatedFluidView> standardFluidViews(@Nullable Direction side) {
        return List.of(gatedView(this.coolant, Channel.FLUID, side));
    }

    @Nullable
    @Override
    public NeroGasStorage gasStorage(@Nullable Direction side) {
        SideConfigComponent config = sideConfig();
        return config == null ? this.inlets : config.gasView(side);
    }

    @Override
    protected void exchangeMedia(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return;
        }
        int interval = TurbineConfig.portTransferInterval();
        if (!PortTransfer.due(level.getGameTime(), PortTransfer.phase(this.phaseSeed, interval), interval)) {
            return;
        }
        SideConfigComponent config = sideConfig();
        if (config == null || !config.config().has(Channel.GAS) || !config.config().get(Channel.GAS).autoInput()) {
            return;
        }
        if (this.deuterium.getAmount() < this.deuterium.getCapacity()) {
            MediumExchange.pullGas(level, pos, config, this.deuterium, mode -> PortTransfer.pulls(mode, true),
                    StellaratorCoreBlockEntity::isDeuterium, other -> other instanceof StellaratorCoreBlockEntity);
        }
        if (this.helium3.getAmount() < this.helium3.getCapacity()) {
            MediumExchange.pullGas(level, pos, config, this.helium3, mode -> PortTransfer.pulls(mode, true),
                    StellaratorCoreBlockEntity::isHelium3, other -> other instanceof StellaratorCoreBlockEntity);
        }
    }

    @Override
    public void markStructureDirty() {
        this.recheckDue = true;
    }

    /** What a block of the world is to the ring. */
    public static Cell cellOf(BlockState state) {
        if (state.is(StellaratorContent.COIL.get())) {
            return Cell.STELLARATOR_COIL;
        }
        if (state.is(StellaratorContent.VESSEL.get())) {
            return Cell.STELLARATOR_VESSEL;
        }
        if (state.is(StellaratorContent.CORE.get())) {
            return Cell.STELLARATOR_CORE;
        }
        return state.isAir() ? Cell.AIR : Cell.OTHER;
    }

    private void revalidate(Level level, BlockPos pos, BlockState state) {
        if (!this.recheckDue || !MultiblockIndex.tryRevalidate(level.dimension(), level.getGameTime())) {
            return;
        }
        this.recheckDue = false;
        Direction out = state.getValue(StellaratorCoreBlock.FACING);
        Probe probe = new LevelProbe(level, StellaratorCoreBlockEntity::cellOf);
        this.dressed = -1;
        this.unsure = this.formed && !probe.loaded(StellaratorShape.bounds(pos.getX(), pos.getY(), pos.getZ(),
                out.getStepX(), out.getStepZ(), this.size));
        if (this.unsure) {
            return; // it stays what it was until all of it can be looked at
        }
        ShapeResult result = StellaratorShape.evaluate(probe, pos.getX(), pos.getY(), pos.getZ(),
                out.getStepX(), out.getStepZ(), this.size);
        boolean was = this.formed;
        this.formed = result.valid();
        if (this.formed) {
            MultiblockIndex.register(level.dimension(), pos.asLong(), result.bounds(), this::markStructureDirty);
            this.missingCoils = 0;
            this.missingVessels = 0;
        } else {
            MultiblockIndex.unregister(level.dimension(), pos.asLong());
            this.missingCoils = missing(probe, pos, out, Cell.STELLARATOR_COIL);
            this.missingVessels = missing(probe, pos, out, Cell.STELLARATOR_VESSEL);
            if (this.core.broken()) {
                collapse(level, pos, out);
            }
        }
        if (was != this.formed) {
            setChanged();
        }
    }

    private int missing(Probe probe, BlockPos pos, Direction out, Cell cell) {
        return StellaratorShape.missing(probe, pos.getX(), pos.getY(), pos.getZ(), out.getStepX(), out.getStepZ(),
                this.size, cell);
    }

    /** A press on the screen, already checked by the menu. */
    public boolean press(int action, int value) {
        if (action == ACTION_RUN) {
            this.running = !this.running;
        } else if (action == ACTION_SIZE && value >= 0 && value < StellaratorShape.SIZES && value != this.size
                && !this.running) {
            this.size = value;
            this.formed = false;
            this.recheckDue = true;
        } else {
            return false;
        }
        setChanged();
        return true;
    }

    /** Set up a ring for the gallery or the demo world. It shows its plasma, takes nothing and gives nothing. */
    public void exhibit(int chosenSize) {
        this.size = chosenSize;
        this.running = true;
        this.recheckDue = true;
        markGalleryExhibit();
    }

    @Override
    protected void tickMachine(Level level, BlockPos pos, BlockState state) {
        if (level.getGameTime() % 100 == Math.floorMod(this.phaseSeed, 100) && (!this.formed || this.unsure)) {
            this.recheckDue = true; // a ring whose far side was not loaded when it was looked at
        }
        revalidate(level, pos, state);
        StellaratorCore.Numbers numbers = numbers();
        this.deuterium.resize(Math.max(4_000, numbers.deuterium() * 60L));
        this.helium3.resize(Math.max(4_000, numbers.helium3() * 60L));
        if (isGalleryExhibit()) {
            tickExhibit(numbers);
        } else {
            tickRing(level, pos, state, numbers);
        }
        updateReadout();
        updateShown(numbers);
        boolean burning = this.core.phase() == StellaratorCore.Phase.BURNING;
        setActive(burning);
        dress(level, pos, state.getValue(StellaratorCoreBlock.FACING), !this.formed ? 0 : burning ? 2 : 1);
    }

    /** Tells the blocks of the ring what to show, once for every change. */
    private void dress(Level level, BlockPos pos, Direction out, int ring) {
        if (this.dressedOut != null && (this.dressedOut != out || this.dressedSize != this.size)) {
            undress(level, pos);
        }
        if (ring == this.dressed) {
            return;
        }
        this.dressed = ring;
        this.dressedOut = out;
        this.dressedSize = this.size;
        showParts(level, pos, ring);
    }

    /** The core goes or looks another way: the blocks it drew show themselves again. */
    void undress(Level level, BlockPos pos) {
        if (this.dressedOut != null) {
            showParts(level, pos, 0);
            this.dressedOut = null;
            this.dressed = -1;
        }
    }

    private void showParts(Level level, BlockPos pos, int ring) {
        Direction out = this.dressedOut;
        for (StellaratorShape.Part part : StellaratorShape.plan(this.dressedSize).parts()) {
            StellaratorPartBlock.show(level, pos.offset(part.dx(out.getStepX(), out.getStepZ()), part.up(),
                    part.dz(out.getStepX(), out.getStepZ())), ring);
        }
    }

    private void tickExhibit(StellaratorCore.Numbers numbers) {
        if (this.formed) {
            BuiltInRegistries.FLUID.getOptional(CRYO_COOLANT).ifPresent(
                    cryo -> this.coolant.fill(cryo, COOLANT_TANK, false));
            this.deuterium.fill(NeroTechGases.DEUTERIUM, this.deuterium.getCapacity(), false);
            this.helium3.fill(NeroTechGases.HELIUM_3, this.helium3.getCapacity(), false);
            this.core.show(numbers);
        }
    }

    private void tickRing(Level level, BlockPos pos, BlockState state, StellaratorCore.Numbers numbers) {
        if (charging() && energyBuffer().getAmount() > 0L) {
            long own = this.core.addCharge(numbers, Math.min(energyBuffer().getAmount(), this.core.chargeRoom(numbers)));
            energyBuffer().consume((int) own);
        }
        long room = energyBuffer().getCapacity() - energyBuffer().getAmount();
        StellaratorCore.Used used = this.core.tick(numbers, this.formed && this.running, new StellaratorCore.Supply(
                (int) this.coolant.getAmount(), (int) this.deuterium.getAmount(), (int) this.helium3.getAmount(), room));
        if (used.coolant() > 0) {
            this.coolant.drain(used.coolant(), false);
        }
        if (used.deuterium() > 0) {
            this.deuterium.drain(used.deuterium(), false);
            this.helium3.drain(used.helium3(), false);
        }
        if (used.made() > 0L) {
            energyBuffer().generate((int) used.made());
        }
        if (used.lit()) {
            sound(level, pos, ModSounds.STELLARATOR_IGNITE.get());
        }
        if (used.collapsed()) {
            collapse(level, pos, state.getValue(StellaratorCoreBlock.FACING));
        }
        if (!charging()) {
            MachineEnergy.pushToNeighbours(level, pos, energyBuffer(), numbers.output() * 4L, sideConfig());
        }
        credit(level, numbers);
    }

    private void credit(Level level, StellaratorCore.Numbers numbers) {
        if (!(level instanceof ServerLevel serverLevel) || this.core.phase() != StellaratorCore.Phase.BURNING
                || this.core.lastOutput() <= 0L) {
            return;
        }
        UUID operator = lastOperator().orElse(null);
        if (!this.litRecorded) {
            this.litRecorded = true;
            MilestoneGates.record(serverLevel, ownerId(), MilestoneGates.STELLARATOR_LIT);
        }
        if (OperatorCredit.shouldTry(true, operator, this.litTried) && MilestoneGates.online(serverLevel, operator)) {
            this.litTried = operator;
            MilestoneGates.credit(serverLevel, operator, MilestoneGates.STELLARATOR_LIT);
        }
        if (this.core.power(numbers) < 1000) {
            return;
        }
        if (!this.fullRecorded) {
            this.fullRecorded = true;
            MilestoneGates.record(serverLevel, ownerId(), MilestoneGates.STELLARATOR_FULL);
        }
        if (OperatorCredit.shouldTry(true, operator, this.fullTried) && MilestoneGates.online(serverLevel, operator)) {
            this.fullTried = operator;
            MilestoneGates.credit(serverLevel, operator, MilestoneGates.STELLARATOR_FULL);
        }
    }

    private static void sound(Level level, BlockPos pos, net.minecraft.sounds.SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.5F, 1.0F);
    }

    /** The plasma is gone: its heat boils off half the coolant, and the ring steams. */
    private void collapse(Level level, BlockPos pos, Direction out) {
        this.coolant.drain(this.coolant.getAmount() / 2L, false);
        setChanged();
        sound(level, pos, ModSounds.STELLARATOR_COLLAPSE.get());
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        List<StellaratorShape.Part> path = StellaratorShape.plan(this.size).path();
        for (int i = 0; i < path.size(); i += 2) {
            StellaratorShape.Part part = path.get(i);
            serverLevel.sendParticles(ModParticles.QUENCH_VAPOUR.get(),
                    pos.getX() + part.dx(out.getStepX(), out.getStepZ()) + 0.5D, pos.getY() + 1.2D,
                    pos.getZ() + part.dz(out.getStepX(), out.getStepZ()) + 0.5D, 3, 0.4D, 0.4D, 0.4D, 0.02D);
        }
    }

    private void updateReadout() {
        StellaratorCore.Phase phase = this.core.phase();
        if (!this.formed) {
            setReadout(READOUT_STALL, STALL_NOT_FORMED, MachineStatus.UNFORMED);
        } else if (phase == StellaratorCore.Phase.COLLAPSED) {
            setReadout(READOUT_FAIL, STALL_NONE, MachineStatus.BLOCKED);
        } else if (phase == StellaratorCore.Phase.OFF) {
            setReadout(READOUT_REST, STALL_NONE, MachineStatus.IDLE);
        } else if (!isGalleryExhibit() && this.coolant.getAmount() < numbers().coolant()) {
            setReadout(phase == StellaratorCore.Phase.BURNING ? READOUT_HOT : READOUT_STALL, STALL_NO_COOLANT,
                    MachineStatus.STARVED);
        } else if (phase == StellaratorCore.Phase.BURNING && this.core.lastOutput() > 0L || isGalleryExhibit()) {
            setReadout(READOUT_WORK, STALL_NONE, MachineStatus.RUNNING);
        } else if (phase == StellaratorCore.Phase.BURNING) {
            boolean full = energyBuffer().getAmount() >= energyBuffer().getCapacity();
            setReadout(READOUT_STALL, full ? STALL_BUFFER_FULL : STALL_NO_FUEL,
                    full ? MachineStatus.BLOCKED : MachineStatus.STARVED);
        } else if (phase == StellaratorCore.Phase.READY) {
            setReadout(READOUT_STALL, STALL_NO_FUEL, MachineStatus.STARVED);
        } else {
            setReadout(READOUT_REST, STALL_NONE, MachineStatus.IDLE);
        }
    }

    private void updateShown(StellaratorCore.Numbers numbers) {
        this.phaseShown = this.core.phase().ordinal();
        this.powerShown = this.core.phase() == StellaratorCore.Phase.BURNING
                ? Math.max(1, this.core.power(numbers) * STEPS / 1000) : 0;
        this.chargeShown = (int) Math.min(STEPS, this.core.charge() * STEPS / Math.max(1L, numbers.charge()));
        this.warmthShown = (int) ((long) this.core.warmth() * STEPS / StellaratorCore.WARM);
    }

    @Override
    protected boolean bucketsDirty() {
        long packed = this.phaseShown | (long) this.powerShown << 4 | (long) this.chargeShown << 10
                | (long) this.warmthShown << 16 | (long) this.size << 22 | (this.formed ? 1L : 0L) << 25
                | (this.running ? 1L : 0L) << 26;
        boolean dirty = packed != this.syncedBuckets;
        this.syncedBuckets = packed;
        return dirty;
    }

    @Override
    protected void writeBuckets(CompoundTag tag) {
        tag.putInt("PhaseShown", this.phaseShown);
        tag.putInt("PowerShown", this.powerShown);
        tag.putInt("ChargeShown", this.chargeShown);
        tag.putInt("WarmthShown", this.warmthShown);
        tag.putInt("RingSize", this.size);
        tag.putBoolean("RingFormed", this.formed);
        tag.putBoolean("Running", this.running);
    }

    @Override
    protected void readBuckets(ValueInput input) {
        this.phaseShown = input.getIntOr("PhaseShown", 0);
        this.powerShown = input.getIntOr("PowerShown", 0);
        this.chargeShown = input.getIntOr("ChargeShown", 0);
        this.warmthShown = input.getIntOr("WarmthShown", STEPS);
        this.size = clampSize(input.getIntOr("RingSize", 0));
        this.formed = input.getBooleanOr("RingFormed", false);
        this.running = input.getBooleanOr("Running", false);
    }

    private static int clampSize(int value) {
        return Math.max(0, Math.min(StellaratorShape.SIZES - 1, value));
    }

    @Override
    protected int extraDataCount() {
        return EXTRA_DATA;
    }

    @Override
    protected int extraData(int index) {
        StellaratorCore.Numbers n = numbers();
        return switch (index) {
            case 0 -> this.core.phase().ordinal();
            case 1 -> this.size;
            case 2 -> (this.running ? 1 : 0) | (this.formed ? 2 : 0);
            case 3 -> (int) (this.core.warmth() * 1000L / StellaratorCore.WARM);
            case 4 -> this.core.power(n);
            case 5 -> this.missingCoils;
            case 6 -> this.missingVessels;
            case 7 -> readoutCode();
            case 8 -> stallCause();
            case 9 -> GaugeTail.hi2(this.coolant.getAmount());
            case 10 -> GaugeTail.lo2(this.coolant.getAmount());
            case 11 -> GaugeTail.hi2(this.deuterium.getAmount());
            case 12 -> GaugeTail.lo2(this.deuterium.getAmount());
            case 13 -> GaugeTail.hi2(this.helium3.getAmount());
            case 14 -> GaugeTail.lo2(this.helium3.getAmount());
            case 15 -> GaugeTail.hi2(this.deuterium.getCapacity());
            case 16 -> GaugeTail.lo2(this.deuterium.getCapacity());
            case 17 -> GaugeTail.hi2(this.helium3.getCapacity());
            case 18 -> GaugeTail.lo2(this.helium3.getCapacity());
            case 19 -> (int) (this.core.charge() * 1000L / Math.max(1L, n.charge()));
            case 20 -> GaugeTail.hi2(this.core.lastOutput());
            case 21 -> GaugeTail.lo2(this.core.lastOutput());
            case 22 -> GaugeTail.hi2(n.output());
            case 23 -> GaugeTail.lo2(n.output());
            case 24 -> GaugeTail.hi2(n.charge() / 1000L);
            case 25 -> GaugeTail.lo2(n.charge() / 1000L);
            case 26 -> n.coolant();
            case 27 -> n.deuterium();
            case 28 -> n.helium3();
            case 29 -> n.climbTicks() <= 0 ? 0 : (int) Math.min(32_000L,
                    (n.climbTicks() - (long) this.core.climb()) / 20L);
            default -> 0;
        };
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
        output.putInt("StellPhase", this.core.phase().ordinal());
        output.putInt("StellWarmth", this.core.warmth());
        output.putLong("StellCharge", this.core.charge());
        output.putInt("StellClimb", this.core.climb());
        output.putInt("StellFuel", this.core.fuel());
        output.putInt("StellSize", this.size);
        output.putBoolean("StellRunning", this.running);
        output.putBoolean("StellFormed", this.formed);
        this.coolant.save(output);
        this.deuterium.save(output, "Deuterium");
        this.helium3.save(output, "Helium3");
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
        if (input.getIntOr("RdOut", -1) >= 0) {
            return; // a client update tag: the render surface was read by the base
        }
        this.core.restore(input.getIntOr("StellPhase", 0), input.getIntOr("StellWarmth", StellaratorCore.WARM),
                input.getLongOr("StellCharge", 0L), input.getIntOr("StellClimb", 0), input.getIntOr("StellFuel", 0));
        this.size = clampSize(input.getIntOr("StellSize", 0));
        this.running = input.getBooleanOr("StellRunning", false);
        this.formed = input.getBooleanOr("StellFormed", false);
        this.coolant.load(input);
        this.deuterium.load(input, "Deuterium");
        this.helium3.load(input, "Helium3");
        this.recheckDue = true;
    }

    //? if >=1.21.5 {
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        Level level = getLevel();
        if (level != null && !level.isClientSide()) {
            undress(level, pos);
        }
        super.preRemoveSideEffects(pos, state);
    }
    //?}

    @Override
    public void setRemoved() {
        super.setRemoved();
        Level level = getLevel();
        if (level != null && !level.isClientSide()) {
            MultiblockIndex.unregister(level.dimension(), this.worldPosition.asLong());
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.neropower.stellarator_core");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        this.recheckDue = true; // opening the screen looks at the ring again
        return new StellaratorMenu(containerId, playerInventory, this, this.data);
    }
}
