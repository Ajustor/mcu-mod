package com.mcumod.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;

/** A second player who does nothing on their own: somebody to look at who is not whoever looks. */
final class Doll {

	static final String NAME = "Doll";
	private static boolean registered;

	private Doll() {
	}

	/** On the server; it stays until the world is closed. */
	static ServerPlayer join(MinecraftServer server) {
		if (!registered) ServerTickEvents.END_SERVER_TICK.register(s -> with(s, ServerPlayer::doTick)); // what its packets would do
		registered = true;
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.nameUUIDFromBytes(NAME.getBytes()), NAME), false);
		ServerPlayer doll = new ServerPlayer(server, server.overworld(), cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, doll, cookie);
		doll.setGameMode(GameType.SURVIVAL);
		return doll;
	}

	static void with(MinecraftServer server, Consumer<ServerPlayer> what) {
		ServerPlayer doll = server.getPlayerList().getPlayerByName(NAME);
		if (doll != null) what.accept(doll);
	}
}
