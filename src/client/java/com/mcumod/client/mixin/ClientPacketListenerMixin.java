package com.mcumod.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcumod.client.render.ShipCrossing;
import com.mcumod.client.render.SpaceCrossing;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.client.render.portal.PortalPassers;
import com.mcumod.client.render.portal.VoxyBridge;
import com.mcumod.phases.phase3.space.Benatar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionPath;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Going to a dimension already seen through a portal: that very world becomes the player's, nothing is loaded again. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {

	@Shadow
	private ClientLevel.ClientLevelData levelData;

	@Shadow
	private void notifyPlayerLoaded() {
		throw new AssertionError();
	}

	@WrapOperation(method = "handleRespawn", at = @At(value = "NEW", target = "net/minecraft/client/multiplayer/ClientLevel"))
	private ClientLevel mcu$knownLevel(ClientPacketListener self, ClientLevel.ClientLevelData data, ResourceKey<Level> dimension,
			Holder<DimensionType> type, int chunkRadius, int simulationDistance, LevelExtractor extractor, boolean debug, long seed,
			int seaLevel, Operation<ClientLevel> original) {
		ClientLevel known = ForeignWorlds.arrive(dimension.identifier());
		if (known == null) return original.call(self, data, dimension, type, chunkRadius, simulationDistance, extractor, debug, seed, seaLevel);
		levelData = known.getLevelData();
		return known;
	}

	@WrapOperation(method = "handleRespawn", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/Minecraft;setLevel(Lnet/minecraft/client/multiplayer/ClientLevel;)V"))
	private void mcu$keepTerrain(Minecraft minecraft, ClientLevel level, Operation<Void> original) {
		if (ForeignWorlds.settle(level)) return;
		VoxyBridge.unpark();
		original.call(minecraft, level);
	}

	@WrapOperation(method = "handleRespawn", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;startWaitingForNewLevel(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/client/gui/screens/LevelLoadingScreen$Reason;)V"))
	private void mcu$noWaiting(ClientPacketListener self, LocalPlayer player, ClientLevel level, LevelLoadingScreen.Reason reason,
			Operation<Void> original) {
		if (!ForeignWorlds.isSettling()) original.call(self, player, level, reason);
	}

	/** The game takes a creature it has just been told about for one that comes from the middle of the world, and leaves it out of the picture until its first tick. */
	@ModifyArg(method = "handleAddEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;addEntity(Lnet/minecraft/world/entity/Entity;)V"))
	private Entity mcu$alreadyThere(Entity one) {
		one.setOldPosAndRot();
		return one;
	}

	/** Beyond a certain distance the game does not even have them slide, and leaves whoever sits on them behind for a tick. */
	@ModifyExpressionValue(method = "handleEntityPositionSync", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/network/protocol/game/ClientboundEntityPositionSyncPacket;position()Lnet/minecraft/world/entity/PositionPath;"))
	private PositionPath mcu$throughTheRing(PositionPath path, @Local Entity one) {
		return one.isLocalInstanceAuthoritative() ? path : PortalPassers.follow(one, path);
	}

	/** The ship says what its pilot has to know itself; and again at each change of world would be too much. */
	@WrapWithCondition(method = "handleSetEntityPassengersPacket", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/Hud;setOverlayMessage(Lnet/minecraft/network/chat/Component;Z)V"))
	private boolean mcu$quietShip(Hud hud, Component message, boolean animated) {
		return Minecraft.getInstance().player == null || !Benatar.carries(Minecraft.getInstance().player);
	}

	/** Nobody is out of a ship that is about to be in another world. */
	@Inject(method = "handleSetEntityPassengersPacket", at = @At("HEAD"), cancellable = true)
	private void mcu$keepSeats(ClientboundSetPassengersPacket packet, CallbackInfo ci) {
		// Called a first time by the network, which only passes it on.
		if (Minecraft.getInstance().isSameThread() && ShipCrossing.keepsSeats(packet)) ci.cancel();
	}

	@Inject(method = "handleSetEntityPassengersPacket", at = @At("TAIL"))
	private void mcu$aboard(ClientboundSetPassengersPacket packet, CallbackInfo ci) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null && player.getVehicle() instanceof Benatar ship && ship.getId() == packet.getVehicle()) ship.confirmed();
	}

	/** Whoever changes worlds is taken off its mount for the journey, and the game would show them on the ground until the next tick. */
	@Inject(method = "handleSetEntityPassengersPacket", at = @At("TAIL"))
	private void mcu$seated(ClientboundSetPassengersPacket packet, CallbackInfo ci, @Local(ordinal = 0) Entity mount) {
		for (Entity rider : mount.getPassengers()) {
			if (rider.tickCount > 0) continue;
			mount.positionRider(rider);
			rider.setOldPosAndRot();
		}
	}

	/** The ship has jumped: the game would only put those aboard back in their seats at the next tick. */
	@Inject(method = "handleTeleportEntity", at = @At("TAIL"))
	private void mcu$jumped(ClientboundTeleportEntityPacket packet, CallbackInfo ci) {
		if (Minecraft.getInstance().level == null || !(Minecraft.getInstance().level.getEntity(packet.id()) instanceof Benatar ship)) return;
		for (Entity one : ship.getPassengers()) {
			ship.positionRider(one);
			one.xo = one.xOld = one.getX();
			one.yo = one.yOld = one.getY();
			one.zo = one.zOld = one.getZ();
		}
	}

	@Inject(method = "handleRespawn", at = @At("TAIL"))
	private void mcu$arrived(ClientboundRespawnPacket packet, CallbackInfo ci) {
		if (ForeignWorlds.settled()) notifyPlayerLoaded();
	}

	@Inject(method = "handleMovePlayer", at = @At("TAIL"))
	private void mcu$flewOn(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
		SpaceCrossing.placed();
	}
}
