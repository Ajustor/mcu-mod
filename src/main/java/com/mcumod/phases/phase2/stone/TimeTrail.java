package com.mcumod.phases.phase2.stone;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The last ten seconds of whoever wears the Time Stone on the gauntlet, and of the creatures around them. */
final class TimeTrail {

	static final int REWINDS = 200;
	private static final int EVERY = 10;
	private static final double AROUND = 24;

	private record Creature(UUID id, Vec3 at, float yaw, float health) {
	}

	private record Moment(long time, ResourceKey<Level> world, Vec3 at, float yaw, float pitch, float health, int food, List<Creature> around) {
	}

	private static final Map<ServerPlayer, Deque<Moment>> TRAILS = new WeakHashMap<>();

	private TimeTrail() {
	}

	/** Called often; nobody else is ever recorded. */
	static void remember(ServerPlayer player) {
		if (!InfinityGauntletItem.wears(player, InfinityStone.TIME) || !player.isAlive()) {
			TRAILS.remove(player);
			return;
		}
		Deque<Moment> trail = TRAILS.computeIfAbsent(player, p -> new ArrayDeque<>());
		ServerLevel level = player.level();
		long now = level.getServer().getTickCount();
		if (!trail.isEmpty() && !trail.getLast().world().equals(level.dimension())) trail.clear();
		if (!trail.isEmpty() && now - trail.getLast().time() < EVERY) return;
		List<Creature> around = new ArrayList<>();
		for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(AROUND), Mob::isAlive)) {
			around.add(new Creature(mob.getUUID(), mob.position(), mob.getYRot(), mob.getHealth()));
		}
		trail.addLast(new Moment(now, level.dimension(), player.position(), player.getYRot(), player.getXRot(), player.getHealth(), player.getFoodData().getFoodLevel(), around));
		while (now - trail.getFirst().time() > REWINDS) trail.removeFirst();
	}

	/** @return false if there is nothing to go back to yet */
	static boolean rewind(ServerPlayer player) {
		Deque<Moment> trail = TRAILS.get(player);
		ServerLevel level = player.level();
		if (trail == null || trail.isEmpty() || !trail.getFirst().world().equals(level.dimension())) return false;
		if (level.getServer().getTickCount() - trail.getFirst().time() < 20) return false;
		Moment then = trail.getFirst();
		player.stopRiding();
		for (Moment moment : trail) {
			if (moment.at().distanceToSqr(then.at()) > 9) level.sendParticles(ParticleTypes.COMPOSTER, moment.at().x, moment.at().y + 1, moment.at().z, 4, 0.2, 0.5, 0.2, 0);
		}
		player.teleportTo(level, then.at().x, then.at().y, then.at().z, Set.of(), then.yaw(), then.pitch(), true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.setHealth(Math.max(1f, Math.min(player.getMaxHealth(), then.health())));
		player.getFoodData().setFoodLevel(then.food());
		player.clearFire();
		// Whoever came along later goes back to where they were first seen.
		Map<UUID, Creature> first = new HashMap<>();
		for (Moment moment : trail) for (Creature creature : moment.around()) first.putIfAbsent(creature.id(), creature);
		for (Creature creature : first.values()) {
			if (!(level.getEntity(creature.id()) instanceof Mob mob) || !mob.isAlive() || mob.isPassenger()) continue;
			mob.teleportTo(creature.at().x, creature.at().y, creature.at().z);
			mob.setYRot(creature.yaw());
			mob.setDeltaMovement(Vec3.ZERO);
			mob.resetFallDistance();
			mob.setHealth(Math.min(mob.getMaxHealth(), creature.health()));
		}
		trail.clear();
		return true;
	}
}
