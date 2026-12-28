package com.mcumod.client.fx;

import com.mcumod.core.McuSounds;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Around somebody who becomes the Hulk: a heartbeat for each surge, the shirt torn apart, the ground giving in, the roar. */
public final class HulkFx {

	private HulkFx() {
	}

	/** @param age ticks since the change began */
	public static void tick(ClientLevel level, Player player, long age, boolean growing) {
		RandomSource random = level.getRandom();
		if (!growing) {
			if (age == 0) CastFxHandler.sound(level, player, SoundEvents.RAVAGER_STUNNED, 0.8f, 0.7f);
			if (age < HulkAbilities.SHRINK && age % 3 == 0) {
				level.addParticle(ParticleTypes.CLOUD, player.getRandomX(0.6), player.getY() + 0.3 + random.nextDouble() * 1.6, player.getRandomZ(0.6), 0, 0.04, 0);
			}
			return;
		}
		if (age < HulkAbilities.GROW && age % 2 == 0) {
			level.addParticle(ParticleTypes.HAPPY_VILLAGER, player.getRandomX(0.9), player.getY() + random.nextDouble() * 2, player.getRandomZ(0.9), 0, 0.1, 0);
		}
		if (HulkAbilities.isSurge(age)) {
			CastFxHandler.sound(level, player, SoundEvents.WARDEN_HEARTBEAT, 1.6f, 0.8f + age * 0.012f);
			CastFxHandler.ring(level, player, ParticleTypes.CLOUD, 10, 0.12);
			DynamicLights.flash(player.position().add(0, 1.2, 0), 9, 5);
			BlockState ground = level.getBlockState(player.getOnPos());
			if (!ground.isAir()) for (int i = 0; i < 14; i++) {
				level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), player.getRandomX(0.8), player.getY() + 0.1, player.getRandomZ(0.8), 0, 0.25, 0);
			}
		}
		if (age == BodyAnim.TEAR) {
			CastFxHandler.sound(level, player, SoundEvents.WOOL_BREAK, 1.4f, 0.6f);
			BlockParticleOption shirt = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.WOOL.pick(DyeColor.WHITE).defaultBlockState());
			for (int i = 0; i < 30; i++) {
				level.addParticle(shirt, player.getRandomX(0.7), player.getY() + 0.8 + random.nextDouble(), player.getRandomZ(0.7),
						random.nextGaussian() * 0.25, 0.2, random.nextGaussian() * 0.25);
			}
		}
		if (age == HulkAbilities.GROW) {
			CastFxHandler.sound(level, player, McuSounds.HULK_ROAR, 1.6f, 0.95f);
			CastFxHandler.ring(level, player, ParticleTypes.CLOUD, 40, 0.5);
			CastFxHandler.ring(level, player, ParticleTypes.CAMPFIRE_COSY_SMOKE, 14, 0.12);
			DynamicLights.flash(player.position().add(0, 1.6, 0), 13, 8);
		}
	}
}
