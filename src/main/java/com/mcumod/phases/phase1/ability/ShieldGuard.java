package com.mcumod.phases.phase1.ability;

import net.minecraft.world.entity.player.Player;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase1.item.Phase1Items;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * {@code mcu:shield_guard} — hold right-click with the vibranium shield (vanilla blocking, driven by the shield's
 * {@code blocks_attacks} component: 120° frontal arc, full reduction, axes cannot disable it). Guarding drains
 * STAMINA; when it runs out the guard breaks and the shield is unusable for {@link #BROKEN_COOLDOWN} ticks.
 */
public final class ShieldGuard {

	public static final AbilityId ID = AbilityId.mcu("shield_guard");
	/** Per-tick drain while guarding (regen +0.5 → net -0.7/tick: ~7 s of guard from full stamina). */
	public static final float STAMINA_PER_TICK = 1.2f;
	/** Stamina needed to raise the guard. */
	public static final float MIN_TO_RAISE = 10f;
	public static final int BROKEN_COOLDOWN = 40;

	private ShieldGuard() {
	}

	public static boolean isUp(Player player) {
		return player.isBlocking() && player.getItemBlockingWith().is(Phase1Items.VIBRANIUM_SHIELD);
	}

	public static void update(ServerPlayer player, int period) {
		if (!isUp(player)) return;
		if (player.isCreative()) return;
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		ResourcePool next = pool.add(ResourceType.STAMINA, -STAMINA_PER_TICK * (HeroPowers.rank(player, SoldierTactics.SHIELD_MASTER) > 0 ? 1.5f : 1f) * period);
		player.setAttached(McuAttachments.RESOURCES, next);
		if (next.get(ResourceType.STAMINA) <= 0f) {
			ItemStack shield = player.getItemBlockingWith();
			player.stopUsingItem();
			player.getCooldowns().addCooldown(shield, BROKEN_COOLDOWN);
		}
	}
}
