package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.world.Ground;
import com.mcumod.core.world.LaidStructure;
import com.mcumod.core.world.Place;
import com.mcumod.core.world.Sketch;
import com.mcumod.core.world.Stamp;
import com.mcumod.phases.phase1.block.MjolnirRockBlock;
import com.mcumod.phases.phase1.block.WorldTreeBlock;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.phase1.world.MjolnirCraterFeature;
import com.mcumod.phases.phase1.world.TesseractShrineFeature;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The crater of Mjolnir, the church of Tønsberg, Kamar-Taj and the temple of Morag where the world put them. Parts, any of them joined by a
 * dash, all but the last without any: mjolnir_crater, tesseract_shrine, sanctum, morag_vault, clipped, films.
 */
final class FirstPlacesScenes {

	private final ClientGameTestContext ctx;
	private final TestSingleplayerContext sp;

	private FirstPlacesScenes(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		this.ctx = ctx;
		this.sp = sp;
	}

	static void play(ClientGameTestContext ctx) {
		if (Played.part("").startsWith("rules_")) {
			PlaceRulesScenes.play(ctx, Played.part("").substring("rules_".length()));
			return;
		}
		try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed(McuShowcaseClientGameTest.seed(null))).create()) {
			new FirstPlacesScenes(ctx, sp).pictures();
		}
	}

	/** One of them, found as /locate does. */
	record Found(String name, BlockPos middle, String kind, Ground.Cover cover, Sketch turned) {
		Vec3 at(double x, double y, double z) {
			// The sketch only turns whole blocks: a finer grid of them.
			BlockPos far = turned.turned((int) Math.round(x * 100), 0, (int) Math.round(z * 100));
			return new Vec3(middle.getX() + 0.5 + far.getX() / 100.0, middle.getY() + y, middle.getZ() + 0.5 + far.getZ() / 100.0);
		}
	}

	static Found find(TestSingleplayerContext sp, String name, BlockPos from) {
		return sp.getServer().computeOnServer(s -> {
			var level = s.overworld();
			var holder = s.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, McuMod.id(name)));
			if (name.equals("morag_vault")) return byHand(level, from);
			long began = System.nanoTime();
			var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), from, 100, false);
			long searched = System.nanoTime();
			if (found == null) return null;
			BlockPos middle = LaidStructure.feet(found.getFirst());
			Sketch sketch = new Sketch(new Ground(new int[Ground.SIDE * Ground.SIDE], Ground.Cover.GRASS), Place.seed(level.getSeed(), middle.getX(), middle.getZ()));
			Ground.Cover cover = Place.cover(level.getBiome(middle));
			String kind = switch (name) {
				case "mjolnir_crater" -> MjolnirCraterFeature.kind(sketch);
				case "tesseract_shrine" -> TesseractShrineFeature.kind(sketch);
				case "sanctum" -> com.mcumod.phases.phase2.world.SanctumFeature.kind(sketch);
				default -> "";
			};
			McuMod.LOGGER.info("[check] place {} {} at {} in {} ({}), found in {} ms", name, kind, middle.toShortString(), level.getBiome(middle).getRegisteredName(), cover, (searched - began) / 1_000_000);
			return new Found(name, middle, kind, cover, sketch);
		});
	}

	/** The temple of Morag is on no land of Earth: it is put there, as a command does. */
	private static Found byHand(net.minecraft.server.level.ServerLevel level, BlockPos at) {
		Place place = (Place) level.registryAccess().lookupOrThrow(Registries.FEATURE).getValue(McuMod.id("morag_vault"));
		place.place(level, level.getChunkSource().getGenerator(), level.getRandom(), at);
		// The lowest of the light is at the feet of whoever stands in the hall.
		int feet = BlockPos.betweenClosedStream(at.getX() - 14, level.getMinY(), at.getZ() - 14, at.getX() + 14, level.getMaxY(), at.getZ() + 14)
				.filter(pos -> level.getBlockState(pos).is(com.mcumod.phases.phase2.morag.MoragBlocks.FIELD)).mapToInt(BlockPos::getY).min().orElseThrow();
		BlockPos middle = new BlockPos(at.getX(), feet, at.getZ());
		Sketch sketch = new Sketch(new Ground(new int[Ground.SIDE * Ground.SIDE], Ground.Cover.GRASS), Place.seed(level.getSeed(), at.getX(), at.getZ()));
		McuMod.LOGGER.info("[check] place morag_vault by hand at {}", middle.toShortString());
		return new Found("morag_vault", middle, com.mcumod.phases.phase2.world.MoragVaultFeature.kind(sketch), Place.cover(level.getBiome(middle)), sketch);
	}

	private void pictures() {
		for (String c : List.of("gamemode spectator @a", "time set 4000", "gamerule advance_time false", "gamerule advance_weather false", "weather clear", "gamerule spawn_mobs false")) command(c);
		ctx.getInput().resizeWindow(1600, 900);
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(9);
			mc.gui.toastManager().clear();
		});
		if (!ctx.computeOnClient(mc -> mc.gui.hud.isHidden())) ctx.runOnClient(mc -> mc.gui.hud.toggle());
		List<String> parts = Played.part("").isEmpty() ? List.of("mjolnir_crater", "tesseract_shrine", "sanctum", "morag_vault", "clipped") : List.of(Played.part("").split("-"));
		if (parts.contains("clipped")) clipped();
		if (parts.contains("films")) films();
		for (String name : List.of("mjolnir_crater", "tesseract_shrine", "sanctum", "morag_vault")) {
			if (!parts.contains(name)) continue;
			Set<String> seen = new HashSet<>();
			for (int i = 0; i < 14 && seen.size() < 4; i++) {
				double angle = i * 2.4, away = 900 + i * 700;
				Found found = find(sp, name, BlockPos.containing(Math.cos(angle) * away, 0, Math.sin(angle) * away));
				if (found == null || !seen.add(found.kind + found.cover)) continue;
				switch (name) {
					case "mjolnir_crater" -> crater(found);
					case "tesseract_shrine" -> chapel(found);
					case "sanctum" -> monastery(found);
					default -> vault(found);
				}
			}
		}
	}

	/** The first of that kind. */
	private Found first(String name, String kind) {
		for (int i = 0; i < 80; i++) {
			Found found = find(sp, name, BlockPos.containing(Math.cos(i * 2.4) * i * 500, 0, Math.sin(i * 2.4) * i * 500));
			if (found != null && found.kind.equals(kind)) return found;
		}
		throw new AssertionError("no " + kind + " " + name);
	}

	/** What is left of them where a world begun with an older version still announces one: only the chunks around are at hand. */
	private void clipped() {
		for (String name : List.of("mjolnir_crater", "tesseract_shrine")) {
			// Dry land it would have been given, next to a whole one.
			Found near = first(name, name.equals("mjolnir_crater") ? "camp" : "kept");
			BlockPos at = sp.getServer().computeOnServer(s -> {
				var level = s.overworld();
				var generator = level.getChunkSource().getGenerator();
				Place place = (Place) s.registryAccess().lookupOrThrow(Registries.FEATURE).getValue(McuMod.id(name));
				for (int i = 0; i < 400; i++) {
					BlockPos there = near.middle.offset((int) (Math.cos(i * 2.4) * (90 + i * 4)), 0, (int) (Math.sin(i * 2.4) * (90 + i * 4)));
					Ground.Heights heights = (dx, dz) -> generator.getFirstFreeHeight(there.getX() + dx, there.getZ() + dz, Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState());
					int base = heights.at(0, 0);
					Ground ground = Ground.measure((dx, dz) -> heights.at(dx, dz) - base, Ground.Cover.GRASS);
					boolean dry = true;
					for (int dx = -Ground.REACH; dx <= Ground.REACH; dx += 8) for (int dz = -Ground.REACH; dz <= Ground.REACH; dz += 8) dry &= heights.at(dx, dz) > level.getSeaLevel();
					if (dry && place.suits(ground)) return there;
				}
				throw new AssertionError("no land for a clipped " + name);
			});
			command("tp @a " + at.getX() + " " + (at.getY() + 40) + " " + at.getZ());
			ctx.waitFor(mc -> mc.level.getChunk(at.getX() >> 4, at.getZ() >> 4, ChunkStatus.FULL, false) != null, 6000);
			Found cut = sp.getServer().computeOnServer(s -> {
				var level = s.overworld();
				Ground.Cover cover = Place.cover(level.getBiome(at));
				int base = Ground.measure((dx, dz) -> Stamp.natural(level, at.getX() + dx, at.getZ() + dz) + 1, cover).level(12);
				Sketch sketch = new Sketch(Ground.measure((dx, dz) -> Stamp.natural(level, at.getX() + dx, at.getZ() + dz) + 1 - base, cover), Place.seed(level.getSeed(), at.getX(), at.getZ()));
				sketch.within(23);
				((Place) s.registryAccess().lookupOrThrow(Registries.FEATURE).getValue(McuMod.id(name))).draw(sketch);
				BlockPos middle = at.atY(base);
				Stamp.put(sketch, level, middle, new BoundingBox(at.getX() - 23, level.getMinY(), at.getZ() - 23, at.getX() + 23, level.getMaxY(), at.getZ() + 23));
				return new Found(name, middle, "clipped", cover, sketch);
			});
			day();
			String id = (name.equals("mjolnir_crater") ? "cratere" : "chapelle") + "_ancien_monde_";
			shot(cut, id + "1", 60, -40, 30, 44, 0, 0, 0);
			shot(cut, id + "2", 60, 34, 16, -34, 0, 2, 0);
		}
	}

	/** What moves, by day and at night. */
	private void films() {
		// Nobody trains, and no storm gathers, for a spectator.
		command("gamemode creative @a");
		sp.getServer().runOnServer(s -> {
			var player = s.getPlayerList().getPlayers().getFirst();
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
		});
		Found taj = first("sanctum", "monastery");
		day();
		aim(taj, 65, 0, 4, 13, 0, 2, -4);
		// From the moment one of them begins.
		for (int i = 0; i < 1200 && !sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase2Entities.APPRENTICE, a -> a.action() == Trooper.SWAY).size() > 0); i++) ctx.waitTicks(1);
		Film.start(ctx, "kamar_taj_entrainement").roll(200).stop();
		aim(taj, 70, 13, 11, 17, 0, 6, -10);
		command("time set 12800");
		Film.start(ctx, "kamar_taj_soir").roll(160).stop();

		Found morag = first("morag_vault", "temple");
		day();
		aim(morag, 75, 0, 10, 25, 0, 6, -4);
		Film.start(ctx, "morag_cascades").roll(80).stop();
		night();
		ctx.waitTicks(40);
		Film.start(ctx, "morag_nuit").roll(80).stop();
		aim(morag, 80, 0, 3, -2.5, 0, 2, -14);
		Vec3 stone = morag.at(7, 0, -6);
		Film film = Film.start(ctx, "morag_lumiere").roll(20);
		command("summon minecraft:armor_stand " + stone.x + " " + stone.y + " " + stone.z + " {Tags:[\"weight\"]}");
		film.roll(50);
		command("kill @e[tag=weight]");
		film.roll(170).stop();

		Found church = first("tesseract_shrine", "kept");
		day();
		aim(church, 75, 0.4, -4.2, -3.4, 0, -4.4, -9);
		film = Film.start(ctx, "chapelle_mur").roll(10);
		touch(church);
		film.roll(70);
		touch(church);
		film.roll(70).stop();
		aim(church, 85, -2.5, 4.5, -4, -2, 2.5, 8);
		command("time set 12950");
		Film.start(ctx, "chapelle_soir").roll(240).stop();

		Found crater = first("mjolnir_crater", "camp");
		night();
		aim(crater, 75, 22, 14, -28, 0, 5, 0);
		// From the first bolt on, and with another one whenever it was the last.
		for (int i = 0; i < 6000 && !strikes(crater); i++) ctx.waitTicks(1);
		film = Film.start(ctx, "cratere_orage");
		for (int i = 0; i < 160; i++) {
			strikes(crater);
			film.roll(1);
		}
		film.stop();
		command("gamemode spectator @a");
	}

	/** Keeps the storm going. @return whether a bolt falls */
	private boolean strikes(Found crater) {
		return sp.getServer().computeOnServer(s -> {
			var level = s.overworld();
			for (BlockPos pos : BlockPos.betweenClosed(crater.middle.offset(-6, -14, -6), crater.middle.offset(6, 2, 6)))
				if (level.getBlockState(pos).getBlock() instanceof MjolnirRockBlock rock) rock.storm(level, pos.immutable());
			return !level.getEntities(EntityTypes.LIGHTNING_BOLT, bolt -> true).isEmpty();
		});
	}

	private void touch(Found church) {
		sp.getServer().runOnServer(s -> {
			for (BlockPos pos : BlockPos.betweenClosed(church.middle.offset(-14, -8, -14), church.middle.offset(14, 2, 14))) {
				var state = s.overworld().getBlockState(pos);
				if (!(state.getBlock() instanceof WorldTreeBlock) || state.getValue(WorldTreeBlock.PART) != WorldTreeBlock.EYE) continue;
				state.useWithoutItem(s.overworld(), s.getPlayerList().getPlayers().getFirst(), new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos.immutable(), false));
				return;
			}
		});
	}

	private void monastery(Found f) {
		String id = "kamar_taj_" + f.kind + "_" + f.cover.name().toLowerCase(java.util.Locale.ROOT) + "_";
		day();
		shot(f, id + "1_loin", 55, 46, 32, 46, 0, 8, -6);
		shot(f, id + "2_ouest", 55, -44, 24, 30, 0, 8, -8);
		shot(f, id + "3_porte", 75, 0, 3.4, 30, 0, 9, -10);
		shot(f, id + "4_cour", 80, 0, 3.4, 13, 0, 8, -20);
		shot(f, id + "5_jardin", 75, -16, 5, 12, -24, 1, -2);
		shot(f, id + "6_salle", 85, 0, 7, -13.2, 0, 6, -26);
		shot(f, id + "7_bibliotheque", 90, -5, 15, -25, 3, 12, -16);
		shot(f, id + "8_oculus", 90, 3, 21.5, -22.5, -1, 20, -17);
		shot(f, id + "9_reliques", 90, -3, 1, -20.8, -7, -1, -27);
		night();
		shot(f, id + "a_nuit", 60, -30, 22, 40, 0, 8, -6);
		shot(f, id + "b_nuit_cour", 80, 6, 4, 14, -2, 8, -20);
	}

	private void vault(Found f) {
		String id = "morag_" + f.kind + "_" + f.cover.name().toLowerCase(java.util.Locale.ROOT) + "_";
		day();
		shot(f, id + "1_loin", 55, 30, 26, 48, 0, 4, -6);
		shot(f, id + "2_ouest", 55, -30, 26, 48, 0, 4, -6);
		shot(f, id + "3_chaussee", 70, 3, 4, 26, 0, 4, -4);
		shot(f, id + "4_salle", 75, 0, 3, -4, 0, 3, -20);
		shot(f, id + "5_choeur", 85, 3.2, 10.4, -3.4, -0.6, 8.8, -9);
		shot(f, id + "6_pierre", 85, 8.6, 2.6, -4.5, 5.6, 0.6, -7.2);
		shot(f, id + "7_orbe", 80, 0, 3, -13, 0, 1, -18);
		night();
		shot(f, id + "8_nuit", 60, 22, 14, 34, 0, 5, -4);
	}

	private void crater(Found f) {
		String id = "cratere_" + f.kind + "_" + f.cover.name().toLowerCase(java.util.Locale.ROOT) + "_";
		day();
		shot(f, id + "1_loin", 60, -40, 34, 46, 0, 0, 0);
		shot(f, id + "2_nord", 60, 28, 22, -36, 0, -1, 0);
		shot(f, id + "3_porte", 70, 3, 4.5, 35, 0, 3, 0);
		shot(f, id + "4_tunnel", 75, 0.5, 4, 18.5, 0, 3.4, 0);
		shot(f, id + "5_marteau", 80, 0.3, 4.6, 1.6, 0, -7, -0.2);
		shot(f, id + "6_fond", 75, 6.5, -1.2, 3.4, 0, -5.2, 0);
		shot(f, id + "6b_rocher", 70, 1.9, -4.3, -4.6, 0, -6, 0);
		shot(f, id + "7_tente", 80, 18, 2, 14.8, 18, 1, 21);
		shot(f, id + "8_poste", 80, -18, 2, 15, -21, 0.6, 21);
		night();
		shot(f, id + "9_nuit", 60, -40, 30, 40, 0, 0, 0);
		shot(f, id + "9b_nuit", 70, 14, 9, -18, 0, -2, 0);
	}

	private void chapel(Found f) {
		String id = "chapelle_" + f.kind + "_" + f.cover.name().toLowerCase(java.util.Locale.ROOT) + "_";
		day();
		shot(f, id + "1_loin", 50, -34, 25, 38, -2, 6, 2);
		shot(f, id + "2_est", 55, 36, 16, 28, 0, 7, 0);
		shot(f, id + "3_chemin", 75, 0.8, 4, 25, 0, 8, 0);
		shot(f, id + "4_tombes", 75, -15, 4.5, 12, -4, 5, -2);
		shot(f, id + "5_nef", 80, 0.5, 3.4, 7.5, 0, 4.2, -10);
		shot(f, id + "6_tribune", 80, 0, 7.8, 6.6, 0, 4, -8);
		shot(f, id + "7_choeur", 80, -2, 4, -4.6, 1, 2.4, -9);
		shot(f, id + "8_escalier", 80, -4.5, 3.4, 7, -4.5, -2, 1);
		shot(f, id + "9_crypte", 80, 0.6, -4.2, -1.3, 0, -4.4, -8);
		shot(f, id + "a_sacristie", 85, 8.3, 4, -5.8, 5.6, 2.6, -9);
		night();
		shot(f, id + "b_nuit", 65, -15, 12, 24, 0, 6, 2);
		shot(f, id + "c_nuit_nef", 80, 0.5, 3.4, 7.5, 0, 3.6, -10);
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
		Vec3 from = f.at(x, y, z), to = f.at(tx, ty, tz);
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
