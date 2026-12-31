package com.mcumod.phases.octopus;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.combo.TeamCombos;
import com.mcumod.phases.octopus.ArmTasks.Job;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** The way of whoever does not let go: the one who is held is squeezed, then swung at the others. */
final class SteelGrip {

	/** Three seconds, a bit every half second; what each rank adds to it. */
	private static final int SQUEEZES = 60, EVERY = 10;
	private static final float SQUEEZE = 2f, HARDER = 0.15f;
	/** From one side to the other, in ticks and degrees; when it hits; and before the next. */
	private static final int SWING = 9, HITS = 4, AFTER = 24;
	private static final double WIDE = 80, AWAY = 3.4, REACH = 5.5;
	/** To those it hits, and to the mace. */
	private static final float BLOW = 9f, SHARE = 5f;

	private SteelGrip() {
	}

	static void tick(Rig rig, long now) {
		LivingEntity held = rig.held;
		if (held == null) return;
		if (now < rig.squeezed) squeeze(rig, held, now);
		if (rig.swung < 0) return;
		if (now - rig.swung == HITS) TeamCombos.still(rig.player, Octopus.STRIKE, () -> hit(rig, held));
		if (now - rig.swung >= SWING) rig.swung = -1;
	}

	private static void squeeze(Rig rig, LivingEntity held, long now) {
		if (held instanceof Mob mob) mob.setTarget(null);
		if ((rig.squeezed - now) % EVERY != 0) return;
		float damage = SQUEEZE * (1 + HARDER * HeroPowers.rank(rig.player, Octopus.VICE));
		TeamCombos.still(rig.player, Octopus.EMBRACE, () -> Combat.burn(held, rig.level, rig.player.damageSources().playerAttack(rig.player), Octopus.damage(rig.player, held, damage)));
		Vec3 at = held.getBoundingBox().getCenter();
		rig.level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 5, 0.25, 0.4, 0.25, 0.1);
		OctopusPowers.sound(rig.player, SoundEvents.CHAIN_STEP, 1f, 0.5f);
	}

	/** Where whoever is held should be now. */
	static Vec3 place(Rig rig, long now) {
		ServerPlayer player = rig.player;
		if (rig.swung < 0) return ClawGrab.place(player, rig.held, player.getLookAngle());
		double t = Math.min(1, (now - rig.swung) / (double) (SWING - 2)), e = t * t * (3 - 2 * t);
		Vec3 way = Vec3.directionFromRotation(0f, player.getYRot() + (float) (WIDE * (1 - 2 * e)));
		return player.position().add(way.scale(AWAY + rig.held.getBbWidth() / 2)).add(0, 0.7, 0);
	}

	/** Everybody in front gets the one who is held in the face. */
	static boolean swing(Rig rig) {
		long now = rig.now();
		if (now < rig.nextStrike || now < rig.pulls || !OctopusPowers.buy(rig, ArmsCost.SWING)) return false;
		rig.swung = now;
		rig.nextStrike = now + AFTER;
		OctopusPowers.sound(rig.player, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.5f);
		return true;
	}

	private static void hit(Rig rig, LivingEntity held) {
		ServerPlayer player = rig.player;
		boolean any = false;
		for (LivingEntity target : Combat.inCone(player, REACH, 75)) {
			if (target == held) continue;
			any = true;
			Combat.burn(target, rig.level, player.damageSources().playerAttack(player), Octopus.damage(player, target, BLOW));
			if (!Combat.isMassive(target)) Combat.knock(target, target.position().subtract(player.position()), 0.9, 0.3);
		}
		if (!any) return;
		Combat.burn(held, rig.level, player.damageSources().playerAttack(player), Octopus.damage(player, held, SHARE));
		OctopusPowers.sound(player, SoundEvents.MACE_SMASH_GROUND, 0.9f, 1f);
		Vec3 at = held.getBoundingBox().getCenter();
		rig.level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.5, 0.4, 0.5, 0.3);
	}

	static final class Embrace extends Octopus.Power {
		Embrace() {
			super(Octopus.EMBRACE, 240);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Rig rig = OctopusPowers.of(player);
			if (rig == null) return false;
			if (rig.held == null || rig.now() < rig.pulls) {
				Octopus.say(player, "nobody");
				return false;
			}
			if (!OctopusPowers.buy(rig, ArmsCost.EMBRACE)) return false;
			rig.squeezed = rig.now() + SQUEEZES + 1;
			// A second claw, if there is one: only to be seen.
			int arm = rig.tasks.take(Job.GRAB, rig.now(), rig.squeezed, ArmTasks.fromAbove(1));
			if (arm != ArmTasks.NONE) OctopusArms.reach(player, arm, rig.held);
			OctopusPowers.sound(player, SoundEvents.CHAIN_PLACE, 1f, 0.4f);
			return true;
		}
	}
}
