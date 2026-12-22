package com.mcumod.core.network;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.hooks.ProjectionZone;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Server → client: every zone where time is stopped. */
public record ZonesPayload(List<ProjectionZone> zones) implements CustomPacketPayload {

	public static final Type<ZonesPayload> TYPE = new Type<>(McuMod.id("zones"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ZonesPayload> CODEC = StreamCodec.of((buf, payload) -> {
		buf.writeVarInt(payload.zones.size());
		for (ProjectionZone z : payload.zones) {
			buf.writeUUID(z.id());
			buf.writeUUID(z.owner());
			buf.writeUtf(z.dimension());
			buf.writeDouble(z.center().x).writeDouble(z.center().y).writeDouble(z.center().z);
			buf.writeDouble(z.radius());
			buf.writeLong(z.expiresAt());
		}
	}, buf -> {
		List<ProjectionZone> zones = new ArrayList<>();
		int count = buf.readVarInt();
		for (int i = 0; i < count; i++) {
			zones.add(new ProjectionZone(buf.readUUID(), buf.readUUID(), buf.readUtf(),
					new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readDouble(), buf.readLong()));
		}
		return new ZonesPayload(zones);
	});

	@Override
	public Type<ZonesPayload> type() {
		return TYPE;
	}
}
