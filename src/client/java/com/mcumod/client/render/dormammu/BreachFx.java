package com.mcumod.client.render.dormammu;

import com.mcumod.client.render.RuneDisc;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.phases.dormammu.BreachRules;
import com.mcumod.phases.dormammu.BreachView;
import com.mcumod.phases.dormammu.DormammuModule;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A breach as one sees it: ink in the sky above the place, and veins that run over the ground and the walls from each anchor. Drawn, never built. */
final class BreachFx {

	private static final int DEEP = 30, MOST = 900;
	private static final double SEEN = 72, ABOVE = 46;

	/** One face of one block, and the sides of it the vein runs on to. */
	private static final class Cell {
		final BlockPos at;
		final Direction face;
		final int depth;
		int sides;

		Cell(BlockPos at, Direction face, int depth) {
			this.at = at;
			this.face = face;
			this.depth = depth;
		}
	}

	private static final class Vein {
		List<Cell> cells = List.of();
		float grown, before;
	}

	private static final Map<BlockPos, Vein> VEINS = new HashMap<>();
	private static ClientLevel of;

	private BreachFx() {
	}

	static void register() {
		ClientTickEvents.END_LEVEL_TICK.register(BreachFx::tick);
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null || LivePortals.isDrawing()) return;
			BreachView view = mc.level.getAttached(DormammuModule.BREACH_VIEW);
			if (view == null && VEINS.isEmpty()) return;
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			Vec3 camera = context.levelState().cameraRenderState.pos;
			PoseStack pose = context.poseStack();
			SubmitNodeCollector out = context.submitNodeCollector();
			if (view != null) stain(view, mc.level.getGameTime() + (double) partial, camera, pose, out);
			for (Vein vein : VEINS.values()) veins(mc.level, vein, Mth.lerp(partial, vein.before, vein.grown), camera, pose, out);
		});
	}

	// ------------------------------------------------------------------------------------------------ the sky

	private static void stain(BreachView view, double now, Vec3 camera, PoseStack pose, SubmitNodeCollector out) {
		float stain = view.stain(now);
		if (stain <= 0.01f) return;
		Vec3 heart = Vec3.atCenterOf(view.at()).add(0, ABOVE, 0).subtract(camera);
		if (Math.hypot(heart.x, heart.z) > 190) return;
		// Three sheets of it, each turning its own way.
		for (int i = 0; i < 3; i++) RuneDisc.submit(out, pose, Paint.STAIN, heart.add(0, i * 5, 0), new Vec3(0, -1, 0), (30 + i * 13) * (0.35 + 0.65 * stain), (now % 100000) * (0.0011 + 0.0006 * i) * (i % 2 == 0 ? 1 : -1) + i, RuneDisc.argb(0xFFFFFF, stain * (0.95f - 0.18f * i)));
		// A thread of light to each anchor.
		if (view.stage() != BreachRules.Stage.OPEN) return;
		for (BlockPos anchor : view.anchors()) {
			Vec3 foot = Vec3.atBottomCenterOf(anchor).subtract(camera);
			Vec3 aside = new Vec3(-foot.z, 0, foot.x).normalize();
			Paint.upright(out, pose, Paint.PLAIN, foot.add(0, 2.4, 0), aside, 0.09, ABOVE, RuneDisc.argb(Paint.COLD, 0.45f + 0.15f * Mth.sin((float) (now % 1000) * 0.2f)));
		}
	}

	// ------------------------------------------------------------------------------------------------ the veins

	private static void tick(ClientLevel level) {
		if (of != level) VEINS.clear();
		of = level;
		BreachView view = level.getAttached(DormammuModule.BREACH_VIEW);
		float spread = view == null ? 0 : view.spread(level.getGameTime());
		if (view != null) for (BlockPos anchor : view.anchors()) VEINS.computeIfAbsent(anchor, at -> new Vein());
		VEINS.entrySet().removeIf(entry -> {
			Vein vein = entry.getValue();
			boolean open = view != null && view.anchors().contains(entry.getKey());
			vein.before = vein.grown;
			vein.grown += Mth.clamp((open ? spread : 0) - vein.grown, -0.02f, 0.02f);
			// Now and then again: somebody may have built or dug there.
			if (vein.cells.isEmpty() || level.getGameTime() % 100 == 0) vein.cells = grow(level, entry.getKey());
			return !open && vein.grown <= 0.001f;
		});
	}

	/** The four ways on a face: up or north first, then clockwise, as on the picture. */
	private static Direction[] ways(Direction face) {
		if (face.getAxis() == Direction.Axis.Y) return new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
		return new Direction[]{Direction.UP, face.getCounterClockWise(), Direction.DOWN, face.getClockWise()};
	}

	private static boolean isFace(ClientLevel level, BlockPos at, Direction face) {
		return level.getBlockState(at).isFaceSturdy(level, at, face) && !level.getBlockState(at.relative(face)).isFaceSturdy(level, at.relative(face), face.getOpposite())
				&& level.getFluidState(at.relative(face)).isEmpty();
	}

	/** Always the same from the same place: a tree over whatever faces the air, round corners too. */
	private static List<Cell> grow(ClientLevel level, BlockPos anchor) {
		Map<Long, List<Direction>> taken = new HashMap<>();
		List<Cell> all = new ArrayList<>();
		Deque<Cell> next = new ArrayDeque<>();
		BlockPos ground = anchor.below();
		if (!isFace(level, ground, Direction.UP)) return all;
		Cell first = new Cell(ground, Direction.UP, 0);
		next.add(first);
		all.add(first);
		taken.computeIfAbsent(ground.asLong(), k -> new ArrayList<>()).add(Direction.UP);
		while (!next.isEmpty() && all.size() < MOST) {
			Cell cell = next.poll();
			if (cell.depth >= DEEP) continue;
			Direction[] ways = ways(cell.face);
			int from = Math.floorMod(mix(cell), 4), branches = cell.depth < 2 ? 4 : mix(cell) % 3 == 0 ? 2 : 1;
			for (int i = 0; i < 4 && branches > 0; i++) {
				Direction way = ways[(from + i) % 4];
				if ((cell.sides >> (from + i) % 4 & 1) != 0) continue;
				BlockPos on;
				Direction face, back;
				if (isFace(level, cell.at.relative(way).relative(cell.face), way.getOpposite())) {
					on = cell.at.relative(way).relative(cell.face);     // up a wall
					face = way.getOpposite();
					back = cell.face.getOpposite();
				} else if (isFace(level, cell.at.relative(way), cell.face)) {
					on = cell.at.relative(way);
					face = cell.face;
					back = way.getOpposite();
				} else if (isFace(level, cell.at, way)) {
					on = cell.at;                                       // over the edge
					face = way;
					back = cell.face;
				} else continue;
				List<Direction> there = taken.computeIfAbsent(on.asLong(), k -> new ArrayList<>());
				// Never beside another branch: veins, not a net.
				if (there.contains(face) || cell.depth > 1 && isCrowded(taken, on, face, cell)) continue;
				there.add(face);
				Cell one = new Cell(on, face, cell.depth + 1);
				cell.sides |= 1 << (from + i) % 4;
				Direction[] theirs = ways(face);
				for (int k = 0; k < 4; k++) if (theirs[k] == back) one.sides |= 1 << k;
				all.add(one);
				next.add(one);
				branches--;
			}
		}
		return all;
	}

	/** Whether a vein already runs next to that face, besides the one it would come from. */
	private static boolean isCrowded(Map<Long, List<Direction>> taken, BlockPos on, Direction face, Cell from) {
		for (Direction way : ways(face)) {
			BlockPos beside = on.relative(way);
			if (!beside.equals(from.at) && taken.getOrDefault(beside.asLong(), List.of()).contains(face)) return true;
		}
		return false;
	}

	private static int mix(Cell cell) {
		int h = cell.at.getX() * 73856093 ^ cell.at.getY() * 19349663 ^ cell.at.getZ() * 83492791 ^ cell.face.ordinal() * 0x45D9F3B;
		h = (h ^ h >>> 15) * 0x2C1B3C6D;
		return (h ^ h >>> 12) & 0x7FFFFFFF;
	}

	private static void veins(ClientLevel level, Vein vein, float grown, Vec3 camera, PoseStack pose, SubmitNodeCollector out) {
		if (grown <= 0 || vein.cells.isEmpty()) return;
		float reach = grown * (DEEP + 3);
		out.submitCustomGeometry(pose, Paint.VEINS, (p, vc) -> {
			for (Cell cell : vein.cells) {
				float alpha = Mth.clamp(reach - cell.depth, 0f, 1f) * (1 - 0.65f * cell.depth / DEEP);
				if (alpha <= 0 || cell.at.distToCenterSqr(camera) > SEEN * SEEN) continue;
				Direction[] ways = ways(cell.face);
				Vec3 middle = Vec3.atCenterOf(cell.at).subtract(camera).add(cell.face.getUnitVec3().scale(0.504));
				Vec3 right = ways[1].getUnitVec3().scale(0.5), down = ways[2].getUnitVec3().scale(0.5);
				float u = cell.sides % 4 / 4f, v = cell.sides / 4 / 4f, q = 0.25f;
				int argb = RuneDisc.argb(0xFFFFFF, alpha), light = Math.max(LightCoordsUtil.getLightCoords(level, cell.at.relative(cell.face)), LightCoordsUtil.pack(10, 0));
				Vec3 a = middle.subtract(right).subtract(down), b = middle.subtract(right).add(down), c = middle.add(right).add(down), d = middle.add(right).subtract(down);
				Paint.corner(p, vc, a.x, a.y, a.z, u, v, argb, light);
				Paint.corner(p, vc, b.x, b.y, b.z, u, v + q, argb, light);
				Paint.corner(p, vc, c.x, c.y, c.z, u + q, v + q, argb, light);
				Paint.corner(p, vc, d.x, d.y, d.z, u + q, v, argb, light);
			}
		});
	}
}
