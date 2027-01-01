package za.co.neroland.neropower.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;

import za.co.neroland.nerolandcore.economy.CoreCurrencies;
import za.co.neroland.nerolandcore.economy.CurrencyApi;
import za.co.neroland.nerolandcore.energy.NeroEnergyStorage;
import za.co.neroland.nerolandcore.platform.EnergyLookup;
import za.co.neroland.nerolandcore.sideconfig.Channel;
import za.co.neroland.nerolandcore.sideconfig.RelativeFace;
import za.co.neroland.nerolandcore.sideconfig.SideConfig;
import za.co.neroland.nerolandcore.sideconfig.SideMode;
import za.co.neroland.nerolandcore.sideconfig.SidePreset;
import za.co.neroland.nerotech.machine.NeroTechMachineBlock;
import za.co.neroland.nerotech.machine.MachineStatus;

import za.co.neroland.neropower.NeroPowerCommon;
import za.co.neroland.neropower.data.SaveKeys;
import za.co.neroland.neropower.grid.GridReadout;
import za.co.neroland.neropower.machine.NeroPowerMachineBlock;
import za.co.neroland.neropower.machine.NeroPowerMachineBlock.VisualStatus;
import za.co.neroland.neropower.registry.content.CityContent;

/**
 * The Power Meter: energy goes in at the back and out at the front, and every unit is counted. It can close the
 * line for the day at a limit, and with an economy its owner can sell what passes: another player accepts the
 * price at the meter first, and pays ahead in small lots.
 *
 * <p>It holds two player ids, the owner's and the customer's. Neither ever reaches a client, a log or the app.
 */
public class PowerMeterBlockEntity extends CityBlockEntity {

    public static final int ACTION_SWITCH = 1;
    public static final int ACTION_LIMIT = 2;
    /** Value: 0 to 3 for minus 10, minus 1, plus 1 and plus 10. */
    public static final int ACTION_PRICE = 3;
    public static final int ACTION_CANCEL = 4;
    public static final int ACTION_RESET_TOTAL = 5;
    /** Accept a price: this plus its thousands, with the rest of it as the value, so nobody pays a price unseen. */
    public static final int ACTION_ACCEPT = 10;

    private static final int[] PRICE_STEPS = {-10, -1, 1, 10};
    private static final long WARN_SECONDS = 60L;
    private static final String REASON = "power_meter";

    private final CityOwner owner = new CityOwner("LinkOwner");
    private final CityOwner customer = new CityOwner("Customer");

    private boolean on = true;
    private int limit;
    private int price;
    private int acceptedPrice;
    private long credit;
    private long total;
    private long today;
    private long day;

    private long passedThisSecond;
    private long lastSecond;
    private long tick = -1L;
    private long passedThisTick;
    private boolean warned;
    private boolean unpaid;
    private boolean priced;
    private boolean sold;

    /** The line itself: takes energy while there is room, and counts what leaves. */
    private final NeroEnergyStorage line = new NeroEnergyStorage() {
        @Override
        public long getAmount() {
            return PowerMeterBlockEntity.this.energy.getAmount();
        }

        @Override
        public long getCapacity() {
            return PowerMeterBlockEntity.this.energy.getCapacity();
        }

        @Override
        public long insert(long maxAmount, boolean simulate) {
            return maxAmount > 0L && passable() > 0L ? PowerMeterBlockEntity.this.energy.insert(maxAmount, simulate) : 0L;
        }

        @Override
        public long extract(long maxAmount, boolean simulate) {
            long give = Math.min(Math.max(0L, maxAmount), passable());
            if (give <= 0L) {
                return 0L;
            }
            long moved = PowerMeterBlockEntity.this.energy.extract(give, simulate);
            if (!simulate) {
                count(moved);
            }
            return moved;
        }
    };

    public PowerMeterBlockEntity(BlockPos pos, BlockState state) {
        super(CityContent.POWER_METER_BE.get(), pos, state, CityConfig.meterMaxRate(), CityConfig.meterMaxRate(),
                SidePreset.ALL_DISABLED);
    }

    @Override
    protected void adjustFaces(SideConfig config) {
        config.setMode(Channel.ENERGY, RelativeFace.BACK, SideMode.INPUT);
        config.setMode(Channel.ENERGY, RelativeFace.FRONT, SideMode.OUTPUT);
    }

    @Override
    public NeroEnergyStorage getEnergy() {
        return this.line;
    }

    public boolean switchedOn() {
        return this.on;
    }

    public long limit() {
        return MeterRules.limit(this.limit);
    }

    public int price() {
        return this.price;
    }

    public long total() {
        return this.total;
    }

    public long today() {
        return this.today;
    }

    /** Energy that passed in the last second. */
    public long lastSecond() {
        return this.lastSecond;
    }

    public long credit() {
        return this.credit;
    }

    /** Whether an economy is there, so a price means something. */
    public boolean priced() {
        return this.priced;
    }

    /** Whether somebody has accepted the price. */
    public boolean sold() {
        return this.sold;
    }

    /** Whether the customer has run out of credits. */
    public boolean unpaid() {
        return this.unpaid;
    }

    /** 1 for the owner, 2 for the customer, 0 for everybody else. */
    @Override
    protected int role(ServerPlayer player) {
        return this.owner.is(player) ? 1 : this.customer.is(player) ? 2 : 0;
    }

    @Override
    protected void placedBy(ServerPlayer player) {
        this.owner.set(player);
        setChanged();
    }

    /** Whether what passes has to be paid: a price, an economy, and not the owner's own line. */
    private boolean selling() {
        return this.price > 0 && this.owner.present() && CityConfig.meterSales() && CurrencyApi.hasRealProvider()
                && !(this.customer.present() && this.customer.id().equals(this.owner.id()));
    }

    private long passable() {
        if (this.level == null) {
            return 0L;
        }
        long now = this.level.getGameTime();
        if (now != this.tick) {
            this.tick = now;
            this.passedThisTick = 0L;
            long today = MeterRules.day(now);
            if (today != this.day) {
                this.day = today;
                this.today = 0L;
            }
        }
        return MeterRules.passable(this.on, CityConfig.meterMaxRate() - this.passedThisTick, limit(), this.today,
                selling(), this.credit);
    }

    private void count(long moved) {
        if (moved <= 0L) {
            return;
        }
        this.passedThisTick += moved;
        this.passedThisSecond += moved;
        this.today += moved;
        this.total += moved;
        if (selling()) {
            this.credit -= moved;
        }
        setChanged();
    }

    @Override
    protected void tickFast(ServerLevel level, BlockPos pos, BlockState state) {
        if (passable() <= 0L) {
            return;
        }
        Direction front = state.getValue(NeroTechMachineBlock.FACING);
        BlockPos from = pos.relative(front.getOpposite());
        long room = this.energy.getCapacity() - this.energy.getAmount();
        if (room > 0L && level.hasChunkAt(from)) {
            NeroEnergyStorage source = EnergyLookup.INSTANCE.find(level, from, front);
            if (source != null && source.canExtract()) {
                this.energy.insert(source.extract(room, false), false);
            }
        }
        BlockPos to = pos.relative(front);
        if (this.energy.getAmount() > 0L && level.hasChunkAt(to)) {
            NeroEnergyStorage sink = EnergyLookup.INSTANCE.find(level, to, front.getOpposite());
            long give = this.line.extract(this.energy.getAmount(), true);
            if (sink != null && give > 0L) {
                this.line.extract(sink.insert(give, false), false);
            }
        }
    }

    @Override
    protected void tickSecond(ServerLevel level, BlockPos pos, BlockState state) {
        if (this.owner.checkErased(level.getServer())) {
            cancelSale();
        }
        if (this.customer.checkErased(level.getServer())) {
            cancelSale();
        }
        this.lastSecond = this.passedThisSecond;
        this.passedThisSecond = 0L;
        this.priced = CityConfig.meterSales() && CurrencyApi.hasRealProvider();
        buyAhead(level);
        this.sold = this.customer.present();

        boolean open = passable() > 0L;
        boolean moves = this.lastSecond > 0L;
        setActive(moves);
        setReadout(!this.on ? GridReadout.REST : !open ? GridReadout.TRIP : moves ? GridReadout.WORK : GridReadout.REST,
                this.on && !open ? MachineStatus.BLOCKED : MachineStatus.IDLE);
        NeroPowerMachineBlock.applyStatus(level, pos, !this.on ? VisualStatus.IDLE : !open ? VisualStatus.TRIPPED
                : moves ? VisualStatus.WORKING : VisualStatus.STARVED);
        level.updateNeighbourForOutputSignal(pos, state.getBlock());
    }

    /** Buy the next lots from the customer, who agreed to exactly this price. */
    private void buyAhead(ServerLevel level) {
        this.unpaid = false;
        if (!this.on || !selling() || !this.customer.present() || this.acceptedPrice != this.price) {
            return;
        }
        long balance = CurrencyApi.getBalance(this.customer.id(), CoreCurrencies.CREDITS);
        long wanted = MeterRules.lotsToBuy(this.credit, this.lastSecond);
        long lots = MeterRules.affordable(wanted, balance, this.price);
        if (lots > 0L && CurrencyApi.transfer(this.customer.id(), this.owner.id(), CoreCurrencies.CREDITS,
                lots * this.price, NeroPowerCommon.MOD_ID, REASON)) {
            this.credit += lots * MeterRules.LOT;
            balance -= lots * this.price;
            setChanged();
        }
        this.unpaid = this.credit <= 0L;
        boolean low = this.unpaid
                || MeterRules.secondsLeft(this.credit, balance, this.price, this.lastSecond) < WARN_SECONDS;
        if (low && !this.warned) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(this.customer.id());
            if (player != null) {
                player.sendSystemMessage(Component.translatable("neropower.meter.low"), true);
            }
        }
        this.warned = low;
    }

    private void cancelSale() {
        this.customer.clear();
        this.acceptedPrice = 0;
        this.warned = false;
        setChanged();
    }

    private boolean mayManage(ServerPlayer player) {
        return !this.owner.present() || this.owner.is(player) || CityLinking.gamemaster(player);
    }

    @Override
    public boolean press(ServerLevel level, ServerPlayer player, int action, int value) {
        if (action >= ACTION_ACCEPT && action <= ACTION_ACCEPT + MeterRules.MAX_PRICE / 1000) {
            int seen = (action - ACTION_ACCEPT) * 1000 + value;
            if (this.price <= 0 || seen != this.price || !this.owner.present() || !this.priced
                    || this.customer.present()) {
                return false;
            }
            this.customer.set(player);
            this.acceptedPrice = seen;
            this.sold = true;
            return true;
        }
        if (action == ACTION_CANCEL) {
            if (!this.customer.present() || !this.customer.is(player) && !mayManage(player)) {
                return false;
            }
            cancelSale();
            this.sold = false;
            return true;
        }
        if (!mayManage(player)) {
            player.sendSystemMessage(Component.translatable("neropower.meter.not_owner"), true);
            return false;
        }
        switch (action) {
            case ACTION_SWITCH -> this.on = !this.on;
            case ACTION_LIMIT -> this.limit = (this.limit + 1) % MeterRules.limits();
            case ACTION_RESET_TOTAL -> this.total = 0L;
            case ACTION_PRICE -> {
                if (value >= PRICE_STEPS.length) {
                    return false;
                }
                if (!this.owner.present()) {
                    this.owner.set(player);
                }
                int next = MeterRules.price(this.price, PRICE_STEPS[value]);
                if (next != this.price) {
                    this.price = next;
                    cancelSale();
                    this.sold = false;
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public int comparatorSignal() {
        return MeterRules.signal(limit(), this.today, this.lastSecond, (long) CityConfig.meterMaxRate() * SECOND);
    }

    @Override
    protected void writeView(CompoundTag tag) {
        tag.putBoolean("On", this.on);
        tag.putInt("Limit", this.limit);
        tag.putInt("Price", this.price);
        tag.putLong("Credit", this.credit);
        tag.putLong("Total", this.total);
        tag.putLong("Today", this.today);
        tag.putLong("Second", this.lastSecond);
        tag.putBoolean("Priced", this.priced);
        tag.putBoolean("Sold", this.sold);
        tag.putBoolean("Unpaid", this.unpaid);
    }

    @Override
    protected void readView(ValueInput input) {
        this.on = input.getBooleanOr("On", true);
        this.limit = input.getIntOr("Limit", 0);
        this.price = input.getIntOr("Price", 0);
        this.credit = input.getLongOr("Credit", 0L);
        this.total = input.getLongOr("Total", 0L);
        this.today = input.getLongOr("Today", 0L);
        this.lastSecond = input.getLongOr("Second", 0L);
        this.priced = input.getBooleanOr("Priced", false);
        this.sold = input.getBooleanOr("Sold", false);
        this.unpaid = input.getBooleanOr("Unpaid", false);
    }

    @Override
    protected void saveCity(SaveKeys.Writer out) {
        this.owner.save(out);
        this.customer.save(out);
        out.putBoolean("MeterOn", this.on);
        out.putInt("MeterLimit", this.limit);
        out.putInt("MeterPrice", this.price);
        out.putInt("MeterAccepted", this.acceptedPrice);
        out.putLong("MeterCredit", this.credit);
        out.putLong("MeterTotal", this.total);
        out.putLong("MeterToday", this.today);
        out.putLong("MeterDay", this.day);
    }

    @Override
    protected void loadCity(SaveKeys.Reader in) {
        this.owner.load(in);
        this.customer.load(in);
        this.on = in.getBoolean("MeterOn", true);
        this.limit = in.getInt("MeterLimit", 0);
        this.price = MeterRules.price(in.getInt("MeterPrice", 0), 0);
        this.acceptedPrice = in.getInt("MeterAccepted", 0);
        this.credit = Math.max(0L, in.getLong("MeterCredit", 0L));
        this.total = in.getLong("MeterTotal", 0L);
        this.today = in.getLong("MeterToday", 0L);
        this.day = in.getLong("MeterDay", 0L);
    }

    @Override
    protected void stripForClients(CompoundTag tag) {
        this.owner.strip(tag);
        this.customer.strip(tag);
    }
}
