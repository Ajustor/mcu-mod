package com.mcumod.mixin;

import com.mcumod.core.portal.PortalSight;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundSetChunkCacheCenterPacket;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Players near a portal are sent the chunks of the place it leads to, on top of those around them. */
@Mixin(ChunkMap.class)
public abstract class ChunkMapMixin {

	@Shadow
	@Final
	private ServerLevel level;

	@Shadow
	private int getPlayerViewDistance(ServerPlayer player) {
		throw new AssertionError();
	}

	@Shadow
	private void markChunkPendingToSend(ServerPlayer player, ChunkPos pos) {
		throw new AssertionError();
	}

	@Shadow
	private static void dropChunk(ServerPlayer player, ChunkPos pos) {
		throw new AssertionError();
	}

	@Inject(method = "updateChunkTracking", at = @At("HEAD"), cancellable = true)
	private void mcu$seeThroughPortals(ServerPlayer player, CallbackInfo ci) {
		if (player.level() != level) return;
		ChunkTrackingView before = player.getChunkTrackingView();
		List<ChunkPos> places = PortalSight.places(player);
		if (places.isEmpty() && !(before instanceof PortalSight.View)) return;
		ci.cancel();
		ChunkPos center = player.chunkPosition();
		ChunkTrackingView around = ChunkTrackingView.of(center, getPlayerViewDistance(player));
		ChunkTrackingView after = places.isEmpty() ? around : new PortalSight.View(center, around, places);
		if (after.equals(before)) return;
		if (!center.equals(mcu$center(before))) {
			player.connection.send(new ClientboundSetChunkCacheCenterPacket(center.x(), center.z()));
		}
		ChunkTrackingView.difference(before, after, pos -> {
			if (!before.contains(pos)) markChunkPendingToSend(player, pos);
		}, pos -> {
			if (!after.contains(pos)) dropChunk(player, pos);
		});
		player.setChunkTrackingView(after);
	}

	private static ChunkPos mcu$center(ChunkTrackingView view) {
		if (view instanceof PortalSight.View both) return both.center();
		return view instanceof ChunkTrackingView.Positioned alone ? alone.center() : null;
	}
}
