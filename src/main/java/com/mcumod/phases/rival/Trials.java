package com.mcumod.phases.rival;

import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.winter.WinterRules;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

/** What each hero has to prove between two meetings: enemies beaten in the way that is theirs. */
final class Trials {

	/** When each of them last beat somebody, and was last hurt. */
	private static final Map<UUID, Long> BEAT = new HashMap<>(), HURT = new HashMap<>();

	private Trials() {
	}

	static void clear() {
		BEAT.clear();
		HURT.clear();
	}

	static void hurt(ServerPlayer player) {
		HURT.put(player.getUUID(), player.level().getGameTime());
	}

	static void fell(LivingEntity victim, DamageSource source) {
		if (!(victim instanceof Enemy) || !(source.getEntity() instanceof ServerPlayer player)) return;
		long now = player.level().getGameTime();
		Long before = BEAT.put(player.getUUID(), now);
		for (RivalKind kind : RivalKind.values()) {
			if (HeroPowers.has(player, kind.path()) && Stories.seeks(player, Goal.deed(Goal.Kind.USE, kind.trial())) && counts(kind, player, victim, before, now)) Stories.used(player, kind.trial());
		}
	}

	private static boolean counts(RivalKind kind, ServerPlayer player, LivingEntity victim, Long before, long now) {
		return switch (kind) {
			case WHIPLASH -> !player.onGround() && !player.isInWater() && player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof MarkSuitPieceItem;
			case CROSSBONES -> before != null && now - before <= RivalRules.STREAK;
			case MORDO -> now - HURT.getOrDefault(player.getUUID(), now - RivalRules.UNHURT) >= RivalRules.UNHURT;
			case ABOMINATION -> HulkAbilities.isHulk(player);
			case KILLMONGER -> {
				Vec3 look = Vec3.directionFromRotation(0, victim.getYHeadRot()), to = player.position().subtract(victim.position());
				yield WinterRules.isBehind(look.x, look.z, to.x, to.z);
			}
		};
	}
}
