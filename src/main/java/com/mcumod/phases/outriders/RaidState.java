package com.mcumod.phases.outriders;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

/**
 * One ship that nobody expected, as it is saved with its level.
 *
 * @param ship   where it stands
 * @param clock  ticks since it began to fall, or to leave
 * @param leaves whether it goes
 * @param gone   ticks since anybody was near
 */
public record RaidState(BlockPos ship, int clock, boolean leaves, int size, int toCome, List<UUID> alive, int gone) {

	public static final Codec<RaidState> CODEC = RecordCodecBuilder.create(i -> i.group(
			BlockPos.CODEC.fieldOf("ship").forGetter(RaidState::ship),
			Codec.INT.fieldOf("clock").forGetter(RaidState::clock),
			Codec.BOOL.fieldOf("leaves").forGetter(RaidState::leaves),
			Codec.INT.fieldOf("size").forGetter(RaidState::size),
			Codec.INT.fieldOf("to_come").forGetter(RaidState::toCome),
			UUIDUtil.CODEC.listOf().fieldOf("alive").forGetter(RaidState::alive),
			Codec.INT.fieldOf("gone").forGetter(RaidState::gone)).apply(i, RaidState::new));
}
