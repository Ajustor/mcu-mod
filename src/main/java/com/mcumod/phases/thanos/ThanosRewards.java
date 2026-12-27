package com.mcumod.phases.thanos;

import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.hela.KeptWeapons;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.story.Stories;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What Thanos leaves to each of those who fought him: his blade, and his armour cut to their size. Never a stone. */
public final class ThanosRewards {

	private ThanosRewards() {
	}

	public static void give(ServerPlayer player) {
		Stories.used(player, ThanosModule.BEATEN);
		List<Item> spoils = new ArrayList<>(List.of(ThanosItems.BLADE));
		for (SuitPiece piece : SuitPiece.values()) spoils.add(Phase1Items.piece(Phase3Suits.THANOS, piece));
		spoils.removeIf(item -> has(player, item));
		spoils.forEach(item -> KeptWeapons.owe(player, new ItemStack(item)));
		if (!spoils.isEmpty()) player.sendSystemMessage(Component.translatable("message.mcu.thanos_spoils"));
	}

	private static boolean has(ServerPlayer player, Item item) {
		if (player.getInventory().contains(s -> s.is(item))) return true;
		for (EquipmentSlot slot : EquipmentSlot.values()) if (player.getItemBySlot(slot).is(item)) return true;
		return false;
	}
}
