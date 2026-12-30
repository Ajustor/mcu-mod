package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.McuMod;
import com.mcumod.assistant.Line;
import com.mcumod.assistant.ReplyPayload;
import com.mcumod.assistant.Suits;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.JarvisAlert;
import com.mcumod.phases.stark.jarvis.JarvisRelayBlockEntity;
import com.mcumod.phases.stark.jarvis.JarvisSensorBlockEntity;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.Measure;
import com.mcumod.phases.stark.jarvis.Probes;
import com.mcumod.phases.stark.jarvis.Reading;
import com.mcumod.phases.stark.jarvis.RelayMode;
import com.mcumod.phases.stark.jarvis.RelaySignal;
import com.mcumod.phases.stark.jarvis.ServerState;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity;
import com.mcumod.phases.stark.station.KnownStation;
import com.mcumod.phases.stark.station.PodStationBlockEntity;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

/** What a base says of itself: read at that very moment, and never made up. Whoever asks may know, that was looked at before. */
final class BaseReport {

	/** Measures of one thing, troubles of a base, and things told one by one, at most: it is said out loud. */
	private static final int MEASURES = 3, TROUBLES = 3, THINGS = 6;
	/** What sensors look at, by {@link com.mcumod.assistant.BaseRequest#MACHINES}. */
	private static final Map<String, Identifier> MACHINES = Map.of("generator", Probes.ARC_GENERATOR, "motor", McuMod.id("arc_motor"), "container", Probes.CONTAINER, "energy_storage", Probes.STORAGE);
	/** Those whose measures say enough. */
	private static final Set<Identifier> PLAIN = Set.of(JarvisAlert.PALLADIUM_LOW, JarvisAlert.STORAGE_EMPTY, JarvisAlert.SUIT_DAMAGED);

	private BaseReport() {
	}

	private static Component words(String key, Object... values) {
		return Component.translatable("assistant.mcu.base." + key, values);
	}

	/** Whoever reads that knows more kinds of trouble than there are words here. */
	private static Component trouble(Identifier what) {
		return Component.translatableWithFallback("assistant.mcu.base.trouble." + what.getPath(), what.getPath().replace('_', ' '));
	}

	// ------------------------------------------------------------------------------------------------ all of it

	/** Troubles first, then what there is. */
	static List<Line.Said> base(JarvisServerBlockEntity base) {
		List<Line.Said> said = new ArrayList<>();
		if (base.state() == ServerState.RESERVE) said.add(reserve(Line.BASE_RESERVE, base));
		List<Line.Said> troubles = new ArrayList<>();
		Set<List<Object>> seen = new HashSet<>();
		int on = 0, relays = 0, sensors = 0, suits = 0, unseen = 0;
		for (Device device : base.devices()) {
			if (!device.here()) unseen++;
			if (device.kind() == DeviceKind.RELAY) {
				relays++;
				if (signal(base, device) instanceof RelaySignal signal && signal.isOn()) on++;
			}
			if (!device.kind().isRead()) continue;
			Reading reading = base.read(device.pos());
			if (device.kind() == DeviceKind.SENSOR) sensors++;
			else if (reading.measure(Probes.CONDITION) != null) suits++;
			// The same machine may be seen by several sensors.
			for (Identifier what : reading.troubles()) if (seen.add(List.of(what, source(base, device)))) troubles.add(Line.BASE_TELLS.with(label(device, reading), trouble(what)));
		}
		said.addAll(troubles.subList(0, Math.min(TROUBLES, troubles.size())));
		if (troubles.size() > TROUBLES) said.add(Line.BASE_MORE.with(troubles.size() - TROUBLES));
		if (said.isEmpty()) said.add(Line.BASE_FINE.with());
		if (unseen > 0) said.add(Line.BASE_UNSEEN.with(unseen));
		said.add(Line.BASE_COUNT.with(on, relays, sensors, suits));
		return said;
	}

	static Line.Said reserve(Line line, JarvisServerBlockEntity base) {
		return line.with(Math.ceilDiv(base.reserve(), 20));
	}

	/** The block that is looked at, and not whoever looks at it. */
	private static BlockPos source(JarvisServerBlockEntity base, Device device) {
		return device.kind() == DeviceKind.SENSOR && base.getLevel().getBlockEntity(device.pos()) instanceof JarvisSensorBlockEntity sensor ? sensor.source() : device.pos();
	}

	/** The suit rather than what it is in, if there is one. */
	static Component label(Device device, Reading reading) {
		return holds(device) && reading.measure(Probes.CONDITION) != null ? reading.measure(Probes.SUIT).words() : device.label();
	}

	private static boolean holds(Device device) {
		return device.kind().holdsSuit();
	}

	/** Id of the suit in there, empty without any. */
	private static String suit(JarvisServerBlockEntity base, Device device) {
		BlockEntity there = base.getLevel().getBlockEntity(device.pos());
		if (there instanceof SuitPlatformBlockEntity platform) return platform.suit() == null ? "" : platform.suit().id();
		if (there instanceof ProductionLineBlockEntity line) return line.isEmpty() || line.sequence().isRunning() ? "" : line.suit();
		return there instanceof SuitStationBlockEntity station ? KnownStation.of(station).suit() : "";
	}

	// ------------------------------------------------------------------------------------------------ one thing, or a few

	static List<Line.Said> devices(JarvisServerBlockEntity base, List<Device> which) {
		return some(which.stream().map(device -> device(base, device)).toList());
	}

	private static Line.Said device(JarvisServerBlockEntity base, Device device) {
		if (device.kind() == DeviceKind.RELAY) return Line.BASE_TELLS.with(device.label(), relay(base, device));
		Reading reading = base.read(device.pos());
		return Line.BASE_TELLS.with(label(device, reading), says(reading));
	}

	/** Not one after the other until everybody has left. */
	private static List<Line.Said> some(List<Line.Said> all) {
		if (all.size() <= THINGS) return all;
		List<Line.Said> said = new ArrayList<>(all.subList(0, THINGS));
		said.add(Line.BASE_MORE.with(all.size() - THINGS));
		return said;
	}

	private static Component says(Reading reading) {
		return switch (reading.state()) {
			case KNOWN -> {
				List<Component> all = new ArrayList<>(reading.measures().stream().filter(measure -> !measure.id().equals(Probes.SUIT) || reading.measures().size() == 1).limit(MEASURES).map(Measure::words).toList());
				reading.troubles().stream().filter(what -> !PLAIN.contains(what)).map(BaseReport::trouble).forEach(all::add);
				yield all.isEmpty() ? words("nothing") : BaseVoice.list(all);
			}
			case UNKNOWN -> words("unseen");
			case NOTHING -> words("nothing");
			case OFF -> words("off");
		};
	}

	static Component relay(JarvisServerBlockEntity base, Device device) {
		RelaySignal signal = signal(base, device);
		if (signal == null) return words("unseen");
		return signal.mode() == RelayMode.LEVEL && signal.isOn() ? words("relay.level", signal.strength()) : words(signal.isOn() ? "relay.on" : "relay.off");
	}

	/** Null while it is out of sight. */
	private static RelaySignal signal(JarvisServerBlockEntity base, Device device) {
		return device.here() && base.getLevel().isLoaded(device.pos()) && base.getLevel().getBlockEntity(device.pos()) instanceof JarvisRelayBlockEntity relay ? relay.signal() : null;
	}

	/** Those that some sensor looks at, whatever it is called. */
	static List<Line.Said> machine(JarvisServerBlockEntity base, String which) {
		Identifier kind = MACHINES.get(which);
		if (kind == null) return List.of(Line.UNKNOWN.with());
		List<Device> all = base.devices().stream().filter(device -> device.kind() == DeviceKind.SENSOR && base.read(device.pos()).kind().equals(kind)).toList();
		return all.isEmpty() ? List.of(Line.BASE_NO_SENSOR.with(words("machine." + which))) : devices(base, all);
	}

	// ------------------------------------------------------------------------------------------------ suits

	/** Those that are in the stations and the platforms of this base; for its owner, also those of theirs that are out. @param asked id of the only one that matters, or empty */
	static List<Line.Said> suits(ServerPlayer player, JarvisServerBlockEntity base, String asked) {
		List<Line.Said> here = new ArrayList<>();
		for (Device device : base.devices()) {
			if (!holds(device)) continue;
			Reading reading = base.read(device.pos());
			if (!reading.isKnown()) {
				if (asked.isEmpty()) here.add(Line.BASE_TELLS.with(device.label(), says(reading)));
				continue;
			}
			String suit = suit(base, device);
			if (!suit.isEmpty() && (asked.isEmpty() || suit.equals(asked))) here.add(Line.BASE_TELLS.with(Suits.name(suit), says(reading)));
		}
		Set<String> out = base.commandsSuits(player) ? out(player) : Set.of();
		SuitDefinition worn = base.commandsSuits(player) ? Suits.worn(player) : null;
		if (asked.isEmpty()) {
			List<Line.Said> said = new ArrayList<>(some(here));
			if (!out.isEmpty()) said.add(Line.BASE_SUITS_AWAY.with(BaseVoice.list(out.stream().map(Suits::name).toList())));
			return said.isEmpty() ? List.of(Line.BASE_NO_SUIT.with()) : said;
		}
		if (!here.isEmpty()) return some(here);
		if (worn != null && worn.id().equals(asked)) return List.of(Line.BASE_TELLS.with(Suits.name(asked), words("worn")));
		if (out.contains(asked) || isAwaited(base, asked)) return List.of(Line.BASE_SUITS_AWAY.with(Suits.name(asked)));
		return List.of((Suits.byId(asked) == null ? Line.SUIT_UNKNOWN : Line.SUIT_NONE).with(Suits.name(asked)));
	}

	/** A pod station of that base keeps its place for it. */
	private static boolean isAwaited(JarvisServerBlockEntity base, String asked) {
		return asked.equals(PodStationBlockEntity.SUIT.id()) && base.devices().stream().filter(Device::here).anyMatch(device -> base.getLevel().getBlockEntity(device.pos()) instanceof PodStationBlockEntity ramp && ramp.isReserved());
	}

	/** On their way, or busy somewhere. */
	private static Set<String> out(ServerPlayer player) {
		Stations stations = Stations.of((ServerLevel) player.level());
		Set<String> out = new LinkedHashSet<>();
		stations.away(player.getUUID()).forEach(away -> out.add(away.suit().id()));
		out.addAll(stations.travelling(player.getUUID()));
		return out;
	}

	/** So that an answer never has more lines than there is room for. */
	static {
		if (THINGS + 2 > ReplyPayload.LINES || TROUBLES + 4 > ReplyPayload.LINES) throw new IllegalStateException("Too much to say");
	}
}
