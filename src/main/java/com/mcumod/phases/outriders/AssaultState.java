package com.mcumod.phases.outriders;

import com.mcumod.core.energy.EnergyReserve;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

/**
 * An assault as it is saved with its level: what goes on, and how the city was before.
 *
 * @param middle    of the city
 * @param clock     ticks into the stage, or into the wave
 * @param toCome    those who have yet to come out of a ship
 * @param alive     all who came out and did not fall, loaded or not. Whoever is not on it does not belong here any more
 * @param shield    what the dome can still take
 * @param generator what the generator can still take
 * @param gone      ticks since anybody was near
 * @param open      whether a section of the dome has given way
 * @param posts     those of the city who were there when it began, one bit for each
 * @param reserve   of its dome when it began
 * @param ships     where they stand
 */
public record AssaultState(BlockPos middle, OutriderRules.Stage stage, int clock, int wave, int size, int toCome, List<UUID> alive, Chiefs chiefs, float shield, int generator, int gone,
		boolean open, long posts, EnergyReserve reserve, List<BlockPos> ships) {

	/** The two lieutenants, once there, and those of them who have fallen. */
	public record Chiefs(Optional<UUID> giant, Optional<UUID> lance, boolean giantFell, boolean lanceFell) {
		public static final Chiefs NONE = new Chiefs(Optional.empty(), Optional.empty(), false, false);
		private static final Codec<Chiefs> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.optionalFieldOf("giant").forGetter(Chiefs::giant),
				UUIDUtil.CODEC.optionalFieldOf("lance").forGetter(Chiefs::lance),
				Codec.BOOL.fieldOf("giant_fell").forGetter(Chiefs::giantFell),
				Codec.BOOL.fieldOf("lance_fell").forGetter(Chiefs::lanceFell)).apply(i, Chiefs::new));

		public boolean has(UUID one) {
			return giant.filter(one::equals).isPresent() || lance.filter(one::equals).isPresent();
		}

		public Chiefs giant(UUID one) {
			return new Chiefs(Optional.of(one), lance, giantFell, lanceFell);
		}

		public Chiefs lance(UUID one) {
			return new Chiefs(giant, Optional.of(one), giantFell, lanceFell);
		}

		/** Without that one, who has fallen. */
		public Chiefs without(UUID one) {
			return new Chiefs(giant.filter(id -> !id.equals(one)), lance.filter(id -> !id.equals(one)), giantFell || giant.filter(one::equals).isPresent(), lanceFell || lance.filter(one::equals).isPresent());
		}

		public boolean fell() {
			return giantFell && lanceFell;
		}
	}

	private static final Codec<OutriderRules.Stage> STAGE = Codec.STRING.xmap(OutriderRules.Stage::of, s -> s.name().toLowerCase(Locale.ROOT));

	public static final Codec<AssaultState> CODEC = RecordCodecBuilder.create(i -> i.group(
			BlockPos.CODEC.fieldOf("middle").forGetter(AssaultState::middle),
			STAGE.fieldOf("stage").forGetter(AssaultState::stage),
			Codec.INT.fieldOf("clock").forGetter(AssaultState::clock),
			Codec.INT.fieldOf("wave").forGetter(AssaultState::wave),
			Codec.INT.fieldOf("size").forGetter(AssaultState::size),
			Codec.INT.fieldOf("to_come").forGetter(AssaultState::toCome),
			UUIDUtil.CODEC.listOf().fieldOf("alive").forGetter(AssaultState::alive),
			Chiefs.CODEC.fieldOf("chiefs").forGetter(AssaultState::chiefs),
			Codec.FLOAT.fieldOf("shield").forGetter(AssaultState::shield),
			Codec.INT.fieldOf("generator").forGetter(AssaultState::generator),
			Codec.INT.fieldOf("gone").forGetter(AssaultState::gone),
			Codec.BOOL.fieldOf("open").forGetter(AssaultState::open),
			Codec.LONG.fieldOf("posts").forGetter(AssaultState::posts),
			EnergyReserve.CODEC.fieldOf("reserve").forGetter(AssaultState::reserve),
			BlockPos.CODEC.listOf().fieldOf("ships").forGetter(AssaultState::ships)).apply(i, AssaultState::new));

	public boolean has(UUID one) {
		return alive.contains(one) || chiefs.has(one);
	}
}
