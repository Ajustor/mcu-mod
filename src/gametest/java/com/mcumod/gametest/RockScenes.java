package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.world.Ground;
import com.mcumod.core.world.LaidStructure;
import com.mcumod.core.world.Place;
import com.mcumod.core.world.Sketch;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.world.MeteoriteLife;
import com.mcumod.phases.phase1.world.VibraniumMeteoriteFeature;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.world.AetherBlocks;
import com.mcumod.phases.phase2.world.AetherLightBlockEntity;
import com.mcumod.phases.phase2.world.DarkMonolithFeature;
import com.mcumod.phases.phase3.block.Phase3Blocks;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The meteorite of vibranium and the monolith of the Aether: what they look like where the world put them, and what lives there. */
final class RockScenes {

	private final ClientGameTestContext ctx;
	private final TestSingleplayerContext sp;
	private int failures;

	private RockScenes(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		this.ctx = ctx;
		this.sp = sp;
	}

	static void play(ClientGameTestContext ctx) {
		if ("rules".equals(Played.part(""))) {
			try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
				RockScenes scenes = new RockScenes(ctx, sp);
				scenes.rules();
				McuMod.LOGGER.info("[check] finished, {} failures", scenes.failures);
			}
			return;
		}
		try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed(McuShowcaseClientGameTest.seed(null))).create()) {
			new RockScenes(ctx, sp).look("films".equals(Played.part("")));
		}
	}

	// ------------------------------------------------------------------------------------------------ rules

	private <T> T on(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private void check(String what, boolean ok) {
		McuMod.LOGGER.info("[check] {} {}", ok ? "ok" : "FAIL", what);
		if (!ok) failures++;
	}

	/** Whether it came to that, however slow the computer is. */
	private boolean until(int limit, BooleanSupplier then) {
		for (int i = 0; i < limit; i++) {
			if (then.getAsBoolean()) return true;
			ctx.waitTicks(1);
		}
		return then.getAsBoolean();
	}

	private static List<BlockPos> all(ServerLevel level, BlockPos middle, Predicate<BlockState> what) {
		return BlockPos.betweenClosedStream(middle.offset(-32, -20, -32), middle.offset(32, 40, 32)).filter(pos -> what.test(level.getBlockState(pos))).map(BlockPos::immutable).toList();
	}

	private static List<Entity> drawn(ServerLevel level, BlockPos middle) {
		return level.getEntitiesOfClass(Entity.class, new AABB(middle).inflate(48), e -> e.entityTags().contains(MeteoriteLife.DRAWN));
	}

	private void lay(String name, BlockPos at) {
		command("tp @a " + at.getX() + " " + (at.getY() + 30) + " " + at.getZ());
		check("the land of " + name, until(1200, () -> on(level -> {
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (level.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z, ChunkStatus.FULL, false) == null) return false;
			return true;
		})));
		command("execute in minecraft:overworld run place feature mcu:" + name + " " + at.getX() + " " + at.getY() + " " + at.getZ());
	}

	private void rules() {
		for (String c : List.of("gamemode spectator @a", "gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "gamerule random_tick_speed 0")) command(c);
		meteorite(new BlockPos(0, -60, 0));
		// The one of the three that has something heavy in the air.
		BlockPos broken = on(level -> {
			Ground flat = new Ground(new int[Ground.SIDE * Ground.SIDE], Ground.Cover.GRASS);
			for (int x = 400; ; x++) if (DarkMonolithFeature.kind(new Sketch(flat, Place.seed(level.getSeed(), x, 0))).equals("broken")) return new BlockPos(x, -60, 0);
		});
		monolith(broken);
	}

	private void meteorite(BlockPos at) {
		lay("vibranium_meteorite", at);
		check("three beasts came for its light", until(100, () -> on(level -> drawn(level, at).size()) == 3));
		check("they are at home there, and stay", on(level -> drawn(level, at).stream().allMatch(e -> e instanceof Mob mob && mob.hasHome() && mob.isPersistenceRequired())));
		int ore = on(level -> all(level, at, state -> state.is(Phase1Blocks.VIBRANIUM_ORE)).size());
		check("as much ore as ever, " + ore, ore >= 4 && ore <= 6);
		int herbs = on(level -> all(level, at, state -> state.is(Phase3Blocks.HEART_SHAPED_HERB)).size());
		check("a few herbs beside it, " + herbs, herbs >= 2 && herbs <= 4);
		check("one chest, for whoever opens it first", on(level -> {
			List<BlockPos> chests = all(level, at, state -> state.is(Blocks.CHEST));
			return chests.size() == 1 && level.getBlockEntity(chests.getFirst()) instanceof ChestBlockEntity chest && chest.getLootTable() != null && chest.getLootTable().identifier().equals(McuMod.id("chests/miner_gallery"));
		}));
		check("the miner left something to read", on(level -> {
			List<BlockPos> desks = all(level, at, state -> state.is(Blocks.LECTERN));
			return desks.size() == 1 && level.getBlockEntity(desks.getFirst()) instanceof LecternBlockEntity desk && desk.getBook().get(DataComponents.WRITTEN_BOOK_CONTENT) != null
					&& desk.getBook().get(DataComponents.WRITTEN_BOOK_CONTENT).pages().size() == 5;
		}));
		check("and his cart", on(level -> level.getEntities(EntityTypes.MINECART, new AABB(at).inflate(40), e -> true).size()) == 1);
		check("nothing in it is ever worked out by the world", on(level -> all(level, at, state -> state.is(Phase1Blocks.VIOLET_VEIN)).stream().noneMatch(pos -> level.getBlockState(pos).hasBlockEntity() || level.getBlockState(pos).isRandomlyTicking())));
		BlockPos vein = on(level -> all(level, at, state -> state.is(Phase1Blocks.VIOLET_VEIN)).getFirst());
		command("tp @a " + (vein.getX() + 0.5) + " " + (vein.getY() + 1) + " " + (vein.getZ() + 0.5));
		int before = Phase1Blocks.VIOLET_VEIN.heard();
		check("one hears it from near", until(2400, () -> Phase1Blocks.VIOLET_VEIN.heard() > before));

		// Everybody leaves, and somebody comes back.
		command("tp @a 3000 100 3000");
		check("nobody near: that part of the world sleeps", until(2400, () -> on(level -> !level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(at)) && level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null)));
		int quiet = Phase1Blocks.VIOLET_VEIN.heard();
		command("tp @a 0 -30 0");
		check("the same beasts are there on coming back", until(2400, () -> on(level -> drawn(level, at).size()) >= 3));
		check("and no other one ever comes", on(level -> drawn(level, at).size()) == 3);
		check("not a sound for nobody", quiet == Phase1Blocks.VIOLET_VEIN.heard() || ctx.computeOnClient(mc -> mc.player.distanceToSqr(0, -50, 0) < 1600));
	}

	private static AetherLightBlockEntity heart(ServerLevel level, BlockPos at) {
		List<BlockPos> hearts = all(level, at, state -> state.is(AetherBlocks.LIGHT) && state.hasBlockEntity() && state.getValue(com.mcumod.phases.phase2.world.AetherLightBlock.HEART));
		return hearts.size() == 1 && level.getBlockEntity(hearts.getFirst()) instanceof AetherLightBlockEntity heart ? heart : null;
	}

	private void monolith(BlockPos at) {
		lay("dark_monolith", at);
		BlockPos heart = on(level -> heart(level, at) == null ? null : heart(level, at).getBlockPos());
		check("one light holds the stones", heart != null);
		if (heart == null) return;
		List<AetherLightBlockEntity.Stone> stones = on(level -> heart(level, at).stones());
		List<BlockPos> hung = on(level -> heart(level, at).hung().stream().map(heart::offset).toList());
		check("the top of the snapped half, " + hung.size() + " blocks", hung.size() > 20 && on(level -> hung.stream().noneMatch(pos -> level.getBlockState(pos).isAir())));
		check("a few stones, " + stones.stream().map(AetherLightBlockEntity.Stone::group).distinct().count(), stones.stream().map(AetherLightBlockEntity.Stone::group).distinct().count() >= 2);
		check("whoever comes sees the same ones", until(400, () -> ctx.computeOnClient(mc -> mc.level.getBlockEntity(heart) instanceof AetherLightBlockEntity light && light.stones().equals(stones))));
		check("they rise and sink without a jump", java.util.stream.IntStream.range(0, 2000).allMatch(t -> Math.abs(AetherLightBlockEntity.rise(t + 1, 0, 2) - AetherLightBlockEntity.rise(t, 0, 2)) < 0.05 && Math.abs(AetherLightBlockEntity.rise(t, 1, 2) - AetherLightBlockEntity.rise(t + 1, 0, 2)) < 1e-6));
		check("the world has nothing to work out for them", on(level -> level.getBlockState(heart).getTicker(level, AetherBlocks.LIGHT_ENTITY) == null && !level.getBlockState(heart).isRandomlyTicking()));
		BlockPos chest = on(level -> {
			List<BlockPos> chests = all(level, at, state -> state.is(Blocks.CHEST));
			return chests.size() == 1 ? chests.getFirst() : null;
		});
		check("one chest under it", chest != null);
		if (chest == null) return;
		check("with the Aether in it, once somebody opens it", on(level -> {
			ChestBlockEntity box = (ChestBlockEntity) level.getBlockEntity(chest);
			box.unpackLootTable(level.players().getFirst());
			return box.countItem(Phase2Items.REALITY_STONE);
		}) == 1);
		command("tp @a " + (chest.getX() + 0.5) + " " + (chest.getY() + 1) + " " + (chest.getZ() + 0.5));
		int whispers = AetherBlocks.LIGHT.heard(), beats = AetherBlocks.VEIN.heard();
		check("it whispers", until(2400, () -> AetherBlocks.LIGHT.heard() > whispers));
		check("and the stone beats", until(2400, () -> AetherBlocks.VEIN.heard() > beats));

		command("setblock " + heart.getX() + " " + heart.getY() + " " + heart.getZ() + " air destroy");
		AABB around = new AABB(heart).inflate(40);
		int falling = on(level -> level.getEntitiesOfClass(FallingBlockEntity.class, around, e -> true).size());
		check("without its light, every one of them comes down, and what was snapped with them: " + falling + " of " + stones.size() + " and " + hung.size(), falling == stones.size() + hung.size());
		check("nothing is left hanging", on(level -> hung.stream().allMatch(pos -> level.getBlockState(pos).isAir())));
		check("and lies on the ground", until(600, () -> on(level -> level.getEntitiesOfClass(FallingBlockEntity.class, around, e -> true).isEmpty())));
		check("where one finds them again", on(level -> hung.stream().filter(pos -> !level.getBlockState(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos).below()).is(Blocks.GRASS_BLOCK)).count()) > hung.size() / 2);
		check("nothing to pick up from it", on(level -> level.getEntitiesOfClass(ItemEntity.class, around, e -> true).isEmpty()));
	}

	// ------------------------------------------------------------------------------------------------ pictures

	/** One of them, found as /locate does. */
	private record Found(String name, BlockPos middle, String kind, String land, Sketch turned, int floor) {
		Vec3 at(double x, double y, double z) {
			// The sketch only turns whole blocks: a finer grid of them.
			BlockPos far = turned.turned((int) Math.round(x * 100), 0, (int) Math.round(z * 100));
			return new Vec3(middle.getX() + 0.5 + far.getX() / 100.0, middle.getY() + y, middle.getZ() + 0.5 + far.getZ() / 100.0);
		}
	}

	private Found find(String name, BlockPos from) {
		return sp.getServer().computeOnServer(s -> {
			var level = s.overworld();
			var holder = s.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, McuMod.id(name)));
			var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), from, 100, false);
			if (found == null) return null;
			BlockPos middle = LaidStructure.feet(found.getFirst());
			level.getChunk(middle);
			long seed = Place.seed(level.getSeed(), middle.getX(), middle.getZ());
			Ground flat = new Ground(new int[Ground.SIDE * Ground.SIDE], Ground.Cover.GRASS);
			Sketch sketch = new Sketch(flat, seed);
			boolean rock = name.equals("vibranium_meteorite");
			String kind = rock ? VibraniumMeteoriteFeature.kind(sketch) : DarkMonolithFeature.kind(sketch), land = level.getBiome(middle).unwrapKey().orElseThrow().identifier().getPath();
			McuMod.LOGGER.info("[check] place {} {} at {} in {}", name, kind, middle.toShortString(), land);
			return new Found(name, middle, kind, land, sketch, rock ? VibraniumMeteoriteFeature.floor(sketch) : 0);
		});
	}

	/** How long one takes to draw, and how many of the places where one could be are refused for their land. */
	private void costs(String name) {
		McuMod.LOGGER.info("[check] costs of {}: {}", name, sp.getServer().computeOnServer(s -> {
			var level = s.overworld();
			var source = level.getChunkSource();
			var holder = s.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, McuMod.id(name)));
			Place place = (Place) s.registryAccess().lookupOrThrow(Registries.FEATURE).getValue(McuMod.id(name));
			long[] took = new long[60];
			for (int i = 0; i < took.length; i++) {
				Sketch sketch = new Sketch(new Ground(new int[Ground.SIDE * Ground.SIDE], Ground.Cover.GRASS), i);
				long began = System.nanoTime();
				place.draw(sketch);
				took[i] = System.nanoTime() - began;
			}
			long[] warm = java.util.Arrays.stream(took).skip(20).sorted().toArray();
			var placement = (RandomSpreadStructurePlacement) source.getGeneratorState().getPlacementsForStructure(holder).getFirst();
			int possible = 0, refused = 0;
			StringBuilder why = new StringBuilder();
			for (int i = -14; i <= 14; i++) for (int j = -14; j <= 14; j++) {
				var chunk = placement.getPotentialStructureChunk(level.getSeed(), i * placement.spacing(), j * placement.spacing());
				int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ(), y = source.getGenerator().getFirstFreeHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, source.randomState());
				if (!holder.value().biomes().contains(level.getUncachedNoiseBiome(x >> 2, y >> 2, z >> 2))) continue;
				possible++;
				if (!holder.value().generate(holder, level.dimension(), s.registryAccess(), source.getGenerator(), source.getGenerator().getBiomeSource(), source.randomState().createClimateSampler(net.minecraft.world.level.levelgen.densityfunction.SamplerContext.EMPTY_UNCACHED), source.randomState(), s.getStructureTemplateManager(), level.getSeed(), chunk, 0, level, biome -> true).isValid()) refused++;
				Ground land = Ground.measure((dx, dz) -> source.getGenerator().getFirstFreeHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, level, source.randomState()), Ground.Cover.GRASS);
				int wet = 99;
				for (int dx = -28; dx <= 28; dx += 7) for (int dz = -28; dz <= 28; dz += 7) {
					if (source.getGenerator().getFirstFreeHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, level, source.randomState()) != source.getGenerator().getFirstFreeHeight(x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG, level, source.randomState())) wet = Math.min(wet, Math.max(Math.abs(dx), Math.abs(dz)));
				}
				why.append(' ').append(wet).append('/').append(land.spread(12)).append('/').append(land.spread(20)).append('/').append(land.spread(26));
			}
			return "drawn in " + took[0] / 1_000_000 + " ms the first time, then " + warm[warm.length / 2] / 1000 / 1000.0 + " ms; " + refused + " refused of " + possible + "; for each, water at, spread within 12, 20, 26:" + why;
		}));
	}

	private void look(boolean filmsOnly) {
		for (String c : List.of("gamemode spectator @a", "time set 4000", "gamerule advance_time false", "gamerule advance_weather false", "weather clear", "gamerule spawn_mobs false")) command(c);
		ctx.getInput().resizeWindow(1600, 900);
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(9);
			mc.gui.toastManager().clear();
		});
		if (!ctx.computeOnClient(mc -> mc.gui.hud.isHidden())) ctx.runOnClient(mc -> mc.gui.hud.toggle());
		if ("costs".equals(Played.part(""))) {
			for (String name : List.of("mjolnir_crater", "tesseract_shrine", "vibranium_meteorite", "dark_monolith", "hydra_base")) costs(name);
			return;
		}
		for (String name : List.of("vibranium_meteorite", "dark_monolith")) {
			Set<String> kinds = new HashSet<>(), lands = new HashSet<>();
			boolean filmed = false;
			for (int i = 0; i < 24 && (kinds.size() < 3 || lands.size() < 3); i++) {
				double angle = i * 2.4, away = 900 + i * 600;
				Found found = find(name, BlockPos.containing(Math.cos(angle) * away, 0, Math.sin(angle) * away));
				// Each kind, then each land.
				// In bamboo one sees nothing but bamboo.
				if (found == null || found.land.equals("bamboo_jungle") || !(kinds.add(found.kind) | lands.add(found.land))) continue;
				boolean rock = name.equals("vibranium_meteorite");
				if (!filmsOnly) {
					if (rock) meteorite(found);
					else monolith(found);
				}
				if (filmsOnly || System.getenv("MCU_GIF") != null) {
					if (!filmed) films(found, rock);
					filmed = true;
				}
				if (filmsOnly) break;
			}
		}
	}

	private static String name(String place, Found f) {
		return place + "_" + f.kind.toLowerCase(Locale.ROOT) + "_" + f.land + "_";
	}

	private void meteorite(Found f) {
		String id = name("meteorite", f);
		int y = f.floor;
		day();
		shot(f, id + "1_loin", 50, -34, 24, -32, 2, 1, 2);
		shot(f, id + "2_face", 65, 0, 6, -17, 3.5, 0, 3);
		shot(f, id + "3_cote", 65, -15, 6, 5, 3, 2, 3);
		shot(f, id + "4_fente", 80, 3.5, y + 6.8, -3.5, 3.5, y + 1.5, 8);
		shot(f, id + "5_coeur", 85, 3.8, y + 2.2, 3.6, 3.5, y + 1.3, 9);
		shot(f, id + "6_galerie", 80, 16.4, y + 1.9, 6, 8, y + 1, 6.6);
		shot(f, id + "7_camp", 85, 10, y + 2.1, 7.4, 13, y + 0.6, 11);
		shot(f, id + "8_entree", 70, 21, 6, -19, 17.5, -1, -4);
		night();
		shot(f, id + "9_nuit", 60, -26, 15, -24, 3, 1, 3);
		shot(f, id + "9b_nuit", 75, -8, 4, -7, 3, 2, 3);
	}

	private void monolith(Found f) {
		String id = name("monolithe", f);
		day();
		shot(f, id + "1_loin", 55, 4, 14, -36, 2, 8, 0);
		shot(f, id + "2_cote", 55, 30, 11, 18, 2, 8, 0);
		shot(f, id + "3_entree", 75, -10, 3.4, -13, -5.5, 0.4, -4);
		shot(f, id + "4_escalier", 80, -6, 0.5, -4.4, -6, -9.5, 7);
		shot(f, id + "5_salle", 85, 2, -11.2, 8.4, 2, -9.6, 0);
		shot(f, id + "6_autel", 80, 4.6, -10.8, 3.4, 1.6, -11.4, 0);
		shot(f, id + "7_pied", 85, 2, 1.8, -8, 2, 8.5, 0);
		night();
		shot(f, id + "8_nuit", 60, -20, 9, -27, 2, 7, 0);
		shot(f, id + "9_nuit", 75, 9, 4, -12, 2, 7, 0);
	}

	/** What moves, at its own pace: MCU_GIF=1. */
	private void films(Found f, boolean rock) {
		night();
		if (rock) {
			film(f, "meteorite-respire", 200, 70, -8, 4, -7, 3, 2, 3);
			film(f, "meteorite-coeur", 200, 85, 3.8, f.floor + 2.2, 3.6, 3.5, f.floor + 1.3, 9);
			return;
		}
		film(f, "monolithe-salle", 120, 85, 2, -11.2, 8.4, 2, -9.6, 0);
		day();
		film(f, "monolithe-pierres", 280, 65, 5, 7, -22, 2, 9, 0);
		aim(f, 65, 5, 7, -22, 2, 9, 0);
		BlockPos heart = on(level -> heart(level, f.middle) == null ? null : heart(level, f.middle).getBlockPos());
		if (heart == null) return;
		Film fall = Film.start(ctx, "monolithe-chute");
		fall.roll(20);
		command("setblock " + heart.getX() + " " + heart.getY() + " " + heart.getZ() + " air destroy");
		fall.roll(50).stop();
	}

	private void film(Found f, String name, int ticks, int fov, double x, double y, double z, double tx, double ty, double tz) {
		aim(f, fov, x, y, z, tx, ty, tz);
		Film.start(ctx, name).roll(ticks).stop();
	}

	private void day() {
		command("time set 3500");
	}

	private void night() {
		command("time set 16500");
	}

	private void shot(Found f, String name, int fov, double x, double y, double z, double tx, double ty, double tz) {
		aim(f, fov, x, y, z, tx, ty, tz);
		ctx.takeScreenshot(name);
	}

	private void aim(Found f, int fov, double x, double y, double z, double tx, double ty, double tz) {
		Vec3 to = f.at(tx, ty, tz), wanted = f.at(x, y, z);
		// Outside, not in a hill that happens to be there.
		Vec3 from = y < 1.5 ? wanted : new Vec3(wanted.x, Math.max(wanted.y, on(level -> level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(wanted.x), (int) Math.floor(wanted.z))) + 1.7), wanted.z);
		command("execute in minecraft:overworld run tp @a " + from.x + " " + (from.y - 1.62) + " " + from.z + " facing " + to.x + " " + to.y + " " + to.z);
		ctx.runOnClient(mc -> mc.options.fov().set(fov));
		ctx.waitTicks(30);
		// Not the corners of the square: they are never sent.
		ctx.waitFor(mc -> {
			int cx = mc.player.chunkPosition().x(), cz = mc.player.chunkPosition().z();
			for (int i = -6; i <= 6; i++) for (int j = -6; j <= 6; j++) if (i * i + j * j < 40 && mc.level.getChunk(cx + i, cz + j, ChunkStatus.FULL, false) == null) return false;
			return true;
		}, 6000);
		sp.getConnection().waitForChunksRender(false, 2400);
		ctx.runOnClient(mc -> {
			mc.gui.toastManager().clear();
			mc.gui.hud.getChat().clearMessages(true);
		});
		ctx.waitTicks(10);
	}

	private void command(String command) {
		sp.getServer().runCommand(command);
	}
}
