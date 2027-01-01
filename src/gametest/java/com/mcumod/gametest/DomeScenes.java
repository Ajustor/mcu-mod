package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.energy.DomeGrounds;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.core.energy.EnergyReserve;
import com.mcumod.core.energy.GroundSurvey;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The dome one puts over one's own base: what is seen of it from outside, in real places, then what it does. */
final class DomeScenes extends HeroScenes {

	private static final EnergyReserve.Rules RULES = new EnergyReserve.Rules(200, 0.2f, 200, 0.5f);

	/** Where the base is built, by the name of the part to play. */
	private record Place(String biome, ResourceKey<Level> level, int radius) {
	}

	private static final Map<String, Place> PLACES = Map.ofEntries(
			Map.entry("plains", new Place("plains", Level.OVERWORLD, 32)),
			Map.entry("forest", new Place("forest", Level.OVERWORLD, 32)),
			Map.entry("snow", new Place("snowy_taiga", Level.OVERWORLD, 32)),
			Map.entry("desert", new Place("desert", Level.OVERWORLD, 48)),
			Map.entry("shore", new Place("beach", Level.OVERWORLD, 32)),
			Map.entry("slope", new Place("windswept_hills", Level.OVERWORLD, 32)),
			Map.entry("badlands", new Place("badlands", Level.OVERWORLD, 32)),
			Map.entry("jungle", new Place("jungle", Level.OVERWORLD, 24)),
			Map.entry("sea", new Place("ocean", Level.OVERWORLD, 24)),
			Map.entry("nether", new Place("nether_wastes", Level.NETHER, 16)),
			Map.entry("end", new Place("end_highlands", Level.END, 24)));

	private DomeScenes(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		super(ctx, sp, 0);
	}

	static void play(ClientGameTestContext ctx) {
		String part = Played.part("plains");
		if (part.equals("use")) {
			BaseDomeScenes.play(ctx);
			return;
		}
		int failures;
		try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed(System.getenv().getOrDefault("MCU_SEED", "wakanda"))).create()) {
			DomeScenes scenes = new DomeScenes(ctx, sp);
			for (String command : new String[] {"time set 5000", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule advance_weather false", "gamerule random_tick_speed 0",
					"gamerule fall_damage false", "difficulty normal", "gamemode spectator @a"}) scenes.command(command);
			scenes.film();
			if (part.equals("inside")) scenes.inside();
			if (part.equals("many")) scenes.many();
			if (part.equals("chests")) for (String where : new String[] {"plains", "slope"}) scenes.chests(where);
			if (part.equals("home")) scenes.home();
			for (String name : part.split(",")) if (PLACES.containsKey(name)) scenes.land(name, PLACES.get(name));
			failures = scenes.failures;
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	// ------------------------------------------------------------------------------------------------ tools

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.getPlayerList().getPlayers().getFirst().level()));
	}

	private void act(Consumer<ServerLevel> what) {
		sp.getServer().runOnServer(s -> what.accept(s.getPlayerList().getPlayers().getFirst().level()));
	}

	/** The eye there, looking at that point. */
	private void eye(Vec3 from, Vec3 at) {
		server(p -> {
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			Vec3 to = at.subtract(from);
			p.connection.teleport(from.x, from.y - p.getEyeHeight(), from.z, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())));
		});
	}

	private void film() {
		if (!ctx.computeOnClient(mc -> mc.gui.hud.isHidden())) ctx.runOnClient(mc -> mc.gui.hud.toggle());
		ctx.getInput().resizeWindow(1280, 720);
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(12);
			mc.options.cloudStatus().set(CloudStatus.OFF);
			mc.options.bobView().set(false);
		});
		ctx.waitTicks(40);
	}

	/** Until the land stands still: new pieces of it keep coming for a while. */
	private void still(int ticks) {
		int last = -1;
		for (int same = 0, t = 0; same < 3 && t < ticks; t += 10) {
			ctx.waitTicks(10);
			int now = ctx.computeOnClient(mc -> mc.levelRenderer.hasRenderedAllSections() ? mc.level.getChunkSource().getLoadedChunksCount() : -1 - (int) (mc.level.getGameTime() % 1000));
			same = now == last ? same + 1 : 0;
			last = now;
		}
	}

	private long frame() {
		long total = 0;
		for (int i = 0; i < 40; i++) {
			ctx.waitTick();
			total += ctx.computeOnClient(mc -> mc.getFrameTimeNs());
		}
		return total / 40 / 1000;
	}

	private static int ground(ServerLevel level, int x, int z) {
		level.getChunk(x >> 4, z >> 4);
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
	}

	// ------------------------------------------------------------------------------------------------ what one sees

	/** The first free block above the ground, in the middle of a place of that kind. */
	private BlockPos site(String name, Place place) {
		if (!place.level.equals(Level.OVERWORLD)) command("execute in " + place.level.identifier() + " run tp @a 0 90 0");
		ctx.waitTicks(20);
		ResourceKey<Biome> biome = ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace(place.biome));
		return level(l -> {
			BlockPos from = new BlockPos(name.equals("end") ? 1200 : 0, 70, 0);
			Pair<BlockPos, Holder<Biome>> found = l.findClosestBiome3d(b -> b.is(biome), from, 6400, 32, 64);
			if (found == null) return null;
			BlockPos at = found.getFirst();
			int reach = place.radius;
			// The spot nearby that shows best what this place is for.
			BlockPos best = null;
			double most = -1e9;
			for (int dx = -96; dx <= 96; dx += 16) for (int dz = -96; dz <= 96; dz += 16) {
				int x = at.getX() + dx, z = at.getZ() + dz;
				if (name.equals("nether")) {
					for (int y = 34; y < 100; y++) {
						BlockPos here = new BlockPos(x, y, z);
						if (!l.getBlockState(here.below()).isSolidRender() || !l.getBlockState(here).isAir()) continue;
						int room = 0;
						for (int i = 0; i < 40; i++) {
							double turn = i * Math.PI / 20;
							for (int far = 0; far < 48 && l.getBlockState(here.offset((int) (Math.cos(turn) * far), 5, (int) (Math.sin(turn) * far))).isAir(); far++) room++;
						}
						if (room > most) {
							most = room;
							best = here;
						}
						y += 10;
					}
					continue;
				}
				int y = ground(l, x, z);
				if (y <= l.getMinY() + 2) continue;
				if (!l.getBiome(new BlockPos(x, y, z)).is(biome) && !name.equals("shore")) continue;
				int[] round = new int[8];
				int wet = 0;
				double tilt = 0;
				for (int i = 0; i < 8; i++) {
					int rx = x + (int) (Math.cos(i * Math.PI / 4) * (reach + 4)), rz = z + (int) (Math.sin(i * Math.PI / 4) * (reach + 4));
					round[i] = ground(l, rx, rz);
					if (!l.getFluidState(new BlockPos(rx, round[i] - 1, rz)).isEmpty()) wet++;
				}
				for (int i = 0; i < 4; i++) tilt = Math.max(tilt, Math.abs(round[i] - round[i + 4]));
				double rough = java.util.Arrays.stream(round).max().getAsInt() - java.util.Arrays.stream(round).min().getAsInt();
				double score = switch (name) {
					case "slope" -> tilt > 24 ? 24 - tilt : tilt;
					case "shore" -> -Math.abs(wet - 4) * 10 - rough + (l.getFluidState(new BlockPos(x, y - 1, z)).isEmpty() ? 5 : 0);
					case "sea" -> wet * 10 - rough;
					default -> -rough - wet * 20;
				};
				if (score > most) {
					most = score;
					best = new BlockPos(x, y, z);
				}
			}
			return best;
		});
	}

	private record View(String name, Vec3 from, Vec3 to) {
	}

	/** From where one looks: far, from two sides; close by; from above. In the open air. */
	private List<View> views(String name, BlockPos at, int radius) {
		return level(l -> {
			List<View> views = new ArrayList<>();
			Vec3 middle = Vec3.atBottomCenterOf(at).add(0, 4, 0);
			if (name.equals("nether")) {
				int count = 0;
				for (int i = 0; i < 16 && count < 3; i++) {
					double turn = i * Math.PI / 8;
					Vec3 from = Vec3.atCenterOf(at).add(Math.cos(turn) * (radius + 8), 4, Math.sin(turn) * (radius + 8));
					boolean clear = true;
					for (double t = 0; t < 1 && clear; t += 0.02) clear = l.getBlockState(BlockPos.containing(from.lerp(middle, t))).isAir();
					if (clear) views.add(new View("near" + count++, from, middle));
				}
				return views;
			}
			for (int i = 0; i < 2; i++) {
				double turn = 0.6 + i * 2.2, far = radius + 55;
				int x = at.getX() + (int) (Math.cos(turn) * far), z = at.getZ() + (int) (Math.sin(turn) * far);
				views.add(new View("far" + i, new Vec3(x + 0.5, Math.max(ground(l, x, z), at.getY()) + 12, z + 0.5), middle));
			}
			for (int i = 0; i < 2; i++) {
				double turn = 1.9 + i * 2.6, far = radius + 7;
				int x = at.getX() + (int) (Math.cos(turn) * far), z = at.getZ() + (int) (Math.sin(turn) * far);
				views.add(new View("near" + i, new Vec3(x + 0.5, ground(l, x, z) + (name.equals("jungle") ? 3 : 1.7), z + 0.5), middle.with(net.minecraft.core.Direction.Axis.Y, Math.max(middle.y, ground(l, x, z) + 3))));
			}
			views.add(new View("above", Vec3.atCenterOf(at).add(radius + 24, radius + 34, 14), Vec3.atBottomCenterOf(at)));
			return views;
		});
	}

	private void look(String prefix, List<View> views) {
		for (View view : views) {
			eye(view.from, view.to);
			still(200);
			shot(prefix + "_" + view.name);
		}
	}

	/** Houses, light, smoke, somebody at home, and a tower that would hide what is behind. */
	private void build(BlockPos at, int radius) {
		int x = at.getX(), y = at.getY(), z = at.getZ(), wide = radius / 4;
		command("fill " + (x - wide) + " " + (y - 1) + " " + (z - wide) + " " + (x + wide) + " " + (y - 1) + " " + (z + wide) + " minecraft:stone_bricks");
		command("fill " + (x - wide) + " " + y + " " + (z - wide) + " " + (x + wide) + " " + (y + 9) + " " + (z + wide) + " minecraft:oak_planks hollow");
		command("fill " + (x - wide) + " " + (y + 3) + " " + (z - 2) + " " + (x + wide) + " " + (y + 5) + " " + (z + 2) + " minecraft:sea_lantern replace minecraft:oak_planks");
		command("fill " + (x + wide + 3) + " " + y + " " + (z - 3) + " " + (x + wide + 9) + " " + (y + Math.min(26, radius - 8)) + " " + (z + 3) + " minecraft:polished_blackstone");
		command("fill " + (x - wide - 8) + " " + y + " " + (z - 9) + " " + (x - wide - 4) + " " + (y + 6) + " " + (z - 3) + " minecraft:white_concrete");
		command("setblock " + (x - wide - 6) + " " + (y + 7) + " " + (z - 6) + " minecraft:campfire");
		command("setblock " + x + " " + (y + 10) + " " + z + " minecraft:chest");
		command("setblock " + (x + 2) + " " + (y + 10) + " " + z + " minecraft:red_banner");
		command("summon minecraft:villager " + (x + 1) + " " + (y + 10) + " " + (z + 2) + " {NoAI:1b,CustomName:'\"Somebody\"',CustomNameVisible:1b}");
		command("summon minecraft:cow " + (x - 1) + " " + (y + 10) + " " + (z - 2) + " {NoAI:1b}");
	}

	private void raise(BlockPos at, int radius) {
		act(l -> {
			DomeGrounds.lay(l, at, GroundSurvey.of(l, Vec3.atCenterOf(at), radius));
			EnergyDomes.raise(l, new EnergyDome(at, Vec3.atCenterOf(at), radius, radius, DomeGrounds.of(l, at).foot(), EnergyDome.BLUE_VIOLET, RULES, EnergyReserve.full(RULES, l.getGameTime()), true, l.getGameTime()));
		});
	}

	/** A block of stone as large as it can be, that nothing can be seen through but for the dome; then the net, from inside and where it is touched. */
	private void inside() {
		BlockPos at = site("plains", PLACES.get("plains"));
		int x = at.getX(), y = at.getY(), z = at.getZ(), radius = 48;
		eye(Vec3.atCenterOf(at).add(0, 20, 0), Vec3.atCenterOf(at));
		still(1200);
		List<View> views = views("plains", at, radius);
		// Things of others, right beside the edge: they stay.
		int by = x + (int) (Math.cos(1.9) * (radius + 2.5)), bz = z + (int) (Math.sin(1.9) * (radius + 2.5)), ground = level(l -> ground(l, by, bz));
		command("setblock " + by + " " + ground + " " + bz + " minecraft:chest");
		command("setblock " + (by + 2) + " " + ground + " " + bz + " minecraft:red_banner");
		command("setblock " + (by - 2) + " " + ground + " " + bz + " minecraft:lantern");
		command("summon minecraft:cow " + (by + 4) + " " + ground + " " + bz + " {NoAI:1b}");
		// Water that falls onto the dome, and a cane whose foot is under it.
		int fx = x + (int) (Math.cos(1.8) * radius * 0.95), fz = z + (int) (Math.sin(1.8) * radius * 0.95), fall = level(l -> ground(l, fx, fz));
		command("setblock " + fx + " " + (fall + 24) + " " + fz + " minecraft:water");
		int cx = x + (int) (Math.cos(2.05) * radius * 0.96), cz = z + (int) (Math.sin(2.05) * radius * 0.96), cane = level(l -> ground(l, cx, cz));
		command("fill " + cx + " " + cane + " " + cz + " " + cx + " " + (cane + 17) + " " + cz + " minecraft:bamboo");
		views.add(new View("edge", new Vec3(x + Math.cos(1.95) * (radius + 26), ground + 7, z + Math.sin(1.95) * (radius + 26)), new Vec3(x + Math.cos(1.9) * (radius - 4), ground + 7, z + Math.sin(1.9) * (radius - 4))));
		look("cube_a", views);
		for (int floor = 0; floor < 34; floor += 17) command("fill " + (x - 17) + " " + (y + floor) + " " + (z - 17) + " " + (x + 16) + " " + (y + floor + 16) + " " + (z + 16) + " minecraft:stone");
		look("cube_b", views);
		raise(at, radius);
		ctx.waitTicks(60);
		look("cube_c", views);
		// At night too, with a lamp on.
		command("time set midnight");
		ctx.waitTicks(20);
		look("cube_night", List.of(views.get(2)));
		command("time set 5000");
		eye(new Vec3(x + 24.5, y + 4, z + 24.5), new Vec3(x + 40, y + 14, z + 10));
		still(200);
		ctx.waitTicks(30);
		shot("inside_net");
		eye(new Vec3(x + 20.5, y + 16, z + 30.5), new Vec3(x + 90, y + 6, z + 60));
		still(100);
		shot("inside_out");
		// From outside: only where it is struck.
		View near = views.get(2);
		eye(near.from, near.to);
		still(200);
		Vec3 aim = near.to.subtract(near.from).normalize();
		command(String.format(java.util.Locale.ROOT, "summon minecraft:arrow %f %f %f {Motion:[%f,%f,%f]}", near.from.x + aim.x * 1.5, near.from.y + aim.y * 1.5 + 0.2, near.from.z + aim.z * 1.5, aim.x * 1.6, aim.y * 1.6 + 0.12, aim.z * 1.6));
		for (int i = 0; i < 4; i++) {
			ctx.waitTicks(4);
			shot("struck_" + i);
		}
		act(l -> EnergyDomes.strike(l, EnergyDomes.of(l, at), EnergyDomes.of(l, at).centre(), 5000));
		ctx.waitTicks(4);
		shot("falls_0");
		ctx.waitTicks(40);
		shot("falls_1");
	}

	/** A small house with two double chests, one on the other, put there once the dome is up: as somebody lives in it. */
	private void home() {
		BlockPos at = site("plains", PLACES.get("plains"));
		int radius = 24, x = at.getX(), y = at.getY(), z = at.getZ();
		eye(Vec3.atCenterOf(at).add(0, 20, 0), Vec3.atCenterOf(at));
		still(1200);
		List<View> views = views("plains", at, radius);
		raise(at, radius);
		ctx.waitTicks(40);
		command("fill " + (x - 5) + " " + (y - 1) + " " + (z - 4) + " " + (x + 5) + " " + (y + 4) + " " + (z + 4) + " minecraft:spruce_planks hollow");
		for (int up = 0; up < 2; up++) for (int side = -3; side <= 3; side += 6) {
			command("setblock " + (x + side) + " " + (y + up) + " " + z + " minecraft:chest[facing=north,type=left]");
			command("setblock " + (x + side + 1) + " " + (y + up) + " " + z + " minecraft:chest[facing=north,type=right]");
		}
		ctx.waitTicks(40);
		eye(Vec3.atCenterOf(at).add(0, 2, -3), Vec3.atCenterOf(at).add(3, 0, 0));
		still(200);
		shot("home_inside");
		for (View view : views) {
			eye(view.from, view.to);
			still(200);
			shot("home_" + view.name);
			List<String> seen = drawn(at, radius);
			check("from " + view.name + ": no chest is drawn (" + seen.size() + ")", seen.isEmpty());
		}
	}

	/** Chests in the cellar, on every floor and along the edge: none of those inside is drawn for whoever is outside, in the open or not. */
	private void chests(String where) {
		BlockPos at = site(where, PLACES.get(where));
		int radius = 24;
		eye(Vec3.atCenterOf(at).add(0, 20, 0), Vec3.atCenterOf(at));
		still(1200);
		List<View> views = views(where, at, radius);
		int x = at.getX(), y = at.getY(), z = at.getZ();
		command("fill " + (x - 6) + " " + (y - 12) + " " + (z - 6) + " " + (x + 6) + " " + (y - 2) + " " + (z + 6) + " minecraft:stone_bricks hollow");
		act(l -> {
			for (int dx = -radius; dx <= radius; dx += 4) for (int dz = -radius; dz <= radius; dz += 4) for (int dy = -radius; dy <= radius; dy += 3) {
				BlockPos one = at.offset(dx, dy, dz);
				boolean cellar = Math.abs(dx) < 6 && Math.abs(dz) < 6 && dy < -2;
				if (one.distSqr(at) >= radius * radius || !cellar && !(l.getBlockState(one).isAir() && l.getBlockState(one.east()).isAir())) continue;
				// Every other one is a double chest, whose second half may be just outside.
				var chest = net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState();
				boolean two = (dx / 4 + dz / 4 & 1) == 0;
				l.setBlock(one, two ? chest.setValue(net.minecraft.world.level.block.ChestBlock.TYPE, net.minecraft.world.level.block.state.properties.ChestType.LEFT) : chest, 18);
				if (two) l.setBlock(one.east(), chest.setValue(net.minecraft.world.level.block.ChestBlock.TYPE, net.minecraft.world.level.block.state.properties.ChestType.RIGHT), 18);
			}
		});
		ctx.waitTicks(40);
		look(where + "_chests_a", views);
		eye(views.get(2).from, views.get(2).to);
		ctx.waitTicks(10);
		int before = drawn(at, radius).size();
		check(where + ": without the dome, they are (" + before + ")", before > 200);
		raise(at, radius);
		ctx.waitTicks(60);
		for (View view : views) {
			eye(view.from, view.to);
			still(200);
			shot(where + "_chests_b_" + view.name);
			List<String> seen = drawn(at, radius);
			check(where + ", from " + view.name + ": no chest is drawn (" + seen.size() + ": " + seen.stream().limit(12).toList() + ")", seen.isEmpty());
		}
	}

	/** Of the chests above the sheet of that dome, even by half, those the game would draw from here: where they are, from its middle. */
	private List<String> drawn(BlockPos at, int radius) {
		return ctx.computeOnClient(mc -> {
			var ground = com.mcumod.client.render.energy.ClearLand.ground(mc.level, at);
			java.util.function.Predicate<BlockPos> under = pos -> {
				if (ground == null) return pos.distSqr(at) < radius * radius;
				int column = ground.at(pos.getX(), pos.getZ());
				return ground.changes(column) && pos.getY() > ground.floor(column) && ground.covers(column, pos.getY()) && pos.getY() <= ground.highest(column);
			};
			List<String> seen = new ArrayList<>();
			for (BlockPos pos : BlockPos.betweenClosed(at.offset(-radius - 1, -radius, -radius - 1), at.offset(radius + 1, radius, radius + 1))) {
				if (!(mc.level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest)) continue;
				var state = chest.getBlockState();
				boolean two = state.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE;
				if (!under.test(pos) && !(two && under.test(net.minecraft.world.level.block.ChestBlock.getConnectedBlockPos(pos, state)))) continue;
				if (mc.getBlockEntityRenderDispatcher().tryExtractRenderState(chest, 0, null, false) != null) seen.add(pos.subtract(at).toShortString());
			}
			return seen;
		});
	}

	/** What several of them cost, all in sight. */
	private void many() {
		BlockPos at = site("plains", PLACES.get("plains"));
		int radius = 24;
		eye(Vec3.atCenterOf(at).add(0, 20, 0), Vec3.atCenterOf(at));
		still(1200);
		List<BlockPos> places = level(l -> {
			List<BlockPos> all = new ArrayList<>();
			for (int i = 0; i < 4; i++) {
				int x = at.getX() + (i % 2) * 90 - 45, z = at.getZ() + (i / 2) * 90 - 45;
				all.add(new BlockPos(x, ground(l, x, z), z));
			}
			return all;
		});
		for (BlockPos place : places) build(place, radius);
		Vec3 from = Vec3.atCenterOf(at).add(120, 60, 0);
		eye(from, Vec3.atCenterOf(at));
		still(400);
		shot("many_0");
		long[] took = new long[5];
		took[0] = frame();
		for (int i = 0; i < 4; i++) {
			raise(places.get(i), radius);
			ctx.waitTicks(40);
			still(200);
			took[i + 1] = frame();
			shot("many_" + (i + 1));
		}
		McuMod.LOGGER.info("[check] a frame takes {} us without a dome, {} with one in sight, {} with two, {} with three, {} with four", took[0], took[1], took[2], took[3], took[4]);
	}

	private void land(String name, Place place) {
		BlockPos at = site(name, place);
		check(name + ": there is such a place (" + (at == null ? "none" : at.toShortString()) + ")", at != null);
		if (at == null) return;
		eye(Vec3.atCenterOf(at).add(0, 20, 0), Vec3.atCenterOf(at));
		still(1200);
		List<View> views = views(name, at, place.radius);
		look(name + "_a", views);
		build(at, place.radius);
		ctx.waitTicks(40);
		look(name + "_b", views);
		String made = level(l -> {
			long before = System.nanoTime();
			Vec3 centre = Vec3.atCenterOf(at);
			var ground = GroundSurvey.of(l, centre, place.radius);
			long took = (System.nanoTime() - before) / 1000;
			DomeGrounds.lay(l, at, ground);
			EnergyDomes.raise(l, EnergyDome.over(at, centre, at.getY(), 0.5f, place.radius, place.radius, EnergyDome.BLUE_VIOLET, RULES));
			var raw = com.mcumod.core.energy.DomeGround.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, ground);
			return took + " us, kept: " + raw.isSuccess();
		});
		McuMod.LOGGER.info("[check] {}: the land was looked at in {}", name, made);
		ctx.waitTicks(60);
		look(name + "_c", views);
		View first = views.isEmpty() ? null : views.getFirst();
		if (first != null) {
			eye(first.from, first.to);
			ctx.waitTicks(20);
			long with = frame();
			act(l -> EnergyDomes.remove(l, at));
			ctx.waitTicks(20);
			McuMod.LOGGER.info("[check] {}: a frame takes {} us without the dome, {} with it", name, frame(), with);
		}
	}
}
