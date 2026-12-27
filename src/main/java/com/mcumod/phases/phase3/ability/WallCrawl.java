package com.mcumod.phases.phase3.ability;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * Hands and feet of Spider-Man stick to walls and ceilings. Whoever moves decides, like for any other step: the
 * player's own game takes hold and lets go, the server checks that there is something to hold on to.
 */
public final class WallCrawl {

	public static final int NONE = 0, WALL = 1, CEILING = 2;
	/** Not a surface: hanging from a web by the feet. */
	public static final int HEAD_DOWN = 3;
	private static final double SPEED = 0.24;
	/** The server sees the player a little late. */
	private static final double LENIENT = 0.6;
	/** A hand has to touch; the legs of the Iron Spider hold on from a little further. */
	private static final double HAND = 0.08, LEG = 0.4;

	/** What the player of this very game holds on to. Always {@link #NONE} on a dedicated server. */
	public static int own = NONE;

	private WallCrawl() {
	}

	/** Free to take hold of something. */
	public static boolean able(Player player) {
		return HeroPowers.has(player, SpiderAbilities.PATH) && !HeroPowers.profile(player).transformed() && player.isAlive() && !player.isSpectator()
				&& !player.getAbilities().flying && !player.onGround() && !player.isInWater() && !player.isPassenger()
				&& !player.isFallFlying() && !player.isSleeping() && !player.hasAttached(McuAttachments.WEB_LINE)
				&& PymSize.of(player) == PymSize.NORMAL;
	}

	/** What there is within reach: a wall first, else a ceiling. */
	public static int surface(Player player, double reach) {
		AABB body = player.getBoundingBox();
		if (!player.level().noCollision(player, body.inflate(reach, -0.01, reach))) return WALL;
		return player.level().noCollision(player, body.expandTowards(0, reach, 0)) ? NONE : CEILING;
	}

	/** How far from a surface this player can hold on to it. */
	public static double reach(Player player) {
		return IronSpider.legs(player) ? LEG : HAND;
	}

	/** Read by the game's own climbing, as for a ladder. */
	public static boolean holds(LivingEntity entity) {
		if (!(entity instanceof Player player)) return false;
		int grip = known(player);
		return grip == WALL || grip == CEILING;
	}

	/** On a ceiling or at the end of a line, feet above the head. */
	public static boolean isHeadDown(LivingEntity entity) {
		return entity instanceof Player player && known(player) >= CEILING;
	}

	/** One's own game knows before the server. */
	public static int known(Player player) {
		return player.isLocalPlayer() ? own : grip(player);
	}

	/** Up when moving against the wall, down when looking down or sneaking, and still otherwise. */
	public static double climb(LivingEntity body, double speed) {
		if (body.isShiftKeyDown()) return -SPEED;
		if (body.horizontalCollision) return body.getXRot() > 50 ? -SPEED : SPEED;
		return Math.max(0, speed);
	}

	public static int grip(Player player) {
		return player.getAttachedOrElse(McuAttachments.WALL_GRIP, NONE);
	}

	public static void ask(ServerPlayer player, int surface) {
		if (surface == HEAD_DOWN) {
			set(player, player.hasAttached(McuAttachments.WEB_LINE) ? HEAD_DOWN : NONE);
			return;
		}
		if (surface != NONE && WebWings.glides(player)) player.stopFallFlying();
		boolean held = surface != NONE && able(player) && surface(player, LENIENT + reach(player)) != NONE;
		set(player, held ? Math.clamp(surface, WALL, CEILING) : NONE);
	}

	/** Every tick. */
	static void update(ServerPlayer player) {
		if (grip(player) == NONE || grip(player) == HEAD_DOWN && player.hasAttached(McuAttachments.WEB_LINE)) return;
		if (!able(player) || surface(player, LENIENT + reach(player)) == NONE) {
			set(player, NONE);
			return;
		}
		player.resetFallDistance();
		player.connection.resetFlyingTicks(); // holding still up there is not cheating
	}

	private static void set(ServerPlayer player, int grip) {
		if (grip(player) == grip) return;
		player.setAttached(McuAttachments.WALL_GRIP, grip);
		player.refreshDimensions(); // where the eyes are
	}
}
