package com.mcumod.phases.thanos;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.thanos.entity.ThrownBlade;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The double blade of Thanos: right click sweeps everybody in front, crouched it is thrown and comes back. */
public class DoubleBladeItem extends Item {

	private static final int SWEEP = 34;
	private static final float SWEPT = 9, THROWN = 11;

	public DoubleBladeItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(level instanceof ServerLevel here)) return InteractionResult.SUCCESS;
		if (player.isShiftKeyDown()) {
			stack.hurtAndBreak(1, player, hand);
			if (stack.isEmpty()) return InteractionResult.SUCCESS_SERVER;
			ThrownBlade one = new ThrownBlade(here, player, stack.copy());
			one.configure(THROWN, 2);
			one.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, 1.5f, 0f);
			// In the air it is no longer in the hand, whoever holds it.
			player.setItemInHand(hand, ItemStack.EMPTY);
			here.addFreshEntity(one);
			here.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1f, 0.7f);
			return InteractionResult.SUCCESS_SERVER;
		}
		for (LivingEntity e : Combat.inCone(player, 4.2, 80)) {
			if (e.hurtServer(here, player.damageSources().playerAttack(player), SWEPT)) Combat.knock(e, e.position().subtract(player.position()), 0.7, 0.2);
		}
		here.sendParticles(ParticleTypes.SWEEP_ATTACK, player.getX() + player.getLookAngle().x * 1.8, player.getY() + 1, player.getZ() + player.getLookAngle().z * 1.8, 5, 0.9, 0.1, 0.9, 0);
		here.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 0.6f);
		stack.hurtAndBreak(1, player, hand);
		player.getCooldowns().addCooldown(stack, SWEEP);
		return InteractionResult.SUCCESS_SERVER;
	}
}
