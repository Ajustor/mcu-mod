package com.mcumod.phases.winter;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.loki.Vanish;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.story.item.Illusion;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/** A cloud of smoke, and nobody in it any more, until they strike. Hidden the way agents are. */
public final class Smoke {

	private static final double FORGET = 48;

	private Smoke() {
	}

	/** Known by both sides. */
	public static boolean is(Player player) {
		return player.getAttached(WinterAttachments.SMOKE) != null;
	}

	static void begin(ServerPlayer player, ServerLevel level, int ticks) {
		cloud(player, level);
		player.setAttached(WinterAttachments.SMOKE, level.getGameTime() + ticks);
		player.setAttached(McuAttachments.STEALTH, true);
		for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(FORGET), m -> m.getTarget() == player)) mob.setTarget(null);
	}

	private static void cloud(ServerPlayer player, ServerLevel level) {
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, player.getX(), player.getY() + 0.8, player.getZ(), 45, 1.3, 0.7, 1.3, 0.01);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 0.8, player.getZ(), 40, 1, 0.7, 1, 0.02);
		level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8f, 0.6f);
	}

	static void tick(ServerPlayer player) {
		Long until = player.getAttached(WinterAttachments.SMOKE);
		if (until != null && (!AgentAbilities.isHidden(player) || player.level().getGameTime() >= until)) end(player);
	}

	/** Also what an attack does. Nothing for whoever is not hidden by this. */
	static void end(ServerPlayer player) {
		if (!is(player)) return;
		player.removeAttached(WinterAttachments.SMOKE);
		if (AgentAbilities.isHidden(player) && !Illusion.hides(player) && !Vanish.is(player)) AgentAbilities.reveal(player);
	}
}
