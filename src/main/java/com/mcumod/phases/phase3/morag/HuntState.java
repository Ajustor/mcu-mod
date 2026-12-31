package com.mcumod.phases.phase3.morag;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/**
 * The hunt of Korath for the Orb, as it is saved with Morag.
 *
 * @param beaten   he fell in this world: he never comes again
 * @param sought   somebody took the Orb from its stand: until he falls he is after it
 * @param clock    ticks into the stage
 * @param korath   him, while he is there
 * @param soldiers those of his who are there and have not fallen, loaded or not. Whoever is not on it does not belong here any more
 * @param second   whether he has called for more of them already
 * @param owed     how many of those have yet to come
 */
public record HuntState(boolean beaten, boolean sought, KorathRules.Stage stage, int clock, Optional<UUID> korath, List<UUID> soldiers, boolean second, int owed) {

	public static final HuntState NONE = new HuntState(false, false, KorathRules.Stage.AWAY, 0, Optional.empty(), List.of(), false, 0);

	public static final Codec<HuntState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("beaten", false).forGetter(HuntState::beaten),
			Codec.BOOL.optionalFieldOf("sought", false).forGetter(HuntState::sought),
			Codec.STRING.xmap(KorathRules.Stage::of, KorathRules.Stage::word).optionalFieldOf("stage", KorathRules.Stage.AWAY).forGetter(HuntState::stage),
			Codec.INT.optionalFieldOf("clock", 0).forGetter(HuntState::clock),
			UUIDUtil.CODEC.optionalFieldOf("korath").forGetter(HuntState::korath),
			UUIDUtil.CODEC.listOf().optionalFieldOf("soldiers", List.of()).forGetter(HuntState::soldiers),
			Codec.BOOL.optionalFieldOf("second", false).forGetter(HuntState::second),
			Codec.INT.optionalFieldOf("owed", 0).forGetter(HuntState::owed)).apply(i, HuntState::new));

	public boolean has(UUID one) {
		return soldiers.contains(one) || korath.filter(one::equals).isPresent();
	}
}
