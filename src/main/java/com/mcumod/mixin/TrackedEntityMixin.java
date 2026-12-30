package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mcumod.core.portal.PortalSight;
import com.mcumod.core.portal.PortalWorlds;
import com.mcumod.phases.phase3.space.Benatar;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Entities near the far end of a portal are close to whoever looks through it, from this dimension or another. */
@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
public class TrackedEntityMixin implements PortalWorlds.Tracker {

	@Shadow
	@Final
	Entity entity;

	/** Kept apart from the game's own list: others read that one to send things meant for players of this level. */
	@Unique
	private final List<PortalWorlds.Sight> mcu$away = new ArrayList<>(0);

	/** The player last asked about is to see it, and only the land under it is missing, which is on its way. */
	@Unique
	private boolean mcu$waits;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void mcu$comes(CallbackInfo ci) {
		PortalWorlds.comes(entity);
	}

	@WrapOperation(method = "updatePlayer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayer;position()Lnet/minecraft/world/phys/Vec3;"))
	private Vec3 mcu$fromThePortal(ServerPlayer player, Operation<Vec3> original) {
		return entity.level() == player.level() ? PortalSight.viewpoint(player, entity) : original.call(player);
	}

	/** Flying faster than the land comes: the ship one is in stays, or its pilot would fall out of it, and so do the others aboard. */
	@WrapOperation(method = "updatePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ChunkMap;isChunkTracked(Lnet/minecraft/server/level/ServerPlayer;II)Z"))
	private boolean mcu$ownShip(ChunkMap map, ServerPlayer player, int x, int z, Operation<Boolean> original) {
		if (original.call(map, player, x, z) || player.getVehicle() instanceof Benatar ship && (entity == ship || entity.getVehicle() == ship)) return true;
		mcu$waits = player.getChunkTrackingView().contains(x, z);
		return false;
	}

	@Inject(method = "updatePlayer", at = @At("HEAD"))
	private void mcu$asked(ServerPlayer player, CallbackInfo ci) {
		mcu$waits = false;
	}

	@Inject(method = "updatePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerEntity;addPairing(Lnet/minecraft/server/level/ServerPlayer;)V"))
	private void mcu$shown(ServerPlayer player, CallbackInfo ci) {
		if (!mcu$away.isEmpty()) mcu$away.removeIf(sight -> sight.handsOver(this, player));
	}

	/** Whoever saw it from another world is in this one now, and it is not for them to see here. */
	@Inject(method = "updatePlayer", at = @At("TAIL"))
	private void mcu$notShown(ServerPlayer player, CallbackInfo ci) {
		if (mcu$waits || mcu$away.isEmpty()) return;
		mcu$away.removeIf(sight -> {
			if (!sight.handsOver(this, player)) return false;
			sight.send(new ClientboundRemoveEntitiesPacket(entity.getId()));
			return true;
		});
	}

	@Override
	public void mcu$watch(PortalWorlds.Sight sight) {
		mcu$away.add(sight);
	}

	@Override
	public void mcu$unwatch(PortalWorlds.Sight sight) {
		mcu$away.remove(sight);
	}

	@Inject(method = "sendToTrackingPlayers", at = @At("HEAD"))
	private void mcu$sendAway(Packet<?> packet, CallbackInfo ci) {
		for (PortalWorlds.Sight sight : mcu$away) sight.send(packet);
	}

	@Inject(method = "sendToTrackingPlayersFiltered", at = @At("HEAD"))
	private void mcu$sendAwayFiltered(Packet<?> packet, Predicate<ServerPlayer> filter, CallbackInfo ci) {
		for (PortalWorlds.Sight sight : mcu$away) if (filter.test(sight.player())) sight.send(packet);
	}

	@Inject(method = "broadcastRemoved", at = @At("HEAD"))
	private void mcu$removed(CallbackInfo ci) {
		for (PortalWorlds.Sight sight : mcu$away) sight.removed(this);
		mcu$away.clear();
	}
}
