package com.mcumod.phases.symbiote;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Server → client: something a symbiote does, to be drawn. The same for everybody around.
 *
 * @param entity whose symbiote it is
 * @param other  whom it is about, -1 for nobody
 * @param ticks  how long it may last
 */
public record SymbioteFx(Kind kind, int entity, int other, Vec3 from, Vec3 to, int ticks) implements CustomPacketPayload {

	public enum Kind {
		CLAW, BLADE,
		/** An arm grows out of {@code entity}, to {@code other} or to {@code to}, and holds on. */
		LASH,
		/** That arm comes back. */
		LET_GO,
		/** Out of all of its body; {@code to} is as far from {@code from} as they reach. */
		SPIKES, DEVOUR
	}

	public static final Type<SymbioteFx> TYPE = new Type<>(McuMod.id("symbiote_fx"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SymbioteFx> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.map(i -> Kind.values()[Math.floorMod(i, Kind.values().length)], Kind::ordinal), SymbioteFx::kind,
			ByteBufCodecs.INT, SymbioteFx::entity, ByteBufCodecs.INT, SymbioteFx::other, Vec3.STREAM_CODEC, SymbioteFx::from, Vec3.STREAM_CODEC, SymbioteFx::to,
			ByteBufCodecs.VAR_INT, SymbioteFx::ticks, SymbioteFx::new);
	private static final double SEEN = 72;

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
	}

	static void show(ServerLevel level, Kind kind, Entity by, Entity other, Vec3 from, Vec3 to, int ticks) {
		SymbioteFx payload = new SymbioteFx(kind, by.getId(), other == null ? -1 : other.getId(), from, to, ticks);
		for (ServerPlayer player : PlayerLookup.around(level, from, SEEN)) ServerPlayNetworking.send(player, payload);
	}

	static void show(ServerLevel level, Kind kind, Entity by, int ticks) {
		show(level, kind, by, null, by.position(), by.position(), ticks);
	}

	@Override
	public Type<SymbioteFx> type() {
		return TYPE;
	}
}
