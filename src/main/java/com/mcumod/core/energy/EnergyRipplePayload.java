package com.mcumod.core.energy;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** S2C: something struck a dome, or the shield of somebody, there. Only for the eyes. {@code carrier} is -1 for a dome. */
public record EnergyRipplePayload(int carrier, Vec3 at, float strength) implements CustomPacketPayload {

	public static final Type<EnergyRipplePayload> TYPE = new Type<>(McuMod.id("energy_ripple"));
	public static final StreamCodec<ByteBuf, EnergyRipplePayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, EnergyRipplePayload::carrier,
			Vec3.STREAM_CODEC, EnergyRipplePayload::at, ByteBufCodecs.FLOAT, EnergyRipplePayload::strength, EnergyRipplePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
