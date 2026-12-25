package com.mcumod.core.attachment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Whose will a creature follows (Mind Stone), and until what game time. */
public record Sway(UUID master, long until) {

	public static final Codec<Sway> CODEC = RecordCodecBuilder.create(i -> i.group(
			UUIDUtil.CODEC.fieldOf("master").forGetter(Sway::master),
			Codec.LONG.fieldOf("until").forGetter(Sway::until)).apply(i, Sway::new));

	public static final StreamCodec<ByteBuf, Sway> STREAM_CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, Sway::master, ByteBufCodecs.VAR_LONG, Sway::until, Sway::new);
}
