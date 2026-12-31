package com.mcumod.phases.contract;

import com.mcumod.McuMod;
import com.mcumod.phases.contract.entity.Captive;
import com.mcumod.phases.contract.entity.Crate;
import com.mcumod.phases.story.entity.Trooper;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * All those who are there for a contract say which. As soon as it is over, or does not count them any more, they leave: at once where nobody sees them,
 * otherwise on foot, and in smoke if one insists on looking. The same for those found again long after.
 */
final class Crew {

	/** On whoever came for a contract: its {@link Job}. Saved with them. */
	private static final AttachmentType<UUID> JOB = AttachmentRegistry.create(McuMod.id("contract_job"), b -> b.persistent(UUIDUtil.CODEC));
	/** On those of the side it is for: whether they go along with the players. Saved with them. */
	private static final AttachmentType<Boolean> FRIEND = AttachmentRegistry.create(McuMod.id("contract_friend"), b -> b.persistent(Codec.BOOL));
	/** How long they walk away for. */
	private static final int WALKS = 140;
	/** How long a way they look for, in blocks. Then how far from whoever they go along with they may be before they hurry, and before they come up from behind. */
	private static final float WALK = 96;
	private static final double HURRY = 10, LEFT = 24;
	/** All of those who are loaded, and for how long they have been leaving. */
	private static final Map<ServerLevel, Map<Entity, Integer>> LOADED = new WeakHashMap<>();

	private Crew() {
	}

	static void register() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity.hasAttached(JOB)) watch(level, entity);
			if (entity instanceof LivingEntity one && isFriend(one)) one.skipDropExperience(); // that is not saved
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			Map<Entity, Integer> all = LOADED.get(level);
			if (all != null) all.remove(entity);
		});
		// One's own are not there to be robbed.
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			if (context.getOptional(LootContextParams.THIS_ENTITY) instanceof Entity one && isFriend(one)) drops.clear();
		});
	}

	static void clear() {
		LOADED.clear();
	}

	private static void watch(ServerLevel level, Entity one) {
		// Down two flights of stairs and back: further than they see.
		if (one instanceof Mob mob) mob.getNavigation().setRequiredPathLength(WALK);
		LOADED.computeIfAbsent(level, l -> new HashMap<>()).putIfAbsent(one, 0);
	}

	static void tag(ServerLevel level, Entity one, UUID job) {
		one.setAttached(JOB, job);
		watch(level, one);
	}

	static void befriend(LivingEntity one, boolean follows) {
		one.setAttached(FRIEND, follows);
		one.skipDropExperience();
	}

	static boolean isFriend(Entity one) {
		return one.hasAttached(FRIEND);
	}

	/** Whether they go where the players go. */
	static boolean follows(Entity one) {
		return Boolean.TRUE.equals(one.getAttached(FRIEND));
	}

	/** Every second: on foot, by the stairs like everybody else; and where nothing leads there, a ladder say, they are behind them as soon as nobody sees them go nor come. */
	static void goAlong(ServerLevel level, Mob one, ServerPlayer with) {
		one.setHomeTo(with.blockPosition(), 8);
		double away = one.distanceTo(with);
		if (one.getTarget() != null || away < HURRY) return;
		boolean way = one.getNavigation().moveTo(with, 1.15);
		if (away < LEFT || way && one.getNavigation().getPath().canReach() || Sites.isSeen(level, one.position())) return;
		Vec3 spot = Sites.behind(level, with);
		if (spot == null || spot.distanceTo(with.position()) > away - 4) return;
		one.getNavigation().stop();
		one.snapTo(spot.x, spot.y, spot.z, with.getYRot(), 0);
	}

	/** Whether somebody still wants them there. */
	private static boolean stays(ServerLevel level, Entity one) {
		Job job = job(level, one);
		return job != null ? job.roster().has(one.getUUID()) : Squads.has(level, one.getAttached(JOB), one.getUUID());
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
			if (stays(level, one)) continue;
			int since = entry.getValue();
			all.put(one, since + 1);
			leave(level, one, since);
		}
	}

	private static void leave(ServerLevel level, Entity one, int since) {
		if (one instanceof Crate crate && crate.isTakenAway()) return; // it goes with whoever has it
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
			if (mob instanceof Captive captive) captive.free();
			if (mob instanceof Trooper trooper) trooper.act(Trooper.NONE);
		}
		mob.setTarget(null);
		if (since % 20 != 0 || !(mob instanceof PathfinderMob walker)) return;
		Player near = level.getNearestPlayer(mob, 72);
		Vec3 away = near == null ? null : DefaultRandomPos.getPosAway(walker, 16, 7, near.position());
		if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.2);
	}
}
