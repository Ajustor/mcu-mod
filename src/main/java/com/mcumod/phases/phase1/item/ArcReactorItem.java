package com.mcumod.phases.phase1.item;

import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Using it installs the reactor in the player's chest: sets the "Iron Man" path in {@link HeroProfile}
 * (synced to every client, which makes the chest layer visible) and consumes the item.
 */
public class ArcReactorItem extends Item {

	public ArcReactorItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		HeroProfile profile = player.getAttachedOrCreate(McuAttachments.HERO_PROFILE);
		if (profile.ironMan()) return InteractionResult.FAIL;
		if (!level.isClientSide()) {
			HeroPowers.grantPath((ServerPlayer) player, HeroProfile.IRON_MAN);
			ItemStack stack = player.getItemInHand(hand);
			stack.consume(1, player);
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.6f);
		}
		return InteractionResult.SUCCESS;
	}
}
