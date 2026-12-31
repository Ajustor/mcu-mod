package com.mcumod.client.anim;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.WebLine;
import com.mcumod.core.network.GripPayload;
import com.mcumod.phases.phase3.ability.SpiderTactics;
import com.mcumod.phases.phase3.ability.WallCrawl;
import com.mcumod.phases.phase3.ability.WebSwing;
import com.mcumod.phases.phase3.ability.WebWings;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Swinging and wall crawling of the player of this game, who like everybody owns their own movement. */
public final class SpiderMotion {

	private static final double SHORTEST = 2.5, CLIMB = 0.22;
	/** Nobody swings head down faster than that. */
	private static final double UPRIGHT = 0.75;
	/** Ticks before the hands stick again after a leap. */
	private static final int LEAP = 7;

	private static LocalPlayer body;
	private static WebLine line;
	private static double length;
	/** Hanging by the feet. */
	private static boolean headDown;
	/** Still carried by the last swing. */
	private static boolean coasting;
	/** Whom a kick is for, until it is over; and whether it has just reached them. */
	private static net.minecraft.world.entity.LivingEntity kicked;
	private static boolean touches;
	private static int free;
	private static boolean jumped;
	private static int trace;
	private static int told;

	private SpiderMotion() {
	}

	public static void register() {
		ClientTickEvents.START_CLIENT_TICK.register(mc -> {
			LocalPlayer player = mc.player;
			if (player == null) {
				WallCrawl.own = WallCrawl.NONE;
				body = null;
				return;
			}
			if (mc.isPaused()) return;
			if (player != body) { // joined, came back to life or changed worlds
				body = player;
				line = null;
				coasting = false;
				kicked = null;
				told = WallCrawl.own = WallCrawl.NONE;
			}
			boolean jump = mc.options.keyJump.isDown();
			boolean says = line != null || kicked != null || trace-- > 0;
			if (line != null || kicked != null) trace = 25;
			if (says) com.mcumod.McuMod.LOGGER.info("[kick] before {} at {} going {} ground {} web {} line {} kicked {} touches {}", player.tickCount, player.position(), player.getDeltaMovement(), player.onGround(), player.hasAttached(McuAttachments.WEB_LINE), line != null, kicked == null ? null : kicked.position(), touches);
			swing(mc, player, jump);
			if (says) com.mcumod.McuMod.LOGGER.info("[kick] after {} going {}", player.tickCount, player.getDeltaMovement());
			glide(player);
			crawl(mc, player, jump);
			WebWings.busy = free > 0 || line != null;
			jumped = jump;
		});
	}

	/**
	 * The key is up: the line is no more, without waiting for the server to say so. On a slow line he would swing on meanwhile,
	 * past whoever he means to kick.
	 */
	public static void letGo(LocalPlayer player) {
		com.mcumod.McuMod.LOGGER.info("[kick] lets go {}", player.tickCount);
		player.removeAttached(McuAttachments.WEB_LINE);
	}

	private static Vec3 wish(LocalPlayer player) {
		var keys = player.input.keyPresses;
		double ahead = (keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0), left = (keys.left() ? 1 : 0) - (keys.right() ? 1 : 0);
		if (ahead == 0 && left == 0) return Vec3.ZERO;
		Vec3 front = Vec3.directionFromRotation(0f, player.getYRot());
		return front.scale(ahead).add(new Vec3(front.z, 0, -front.x).scale(left)).normalize();
	}

	private static void swing(Minecraft mc, LocalPlayer player, boolean jump) {
		WebLine now = player.getAttached(McuAttachments.WEB_LINE);
		if (now != null && !now.world().equals(player.level().dimension().identifier().toString())) now = null;
		if (now != null) {
			if (!now.equals(line)) {
				length = now.length();
				headDown = WallCrawl.own == WallCrawl.CEILING;
			}
			// Going down the line one turns over, head first; climbing or a wide swing turns one back.
			double pace = player.getDeltaMovement().horizontalDistance(); // dropping straight down is no swing
			if (player.onGround() || jump || pace > UPRIGHT) headDown = false;
			else if (mc.options.keyShift.isDown() && pace < UPRIGHT * 0.7) headDown = true;
			// Up and down the line.
			if (jump) length = Math.max(SHORTEST, length - CLIMB);
			else if (mc.options.keyShift.isDown() && !player.onGround()) length = Math.min(now.length() + 8, length + CLIMB);
			player.setDeltaMovement(WebSwing.step(player.getDeltaMovement(), now.anchor().subtract(WebSwing.hands(player)), length, wish(player)));
			coasting = true;
		} else if (line != null) {
			// Let go: thrown where one looks, a little upwards.
			Vec3 look = player.getLookAngle(), kick = SpiderTactics.aims(player);
			if (kick != null) {
				player.setDeltaMovement(kick);
				kicked = SpiderTactics.ahead(player);
			} else if (!player.onGround()) player.setDeltaMovement(player.getDeltaMovement().add(look.x * 0.22, 0.28, look.z * 0.22));
		}
		line = now;
		land(player);
		if (now == null && coasting) {
			coasting = !player.onGround() && !player.isInWater() && !player.getAbilities().flying && !player.isFallFlying() && WallCrawl.own == WallCrawl.NONE;
			player.setDeltaMovement(player.getDeltaMovement().multiply(0.985, 0.99, 0.985));
			player.setDiscardFriction(coasting);
		} else if (now != null) {
			player.setDiscardFriction(true); // the air would stop a swing in half a second
		}
	}

	/** The kick stops on whoever it is for, and does not go through them while the server makes up its mind. */
	private static void land(LocalPlayer player) {
		if (kicked == null) return;
		Vec3 going = player.getDeltaMovement(), to = kicked.getBoundingBox().getCenter().subtract(player.getBoundingBox().getCenter());
		if (touches) {
			player.setDeltaMovement(-to.x * 0.2, 0.5, -to.z * 0.2);
		} else if (line == null && kicked.isAlive() && !player.onGround() && player.level() == kicked.level()) {
			if (!player.getBoundingBox().expandTowards(going).inflate(0.2).intersects(kicked.getBoundingBox())) return;
			double near = to.length();
			player.setDeltaMovement(to.scale(Math.max(0, near - 0.9) / Math.max(0.01, near)));
			touches = true;
			return;
		}
		touches = false;
		kicked = null;
	}

	/** The web wings brake; the first wall in the way is there to be held. */
	private static void glide(LocalPlayer player) {
		if (!WebWings.glides(player)) return;
		player.setDeltaMovement(WebWings.brake(player.getDeltaMovement()));
		if (!player.horizontalCollision || WallCrawl.surface(player, WallCrawl.reach(player)) != WallCrawl.WALL) return;
		player.stopFallFlying();
		WallCrawl.own = WallCrawl.WALL;
		free = 0;
	}

	private static void crawl(Minecraft mc, LocalPlayer player, boolean jump) {
		if (free > 0) free--;
		int grip = WallCrawl.own;
		double reach = WallCrawl.reach(player);
		if (line != null) {
			grip = headDown ? WallCrawl.HEAD_DOWN : WallCrawl.NONE;
		} else if (!WallCrawl.able(player)) {
			grip = WallCrawl.NONE;
		} else if (grip == WallCrawl.NONE) {
			// Takes hold only of a wall one moves against, and not on the way up: jumping on a step stays a jump.
			if (free == 0 && player.horizontalCollision && player.getDeltaMovement().y < 0.1 && !wish(player).equals(Vec3.ZERO)
					&& !mc.options.keyShift.isDown() && WallCrawl.surface(player, reach) == WallCrawl.WALL) grip = WallCrawl.WALL;
			// A ceiling: by jumping at it with the eyes on it.
			else if (free == 0 && jump && player.getXRot() < -45 && WallCrawl.surface(player, reach) == WallCrawl.CEILING) grip = WallCrawl.CEILING;
		} else {
			grip = grip == WallCrawl.HEAD_DOWN ? WallCrawl.NONE : WallCrawl.surface(player, reach);
			boolean leap = jump && !jumped;
			if (leap || grip == WallCrawl.CEILING && mc.options.keyShift.isDown()) {
				free = LEAP;
				if (leap && grip == WallCrawl.WALL) {
					Vec3 away = away(player), look = player.getLookAngle();
					player.setDeltaMovement(away.x * 0.45 + look.x * 0.35, 0.6, away.z * 0.45 + look.z * 0.35);
				}
				grip = WallCrawl.NONE;
			}
		}
		WallCrawl.own = grip;
		if (grip != told) {
			player.refreshDimensions(); // where the eyes are
			told = grip;
			ClientPlayNetworking.send(new GripPayload(grip));
		}
	}

	/** Away from the walls that touch the player. */
	private static Vec3 away(LocalPlayer player) {
		Vec3 out = Vec3.ZERO;
		for (Vec3 side : new Vec3[]{new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1)}) {
			if (!player.level().noCollision(player, player.getBoundingBox().deflate(0.01).move(side.scale(WallCrawl.reach(player) + 0.01)))) out = out.subtract(side);
		}
		return out.lengthSqr() < 0.01 ? Vec3.ZERO : out.normalize();
	}
}
