package com.mcumod.phases.multiverse;

import com.mcumod.McuMod;
import com.mcumod.mixin.multiverse.MinecraftServerAccessor;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.VillageSiege;
import net.minecraft.world.entity.npc.CatSpawner;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.PatrolSpawner;
import net.minecraft.world.level.levelgen.PhantomSpawner;
import net.minecraft.world.level.storage.DerivedLevelData;

/** The other universes: each has every world of ours, made the first time it is opened. */
public final class Universes {

	/** One bit for each that was ever opened, kept in ours. */
	private static final AttachmentType<Integer> OPENED = AttachmentRegistry.create(McuMod.id("universes"), b -> b.persistent(Codec.INT));
	private static int asked;
	/** Asked many times a tick, and by the threads that make the land: what a name says is worked out once for each world. */
	private static final Map<ResourceKey<Level>, Home> HOMES = new ConcurrentHashMap<>();

	/** @param same that world in each universe, ours first */
	private record Home(int universe, List<ResourceKey<Level>> same) {

		static Home of(ResourceKey<Level> world) {
			List<ResourceKey<Level>> same = new ArrayList<>(UniverseRules.COUNT);
			for (int i = 0; i < UniverseRules.COUNT; i++) same.add(ResourceKey.create(Registries.DIMENSION, UniverseRules.in(world.identifier(), i)));
			return new Home(UniverseRules.of(world.identifier()), List.copyOf(same));
		}
	}

	private static Home home(ResourceKey<Level> world) {
		Home known = HOMES.get(world);
		return known != null ? known : HOMES.computeIfAbsent(world, Home::of);
	}

	private Universes() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> asked = 0);
	}

	/** To be opened at the end of this tick. */
	static void ask(MinecraftServer server, int universe) {
		if (!isOpen(server, universe)) asked |= 1 << universe;
	}

	static void openAsked(MinecraftServer server) {
		if (asked == 0) return;
		int all = asked;
		asked = 0;
		for (int i = 1; i < UniverseRules.COUNT; i++) if ((all & 1 << i) != 0) open(server, i);
	}

	/** Those of the last time. */
	static void reopen(MinecraftServer server) {
		int opened = server.overworld().getAttachedOrElse(OPENED, 0);
		for (int i = 1; i < UniverseRules.COUNT; i++) if ((opened & 1 << i) != 0) open(server, i);
	}

	public static int of(Level level) {
		return home(level.dimension()).universe;
	}

	public static ResourceKey<Level> in(ResourceKey<Level> world, int universe) {
		List<ResourceKey<Level>> same = home(world).same;
		return universe >= 0 && universe < same.size() ? same.get(universe) : ResourceKey.create(Registries.DIMENSION, UniverseRules.in(world.identifier(), universe)); // no such world
	}

	/** What that world is called in ours. */
	public static ResourceKey<Level> base(ResourceKey<Level> world) {
		return in(world, 0);
	}

	public static ResourceKey<Level> base(Level level) {
		return base(level.dimension());
	}

	/** Whether it is that world, in whichever universe. Read on both sides. */
	public static boolean is(Level level, ResourceKey<Level> world) {
		return level.dimension() == world || base(level) == world;
	}

	/** That world in every universe that is open. */
	public static List<ServerLevel> all(MinecraftServer server, ResourceKey<Level> world) {
		List<ServerLevel> all = new ArrayList<>(UniverseRules.COUNT);
		for (int i = 0; i < UniverseRules.COUNT; i++) {
			ServerLevel level = server.getLevel(in(world, i));
			if (level != null) all.add(level);
		}
		return all;
	}

	public static List<ServerLevel> overworlds(MinecraftServer server) {
		return all(server, Level.OVERWORLD);
	}

	/** That world in the universe of whoever asks. */
	public static ServerLevel get(ServerLevel from, ResourceKey<Level> world) {
		return from.getServer().getLevel(in(world, of(from)));
	}

	public static boolean isOpen(MinecraftServer server, int universe) {
		return server.getLevel(in(Level.OVERWORLD, universe)) != null;
	}

	/** All its worlds at once: only between two ticks, nobody must be going through the list of worlds. */
	public static void open(MinecraftServer server, int universe) {
		if (universe <= 0 || universe >= UniverseRules.COUNT || isOpen(server, universe)) return;
		MinecraftServerAccessor inside = (MinecraftServerAccessor) server;
		long biomes = BiomeManager.obfuscateSeed(UniverseRules.seed(server.getWorldGenSettings().options().seed(), universe));
		server.overworld().setAttached(OPENED, server.overworld().getAttachedOrElse(OPENED, 0) | 1 << universe);
		List<ServerLevel> made = new ArrayList<>();
		for (Map.Entry<ResourceKey<LevelStem>, LevelStem> one : server.registryAccess().lookupOrThrow(Registries.LEVEL_STEM).entrySet()) {
			Identifier name = UniverseRules.in(one.getKey().identifier(), universe);
			ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, name);
			ServerLevel level = new ServerLevel(server, inside.mcu$executor(), inside.mcu$storage(), new DerivedLevelData(server.getWorldData(), server.getWorldData().overworldData()), key, one.getValue(),
					false, biomes, one.getKey() == LevelStem.OVERWORLD ? List.of(new PhantomSpawner(), new PatrolSpawner(), new CatSpawner(), new VillageSiege()) : List.of(), false);
			level.getWorldBorder().setAbsoluteMaxSize(server.getAbsoluteMaxWorldSize());
			server.getPlayerList().addWorldborderListener(level);
			inside.mcu$levels().put(key, level);
			made.add(level);
		}
		for (ServerLevel level : made) ServerLevelEvents.LOAD.invoker().onLevelLoad(server, level);
		McuMod.LOGGER.info("[universe] {} is open: {} worlds", universe, made.size());
	}
}
