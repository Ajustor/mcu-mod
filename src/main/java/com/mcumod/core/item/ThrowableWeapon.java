package com.mcumod.core.item;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CastResult;
import com.mcumod.core.abilities.ServerPlayerCaster;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

/**
 * A hero weapon thrown with <b>sneak + right-click</b> (vibranium shield today, Mjolnir & co. later). The item's
 * {@code use()} calls {@link #useThrow} first; the throw itself is a normal ability, so costs, cooldowns and the
 * client cast event go through {@link com.mcumod.core.abilities.CastPipeline} like everything else.
 */
public interface ThrowableWeapon {

	/** The ability that throws this weapon. */
	AbilityId throwAbility();

	/**
	 * Throws when the player sneaks. Returns {@code null} when not sneaking, so the item can fall back to its normal
	 * right-click (guard, swing...). Client side answers SUCCESS without predicting anything: the server decides.
	 */
	default InteractionResult useThrow(Player player) {
		if (!player.isShiftKeyDown()) return null;
		if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
		CastResult result = McuCore.PIPELINE.cast(throwAbility(),
				new AbilityContext(new ServerPlayerCaster(serverPlayer), ActionSlot.SECONDARY, AbilitySource.ITEM, 1));
		return result == CastResult.SUCCESS ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
	}
}
