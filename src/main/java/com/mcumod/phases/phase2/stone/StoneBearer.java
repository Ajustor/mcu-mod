package com.mcumod.phases.phase2.stone;

import com.mcumod.phases.phase2.synth.VisionStone;
import net.minecraft.world.entity.player.Player;

/** Who can let out all that a stone does: with the Infinity Gauntlet on, or that of the Mark 85; and Vision for the one he lives by. */
public final class StoneBearer {

	private StoneBearer() {
	}

	/** Known by both sides. */
	public static boolean bears(Player player, InfinityStone stone) {
		return InfinityGauntletItem.wears(player, stone) || stone == InfinityStone.MIND && VisionStone.has(player);
	}
}
