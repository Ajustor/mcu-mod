package com.mcumod.phases.hela;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/**
 * Ragnarok as it is saved with Asgard.
 *
 * @param clock  ticks into the stage, or into the wave
 * @param toCome those who have yet to rise
 * @param alive  all who rose and did not fall, loaded or not. Whoever is not on it does not belong here any more
 * @param master Fenris on the bridge, Hela in the palace, once there
 * @param beast  whether Fenris has yet to fall in this wave
 * @param gate   what the observatory can still take
 * @param gone   ticks since anybody was in Asgard
 */
public record RagnarokState(RagnarokRules.Stage stage, int clock, int wave, int size, RagnarokRules.Wave toCome, List<UUID> alive, Optional<UUID> master, boolean beast, int gate, int gone) {

	private static final Codec<RagnarokRules.Wave> WAVE = Codec.INT.listOf(2, 2).xmap(l -> new RagnarokRules.Wave(l.get(0), l.get(1)), w -> List.of(w.warriors(), w.archers()));
	private static final Codec<RagnarokRules.Stage> STAGE = Codec.STRING.xmap(RagnarokRules.Stage::of, s -> s.name().toLowerCase(Locale.ROOT));

	public static final Codec<RagnarokState> CODEC = RecordCodecBuilder.create(i -> i.group(
			STAGE.fieldOf("stage").forGetter(RagnarokState::stage),
			Codec.INT.fieldOf("clock").forGetter(RagnarokState::clock),
			Codec.INT.fieldOf("wave").forGetter(RagnarokState::wave),
			Codec.INT.fieldOf("size").forGetter(RagnarokState::size),
			WAVE.fieldOf("to_come").forGetter(RagnarokState::toCome),
			UUIDUtil.CODEC.listOf().fieldOf("alive").forGetter(RagnarokState::alive),
			UUIDUtil.CODEC.optionalFieldOf("master").forGetter(RagnarokState::master),
			Codec.BOOL.fieldOf("beast").forGetter(RagnarokState::beast),
			Codec.INT.fieldOf("gate").forGetter(RagnarokState::gate),
			Codec.INT.fieldOf("gone").forGetter(RagnarokState::gone)).apply(i, RagnarokState::new));
}
