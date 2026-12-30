package com.mcumod.phases.story.item;

import com.mcumod.phases.loki.TwinDaggers;
import com.mcumod.phases.story.entity.LokiDagger;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Quick in the hand; thrown, it is an image of it that flies, and it never leaves the hand. That wears it out. */
public class LokiDaggerItem extends Item {

	private static final int REST = 16;
	private static final float THROWN = 6;

	public LokiDaggerItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		player.getCooldowns().addCooldown(stack, REST);
		if (level instanceof ServerLevel here) {
			Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
			double side = hand == InteractionHand.MAIN_HAND ? 0.3 : -0.3, yaw = Math.toRadians(player.getYRot());
			Vec3 from = eye.add(look.scale(0.4)).add(-Math.cos(yaw) * side, -0.15, -Math.sin(yaw) * side);
			LokiDagger.cast(here, player, from, eye.add(look.scale(24)), 1.7, THROWN);
			here.playSound(null, from.x, from.y, from.z, SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.7f, 1.7f);
			if (player instanceof ServerPlayer thrower) TwinDaggers.thrown(thrower);
			if (!TwinDaggers.knows(player)) stack.hurtAndBreak(1, player, hand); // light does not wear out
		}
		return InteractionResult.SUCCESS;
	}
}
