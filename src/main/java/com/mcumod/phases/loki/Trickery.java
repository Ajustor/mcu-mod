package com.mcumod.phases.loki;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.stone.MindControl;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What a trickster makes of doubles: a trap for whoever strikes one, and a way out for oneself. */
final class Trickery {

	private Trickery() {
	}

	/** Somebody struck a double. */
	static void struck(ServerLevel level, ServerPlayer owner, WalkingDouble one) {
		if (HeroPowers.rank(owner, LokiPath.TRICKSTER) == 0) return;
		int rank = HeroPowers.rank(owner, LokiPath.DAZZLE);
		double reach = LokiPathRules.burst(rank);
		Vec3 at = one.getBoundingBox().getCenter();
		LokiFx.show(level, LokiFx.Kind.BURST, at, (float) reach);
		level.playSound(null, one.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2f, 0.8f);
		for (LivingEntity e : Combat.inRadius(owner, at, reach)) {
			if (e.is(MindControl.STRONG_MINDS) || Combat.isMassive(e)) continue;
			boolean player = e instanceof Player;
			int blind = LokiPathRules.blinds(rank, player);
			e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, blind, 0, false, false), owner);
			e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, player ? LokiPathRules.SLOW / 2 : LokiPathRules.SLOW, 2, false, false), owner);
			if (e instanceof Mob mob) BorrowedFace.blind(mob, level.getGameTime() + blind);
		}
	}

	/** Changes places with one of them, the one looked at most. */
	static boolean exchange(ServerPlayer player, ServerLevel level) {
		List<WalkingDouble> all = WalkingDouble.of(player);
		double[] facing = new double[all.size()];
		boolean any = false;
		for (int i = 0; i < facing.length; i++) {
			WalkingDouble one = all.get(i);
			boolean open = one.distanceTo(player) <= LokiPathRules.EXCHANGE_RANGE && fits(level, player, one.position());
			facing[i] = !open ? Double.NaN : one.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize().dot(player.getLookAngle());
			any |= open;
		}
		if (!any) {
			player.sendOverlayMessage(Component.translatable(all.isEmpty() ? "message.mcu.loki_no_double" : "message.mcu.loki_no_room"));
			return false;
		}
		WalkingDouble one = all.get(LokiPathRules.closest(facing));
		Vec3 here = player.position(), there = one.position();
		if (player.isPassenger()) player.stopRiding();
		one.stand(here, player.getYRot(), player.getXRot());
		player.teleportTo(level, there.x, there.y, there.z, Set.of(), player.getYRot(), player.getXRot(), true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		FallGuard.untilLanding(player);
		LokiFx.show(level, LokiFx.Kind.EXCHANGE, player, here, there, player.getBbHeight(), one.getId());
		for (Vec3 at : new Vec3[]{here, there}) level.playSound(null, at.x, at.y, at.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1f, 0.9f);
		return true;
	}

	/** Never into a block, whatever size one has now. */
	private static boolean fits(ServerLevel level, ServerPlayer player, Vec3 at) {
		AABB box = player.getBoundingBox().move(at.subtract(player.position())).deflate(0.01);
		return level.noCollision(player, box) && level.getWorldBorder().isWithinBounds(at.x, at.z);
	}
}
