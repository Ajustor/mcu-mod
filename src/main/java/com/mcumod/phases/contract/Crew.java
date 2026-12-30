package com.mcumod.phases.contract;

import com.mcumod.McuMod;
import com.mcumod.phases.story.entity.Trooper;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * All those who are there for a contract say which. As soon as it is over, or does not count them any more, they leave: at once where nobody sees them,
 * otherwise on foot, and in smoke if one insists on looking. The same for those found again long after.
 */
final class Crew {

	/** On whoever came for a contract: its {@link Job}. Saved with them. */
	private static final AttachmentType<UUID> JOB = AttachmentRegistry.create(McuMod.id("contract_job"), b -> b.persistent(UUIDUtil.CODEC));
	/** How long they walk away for. */
	private static final int WALKS = 140;
	/** All of those who are loaded, and for how long they have been leaving. */
	private static final Map<ServerLevel, Map<Entity, Integer>> LOADED = new WeakHashMap<>();

	private Crew() {
	}

	static void register() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity.hasAttached(JOB)) watch(level, entity);
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			Map<Entity, Integer> all = LOADED.get(level);
			if (all != null) all.remove(entity);
		});
	}

	static void clear() {
		LOADED.clear();
	}

	private static void watch(ServerLevel level, Entity one) {
		LOADED.computeIfAbsent(level, l -> new HashMap<>()).putIfAbsent(one, 0);
	}

	static void tag(ServerLevel level, Entity one, UUID job) {
		one.setAttached(JOB, job);
		watch(level, one);
	}

	/** The one they are there for, while it goes on. */
	static Job job(ServerLevel level, Entity one) {
		UUID id = one.getAttached(JOB);
		return id == null ? null : Contracts.job(level.getServer(), id);
	}

	/** After the contracts themselves. */
	static void tick(ServerLevel level) {
		Map<Entity, Integer> all = LOADED.get(level);
		if (all == null || all.isEmpty()) return;
		for (Map.Entry<Entity, Integer> entry : Map.copyOf(all).entrySet()) {
			Entity one = entry.getKey();
			if (one.isRemoved() || one instanceof LivingEntity body && body.isDeadOrDying()) continue;
			Job job = job(level, one);
			if (job != null && job.roster().has(one.getUUID())) continue;
			int since = entry.getValue();
			all.put(one, since + 1);
			leave(level, one, since);
		}
	}

	private static void leave(ServerLevel level, Entity one, int since) {
		if (since % 5 == 0 && !Sites.isSeen(level, one.position())) {
			one.discard();
			return;
		}
		if (since >= WALKS || !(one instanceof Mob mob)) {
			level.sendParticles(ParticleTypes.POOF, one.getX(), one.getY(0.5), one.getZ(), 14, 0.3, 0.6, 0.3, 0.01);
			one.discard();
			return;
		}
		// They are done fighting, whoever strikes them.
		if (since == 0) {
			mob.removeAllGoals(goal -> true);
			mob.clearHome();
			if (mob instanceof Trooper trooper) trooper.act(Trooper.NONE);
		}
		mob.setTarget(null);
		if (since % 20 != 0 || !(mob instanceof PathfinderMob walker)) return;
		Player near = level.getNearestPlayer(mob, 72);
		Vec3 away = near == null ? null : DefaultRandomPos.getPosAway(walker, 16, 7, near.position());
		if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.2);
	}
}
