package com.mcumod.phases.cosmic;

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

/** Something of starlight to be shown, from one place to another. @param entity whose it is, -1 for nobody */
public record CosmicFx(Kind kind, int entity, Vec3 from, Vec3 to, float size) implements CustomPacketPayload {

	public enum Kind {
		/** Out of a fist. */
		BLAST,
		/** From somebody into {@code entity}. */
		DRAW,
		/** A blow that goes into {@code entity} instead of hurting. */
		TAKEN,
		/** All around. */
		NOVA, DAWN, KINDLED,
		/** The engine: a pulse, stronger each time; then it bursts. */
		PULSE, BURST,
		/** Gone at the speed of light. */
		JUMP
	}

	public static final Type<CosmicFx> TYPE = new Type<>(McuMod.id("cosmic_fx"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CosmicFx> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.map(i -> Kind.values()[Math.floorMod(i, Kind.values().length)], Kind::ordinal), CosmicFx::kind,
			ByteBufCodecs.INT, CosmicFx::entity, Vec3.STREAM_CODEC, CosmicFx::from, Vec3.STREAM_CODEC, CosmicFx::to, ByteBufCodecs.FLOAT, CosmicFx::size, CosmicFx::new);
	private static final double SEEN = 72;

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
	}

	static void show(ServerLevel level, Kind kind, Entity entity, Vec3 from, Vec3 to, double size) {
		CosmicFx payload = new CosmicFx(kind, entity == null ? -1 : entity.getId(), from, to, (float) size);
		for (ServerPlayer player : PlayerLookup.around(level, from, SEEN)) ServerPlayNetworking.send(player, payload);
	}

	static void show(ServerLevel level, Kind kind, Entity entity, double size) {
		Vec3 middle = entity.getBoundingBox().getCenter();
		show(level, kind, entity, middle, middle, size);
	}

	@Override
	public Type<CosmicFx> type() {
		return TYPE;
	}
}
