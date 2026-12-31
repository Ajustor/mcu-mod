package com.mcumod.phases.phase3.svartalfheim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/**
 * Malekith and his as they are saved with their world.
 *
 * @param clock    ticks into the stage
 * @param soldiers all who came down and did not fall, loaded or not. Whoever is not on it does not belong here any more
 * @param call     ticks since his ship was called again, 0 before, -1 once they have come
 * @param drawn    whether the Aether is in him and not on the altar. To look at only: whose it is, {@code UniqueStones} says
 * @param gone     ticks since anybody who may fight was there
 */
record WatchState(WatchRules.Stage stage, int clock, Optional<UUID> lord, List<UUID> soldiers, int call, boolean drawn, int gone) {

	private static final Codec<WatchRules.Stage> STAGE = Codec.STRING.xmap(s -> WatchRules.Stage.valueOf(s.toUpperCase(Locale.ROOT)), s -> s.name().toLowerCase(Locale.ROOT));

	static final Codec<WatchState> CODEC = RecordCodecBuilder.create(i -> i.group(
			STAGE.fieldOf("stage").forGetter(WatchState::stage),
			Codec.INT.fieldOf("clock").forGetter(WatchState::clock),
			UUIDUtil.CODEC.optionalFieldOf("lord").forGetter(WatchState::lord),
			UUIDUtil.CODEC.listOf().fieldOf("soldiers").forGetter(WatchState::soldiers),
			Codec.INT.fieldOf("call").forGetter(WatchState::call),
			Codec.BOOL.fieldOf("drawn").forGetter(WatchState::drawn),
			Codec.INT.fieldOf("gone").forGetter(WatchState::gone)).apply(i, WatchState::new));
}
