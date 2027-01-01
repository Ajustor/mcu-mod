package com.mcumod.phases.combo;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroExperience;
import com.mcumod.phases.story.entity.StoryBoss;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Whom the combos hurt, and how much. */
public final class Blows {

	private static final float PLAYERS = 0.5f;

	private Blows() {
	}

	/** Neither of the two, and both may. */
	static boolean canHit(ServerPlayer one, ServerPlayer other, LivingEntity target) {
		return target != one && target != other && Combat.canHit(one, target) && Combat.canHit(other, target);
	}

	/** The same for what nobody aimed: villagers, golems, pets and friends are spared. */
	static boolean isFoe(ServerPlayer one, ServerPlayer other, LivingEntity target) {
		if (!canHit(one, other, target)) return false;
		if (target instanceof Player) return !Combat.isFriend(one, target) && !Combat.isFriend(other, target);
		return target instanceof Enemy && !Combat.isFriend(one, target) && !Combat.isFriend(other, target)
				|| target instanceof Mob mob && (mob.getTarget() == one || mob.getTarget() == other);
	}

	/** Those within reach of that place, nearest first. */
	static List<LivingEntity> foes(ServerPlayer one, ServerPlayer other, Vec3 at, double radius) {
		return Combat.inRadius(one, at, radius).stream().filter(e -> isFoe(one, other, e)).toList();
	}

	/** On top of what has just been dealt: it does not wait for the usual half second. */
	static void strike(ServerPlayer by, LivingEntity target, float damage) {
		Combat.burn(target, (ServerLevel) by.level(), by.damageSources().playerAttack(by), forThem(target, damage));
	}

	/** The same, dealt by both: the other one learns as much from it. */
	static void strike(ServerPlayer by, ServerPlayer with, LivingEntity target, float damage) {
		float before = target.getHealth() + target.getAbsorptionAmount();
		strike(by, target, damage);
		HeroExperience.helped(with, target, before - target.getHealth() - target.getAbsorptionAmount());
	}

	/** Neither moves nor strikes, and lets go of what they were about to do. */
	public static void stun(LivingEntity target, int ticks) {
		if (isFirm(target)) return;
		target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 9, false, false));
		target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 3, false, false));
		target.stopUsingItem();
		if (target instanceof Mob mob) mob.getNavigation().stop();
	}

	static float forThem(LivingEntity target, float damage) {
		return target instanceof Player ? damage * PLAYERS : damage;
	}

	/** Neither stunned, lifted nor pushed. */
	public static boolean isFirm(LivingEntity target) {
		return target instanceof StoryBoss || Combat.isMassive(target);
	}

	static void push(LivingEntity target, Vec3 way, double push, double lift) {
		if (!isFirm(target)) Combat.knock(target, way, push, lift);
	}

	/** Distance to the body rather than to the feet. */
	static double distance(LivingEntity target, Vec3 at) {
		return Math.sqrt(target.getBoundingBox().distanceToSqr(at));
	}
}
