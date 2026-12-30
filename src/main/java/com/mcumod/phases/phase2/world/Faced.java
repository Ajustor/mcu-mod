package com.mcumod.phases.phase2.world;

import com.mcumod.core.world.Scenery;
import com.mcumod.core.world.Sketch;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/** A {@link Sketch} that a place turns once more by itself, for what has to look down the slope and not into it. */
final class Faced {

	final Sketch s;
	final Rotation turn;

	private Faced(Sketch s, Rotation turn) {
		this.s = s;
		this.turn = turn;
	}

	/** Its south where the land is the lowest compared to what is behind. */
	static Faced downhill(Sketch s, int far) {
		Rotation best = Rotation.NONE;
		double lowest = 0;
		for (Rotation turn : Rotation.values()) {
			double fall = 0;
			for (int side = -8; side <= 8; side += 4) {
				BlockPos front = new BlockPos(side, 0, far).rotate(turn), back = new BlockPos(side, 0, -far).rotate(turn);
				fall += s.before(front.getX(), front.getZ()) - s.before(back.getX(), back.getZ());
			}
			// The first of them on a flat land, whatever the last decimals say.
			if (fall < lowest - 0.01) {
				lowest = fall;
				best = turn;
			}
		}
		return new Faced(s, best);
	}

	/** Where that is on the sketch. */
	BlockPos on(int x, int y, int z) {
		return new BlockPos(x, y, z).rotate(turn);
	}

	/** Where that is in the world, around the middle. */
	BlockPos turned(int x, int y, int z) {
		BlockPos at = on(x, y, z);
		return s.turned(at.getX(), at.getY(), at.getZ());
	}

	BlockPos turned(BlockPos at) {
		return turned(at.getX(), at.getY(), at.getZ());
	}

	double before(int x, int z) {
		BlockPos at = on(x, 0, z);
		return s.before(at.getX(), at.getZ());
	}

	int feet(int x, int z) {
		BlockPos at = on(x, 0, z);
		return s.feet(at.getX(), at.getZ());
	}

	void land(int x, int z, double feet, double weight) {
		BlockPos at = on(x, 0, z);
		s.land(at.getX(), at.getZ(), feet, weight);
	}

	void soil(int x, int z, Block top, Block under) {
		BlockPos at = on(x, 0, z);
		s.soil(at.getX(), at.getZ(), top, under);
	}

	void clear(int x, int z) {
		BlockPos at = on(x, 0, z);
		s.clear(at.getX(), at.getZ());
	}

	void put(int x, int y, int z, BlockState state) {
		BlockPos at = on(x, y, z);
		s.put(at.getX(), y, at.getZ(), state.rotate(turn));
	}

	void put(int x, int y, int z, Block block) {
		put(x, y, z, block.defaultBlockState());
	}

	void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) put(x, y, z, block);
	}

	void air(int x0, int y0, int z0, int x1, int y1, int z1) {
		fill(x0, y0, z0, x1, y1, z1, Blocks.AIR);
	}

	void rest(int x, int up, int z, BlockState state) {
		BlockPos at = on(x, 0, z);
		s.rest(at.getX(), up, at.getZ(), state.rotate(turn));
	}

	void rest(int x, int up, int z, Block block) {
		rest(x, up, z, block.defaultBlockState());
	}

	/** Whether nothing was drawn there yet, or nothing but air. */
	boolean isFree(int x, int y, int z) {
		BlockState there = get(x, y, z);
		return there == null || there.isAir();
	}

	/** Its directions are those of the sketch. */
	BlockState get(int x, int y, int z) {
		BlockPos at = on(x, y, z);
		return s.get(at.getX(), y, at.getZ());
	}

	BlockState resting(int x, int up, int z) {
		BlockPos at = on(x, 0, z);
		return s.resting(at.getX(), up, at.getZ());
	}

	void then(int x, int y, int z, Sketch.Touch touch) {
		BlockPos at = on(x, y, z);
		s.then(at.getX(), y, at.getZ(), touch);
	}

	void boulder(int x, int z, double radius, java.util.List<Block> of) {
		BlockPos at = on(x, 0, z);
		Scenery.boulder(s, at.getX(), at.getZ(), radius, of);
	}
}
