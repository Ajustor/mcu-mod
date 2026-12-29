package com.mcumod.phases.stark.jarvis;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Something on the network of a server. Where it stands says which one it is.
 *
 * @param name of a relay or a sensor, empty until it is given one; alone of its name on that server, see {@link DeviceNames}
 * @param here false while its land is not loaded: it was there, and nothing more can be told of it
 */
public record Device(DeviceKind kind, BlockPos pos, String name, boolean here) {

	public static final StreamCodec<ByteBuf, Device> STREAM_CODEC = StreamCodec.composite(DeviceKind.STREAM_CODEC, Device::kind, BlockPos.STREAM_CODEC, Device::pos,
			ByteBufCodecs.stringUtf8(DeviceNames.LENGTH), Device::name, ByteBufCodecs.BOOL, Device::here, Device::new);

	/** Its name, or what it is and where. */
	public Component label() {
		return name.isEmpty() ? Component.translatable("jarvis.mcu.unnamed." + kind.getSerializedName(), pos.getX(), pos.getY(), pos.getZ()) : Component.literal(name);
	}
}
