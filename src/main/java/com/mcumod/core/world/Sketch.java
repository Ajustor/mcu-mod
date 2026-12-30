package com.mcumod.core.world;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A place on paper: the whole of it is drawn once, from the seed and the {@link Ground} alone, then each chunk puts its own part in the
 * world ({@link Stamp}). One draws as if it always faced the same way, x to the east and z to the south; 0 is where feet are on the
 * ground of the middle. The sketch turns it all.
 */
public final class Sketch {

	/** How far one may draw. */
	public static final int REACH = Ground.REACH;
	private static final int SIDE = REACH * 2 + 1;

	/** Done once the blocks around are there: what a chest holds, somebody who stands there. */
	public interface Touch {
		void apply(WorldGenLevel level, BlockPos pos, Rotation turn);
	}

	record Late(BlockPos at, boolean onGround, Touch touch) {
	}

	/** What becomes of the land in a column. The height wanted counts for that much, the land of before for the rest. */
	static final class Column {
		double wanted, weight;
		BlockState top, under;
		boolean cleared;
	}

	public final Ground ground;
	public final Grain grain;
	private final Rotation turn;
	private final Mirror mirror;
	private final Column[] columns = new Column[SIDE * SIDE];
	/** At a height of their own, and on whatever the land turns out to be. */
	final Long2ObjectOpenHashMap<BlockState> fixed = new Long2ObjectOpenHashMap<>(), resting = new Long2ObjectOpenHashMap<>();
	final List<Late> late = new ArrayList<>();

	public Sketch(Ground ground, long seed) {
		this(ground, seed, Rotation.values()[(int) (new Grain(seed).at(1, 1, 1) * 4)], new Grain(seed).at(2, 2, 2) < 0.5 ? Mirror.NONE : Mirror.FRONT_BACK);
	}

	public Sketch(Ground ground, long seed, Rotation turn, Mirror mirror) {
		this.ground = ground;
		this.grain = new Grain(seed);
		this.turn = turn;
		this.mirror = mirror;
	}

	private int within = REACH;

	/** Less than {@link #REACH} for what a feature draws alone: whatever is further away will not be there, so better not to begin it. */
	public int within() {
		return within;
	}

	public void within(int reach) {
		within = reach;
	}

	private int sea = Integer.MIN_VALUE;

	/** Under that, whatever is left open where the land was is water. */
	public void sea(int level) {
		sea = level;
	}

	int sea() {
		return sea;
	}

	Rotation turn() {
		return turn;
	}

	/** From the drawing to the world, around the middle. */
	public BlockPos turned(int x, int y, int z) {
		return new BlockPos(mirror == Mirror.NONE ? x : -x, y, z).rotate(turn);
	}

	// ------------------------------------------------------------------------------------------------ the land

	private Column column(int x, int z) {
		BlockPos at = turned(x, 0, z);
		if (Math.abs(at.getX()) > REACH || Math.abs(at.getZ()) > REACH) return new Column();
		int i = (at.getZ() + REACH) * SIDE + at.getX() + REACH;
		if (columns[i] == null) columns[i] = new Column();
		return columns[i];
	}

	/** The column there in the world, null if nothing is known about it. */
	Column columnAt(int x, int z) {
		return Math.abs(x) > REACH || Math.abs(z) > REACH ? null : columns[(z + REACH) * SIDE + x + REACH];
	}

	/** Where feet were there before the place. */
	public double before(double x, double z) {
		double wx = mirror == Mirror.NONE ? x : -x;
		return switch (turn) {
			case NONE -> ground.at(wx, z);
			case CLOCKWISE_90 -> ground.at(-z, wx);
			case CLOCKWISE_180 -> ground.at(-wx, -z);
			case COUNTERCLOCKWISE_90 -> ground.at(z, -wx);
		};
	}

	/** Where feet are now, as far as one can know from the drawing. */
	public int feet(int x, int z) {
		Column c = column(x, z);
		return land(c, before(x, z));
	}

	static int land(Column c, double before) {
		return (int) Math.round(before + (c.wanted - before) * c.weight);
	}

	/** Brings the land there to that height: all of it if the weight is 1. Over what was asked before. */
	public void land(int x, int z, double feet, double weight) {
		if (weight <= 0) return;
		Column c = column(x, z);
		double w = Math.min(1, weight), both = 1 - (1 - c.weight) * (1 - w);
		c.wanted = (c.wanted * c.weight * (1 - w) + feet * w) / both;
		c.weight = both;
		c.cleared = true;
	}

	/** What covers it, and what is just under. */
	public void soil(int x, int z, Block top, Block under) {
		Column c = column(x, z);
		c.top = top.defaultBlockState();
		c.under = under.defaultBlockState();
	}

	/** No tree grows there. */
	public void clear(int x, int z) {
		column(x, z).cleared = true;
	}

	public void clear(double x, double z, double radius) {
		disc(x, z, radius, this::clear);
	}

	// ------------------------------------------------------------------------------------------------ blocks

	public interface Spot {
		void at(int x, int z);
	}

	public static void disc(double x, double z, double radius, Spot spot) {
		for (int i = (int) Math.ceil(x - radius); i <= x + radius; i++) for (int j = (int) Math.ceil(z - radius); j <= z + radius; j++) {
			if (Math.hypot(i - x, j - z) <= radius) spot.at(i, j);
		}
	}

	public void put(int x, int y, int z, BlockState state) {
		if (Math.abs(x) > REACH || Math.abs(z) > REACH) return;
		fixed.put(turned(x, y, z).asLong(), state.mirror(mirror).rotate(turn));
		column(x, z).cleared = true;
	}

	public void put(int x, int y, int z, Block block) {
		put(x, y, z, block.defaultBlockState());
	}

	public void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) put(x, y, z, state);
	}

	public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
		fill(x0, y0, z0, x1, y1, z1, block.defaultBlockState());
	}

	public void air(int x0, int y0, int z0, int x1, int y1, int z1) {
		fill(x0, y0, z0, x1, y1, z1, Blocks.AIR);
	}

	/** On the land, whatever its height: 0 is where feet are, -1 what they stand on. */
	public void rest(int x, int up, int z, BlockState state) {
		if (Math.abs(x) > REACH || Math.abs(z) > REACH) return;
		resting.put(turned(x, up, z).asLong(), state.mirror(mirror).rotate(turn));
		column(x, z).cleared = true;
	}

	public void rest(int x, int up, int z, Block block) {
		rest(x, up, z, block.defaultBlockState());
	}

	/** What the drawing has there, null if it says nothing. In its own directions if the block has any. */
	public BlockState get(int x, int y, int z) {
		BlockState state = fixed.get(turned(x, y, z).asLong());
		return state == null ? null : back(state);
	}

	public BlockState resting(int x, int up, int z) {
		BlockState state = resting.get(turned(x, up, z).asLong());
		return state == null ? null : back(state);
	}

	private BlockState back(BlockState state) {
		Rotation undo = switch (turn) {
			case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
			case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
			default -> turn;
		};
		return state.rotate(undo).mirror(mirror);
	}

	public void then(int x, int y, int z, Touch touch) {
		late.add(new Late(turned(x, y, z), false, touch));
	}

	public void thenResting(int x, int up, int z, Touch touch) {
		late.add(new Late(turned(x, up, z), true, touch));
	}

	private Map<Long, List<Map.Entry<Integer, BlockState>>> fixedColumns, restingColumns;

	/** The same for every chunk that draws its part: sorted once, when nothing is added any more. */
	synchronized Map<Long, List<Map.Entry<Integer, BlockState>>> columns(boolean onGround) {
		if (fixedColumns == null) {
			fixedColumns = byColumn(fixed);
			restingColumns = byColumn(resting);
		}
		return onGround ? restingColumns : fixedColumns;
	}

	static long key(int x, int z) {
		return (long) x << 32 | z & 0xFFFFFFFFL;
	}

	private static Map<Long, List<Map.Entry<Integer, BlockState>>> byColumn(Map<Long, BlockState> blocks) {
		Map<Long, List<Map.Entry<Integer, BlockState>>> columns = new HashMap<>();
		blocks.forEach((at, state) -> columns.computeIfAbsent(key(BlockPos.getX(at), BlockPos.getZ(at)), k -> new ArrayList<>()).add(Map.entry(BlockPos.getY(at), state)));
		return columns;
	}

	/** Everything drawn at a height of its own, as positions around the middle of the world. */
	public Long2ObjectMap<BlockState> blocks() {
		return fixed;
	}
}
