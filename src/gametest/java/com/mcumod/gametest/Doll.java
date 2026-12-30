package com.mcumod.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.GameType;

/** A second player who does nothing on their own: somebody to look at who is not whoever looks. */
final class Doll {

	static final String NAME = "Doll";
	private static final Map<ServerPlayer, EmbeddedChannel> LINES = new WeakHashMap<>();
	private static boolean registered;

	private Doll() {
	}

	/** On the server; it stays until the world is closed. */
	static ServerPlayer join(MinecraftServer server) {
		if (!registered) ServerTickEvents.END_SERVER_TICK.register(s -> with(s, ServerPlayer::doTick)); // what its packets would do
		registered = true;
		return join(server, NAME, new Connection(PacketFlow.SERVERBOUND));
	}

	/** One the server hears about like any other, for as long as nobody cuts them off: they do not answer it, which it takes for half a minute. */
	static ServerPlayer connect(MinecraftServer server, String name) {
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		ServerPlayer doll = join(server, name, connection);
		server.getConnection().getConnections().add(connection);
		return doll;
	}

	/** As when their computer goes out: said by the thread this is called from. */
	static void cut(ServerPlayer doll) {
		LINES.get(doll).close();
	}

	/** Their line is slow: what the server says last is still on its way, so that it does not see them go. */
	static void slow(ServerPlayer doll) {
		LINES.get(doll).pipeline().addFirst(new ChannelOutboundHandlerAdapter() {
			@Override
			public void write(ChannelHandlerContext ctx, Object message, ChannelPromise promise) throws Exception {
				if (!(message instanceof ClientboundDisconnectPacket)) super.write(ctx, message, promise);
			}
		});
	}

	static NameAndId id(String name) {
		return new NameAndId(UUID.nameUUIDFromBytes(name.getBytes()), name);
	}

	private static ServerPlayer join(MinecraftServer server, String name, Connection connection) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(id(name).id(), name), false);
		ServerPlayer doll = new ServerPlayer(server, server.overworld(), cookie.gameProfile(), cookie.clientInformation());
		LINES.put(doll, new EmbeddedChannel(connection));
		server.getPlayerList().placeNewPlayer(connection, doll, cookie);
		doll.setGameMode(GameType.SURVIVAL);
		return doll;
	}

	static void with(MinecraftServer server, Consumer<ServerPlayer> what) {
		ServerPlayer doll = server.getPlayerList().getPlayerByName(NAME);
		if (doll != null) what.accept(doll);
	}
}
