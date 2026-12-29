package com.mcumod.client.render;

import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.MatterView;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase3.ability.NanoSuit;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.Player;

/** The outer layer of a skin stands further out than what is seen in the holes of the nanites: it goes from the limbs that have some. */
public final class NanoHoles {

	private NanoHoles() {
	}

	/** Once it is known whether the helmet is on. */
	public static void bare(Player player, AvatarRenderState state) {
		if (state.getData(McuRenderData.NANO_COVER) == null) return;
		if (state.getDataOrDefault(McuRenderData.HELMET, 1f) >= 1f) state.showHat &= !on(player, SuitPart.HELMET);
		state.showJacket &= !on(player, SuitPart.TORSO);
		state.showRightSleeve &= !onArm(player, true);
		state.showLeftSleeve &= !onArm(player, false);
		boolean legs = on(player, SuitPart.LEGS) || on(player, SuitPart.BOOTS);
		state.showRightPants &= !legs;
		state.showLeftPants &= !legs;
	}

	/** The same for one's own arm. */
	public static boolean onArm(Player player, boolean right) {
		return on(player, right ? SuitPart.RIGHT_ARM : SuitPart.LEFT_ARM) || on(player, right ? SuitPart.RIGHT_GLOVE : SuitPart.LEFT_GLOVE);
	}

	private static boolean on(Player player, SuitPart part) {
		return MatterView.cover(player, part, 1f) < 1f && NanoSuit.worn(player).contains(part) && BodyAnim.nano(player, part, 1f) > 0f;
	}
}
