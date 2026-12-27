package com.mcumod.phases.wakanda.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.wakanda.Ritual;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** How one fights in the circle: every blow is announced, aimed where the other one was, and followed by a moment to answer it. */
final class DuelGoal extends Goal {

	private static final double REACH = 3.2, ROOM = Ritual.RADIUS - 0.8;

	private final Wakandan mob;
	private int clock, rest;
	private boolean touched;
	private Vec3 aim = Vec3.ZERO;

	DuelGoal(Wakandan mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
	}

	@Override
	public boolean canUse() {
		return Ritual.isFighting(mob);
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		clock = 0;
		rest = 20;
		mob.act(Trooper.NONE);
	}

	@Override
	public void stop() {
		mob.act(Trooper.NONE);
		mob.getNavigation().stop();
	}

	/** The king is quicker, the other one hits harder. */
	private boolean king() {
		return mob.getType() == WakandaEntities.TCHALLA;
	}

	@Override
	public void tick() {
		ServerPlayer other = Ritual.challenger(mob);
		Vec3 middle = Ritual.middle(mob);
		if (other == null || middle == null || !(mob.level() instanceof ServerLevel level)) return;
		stayIn(middle);
		if (!Ritual.isOn(mob)) {
			mob.getNavigation().stop();
			mob.getLookControl().setLookAt(other, 30, 30);
			return;
		}
		double away = mob.distanceTo(other);
		clock++;
		switch (mob.action()) {
			case Trooper.WIND_UP -> windUp(level, other);
			case Trooper.CHARGE -> crouch(other);
			case Trooper.LUNGE -> lunge(level, other);
			default -> stalk(other, away);
		}
	}

	private void stalk(ServerPlayer other, double away) {
		mob.getLookControl().setLookAt(other, 30, 30);
		if (rest > 0) rest--;
		if (away > REACH - 0.8) {
			if (mob.tickCount % 4 == 0) mob.getNavigation().moveTo(other, king() ? 1.15 : 0.95);
		} else {
			mob.getNavigation().stop();
			if (rest > 0) mob.getMoveControl().strafe(-0.35f, mob.tickCount / 40 % 2 == 0 ? 0.35f : -0.35f);
		}
		if (rest > 0) return;
		if (away < REACH - 0.3) begin(Trooper.WIND_UP, other);
		else if (away > 4 && mob.getRandom().nextInt(king() ? 14 : 30) == 0) begin(Trooper.CHARGE, other);
	}

	private void begin(int action, ServerPlayer other) {
		clock = 0;
		touched = false;
		aim = other.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
		mob.getNavigation().stop();
		mob.act(action);
	}

	private void face() {
		Vec3 at = mob.getEyePosition().add(aim.scale(4));
		mob.getLookControl().setLookAt(at.x, at.y - 0.4, at.z, 60, 60);
	}

	private void end(int pause) {
		mob.act(Trooper.NONE);
		rest = pause + mob.getRandom().nextInt(8);
	}

	private void windUp(ServerLevel level, ServerPlayer other) {
		int lasts = king() ? 11 : 16;
		if (clock < lasts - 5) aim = other.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
		face();
		if (clock < lasts) return;
		level.playSound(null, mob.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, mob.getSoundSource(), 1, king() ? 1.2f : 0.7f);
		Vec3 to = other.position().subtract(mob.position());
		if (to.length() < REACH && to.multiply(1, 0, 1).normalize().dot(aim) > 0.45) hit(level, other, king() ? 3.5f : 5, king() ? 0.35 : 0.6);
		end(king() ? 20 : 30);
	}

	private void crouch(ServerPlayer other) {
		if (clock < 9) aim = other.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
		face();
		if (clock < 14) return;
		clock = 0;
		mob.act(Trooper.LUNGE);
		mob.setDeltaMovement(aim.x * 0.85, 0.34, aim.z * 0.85);
		mob.syncVelocity = true;
	}

	private void lunge(ServerLevel level, ServerPlayer other) {
		face();
		if (!touched && mob.getBoundingBox().inflate(0.6).intersects(other.getBoundingBox())) {
			touched = true;
			hit(level, other, king() ? 4 : 5, 0.5);
		}
		if (clock > 14 || clock > 5 && mob.onGround()) end(26);
	}

	private void hit(ServerLevel level, ServerPlayer other, float damage, double push) {
		if (other.hurtServer(level, mob.damageSources().mobAttack(mob), damage) && Ritual.isFighting(mob)) Combat.knock(other, aim, push, 0.18);
	}

	/** They never leave it themselves, nor are they pushed out of it. */
	private void stayIn(Vec3 middle) {
		Vec3 from = mob.position().subtract(middle).multiply(1, 0, 1);
		if (from.length() <= ROOM) return;
		Vec3 back = middle.add(from.normalize().scale(ROOM - 0.1));
		mob.setPos(back.x, Math.max(mob.getY(), middle.y), back.z);
		mob.setDeltaMovement(0, Math.min(0, mob.getDeltaMovement().y), 0);
	}
}
