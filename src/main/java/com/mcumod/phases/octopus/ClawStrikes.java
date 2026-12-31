package com.mcumod.phases.octopus;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.combo.TeamCombos;
import com.mcumod.phases.octopus.ArmTasks.Job;
import com.mcumod.phases.octopus.Rig.Blow;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Claws thrown at somebody, one after the other: they are drawn back, then there, and only then does it hurt. */
final class ClawStrikes {

	static final double REACH = 5;
	/** A diamond sword for one; each of four in a row; and one that strikes on its own. */
	private static final float DAMAGE = 7f, SERIES = 5f;
	/** Ticks between two; between two of a row, and after it. */
	private static final int RHYTHM = 11, APART = 3, ROW = 26;
	/** How far somebody may have gone while a claw was on its way. */
	private static final double LATE = 1.6;
	private static final double PUSH = 0.3, LIFT = 0.08;

	private ClawStrikes() {
	}

	/** Whom one looks at, or nearly; or null. */
	static LivingEntity aimed(ServerPlayer player, double reach) {
		List<LivingEntity> ahead = Combat.alongBeam(player, Combat.lookEnd(player, reach), 0.45);
		if (!ahead.isEmpty()) return ahead.getFirst();
		ahead = Combat.inCone(player, reach, 22);
		return ahead.isEmpty() ? null : ahead.getFirst();
	}

	static void tick(Rig rig, long now) {
		for (Iterator<Blow> all = rig.blows.iterator(); all.hasNext(); ) {
			Blow blow = all.next();
			if (rig.tasks.job(blow.arm()) != blow.job()) { // called to something else
				all.remove();
				continue;
			}
			if (now >= blow.starts() && !blow.sent()[0]) {
				blow.sent()[0] = true;
				if (blow.target() != null && blow.target().isAlive()) OctopusArms.strike(rig.player, blow.arm(), blow.target());
				else OctopusArms.strike(rig.player, blow.arm(), blow.at());
				OctopusPowers.sound(rig.player, SoundEvents.PISTON_EXTEND, 0.35f, 1.7f);
			}
			if (now < blow.lands()) continue;
			all.remove();
			land(rig, blow);
		}
	}

	/** Sends that arm, which has the job already. */
	static void send(Rig rig, int arm, Job job, long starts, LivingEntity target, Vec3 at, float damage) {
		rig.tasks.extend(arm, starts + ArmMotion.STRIKE);
		rig.blows.add(new Blow(arm, starts, target, at, damage, job, new boolean[1]));
	}

	private static void land(Rig rig, Blow blow) {
		ServerPlayer player = rig.player;
		LivingEntity target = blow.target() == null ? aimed(player, REACH) : blow.target();
		if (target == null || target.level() != rig.level || !Combat.canHit(player, target) || target.distanceTo(player) > REACH + LATE + target.getBbWidth() / 2) return;
		Runnable hit = () -> Combat.burn(target, rig.level, player.damageSources().playerAttack(player), Octopus.damage(player, target, blow.damage()));
		// Those that strike by themselves are no blow of theirs, for the combos.
		if (blow.job() == Job.STRIKE) TeamCombos.still(player, Octopus.STRIKE, hit);
		else hit.run();
		if (!Combat.isMassive(target)) Combat.knock(target, target.position().subtract(player.position()), PUSH, LIFT);
		Vec3 at = target.getBoundingBox().getCenter();
		rig.level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.2, 0.3, 0.2, 0.15);
		OctopusPowers.sound(player, SoundEvents.PLAYER_ATTACK_STRONG, 0.7f, 0.8f);
		OctopusPowers.sound(player, SoundEvents.CHAIN_HIT, 0.8f, 0.7f);
	}

	/** What one looks at takes a claw, or four of them for whoever has a grip of steel. */
	static boolean strike(Rig rig, LivingEntity target) {
		long now = rig.now();
		if (now < rig.nextStrike) return false;
		ServerPlayer player = rig.player;
		boolean row = HeroPowers.rank(player, Octopus.STEEL) > 0;
		Vec3 at = target == null ? Combat.lookEnd(player, REACH - 1) : target.getBoundingBox().getCenter();
		int sent = 0;
		for (int i = 0; i < (row ? ArmChain.ARMS : 1); i++) {
			int arm = rig.tasks.take(Job.STRIKE, now, now + ArmMotion.STRIKE, rig.tasks.inTurn());
			if (arm == ArmTasks.NONE) break;
			if (!(sent == 0 ? OctopusPowers.buy(rig, row ? ArmsCost.SERIES : ArmsCost.STRIKE) : OctopusPowers.pay(rig, ArmsCost.SERIES))) {
				rig.release(arm);
				return sent > 0;
			}
			send(rig, arm, Job.STRIKE, now + (long) sent * APART, target, at, row ? SERIES : DAMAGE);
			sent++;
		}
		if (sent == 0) Octopus.say(player, "busy");
		else rig.nextStrike = now + (row ? ROW : RHYTHM);
		return sent > 0;
	}

	static final class Strike extends Octopus.Power {
		Strike() {
			super(Octopus.STRIKE, RHYTHM);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Rig rig = OctopusPowers.of(player);
			if (rig == null || !rig.isOut(id(), ctx)) return false;
			if (rig.held != null && HeroPowers.rank(player, Octopus.MACE) > 0) return SteelGrip.swing(rig);
			return strike(rig, aimed(player, REACH));
		}
	}
}
