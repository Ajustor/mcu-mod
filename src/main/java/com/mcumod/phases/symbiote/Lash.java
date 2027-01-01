package com.mcumod.phases.symbiote;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.contract.entity.Captive;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.story.entity.StoryBoss;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** An arm that grows out of whoever a symbiote covers: it brings back whom it seizes, or takes its host to a wall, or to somebody too heavy to come. */
final class Lash {

	/** @param whom null for a wall; @param goes whether it is the host who is pulled */
	private record Hold(ServerPlayer host, ServerLevel level, LivingEntity whom, Vec3 at, boolean goes, long since) {
	}

	private static final Map<UUID, Hold> HOLDS = new HashMap<>();

	private Lash() {
	}

	static boolean pulls(ServerPlayer player) {
		return HOLDS.containsKey(player.getUUID());
	}

	static void clear() {
		HOLDS.clear();
	}

	/** Whoever must not be seized: pets, comrades, their own suits, and those a contract sets free. Of players, those one may not fight are already out of reach, see {@link Combat#canHit}. */
	static boolean spares(ServerPlayer player, LivingEntity one) {
		return !(one instanceof Player) && Combat.isFriend(player, one) || one instanceof Captive || isTheirSuit(player, one);
	}

	/** An armour of theirs that stands by itself. */
	static boolean isTheirSuit(ServerPlayer player, LivingEntity one) {
		return one instanceof SuitSentry suit && player.getUUID().equals(suit.owner());
	}

	static boolean isGreat(LivingEntity one) {
		return Combat.isMassive(one) || one instanceof StoryBoss;
	}

	static boolean start(ServerPlayer player, ServerLevel level) {
		end(player);
		Vec3 eye = player.getEyePosition(), end = Combat.lookEnd(player, SymbioteRules.LASH_REACH);
		LivingEntity whom = Combat.alongBeam(player, end, 0.5).stream().filter(one -> !spares(player, one)).findFirst().orElse(null);
		if (whom == null && end.distanceTo(eye) > SymbioteRules.LASH_REACH - 0.1) return false;
		if (whom != null) {
			end = whom.getBoundingBox().getCenter();
			whom.stopRiding();
			Combat.burn(whom, level, player.damageSources().playerAttack(player), SymbioteRules.against(SymbioteRules.LASH_DAMAGE, whom instanceof Player));
		}
		HOLDS.put(player.getUUID(), new Hold(player, level, whom, end, whom == null || isGreat(whom), level.getGameTime()));
		SymbioteFx.show(level, SymbioteFx.Kind.LASH, player, whom, eye, end, SymbioteRules.LASH_LASTS);
		level.playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 1, 0.5f);
		return true;
	}

	static void end(ServerPlayer player) {
		Hold hold = HOLDS.remove(player.getUUID());
		if (hold != null) SymbioteFx.show(hold.level, SymbioteFx.Kind.LET_GO, hold.host, 6);
	}

	static void tick() {
		for (Hold hold : java.util.List.copyOf(HOLDS.values())) if (!pull(hold)) end(hold.host);
	}

	/** @return whether it still holds on */
	private static boolean pull(Hold hold) {
		ServerPlayer host = hold.host;
		LivingEntity whom = hold.whom;
		long ticks = hold.level.getGameTime() - hold.since;
		if (host.isRemoved() || !host.isAlive() || host.level() != hold.level || !Symbiote.isOut(host) || ticks > SymbioteRules.LASH_LASTS) return false;
		if (whom != null && (!whom.isAlive() || whom.isRemoved() || whom.level() != hold.level || !Combat.canHit(host, whom))) return false;
		Vec3 at = whom == null ? hold.at : whom.getBoundingBox().getCenter(), middle = host.getBoundingBox().getCenter(), way = at.subtract(middle);
		double far = way.length();
		// Somebody who is suddenly elsewhere took a portal or a pearl: one does not follow.
		if (far > SymbioteRules.LASH_BREAKS || whom != null && at.distanceTo(hold.at) > SymbioteRules.LASH_BREAKS) return false;
		if (ticks < 3) return true; // it has to get there first
		double near = SymbioteRules.LASH_NEAR + (whom == null ? 0 : whom.getBbWidth() / 2);
		if (hold.goes) {
			Symbiote.soften(host);
			if (far <= near) {
				push(host, way.scale(0.1).add(0, 0.25, 0));
				return false;
			}
			push(host, way.scale(Math.min(SymbioteRules.LASH_SPEED, far * 0.5) / far));
			return true;
		}
		if (far <= near) {
			push(whom, Vec3.ZERO);
			return false;
		}
		push(whom, way.scale(-Math.min(SymbioteRules.LASH_SPEED, far * 0.4) / far).add(0, 0.06, 0));
		whom.resetFallDistance();
		return true;
	}

	private static void push(Entity one, Vec3 speed) {
		one.setDeltaMovement(speed);
		one.syncVelocity = true; // players own their movement
	}
}
