package com.mcumod.core.suit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;

/**
 * What a suit that goes on its own has been told to do: one thing at a time, saved with it.
 *
 * @param place    where it stands guard, or goes
 * @param whom     whom it follows, joins or fights
 * @param distance how far from them it stays
 * @param order    when it was asked for out loud, in game time, or 0: such a suit goes home by itself once it is done
 * @param until    when a suit that was called with others goes home, in game time, or 0
 * @param loose    it stands guard only because it has nothing better to do: nobody posted it there
 */
public record SuitTask(Kind kind, Vec3 place, Optional<UUID> whom, double distance, long order, long until, boolean loose) {

	public enum Kind implements StringRepresentable {
		/** Stays there, and fights what comes near. The one it always comes back to. */
		GUARD("guard"),
		/** Goes wherever somebody goes, and fights what comes near. */
		FOLLOW("follow"),
		/** Goes up to somebody, then stands guard there. */
		COME("come"),
		/** Goes to that place, then stands guard there. */
		GO("go"),
		/** Fights somebody until they are dead, wherever they go, then stands guard there. */
		ATTACK("attack"),
		/** Goes back to its station. */
		HOME("home"),
		/** Goes up to somebody, and closes on them. */
		WEAR("wear");

		private final String id;

		Kind(String id) {
			this.id = id;
		}

		/** Whether it takes on what comes near meanwhile. */
		public boolean isWatchful() {
			return this == GUARD || this == FOLLOW;
		}

		@Override
		public String getSerializedName() {
			return id;
		}
	}

	/** What it is busy with at this moment, for whoever has it before their eyes. */
	public enum Doing {
		/** There is nobody to do anything, or no telling. */
		NOTHING, GUARD, FOLLOW, MOVE, FIGHT, EMPTY
	}

	public static final Codec<SuitTask> CODEC = RecordCodecBuilder.create(i -> i.group(
			StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(SuitTask::kind),
			Vec3.CODEC.optionalFieldOf("place", Vec3.ZERO).forGetter(SuitTask::place),
			UUIDUtil.CODEC.optionalFieldOf("whom").forGetter(SuitTask::whom),
			Codec.DOUBLE.optionalFieldOf("distance", 0.0).forGetter(SuitTask::distance),
			Codec.LONG.optionalFieldOf("order", 0L).forGetter(SuitTask::order),
			Codec.LONG.optionalFieldOf("until", 0L).forGetter(SuitTask::until),
			Codec.BOOL.optionalFieldOf("loose", false).forGetter(SuitTask::loose)).apply(i, SuitTask::new));

	private SuitTask(Kind kind, Vec3 place, Optional<UUID> whom, double distance) {
		this(kind, place, whom, distance, 0, 0, false);
	}

	/** The same as an order given out loud at that time: once it is over, the suit goes home by itself. */
	public SuitTask ordered(long time) {
		return new SuitTask(kind, place, whom, distance, Math.max(1, time), 0, false);
	}

	/** The same for a suit that came with others, until that time: nobody gave it an order of its own. */
	public SuitTask called(long until) {
		return new SuitTask(kind, place, whom, distance, 0, Math.max(1, until), false);
	}

	public boolean isOrdered() {
		return order > 0;
	}

	public boolean isCalled() {
		return until > 0;
	}

	/** It was asked for, one way or the other: once that is over it does not stay there. */
	public boolean goesHome() {
		return isOrdered() || isCalled();
	}

	public static SuitTask guard(Vec3 place) {
		return new SuitTask(Kind.GUARD, place, Optional.empty(), 0);
	}

	/** On guard there too, but only until somebody has a use for it. */
	public static SuitTask idle(Vec3 place) {
		return new SuitTask(Kind.GUARD, place, Optional.empty(), 0, 0, 0, true);
	}

	public static SuitTask follow(UUID whom, double distance) {
		return new SuitTask(Kind.FOLLOW, Vec3.ZERO, Optional.of(whom), distance);
	}

	public static SuitTask come(UUID whom) {
		return new SuitTask(Kind.COME, Vec3.ZERO, Optional.of(whom), 0);
	}

	public static SuitTask go(Vec3 place) {
		return new SuitTask(Kind.GO, place, Optional.empty(), 0);
	}

	public static SuitTask attack(UUID whom) {
		return new SuitTask(Kind.ATTACK, Vec3.ZERO, Optional.of(whom), 0);
	}

	public static SuitTask home() {
		return new SuitTask(Kind.HOME, Vec3.ZERO, Optional.empty(), 0);
	}

	public static SuitTask wear(UUID whom) {
		return new SuitTask(Kind.WEAR, Vec3.ZERO, Optional.of(whom), 0);
	}
}
