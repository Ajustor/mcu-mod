package com.mcumod.gametest;

import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.SearchlightBlockEntity;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

/**
 * The base of HYDRA wherever it looks: found by three of its blocks, in the game of the server as in that of a player. Numbers are those of its
 * drawing, HydraBasePlan: the front in the south, heights from the yard.
 *
 * @param east and @param south of the drawing, in the world
 */
record Bunker(BlockPos radio, BlockPos chest, BlockPos light, BlockPos east, BlockPos south) {

	static Bunker near(Level level, BlockPos about) {
		List<BlockEntity> all = new ArrayList<>();
		for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (level.getChunk((about.getX() >> 4) + x, (about.getZ() >> 4) + z, ChunkStatus.FULL, false) instanceof LevelChunk chunk) all.addAll(chunk.getBlockEntities().values());
		BlockPos radio = null, chest = null, light = null;
		for (BlockEntity one : all) if (one instanceof TransmitterBlockEntity it && it.post() == Post.HYDRA_BASE) radio = one.getBlockPos();
		if (radio == null) return null;
		for (BlockEntity one : all) {
			if (one instanceof ChestBlockEntity && one.getBlockPos().closerThan(radio, 4)) chest = one.getBlockPos();
			if (one instanceof SearchlightBlockEntity && one.getBlockPos().closerThan(radio, 45)) light = one.getBlockPos();
		}
		if (chest == null || light == null) return null;
		// The chest is three to the west of the radio, the lamp far to its south.
		BlockPos west = chest.subtract(radio), far = light.subtract(radio), east = new BlockPos(-Integer.signum(west.getX()), 0, -Integer.signum(west.getZ()));
		return new Bunker(radio, chest, light, east, east.getX() != 0 ? new BlockPos(0, 0, Integer.signum(far.getZ())) : new BlockPos(Integer.signum(far.getX()), 0, 0));
	}

	/** The middle of that block, at its foot. */
	Vec3 at(double x, double y, double z) {
		double right = x - 3, front = z + 14;
		return new Vec3(radio.getX() + 0.5 + east.getX() * right + south.getX() * front, radio.getY() + 10 + y, radio.getZ() + 0.5 + east.getZ() * right + south.getZ() * front);
	}

	BlockPos block(int x, int y, int z) {
		return BlockPos.containing(at(x, y, z));
	}

	/** 1 with the tower in the east. */
	int side() {
		return (light.getX() - radio.getX()) * east.getX() + (light.getZ() - radio.getZ()) * east.getZ() + 3 > 0 ? 1 : -1;
	}

	/** How high the feet of whoever stands over the shaft are, from the yard. */
	int shaft(Level level) {
		int y = -10;
		while (level.getBlockState(block(11, y + 1, -4)).is(Blocks.LADDER)) y++;
		return y;
	}
}
