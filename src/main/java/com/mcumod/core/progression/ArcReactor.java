package com.mcumod.core.progression;

import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import net.minecraft.world.entity.player.Player;

/**
 * The reactors of Tony Stark, each made out of the one before. The order is the save format: only add at the end.
 *
 * <p>The energy gauge stays the same; a better reactor gives more for each part of it, which comes to a bigger store
 * filling up faster.
 */
public enum ArcReactor {

	/** Out of a cave, with a box of scraps. */
	PALLADIUM("arc_reactor", 1f, 0f, 0f),
	/** Cast anew in the workshop. */
	REFINED("arc_reactor_mark2", 1.35f, 0.1f, 0.1f),
	/** The element Howard Stark left to his son. */
	NEW_ELEMENT("arc_reactor_new_element", 1.8f, 0.2f, 0.2f),
	/** The housing of the Mark 50. */
	NANOTECH("arc_reactor_nanotech", 2.5f, 0.3f, 0.3f);

	private static final ArcReactor[] ALL = values();

	public final String id;
	/** Energy it gives, compared with the first one. */
	public final float output;
	/** Added to the damage of everything it powers. */
	public final float power;
	/** Heat it spares. */
	public final float cooling;

	ArcReactor(String id, float output, float power, float cooling) {
		this.id = id;
		this.output = output;
		this.power = power;
		this.cooling = cooling;
	}

	/** How many times less of the gauge everything takes, with that player's reactor and what was added to it. */
	public static float worth(Player player) {
		return player.getAttachedOrElse(McuAttachments.REACTOR_CELLS, ReactorCells.NONE).worth(of(player));
	}

	/** The one in the player's chest, the first one if there is none. */
	public static ArcReactor of(Player player) {
		if (!HeroPowers.has(player, HeroProfile.IRON_MAN)) return PALLADIUM;
		return ALL[Math.clamp(player.getAttachedOrElse(McuAttachments.ARC_REACTOR, 0), 0, ALL.length - 1)];
	}
}
