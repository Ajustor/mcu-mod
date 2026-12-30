package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Place;
import com.mcumod.core.world.Sketch;
import com.mcumod.phases.phase1.world.MjolnirCraterFeature;
import com.mcumod.phases.phase1.world.TesseractShrineFeature;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;

/** The crater of Mjolnir and the church of Tønsberg where the world put them. */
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
			long began = System.nanoTime();
			var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), from, 100, false);
			long searched = System.nanoTime();
			if (found == null) return null;
			int cx = found.getFirst().getX() >> 4, cz = found.getFirst().getZ() >> 4;
			StructureStart start = level.getChunk(cx, cz, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS).getStartForStructure(holder.value());
			if (start == null || !start.isValid()) return null;
			BlockPos middle = start.getBoundingBox().getCenter();
			middle = new BlockPos(middle.getX(), start.getBoundingBox().minY() + 24, middle.getZ());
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

	private void pictures() {
		for (String c : List.of("gamemode spectator @a", "time set 4000", "gamerule advance_time false", "gamerule advance_weather false", "weather clear", "gamerule spawn_mobs false")) command(c);
		ctx.getInput().resizeWindow(1600, 900);
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(9);
			mc.gui.toastManager().clear();
		});
		if (!ctx.computeOnClient(mc -> mc.gui.hud.isHidden())) ctx.runOnClient(mc -> mc.gui.hud.toggle());
		String part = Played.part("");
		for (String name : List.of("mjolnir_crater", "tesseract_shrine")) {
			if (!part.isEmpty() && !name.contains(part)) continue;
			Set<String> seen = new HashSet<>();
			for (int i = 0; i < 14 && seen.size() < 4; i++) {
				double angle = i * 2.4, away = 900 + i * 700;
				Found found = find(sp, name, BlockPos.containing(Math.cos(angle) * away, 0, Math.sin(angle) * away));
				if (found == null || !seen.add(found.kind + found.cover)) continue;
				if (name.equals("mjolnir_crater")) crater(found);
				else chapel(found);
			}
		}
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
		ctx.takeScreenshot(name);
	}

	private void command(String command) {
		sp.getServer().runCommand(command);
	}
}
