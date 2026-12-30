package com.mcumod.core.progression;

import com.mcumod.core.attachment.McuAttachments;
import java.util.Set;
import net.minecraft.world.entity.LivingEntity;

/** A mind in a body that was built. What was in the blood or in the chest stayed behind; what was learnt came along. */
public final class SyntheticBody {

	public static final int HUMAN = 0, VISION = 1, ULTRON = 2;
	/** Paths one follows with one's mind. */
	public static final Set<String> LEARNT = Set.of("mystic", "agent", "ant_man", "octopus", "loki");

	private SyntheticBody() {
	}

	/** Which one, {@link #HUMAN} for everybody else. Known by both sides. */
	public static int of(LivingEntity player) {
		return player.getAttachedOrElse(McuAttachments.SYNTHETIC, HUMAN);
	}

	public static boolean is(LivingEntity player) {
		return of(player) != HUMAN;
	}
}
