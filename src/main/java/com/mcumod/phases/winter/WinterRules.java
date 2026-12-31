package com.mcumod.phases.winter;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The numbers of the Winter Soldier, of himself and of whoever has his serum. */
public final class WinterRules {

	// ------------------------------------------------------------------------------------------------ himself
	/** Times he shows himself before he comes for good, and how far from whom he looks at. */
	public static final int SHOWS = 3;
	public static final double NEAR = 24, FAR = 38;
	/** Ticks he stays in the distance; ticks he has to be looked at, and how straight; and how close nobody gets. */
	public static final int STAYS = 1200, SEEN = 14;
	public static final double LOOKED_AT = 0.985, TOO_CLOSE = 13;
	/** Ticks between two of these, whether he was seen or not; and before he comes again to somebody he got away from. */
	public static final int BETWEEN = 1800, UNSEEN = 600, AGAIN = 3600;
	/** Ticks on his knees; and between the warning and himself. */
	public static final int KNEELS = 700, WARNS = 100;

	// ------------------------------------------------------------------------------------------------ his serum
	/** The gauge: for a blow given, for one taken; ticks of calm before it falls, and by how much each tick. */
	public static final float FULL = 100, GIVEN = 11, TAKEN = 8, CAUGHT = 18, FALLS = 0.35f;
	public static final int CALM = 80;
	/** At its fullest: what is added to the blows given, and to those taken. */
	public static final float HARDER = 0.25f, FRAILER = 0.15f;
	/** What is left of all this against a player. */
	public static final float PLAYERS = 0.5f;
	public static final float FIST = 8, HURL = 6, KNIFE = 5, QUAKE = 6, QUAKE_MORE = 5;
	public static final double FIST_REACH = 3.4, QUAKE_REACH = 4;
	/** Ticks a hand stays open for what is thrown at it; ticks a shield is of no use after the fist. */
	public static final int CATCH = 18, STUNNED = 100;
	public static final float MOST_SENT_BACK = 20;
	/** In the smoke: how long, and what the first blow out of it is worth. From behind, the ghost always strikes harder. */
	public static final int SMOKE = 80, SMOKE_MORE = 20;
	public static final float FIRST = 1.8f, BEHIND = 1.25f;
	/** What is left of cold and falls for whoever slept in ice. */
	public static final float COLD = 0.3f;

	private WinterRules() {
	}

	public static double health(int players) {
		return 240 + 110 * (Math.max(1, players) - 1);
	}

	/** Whether he has been seen enough, or somebody comes too close. */
	public static boolean goes(int seen, double far) {
		return seen >= SEEN || far < TOO_CLOSE;
	}

	/** @param share of the gauge, 0 to 1 */
	public static float given(float share) {
		return 1 + HARDER * share;
	}

	public static float taken(float share) {
		return 1 + FRAILER * share;
	}

	/** One more tick: it only falls once they have been left alone for a while. */
	public static float falls(float gauge, long calm, boolean slowly) {
		return calm < CALM ? gauge : Math.max(0, gauge - (slowly ? FALLS / 2 : FALLS));
	}

	public static float rises(float gauge, float by) {
		return Math.min(FULL, gauge + by);
	}

	public static float quake(float share) {
		return QUAKE + QUAKE_MORE * share;
	}

	/** @param rank in striking wide */
	public static double quakeReach(int rank) {
		return QUAKE_REACH + 0.5 * rank;
	}

	public static int smoke(int rank) {
		return SMOKE + SMOKE_MORE * rank;
	}

	/** What a caught shot does to whoever sent it. */
	public static float sentBack(float damage) {
		return Math.min(MOST_SENT_BACK, damage * 1.2f);
	}

	/** Whether a blow from there comes from behind somebody who looks that way. Everything flat, of any length. */
	public static boolean isBehind(double lookX, double lookZ, double toStrikerX, double toStrikerZ) {
		double long1 = Math.hypot(lookX, lookZ), long2 = Math.hypot(toStrikerX, toStrikerZ);
		return long1 > 1.0e-4 && long2 > 1.0e-4 && (lookX * toStrikerX + lookZ * toStrikerZ) / (long1 * long2) < -0.35;
	}

	/** A shield, held up by whoever holds it, is of no use for a while. */
	public static boolean breakGuard(LivingEntity one) {
		if (!one.isBlocking()) return false;
		ItemStack held = one.getUseItem().copy();
		one.stopUsingItem();
		if (one instanceof Player player) player.getCooldowns().addCooldown(held, STUNNED);
		return true;
	}
}
