package com.mcumod.phases.chaos;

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
 * Server → client: red light somewhere. The same for everybody around.
 *
 * @param entity who it comes from, -1 for nobody
 * @param other  whom it is about, -1 for nobody
 */
public record ChaosFx(Kind kind, int entity, int other, Vec3 from, Vec3 to, float size) implements CustomPacketPayload {

	public enum Kind {
		/** Out of the hands of {@code entity}. */
		BOLT,
		/** {@code other} hangs in the air, held by {@code entity}; said again as long as it does. */
		HOLD,
		/** Something thrown has struck. */
		IMPACT,
		/** A blow on the shield of {@code entity}. */
		WARD,
		/** It creeps from {@code entity} into the mind of {@code other}. */
		DREAD,
		/** All around {@code entity}. */
		STORM, AEGIS, ESCAPE,
		/** The sceptre pours itself into {@code entity}; then it is done. */
		POURS, AWAKENS
	}

	public static final Type<ChaosFx> TYPE = new Type<>(McuMod.id("chaos_fx"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ChaosFx> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.map(i -> Kind.values()[Math.floorMod(i, Kind.values().length)], Kind::ordinal), ChaosFx::kind,
			ByteBufCodecs.INT, ChaosFx::entity, ByteBufCodecs.INT, ChaosFx::other, Vec3.STREAM_CODEC, ChaosFx::from, Vec3.STREAM_CODEC, ChaosFx::to,
			ByteBufCodecs.FLOAT, ChaosFx::size, ChaosFx::new);
	private static final double SEEN = 72;
	/** Ticks between two times a {@link Kind#HOLD} is said. */
	public static final int AGAIN = 5;

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
	}

	static void show(ServerLevel level, Kind kind, Entity entity, Entity other, Vec3 from, Vec3 to, double size) {
		ChaosFx payload = new ChaosFx(kind, entity == null ? -1 : entity.getId(), other == null ? -1 : other.getId(), from, to, (float) size);
		for (ServerPlayer player : PlayerLookup.around(level, from, SEEN)) ServerPlayNetworking.send(player, payload);
	}

	static void show(ServerLevel level, Kind kind, Entity entity, double size) {
		show(level, kind, entity, null, entity.position(), entity.position(), size);
	}

	@Override
	public Type<ChaosFx> type() {
		return TYPE;
	}
}
