package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: throw the weapon I hold ({@link com.mcumod.core.item.ThrowableWeapon}). */
public record ThrowWeaponPayload() implements CustomPacketPayload {

	public static final ThrowWeaponPayload INSTANCE = new ThrowWeaponPayload();
	public static final Type<ThrowWeaponPayload> TYPE = new Type<>(McuMod.id("throw_weapon"));
	public static final StreamCodec<ByteBuf, ThrowWeaponPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
