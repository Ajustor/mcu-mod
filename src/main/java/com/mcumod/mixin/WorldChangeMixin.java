package com.mcumod.mixin;

import com.mcumod.core.portal.PortalWorlds;
import io.netty.channel.ChannelFutureListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** This packet is what takes a player's game to another world: all that is sent before it is about the old one, all that is sent after about the new one. */
@Mixin(ServerCommonPacketListenerImpl.class)
public class WorldChangeMixin {

	@Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V", at = @At("HEAD"))
	private void mcu$crosses(Packet<?> packet, ChannelFutureListener listener, CallbackInfo ci) {
		if (packet instanceof ClientboundRespawnPacket respawn && (Object) this instanceof ServerGamePacketListenerImpl game) {
			PortalWorlds.crosses(game.player, respawn.commonPlayerSpawnInfo().dimension());
		}
	}
}
