package com.mcumod.phases.contract;

import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.core.world.LaidStructure;
import com.mcumod.core.world.Sketch;
import com.mcumod.phases.dormammu.BreachState;
import com.mcumod.phases.dormammu.DormammuModule;
import com.mcumod.phases.invasion.InvasionModule;
import com.mcumod.phases.invasion.InvasionState;
import com.mcumod.phases.invasion.Invasions;
import com.mcumod.phases.outriders.AssaultState;
import com.mcumod.phases.outriders.OutriderModule;
import com.mcumod.phases.outriders.RaidState;
import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.ultron.UltronModule;
import com.mcumod.phases.ultron.UprisingState;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Finds where a contract takes place, and where its people may come and go without being seen. */
public final class Sites {

	/** From where the world begins, the bed of somebody who plays, any bed at all, the edge of a dome, and what else goes on. */
	private static final double SPAWN = 150, BED = 128, HOUSES = 64, DOME = 80, EVENT = 200;
	/** From the middle of what the world draws as wide as a camp. */
	private static final double PLACE = 56;
	/** Beyond that nobody can tell a man from a bush; and further than that, one may be behind their back. */
	private static final double UNSEEN = 72, BEHIND = 24;
	/** Between the place first thought of and the real one. */
	private static final double SHIFT = 28;
	private static final int TRIES = 24;

	private Sites() {
	}

	// ------------------------------------------------------------------------------------------------ the place

	/** Dry land at that distance, far from everything. The land itself may not exist yet: what it will be like is asked, not made. Null if there is none. */
	public static BlockPos wild(ServerLevel level, Vec3 from, double near, double far) {
		return wild(level, from, near, far, null);
	}

	/** @param mover the one that has to go elsewhere, and is not in its own way */
	static BlockPos wild(ServerLevel level, Vec3 from, double near, double far, Job mover) {
		RandomSource random = level.getRandom();
		// The exact ground is a little off: still not nearer, nor further.
		double least = Math.min(near + SHIFT, (near + far) / 2), most = Math.max(far - SHIFT, least);
		for (int i = 0; i < TRIES; i++) {
			double angle = random.nextDouble() * Math.PI * 2, away = least + random.nextDouble() * (most - least);
			int x = (int) Math.floor(from.x + Math.cos(angle) * away), z = (int) Math.floor(from.z + Math.sin(angle) * away);
			if (!isClear(level, x, z, mover)) continue;
			int y = dry(level, x, z);
			if (y != Integer.MIN_VALUE && dry(level, x + 8, z) != Integer.MIN_VALUE && dry(level, x - 8, z) != Integer.MIN_VALUE && dry(level, x, z + 8) != Integer.MIN_VALUE
					&& dry(level, x, z - 8) != Integer.MIN_VALUE && places(level, x, z, PLACE).stream().noneMatch(at -> flat(at, x, z) < PLACE)) return new BlockPos(x, y, z);
		}
		return null;
	}

	/** The middles of the camps, chapels, bases and the like that stand around there. Only land that is there tells: the rest is asked once somebody comes near, see {@link #ground}. */
	private static Set<BlockPos> places(ServerLevel level, double x, double z, double reach) {
		Set<BlockPos> all = new HashSet<>();
		int cx = SectionPos.blockToSectionCoord(x), cz = SectionPos.blockToSectionCoord(z), wide = SectionPos.blockToSectionCoord(reach - Sketch.REACH) + 1;
		for (int i = -wide; i <= wide; i++) for (int j = -wide; j <= wide; j++) {
			LevelChunk chunk = level.getChunkSource().getChunkNow(cx + i, cz + j);
			if (chunk == null) continue;
			for (Structure one : chunk.getAllReferences().keySet()) if (one instanceof LaidStructure) all.addAll(LaidStructure.around(level, chunk.getPos(), one));
		}
		return all;
	}

	/** The height of the ground, or the least number there is under water. */
	private static int dry(ServerLevel level, int x, int z) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
		int top, solid;
		if (chunk != null) {
			top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
			solid = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
			return level.getFluidState(new BlockPos(x, solid, z)).isEmpty() && level.getFluidState(new BlockPos(x, top, z)).isEmpty() ? solid + 1 : Integer.MIN_VALUE;
		}
		var generator = level.getChunkSource().getGenerator();
		var noise = level.getChunkSource().randomState();
		top = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, noise);
		solid = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, noise);
		return top == solid && top > level.getMinY() ? top : Integer.MIN_VALUE;
	}

	/** Far from where the world begins, from beds, from domes and from what goes on. */
	public static boolean isClear(ServerLevel level, double x, double z) {
		return isClear(level, x, z, null);
	}

	private static boolean isClear(ServerLevel level, double x, double z, Job mover) {
		if (!level.getWorldBorder().isWithinBounds(x, z) || flat(level.getRespawnData().pos(), x, z) < SPAWN) return false;
		for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
			var bed = player.getRespawnConfig();
			if (bed != null && bed.respawnData().dimension() == level.dimension() && flat(bed.respawnData().pos(), x, z) < BED) return false;
		}
		if (EnergyDomes.all(level).stream().anyMatch(dome -> Math.hypot(dome.centre().x - x, dome.centre().z - z) < dome.radius() + DOME)) return false;
		if (isBusy(level, x, z, mover)) return false;
		// Of those who do not play now, and of villagers. Read from where beds are remembered: no land is made for it.
		return level.getPoiManager().getInSquare(type -> type.is(PoiTypes.HOME), BlockPos.containing(x, 64, z), (int) HOUSES, PoiManager.Occupancy.ANY).findAny().isEmpty();
	}

	/** Whether an event, or another contract, has that place. */
	public static boolean isBusy(ServerLevel level, double x, double z) {
		return isBusy(level, x, z, null);
	}

	private static boolean isBusy(ServerLevel level, double x, double z, Job mover) {
		List<BlockPos> all = events(level);
		for (Job job : Contracts.jobs(level)) if (job != mover) all.add(job.place());
		return all.stream().anyMatch(at -> flat(at, x, z) < EVENT);
	}

	static List<BlockPos> events(ServerLevel level) {
		List<BlockPos> all = new ArrayList<>();
		if (level.getAttached(InvasionModule.INVASION) instanceof InvasionState one) all.add(one.device());
		if (level.getAttached(UltronModule.UPRISING) instanceof UprisingState one) all.add(one.at());
		if (level.getAttached(DormammuModule.BREACH) instanceof BreachState one) all.add(one.at());
		if (level.getAttached(OutriderModule.ASSAULT) instanceof AssaultState one) all.add(one.middle());
		if (level.getAttached(OutriderModule.RAID) instanceof RaidState one) all.add(one.ship());
		return all;
	}

	static double flat(BlockPos one, double x, double z) {
		return Math.hypot(one.getX() + 0.5 - x, one.getZ() + 0.5 - z);
	}

	/** The land is there: level ground near that place, under the open sky if there is any. Null if there is none, if a larger place stands there, or if something goes on there now. */
	static BlockPos ground(ServerLevel level, BlockPos around) {
		if (events(level).stream().anyMatch(at -> flat(at, around.getX(), around.getZ()) < EVENT)) return null;
		Set<BlockPos> places = places(level, around.getX(), around.getZ(), PLACE + SHIFT);
		RandomSource random = level.getRandom();
		for (int i = 0; i < TRIES * 2; i++) {
			double angle = random.nextDouble() * Math.PI * 2, away = i == 0 ? 0 : random.nextDouble() * SHIFT;
			Vec3 at = stand(level, around.getX() + 0.5 + Math.cos(angle) * away, around.getZ() + 0.5 + Math.sin(angle) * away);
			if (at == null || i < TRIES && !level.canSeeSky(BlockPos.containing(at)) || !isLevel(level, at) || places.stream().anyMatch(one -> flat(one, at.x, at.z) < PLACE)) continue;
			return BlockPos.containing(at);
		}
		return null;
	}

	private static boolean isLevel(ServerLevel level, Vec3 at) {
		for (int i = 0; i < 8; i++) {
			Vec3 beside = Invasions.landing(level, at.x + Math.cos(i * Math.PI / 4) * 6, at.z + Math.sin(i * Math.PI / 4) * 6);
			if (beside == null || Math.abs(beside.y - at.y) > 3) return false;
		}
		return true;
	}

	// ------------------------------------------------------------------------------------------------ its people

	/** Outside, on dry ground, with room for a man. */
	private static Vec3 stand(ServerLevel level, double x, double z) {
		Vec3 at = Invasions.landing(level, x, z);
		if (at == null) return null;
		BlockPos under = BlockPos.containing(at).below();
		if (level.getBlockState(under).is(BlockTags.LOGS) || !level.getBlockState(under).isFaceSturdy(level, under, net.minecraft.core.Direction.UP)) return null;
		return level.noCollision(new AABB(at.x - 0.4, at.y, at.z - 0.4, at.x + 0.4, at.y + 2, at.z + 0.4)) ? at : null;
	}

	/** Somewhere near that place where nobody sees them come: a few steps from it, or else further, and they walk there. Null for now if everybody looks. */
	static Vec3 unseen(ServerLevel level, BlockPos around) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < TRIES; i++) {
			boolean close = i < TRIES / 2;
			double angle = random.nextDouble() * Math.PI * 2, away = close ? 1 + random.nextDouble() * 7 : BEHIND + random.nextDouble() * 40;
			Vec3 at = stand(level, around.getX() + 0.5 + Math.cos(angle) * away, around.getZ() + 0.5 + Math.sin(angle) * away);
			if (at != null && Math.abs(at.y - around.getY()) < 16 && !isSeen(level, at)) return at;
		}
		return null;
	}

	/** Where a thing may be put without anybody seeing it: exactly there, or else on level ground around. Where the land ends close by, all of it may be in sight but its edge. */
	static Vec3 hidden(ServerLevel level, BlockPos place) {
		Vec3 there = Vec3.atBottomCenterOf(place);
		if (!isSeen(level, there)) return there;
		Vec3 other = unseen(level, place);
		return other != null && isLevel(level, other) ? other : null;
	}

	/** Somewhere nobody sees them come, on one side of that place. @param angle which, in radians @param width how far from that angle @return null if there is nothing there now */
	static Vec3 unseen(ServerLevel level, BlockPos around, double angle, double width, double min, double max) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < TRIES; i++) {
			double way = angle + (random.nextDouble() * 2 - 1) * width, away = min + random.nextDouble() * (max - min);
			Vec3 at = stand(level, around.getX() + 0.5 + Math.cos(way) * away, around.getZ() + 0.5 + Math.sin(way) * away);
			if (at != null && Math.abs(at.y - around.getY()) < 32 && !isSeen(level, at)) return at;
		}
		return null;
	}

	/** Somewhere to catch up with somebody, inside or outside: where nobody sees it, them neither. Null for now if there is no such place. */
	static Vec3 behind(ServerLevel level, LivingEntity one) {
		for (int i = 0; i < TRIES; i++) {
			boolean close = i % 2 == 0;
			Vec3 at = Garrison.spot(level, one.position(), close ? 4 : BEHIND + 1, close ? 12 : BEHIND + 9, 1);
			if (at != null && !isSeen(level, at)) return at;
		}
		return null;
	}

	/** Whether somebody would see a man appear there, or go. */
	static boolean isSeen(ServerLevel level, Vec3 feet) {
		for (ServerPlayer player : level.players()) {
			Vec3 eyes = player.getEyePosition(), to = feet.add(0, 1, 0).subtract(eyes);
			double away = to.length();
			if (away > UNSEEN || away > BEHIND && to.dot(player.getLookAngle()) < 0) continue;
			for (double up : new double[]{0.3, 1.7}) {
				if (level.clip(new ClipContext(eyes, feet.add(0, up, 0), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) return true;
			}
		}
		return false;
	}
}
