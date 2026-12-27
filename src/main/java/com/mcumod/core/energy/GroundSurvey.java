package com.mcumod.core.energy;

import com.mcumod.McuMod;
import com.mcumod.core.energy.GroundSheet.Column;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/**
 * Looks at the land around a place, once, and carries it inwards. What was built or grew on the ground does not count: only the ground does.
 */
public final class GroundSurvey {

	/** What the land is made of, as opposed to what people build with and what grows. */
	public static final TagKey<Block> NATURAL = TagKey.create(Registries.BLOCK, McuMod.id("natural_ground"));
	/** How far under the dome the land is still looked for. */
	private static final int BELOW = 24;

	private final ServerLevel level;
	private final Vec3 centre;
	private final int radius, size, x, z, start;
	private final List<DomeGround.Look> looks = new ArrayList<>();
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
	private final int[] roof;
	private LevelChunk chunk;

	private GroundSurvey(ServerLevel level, Vec3 centre, int radius) {
		this.level = level;
		this.centre = centre;
		this.radius = radius;
		size = DomeGround.size(radius);
		x = DomeGround.corner(centre.x, size);
		z = DomeGround.corner(centre.z, size);
		start = (int) Math.floor(centre.y);
		roof = new int[size * size];
		Arrays.fill(roof, DomeGround.REAL);
	}

	/** The land a dome would show instead of what is under it. */
	public static DomeGround of(ServerLevel level, Vec3 centre, int radius) {
		return new GroundSurvey(level, centre, radius).make();
	}

	/** @param real nothing opens there: the column is rock from one side of the dome to the other */
	private record Found(Column column, boolean real) {
	}

	private static final Found VOID = new Found(null, false), ROCK = new Found(null, true);

	private DomeGround make() {
		int count = size * size;
		boolean closed = level.dimensionType().hasCeiling();
		Found[] land = new Found[count];
		int[][] span = new int[count][];
		boolean[] hole = new boolean[count];
		short[] floor = new short[count], water = new short[count], above = new short[count];
		byte[] look = new byte[count];
		for (int i = 0; i < count; i++) {
			int bx = x + i % size, bz = z + i / size;
			if (chunk == null || chunk.getPos().x() != SectionPos.blockToSectionCoord(bx) || chunk.getPos().z() != SectionPos.blockToSectionCoord(bz)) {
				chunk = level.getChunk(SectionPos.blockToSectionCoord(bx), SectionPos.blockToSectionCoord(bz));
			}
			span[i] = DomeGround.span(centre, radius, bx, bz);
			land[i] = closed ? cave(i, bx, bz, span[i]) : open(bx, bz);
			Column found = land[i].column;
			hole[i] = span[i][0] <= span[i][1] && found != null && found.surface() >= span[i][0] && found.surface() <= span[i][1];
		}
		Column[] edge = new Column[count];
		for (int i = 0; i < count; i++) if (!hole[i] && land[i].column != null) edge[i] = met(i, land[i].column, hole, span);
		Column[] sheet = GroundSheet.spread(size, hole, edge);
		for (int i = 0; i < count; i++) {
			water[i] = DomeGround.NONE;
			above[i] = (short) roof[i];
			Column found = land[i].column, laid = sheet[i];
			if (hole[i] && laid != null) {
				// Lower than the dome, or higher, the land is still there.
				floor[i] = (short) Math.clamp(laid.height(), span[i][0] - 1, span[i][1]);
				if (laid.wet()) water[i] = (short) laid.level();
				look[i] = (byte) laid.look();
			} else floor[i] = land[i].real || found != null && !hole[i] && found.surface() > span[i][1] ? DomeGround.REAL : DomeGround.NONE;
		}
		return new DomeGround(centre, radius, level.getRandom().nextLong(), size, looks, floor, water, above, look);
	}

	/** Beyond the dome a cliff may go much further down, or up: the sheet only goes to where it leaves the dome. */
	private Column met(int at, Column found, boolean[] hole, int[][] span) {
		int least = Integer.MAX_VALUE, most = Integer.MIN_VALUE;
		for (int next : new int[] {at - 1, at + 1, at - size, at + size}) if (next >= 0 && next < hole.length && hole[next]) {
			least = Math.min(least, span[next][0] - 1);
			most = Math.max(most, span[next][1] + 1);
		}
		if (least > most) return found;
		int surface = Math.clamp(found.surface(), least, most);
		return surface == found.surface() ? found : new Column(surface, Column.DRY, found.look());
	}

	/** Under the sky: down from the top. */
	private Found open(int bx, int bz) {
		int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, bx & 15, bz & 15), least = Math.max(level.getMinY(), start - radius - BELOW);
		Column found = down(bx, bz, top, least);
		return found == null ? VOID : new Found(found, false);
	}

	/** Under a ceiling: from the height of the source, down to the ground or up out of it; then up to the ceiling. */
	private Found cave(int at, int bx, int bz, int[] span) {
		int y = start, top = Math.min(level.getMaxY(), start + radius);
		while (y <= top && rock(bx, y, bz)) y++;
		if (y > top) return ROCK;
		int up = y;
		while (up <= top && !rock(bx, up, bz)) up++;
		if (up <= top) roof[at] = up;
		Column found = down(bx, bz, y, Math.max(level.getMinY(), start - radius - BELOW));
		return found == null ? VOID : new Found(found, false);
	}

	private boolean rock(int bx, int y, int bz) {
		return chunk.getBlockState(pos.set(bx, y, bz)).is(NATURAL);
	}

	private Column down(int bx, int bz, int from, int to) {
		int surface = Column.DRY;
		BlockState cover = null, fluid = null;
		for (int y = from; y >= to; y--) {
			BlockState state = chunk.getBlockState(pos.set(bx, y, bz));
			if (state.isAir()) continue;
			FluidState wet = state.getFluidState();
			if (surface == Column.DRY && !wet.isEmpty() && wet.isSource() && !state.hasProperty(BlockStateProperties.WATERLOGGED)) {
				surface = y;
				cover = fluid = wet.createLegacyBlock();
				continue;
			}
			if (surface == Column.DRY && state.is(BlockTags.ICE)) {
				FluidState below = chunk.getBlockState(pos.set(bx, y - 1, bz)).getFluidState();
				if (!below.isEmpty() && below.isSource()) {
					surface = y;
					cover = state;
					fluid = below.createLegacyBlock();
					continue;
				}
			}
			BlockState top = plain(state);
			if (top == null) continue;
			BlockState under = plain(chunk.getBlockState(pos.set(bx, y - 1, bz)));
			if (under == null) under = top.is(Blocks.GRASS_BLOCK) ? Blocks.DIRT.defaultBlockState() : top;
			if (surface == Column.DRY) {
				BlockState above = chunk.getBlockState(pos.set(bx, y + 1, bz));
				cover = above.is(Blocks.SNOW) ? above : Blocks.AIR.defaultBlockState();
				fluid = Blocks.AIR.defaultBlockState();
			}
			if (top.hasProperty(BlockStateProperties.SNOWY)) top = top.setValue(BlockStateProperties.SNOWY, cover.is(Blocks.SNOW));
			return new Column(y, surface, look(new DomeGround.Look(top, under, cover, fluid)));
		}
		return null;
	}

	/** The ground as it was before anybody walked on it or dug it, null if this is no ground. */
	private static BlockState plain(BlockState state) {
		if (state.is(Blocks.DIRT_PATH) || state.is(Blocks.FARMLAND)) return Blocks.GRASS_BLOCK.defaultBlockState();
		return state.is(NATURAL) ? state : null;
	}

	/** A byte is enough for those that ever stand around one place; past that, any will do. */
	private int look(DomeGround.Look look) {
		int known = looks.indexOf(look);
		if (known >= 0) return known;
		if (looks.size() >= 120) return 0;
		looks.add(look);
		return looks.size() - 1;
	}
}
