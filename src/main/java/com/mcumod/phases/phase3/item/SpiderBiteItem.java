package com.mcumod.phases.phase3.item;

import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A spider out of an Oscorp laboratory, in its jar. Opening the jar is enough: it bites, a fever, then the powers. */
public class SpiderBiteItem extends Item {

	public SpiderBiteItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (HeroPowers.has(player, SpiderAbilities.PATH) || HeroPowers.refuses(player, SpiderAbilities.PATH)) return InteractionResult.FAIL;
		if (player instanceof ServerPlayer bitten && level instanceof ServerLevel server) {
			ItemStack jar = player.getItemInHand(hand);
			jar.consume(1, player);
			if (bitten.getHealth() > 2f) bitten.hurtServer(server, bitten.damageSources().cactus(), 1f);
			bitten.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, false, false, true));
			HeroPowers.grantPath(bitten, SpiderAbilities.PATH);
			level.playSound(null, player.blockPosition(), SoundEvents.SPIDER_HURT, SoundSource.PLAYERS, 0.8f, 1.7f);
			level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8f, 1.3f);
		}
		return InteractionResult.SUCCESS;
	}
}
