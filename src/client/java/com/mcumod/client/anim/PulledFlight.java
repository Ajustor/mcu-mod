package com.mcumod.client.anim;

import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The body of whoever flies behind a weapon of Thor: it goes first, at the end of an arm stretched out the way they
 * go. Hanging still they are upright, like any other flyer. {@link BodyAnim} does the gliding from one to the other.
 */
public final class PulledFlight {

	/** Degrees the weapon turns in the fist: almost in line with the arm, which is still seen holding it. */
	public static final float TURNS = 75f;
	/** Blocks a tick from which it pulls with all its strength: half the pace of a level flight. */
	private static final float FULL = 0.27f;
	/** Blocks a tick: faster than on foot, and than straight up without a sprint. */
	private static final double GOES = 0.3, RISES = 0.45;

	private PulledFlight() {
	}

	/** The arm the weapon pulls, or null for whoever does not fly that way. */
	static HumanoidArm arm(Player player) {
		if (!HoverFlight.isPulled(player) || !BodyAnim.flies(player) || player.onGround() || player.isPassenger()) return null;
		InteractionHand hand = ThorAbilities.hand(player);
		if (hand == null) return null;
		return hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
	}

	/** Under way, and no longer only rising above where they stood. */
	static boolean goes(Player player) {
		double x = player.getX() - player.xo, y = player.getY() - player.yo, z = player.getZ() - player.zo;
		return arm(player) != null && (x * x + z * z > GOES * GOES || x * x + y * y + z * z > RISES * RISES);
	}

	/** Right is positive, so that going from one arm to the other passes through none. */
	static int side(HumanoidArm arm) {
		return arm == HumanoidArm.RIGHT ? 1 : -1;
	}

	static float share(float pull, HumanoidArm arm) {
		return Math.max(0f, pull * side(arm));
	}

	/** From 0 hanging in the air to 1. Nothing pulls backwards: it is then only carried. {@code moves} is seen from the body, which faces +z. */
	static float pull(Vec3 moves) {
		double pace = moves.length();
		if (pace < 1.0E-3) return 0f;
		double back = Math.clamp(1 + Math.min(0, moves.z / pace) / 0.7, 0, 1);
		return (float) (Mth.smoothstep((float) Math.min(1, pace / FULL)) * back);
	}

	/** From where that arm hangs to the way they go, whatever the lean of the body it is part of (degrees). */
	static void stretch(HumanoidArm arm, float[] to, Vec3 moves, float lean, float pull) {
		stretch(side(arm), to, moves.x, moves.y, moves.z, lean, share(pull, arm));
	}

	static void stretch(int side, float[] to, double x, double y, double z, float lean, float share) {
		if (share <= 0f) return;
		double level = Math.sqrt(x * x + z * z);
		float up = (float) Math.toDegrees(Math.atan2(level, y)); // 0 straight up, 180 straight down
		float turn = Mth.clamp((up - lean - 180f) * Mth.DEG_TO_RAD, -3.2f, 0.1f);
		// Out to its own side it goes far, across the chest not much.
		float out = level < 1.0E-3 ? 0f : Mth.clamp((float) (Math.atan2(-x, Math.max(0, z)) * side * Math.min(1, level / FULL)), -0.5f, 1.2f);
		to[0] = Mth.lerp(share, to[0], turn);
		to[1] = Mth.lerp(share, to[1], out * side);
		to[2] = Mth.lerp(share, to[2], 0.1f * Mth.cos(turn) * side); // never into the head
	}

	/** In front of one's own eyes: further off than usual, and its head tipped forward. */
	public static void ahead(PoseStack pose, HumanoidArm arm, float pull) {
		pose.translate(0f, 0.08f * pull, -0.22f * pull);
		pose.translate(side(arm) * 0.56f, -0.52f, -0.72f);
		pose.rotateDegrees(Axis.XP, -30f * pull);
		pose.translate(side(arm) * -0.56f, 0.52f, 0.72f);
	}
}
