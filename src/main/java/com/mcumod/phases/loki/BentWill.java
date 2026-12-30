package com.mcumod.phases.loki;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.side.Sides;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;

/** What crowns a conqueror: struck three times by his magic, one kneels, and fights for him a moment. One at a time. */
final class BentWill {

	private record Seen(UUID by, LokiPathRules.Blows blows) {
	}

	private static final Map<LivingEntity, Seen> STRUCK = new WeakHashMap<>();
	private static final Map<UUID, Mob> BENT = new HashMap<>();

	private BentWill() {
	}

	/** One more blow of green magic. */
	static void struck(ServerPlayer player, LivingEntity victim) {
		if (!(victim instanceof Mob mob) || !mob.isAlive() || HeroPowers.rank(player, LokiPath.BENT) == 0 || !mayBend(player, mob)) return;
		Seen before = STRUCK.get(mob);
		LokiPathRules.Blows blows = (before == null || !before.by().equals(player.getUUID()) ? LokiPathRules.Blows.NONE : before.blows()).more(player.level().getGameTime());
		if (!blows.isEnough()) {
			STRUCK.put(mob, new Seen(player.getUUID(), blows));
			return;
		}
		STRUCK.remove(mob);
		free(player.getUUID());
		MindControl.bend(mob, player, LokiPathRules.BENT);
		BENT.put(player.getUUID(), mob);
		LokiFx.show(player.level(), LokiFx.Kind.BENT, mob, mob.position(), mob.position(), mob.getBbHeight(), 0);
		player.level().playSound(null, mob.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1f, 0.7f);
		player.sendOverlayMessage(Component.translatable("message.mcu.swayed", mob.getDisplayName()));
	}

	/** Neither a boss, a villager, a pet, a comrade, nor somebody else's already. */
	private static boolean mayBend(ServerPlayer player, Mob mob) {
		return MindControl.canSway(mob) && !Combat.isMassive(mob) && MindControl.masterOf(mob) == null && !(mob instanceof AbstractVillager)
				&& !(mob instanceof OwnableEntity pet && pet.getOwnerReference() != null) && !Sides.areComrades(mob, player);
	}

	/** Whoever still followed that one is themselves again. */
	static void free(UUID master) {
		Mob mob = BENT.remove(master);
		if (mob == null || mob.isRemoved() || !master.equals(MindControl.masterOf(mob))) return;
		mob.removeAttached(McuAttachments.SWAYED);
		mob.setTarget(null);
	}

	static void clear() {
		STRUCK.clear();
		BENT.clear();
	}
}
