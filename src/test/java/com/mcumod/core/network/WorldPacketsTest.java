package com.mcumod.core.network;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.fabricmc.fabric.api.networking.v1.context.PacketContextProvider;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What single player never exercises: these payloads as bytes. */
class WorldPacketsTest {

	/** Whoever they are for. */
	private static final PacketContext CONTEXT = new PacketContext() {
		@Override
		public <T> T get(ReadKey<T> key) {
			return null;
		}

		@Override
		public <T> void set(Key<T> key, T value) {
		}
	};
	private static int asked;
	private static final PacketContextProvider TO = new PacketContextProvider() {
		@Override
		public PacketContext getPacketContext() {
			asked++;
			return CONTEXT;
		}
	};
	private static RegistryAccess registries;

	@BeforeAll
	static void startRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
	}

	@Test
	void packetsSurviveTheTrip() {
		var block = (ClientboundBlockUpdatePacket) WorldPackets.decode(WorldPackets.encode(
				new ClientboundBlockUpdatePacket(new BlockPos(-30, 70, 4000), Blocks.GLOWSTONE.defaultBlockState()), registries, TO), registries, TO);
		assertEquals(new BlockPos(-30, 70, 4000), block.getPos());
		assertEquals(Blocks.GLOWSTONE.defaultBlockState(), block.getBlockState());
		var gone = (ClientboundRemoveEntitiesPacket) WorldPackets.decode(WorldPackets.encode(
				new ClientboundRemoveEntitiesPacket(7, 9000), registries, TO), registries, TO);
		assertEquals(List.of(7, 9000), List.copyOf(gone.entityIds()));
	}

	/** Other mods refuse to write some of them otherwise, and the server went down with it. */
	@Test
	void whoTheyAreForIsSaid() {
		int before = asked;
		byte[] packet = WorldPackets.encode(new ClientboundForgetLevelChunkPacket(new ChunkPos(1, 2)), registries, TO);
		assertTrue(asked > before);
		int then = asked;
		WorldPackets.decode(packet, registries, TO);
		assertTrue(asked > then);
	}

	@Test
	void thePayloadItselfToo() {
		byte[] packet = WorldPackets.encode(new ClientboundForgetLevelChunkPacket(new ChunkPos(-4, 12)), registries, TO);
		ByteBuf buffer = Unpooled.buffer();
		PortalWorldPayload.CODEC.encode(buffer, new PortalWorldPayload(Identifier.withDefaultNamespace("the_nether"), List.of(packet, packet)));
		PortalWorldPayload read = PortalWorldPayload.CODEC.decode(buffer);
		assertEquals(0, buffer.readableBytes());
		assertEquals("minecraft:the_nether", read.dimension().toString());
		assertEquals(2, read.packets().size());
		assertArrayEquals(packet, read.packets().get(1));
	}
}
