package com.mcumod.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mcumod.client.render.portal.ForeignWorlds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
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
		if (!ForeignWorlds.settle(level)) original.call(minecraft, level);
	}

	@WrapOperation(method = "handleRespawn", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;startWaitingForNewLevel(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/client/gui/screens/LevelLoadingScreen$Reason;)V"))
	private void mcu$noWaiting(ClientPacketListener self, LocalPlayer player, ClientLevel level, LevelLoadingScreen.Reason reason,
			Operation<Void> original) {
		if (!ForeignWorlds.isSettling()) original.call(self, player, level, reason);
	}

	@Inject(method = "handleRespawn", at = @At("TAIL"))
	private void mcu$arrived(ClientboundRespawnPacket packet, CallbackInfo ci) {
		if (ForeignWorlds.settled()) notifyPlayerLoaded();
	}
}
