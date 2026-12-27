package com.mcumod.core.energy;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Anything held that shoots energy: the charge, the rest between two shots, the sound. It wears out as it shoots. */
public class EnergyShotItem extends Item {

	private final EnergyShot.Charge charge;
	private final int rest;
	private final SoundEvent sound;
	private final float pitch;

	/** @param rest ticks between two shots */
	public EnergyShotItem(Properties properties, EnergyShot.Charge charge, int rest, SoundEvent sound, float pitch) {
		super(properties);
		this.charge = charge;
		this.rest = rest;
		this.sound = sound;
		this.pitch = pitch;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		player.getCooldowns().addCooldown(stack, rest);
		if (level instanceof ServerLevel here) {
			Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
			double side = hand == InteractionHand.MAIN_HAND ? 0.3 : -0.3, yaw = Math.toRadians(player.getYRot());
			Vec3 from = eye.add(look.scale(0.6)).add(-Math.cos(yaw) * side, -0.15, -Math.sin(yaw) * side);
			EnergyShot.fire(here, player, from, eye.add(look.scale(24)), charge);
			here.playSound(null, from.x, from.y, from.z, sound, SoundSource.PLAYERS, 0.7f, pitch);
			stack.hurtAndBreak(1, player, hand);
		}
		return InteractionResult.CONSUME;
	}
}
