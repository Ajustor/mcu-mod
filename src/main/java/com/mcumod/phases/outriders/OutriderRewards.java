package com.mcumod.phases.outriders;

import com.mcumod.phases.hela.KeptWeapons;
import com.mcumod.phases.story.Stories;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** What a city that held leaves to each of those who held it, the first time: Proxima's spear, and what makes a dome of one's own last longer. */
public final class OutriderRewards {

	private OutriderRewards() {
	}

	/** At once, or as soon as they are up again and have a free place: it is written down with them until then. */
	public static void give(ServerPlayer player) {
		if (!Stories.giveOnce(player, "mcu:outriders_spoils")) return;
		KeptWeapons.owe(player, new ItemStack(OutriderItems.SPEAR));
		KeptWeapons.owe(player, new ItemStack(OutriderItems.AMPLIFIER));
		player.sendSystemMessage(Component.translatable("message.mcu.outriders_spoils"));
	}
}
