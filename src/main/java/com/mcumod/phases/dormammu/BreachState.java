package com.mcumod.phases.dormammu;

import com.mcumod.phases.dormammu.BreachRules.Cause;
import com.mcumod.phases.dormammu.BreachRules.Stage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

/**
 * A breach as it is saved with its level.
 *
 * @param clock ticks into the stage
 * @param gone  ticks since anybody was near
 */
public record BreachState(BlockPos at, Cause cause, Stage stage, int clock, List<Anchor> anchors, int gone) {

	/**
	 * One of the three.
	 *
	 * @param left   what it can still take, 0 once closed
	 * @param guards those who came out of it and did not fall. Whoever is on no list does not belong here any more
	 * @param toCome those who still have to come out
	 * @param bare   ticks for which nobody has guarded it
	 */
	public record Anchor(BlockPos at, int left, List<UUID> guards, int toCome, int bare) {
		static final Codec<Anchor> CODEC = RecordCodecBuilder.create(i -> i.group(
				BlockPos.CODEC.fieldOf("at").forGetter(Anchor::at),
				Codec.INT.fieldOf("left").forGetter(Anchor::left),
				UUIDUtil.CODEC.listOf().fieldOf("guards").forGetter(Anchor::guards),
				Codec.INT.fieldOf("to_come").forGetter(Anchor::toCome),
				Codec.INT.fieldOf("bare").forGetter(Anchor::bare)).apply(i, Anchor::new));
	}

	private static final Codec<Stage> STAGE = Codec.STRING.xmap(Stage::of, s -> s.name().toLowerCase(Locale.ROOT));
	private static final Codec<Cause> CAUSE = Codec.STRING.xmap(Cause::of, s -> s.name().toLowerCase(Locale.ROOT));

	public static final Codec<BreachState> CODEC = RecordCodecBuilder.create(i -> i.group(
			BlockPos.CODEC.fieldOf("at").forGetter(BreachState::at),
			CAUSE.fieldOf("cause").forGetter(BreachState::cause),
			STAGE.fieldOf("stage").forGetter(BreachState::stage),
			Codec.INT.fieldOf("clock").forGetter(BreachState::clock),
			Anchor.CODEC.listOf().fieldOf("anchors").forGetter(BreachState::anchors),
			Codec.INT.fieldOf("gone").forGetter(BreachState::gone)).apply(i, BreachState::new));

	boolean has(UUID one) {
		return stage != Stage.CLOSING && anchors.stream().anyMatch(a -> a.guards().contains(one));
	}
}
