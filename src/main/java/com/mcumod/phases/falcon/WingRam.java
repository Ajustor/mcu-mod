package com.mcumod.phases.falcon;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Wings drawn in, straight at them: whoever is on the way of that dive feels it, and it does not stop there. */
final class WingRam {

	private static final int LASTS = 16;
	private static final double REACH = 1.1;
	private static final float BLOW = 10f, HARDER = 0.15f;

	private static final class Dive {
		private final long until;
		private final Set<LivingEntity> hit = new HashSet<>();
		private Vec3 last;

		private Dive(long until, Vec3 last) {
			this.until = until;
			this.last = last;
		}
	}

	private static final Map<ServerPlayer, Dive> DIVES = new WeakHashMap<>();

	private WingRam() {
	}

	static void forget() {
		DIVES.clear();
	}

	static void tick(MinecraftServer server) {
		for (ServerPlayer player : List.copyOf(DIVES.keySet())) tick(player, DIVES.get(player));
	}

	private static void tick(ServerPlayer player, Dive dive) {
		ServerLevel level = player.level();
		if (player.isRemoved() || !Falcon.isReady(player) || level.getGameTime() > dive.until) {
			DIVES.remove(player);
			return;
		}
		Vec3 now = player.position().add(0, 0.6, 0);
		if (now.distanceTo(dive.last) < 10) { // else taken elsewhere
			for (LivingEntity one : Combat.around(player, new AABB(dive.last, now).inflate(REACH + 1))) {
				AABB box = one.getBoundingBox().inflate(REACH);
				if (!box.contains(now) && box.clip(dive.last, now).isEmpty() || !dive.hit.add(one)) continue;
				float base = BLOW * (1 + HARDER * HeroPowers.rank(player, Falcon.HARD));
				Combat.burn(one, level, player.damageSources().playerAttack(player), Falcon.damage(player, one, base));
				Combat.knock(one, player.getLookAngle(), 1.3, 0.45);
				Vec3 at = one.getBoundingBox().getCenter();
				level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.3, 0.4, 0.3, 0.3);
				FalconFlight.sound(player, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1f, 0.7f);
			}
		}
		dive.last = now;
	}

	static final class Ram extends Falcon.Power {
		Ram() {
			super(Falcon.RAM, 120);
		}

		@Override
		protected boolean canUse(Player player) {
			return Falcon.isReady(player) && player.isFallFlying();
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			DIVES.put(player, new Dive(level.getGameTime() + LASTS, player.position()));
			player.setDeltaMovement(player.getLookAngle().scale(GlideRules.FASTEST));
			player.syncVelocity = true;
			return true;
		}
	}
}
