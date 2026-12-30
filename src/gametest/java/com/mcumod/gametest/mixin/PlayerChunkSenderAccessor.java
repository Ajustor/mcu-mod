package com.mcumod.gametest.mixin;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.server.network.PlayerChunkSender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What land a player still has to be sent, for the scene that waits for it in vain. */
@Mixin(PlayerChunkSender.class)
public interface PlayerChunkSenderAccessor {

	@Accessor
	LongSet getPendingChunks();

	@Accessor
	int getUnacknowledgedBatches();
}
