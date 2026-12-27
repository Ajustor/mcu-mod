package com.mcumod.phases.hela;

import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What Hela leaves to each of those who beat her: her sword and her antlers, one of each. The rest is in her loot table. */
public final class HelaRewards {

	private HelaRewards() {
	}

	public static void give(ServerPlayer player) {
		player.removeAttached(HelaModule.BRIDGE_HELD);
		boolean more = false;
		if (!player.getInventory().contains(s -> s.is(HelaItems.NECROSWORD))) more |= hand(player, HelaItems.NECROSWORD);
		if (!player.getInventory().contains(s -> s.is(HelaItems.headdress())) && !Gear.get(player, GearSlot.FACE).is(HelaItems.headdress())) more |= hand(player, HelaItems.headdress());
		if (more) player.sendSystemMessage(Component.translatable("message.mcu.hela_spoils"));
	}

	/** At once, or as soon as they are up again and have a free place. */
	private static boolean hand(ServerPlayer player, Item item) {
		KeptWeapons.owe(player, new ItemStack(item));
		return true;
	}
}
