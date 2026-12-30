package com.mcumod.client.render;

import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.OwnSight;
import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.client.anim.SuitLimbs;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.entity.HumanoidArm;

/**
 * What the game leaves out of the first person: it only draws an arm with nothing in it, and only the main one. The other arms that fire
 * ({@link OwnWeapons}) are drawn here the way it draws that one, so with whatever they wear; then what a suit has out beside the body.
 */
public final class OwnWeaponsView {

	/** How far down an arm that is not up yet is, for the longest of what the nanites make to be out of the screen. */
	private static final float DOWN = 1.5f;

	/** The game's own way to draw an arm. */
	public interface Arm {
		void submit(PoseStack pose, SubmitNodeCollector collector, int light, float lowered, float swing, HumanoidArm arm, PlayerRenderState player);
	}

	private OwnWeaponsView() {
	}

	/** @param pose that of the hands, once the game has drawn what it draws */
	public static void submit(PoseStack pose, SubmitNodeCollector collector, PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, float partial, Arm drawing) {
		LocalPlayer me = Minecraft.getInstance().player;
		if (me == null || player.avatarRenderState == null) return;
		OwnWeapons.swayed(pose);
		if (hands.isScoping || player.avatarRenderState.isInvisible) return;
		int light = player.avatarRenderState.lightCoords;
		for (int side = -1; side <= 1; side += 2) {
			float up = OwnWeapons.raised(side, partial);
			if (up <= 0f || OwnWeapons.isDrawn(side)) continue;
			HumanoidArm arm = side < 0 ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
			// A blow given with that hand is one it shows, be there something in it or not.
			boolean strikes = hands.attackHand != null && hands.attackHand.asArm(me.getMainArm()) == arm;
			pose.pushPose();
			drawing.submit(pose, collector, light, DOWN * (1f - up), strikes ? player.avatarRenderState.swingAnimation : 0f, arm, player);
			pose.popPose();
		}
		// From the space of the models, upside down, to that of the camera.
		pose.pushPose();
		pose.scale(-1f, -1f, 1f);
		pose.translate(0f, OwnSight.EYES / 16f, 0f);
		SuitLimbsLayer.renderOwn(SuitLimbs.extract(me, partial), pose, collector, light);
		com.mcumod.client.render.octopus.OwnArms.submit(me, pose, collector, light, partial);
		pose.translate(0f, 0f, -OwnSight.STAGE);
		SuitArmorRenderer.renderOwn(me, BodyAnim.tool(me, partial), pose, collector, light);
		pose.popPose();
	}
}
