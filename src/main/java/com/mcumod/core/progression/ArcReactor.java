package com.mcumod.core.progression;

import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import java.util.Collection;
import java.util.function.Function;
import net.minecraft.world.entity.player.Player;

/**
 * The reactors of Tony Stark, each made out of the one before. The order is the save format: only add at the end.
 *
 * <p>The energy gauge stays the same; a better reactor gives more for each part of it, which comes to a bigger store
 * filling up faster.
 */
public enum ArcReactor {

	/** Out of a cave, with a box of scraps. */
	PALLADIUM("arc_reactor", 5f, 1200, 0f, 0f),
	/** Cast anew in the workshop. */
	REFINED("arc_reactor_mark2", 9.5f, 800, 0.1f, 0.1f),
	/** The element Howard Stark left to his son. */
	NEW_ELEMENT("arc_reactor_new_element", 19f, 500, 0.2f, 0.2f),
	/** The housing of the Mark 50. */
	NANOTECH("arc_reactor_nanotech", 38f, 300, 0.3f, 0.3f);

	private static final ArcReactor[] ALL = values();

	/** The one in the suit that player wears, or null. The suits say. */
	public static Function<Player, ArcReactor> suit = player -> null;

	public final String id;
	/** Energy it gives: everything takes that many times less of the gauge. */
	public final float output;
	/** Ticks to fill an empty gauge again on the ground, in a suit. */
	public final int fill;
	/** Added to the damage of everything it powers. */
	public final float power;
	/** Heat it spares. */
	public final float cooling;

	ArcReactor(String id, float output, int fill, float power, float cooling) {
		this.id = id;
		this.output = output;
		this.fill = fill;
		this.power = power;
		this.cooling = cooling;
	}

	/** By its place in the save format. */
	public static ArcReactor at(int index) {
		return ALL[Math.clamp(index, 0, ALL.length - 1)];
	}

	/** How many times less of the gauge everything takes, with what powers that player: whichever goes further, never both. */
	public static float worth(Player player) {
		ArcReactor own = inChest(player), suit = inSuit(player);
		ReactorCells cells = player.getAttachedOrElse(McuAttachments.REACTOR_CELLS, ReactorCells.NONE);
		return own == null && suit == null ? cells.worth(PALLADIUM) : worth(own, cells, suit);
	}

	/** @param cells what was added to the one in the chest, which does nothing for that of a suit */
	static float worth(ArcReactor own, ReactorCells cells, ArcReactor suit) {
		return Math.max(own == null ? 0 : cells.worth(own), suit == null ? 0 : ReactorCells.NONE.worth(suit));
	}

	/** The one that powers all they do: in their chest or in the suit they wear, the best of the two. The first one if there is none. */
	public static ArcReactor of(Player player) {
		ArcReactor best = best(inChest(player), inSuit(player));
		return best == null ? PALLADIUM : best;
	}

	/** The one in the player's own chest, or null: what they have to take out, and what the nanites live in. */
	public static ArcReactor inChest(Player player) {
		return HeroPowers.profile(player).ironMan() ? at(player.getAttachedOrElse(McuAttachments.ARC_REACTOR, 0)) : null;
	}

	/** The one in the suit they wear, theirs or not, or null. */
	public static ArcReactor inSuit(Player player) {
		return suit.apply(player);
	}

	/** Either may be null. */
	public static ArcReactor best(ArcReactor one, ArcReactor other) {
		return one == null || other != null && other.compareTo(one) > 0 ? other : one;
	}

	/**
	 * Whether the reactor of a suit gives its path back to somebody who has none in the chest.
	 *
	 * @param followed  they had that path once: a suit teaches nothing
	 * @param suit      the one in what they wear, or null
	 * @param synthetic their mind is in a body that was built
	 * @param paths     those they have now
	 */
	static boolean reopens(boolean followed, ArcReactor suit, boolean synthetic, Collection<String> paths) {
		return followed && suit != null && !synthetic && PathConflicts.between(paths, HeroProfile.IRON_MAN).isEmpty();
	}
}
