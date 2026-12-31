package com.mcumod.phases.story.item;

import com.mcumod.core.network.CastEventPayload;
import com.mcumod.phases.story.entity.EnergyBolt;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.HumanoidArm;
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

	/** How it is held. @see com.mcumod.phases.story.entity.Trooper#muzzle */
	public enum Grip {
		/** In line with the arm. */
		PISTOL,
		/** With both hands, in front of the face. */
		RIFLE,
		/** Under the arm. */
		LANCE
	}

	private final Shot shot;
	private final Grip grip;

	public EnergyWeaponItem(Properties properties, Shot shot, Grip grip) {
		super(properties);
		this.shot = shot;
		this.grip = grip;
	}

	public Grip grip() {
		return grip;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		player.getCooldowns().addCooldown(stack, shot.rest());
		if (level instanceof ServerLevel here) {
			Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
			// Between where others see the barrel, and where one does at the edge of the screen.
			double away = grip == Grip.RIFLE ? 0.2 : 0.3, side = hand.asArm(player.getMainArm()) == HumanoidArm.RIGHT ? away : -away, yaw = Math.toRadians(player.getYRot());
			double down = grip == Grip.LANCE && !player.isCrouching() ? 0.45 : 0.2; // crouching, it still has to go over the wall one looks over
			Vec3 from = eye.add(look.scale(0.4)).add(-Math.cos(yaw) * side, -down, -Math.sin(yaw) * side);
			EnergyBolt.fire(here, player, from, eye.add(look.scale(24)), shot.speed(), shot.damage(), shot.blast(), shot.colour());
			here.playSound(null, from.x, from.y, from.z, shot.sound(), SoundSource.PLAYERS, 0.7f, shot.pitch());
			CastEventPayload shown = new CastEventPayload(player.getId(), BuiltInRegistries.ITEM.getKey(this).toString(), hand.ordinal());
			for (ServerPlayer one : PlayerLookup.tracking(player)) if (one != player) ServerPlayNetworking.send(one, shown);
			if (player instanceof ServerPlayer self) ServerPlayNetworking.send(self, shown); // the arm goes up with it
			stack.hurtAndBreak(1, player, hand);
		}
		return InteractionResult.CONSUME;
	}
}
