package com.mcumod.gametest.mixin;

import com.mcumod.gametest.Rough;
import io.netty.channel.ChannelPipeline;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What the server says is held by {@link Rough}. */
@Mixin(Connection.class)
abstract class ConnectionMixin {

	@Shadow
	@Final
	private PacketFlow receiving;

	@Inject(method = "configurePacketHandler", at = @At("RETURN"))
	private void mcu$rough(ChannelPipeline pipeline, CallbackInfo ci) {
		if (Rough.ON && receiving == PacketFlow.CLIENTBOUND) pipeline.addFirst("mcu_rough", new Rough.Held());
	}
}
