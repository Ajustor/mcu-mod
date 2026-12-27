package com.mcumod.phases.story.item;

import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.NickFury;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Two buttons and a screen: Nick Fury comes to whoever presses them, wherever that is. */
public class PagerItem extends Item {

	public PagerItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer caller)) return InteractionResult.SUCCESS;
		if (!Stories.takesPart(caller)) return InteractionResult.FAIL;
		String refused = NickFury.page(caller);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.8f, refused == null ? 1.8f : 0.7f);
		player.sendOverlayMessage(Component.translatable(refused == null ? "message.mcu.fury_comes" : refused));
		player.getCooldowns().addCooldown(player.getItemInHand(hand), refused == null ? 200 : 40);
		return InteractionResult.SUCCESS_SERVER;
	}
}
