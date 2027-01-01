package com.mcumod.phases.hawkeye;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CastResult;
import com.mcumod.core.abilities.ServerPlayerCaster;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Fires with its key, and with the button any bow has. */
final class HawkeyeBow extends Item {

	HawkeyeBow(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer archer) {
			CastResult result = McuCore.PIPELINE.castSlot(new ServerPlayerCaster(archer), ActionSlot.PRIMARY);
			Hawkeye.explain(archer, ActionSlot.PRIMARY, result);
		}
		return InteractionResult.PASS; // the gesture is that of the power
	}
}
