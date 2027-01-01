package com.mcumod.phases.stark.jarvis;

import com.mcumod.McuMod;
import com.mcumod.assistant.Suits;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase2.gear.SuitReport;
import com.mcumod.phases.stark.ArcGeneratorBlockEntity;
import com.mcumod.phases.stark.ReactorBay;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.craft.WorkshopBlockEntity;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity;
import com.mcumod.phases.stark.platform.DresserBlockEntity;
import com.mcumod.phases.stark.platform.SuitRingBlockEntity;
import com.mcumod.phases.stark.power.CableNetworks;
import com.mcumod.phases.stark.station.KnownStation;
import com.mcumod.phases.stark.station.PodStationBlockEntity;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import team.reborn.energy.api.EnergyStorage;

/** What sensors understand. Whoever has another machine adds its probe; what no probe knows is read for its current, its items and its comparator. */
public final class Probes {

	/** Kinds of machine known here. */
	public static final Identifier ARC_GENERATOR = McuMod.id("arc_generator"), SUIT_STATION = McuMod.id("suit_station"), SUIT_PLATFORM = McuMod.id("suit_platform"), SUIT_RING = McuMod.id("suit_ring"), POD_STATION = McuMod.id("pod_station"), PRODUCTION_LINE = McuMod.id("production_line"), WORKSHOP = McuMod.id("jarvis_workshop"), STORAGE = McuMod.id("energy_storage"),
			CONTAINER = McuMod.id("container"), COMPARATOR = McuMod.id("comparator");
	/** Measures: whether there is a reactor, whether it runs, FE a tick, minutes of palladium. */
	public static final Identifier REACTOR = McuMod.id("reactor"), RUNNING = McuMod.id("running"), OUTPUT = McuMod.id("output"), PALLADIUM = McuMod.id("palladium");
	/** Measure: what the pod of a pod station is doing. */
	public static final Identifier POD = McuMod.id("pod");
	/** Measure: what a workshop is making. */
	public static final Identifier WORK = McuMod.id("work");
	/** Measure: how much of a suit is made. */
	public static final Identifier MAKING = McuMod.id("making");
	/** Measures: the suit that is there, its charge, what its most worn piece has left; then FE in store, items in a container, strength of a comparator. */
	public static final Identifier SUIT = McuMod.id("suit"), CHARGE = McuMod.id("charge"), CONDITION = McuMod.id("condition"), ENERGY = McuMod.id("energy"), ITEMS = McuMod.id("items"), SIGNAL = McuMod.id("signal");

	private static final List<Probe> ALL = new ArrayList<>(List.of(Probes::generator, Probes::pod, Probes::station, Probes::platform, Probes::line, Probes::workshop));

	private Probes() {
	}

	/** While the mod starts. Asked before what is said of any machine, and after those already there. */
	public static void register(Probe probe) {
		ALL.add(probe);
	}

	/**
	 * What stands there says that at this very moment.
	 *
	 * @param side the one that is looked at; null for any
	 */
	public static Reading read(ServerLevel level, BlockPos pos, Direction side) {
		if (!CableNetworks.isThere(level, pos)) return Reading.UNKNOWN;
		BlockPos foot = Wiring.machine(level, pos);
		if (!CableNetworks.isThere(level, foot)) return Reading.UNKNOWN;
		BlockState state = level.getBlockState(foot);
		if (state.isAir() || state.is(StarkBlocks.CABLE) || state.getBlock() instanceof JarvisDeviceBlock) return Reading.NOTHING;
		BlockEntity entity = level.getBlockEntity(foot);
		for (Probe probe : ALL) if (probe.read(level, foot, state, entity, side) instanceof Reading reading) return reading;
		return anything(level, foot, state, entity, side);
	}

	// ------------------------------------------------------------------------------------------------ machines

	private static Reading generator(ServerLevel level, BlockPos pos, BlockState state, BlockEntity entity, Direction side) {
		if (!(entity instanceof ArcGeneratorBlockEntity machine)) return null;
		List<Measure> measures = new ArrayList<>();
		List<Identifier> troubles = new ArrayList<>();
		StarkPower.Output output = machine.output();
		if (output == null) measures.add(Measure.flag(REACTOR, false));
		else {
			measures.add(Measure.flag(RUNNING, machine.isRunning()));
			measures.add(Measure.amount(OUTPUT, machine.rate(), output.rate()));
			palladium(machine.bay(), output.ingot(), measures, troubles);
		}
		return Reading.of(ARC_GENERATOR, measures, troubles);
	}

	/** What any machine with a {@link ReactorBay} has left to burn, if its reactor burns anything. @param lasts ticks an ingot lasts */
	public static void palladium(ReactorBay bay, int lasts, List<Measure> measures, List<Identifier> troubles) {
		if (lasts <= 0) return;
		int minutes = bay.minutes(lasts);
		measures.add(Measure.amount(PALLADIUM, minutes, (long) ReactorBay.STOCK * lasts / 1200));
		if (minutes < JarvisRules.PALLADIUM_LOW) troubles.add(JarvisAlert.PALLADIUM_LOW);
	}

	private static Reading station(ServerLevel level, BlockPos pos, BlockState state, BlockEntity entity, Direction side) {
		if (!(entity instanceof SuitStationBlockEntity station)) return null;
		KnownStation known = KnownStation.of(station);
		if (known.isEmpty()) return Reading.of(SUIT_STATION, List.of(Measure.text(SUIT, Component.translatable("measure.mcu.suit.none"))), List.of());
		List<Measure> measures = new ArrayList<>(List.of(Measure.text(SUIT, Suits.name(known.suit()))));
		if (known.battery()) measures.add(Measure.amount(CHARGE, known.charge(), StarkPower.SUIT_CAPACITY));
		measures.add(Measure.amount(CONDITION, known.state(), 100));
		return Reading.of(SUIT_STATION, measures, known.state() < JarvisRules.SUIT_DAMAGED ? List.of(JarvisAlert.SUIT_DAMAGED) : List.of());
	}

	/** As a station, with where its pod is, or what is missing of the suit. */
	private static Reading pod(ServerLevel level, BlockPos pos, BlockState state, BlockEntity entity, Direction side) {
		if (!(entity instanceof PodStationBlockEntity ramp)) return null;
		Reading suit = station(level, pos, state, entity, side);
		List<Measure> measures = new ArrayList<>(suit.measures());
		String doing = ramp.sortie().phase().isOut() ? "out" : ramp.isEmpty() ? ramp.isReserved() ? "waits" : null : ramp.isWhole() ? "ready" : "lacks";
		if (doing != null) measures.add(1, Measure.text(POD, Component.translatable("measure.mcu.pod." + doing, PodStationBlockEntity.names(ramp.missing()))));
		return Reading.of(POD_STATION, measures, suit.troubles());
	}

	private static Reading platform(ServerLevel level, BlockPos pos, BlockState state, BlockEntity entity, Direction side) {
		if (!(entity instanceof DresserBlockEntity platform)) return null;
		SuitDefinition suit = platform.suit();
		List<Measure> measures = new ArrayList<>(List.of(Measure.text(SUIT, suit == null ? Component.translatable("measure.mcu.suit.none") : Suits.name(suit.id()))));
		if (platform.isBusy()) measures.add(Measure.flag(RUNNING, true));
		int condition = 100;
		for (SuitPiece piece : SuitPiece.values()) if (!platform.piece(piece).isEmpty()) condition = Math.min(condition, SuitReport.state(platform.piece(piece)));
		if (suit != null) {
			measures.add(Measure.amount(CONDITION, condition, 100));
			if (SuitCharge.isIn(platform.piece(SuitPiece.CHEST))) measures.add(Measure.amount(CHARGE, SuitCharge.get(platform.piece(SuitPiece.CHEST)), StarkPower.SUIT_CAPACITY));
		}
		measures.add(Measure.amount(ENERGY, platform.power().getAmount(), platform.power().getCapacity()));
		return Reading.of(platform instanceof SuitRingBlockEntity ? SUIT_RING : SUIT_PLATFORM, measures, condition < JarvisRules.SUIT_DAMAGED ? List.of(JarvisAlert.SUIT_DAMAGED) : List.of());
	}

	/** The suit it is at, or the one on its stand. */
	private static Reading line(ServerLevel level, BlockPos pos, BlockState state, BlockEntity entity, Direction side) {
		if (!(entity instanceof ProductionLineBlockEntity line)) return null;
		boolean making = line.sequence().isRunning();
		List<Measure> measures = new ArrayList<>(List.of(Measure.text(SUIT, making || !line.isEmpty() ? Suits.name(line.suit()) : Component.translatable("measure.mcu.suit.none"))));
		if (making) measures.add(Measure.amount(MAKING, Math.round(100 * line.sequence().progress()), 100));
		measures.add(Measure.amount(ENERGY, line.power().getAmount(), line.power().getCapacity()));
		return Reading.of(PRODUCTION_LINE, measures, making && line.held() == ProductionLineBlockEntity.Held.PARTS ? List.of(JarvisAlert.LINE_LACKS) : List.of());
	}

	private static Reading workshop(ServerLevel level, BlockPos pos, BlockState state, BlockEntity entity, Direction side) {
		if (!(entity instanceof WorkshopBlockEntity shop)) return null;
		Component work = shop.isBusy() ? Component.translatable("measure.mcu.work.making", new ItemStack(shop.wanted()).getHoverName(), shop.made(), shop.total()) : Component.translatable("measure.mcu.work.none");
		return Reading.of(WORKSHOP, List.of(Measure.text(WORK, work), Measure.amount(ENERGY, shop.power().getAmount(), shop.power().getCapacity())), List.of());
	}

	// ------------------------------------------------------------------------------------------------ whatever else

	private static Reading anything(ServerLevel level, BlockPos pos, BlockState state, BlockEntity entity, Direction side) {
		List<Measure> measures = new ArrayList<>();
		List<Identifier> troubles = new ArrayList<>();
		Identifier kind = null;
		if (current(level, pos, state, entity, side) instanceof EnergyStorage storage) {
			measures.add(Measure.amount(ENERGY, storage.getAmount(), storage.getCapacity()));
			if (storage.getAmount() <= 0) troubles.add(JarvisAlert.STORAGE_EMPTY);
			kind = STORAGE;
		}
		if (isSealed(entity)) return Reading.UNKNOWN;
		Measure items = null;
		if (state.getBlock() instanceof ChestBlock chest) {
			if (state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
				BlockPos other = ChestBlock.getConnectedBlockPos(pos, state);
				if (!CableNetworks.isThere(level, other) || isSealed(level.getBlockEntity(other))) return Reading.UNKNOWN;
			}
			if (ChestBlock.getContainer(chest, state, level, pos, true) instanceof Container both) items = items(both);
		} else if (entity instanceof Container container) items = items(container);
		else if (entity != null && ItemStorage.SIDED.find(level, pos, state, entity, side) instanceof Storage<ItemVariant> storage) items = items(storage);
		if (items != null && items.most() > 0) {
			measures.add(items);
			if (items.value() <= 0 && kind == null) troubles.add(JarvisAlert.STORAGE_EMPTY);
			if (kind == null) kind = CONTAINER;
		}
		if (state.hasAnalogOutputSignal()) {
			measures.add(Measure.amount(SIGNAL, state.getAnalogOutputSignal(level, pos, side == null ? Direction.NORTH : side), 15));
			if (kind == null) kind = COMPARATOR;
		}
		return kind == null ? Reading.NOTHING : Reading.of(kind, measures, troubles);
	}

	/** By the side that is looked at, or by any that has a socket. */
	private static EnergyStorage current(ServerLevel level, BlockPos pos, BlockState state, BlockEntity entity, Direction side) {
		List<Direction> sides = new ArrayList<>();
		sides.add(side);
		if (side != null) sides.add(null);
		sides.addAll(List.of(Direction.values()));
		for (Direction one : sides) if (EnergyStorage.SIDED.find(level, pos, state, entity, one) instanceof EnergyStorage storage && storage.getCapacity() > 0) return storage;
		return null;
	}

	/** Its treasure is only made when somebody opens it: looking inside would make it. */
	private static boolean isSealed(BlockEntity entity) {
		return entity instanceof RandomizableContainer treasure && treasure.getLootTable() != null;
	}

	/** An empty place counts for as many as a stack of most things. */
	private static Measure items(Container container) {
		long there = 0, most = 0;
		for (int i = 0; i < container.getContainerSize(); i++) {
			ItemStack stack = container.getItem(i);
			there += stack.getCount();
			most += stack.isEmpty() ? Math.min(Item.DEFAULT_MAX_STACK_SIZE, container.getMaxStackSize()) : container.getMaxStackSize(stack);
		}
		return Measure.amount(ITEMS, there, most);
	}

	private static Measure items(Storage<ItemVariant> storage) {
		long there = 0, most = 0;
		for (StorageView<ItemVariant> view : storage) {
			if (!view.isResourceBlank()) there += view.getAmount();
			most += view.getCapacity();
		}
		return Measure.amount(ITEMS, there, most);
	}
}
