package com.mcumod.phases.phase2.entity;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.suit.PodFall;
import com.mcumod.phases.phase3.ability.WallCrawl;
import com.mcumod.phases.phase3.ability.WebWings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Where the pod of the Mark VII can shut on somebody, and how: on their feet, in a fall, or not at all, and then the suit is simply put on. */
final class PodReach {

	/** Blocks behind the back where the suit opens, then where the pod is; how much room each takes. */
	private static final double SUIT = 1.1, POD = 2.1, WIDE = 1.1, TALL = 1.9;
	/** What a player falls with no matter what, once the air is thick around them. */
	private static final double SLOW = 0.01;

	private PodReach() {
	}

	/** Their body can be held straight. */
	static boolean isFree(Player player) {
		return !player.isPassenger() && !player.isSleeping() && !player.isFallFlying() && !player.isVisuallySwimming() && !player.isVisuallyCrawling() && !player.isSpectator() && !WallCrawl.holds(player);
	}

	/** Nothing is in the way behind them, or above their back in a fall. The server only knows for sure where they look. */
	static boolean hasRoom(Player player, boolean falling) {
		Vec3 back = falling ? new Vec3(0, 1, 0) : Vec3.directionFromRotation(0f, player.getYRot()).scale(-1), middle = player.position().add(0, falling ? 0.9 : 0.35 + TALL / 2, 0);
		for (double away : new double[]{SUIT, POD}) {
			if (!player.level().noCollision(player, AABB.ofSize(middle.add(back.scale(away)), WIDE, falling ? WIDE : TALL, WIDE))) return false;
		}
		return true;
	}

	/** Touches something that ends a fall, or is carried by something. */
	static boolean isHeld(Player player) {
		return player.onGround() || player.isInWater() || player.isInLava() || player.getAbilities().flying || !isFree(player);
	}

	/** The pace at which it has to shut on them in their fall, or 0 if they are not in one that is long enough. */
	static float fall(Player player) {
		if (isHeld(player) || player.onClimbable() || player.hasEffect(MobEffects.LEVITATION) || player.getAttached(McuAttachments.WEB_LINE) != null || WebWings.glides(player)) return 0f;
		return PodFall.pace(air(player), speed(player), gravity(player));
	}

	private static double speed(Player player) {
		return -player.getKnownMovement().y;
	}

	private static double gravity(Player player) {
		return player.hasEffect(MobEffects.SLOW_FALLING) ? Math.min(player.getGravity(), SLOW) : player.getGravity();
	}

	/** Ticks a pod may take to catch up with them in their fall, see {@link PodFall#spare}. */
	static int spare(Player player) {
		return PodFall.spare(air(player), speed(player), gravity(player));
	}

	/** Blocks they fall in so many ticks. */
	static double fallen(Player player, int ticks) {
		return PodFall.blocks(ticks, speed(player), gravity(player));
	}

	/** They are in one, and it can shut on them there. */
	static boolean falls(Player player) {
		return isFree(player) && fall(player) > 0f && hasRoom(player, true);
	}

	/** Blocks of nothing below them: water ends it as well. */
	private static double air(Player player) {
		double air = -Entity.collideBoundingBox(player, new Vec3(0, -PodFall.DEEP, 0), player.getBoundingBox(), player.level(), java.util.List.of()).y;
		BlockPos.MutableBlockPos at = player.blockPosition().mutable();
		for (double depth = player.getY() - at.getY(); depth < air; depth++) {
			if (!player.level().getFluidState(at).isEmpty()) return depth;
			at.move(0, -1, 0);
		}
		return air;
	}
}
