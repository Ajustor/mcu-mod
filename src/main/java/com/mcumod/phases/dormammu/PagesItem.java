package com.mcumod.phases.dormammu;

import com.mcumod.phases.dormammu.dark.DarkDimension;
import com.mcumod.phases.dormammu.entity.DarkRift;
import com.mcumod.phases.story.world.Garrison;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Read aloud, they open a rift to the Dark Dimension a few steps ahead, for anybody to go through. */
public class PagesItem extends Item {

	private static final int REST = 200;

	public PagesItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer server) || !(level instanceof ServerLevel here)) return InteractionResult.SUCCESS;
		String why = DarkDimension.isDark(level) ? "message.mcu.pages_there" : level.getDifficulty() == Difficulty.PEACEFUL ? "message.mcu.rift_peaceful" : null;
		Vec3 ahead = player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(4.5));
		Vec3 at = why == null ? Garrison.spot(here, ahead, 0, 2.5, 40) : null;
		if (why == null && at == null) why = "message.mcu.pages_room";
		if (why != null) {
			server.sendOverlayMessage(Component.translatable(why));
			return InteractionResult.FAIL;
		}
		DarkRift.open(here, at, DarkRift.Kind.DARK, DarkRift.SHORT);
		player.getCooldowns().addCooldown(player.getItemInHand(hand), REST);
		here.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.2f, 0.6f);
		return InteractionResult.SUCCESS_SERVER;
	}
}
