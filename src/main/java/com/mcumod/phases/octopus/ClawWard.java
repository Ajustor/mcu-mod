package com.mcumod.phases.octopus;

import com.mcumod.McuMod;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.octopus.ArmTasks.Job;
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.phase1.entity.HeavyMissile;
import com.mcumod.phases.phase1.entity.HulkRock;
import com.mcumod.phases.phase3.entity.GrownPebble;
import com.mcumod.phases.phase1.entity.ThrownMjolnir;
import com.mcumod.phases.phase1.entity.ThrownShield;
import com.mcumod.phases.story.entity.StoryBoss;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Claws with nothing else to do put themselves between their wearer and what comes: a shot is stopped, a blow softened by a third, and each has to
 * rest after. Two of them can also be crossed in front for as long as a key is held, and then hardly anything gets through.
 */
final class ClawWard {

	/** Ticks a claw rests after that, and stays there. */
	static final int REST = 30, STAYS = 9;
	/** What is left of a blow. */
	private static final float SOFTENED = 2 / 3f;
	/** Blocks from which a shot is watched, and ticks before it is there at which a claw goes. */
	private static final double WATCHED = 14;
	private static final int SOON = 7;
	private static final double MARGIN = 0.35;
	/** Somebody further than that did not strike with their hands. */
	private static final double HANDS = 6;
	/** Of what comes from in front: as a shield. */
	private static final double FRONT = 0.2;
	private static final double SLOWER = -0.45;
	private static final Identifier SLOW = McuMod.id("arms_guard");

	private ClawWard() {
	}

	static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !(victim instanceof ServerPlayer player) || !stopped(player, source, amount));
	}

	/** Two arms crossed in front. Known to everybody. */
	static boolean guards(Player player) {
		return player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(Octopus.GUARD.toString());
	}

	// ------------------------------------------------------------------------------------------------ by themselves

	static void tick(Rig rig, long now) {
		ServerPlayer player = rig.player;
		if (guards(player) && !rig.crosses && rig.tasks.count(Job.GUARD) == 0) lower(player);
		if (rig.tasks.available(Job.PARRY, now) == 0 || player.isCreative()) return;
		AABB body = player.getBoundingBox().inflate(MARGIN);
		for (Projectile shot : rig.level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(WATCHED), shot -> threatens(player, shot))) {
			Vec3 from = shot.position(), pace = shot.getDeltaMovement();
			double left = from.distanceTo(player.getBoundingBox().getCenter());
			if (pace.lengthSqr() < 0.01 || body.clip(from, from.add(pace.scale(SOON))).isEmpty() && !body.contains(from)) continue;
			// It is told as soon as it can be seen to go: the last tick is for the shot itself.
			boolean arrives = body.contains(from) || body.clip(from, from.add(pace.scale(1.3))).isPresent();
			int arm = coming(rig, shot);
			if (arm == ArmTasks.NONE) {
				arm = parry(rig, now, from, ArmsCost.STOP);
				if (arm == ArmTasks.NONE) return;
				OctopusArms.reach(player, arm, between(player, from, Math.min(1.5, left * 0.6)));
				rig.watched[arm] = shot;
			}
			if (arrives) stop(rig, shot);
		}
	}

	private static int coming(Rig rig, Projectile shot) {
		for (int i = 0; i < ArmChain.ARMS; i++) if (rig.watched[i] == shot && rig.tasks.job(i) == Job.PARRY) return i;
		return ArmTasks.NONE;
	}

	/** Not one's own, nor what a friend or anybody else sends past them, nor what goes back to a hand, nor too heavy for a claw. */
	private static boolean threatens(ServerPlayer player, Projectile shot) {
		if (shot.getOwner() == player || shot.isRemoved() || shot.onGround()) return false;
		if (shot instanceof FishingHook || shot instanceof ThrownEnderpearl || shot instanceof ThrownMjolnir || shot instanceof ThrownShield) return false;
		Entity by = shot.getOwner();
		return !isHeavy(shot) && (by == null || Combat.canHit(by, player) && !Combat.isFriend(player, by));
	}

	private static boolean isHeavy(Entity shot) {
		return shot instanceof HeavyMissile || shot instanceof HulkRock || shot instanceof GrownPebble;
	}

	/** An arm for that, paid for, that then has to rest; or {@link ArmTasks#NONE}. */
	private static int parry(Rig rig, long now, Vec3 from, float cost) {
		Vec3 to = from.subtract(rig.player.position()), right = Vec3.directionFromRotation(0f, rig.player.yBodyRot + 90f);
		int arm = rig.tasks.take(Job.PARRY, now, now + STAYS, ArmTasks.fromThe(to.dot(right) >= 0 ? -1 : 1, to.y > 1));
		if (arm == ArmTasks.NONE) return arm;
		if (!OctopusPowers.pay(rig, cost)) {
			rig.release(arm);
			return ArmTasks.NONE;
		}
		rig.tasks.rest(arm, now + STAYS + REST);
		return arm;
	}

	/** That far out of the chest, towards what comes. */
	private static Vec3 between(ServerPlayer player, Vec3 from, double out) {
		Vec3 chest = player.position().add(0, player.getBbHeight() * 0.65, 0), way = from.subtract(chest);
		return chest.add(way.lengthSqr() < 1.0E-4 ? player.getLookAngle() : way.normalize().scale(Math.max(0.9, out)));
	}

	/** An arrow falls down, anything else bursts in the claw. */
	private static void stop(Rig rig, Projectile shot) {
		Vec3 at = shot.position();
		if (shot instanceof AbstractArrow) ClawGrab.push(shot, shot.getDeltaMovement().scale(-0.05));
		else shot.discard();
		sparks(rig.level, at);
		OctopusPowers.sound(rig.player, SoundEvents.SHIELD_BLOCK, 0.8f, 1.5f);
	}

	private static void sparks(ServerLevel level, Vec3 at) {
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 9, 0.12, 0.12, 0.12, 0.12);
	}

	/** Before anything else is taken off a blow given by hand. */
	static float soften(ServerPlayer player, DamageSource source, float damage) {
		Rig rig = OctopusPowers.of(player);
		if (rig == null || !rig.active || damage <= 0 || player.damageCooldownTime > 10 || player.isInvulnerableTo(rig.level, source)) return damage;
		if (!(source.getEntity() instanceof LivingEntity by) || source.getDirectEntity() != by || by == player || source.is(DamageTypeTags.IS_EXPLOSION) || passes(source) || blocks(rig, source)) return damage;
		if (by.distanceTo(player) > HANDS + by.getBbWidth()) return damage;
		Vec3 from = by.getBoundingBox().getCenter();
		int arm = parry(rig, rig.now(), from, ArmsCost.SOFTEN * damage);
		if (arm == ArmTasks.NONE) return damage;
		Vec3 at = between(player, from, 1.1);
		OctopusArms.reach(player, arm, at);
		sparks(rig.level, at);
		OctopusPowers.sound(player, SoundEvents.CHAIN_HIT, 1f, 0.8f);
		return damage * SOFTENED;
	}

	/** Too heavy for a claw: what no shield stops, and the slam of a boss. */
	private static boolean passes(DamageSource source) {
		return source.is(DamageTypeTags.BYPASSES_SHIELD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.getEntity() instanceof StoryBoss && !source.is(DamageTypeTags.IS_PROJECTILE);
	}

	/** Nothing of it gets to them. */
	private static boolean stopped(ServerPlayer player, DamageSource source, float damage) {
		Rig rig = OctopusPowers.of(player);
		if (rig == null || !rig.active || damage <= 0) return false;
		Vec3 from = source.getSourcePosition();
		if (blocks(rig, source)) {
			boolean held = OctopusPowers.pay(rig, ArmsCost.BLOCK * damage);
			OctopusPowers.sound(player, held ? SoundEvents.SHIELD_BLOCK : SoundEvents.SHIELD_BREAK, 1f, 1.2f);
			if (held) sparks(rig.level, between(player, from, 1));
			return held;
		}
		// A shot too fast to have been seen coming.
		Entity shot = source.getDirectEntity();
		if (!source.is(DamageTypeTags.IS_PROJECTILE) || shot == null || shot == source.getEntity() || isHeavy(shot) || passes(source)) return false;
		int arm = shot instanceof Projectile one ? coming(rig, one) : ArmTasks.NONE;
		if (arm == ArmTasks.NONE) arm = parry(rig, rig.now(), shot.position(), ArmsCost.STOP);
		if (arm == ArmTasks.NONE) return false;
		Vec3 at = between(player, shot.position(), 1);
		OctopusArms.reach(player, arm, at);
		sparks(rig.level, at);
		OctopusPowers.sound(player, SoundEvents.SHIELD_BLOCK, 0.8f, 1.5f);
		return true;
	}

	// ------------------------------------------------------------------------------------------------ held in front

	private static boolean blocks(Rig rig, DamageSource source) {
		ServerPlayer player = rig.player;
		Vec3 from = source.getSourcePosition();
		if (from == null || !guards(player) || rig.tasks.count(Job.GUARD) < 2 || source.is(DamageTypeTags.BYPASSES_SHIELD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		return from.subtract(player.position()).multiply(1, 0, 1).normalize().dot(Vec3.directionFromRotation(0f, player.getYRot())) >= FRONT;
	}

	/** The key is let go for them. */
	static void lower(ServerPlayer player) {
		HeroStats.set(player, Attributes.MOVEMENT_SPEED, SLOW, false, SLOWER, Operation.ADD_MULTIPLIED_TOTAL);
		if (guards(player)) McuCore.PIPELINE.channels().end(new ServerPlayerCaster(player));
	}

	static final class Guard extends PlayerAbility.Channeled {
		Guard() {
			super(Octopus.GUARD, Octopus.PATH, AbilityCost.free(10), AbilityCost.FREE, 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return Octopus.isReady(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Rig rig = OctopusPowers.of(player);
			if (rig == null) return false;
			if (rig.out < 1) { // on their way: the key is held already
				rig.hurry();
				rig.asked = null;
				rig.crosses = true;
			} else if (!cross(rig)) return false;
			HeroStats.set(player, Attributes.MOVEMENT_SPEED, SLOW, true, SLOWER, Operation.ADD_MULTIPLIED_TOTAL);
			return true;
		}

		private static boolean cross(Rig rig) {
			ServerPlayer player = rig.player;
			int[] arms = rig.tasks.takeAll(Job.GUARD, 1, rig.now(), ArmTasks.ALWAYS, 0, 1);
			int[] others = arms.length == 0 ? arms : rig.tasks.takeAll(Job.GUARD, 1, rig.now(), ArmTasks.ALWAYS, 2, 3);
			if (others.length == 0) {
				if (arms.length > 0) rig.release(arms[0]);
				Octopus.say(player, "busy");
				return false;
			}
			OctopusArms.cross(player, arms[0]);
			OctopusArms.cross(player, others[0]);
			OctopusPowers.sound(player, SoundEvents.CHAIN_PLACE, 0.8f, 0.7f);
			return true;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			Rig rig = OctopusPowers.of(player);
			if (rig == null || !canUse(player)) return false;
			if (rig.crosses) {
				if (rig.out < 1) return true;
				rig.crosses = false;
				if (!cross(rig)) return false;
			}
			if (rig.tasks.count(Job.GUARD) < 2) return false;
			OctopusPowers.drain(rig, ArmsCost.GUARD);
			return true;
		}

		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			ServerPlayer player = ctx.caster().handle(ServerPlayer.class).orElse(null);
			if (player == null) return;
			HeroStats.set(player, Attributes.MOVEMENT_SPEED, SLOW, false, SLOWER, Operation.ADD_MULTIPLIED_TOTAL);
			Rig rig = OctopusPowers.of(player);
			if (rig == null) return;
			rig.crosses = false;
			rig.release(Job.GUARD);
		}
	}
}
