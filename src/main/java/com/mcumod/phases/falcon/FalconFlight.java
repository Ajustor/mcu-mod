package com.mcumod.phases.falcon;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.combat.FastMoves;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.PathConflicts;
import com.mcumod.phases.octopus.OctopusArms;
import com.mcumod.phases.phase1.ability.FlightBoost;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.story.Stories;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.EntityElytraEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The wings on somebody's back, and their flight: the game's own gliding, so that jumping twice opens them and everybody sees it, but with a way of
 * their own through the air ({@link GlideRules}). The game of whoever flies moves them; the server counts what the engines burn.
 */
public final class FalconFlight {

	/** Of {@link #STATE}. */
	private static final int WORN = 1, PUSHED = 2;
	/** On whoever has them on with room on their back for them. Never saved, seen by everybody. */
	private static final AttachmentType<Integer> STATE = AttachmentRegistry.create(McuMod.id("falcon_wings"), b -> b.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));
	private static final float NOTCH = 0.5f;
	/** Ticks a fall is forgiven once they are folded near the ground. */
	private static final int FORGIVEN = 30;
	private static final double HUNDRED = 100;

	/** In one's own game: the key is held; and whether they have just turned with a crouch. */
	public static boolean ownPush, ownBrake;
	/** Ticks left of the leap they opened with. */
	public static int ownRise;

	private FalconFlight() {
	}

	static void register() {
		EntityElytraEvents.CUSTOM.register((entity, tick) -> entity instanceof Player player && mayGlide(player));
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !source.is(DamageTypes.FLY_INTO_WALL) || !(victim instanceof Player player) || !wears(player));
		UseItemCallback.EVENT.register((player, level, hand) -> player.getItemInHand(hand).is(Items.FIREWORK_ROCKET) && glides(player) ? InteractionResult.FAIL : InteractionResult.PASS);
		FastMoves.register(player -> glides(player) ? GlideRules.FASTEST + 0.2 : 0);
	}

	private static int state(Player player) {
		return player.getAttachedOrElse(STATE, 0);
	}

	/** Both sides. */
	public static boolean wears(Player player) {
		return (state(player) & WORN) != 0;
	}

	private static boolean mayGlide(Player player) {
		return Falcon.isReady(player) && !player.isInWater() && !WingShield.isUp(player);
	}

	/** Open, and carrying them. */
	public static boolean glides(LivingEntity entity) {
		return entity.isFallFlying() && entity instanceof Player player && wears(player);
	}

	/** Their engines are on: as they know it themselves, or as everybody sees it. */
	public static boolean isPushed(Player player) {
		return player.isLocalPlayer() ? ownPush && glides(player) && reserve(player) > 0 : (state(player) & PUSHED) != 0;
	}

	public static float reserve(Player player) {
		return player.getAttachedOrCreate(McuAttachments.RESOURCES).get(Falcon.RESERVE);
	}

	/** In the game of whoever flies, instead of what an elytra does. */
	public static Vec3 step(Player player, Vec3 speed) {
		if (ownRise > 0) return GlideRules.step(speed, GlideRules.rising(player.getLookAngle()), true, false, false);
		return GlideRules.step(speed, player.getLookAngle(), isPushed(player), ownBrake, HeroPowers.rank(player, Falcon.WINGER) > 0);
	}

	/** Once a tick, on the server. */
	static void tick(ServerPlayer player) {
		boolean on = Gear.wears(player, FalconItems.WINGS), fits = on && OctopusArms.fits(player);
		int before = state(player), now = 0;
		if (fits) {
			if (!HeroPowers.has(player, Falcon.PATH) && (before == 0 || PathConflicts.between(HeroPowers.paths(player), Falcon.PATH).isEmpty())) HeroPowers.grantPath(player, Falcon.PATH);
			now = WORN;
		}
		boolean glides = fits && player.isFallFlying(), push = glides && FlightBoost.isHeld(player) && reserve(player) > 0;
		if (push) now |= PUSHED;
		if (now != before) {
			if (now == 0) player.removeAttached(STATE);
			else player.setAttached(STATE, now);
		}
		if (glides) {
			FallGuard.protect(player, FORGIVEN);
			player.connection.resetFlyingTicks();
		}
		FalconModule.Trace trace = FalconModule.trace(player);
		if (glides && !trace.glided) opened(player);
		else if (!glides && trace.glided) sound(player, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.8f, 1.5f);
		trace.glided = glides;
		if (glides) flown(player, trace);
		else trace.at = null;
		if (fits && player.tickCount % 20 == 0) Stories.had(player, "mcu:falcon_wings");
		reserve(player, trace, fits && HeroPowers.has(player, Falcon.PATH), push);
	}

	/** Counted by the hundred, for whoever is asked to fly. A jump through a portal is no flight. */
	private static void flown(ServerPlayer player, FalconModule.Trace trace) {
		double way = trace.at == null ? 0 : player.position().distanceTo(trace.at);
		trace.at = player.position();
		if (way > GlideRules.FASTEST * 4) return;
		if ((trace.flown += way) < HUNDRED) return;
		trace.flown -= HUNDRED;
		Stories.used(player, "mcu:falcon_flight");
	}

	/** Pays for the leap. Their own game has made it already. */
	private static void opened(ServerPlayer player) {
		sound(player, SoundEvents.ARMOR_EQUIP_ELYTRA.value(), 1f, 0.8f);
		sound(player, SoundEvents.PISTON_EXTEND, 0.5f, 1.6f);
		if (player.isCreative()) return;
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		if (pool.get(Falcon.RESERVE) >= GlideRules.LEAP) FalconModule.trace(player).left = pool.get(Falcon.RESERVE) - GlideRules.LEAP;
	}

	private static void reserve(ServerPlayer player, FalconModule.Trace trace, boolean shown, boolean push) {
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		if (!shown) {
			if (pool.isEnabled(Falcon.RESERVE)) player.setAttached(McuAttachments.RESOURCES, pool.setEnabled(Falcon.RESERVE, false));
			trace.left = -1;
			return;
		}
		float told = pool.get(Falcon.RESERVE);
		if (trace.left < 0 || Math.abs(trace.left - told) > 2 * NOTCH + GlideRules.LEAP) trace.left = told; // somebody else has changed it
		if (!player.isCreative()) trace.left = GlideRules.reserve(trace.left, push, player.onGround() || player.isInWater(), HeroPowers.rank(player, Falcon.ENGINES) * 0.15f);
		else trace.left = 100;
		// By steps: everybody's pools are sent whole.
		float next = (float) Math.ceil(trace.left / NOTCH) * NOTCH;
		if (pool.isEnabled(Falcon.RESERVE) && next == told) return;
		player.setAttached(McuAttachments.RESOURCES, pool.setEnabled(Falcon.RESERVE, true).with(Falcon.RESERVE, next));
		if (next <= 0 && told > 0) {
			Falcon.say(player, "empty");
			sound(player, SoundEvents.BEACON_DEACTIVATE, 0.7f, 1.6f);
		}
	}

	static void sound(ServerPlayer player, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
		player.level().playSound(null, player.getX(), player.getY() + 1, player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}
}
