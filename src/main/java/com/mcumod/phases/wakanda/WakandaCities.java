package com.mcumod.phases.wakanda;

import com.mcumod.McuMod;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.core.energy.EnergyReserve;
import com.mcumod.phases.wakanda.WakandaPlan.Mat;
import com.mcumod.phases.wakanda.WakandaPlan.Post;
import com.mcumod.phases.wakanda.WakandaPlan.Who;
import com.mcumod.phases.wakanda.block.DomeGeneratorBlock;
import com.mcumod.phases.wakanda.block.WakandaBlocks;
import com.mcumod.phases.wakanda.entity.Wakandan;
import com.mcumod.phases.wakanda.world.WakandaCity;
import com.mcumod.phases.wakanda.world.WakandaStructure;
import com.mcumod.village.McuVillagers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The cities of a level: their dome, raised before anybody can see them, and those who live there, whom others come to replace. */
public final class WakandaCities {

	/** @param middle the block one walks on in the middle of the plaza; @param filled the posts somebody was given once, one bit each */
	public record City(BlockPos middle, long filled) {
		static final Codec<City> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("middle").forGetter(City::middle),
				Codec.LONG.optionalFieldOf("filled", 0L).forGetter(City::filled)).apply(i, City::new));

		public BlockPos at(int x, int y, int z) {
			return middle.offset(x, y, z);
		}

		public BlockPos generator() {
			return at(WakandaPlan.GENERATOR[0], WakandaPlan.GENERATOR[1], WakandaPlan.GENERATOR[2]);
		}
	}

	private static final AttachmentType<List<City>> CITIES = AttachmentRegistry.create(McuMod.id("wakanda_cities"), b -> b.persistent(City.CODEC.listOf()));

	/** A few hundred blows bring it down for a moment. */
	private static final EnergyReserve.Rules DOME = new EnergyReserve.Rules(600, 1, 100, 0.5f);
	private static final int ROUND = 40;
	/** Before somebody takes the place of one who is gone: five minutes. */
	private static final int MOURNING = 6000;
	private static final String TRADER = "mcu_wakanda_trader_";

	/** Chunks where the start of a city is, seen by a chunk that has just loaded. */
	private static final Map<ServerLevel, Set<Long>> FOUND = new WeakHashMap<>();
	/** Posts found empty, and since when. */
	private static final Map<BlockPos, Long> EMPTY = new HashMap<>();

	private WakandaCities() {
	}

	static void register() {
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, fresh) -> {
			for (Map.Entry<Structure, LongSet> each : chunk.getAllReferences().entrySet()) {
				if (each.getKey() instanceof WakandaStructure) FOUND.computeIfAbsent(level, l -> new HashSet<>()).addAll(each.getValue());
			}
		});
		ServerTickEvents.START_LEVEL_TICK.register(level -> {
			Set<Long> found = FOUND.remove(level);
			if (found != null) found.forEach(at -> discover(level, at));
			if (level.getGameTime() % ROUND == 0) for (City city : all(level)) keep(level, city);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> EMPTY.clear());
	}

	public static List<City> all(Level level) {
		List<City> cities = level.getAttached(CITIES);
		return cities == null ? List.of() : cities;
	}

	/** The one whose ground this is, or null. */
	public static City around(Level level, BlockPos pos) {
		for (City city : all(level)) if (Math.hypot(pos.getX() - city.middle().getX(), pos.getZ() - city.middle().getZ()) <= WakandaPlan.CORE + 1) return city;
		return null;
	}

	public static boolean isWithin(Level level, BlockPos pos) {
		return around(level, pos) != null;
	}

	/** Whether the city itself put something of value there. */
	static boolean isTheirs(Level level, BlockPos pos) {
		City city = around(level, pos);
		if (city == null) return false;
		BlockPos in = pos.subtract(city.middle());
		Mat mat = WakandaPlan.at(in.getX(), in.getY(), in.getZ());
		return mat == Mat.VIBRANIUM || mat == Mat.HERB || mat == Mat.CHEST_SOUTH || mat == Mat.CHEST_EAST;
	}

	private static void discover(ServerLevel level, long start) {
		ChunkAccess chunk = level.getChunk(ChunkPos.getX(start), ChunkPos.getZ(start), ChunkStatus.STRUCTURE_STARTS);
		for (StructureStart one : chunk.getAllStarts().values()) if (one.getStructure() instanceof WakandaStructure && one.isValid()) found(level, WakandaStructure.middleOf(one.getBoundingBox()));
	}

	private static void found(ServerLevel level, BlockPos middle) {
		if (all(level).stream().anyMatch(city -> city.middle().equals(middle))) return;
		List<City> cities = new ArrayList<>(all(level));
		City city = new City(middle, 0);
		cities.add(city);
		level.setAttached(CITIES, List.copyOf(cities));
		EnergyDomes.raise(level, EnergyDome.over(city.generator(), Vec3.atCenterOf(middle), middle.getY(), WakandaPlan.SUNK, WakandaPlan.RADIUS, WakandaPlan.CORE, EnergyDome.BLUE_VIOLET, DOME));
		McuMod.LOGGER.info("A hidden city at {}", middle.toShortString());
	}

	/** Builds one at once, wherever that is: for the scenes and for operators. */
	public static City build(ServerLevel level, BlockPos middle) {
		int far = WakandaPlan.RIM;
		Map<Long, Integer> heights = new HashMap<>();
		for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++) {
			int px = middle.getX() + x, pz = middle.getZ() + z;
			heights.put(ChunkPos.pack(px, pz), level.getChunk(px >> 4, pz >> 4).getHeight(Heightmap.Types.WORLD_SURFACE, px & 15, pz & 15) + 1);
		}
		WakandaCity.draw(level, middle, new BoundingBox(middle).inflatedBy(far), (x, z) -> heights.get(ChunkPos.pack(x, z)), level.getRandom());
		found(level, middle);
		return around(level, middle);
	}

	// ------------------------------------------------------------------------------------------------ those who live there

	private static void keep(ServerLevel level, City city) {
		Vec3 middle = Vec3.atCenterOf(city.middle());
		if (level.players().stream().noneMatch(p -> p.position().subtract(middle).horizontalDistance() < WakandaPlan.CORE + 48)) return;
		if (level.isLoaded(city.generator())) {
			boolean on = level.getBlockState(city.generator()).is(WakandaBlocks.GENERATOR) && level.getBlockState(city.generator()).getValue(DomeGeneratorBlock.ON);
			EnergyDomes.power(level, city.generator(), on);
		}
		AABB whole = AABB.ofSize(middle, WakandaPlan.RIM * 2, 110, WakandaPlan.RIM * 2);
		Set<Integer> there = new HashSet<>();
		for (Wakandan one : level.getEntitiesOfClass(Wakandan.class, whole, w -> w.isAlive() && city.middle().equals(w.base()))) if (!there.add(one.post())) one.discard();
		for (Villager one : level.getEntitiesOfClass(Villager.class, whole, Villager::isAlive)) for (String tag : one.entityTags()) {
			if (tag.startsWith(TRADER)) there.add(Integer.parseInt(tag.substring(TRADER.length())));
		}
		long filled = city.filled();
		for (int i = 0; i < WakandaPlan.POSTS.size(); i++) {
			Post post = WakandaPlan.POSTS.get(i);
			BlockPos at = city.at(post.x(), post.y(), post.z());
			if (there.contains(i)) {
				EMPTY.remove(at);
				filled |= 1L << i;
				continue;
			}
			if (!awake(level, at)) continue;
			boolean first = (filled & 1L << i) == 0, named = post.who() == Who.TCHALLA || post.who() == Who.SHURI || post.who() == Who.MBAKU;
			if (!first && !named && level.getGameTime() - EMPTY.computeIfAbsent(at, p -> level.getGameTime()) < MOURNING) continue;
			EMPTY.remove(at);
			settle(level, city, i, post, at);
			filled |= 1L << i;
		}
		if (filled == city.filled()) return;
		long now = filled;
		level.setAttached(CITIES, all(level).stream().map(c -> c.middle().equals(city.middle()) ? new City(c.middle(), now) : c).toList());
	}

	/** The posts somebody holds who is there now, one bit each. */
	public static long posts(ServerLevel level, City city) {
		AABB whole = AABB.ofSize(Vec3.atCenterOf(city.middle()), WakandaPlan.RIM * 2, 110, WakandaPlan.RIM * 2);
		long there = 0;
		for (Wakandan one : level.getEntitiesOfClass(Wakandan.class, whole, w -> w.isAlive() && w.post() >= 0 && city.middle().equals(w.base()))) there |= 1L << one.post();
		for (Villager one : level.getEntitiesOfClass(Villager.class, whole, Villager::isAlive)) for (String tag : one.entityTags()) {
			if (tag.startsWith(TRADER)) there |= 1L << Integer.parseInt(tag.substring(TRADER.length()));
		}
		return there;
	}

	/** After a battle: whoever is wounded is healed, and nobody waits for those who fell to be replaced. @param before the posts that were held */
	public static void mend(ServerLevel level, City city, long before) {
		long missing = before & ~posts(level, city);
		AABB whole = AABB.ofSize(Vec3.atCenterOf(city.middle()), WakandaPlan.RIM * 4, 160, WakandaPlan.RIM * 4); // as far as a lieutenant may lead them, and they follow
		for (Wakandan one : level.getEntitiesOfClass(Wakandan.class, whole, w -> w.isAlive() && city.middle().equals(w.base()))) one.setHealth(one.getMaxHealth());
		if (missing != 0) level.setAttached(CITIES, all(level).stream().map(c -> c.middle().equals(city.middle()) ? new City(c.middle(), c.filled() & ~missing) : c).toList());
	}

	private static void settle(ServerLevel level, City city, int number, Post post, BlockPos at) {
		if (post.who() == Who.TRADER) {
			McuVillagers.settle(level, at, McuVillagers.WAKANDAN_TRADER);
			for (Villager one : level.getEntitiesOfClass(Villager.class, new AABB(at).inflate(0.5), v -> v.entityTags().isEmpty())) {
				one.setPersistenceRequired();
				one.addTag(TRADER + number);
			}
			return;
		}
		Wakandan one = Wakandan.of(level, post.who());
		one.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, post.yaw(), 0);
		one.setYBodyRot(post.yaw());
		one.setYHeadRot(post.yaw());
		one.settle(city.middle(), number, at, post.radius(), post.yaw());
		level.addFreshEntity(one);
	}

	/** Whoever lives there is loaded, as far as they may have gone. */
	private static boolean awake(ServerLevel level, BlockPos post) {
		ChunkPos chunk = ChunkPos.containing(post);
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
			if (!level.isPositionTickingWithEntitiesLoaded(ChunkPos.pack(chunk.x() + x, chunk.z() + z))) return false;
		}
		return true;
	}

	/** For the scenes: as if those who are missed had been so for longer. Returns how many posts are empty. */
	public static int hasten(int ticks) {
		EMPTY.replaceAll((post, since) -> since - ticks);
		return EMPTY.size();
	}
}
