package com.mcumod.phases.phase2.stone;

import com.mcumod.phases.chaos.Dread;
import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.Sway;
import com.mcumod.phases.side.Sides;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** The Mind Stone bends a creature to someone's will: it fights their enemies, and forgets it ever hated them. */
public final class MindControl {

	/** One minute. */
	public static final int LASTS = 1200;
	/** Too old or too strong for it: dragons, withers, wardens, synthetic minds. */
	public static final TagKey<EntityType<?>> STRONG_MINDS = TagKey.create(Registries.ENTITY_TYPE, McuMod.id("strong_minds"));
	private static final double SIGHT = 18;

	private MindControl() {
	}

	/** Something that fights, and does not already belong to somebody. */
	public static boolean canSway(LivingEntity target) {
		return target instanceof Mob && target.isAlive() && !target.is(STRONG_MINDS) && target.getAttribute(Attributes.ATTACK_DAMAGE) != null
				|| target instanceof Enemy && target instanceof Mob && target.isAlive() && !target.is(STRONG_MINDS);
	}

	public static void sway(Mob mob, Player master, int ticks) {
		bend(mob, master, ticks);
		mob.setPersistenceRequired();
	}

	/** The same for a moment: nothing of it is left afterwards, and the creature may go as the others do. */
	public static void bend(Mob mob, Player master, int ticks) {
		mob.setAttached(McuAttachments.SWAYED, new Sway(master.getUUID(), mob.level().getGameTime() + ticks));
		forget(mob);
	}

	public static UUID masterOf(LivingEntity entity) {
		Sway sway = entity.getAttached(McuAttachments.SWAYED);
		return sway == null || sway.until() <= entity.level().getGameTime() ? null : sway.master();
	}

	public static boolean obeys(LivingEntity entity, LivingEntity master) {
		return master != null && master.getUUID().equals(masterOf(entity));
	}

	/** Asked whenever a creature considers a target, whichever way it thinks. */
	public static boolean mayAttack(LivingEntity one, LivingEntity target) {
		UUID master = masterOf(one);
		if (master == null) return true;
		if (target.getUUID().equals(master) || master.equals(masterOf(target)) && !(Dread.isTurned(one) && Dread.isTurned(target))) return false;
		if (target instanceof OwnableEntity pet && pet.getOwnerReference() != null && pet.getOwnerReference().getUUID().equals(master)) return false;
		if (one.level().getPlayerByUUID(master) instanceof Player player && Sides.areComrades(target, player)) return false;
		return target instanceof Enemy || quarrel(one, master, target);
	}

	/** Not monsters, but at odds with the master. */
	private static boolean quarrel(LivingEntity one, UUID master, LivingEntity target) {
		Player player = one.level().getPlayerByUUID(master);
		if (player == null || target instanceof Player victim && !player.canHarmPlayer(victim)) return false;
		return target == player.getLastHurtMob() || target == player.getLastHurtByMob();
	}

	/** Every tick of every mob: nothing at all for those who think for themselves. */
	public static void tick(Mob mob, ServerLevel level) {
		Sway sway = mob.getAttached(McuAttachments.SWAYED);
		if (sway == null) return;
		if (sway.until() <= level.getGameTime()) {
			mob.removeAttached(McuAttachments.SWAYED);
			if (mob.entityTags().contains(GauntletAbilities.TORN)) {
				GauntletAbilities.free(mob);
				return;
			}
			forget(mob);
			return;
		}
		if (mob.tickCount % 12 == 0) {
			level.sendParticles(new DustParticleOptions(InfinityStone.MIND.color, 0.7f), mob.getX(), mob.getEyeY() + 0.25, mob.getZ(), 2, 0.18, 0.1, 0.18, 0);
		}
		if (mob.tickCount % 4 != 0) return;
		LivingEntity target = mob.getTarget();
		if (target == null || !target.isAlive() || !mayAttack(mob, target)) target = mob.tickCount % 12 == 0 ? prey(mob, level, sway.master()) : null;
		if (target != null) aim(mob, target);
	}

	private static LivingEntity prey(Mob mob, ServerLevel level, UUID master) {
		Player player = level.getPlayerByUUID(master);
		LivingEntity wanted = player == null ? null : player.getLastHurtByMob() != null ? player.getLastHurtByMob() : player.getLastHurtMob();
		if (wanted != null && wanted.isAlive() && wanted != mob && wanted.distanceTo(mob) < SIGHT && mayAttack(mob, wanted)) return wanted;
		return level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(SIGHT, 8, SIGHT),
				e -> e != mob && e.isAlive() && mayAttack(mob, e) && mob.hasLineOfSight(e)).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(mob))).orElse(null);
	}

	/** Some creatures keep their target in their memory, others in a field. */
	public static void aim(Mob mob, LivingEntity target) {
		if (mob.getTarget() != target) mob.setTarget(target);
		if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
	}

	private static void forget(Mob mob) {
		mob.setTarget(null);
		mob.setLastHurtByMob(null);
		if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
		mob.getNavigation().stop();
	}
}
