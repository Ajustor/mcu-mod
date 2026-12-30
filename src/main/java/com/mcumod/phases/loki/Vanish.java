package com.mcumod.phases.loki;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.story.item.Illusion;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/** Not seen at all for a moment, until one strikes. Hidden the way agents are; only how it starts and ends is its own. */
public final class Vanish {

	private static final double FORGET = 48;

	private Vanish() {
	}

	/** Known by both sides. */
	public static boolean is(Player player) {
		return player.getAttached(LokiAttachments.VANISHED) != null;
	}

	static void begin(ServerPlayer player, ServerLevel level, int ticks) {
		LokiFx.show(level, LokiFx.Kind.LEAVES, player.position(), player.getBbHeight());
		level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.PLAYERS, 0.7f, 1.7f);
		player.setAttached(LokiAttachments.VANISHED, level.getGameTime() + ticks);
		player.setAttached(McuAttachments.STEALTH, true);
		for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(FORGET), m -> m.getTarget() == player)) mob.setTarget(null);
	}

	/** Every tick: over, or shown by something else that knows of hiding. */
	static void tick(ServerPlayer player) {
		Long until = player.getAttached(LokiAttachments.VANISHED);
		if (until != null && (!AgentAbilities.isHidden(player) || player.level().getGameTime() >= until)) end(player);
	}

	/** Also what an attack does. Nothing for whoever is not hidden by this. */
	static void end(ServerPlayer player) {
		if (!is(player)) return;
		player.removeAttached(LokiAttachments.VANISHED);
		LokiFx.show(player.level(), LokiFx.Kind.COMES, player.position(), player.getBbHeight());
		if (AgentAbilities.isHidden(player) && !Illusion.hides(player)) AgentAbilities.reveal(player);
	}
}
