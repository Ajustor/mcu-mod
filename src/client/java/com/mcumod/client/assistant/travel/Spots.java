package com.mcumod.client.assistant.travel;

import com.mcumod.McuMod;
import com.mcumod.assistant.travel.Spot;
import com.mcumod.client.hud.StoryHud;
import com.mcumod.phases.story.StoryProgress;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** Every place the player's own game knows of: the points of the maps they use, and where their story goes on. The server is told nothing of it. */
public final class Spots {

	/** What the microphone listens for at once: more would make it mistake one for another. */
	private static final int MOST_NAMES = 60;

	private record Source(String map, Supplier<List<Spot>> spots) {
	}

	private static final List<Source> SOURCES = new ArrayList<>();
	private static List<String> names = List.of();

	private Spots() {
	}

	/** A map that keeps places. */
	public static void add(String map, Supplier<List<Spot>> spots) {
		SOURCES.add(new Source(map, spots));
	}

	public static List<Spot> all(LocalPlayer player) {
		List<Spot> all = new ArrayList<>();
		for (Source source : List.copyOf(SOURCES)) {
			try {
				all.addAll(source.spots.get());
			} catch (RuntimeException | LinkageError e) {
				// Another version than the one known here: the others still do.
				SOURCES.remove(source);
				McuMod.LOGGER.warn("The places of {} cannot be read any more: {}", source.map, e.toString());
			}
		}
		StoryHud.Next next = StoryHud.next(player);
		if (next != null && next.place() instanceof StoryProgress.Place at) all.add(new Spot(Component.translatable("assistant.mcu.objective").getString(), at.world(), at.x(), 0, at.z(), false));
		return all;
	}

	public static String world(LocalPlayer player) {
		return player.level().dimension().identifier().toString();
	}

	/** From time to time: for the microphone. */
	public static void tick() {
		LocalPlayer player = Minecraft.getInstance().player;
		names = player == null ? List.of() : all(player).stream().map(Spot::name).distinct().sorted().limit(MOST_NAMES).toList();
	}

	public static List<String> names() {
		return names;
	}
}
