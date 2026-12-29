package com.mcumod.client.anim;

import com.mcumod.McuMod;
import com.mcumod.client.fx.CastFxHandler;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase3.ability.ReactorTaps;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** {@link ReactorTaps} as they are seen: on the body of anyone, and through one's own eyes. {@link BodyAnim} says when. */
public final class ReactorTapView {

	/** The same round light as that of a repulsor. */
	public static final RenderType HALO = RenderTypes.eyes(McuMod.id("textures/entity/glow.png"));
	public static final int LIGHT = 0xBFF6FF;
	/** The fist in the frame of the model of the arm, and the way from there to the shoulder. */
	private static final Vector3f FIST = new Vector3f(-0.4308f, 0.6784f, 0f), TO_SHOULDER = new Vector3f(0.1f, -0.995f, 0f);
	/** Before one's own eyes, for the right hand: off the reactor, on it, and where the arm comes from. */
	private static final Vector3f OWN_AWAY = new Vector3f(0.13f, -0.27f, -0.78f), OWN_ON = new Vector3f(0.03f, -0.4f, -0.6f), OWN_TO_SHOULDER = new Vector3f(0.8f, -0.42f, 0.42f);
	/** The reactor itself is below the screen: only its light comes up. */
	private static final Vec3 OWN_LIGHT = new Vec3(0, -0.52, -0.62);

	private ReactorTapView() {
	}

	/** One tick of them. @param age the tick before this one was {@code before} */
	static void tick(ClientLevel level, Player player, float before, float age) {
		if (before < ReactorTaps.FIRST && age >= ReactorTaps.FIRST) tap(level, player, false);
		if (before < ReactorTaps.SECOND && age >= ReactorTaps.SECOND) tap(level, player, true);
	}

	private static void tap(ClientLevel level, Player player, boolean last) {
		Vec3 chest = SuitPart.TORSO.place(player).add(Vec3.directionFromRotation(0f, player.yBodyRot).scale(0.3 * player.getScale()));
		DynamicLights.flash(chest, last ? 13 : 9, last ? 6 : 3);
		CastFxHandler.sound(level, player, SoundEvents.AMETHYST_BLOCK_HIT, 0.9f, last ? 1.7f : 1.3f);
		if (last) comesOut(level, player);
	}

	/** Everybody hears the nanites from their own game: the server does not know when the second tap is seen. */
	static void comesOut(ClientLevel level, Player player) {
		CastFxHandler.sound(level, player, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.9f);
	}

	/** Whatever the hand holds comes along to the chest. */
	static Gesture.Target arm(Player player, int age) {
		float[] to = ReactorTaps.arm(age);
		Gesture.Target target = new Gesture.Target().right(to[0], to[1], to[2]);
		return player.getMainArm() == HumanoidArm.LEFT ? target.mirrored() : target;
	}

	/** The light of the reactor, that much stronger: whiter, and all of it. */
	public static int brighten(int argb, float light) {
		int brighter = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			int now = argb >>> shift & 0xFF;
			brighter |= Math.round(now + (255 - now) * light) << shift;
		}
		return brighter;
	}

	/**
	 * First person: that hand alone, at the bottom of the screen.
	 *
	 * @param pose as the game gives it for that hand, nothing done yet
	 */
	public static void own(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidArm arm, float age, HammerSpinView.OwnArm hand) {
		float raised = ReactorTaps.raised(age), lit = ReactorTaps.light(age), side = arm == HumanoidArm.RIGHT ? 1f : -1f;
		if (raised > 0f) {
			Vector3f fist = OWN_AWAY.lerp(OWN_ON, ReactorTaps.touch(age), new Vector3f());
			pose.pushPose();
			pose.translate(fist.x * side, fist.y - 0.5f * (1f - raised), fist.z);
			pose.rotate(new Quaternionf().rotationTo(new Vector3f(TO_SHOULDER.x * side, TO_SHOULDER.y, TO_SHOULDER.z).normalize(),
					new Vector3f(OWN_TO_SHOULDER.x * side, OWN_TO_SHOULDER.y, OWN_TO_SHOULDER.z).normalize()));
			pose.translate(-FIST.x * side, -FIST.y, -FIST.z);
			hand.submit(pose);
			pose.popPose();
		}
		if (lit > 0f) RuneDisc.submit(collector.order(1), pose, HALO, OWN_LIGHT, new Vec3(0, 0, 1), 0.2 + 0.25 * lit, 0, RuneDisc.argb(LIGHT, lit));
	}

	/** What reaches that hand from the reactor under it. */
	public static int lit(int light, float age) {
		return LightCoordsUtil.lightCoordsWithEmission(light, Math.round(15 * ReactorTaps.light(age)));
	}
}
