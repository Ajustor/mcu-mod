package com.mcumod.phases.skull;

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
 * Server → client: light of the Tesseract somewhere. The same for everybody around.
 *
 * @param entity who it is about, -1 for nobody
 * @param size   how wide
 */
public record SkullFx(Kind kind, int entity, Vec3 at, float size) implements CustomPacketPayload {

	public enum Kind {
		/** A circle on the ground, then what it was the sign of. */
		MARK, BURST,
		/** Everything a living weapon held. */
		OVERFLOW,
		/** An order goes out, and whoever it is about. */
		ORDER, TARGET,
		/** Somebody struck by the charge. */
		SURGE
	}

	public static final Type<SkullFx> TYPE = new Type<>(McuMod.id("skull_fx"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SkullFx> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.map(i -> Kind.values()[Math.floorMod(i, Kind.values().length)], Kind::ordinal), SkullFx::kind,
			ByteBufCodecs.INT, SkullFx::entity, Vec3.STREAM_CODEC, SkullFx::at, ByteBufCodecs.FLOAT, SkullFx::size, SkullFx::new);
	private static final double SEEN = 72;

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
	}

	static void show(ServerLevel level, Kind kind, Entity entity, Vec3 at, double size) {
		SkullFx payload = new SkullFx(kind, entity == null ? -1 : entity.getId(), at, (float) size);
		for (ServerPlayer player : PlayerLookup.around(level, at, SEEN)) ServerPlayNetworking.send(player, payload);
	}

	@Override
	public Type<SkullFx> type() {
		return TYPE;
	}
}
