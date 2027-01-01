package com.mcumod.phases.stark.jarvis;

import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * For the game of a player a base listens to: what it can hear there. Kept up to date by the server, {@link JarvisBases#HEARING}, and only for
 * that: whatever is asked is looked at again.
 *
 * @param speaker   the nearest one, or the server itself: where the voice comes from
 * @param assistant see {@link JarvisRules#ASSISTANTS}
 * @param suits     whether the suits of that player listen too
 * @param crafts    whether it has a workshop: things may be named as well
 * @param names     of the relays and sensors
 */
public record Hearing(BlockPos server, BlockPos speaker, String assistant, boolean suits, boolean crafts, List<String> names) {

	public static final StreamCodec<ByteBuf, Hearing> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Hearing::server, BlockPos.STREAM_CODEC, Hearing::speaker,
			ByteBufCodecs.stringUtf8(16), Hearing::assistant, ByteBufCodecs.BOOL, Hearing::suits, ByteBufCodecs.BOOL, Hearing::crafts,
			ByteBufCodecs.stringUtf8(DeviceNames.LENGTH).apply(ByteBufCodecs.list(JarvisRules.DEVICES)), Hearing::names, Hearing::new);
}
