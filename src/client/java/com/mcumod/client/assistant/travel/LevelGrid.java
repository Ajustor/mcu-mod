package com.mcumod.client.assistant.travel;

import com.mcumod.assistant.travel.AirSearch.Grid;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** What is loaded of a world, as somebody who flies through it: whatever stops them, or burns, is shut, and what is not known too. Remembers what it has seen, for one search. */
final class LevelGrid implements Grid {

	private static final byte UNSEEN = -1;

	private final Level level;
	private final Long2ByteOpenHashMap rooms = new Long2ByteOpenHashMap(), blocks = new Long2ByteOpenHashMap();
	private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

	LevelGrid(Level level) {
		this.level = level;
		rooms.defaultReturnValue(UNSEEN);
		blocks.defaultReturnValue(UNSEEN);
	}

	@Override
	public int at(int x, int y, int z) {
		long key = BlockPos.asLong(x, y, z);
		byte room = rooms.get(key);
		if (room == UNSEEN) rooms.put(key, room = (byte) room(x, y, z));
		return room;
	}

	private int room(int x, int y, int z) {
		if (isShut(x, y, z) || isShut(x, y + 1, z)) return SHUT;
		for (int dy = 2; dy >= -1; dy--) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (isShut(x + dx, y + dy, z + dz)) return TIGHT;
		return ROOMY;
	}

	private boolean isShut(int x, int y, int z) {
		if (y < level.getMinY()) return true;
		if (y > level.getMaxY()) return false;
		long key = BlockPos.asLong(x, y, z);
		byte shut = blocks.get(key);
		if (shut == UNSEEN) blocks.put(key, shut = (byte) (looks(x, y, z) ? 1 : 0));
		return shut == 1;
	}

	private boolean looks(int x, int y, int z) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
		if (chunk == null) return true;
		BlockState state = chunk.getBlockState(at.set(x, y, z));
		if (state.isAir()) return false;
		return !state.getFluidState().isEmpty() || state.is(net.minecraft.tags.BlockTags.FIRE) || state.is(net.minecraft.world.level.block.Blocks.COBWEB) || !state.getCollisionShape(level, at).isEmpty();
	}
}
