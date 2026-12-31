package com.mcumod.gametest.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** A tick of a player of whom nothing is heard, without the half minute after which they would be put out. */
@Mixin(ServerGamePacketListenerImpl.class)
public interface ServerGameAccessor {

	@Invoker("tickPlayer")
	boolean tick();
}
