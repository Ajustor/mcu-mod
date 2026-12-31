package com.mcumod.phases;

import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import java.util.Locale;
import java.util.function.Predicate;

/** When a power may be given up. */
public final class RenounceRules {

	/** Milliseconds the button that confirms does nothing for, once it is shown: no double click reaches it. */
	public static final int ARMED_AFTER = 1000;

	/** What keeps one from giving a power up, the first to be told first. */
	public enum Obstacle {
		FIGHTING, ASTRAL, SYNTHETIC, MIRROR, HELD, RIDING, CARRYING, ARRIVING, SUIT, AIR;

		/** A suit is only in the way of the reactor it runs on, or brings; only a sorcerer opens the way out of the Mirror Dimension. */
		boolean concerns(String path) {
			return switch (this) {
				case SUIT -> path.equals(HeroProfile.IRON_MAN);
				case MIRROR -> path.equals(MysticAbilities.PATH);
				default -> true;
			};
		}

		public String key() {
			return "screen.mcu.renounce_not." + name().toLowerCase(Locale.ROOT);
		}
	}

	private RenounceRules() {
	}

	/** The first that is there and matters for that power, or null. */
	static Obstacle first(String path, Predicate<Obstacle> there) {
		for (Obstacle one : Obstacle.values()) if (one.concerns(path) && there.test(one)) return one;
		return null;
	}

	/** @param shown milliseconds since the question was asked */
	public static boolean isArmed(long shown) {
		return shown >= ARMED_AFTER;
	}
}
