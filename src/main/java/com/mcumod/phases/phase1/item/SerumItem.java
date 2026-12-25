package com.mcumod.phases.phase1.item;

import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.HeroStats;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A one-way drink: opens a hero path for good (super-soldier serum, gamma serum). */
public class SerumItem extends Item {

	private final String path;

	public SerumItem(Properties properties, String path) {
		super(properties);
		this.path = path;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (HeroPowers.has(player, path) || HeroPowers.refuses(player, path)) return InteractionResult.FAIL;
		return super.use(level, player, hand);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
		if (user instanceof ServerPlayer player && HeroPowers.refuses(player, path)) return stack; // came by the other power while drinking
		if (user instanceof ServerPlayer player && level instanceof ServerLevel server) {
			HeroPowers.grantPath(player, path);
			HeroStats.update(player);
			server.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1, player.getZ(), 40, 0.4, 0.8, 0.4, 0.3);
			level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 0.8f);
		}
		return super.finishUsingItem(stack, level, user);
	}
}
