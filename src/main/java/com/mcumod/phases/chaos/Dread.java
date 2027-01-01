package com.mcumod.phases.chaos;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase2.stone.MindControl;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What they fear most, seen for a moment: a monster runs, or turns on the others. A player only sees badly, and does what they like. */
public final class Dread {

	/** Who runs, and from where. Server only. */
	private static final Map<Mob, Vec3> RUNNING = new HashMap<>();

	private Dread() {
	}

	static void clear() {
		RUNNING.clear();
	}

	public static boolean isAfraid(LivingEntity one) {
		return lasts(one, ChaosAttachments.AFRAID);
	}

	/** Against all the others, those turned with it included: it is nobody's servant. */
	public static boolean isTurned(LivingEntity one) {
		return lasts(one, ChaosAttachments.TURNED);
	}

	private static boolean lasts(LivingEntity one, AttachmentType<Long> what) {
		Long until = one.getAttached(what);
		return until != null && until > one.level().getGameTime();
	}

	static boolean spread(ServerPlayer player, ServerLevel level) {
		List<LivingEntity> seen = Combat.inCone(player, ChaosRules.DREAD_RANGE, ChaosRules.DREAD_ANGLE).stream().filter(e -> e instanceof Player || !Combat.isMassive(e) && !e.is(MindControl.STRONG_MINDS)).toList();
		if (seen.isEmpty()) return false;
		int monsters = (int) seen.stream().filter(MindControl::canSway).count(), which = 0;
		for (LivingEntity one : seen) {
			ChaosFx.show(level, ChaosFx.Kind.DREAD, player, one, player.position(), one.position(), one.getBbHeight());
			if (one instanceof Player victim) {
				victim.addEffect(new MobEffectInstance(MobEffects.NAUSEA, ChaosRules.BLURRED, 0, false, false), player);
			} else if (one instanceof Mob mob) {
				if (MindControl.canSway(mob) && ChaosRules.turns(which++, monsters)) {
					MindControl.bend(mob, player, ChaosRules.TURNED);
					mob.setAttached(ChaosAttachments.TURNED, level.getGameTime() + ChaosRules.TURNED);
				} else run(mob, player);
			}
		}
		return true;
	}

	private static void run(Mob mob, ServerPlayer from) {
		mob.setAttached(ChaosAttachments.AFRAID, mob.level().getGameTime() + ChaosRules.AFRAID);
		mob.setTarget(null);
		mob.setLastHurtByMob(null);
		if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
		mob.getNavigation().stop();
		RUNNING.put(mob, from.position());
	}

	/** The farthest of a few places: one alone may be two steps aside. */
	private static Vec3 away(PathfinderMob walker, Vec3 from) {
		Vec3 best = null;
		for (int i = 0; i < 6; i++) {
			Vec3 to = DefaultRandomPos.getPosAway(walker, 14, 6, from);
			if (to != null && (best == null || to.distanceToSqr(from) > best.distanceToSqr(from))) best = to;
		}
		return best;
	}

	static void tick() {
		RUNNING.entrySet().removeIf(one -> {
			Mob mob = one.getKey();
			if (!mob.isAlive() || mob.isRemoved() || !isAfraid(mob)) {
				mob.removeAttached(ChaosAttachments.AFRAID);
				return true;
			}
			if (mob instanceof PathfinderMob walker && (mob.getNavigation().isDone() || mob.tickCount % 20 == 0)) {
				Vec3 to = away(walker, one.getValue());
				if (to != null) mob.getNavigation().moveTo(to.x, to.y, to.z, 1.4);
			}
			return false;
		});
	}
}
