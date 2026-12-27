package com.mcumod.phases.story.item;

import com.mcumod.phases.story.entity.EnergyBolt;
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

/** A gun taken from its owner. It wears out; a cell of the Tesseract, at an anvil, mends it. */
public class EnergyWeaponItem extends Item {

	/** @param rest ticks between two shots */
	public record Shot(float damage, float blast, double speed, int rest, int colour, SoundEvent sound, float pitch) {
	}

	private final Shot shot;

	public EnergyWeaponItem(Properties properties, Shot shot) {
		super(properties);
		this.shot = shot;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		player.getCooldowns().addCooldown(stack, shot.rest());
		if (level instanceof ServerLevel here) {
			Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
			double side = hand == InteractionHand.MAIN_HAND ? 0.3 : -0.3, yaw = Math.toRadians(player.getYRot());
			Vec3 from = eye.add(look.scale(0.4)).add(-Math.cos(yaw) * side, -0.2, -Math.sin(yaw) * side);
			EnergyBolt.fire(here, player, from, eye.add(look.scale(24)), shot.speed(), shot.damage(), shot.blast(), shot.colour());
			here.playSound(null, from.x, from.y, from.z, shot.sound(), SoundSource.PLAYERS, 0.7f, shot.pitch());
			stack.hurtAndBreak(1, player, hand);
		}
		return InteractionResult.CONSUME;
	}
}
