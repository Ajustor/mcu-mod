package com.mcumod.core.alert;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Sends alerts. On the other side, {@code AlertBanner} draws them and tells whoever listens. */
public final class Alerts {

	/** S2C. */
	public record AlertPayload(Alert alert) implements CustomPacketPayload {
		public static final Type<AlertPayload> TYPE = new Type<>(McuMod.id("alert"));
		public static final StreamCodec<RegistryFriendlyByteBuf, AlertPayload> CODEC = Alert.CODEC.map(AlertPayload::new, AlertPayload::alert);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private Alerts() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(AlertPayload.TYPE, AlertPayload.CODEC);
	}

	public static void send(ServerPlayer player, Alert alert) {
		ServerPlayNetworking.send(player, new AlertPayload(alert));
	}

	/** To everybody within that distance. */
	public static void around(ServerLevel level, Vec3 at, double radius, Alert alert) {
		for (ServerPlayer player : level.players()) if (player.position().distanceTo(at) <= radius) send(player, alert);
	}
}
