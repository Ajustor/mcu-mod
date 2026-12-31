package com.mcumod.client.assistant.mind;

import com.mcumod.McuMod;
import com.mcumod.assistant.Suits;
import com.mcumod.assistant.mind.MindClient;
import com.mcumod.assistant.mind.MindClient.Fault;
import com.mcumod.assistant.mind.MindClient.Message;
import com.mcumod.assistant.mind.MindClient.MindException;
import com.mcumod.assistant.mind.MindReply;
import com.mcumod.assistant.travel.Spot;
import com.mcumod.client.assistant.Assistant;
import com.mcumod.client.assistant.travel.Autopilot;
import com.mcumod.client.assistant.travel.Spots;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.hud.StoryHud;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.stark.jarvis.Hearing;
import com.mcumod.client.assistant.JarvisBase;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * Has a language model of the player's own answer what is no order. The game never waits for it: what is asked goes one after the other on a thread of its own,
 * and orders do not come this way at all. The server hears nothing of it; what it is told about the game is in {@link #scene}, and nothing about other players.
 */
public final class Mind {

	public interface Answered {
		void answered(MindReply reply, Fault fault);
	}

	/** Questions at once, the one being thought about included. */
	private static final int MOST = 3;
	/** What was said before, both sides; forgotten after a while. */
	private static final int REMEMBERED = 12;
	private static final long FORGETS = 15 * 60_000;
	private static final int PLACES = 25;

	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("MCU conversation").factory());
	private static final Deque<Message> SAID = new ArrayDeque<>();
	private static long last;
	private static int waiting;
	/** Read by the worker too. */
	private static volatile int visit;

	private Mind() {
	}

	/** The player has set one up, and wants it. */
	public static boolean isOn() {
		ClientSettings.Mind mind = ClientSettings.get().mind();
		return mind.on && !mind.address.isBlank() && !mind.model.isBlank();
	}

	public static boolean isThinking() {
		return waiting > 0;
	}

	/** Another world, or none: nothing of this one is answered any more. */
	public static void leave() {
		visit++;
		waiting = 0;
		synchronized (SAID) {
			SAID.clear();
		}
	}

	/** @return whether it will be answered: not if there is too much to think about already */
	public static boolean ask(LocalPlayer player, Assistant who, String sentence, boolean french, Answered then) {
		if (waiting >= MOST) return false;
		waiting++;
		int now = visit;
		if (System.currentTimeMillis() - last > FORGETS) synchronized (SAID) {
			SAID.clear();
		}
		ClientSettings.Mind mind = ClientSettings.get().mind();
		String address = mind.address, model = mind.model, key = MindKey.get(), system = Persona.of(who, ClientSettings.get().name(who), french) + "\n\n" + scene(player);
		WORKER.execute(() -> {
			if (now != visit) return;
			MindReply reply = null;
			Fault fault = null;
			try {
				List<Message> all = new ArrayList<>(List.of(new Message("system", system)));
				synchronized (SAID) {
					all.addAll(SAID);
				}
				all.add(new Message("user", sentence));
				reply = new MindClient(address, key, model).ask(all);
			} catch (MindException e) {
				fault = e.fault;
				McuMod.LOGGER.info("The language model did not answer: {}", e.getMessage());
			} catch (InterruptedException e) {
				return;
			} catch (RuntimeException e) {
				fault = Fault.SERVER;
				McuMod.LOGGER.warn("The language model could not be asked: {}", e.getClass().getSimpleName());
			}
			MindReply got = reply;
			Fault why = fault;
			if (got != null) synchronized (SAID) {
				if (now == visit) {
					SAID.add(new Message("user", sentence));
					SAID.add(new Message("assistant", (got.words() + got.orders().stream().map(order -> " <do>" + order + "</do>").collect(Collectors.joining())).strip()));
					while (SAID.size() > REMEMBERED) SAID.poll();
				}
			}
			Minecraft.getInstance().execute(() -> {
				if (now != visit) return;
				waiting = Math.max(0, waiting - 1);
				last = System.currentTimeMillis();
				then.answered(got, why);
			});
		});
		return true;
	}

	/** What it knows of where they are. */
	private static String scene(LocalPlayer player) {
		StringBuilder text = new StringBuilder("What your sensors say right now:\n");
		line(text, "world", Spots.world(player));
		line(text, "biome", player.level().getBiome(player.blockPosition()).unwrapKey().map(key -> key.identifier().getPath()).orElse("unknown"));
		line(text, "position", player.getBlockX() + ", " + player.getBlockY() + ", " + player.getBlockZ());
		long day = Math.floorMod(player.level().getOverworldClockTime(), 24000L);
		line(text, "time of day", String.format(Locale.ROOT, "%02d:%02d", (day / 1000 + 6) % 24, day % 1000 * 60 / 1000));
		line(text, "weather", player.level().isThundering() ? "thunderstorm" : player.level().isRaining() ? "rain" : "clear");
		line(text, "health", Math.round(100 * player.getHealth() / player.getMaxHealth()) + "%");
		line(text, "food", player.getFoodData().getFoodLevel() + "/20");
		if (Suits.air(player) < 1) line(text, "air", Math.round(100 * Suits.air(player)) + "%");
		if (Suits.worn(player) != null) {
			line(text, "suit worn", Suits.name(Suits.worn(player).id()).getString());
			Map<SuitPiece, Float> armor = Suits.armor(player);
			if (!armor.isEmpty()) line(text, "suit integrity", armor.entrySet().stream().map(piece -> piece.getKey().name().toLowerCase(Locale.ROOT) + " " + Math.round(100 * piece.getValue()) + "%").collect(Collectors.joining(", ")));
		} else line(text, "suit worn", "none");
		if (Suits.energy(player) >= 0) line(text, "reactor energy", Math.round(100 * Suits.energy(player)) + "%");
		line(text, "flying", player.getAbilities().flying ? "yes" : "no");
		line(text, "in hand", player.getMainHandItem().isEmpty() ? "nothing" : player.getMainHandItem().getHoverName().getString());
		if (Autopilot.isOn()) line(text, "autopilot", "on its way to " + Autopilot.goal().name());
		StoryHud.Next next = StoryHud.next(player);
		if (next != null) line(text, "current mission", Component.translatable(next.entry().goalKey(next.goal())).getString() + " (" + StoryHud.distance(player, next).getString() + ")");
		if (JarvisBase.hearing() instanceof Hearing) line(text, "place", "inside a base that you run");
		String places = Spots.all(player).stream().filter(spot -> spot.world().equals(Spots.world(player))).sorted(Comparator.comparingDouble((Spot spot) -> spot.from(player.getX(), player.getZ()))).limit(PLACES)
				.map(spot -> spot.name() + " (" + Math.round(spot.from(player.getX(), player.getZ())) + " m)").collect(Collectors.joining(", "));
		if (!places.isEmpty()) line(text, "places on the map", places);
		return text.toString();
	}

	private static void line(StringBuilder text, String what, String value) {
		// Names are written by players: one line each, and never too long.
		String one = value.replaceAll("[\\p{Cntrl}<>]+", " ").strip();
		text.append("- ").append(what).append(": ").append(one, 0, Math.min(one.length(), 900)).append('\n');
	}
}
