package com.mcumod.client.render.portal;

import java.util.function.Consumer;
import net.minecraft.world.level.chunk.LevelChunk;

/** Every chunk the client has, those around a portal's far end included. Implemented by the chunk cache. */
public interface LoadedChunks {

	void mcu$forEachChunk(Consumer<LevelChunk> action);
}
