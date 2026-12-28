package com.mcumod.phases.phase1.item;

import net.minecraft.server.level.ServerPlayer;
import com.mcumod.phases.phase1.ability.SoldierTactics;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.item.ThrowableWeapon;
import com.mcumod.phases.phase1.ability.ShieldGuard;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.Level;

/**
 * The vibranium shield: right-click held = guard (gated by STAMINA), sneak + right-click = throw.
 * Extends ShieldItem because the first-person renderer only leaves the guard pose to the item model for that class.
 */
public class VibraniumShieldItem extends ShieldItem implements ThrowableWeapon {

	public VibraniumShieldItem(Properties properties) {
		super(properties);
	}

	@Override
	public AbilityId throwAbility() {
		return SoldierAbilities.SHIELD_THROW;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		InteractionResult thrown = useThrow(player);
		if (thrown != null) return thrown;
		// Resources are synced to the client, so both sides agree and the guard animation is not predicted wrongly.
		if (!player.isCreative()
				&& player.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.STAMINA) < ShieldGuard.MIN_TO_RAISE) {
			return InteractionResult.FAIL;
		}
		if (player instanceof ServerPlayer server) SoldierTactics.raise(server);
		return super.use(level, player, hand);
	}
}
