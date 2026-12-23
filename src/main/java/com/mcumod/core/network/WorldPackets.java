package com.mcumod.core.network;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.GameProtocols;

/**
 * The game's own packets as bytes, to be carried inside ours. Always encoded, even in single player where payloads are
 * handed over as they are: what works there must work over a real connection.
 */
public final class WorldPackets {

	private WorldPackets() {
	}

	private static ProtocolInfo<ClientGamePacketListener> protocol(RegistryAccess registries) {
		return GameProtocols.CLIENTBOUND_TEMPLATE.bind(RegistryFriendlyByteBuf.decorator(registries));
	}

	public static byte[] encode(Packet<? super ClientGamePacketListener> packet, RegistryAccess registries) {
		ByteBuf buffer = Unpooled.buffer();
		try {
			protocol(registries).codec().encode(buffer, packet);
			byte[] bytes = new byte[buffer.readableBytes()];
			buffer.readBytes(bytes);
			return bytes;
		} finally {
			buffer.release();
		}
	}

	public static Packet<? super ClientGamePacketListener> decode(byte[] bytes, RegistryAccess registries) {
		return protocol(registries).codec().decode(Unpooled.wrappedBuffer(bytes));
	}
}
