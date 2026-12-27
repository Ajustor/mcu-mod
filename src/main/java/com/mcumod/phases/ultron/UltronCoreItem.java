package com.mcumod.phases.ultron;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Used once, for good: every suit of whoever used it mends itself, see {@link SelfRepair}. A second one is kept, for somebody else. */
public class UltronCoreItem extends Item {

	public UltronCoreItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		if (SelfRepair.has(player)) {
			server.sendOverlayMessage(Component.translatable("message.mcu.ultron_core_known"));
			return InteractionResult.FAIL;
		}
		player.setAttached(UltronModule.SELF_REPAIR, true);
		player.getItemInHand(hand).consume(1, player);
		level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 0.7f);
		server.sendOverlayMessage(Component.translatable("message.mcu.ultron_core_used"));
		return InteractionResult.SUCCESS_SERVER;
	}
}
