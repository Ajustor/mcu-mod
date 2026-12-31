package com.mcumod.phases.loki;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroExperience;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.story.entity.LokiDagger;
import com.mcumod.phases.story.item.StoryItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What his daggers do in the hands of somebody on his path: they come back as light, without wear, and hurt more from behind. */
public final class TwinDaggers {

	private TwinDaggers() {
	}

	public static boolean knows(Player player) {
		return HeroPowers.has(player, LokiPath.PATH);
	}

	/** One is let go. */
	public static void thrown(ServerPlayer player) {
		Vanish.end(player);
		if (knows(player)) HeroExperience.used(player, LokiPath.PATH);
	}

	/** One that flew is no more, wherever it ended. */
	public static void landed(LokiDagger dagger) {
		if (dagger.level() instanceof ServerLevel level && dagger.getOwner() instanceof ServerPlayer player && player.level() == level && knows(player)) back(level, player, dagger.position());
	}

	private static void back(ServerLevel level, ServerPlayer player, Vec3 from) {
		LokiFx.show(level, LokiFx.Kind.RETURN, player, from, player.getEyePosition(), 1, 0);
		level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.35f, 1.9f);
	}

	/** A blow with one in the hand. */
	static void struck(ServerPlayer player, LivingEntity victim, DamageSource source) {
		if (isHeld(player, source) && knows(player)) back(player.level(), player, victim.getBoundingBox().getCenter());
	}

	/** Struck with it, and not by a claw or anything else of theirs while they happen to hold it. */
	private static boolean isHeld(Player player, DamageSource source) {
		return !Combat.isBurning() && source.getDirectEntity() == player && source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK) && player.getMainHandItem().is(StoryItems.LOKI_DAGGER);
	}

	/** @return what that blow does, once known where it comes from */
	public static float blow(LivingEntity victim, DamageSource source, float damage) {
		if (!(source.getEntity() instanceof Player player) || !(source.getDirectEntity() instanceof LokiDagger || isHeld(player, source)) || !knows(player)) return damage;
		Vec3 look = Vec3.directionFromRotation(0, victim.getYHeadRot()), way = player.position().subtract(victim.position()).multiply(1, 0, 1).normalize();
		return LokiPathRules.isBehind(look.dot(way)) ? LokiPathRules.back(damage, victim instanceof Player) : damage;
	}
}
