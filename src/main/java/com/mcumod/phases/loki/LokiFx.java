package com.mcumod.phases.loki;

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
 * Server → client: light of his magic somewhere. The same for everybody around, so that all see it at the same place.
 *
 * @param entity who it comes from or goes to, -1 for nobody
 * @param size   how wide, where that means something
 * @param count  how many, where that means something
 */
public record LokiFx(Kind kind, int entity, Vec3 from, Vec3 to, float size, int count) implements CustomPacketPayload {

	public enum Kind {
		/** Out of the hand of {@code entity}, to what it struck. */
		BOLT,
		/** Something that was not there comes, or leaves. */
		COMES, LEAVES,
		/** The light in a double. */
		BURST,
		/** Two that change places: {@code entity}, now at the second one, and the double whose number is the count. */
		EXCHANGE,
		/** Where blades will fall, then the blades. */
		SIGN, BLADES,
		/** A dagger comes back into the hand of {@code entity}. */
		RETURN,
		/** {@code entity} fights for somebody else. */
		BENT
	}

	public static final Type<LokiFx> TYPE = new Type<>(McuMod.id("loki_fx"));
	public static final StreamCodec<RegistryFriendlyByteBuf, LokiFx> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.map(i -> Kind.values()[Math.floorMod(i, Kind.values().length)], Kind::ordinal), LokiFx::kind,
			ByteBufCodecs.INT, LokiFx::entity, Vec3.STREAM_CODEC, LokiFx::from, Vec3.STREAM_CODEC, LokiFx::to,
			ByteBufCodecs.FLOAT, LokiFx::size, ByteBufCodecs.VAR_INT, LokiFx::count, LokiFx::new);
	private static final double SEEN = 72;

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
	}

	static void show(ServerLevel level, Kind kind, Entity entity, Vec3 from, Vec3 to, float size, int count) {
		LokiFx payload = new LokiFx(kind, entity == null ? -1 : entity.getId(), from, to, size, count);
		for (ServerPlayer player : PlayerLookup.around(level, from, SEEN)) ServerPlayNetworking.send(player, payload);
	}

	static void show(ServerLevel level, Kind kind, Vec3 at, float size) {
		show(level, kind, null, at, at, size, 0);
	}

	@Override
	public Type<LokiFx> type() {
		return TYPE;
	}
}
