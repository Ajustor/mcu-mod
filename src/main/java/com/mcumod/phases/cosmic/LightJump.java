package com.mcumod.phases.cosmic;

import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase3.space.Planet;
import com.mcumod.phases.phase3.space.Space;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/** In space, without a ship: sprinting towards a planet far away for a moment, and one comes out before it. The same way as {@code Benatar}. */
public final class LightJump {

	private static final Map<UUID, Integer> HELD = new HashMap<>();
	private static final Map<UUID, Integer> AGAIN = new HashMap<>();

	private LightJump() {
	}

	/** The planet a jump would lead to, or null. Known by both sides. */
	public static Planet towards(Player player) {
		return CosmicPath.isReady(player) && !player.isPassenger() && player.getAbilities().flying && Space.isSpace(player.level()) ? Space.ahead(player.position(), player.getLookAngle()) : null;
	}

	static void tick(ServerPlayer player) {
		UUID id = player.getUUID();
		if (AGAIN.containsKey(id) && AGAIN.merge(id, -1, Integer::sum) <= 0) AGAIN.remove(id);
		boolean goes = !AGAIN.containsKey(id) && player.getLastClientInput().sprint() && player.getLastClientInput().forward() && towards(player) != null;
		int held = CosmicRules.hold(HELD.getOrDefault(id, 0), goes);
		if (held == 0) {
			HELD.remove(id);
			return;
		}
		HELD.put(id, held);
		ServerLevel level = player.level();
		if (held % 6 == 1) {
			CosmicFx.show(level, CosmicFx.Kind.TAKEN, player, player.getBoundingBox().getCenter(), player.getEyePosition().add(player.getLookAngle()), 1 + held / 15.0);
			level.playSound(null, player.blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 1f, 1 + held / (float) CosmicRules.JUMPS);
		}
		if (!CosmicRules.leaps(held)) return;
		forget(player);
		AGAIN.put(id, CosmicRules.JUMPS_AGAIN);
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		if (!player.isCreative()) {
			if (!pool.canAfford(CosmicPath.ENERGY, CosmicRules.JUMP_COST)) {
				player.sendOverlayMessage(Component.translatable("message.mcu.cast.not_enough_resource"));
				return;
			}
			player.setAttached(McuAttachments.RESOURCES, pool.add(CosmicPath.ENERGY, -CosmicRules.JUMP_COST));
		}
		Planet goal = towards(player);
		Vec3 from = player.getBoundingBox().getCenter(), to = Space.comesOut(goal, player.position());
		CosmicFx.show(level, CosmicFx.Kind.JUMP, player, from, from.add(player.getLookAngle().scale(40)), 1.5);
		player.teleport(new TeleportTransition(level, to, Vec3.ZERO, 0f, 0f, Relative.union(Relative.DELTA, Relative.ROTATION), TeleportTransition.DO_NOTHING));
		CosmicFx.show(level, CosmicFx.Kind.KINDLED, player, 3);
		level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.6f, 1.6f);
	}

	static void forget(ServerPlayer player) {
		HELD.remove(player.getUUID());
	}

	static void clear() {
		HELD.clear();
		AGAIN.clear();
	}
}
