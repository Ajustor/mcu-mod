package com.mcumod.phases.invasion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

/**
 * An invasion as it is saved with its level.
 *
 * @param clock  ticks into the stage, or into the wave
 * @param size   how many the wave had
 * @param toCome those still behind the hole
 * @param alive  all who came through and did not fall, loaded or not. Whoever is not on it does not belong here any more
 * @param gone   ticks since anybody was near
 */
public record InvasionState(BlockPos device, InvasionRules.Stage stage, int clock, int wave, int size, InvasionRules.Wave toCome, List<UUID> alive,
		int batches, int gone) {

	private static final Codec<InvasionRules.Wave> WAVE = Codec.INT.listOf(4, 4).xmap(l -> new InvasionRules.Wave(l.get(0), l.get(1), l.get(2), l.get(3)),
			w -> List.of(w.soldiers(), w.lancers(), w.chariots(), w.leviathans()));
	private static final Codec<InvasionRules.Stage> STAGE = Codec.INT.xmap(i -> InvasionRules.Stage.values()[Math.clamp(i, 0, InvasionRules.Stage.values().length - 1)], Enum::ordinal);

	public static final Codec<InvasionState> CODEC = RecordCodecBuilder.create(i -> i.group(
			BlockPos.CODEC.fieldOf("device").forGetter(InvasionState::device),
			STAGE.fieldOf("stage").forGetter(InvasionState::stage),
			Codec.INT.fieldOf("clock").forGetter(InvasionState::clock),
			Codec.INT.fieldOf("wave").forGetter(InvasionState::wave),
			Codec.INT.fieldOf("size").forGetter(InvasionState::size),
			WAVE.fieldOf("to_come").forGetter(InvasionState::toCome),
			UUIDUtil.CODEC.listOf().fieldOf("alive").forGetter(InvasionState::alive),
			Codec.INT.fieldOf("batches").forGetter(InvasionState::batches),
			Codec.INT.fieldOf("gone").forGetter(InvasionState::gone)).apply(i, InvasionState::new));
}
