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
import com.mcumod.phases.stark.jarvis.talk.AlertBook.Entry;
import com.mcumod.phases.stark.jarvis.talk.AlertBook.Now;
import com.mcumod.phases.stark.jarvis.talk.BaseReplyPayload.Ask;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** What a base says without being asked, to those it listens to, by the speaker that is nearest to each of them. Its {@link AlertBook} knows what is still to be told. */
final class BaseAlerts {

	/** What is worth being interrupted for. That a chest is empty is only told when the base is asked how it is. */
	private static final Set<Identifier> SPOKEN = Set.of(JarvisAlert.PALLADIUM_LOW, JarvisAlert.OVERSTRESSED, JarvisAlert.SUIT_DAMAGED, JarvisAlert.ON_RESERVE,
			JarvisAlert.LINE_LACKS, JarvisAlert.LINE_DONE);
	/** Minutes of palladium without which it would soon be said again: a few more ingots are no end to it. */
	private static final int PLENTY = 2 * JarvisRules.PALLADIUM_LOW;
	static final int PERIOD = 20;

	private BaseAlerts() {
	}

	static void register() {
		JarvisBases.ALERT.register((base, alert) -> {
			if (SPOKEN.contains(alert.what())) base.alerts().begins(alert);
		});
	}

	static void tick(ServerLevel level) {
		if (level.getGameTime() % PERIOD != 0) return;
		// One that does not work neither sees nor says anything: what waits goes on waiting.
		for (JarvisServerBlockEntity base : JarvisBases.servers(level)) if (!base.alerts().isEmpty() && base.works()) tell(base);
	}

	private static void tell(JarvisServerBlockEntity base) {
		List<ServerPlayer> audience = JarvisBases.audience(base);
		List<Line.Said> said = words(base, base.alerts().toSay(!audience.isEmpty(), alert -> now(base, alert)));
		if (said.isEmpty()) return;
		Map<BlockPos, List<ServerPlayer>> by = new LinkedHashMap<>();
		for (ServerPlayer player : audience) if (base.speaker(player) instanceof BlockPos speaker) by.computeIfAbsent(speaker, key -> new ArrayList<>()).add(player);
		by.forEach((speaker, players) -> BaseVoice.say(base, speaker, players, said, null, Ask.NOTHING, List.of()));
	}

	private static Now now(JarvisServerBlockEntity base, Entry alert) {
		if (alert.device().isEmpty()) return base.state() == ServerState.RESERVE ? Now.WRONG : Now.OVER;
		BlockPos device = alert.device().get();
		if (base.device(device) == null) return Now.OVER; // taken away, or cut off
		Reading now = base.read(device);
		if (now.state() == Reading.State.UNKNOWN) return Now.UNSEEN;
		if (alert.what().equals(JarvisAlert.LINE_DONE)) return BaseLines.isDone(base, device) ? Now.WRONG : Now.OVER;
		if (now.troubles().contains(alert.what())) return Now.WRONG;
		return alert.what().equals(JarvisAlert.PALLADIUM_LOW) && now.measure(Probes.PALLADIUM) instanceof Measure left && left.value() < PLENTY ? Now.BETTER : Now.OVER;
	}

	/** All of these are wrong at this moment, and can be seen. */
	private static List<Line.Said> words(JarvisServerBlockEntity base, List<Entry> alerts) {
		List<Line.Said> said = new ArrayList<>();
		List<Component> stopped = new ArrayList<>();
		for (Entry alert : alerts) {
			if (alert.device().isEmpty()) {
				said.add(BaseReport.reserve(Line.ALERT_RESERVE, base));
				continue;
			}
			Device device = base.device(alert.device().get());
			Reading now = base.read(device.pos());
			if (alert.what().equals(JarvisAlert.LINE_DONE) || alert.what().equals(JarvisAlert.LINE_LACKS)) said.addAll(BaseLines.tells(base, device));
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
