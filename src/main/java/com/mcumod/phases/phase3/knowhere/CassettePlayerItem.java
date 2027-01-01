package com.mcumod.phases.phase3.knowhere;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** From the Earth, and from long ago. A click starts the tape, another one stops it; it plays on in a pocket. */
public class CassettePlayerItem extends Item {

	public CassettePlayerItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer owner)) return InteractionResult.SUCCESS;
		boolean on = !Mixtape.plays(owner);
		if (on) Mixtape.start(owner, 1f);
		else Mixtape.stop(owner);
		level.playSound(null, owner.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.6f, on ? 1.4f : 1.1f);
		owner.sendOverlayMessage(Component.translatable(on ? "message.mcu.cassette_on" : "message.mcu.cassette_off"));
		owner.getCooldowns().addCooldown(owner.getItemInHand(hand), 10);
		return InteractionResult.SUCCESS_SERVER;
	}
}
