package com.mcumod.gametest;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.gametest.mixin.ServerGameAccessor;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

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

	/** All of that way at once, as the server hears of it when it has fallen behind: one step after the other, but in the same tick. */
	static void walk(ServerPlayer doll, List<Vec3> steps) {
		if (!takes(doll, steps)) throw new IllegalStateException("the server did not take the steps to " + steps.getLast() + " but has it at " + doll.position());
	}

	/** The same; false when the server refuses one of them, and pulls the doll back. */
	static boolean takes(ServerPlayer doll, List<Vec3> steps) {
		((ServerGameAccessor) doll.connection).tick(); // a new tick, that starts from where it stands
		doll.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		for (Object said : List.copyOf(LINES.get(doll).outboundMessages())) {
			if (said instanceof ClientboundPlayerPositionPacket put) doll.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(put.id(), doll.getX(), doll.getY(), doll.getZ(), doll.getYRot(), doll.getXRot()));
		}
		LINES.get(doll).outboundMessages().clear();
		for (Vec3 at : steps) {
			doll.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(at, false, false));
			doll.connection.handleClientTickEnd(ServerboundClientTickEndPacket.INSTANCE);
			if (doll.position().distanceTo(at) > 0.01 && !doll.hasAttached(McuAttachments.WEBBED)) return false;
		}
		return true;
	}

	/** It says that it is where it was, as a game does every second. */
	static void stands(ServerPlayer doll, boolean onGround) {
		takes(doll, List.of());
		doll.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(doll.position(), onGround, false));
		doll.connection.handleClientTickEnd(ServerboundClientTickEndPacket.INSTANCE);
	}

	/** As when their computer goes out: said by the thread this is called from. */
	static void cut(ServerPlayer doll) {
		LINES.get(doll).close();
	}

	static NameAndId id(String name) {
		return new NameAndId(UUID.nameUUIDFromBytes(name.getBytes()), name);
	}

	/** One more of those who do nothing at all. Whoever asks for it says when its time passes: {@code doTick}. */
	static ServerPlayer join(MinecraftServer server, String name) {
		return join(server, name, new Connection(PacketFlow.SERVERBOUND));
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
