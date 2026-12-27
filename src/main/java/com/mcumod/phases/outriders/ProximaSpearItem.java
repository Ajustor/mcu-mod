package com.mcumod.phases.outriders;

import com.mcumod.phases.outriders.entity.ThrownSpear;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Thrown, it goes through all who stand in a line, and comes back. */
public class ProximaSpearItem extends Item {

	private static final float THROWN = 11;
	private static final int REST = 24;

	public ProximaSpearItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel here)) return InteractionResult.CONSUME;
		ItemStack spear = player.getItemInHand(hand);
		player.getCooldowns().addCooldown(spear, REST);
		spear.hurtAndBreak(1, player, hand);
		if (spear.isEmpty()) return InteractionResult.CONSUME;
		ThrownSpear thrown = new ThrownSpear(here, player, spear.copy());
		player.setItemInHand(hand, ItemStack.EMPTY);
		thrown.configure(THROWN, 0);
		thrown.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 2.4f, 0);
		here.addFreshEntity(thrown);
		here.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1f, 1.25f);
		return InteractionResult.CONSUME;
	}
}
