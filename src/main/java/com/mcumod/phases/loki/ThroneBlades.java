package com.mcumod.phases.loki;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.combo.TeamCombos;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** A sign on the ground, then blades of green light all over it. Whoever reads the sign has time to leave. No block is harmed. */
final class ThroneBlades {

	private static final double DEEP = 6, TALL = 4;
	private static final List<Rain> FALLING = new ArrayList<>();

	private record Rain(UUID owner, ServerLevel level, Vec3 at, long sign, float damage, int blades) {
	}

	private ThroneBlades() {
	}

	static void call(ServerPlayer player, ServerLevel level) {
		Vec3 at = ground(level, Combat.lookEnd(player, LokiPathRules.RAIN_RANGE).subtract(player.getLookAngle().scale(0.3)));
		int rank = HeroPowers.rank(player, LokiPath.FORGE);
		float damage = LokiPathRules.forged(HeroPowers.damage(player, LokiPath.PATH, LokiPathRules.BLADE), rank);
		FALLING.add(new Rain(player.getUUID(), level, at, level.getGameTime(), damage, LokiPathRules.blades(rank)));
		LokiFx.show(level, LokiFx.Kind.SIGN, at, (float) LokiPathRules.RAIN);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.PLAYERS, 1f, 1.3f);
	}

	/** Under what one looks at, unless that hangs over nothing. */
	private static Vec3 ground(ServerLevel level, Vec3 from) {
		for (double y = from.y; y > from.y - DEEP; y -= 1) {
			BlockPos pos = BlockPos.containing(from.x, y - 0.01, from.z);
			var shape = level.getBlockState(pos).getCollisionShape(level, pos);
			if (!shape.isEmpty()) return new Vec3(from.x, pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y), from.z);
		}
		return from;
	}

	static void tick(MinecraftServer server) {
		FALLING.removeIf(rain -> {
			if (!(server.getPlayerList().getPlayer(rain.owner()) instanceof ServerPlayer player) || !player.isAlive() || player.level() != rain.level()) return true;
			long age = rain.level().getGameTime() - rain.sign() - LokiPathRules.SIGN;
			if (age == -LokiPathRules.COMING) LokiFx.show(rain.level(), LokiFx.Kind.BLADES, null, rain.at(), rain.at(), (float) LokiPathRules.RAIN, rain.blades());
			if (age < 0) return false;
			if (age % LokiPathRules.FALL == 0) TeamCombos.still(player, LokiPath.BLADES, () -> fall(rain, player));
			return age >= LokiPathRules.FALL * (LokiPathRules.FALLS - 1);
		});
	}

	private static void fall(Rain rain, ServerPlayer player) {
		ServerLevel level = rain.level();
		Vec3 at = rain.at();
		level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 1f, 1.4f);
		for (LivingEntity e : Combat.inRadius(player, at.add(0, TALL / 2, 0), LokiPathRules.RAIN + TALL / 2)) {
			// A column over the sign, not a ball around it.
			if (Math.hypot(e.getX() - at.x, e.getZ() - at.z) > LokiPathRules.RAIN + e.getBbWidth() / 2 || e.getY() > at.y + TALL || e.getY() + e.getBbHeight() < at.y - 1) continue;
			Combat.burn(e, level, player.damageSources().indirectMagic(player, player), LokiPathRules.blade(rain.damage(), e instanceof Player));
			BentWill.struck(player, e);
		}
	}

	static void forget(UUID owner) {
		FALLING.removeIf(rain -> rain.owner().equals(owner));
	}

	static void clear() {
		FALLING.clear();
	}
}
