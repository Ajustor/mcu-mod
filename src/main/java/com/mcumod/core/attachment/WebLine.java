package com.mcumod.core.attachment;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * The web somebody is swinging from.
 *
 * @param world  id of the dimension it hangs in
 * @param anchor where it sticks
 * @param length of the line when it was shot; its owner may then climb it
 */
public record WebLine(String world, Vec3 anchor, float length) {

	public static final StreamCodec<ByteBuf, WebLine> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, WebLine::world,
			Vec3.STREAM_CODEC, WebLine::anchor,
			ByteBufCodecs.FLOAT, WebLine::length,
			WebLine::new);
}
