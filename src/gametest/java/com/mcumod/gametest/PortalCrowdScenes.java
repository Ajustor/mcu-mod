package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.client.render.portal.PortalOpening;
import com.mcumod.phases.phase2.entity.SlingPortal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Those who stand and walk on both sides of an open portal: compared, tick by tick and image by image, with where the server has them.
 * Nobody may be missing while they are in sight, nor be drawn where they have never been.
 */
final class PortalCrowdScenes extends HeroScenes {

	private static final double PACE = 0.2, SHOT = 0.8;

	/** Where the server has had somebody, at the end of each tick. */
	private record Spot(Identifier world, Vec3 at) {
	}

	/** Goes straight on, through the ring and out of the other one, with whoever sits on it; or flies by itself. */
	private static final class Walker {

		private final String name;
		private final UUID id;
		private final Vec3 there;
		private final double until;
		private String rider;
		/** Thrown, not led: how fast, once somebody looks. */
		private Vec3 thrown;
		private Vec3 way;
		private double gone;
		private boolean crossed, over;
		private Spot last;

		private Walker(String name, Entity one, Vec3 way, Vec3 there, double until) {
			this.name = name;
			this.id = one.getUUID();
			this.way = way;
			this.there = there;
			this.until = until;
		}

		private Walker with(String rider) {
			this.rider = rider;
			return this;
		}

		private Walker thrown(Vec3 speed) {
			thrown = speed;
			return this;
		}

		/** Only walks past, if it has nowhere to come out. */
		private boolean passes() {
			return there == null;
		}
	}

	private static final Map<String, List<Spot>> PLACES = new ConcurrentHashMap<>();
	private static final Map<String, UUID> FOLLOWED = new ConcurrentHashMap<>();
	private static volatile Walker walker;
	private static boolean listening;

	PortalCrowdScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void play() {
		if (!listening) {
			listening = true;
			ServerTickEvents.START_SERVER_TICK.register(PortalCrowdScenes::walk);
			ServerTickEvents.END_SERVER_TICK.register(PortalCrowdScenes::note);
		}
		command("gamerule spawn_mobs false");
		command("gamemode creative @a");
		command("difficulty easy");
		switch (Played.part("")) {
			case "near" -> near();
			case "far" -> far();
			case "behind" -> behind();
			case "films" -> films();
			default -> beyond();
		}
		walker = null;
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private static Entity find(MinecraftServer server, UUID id) {
		for (ServerLevel level : server.getAllLevels()) if (level.getEntity(id) instanceof Entity one && !one.isRemoved()) return one;
		return null;
	}

	private static void walk(MinecraftServer server) {
		Walker now = walker;
		if (now == null || now.over) return;
		Entity one = find(server, now.id);
		if (one == null) return;
		if (now.last != null && (!now.last.world.equals(one.level().dimension().identifier()) || now.last.at.distanceTo(one.position()) > LEAP)) {
			now.crossed = true;
			now.way = now.there;
		}
		if (now.thrown == null) one.setPos(one.position().add(now.way.scale(PACE)));
		else if (now.last == null) hurl(one, now.thrown);
		if ((now.crossed || now.passes()) && (now.gone += PACE) > now.until) now.over = true;
		if (now.over && now.thrown != null) hurl(one, Vec3.ZERO); // or it flies on, out of the picture
		now.last = new Spot(one.level().dimension().identifier(), one.position());
	}

	/** Further than anybody here goes in one tick. */
	private static final double LEAP = 3;

	private static void hurl(Entity one, Vec3 speed) {
		one.setDeltaMovement(speed);
		one.needsSync = true;
	}

	private static void note(MinecraftServer server) {
		// It would close by itself after half a minute.
		if (!FOLLOWED.isEmpty()) for (ServerLevel level : server.getAllLevels()) for (Entity e : level.getAllEntities()) if (e instanceof SlingPortal && e.tickCount > 450) e.tickCount = 101;
		FOLLOWED.forEach((name, id) -> {
			Entity one = find(server, id);
			if (one == null) return;
			PLACES.computeIfAbsent(name, n -> new java.util.concurrent.CopyOnWriteArrayList<>()).add(new Spot(one.level().dimension().identifier(), one.position()));
		});
	}

	private static Entity comes(String name, ServerLevel level, EntityType<? extends Entity> type, double x, double y, double z, boolean stays) {
		Entity one = type.create(level, EntitySpawnReason.COMMAND);
		if (one instanceof ItemEntity item) {
			item.setItem(new ItemStack(Items.DIAMOND));
			item.setNeverPickUp();
		}
		if (one instanceof Mob mob) {
			mob.setNoAi(true);
			if (stays) mob.setPersistenceRequired();
		}
		one.snapTo(x, y, z, 0, 0);
		level.addFreshEntity(one);
		Drawn.WHO.put(one.getUUID(), name);
		FOLLOWED.put(name, one.getUUID());
		return one;
	}

	private static void leaves(MinecraftServer server, String name) {
		UUID id = FOLLOWED.remove(name);
		Entity one = id == null ? null : find(server, id);
		if (one != null) one.discard();
	}

	/** Until one can go through this ring and see the other side in it. */
	private boolean opens(double x, double z) {
		return until(300, () -> ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof SlingPortal ring && Math.hypot(e.getX() - x, e.getZ() - z) < 1.5) return PortalOpening.isPassable(ring) && LivePortals.isLive(ring);
			}
			return false;
		}));
	}

	private boolean knows(String... names) {
		return ctx.computeOnClient(mc -> {
			List<String> known = new ArrayList<>();
			for (Level level : new Level[]{mc.level, ForeignWorlds.find(Level.NETHER.identifier())}) {
				if (level instanceof net.minecraft.client.multiplayer.ClientLevel one) for (Entity e : one.entitiesForRendering()) if (Drawn.WHO.get(e.getUUID()) instanceof String name) known.add(name);
			}
			return known.containsAll(Arrays.asList(names));
		});
	}

	/** Follows one that walks through, and says for how long nobody saw it, how far from the way it took it was drawn, and at how many images it was in two worlds. */
	private List<double[]> follows(Walker one) {
		check(one.name + ": seen before it starts", until(100, () -> knows(one.name)));
		ctx.waitTicks(4); // it stands where the server put it
		ctx.runOnClient(mc -> Drawn.start());
		walker = one;
		for (int i = 0; i < 400 && !one.over; i++) ctx.waitTicks(1);
		for (int i = 0; i < 12; i++) ctx.waitTicks(1); // what the server said last is on its way
		walker = null;
		List<double[]> result = new ArrayList<>(List.of(judge(one.name)));
		if (one.rider != null) result.add(judge(one.rider));
		if (!one.crossed && !one.passes() || !one.over) check(one.name + ": went all the way", false);
		return result;
	}

	/** To the way it took, not only to where it was at the end of a tick: something fast covers a lot of ground in one. */
	private static double away(List<Spot> spots, Drawn.Look look) {
		double best = 99;
		Spot before = null;
		for (Spot spot : spots) {
			if (!spot.world.equals(look.world())) {
				before = null;
				continue;
			}
			Vec3 from = before == null || before.at.distanceTo(spot.at) > LEAP ? spot.at : before.at, way = spot.at.subtract(from);
			double part = way.lengthSqr() < 1.0E-6 ? 0 : Math.clamp(look.at().subtract(from).dot(way) / way.lengthSqr(), 0, 1);
			best = Math.min(best, from.add(way.scale(part)).distanceTo(look.at()));
			before = spot;
		}
		return best;
	}

	/** Longest time not shown, in ticks and in images, greatest distance between where it is drawn and where the server has had it, and images at which it is in two worlds. */
	private double[] judge(String name) {
		List<Drawn.Look> looks = ctx.computeOnClient(mc -> Drawn.stop());
		List<Drawn.Known> known = ctx.computeOnClient(mc -> Drawn.known());
		Map<Integer, List<Drawn.Look>> images = looks.stream().filter(l -> l.who().equals(name)).collect(Collectors.groupingBy(Drawn.Look::image));
		int run = 0, longest = 0, unknown = 0;
		long since = known.isEmpty() ? 0 : known.getFirst().tick(), ticksLost = 0;
		StringBuilder how = new StringBuilder();
		for (int i = 0; i < known.size(); i++) {
			List<Drawn.Look> mine = images.getOrDefault(i, List.of());
			long tick = known.get(i).tick();
			if (mine.stream().anyMatch(Drawn.Look::shown)) {
				if (run > 0) how.append(String.format(Locale.ROOT, " %d images, %d ticks%s;", run, tick - since, unknown > 0 ? " (" + unknown + " not even known)" : ""));
				since = tick;
				run = unknown = 0;
				continue;
			}
			if (!known.get(i).who().contains(name)) unknown++;
			for (Drawn.Look look : mine) McuMod.LOGGER.info("[crowd] {} not shown: {}", name, look);
			longest = Math.max(longest, ++run);
			ticksLost = Math.max(ticksLost, tick - since);
		}
		double away = 0;
		Drawn.Look worst = null;
		for (List<Drawn.Look> mine : images.values()) for (Drawn.Look look : mine) {
			if (look.at() == null) continue;
			double near = away(PLACES.get(name), look);
			if (near > away) {
				away = near;
				worst = look;
			}
		}
		McuMod.LOGGER.info("[check] note: {}: {} images, not shown:{} drawn at most {} blocks from its way{}", name, known.size(), how.isEmpty() ? " never;" : how,
				String.format(Locale.ROOT, "%.2f", away), away > 0.7 ? " " + worst : "");
		return new double[]{ticksLost, longest, away, known.stream().filter(image -> image.twice().contains(name)).count(),
				looks.stream().filter(l -> l.who().equals(name) && l.shown()).mapToDouble(Drawn.Look::legs).max().orElse(0)};
	}

	/** Those that stand still and in sight: at how many images each of them was missing, or known and not drawn. */
	private int[] stands(String what, String... names) {
		List<Drawn.Look> looks = ctx.computeOnClient(mc -> Drawn.stop());
		List<Drawn.Known> known = ctx.computeOnClient(mc -> Drawn.known());
		int missing = 0, hidden = 0;
		McuMod.LOGGER.info("[check] note: {}: {} images", what, known.size());
		for (String name : names) {
			int gone = (int) known.stream().filter(image -> !image.who().contains(name)).count(), blind = 0, seen = 0;
			for (Drawn.Look look : looks) if (look.who().equals(name) && look.inSight()) {
				if (look.at() == null) {
					blind++;
					McuMod.LOGGER.info("[crowd] {} not drawn: {}", name, look);
				} else seen++;
			}
			missing += gone;
			hidden += blind;
			McuMod.LOGGER.info("[check] note: {}: missing {}, in sight and not drawn {}, drawn {}", name, gone, blind, seen);
			if (seen == 0) hidden++; // it was never looked at
		}
		return new int[]{missing, hidden};
	}

	private void open(BlockPos from, float yaw, UnaryOperator<ServerLevel> world, BlockPos to, float yawThere) {
		server(p -> SlingPortal.open(p.getUUID(), p.level(), from, yaw, world.apply(p.level()), to, yawThere));
	}

	private void stand(double x, double z, double yaw, double pitch) {
		command("tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		settle();
	}

	/** Several times, so that it goes through at any moment between two looks of the server at who is there. */
	private void walks(String what, int times, BiFunction<ServerPlayer, Integer, Walker> starts) {
		walks(what, times, 0, starts);
	}

	/** @param speed of what is thrown: the game flies it on by itself, and hears a tick late, or more on a bad line, that it went through. Until then it is behind the ring. */
	private void walks(String what, int times, double speed, BiFunction<ServerPlayer, Integer, Walker> starts) {
		int late = speed == 0 ? -1 : 2 + Rough.leap();
		double limit = 0.7 + speed * Math.max(1, late - 1);
		List<double[]> all = new ArrayList<>();
		for (int i = 0; i < times; i++) {
			int n = i;
			Walker one = sp.getServer().computeOnServer(s -> starts.apply(s.getPlayerList().getPlayers().getFirst(), n));
			all.addAll(follows(one));
			server(p -> {
				leaves(p.level().getServer(), one.name);
				if (one.rider != null) leaves(p.level().getServer(), one.rider);
			});
			ctx.waitTicks(i % 2 + 1);
		}
		check(what + ": seen all the way (not for " + all.stream().map(r -> String.valueOf((int) r[1])).collect(Collectors.joining(" ")) + " images, "
				+ all.stream().map(r -> String.valueOf((int) r[0])).collect(Collectors.joining(" ")) + " ticks)", all.stream().allMatch(r -> r[1] == 0 || r[0] <= late));
		check(what + ": never drawn where it has not been (" + all.stream().map(r -> String.format(Locale.ROOT, "%.2f", r[2])).collect(Collectors.joining(" ")) + ")",
				all.stream().allMatch(r -> r[2] < limit));
		check(what + ": never on both sides at once (" + all.stream().map(r -> String.valueOf((int) r[3])).collect(Collectors.joining(" ")) + " images)", all.stream().allMatch(r -> r[3] == 0));
	}

	/** One of these every other time with somebody on its back. */
	private Walker walks(String name, int i, ServerLevel level, EntityType<? extends Mob> type, double x, double at, double z, boolean stays, Vec3 way, Vec3 there, double until) {
		Entity one = comes(name + " " + i, level, type, x, at, z, stays);
		Walker walker = new Walker(name + " " + i, one, way, there, until);
		if (i % 2 == 0) return walker;
		comes("rider of " + name + " " + i, level, EntityTypes.CHICKEN, x, at + 1, z, true).startRiding(one, true, false);
		return walker.with("rider of " + name + " " + i);
	}

	/** Straight at the ring: two arrows, then a diamond. */
	private void thrown(String what, double at) {
		walks(what, 3, 2 * SHOT, (p, i) -> {
			Entity one = comes("shot " + i, p.level(), i < 2 ? EntityTypes.ARROW : EntityTypes.ITEM, 60.5, at, 1 + 0.3 * i, true);
			one.setNoGravity(true);
			return new Walker("shot " + i, one, Vec3.ZERO, Vec3.ZERO, 0.1).thrown(new Vec3(0, 0, i == 1 ? -2 * SHOT : -SHOT));
		});
	}

	// ---------------------------------------------------------------------------------------------- the four places

	private void beyond() {
		String there = "execute in minecraft:the_nether run ";
		command(there + "forceload add 184 16 232 64");
		check("the land beyond is there", until(400, () -> sp.getServer().computeOnServer(s -> s.getLevel(Level.NETHER).isLoaded(new BlockPos(200, 80, 40)) && s.getLevel(Level.NETHER).isLoaded(new BlockPos(214, 80, 48)))));
		command(there + "fill 198 80 32 214 88 48 minecraft:air");
		command(there + "fill 198 79 32 214 79 48 minecraft:crimson_nylium");
		stand(62, 5, 170, 5);
		server(p -> {
			ServerLevel nether = p.level().getServer().getLevel(Level.NETHER);
			comes("strider", nether, EntityTypes.STRIDER, 205.5, 80, 40.2, true);
			comes("piglin", nether, EntityTypes.PIGLIN, 209.5, 80, 39.0, true);
			comes("sheep", p.level(), EntityTypes.SHEEP, 63.5, y, -2.5, true);
		});
		open(new BlockPos(60, y, -4), 0f, l -> l.getServer().getLevel(Level.NETHER), new BlockPos(200, 80, 40), -90f);
		check("one sees and goes through", opens(60.5, -3.5) && until(200, () -> knows("strider", "piglin", "sheep")));
		moves("around the ring", "strider", "piglin", "sheep");
		walks("into the Nether", 6, (p, i) -> walks("pig", i, p.level(), EntityTypes.PIG, 60.5, y, 1, true, new Vec3(0, 0, -1), new Vec3(1, 0, 0), 5));
		walks("out of the Nether", 6, (p, i) -> walks("cow", i, p.level().getServer().getLevel(Level.NETHER), EntityTypes.COW, 206, 80, 40.5, true, new Vec3(-1, 0, 0), new Vec3(0, 0, 1), 4));
		thrown("shot into the Nether", y + 1.2);
		shot("a_beyond");
		command(there + "forceload remove all");
	}

	/** The player goes from side to side, across the border of a chunk, and looks away and back. */
	private void moves(String what, String... names) {
		ctx.runOnClient(mc -> Drawn.start());
		for (int turn = 0; turn < 3; turn++) {
			for (var key : List.of(ctx.computeOnClient(mc -> mc.options.keyRight), ctx.computeOnClient(mc -> mc.options.keyLeft))) {
				ctx.getInput().holdKey(key);
				ctx.waitTicks(14);
				ctx.getInput().releaseKey(key);
				ctx.waitTicks(4);
			}
			ctx.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 120));
			ctx.waitTicks(4);
			ctx.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() - 120));
			ctx.waitTicks(4);
		}
		int[] lost = stands(what, names);
		check(what + ": nobody goes missing (" + lost[0] + ")", lost[0] == 0);
		check(what + ": whoever is in sight is drawn (" + lost[1] + ")", lost[1] == 0);
	}

	private void near() {
		stand(66.5, 7, 180, 3);
		for (int apart : new int[]{12, 5}) {
			int x = 60 + apart;
			open(new BlockPos(60, y, -4), 0f, l -> l, new BlockPos(x, y, -4), 0f);
			check("both ends show the other, " + apart + " blocks away", opens(60.5, -3.5) && opens(x + 0.5, -3.5));
			walks("from one ring to the other, " + apart + " blocks away", 4, (p, i) -> walks("pig", i, p.level(), EntityTypes.PIG, 60.5, y, 1, true, new Vec3(0, 0, -1), new Vec3(0, 0, 1), 4));
			thrown("shot from one ring to the other, " + apart + " blocks away", y + 1.2);
			shot("b_near_" + apart);
			server(p -> SlingPortal.close(p.getUUID()));
			ctx.waitTicks(20);
		}
	}

	/** Farther than the game lets creatures live without a player next to them. */
	private void far() {
		stand(62, 5, 170, 5);
		open(new BlockPos(60, y, -4), 0f, l -> l, new BlockPos(360, y, -4), 0f);
		check("one sees and goes through", opens(60.5, -3.5));
		server(p -> {
			comes("husk", p.level(), EntityTypes.HUSK, 361.5, y, 2.5, false);
			comes("spider", p.level(), EntityTypes.SPIDER, 363.2, y, 4.5, false);
			comes("llama", p.level(), EntityTypes.LLAMA, 361.5, y, 6.5, false);
		});
		boolean known = until(60, () -> knows("husk", "spider", "llama"));
		check("those at the far end are there", known);
		moves("at the far end", "husk", "spider", "llama");
		check("the game does not count them among those around the player", sp.getServer().computeOnServer(s -> s.overworld().getChunkSource().getLastSpawnState().getMobCategoryCounts().getInt(MobCategory.MONSTER)) == 0);
		walks("to the far end", 3, (p, i) -> walks("husk", i, p.level(), EntityTypes.HUSK, 60.5, y, 1, false, new Vec3(0, 0, -1), new Vec3(0, 0, 1), 4));
		walks("from the far end", 3, (p, i) -> walks("zombie", i, p.level(), EntityTypes.HUSK, 360.5, y, 3, false, new Vec3(0, 0, -1), new Vec3(0, 0, 1), 4));
		shot("c_far");
		server(p -> SlingPortal.close(p.getUUID()));
		check("once it is closed, the monsters are gone and the llama is not", until(100, () -> sp.getServer().computeOnServer(s ->
				find(s, FOLLOWED.get("husk")) == null && find(s, FOLLOWED.get("spider")) == null && find(s, FOLLOWED.get("llama")) != null)));
	}

	/** The far end is close by, but a wall hides it from where the player stands. */
	private void behind() {
		command("fill 36 " + y + " -14 86 " + (y + 14) + " -13 minecraft:stone");
		stand(62, 5, 170, 5);
		server(p -> {
			comes("pig", p.level(), EntityTypes.PIG, 60.0, y, -36.5, true);
			comes("cow", p.level(), EntityTypes.COW, 58.5, y, -38.5, true);
			comes("goat", p.level(), EntityTypes.GOAT, 60.0, y, -40.5, true);
		});
		open(new BlockPos(60, y, -4), 0f, l -> l, new BlockPos(60, y, -31), 180f);
		check("one sees and goes through", opens(60.5, -3.5) && until(100, () -> knows("pig", "cow", "goat")));
		moves("behind the wall", "pig", "cow", "goat");
		Walker hen = sp.getServer().computeOnServer(s -> new Walker("hen", comes("hen", s.overworld(), EntityTypes.CHICKEN, 58.6, y, -35.5, true), new Vec3(1, 0, 0), null, 2));
		double[] seen = follows(hen).getFirst();
		check("somebody walks past behind the wall, in full view (not for " + (int) seen[1] + " images)", seen[1] == 0);
		check("on its legs (" + seen[4] + ")", seen[4] > 1);
		shot("d_behind");
	}

	/** For the notes of a version: with EntityCulling or without, before a cure and after. */
	private void films() {
		command("fill 36 " + y + " -14 86 " + (y + 14) + " -13 minecraft:stone");
		stand(61.5, 1.5, 170, 8);
		server(p -> {
			comes("pig", p.level(), EntityTypes.PIG, 60.0, y, -36.5, true);
			comes("cow", p.level(), EntityTypes.COW, 58.5, y, -39.5, true);
		});
		open(new BlockPos(60, y, -4), 0f, l -> l, new BlockPos(60, y, -31), 180f);
		check("one sees and goes through", opens(60.5, -3.5));
		ctx.waitTicks(20);
		walker = sp.getServer().computeOnServer(s -> new Walker("hen", comes("hen", s.overworld(), EntityTypes.CHICKEN, 56, y, -35.0, true), new Vec3(1, 0, 0), null, 8));
		Film.start(ctx, "behind").roll(50).stop();
		walker = null;
		server(p -> {
			SlingPortal.close(p.getUUID());
			for (String one : List.of("pig", "cow", "hen")) leaves(p.level().getServer(), one);
		});
		command("fill 36 " + y + " -14 86 " + (y + 14) + " -13 minecraft:air");
		stand(64.5, 6, 180, 6);
		open(new BlockPos(60, y, -4), 0f, l -> l, new BlockPos(68, y, -4), 0f);
		check("both ends show the other", opens(60.5, -3.5) && opens(68.5, -3.5));
		walker = sp.getServer().computeOnServer(s -> walks("pig", 1, s.overworld(), EntityTypes.PIG, 60.5, y, 0, true, new Vec3(0, 0, -1), new Vec3(0, 0, 1), 4));
		Film.start(ctx, "through").roll(50).stop();
	}
}
