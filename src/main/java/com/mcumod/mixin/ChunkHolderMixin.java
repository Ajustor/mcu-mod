package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mcumod.core.portal.PortalWorlds;
import java.util.List;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Changed blocks are also sent to those who see them from another dimension. */
@Mixin(ChunkHolder.class)
public class ChunkHolderMixin {

	@WrapOperation(method = "broadcastChanges", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ChunkHolder$PlayerProvider;getPlayers(Lnet/minecraft/world/level/ChunkPos;Z)Ljava/util/List;"))
	private List<ServerPlayer> mcu$withWatchers(ChunkHolder.PlayerProvider players, ChunkPos pos, boolean border,
			Operation<List<ServerPlayer>> original, LevelChunk chunk) {
		return PortalWorlds.withWatchers(original.call(players, pos, border), chunk);
	}

	@Inject(method = "broadcast", at = @At("HEAD"))
	private void mcu$sendAway(List<ServerPlayer> players, Packet<?> packet, CallbackInfo ci) {
		if (players instanceof PortalWorlds.Audience audience) audience.sendAway(packet);
	}
}
