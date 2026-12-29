package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.assistant.Line;
import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.JarvisAlert;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisRules;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.Measure;
import com.mcumod.phases.stark.jarvis.Probes;
import com.mcumod.phases.stark.jarvis.Reading;
import com.mcumod.phases.stark.jarvis.ServerState;
import com.mcumod.phases.stark.jarvis.talk.BaseReplyPayload.Ask;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** What a base says without being asked, to those it listens to, by the speaker that is nearest to each of them. */
final class BaseAlerts {

	/** What is worth being interrupted for. That a chest is empty is only told when the base is asked how it is. */
	private static final Set<Identifier> SPOKEN = Set.of(JarvisAlert.PALLADIUM_LOW, JarvisAlert.OVERSTRESSED, JarvisAlert.SUIT_DAMAGED, JarvisAlert.ON_RESERVE);
	/** Minutes of palladium without which it would soon be said again: a few more ingots are no end to it. */
	private static final int PLENTY = 2 * JarvisRules.PALLADIUM_LOW;
	static final int PERIOD = 20;

	private static final Map<JarvisServerBlockEntity, AlertBook> BOOKS = new WeakHashMap<>();

	private BaseAlerts() {
	}

	static void register() {
		JarvisBases.ALERT.register((base, alert) -> {
			if (SPOKEN.contains(alert.what())) BOOKS.computeIfAbsent(base, key -> new AlertBook()).begins(alert);
		});
	}

	static void tick(ServerLevel level) {
		if (BOOKS.isEmpty() || level.getGameTime() % PERIOD != 0) return;
		BOOKS.entrySet().removeIf(book -> book.getKey().isRemoved() || book.getValue().isEmpty());
		// Said to players: nothing of it may change these while they are gone through.
		for (Map.Entry<JarvisServerBlockEntity, AlertBook> book : List.copyOf(BOOKS.entrySet())) if (book.getKey().getLevel() == level) tell(book.getKey(), book.getValue());
	}

	private static void tell(JarvisServerBlockEntity base, AlertBook book) {
		List<ServerPlayer> audience = JarvisBases.audience(base);
		List<Line.Said> said = words(base, book.toSay(!audience.isEmpty(), alert -> isOver(base, alert, false), alert -> isOver(base, alert, true)));
		if (said.isEmpty()) return;
		Map<BlockPos, List<ServerPlayer>> by = new LinkedHashMap<>();
		for (ServerPlayer player : audience) if (base.speaker(player) instanceof BlockPos speaker) by.computeIfAbsent(speaker, key -> new ArrayList<>()).add(player);
		by.forEach((speaker, players) -> BaseVoice.say(base, speaker, players, said, null, Ask.NOTHING, List.of()));
	}

	/** Not while it cannot be seen. @param clearly it is not enough that it is barely better */
	private static boolean isOver(JarvisServerBlockEntity base, JarvisAlert alert, boolean clearly) {
		if (alert.device() == null) return base.state() != ServerState.RESERVE;
		Reading now = base.read(alert.device().pos());
		if (now.state() == Reading.State.UNKNOWN || now.state() == Reading.State.OFF || now.troubles().contains(alert.what())) return false;
		return !clearly || !alert.what().equals(JarvisAlert.PALLADIUM_LOW) || !(now.measure(Probes.PALLADIUM) instanceof Measure left) || left.value() >= PLENTY;
	}

	/** As it is now, which may not be as it was when it began. */
	private static List<Line.Said> words(JarvisServerBlockEntity base, List<JarvisAlert> alerts) {
		List<Line.Said> said = new ArrayList<>();
		List<Component> stopped = new ArrayList<>();
		for (JarvisAlert alert : alerts) {
			Device device = alert.device();
			Reading now = device == null ? alert.reading() : base.read(device.pos());
			if (!now.isKnown()) now = alert.reading();
			if (device == null) said.add(BaseReport.reserve(Line.ALERT_RESERVE, base));
			else if (alert.what().equals(JarvisAlert.OVERSTRESSED)) stopped.add(device.label());
			else if (alert.what().equals(JarvisAlert.PALLADIUM_LOW)) said.add(Line.ALERT_PALLADIUM.with(device.label(), value(now, Probes.PALLADIUM)));
			else said.add(Line.ALERT_SUIT.with(BaseReport.label(device, now), value(now, Probes.CONDITION)));
		}
		// All of a shaft stops at once, whatever looks at it.
		if (!stopped.isEmpty()) said.add(Line.ALERT_OVERSTRESSED.with(BaseVoice.list(stopped)));
		return said;
	}

	private static long value(Reading reading, Identifier what) {
		return reading.measure(what) instanceof Measure measure ? measure.value() : 0;
	}
}
