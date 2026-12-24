package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.phases.phase2.world.MirrorDimension;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.Heightmap;

/** Pictures of the six ruins where the world put them, and of one village in both worlds. No checks. */
final class LandscapeScenes {

	private final ClientGameTestContext ctx;
	private final TestSingleplayerContext sp;

	LandscapeScenes(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		this.ctx = ctx;
		this.sp = sp;
	}

	void play() {
		for (String c : List.of("gamemode spectator @a", "time set 4000", "gamerule advance_time false", "weather clear", "gamerule spawn_mobs false")) command(c);
		ctx.getInput().resizeWindow(1600, 900);
		ctx.runOnClient(mc -> mc.options.fov().set(60));
		if (!ctx.computeOnClient(mc -> mc.gui.hud.isHidden())) ctx.runOnClient(mc -> mc.gui.hud.toggle());

		for (String ruin : List.of("mjolnir_crater", "tesseract_shrine", "vibranium_meteorite", "sanctum", "morag_vault", "dark_monolith")) {
			BlockPos at = find(McuMod.id(ruin));
			boolean hidden = ruin.equals("sanctum") || ruin.equals("vibranium_meteorite"); // under the trees
			if (at != null) picture("minecraft:overworld", at, hidden ? 9 : 17, hidden ? 5 : 13, "ruin_" + ruin);
		}
		BlockPos village = find(Identifier.withDefaultNamespace("village_plains"));
		if (village == null) return;
		picture("minecraft:overworld", village, 34, 20, "mirror_1_real_world");
		// A tower of one's own, in the mirror only.
		String in = "execute in " + MirrorDimension.KEY.identifier() + " run ";
		command(in + "forceload add " + village.getX() + " " + village.getZ());
		ctx.waitTicks(60);
		int x = village.getX(), y = village.getY(), z = village.getZ() + 8;
		command(in + "fill " + (x - 4) + " " + (y - 1) + " " + (z - 4) + " " + (x + 4) + " " + (y + 12) + " " + (z + 4) + " minecraft:deepslate_bricks hollow");
		command(in + "fill " + (x - 5) + " " + (y + 12) + " " + (z - 5) + " " + (x + 5) + " " + (y + 12) + " " + (z + 5) + " minecraft:polished_deepslate");
		for (int floor = 2; floor <= 8; floor += 3) command(in + "fill " + (x - 2) + " " + (y + floor) + " " + (z + 4) + " " + (x + 2) + " " + (y + floor + 1) + " " + (z + 4) + " minecraft:sea_lantern");
		command(in + "fill " + (x - 1) + " " + (y + 13) + " " + (z - 1) + " " + (x + 1) + " " + (y + 14) + " " + (z + 1) + " minecraft:gold_block");
		picture(MirrorDimension.KEY.identifier().toString(), village, 34, 20, "mirror_2_base_in_the_mirror");
		picture("minecraft:overworld", village, 34, 20, "mirror_3_real_world_unchanged");
	}

	private BlockPos find(Identifier structure) {
		return sp.getServer().computeOnServer(s -> {
			var level = s.overworld();
			var holder = s.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, structure));
			var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), BlockPos.ZERO, 100, false);
			if (found == null) return null;
			BlockPos at = new BlockPos((found.getFirst().getX() & ~15) + 8, 0, (found.getFirst().getZ() & ~15) + 8);
			level.getChunk(at);
			return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
		});
	}

	private void picture(String dimension, BlockPos at, int back, int up, String name) {
		command("execute in " + dimension + " positioned " + (at.getX() + 0.5) + " " + (at.getY() + up) + " " + (at.getZ() + back) + " run tp @a ~ ~ ~ facing "
				+ (at.getX() + 0.5) + " " + (at.getY() + 1) + " " + (at.getZ() + 0.5));
		ctx.waitTicks(60);
		sp.getConnection().waitForChunksRender();
		ctx.waitTicks(20);
		ctx.takeScreenshot(name);
	}

	private void command(String command) {
		sp.getServer().runCommand(command);
	}
}
