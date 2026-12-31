package com.mcumod.gametest.mixin;

import com.mcumod.McuMod;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class TeleportNoteMixin {
	@Shadow public ServerPlayer player;
	@Shadow private int awaitingTeleport;
	@Shadow private Vec3 awaitingPositionFromClient;
	@Shadow private int tickCount;

	@Inject(method = "teleport(Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;)V", at = @At("RETURN"))
	private void mcu$note(PositionMoveRotation to, Set<?> how, CallbackInfo ci) {
		McuMod.LOGGER.info("[tp] {} number {} at {} to {}, was {}: {}", player.getPlainTextName(), awaitingTeleport, tickCount, to.position(), player.position(),
				Stream.of(new Throwable().getStackTrace()).skip(2).limit(6).map(e -> e.getMethodName() + ":" + e.getLineNumber()).collect(Collectors.joining(" < ")));
	}

	@Inject(method = "handleAcceptTeleportPacket", at = @At("RETURN"))
	private void mcu$accept(ServerboundAcceptTeleportationPacket packet, CallbackInfo ci) {
		McuMod.LOGGER.info("[tp] {} says {} at {}, awaited {}", player.getPlainTextName(), packet, tickCount, awaitingPositionFromClient);
	}

	@Inject(method = "handleUseItemOn", at = @At("RETURN"))
	private void mcu$use(ServerboundUseItemOnPacket packet, CallbackInfo ci) {
		McuMod.LOGGER.info("[tp] {} uses {} at {}, awaited {}", player.getPlainTextName(), packet.hitResult().getBlockPos(), tickCount, awaitingPositionFromClient);
	}
}
