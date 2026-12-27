package com.mcumod.phases.dormammu;

import com.mcumod.phases.dormammu.BreachRules.Cause;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Broken in the hand, crouching, for nobody does that by mistake: a breach opens right there. The way in for whoever does not follow the story. */
public class SealItem extends Item {

	public SealItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer server) || !(level instanceof ServerLevel here)) return InteractionResult.SUCCESS;
		String why = Breaches.refusal(here);
		if (why == null && !player.isShiftKeyDown()) why = "message.mcu.seal_sure";
		if (why == null && !here.isPositionEntityTicking(player.blockPosition())) why = "message.mcu.breach_elsewhere";
		if (why != null) {
			server.sendOverlayMessage(Component.translatable(why));
			return InteractionResult.FAIL;
		}
		if (!Breaches.start(here, player.blockPosition(), Cause.SEAL)) return InteractionResult.FAIL;
		player.getItemInHand(hand).consume(1, player);
		here.playSound(null, player.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.4f, 0.5f);
		here.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1.2, player.getZ(), 80, 0.3, 0.4, 0.3, 0.3);
		return InteractionResult.SUCCESS_SERVER;
	}
}
