package com.mcumod.phases.ultron;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

/**
 * An uprising as it is saved with its level.
 *
 * @param story  that of the town, with its master at the end; otherwise one that nobody called
 * @param clock  ticks into the stage, or into the wave
 * @param toCome those still on their way
 * @param alive  all who came and did not fall, loaded or not. Whoever is not on it does not belong here any more
 * @param master Ultron, once he is there
 * @param core   what the core can still take
 * @param gone   ticks since anybody was near
 */
public record UprisingState(BlockPos at, boolean story, UprisingRules.Stage stage, int clock, int wave, int size, UprisingRules.Wave toCome, List<UUID> alive,
		Optional<UUID> master, int core, int gone) {

	private static final Codec<UprisingRules.Wave> WAVE = Codec.INT.listOf(3, 3).xmap(l -> new UprisingRules.Wave(l.get(0), l.get(1), l.get(2)), w -> List.of(w.sentinels(), w.strikers(), w.carriers()));
	private static final Codec<UprisingRules.Stage> STAGE = Codec.STRING.xmap(UprisingRules.Stage::of, s -> s.name().toLowerCase(Locale.ROOT));

	public static final Codec<UprisingState> CODEC = RecordCodecBuilder.create(i -> i.group(
			BlockPos.CODEC.fieldOf("at").forGetter(UprisingState::at),
			Codec.BOOL.fieldOf("story").forGetter(UprisingState::story),
			STAGE.fieldOf("stage").forGetter(UprisingState::stage),
			Codec.INT.fieldOf("clock").forGetter(UprisingState::clock),
			Codec.INT.fieldOf("wave").forGetter(UprisingState::wave),
			Codec.INT.fieldOf("size").forGetter(UprisingState::size),
			WAVE.fieldOf("to_come").forGetter(UprisingState::toCome),
			UUIDUtil.CODEC.listOf().fieldOf("alive").forGetter(UprisingState::alive),
			UUIDUtil.CODEC.optionalFieldOf("master").forGetter(UprisingState::master),
			Codec.INT.fieldOf("core").forGetter(UprisingState::core),
			Codec.INT.fieldOf("gone").forGetter(UprisingState::gone)).apply(i, UprisingState::new));
}
