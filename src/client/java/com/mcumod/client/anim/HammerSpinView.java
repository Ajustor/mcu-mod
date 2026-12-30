package com.mcumod.client.anim;

import com.mcumod.McuMod;
import com.mcumod.client.fx.HammerSpinFx;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.phases.phase1.ability.HammerSpin;
import com.mcumod.phases.phase1.ability.SpinMotion;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * {@link HammerSpin} as it is seen. The arm stays out to the side and the hammer turns round the end of its strap, which never
 * leaves the fist. The place of the hammer is worked out from the time alone, so it moves as smoothly as the game draws. What
 * the server says next (the button was released) carries on from what is on the screen, never from somewhere else.
 */
public final class HammerSpinView {

	private static final RenderType BLUR = RenderTypes.entityTranslucent(McuMod.id("textures/entity/dormammu/plain.png"));
	private static final int BLUR_COLOR = 0xC4CBD6, SECTORS = 48;
	/** The end of the strap, where the item is held. In the frame the item is drawn in, before its own display transform. */
	private static final Vector3f STRAP = new Vector3f(0f, -0.16f, 0.0625f), OWN_STRAP = new Vector3f(0.0625f, -0.17f, 0.01f);
	/** From there to both sides of the head, in blocks. */
	private static final float HEAD_NEAR = 0.61f, HEAD_FAR = 0.93f, OWN_NEAR = 0.49f, OWN_FAR = 0.74f;
	/** The circle is a little open towards the front: it would be a mere line for whoever stands there. */
	private static final float OPEN = 20f, OWN_OPEN = 25f;
	/** Where one sees one's own fist: far enough to the side for the hammer to stay off what is aimed at. */
	private static final Vector3f OWN_FIST = new Vector3f(0.75f, -0.35f, -1.25f);
	/** Where vanilla holds an item in first person, and how low it starts from when it is taken out. */
	private static final Vector3f OWN_HAND = new Vector3f(0.56f, -0.52f, -0.72f);
	private static final float OWN_RISE = 0.6f;
	/** The fist in the frame of the model of the arm, and the way from there to the shoulder. */
	private static final Vector3f FIST = new Vector3f(-0.4308f, 0.6784f, 0f), TO_SHOULDER = new Vector3f(0.1f, -0.995f, 0f), OWN_TO_SHOULDER = new Vector3f(-0.1f, -0.6f, 0.9f);
	private static final float RAISES = 0.2f;
	/** Ticks of a gesture that are seen whatever happens: one turn, with the end of it. */
	private static final int AT_LEAST = 8;

	private static final Map<Player, HammerSpinView> ALL = new WeakHashMap<>();

	private HammerSpin.Spin known;
	private SpinMotion motion = SpinMotion.REST;
	private double age;
	private boolean offHand;
	/** How far the arm is raised, 0 to 1. */
	private float now, before;
	/** A mere gesture gives way to the flight it began: how far the arm was raised then, and where the hammer was. */
	private boolean yields;
	private float raisedThen, angleThen;

	/**
	 * What to draw on one frame.
	 *
	 * @param raised how far the hammer has gone from where it is held to where it turns
	 * @param angle  degrees from hanging down
	 * @param speed  share of the full speed
	 */
	public record Frame(HumanoidArm arm, float raised, float angle, float speed) {

		private float side() {
			return arm == HumanoidArm.RIGHT ? 1f : -1f;
		}
	}

	private HammerSpinView() {
	}

	public static void register() {
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			for (Player player : level.players()) {
				HammerSpin.Spin spin = player.getAttached(HammerSpin.SPIN);
				HammerSpinView view = spin == null ? ALL.get(player) : ALL.computeIfAbsent(player, p -> new HammerSpinView());
				if (view != null) view.tick(level, player, spin);
			}
		});
	}

	private void tick(ClientLevel level, Player player, HammerSpin.Spin spin) {
		before = now;
		age++;
		if (spin == null) {
			// The server may be done with it a little before it is seen to stop here, when the line wavers: it comes to rest all the same.
			if (known == null || !motion.isSlowing(age) || !player.getItemInHand(known.hand()).is(Phase1Items.MJOLNIR)) {
				known = null;
				if (!motion.isOver(age)) motion = SpinMotion.REST; // it has left the hand
			}
		} else if (!spin.equals(known)) {
			if (known == null || known.offHand() != spin.offHand() || motion == SpinMotion.REST) {
				motion = spin.motion();
				age = Math.max(0, level.getGameTime() - spin.since()); // already turning when this player came into sight
			} else {
				motion = yields ? new SpinMotion(0f, angle(1f), spin.motion().rises()) : motion.then(age, spin.motion().rises());
				age = 0;
			}
			known = spin;
			offHand = spin.offHand();
			yields = false;
		}
		if (!yields && isTurning() && known.isGesture() && age >= AT_LEAST && PulledFlight.goes(player)) {
			angleThen = angle(0f);
			raisedThen = Math.max(now, RAISES);
			yields = true;
		}
		boolean turns = isTurning();
		now += Mth.clamp((turns ? 1f : 0f) - now, -RAISES, RAISES);
		if (turns) HammerSpinFx.tick(level, player, head(player), centre(player), motion.speedAt(age));
		else if (now <= 0f && before <= 0f && spin == null) ALL.remove(player);
	}

	private boolean isTurning() {
		return known != null && !yields && !motion.isOver(age);
	}

	/** Degrees from hanging down, less than a turn. One that gives way rolls on to there while the arm leaves. */
	private float angle(float partial) {
		return yields ? Mth.lerp(Mth.clamp(Mth.lerp(partial, before, now) / raisedThen, 0f, 1f), 360f, angleThen) : (float) (motion.angleAt(age + partial) % 360);
	}

	/** Null when that player holds it like anything else. */
	public static Frame frame(Player player, float partial) {
		HammerSpinView view = ALL.get(player);
		if (view == null) return null;
		float raised = Mth.smoothstep(Mth.clamp(Mth.lerp(partial, view.before, view.now), 0f, 1f));
		InteractionHand hand = view.offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
		if (raised <= 0f || !player.getItemInHand(hand).is(Phase1Items.MJOLNIR)) return null;
		return new Frame(hand.asArm(player.getMainArm()), raised, view.angle(partial), view.motion.speedAt(view.age + partial));
	}

	/** What is left of the pull of the weapon in that arm: the one that spins it does not follow, though the body flies on. */
	public static float pullLeft(Frame frame, HumanoidArm arm, float pull) {
		return frame == null || frame.arm != arm ? pull : pull * (1f - frame.raised);
	}

	/** Whatever else the body does, that arm stays where the hammer turns. */
	static Gesture.Target arm(Player player, Gesture.Target target) {
		HammerSpinView view = ALL.get(player);
		if (view == null || !view.isTurning()) return target;
		boolean right = (player.getMainArm() == HumanoidArm.RIGHT) != view.offHand;
		return right ? target.right(-0.25f, 0f, 1.15f) : target.left(-0.25f, 0f, -1.15f);
	}

	/** Third person, just before the item is drawn in the hand. The arm may be anywhere: the circle stays upright beside the body. */
	public static void turn(PoseStack pose, SubmitNodeCollector collector, int light, Frame frame, ModelPart arm) {
		Quaternionf held = new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot).rotateX(-Mth.HALF_PI).rotateY(Mth.PI);
		Quaternionf hanging = held.conjugate().rotateY(OPEN * frame.side() * Mth.DEG_TO_RAD + Mth.PI);
		pose.translate(STRAP.x, STRAP.y, STRAP.z);
		pose.rotate(new Quaternionf().slerp(hanging, frame.raised));
		around(pose, collector, light, frame, HEAD_NEAR, HEAD_FAR);
		pose.translate(-STRAP.x, -STRAP.y, -STRAP.z);
	}

	/** Draws the player's own arm, given the frame of its model. */
	public interface OwnArm {
		void submit(PoseStack pose);
	}

	/**
	 * First person, just before the item is drawn.
	 *
	 * @param lowered how low the hand still is, as vanilla has already moved it
	 */
	public static void turnOwn(PoseStack pose, SubmitNodeCollector collector, int light, Frame frame, float lowered, OwnArm arm) {
		float side = frame.side();
		Vector3f strap = new Vector3f(OWN_STRAP.x * side, OWN_STRAP.y, OWN_STRAP.z);
		Vector3f fist = new Vector3f(OWN_FIST.x * side, OWN_FIST.y, OWN_FIST.z)
				.sub(OWN_HAND.x * side, OWN_HAND.y - OWN_RISE * lowered, OWN_HAND.z).sub(strap).mul(frame.raised).add(strap);
		pose.pushPose();
		pose.translate(fist.x, fist.y - 0.6f * Mth.square(1f - frame.raised), fist.z);
		pose.rotate(new Quaternionf().rotationTo(new Vector3f(TO_SHOULDER.x * side, TO_SHOULDER.y, TO_SHOULDER.z), new Vector3f(OWN_TO_SHOULDER.x * side, OWN_TO_SHOULDER.y, OWN_TO_SHOULDER.z)));
		pose.translate(-FIST.x * side, -FIST.y, -FIST.z);
		arm.submit(pose);
		pose.popPose();
		pose.translate(fist.x, fist.y, fist.z);
		pose.rotateDegrees(Axis.YP, OWN_OPEN * side * frame.raised);
		pose.rotateDegrees(Axis.XP, -180f * frame.raised);
		around(pose, collector, light, frame, OWN_NEAR, OWN_FAR);
		pose.translate(-strap.x, -strap.y, -strap.z);
	}

	/** From the strap, y towards the head when it hangs: over its top, the hammer goes forward. */
	private static void around(PoseStack pose, SubmitNodeCollector collector, int light, Frame frame, float near, float far) {
		float seen = Mth.smoothstep(Mth.clamp((frame.speed - 0.35f) / 0.65f, 0f, 1f)) * frame.raised;
		if (seen > 0.01f) blur(pose, collector, light, frame.angle * Mth.DEG_TO_RAD, near, far, seen);
		pose.rotateDegrees(Axis.XP, -frame.angle);
	}

	/** Where the head has just been: a ring that is stronger right behind it. */
	private static void blur(PoseStack pose, SubmitNodeCollector collector, int light, float angle, float near, float far, float seen) {
		collector.submitCustomGeometry(pose, BLUR, (p, vc) -> {
			for (int i = 0; i < SECTORS; i++) {
				float from = i / (float) SECTORS, to = (i + 1) / (float) SECTORS;
				int strong = blurred(from, seen), weak = blurred(to, seen);
				corner(p, vc, angle - from * Mth.TWO_PI, near, strong, light);
				corner(p, vc, angle - from * Mth.TWO_PI, far, strong, light);
				corner(p, vc, angle - to * Mth.TWO_PI, far, weak, light);
				corner(p, vc, angle - to * Mth.TWO_PI, near, weak, light);
			}
		});
	}

	/** @param behind share of a turn since the head was there */
	private static int blurred(float behind, float seen) {
		float tail = 1f - behind;
		return Math.round(255 * seen * (0.18f + 0.47f * tail * tail)) << 24 | BLUR_COLOR;
	}

	private static void corner(PoseStack.Pose pose, VertexConsumer vc, float angle, float radius, int argb, int light) {
		vc.addVertex(pose, 0f, radius * Mth.cos(angle), -radius * Mth.sin(angle)).setColor(argb).setUv(0.5f, 0.5f)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 1f, 0f, 0f);
	}

	// ------------------------------------------------------------------------------------------------ in the world

	private Vec3 centre(Player player) {
		Vec3 ahead = Vec3.directionFromRotation(0f, player.yBodyRot);
		double side = (player.getMainArm() == HumanoidArm.RIGHT) != offHand ? 0.85 : -0.85, scale = player.getScale();
		return player.position().add(new Vec3(-ahead.z * side, BodyAnim.HIPS, ahead.x * side).add(leaning(player, 0.1, player.getBbHeight() / scale * 0.58 - BodyAnim.HIPS)).scale(scale));
	}

	/** From the hips, along a body that lies down in flight. */
	private static Vec3 leaning(Player player, double ahead, double up) {
		double lean = Math.toRadians(BodyAnim.lean(player, 1f));
		return Vec3.directionFromRotation(0f, player.yBodyRot).scale(ahead * Math.cos(lean) + up * Math.sin(lean)).add(0, up * Math.cos(lean) - ahead * Math.sin(lean), 0);
	}

	private Vec3 head(Player player) {
		double angle = Math.toRadians(motion.angleAt(age)), far = 0.78 * player.getScale();
		return centre(player).add(leaning(player, -Math.sin(angle) * far, -Math.cos(angle) * far));
	}
}
