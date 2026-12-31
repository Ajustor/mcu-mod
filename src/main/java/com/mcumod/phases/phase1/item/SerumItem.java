package com.mcumod.phases.phase1.item;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Serum;
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.skull.SkullModule;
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
	/** Which of the two that make a super-soldier, or null for another path. */
	private final Serum serum;

	public SerumItem(Properties properties, String path) {
		this(properties, path, null);
	}

	/** Also drunk by a super-soldier made by the other: it changes what they are. */
	public SerumItem(Properties properties, Serum serum) {
		this(properties, Serum.PATH, serum);
	}

	private SerumItem(Properties properties, String path, Serum serum) {
		super(properties);
		this.path = path;
		this.serum = serum;
	}

	/** Nothing in it that they have not got already, or something that keeps it out. */
	private boolean isUseless(Player player) {
		return (serum == null ? HeroPowers.has(player, path) : HeroPowers.has(player, serum)) || HeroPowers.refuses(player, path);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (isUseless(player)) return InteractionResult.FAIL;
		return super.use(level, player, hand);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
		if (user instanceof ServerPlayer player && isUseless(player)) return stack; // came by the other power while drinking
		if (user instanceof ServerPlayer player && level instanceof ServerLevel server) {
			if (serum == null) {
				HeroPowers.grantPath(player, path);
			} else {
				McuCore.PIPELINE.channels().end(new ServerPlayerCaster(player));
				SkullModule.undo(player);
				com.mcumod.phases.winter.WinterModule.undo(player);
				HeroPowers.inject(player, serum);
			}
			HeroStats.update(player);
			server.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1, player.getZ(), 40, 0.4, 0.8, 0.4, 0.3);
			level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 0.8f);
		}
		return super.finishUsingItem(stack, level, user);
	}
}
