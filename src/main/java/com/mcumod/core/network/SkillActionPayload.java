package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * C2S: a request from the skill screen. The server checks everything again.
 *
 * @param action {@link #BUY} (id = skill), {@link #ASSIGN} (id = ability or "", slot = key), {@link #RESPEC} (id = path), {@link #RENOUNCE} (id = path)
 */
public record SkillActionPayload(int action, String id, int slot) implements CustomPacketPayload {

	public static final int BUY = 0;
	public static final int ASSIGN = 1;
	public static final int RESPEC = 2;
	public static final int RENOUNCE = 3;

	public static final Type<SkillActionPayload> TYPE = new Type<>(McuMod.id("skill_action"));
	public static final StreamCodec<ByteBuf, SkillActionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SkillActionPayload::action,
			ByteBufCodecs.stringUtf8(128), SkillActionPayload::id,
			ByteBufCodecs.VAR_INT, SkillActionPayload::slot,
			SkillActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
