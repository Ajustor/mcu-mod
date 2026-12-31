package com.mcumod.phases.phase2.ability;

import com.mcumod.core.attachment.GearContents;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * What a suit that comes to its owner (suitcase, pod, Hulkbuster) was put on over. It stays on the body, not in the
 * inventory: each piece waits underneath and is worn again as soon as the one above is gone, whatever took it away.
 */
public final class UnderSuit {

	private UnderSuit() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (!(victim instanceof ServerPlayer player) || player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) return;
			for (ItemStack stack : contents(player).stacks()) if (!stack.isEmpty()) player.spawnAtLocation(player.level(), stack.copy());
			player.setAttached(McuAttachments.UNDER_SUIT, GearContents.EMPTY);
		});
	}

	private static GearContents contents(ServerPlayer player) {
		return player.getAttachedOrElse(McuAttachments.UNDER_SUIT, GearContents.EMPTY);
	}

	/** A copy. */
	public static ItemStack get(ServerPlayer player, SuitPiece piece) {
		return contents(player).get(piece.ordinal()).copy();
	}

	private static void set(ServerPlayer player, SuitPiece piece, ItemStack stack) {
		player.setAttached(McuAttachments.UNDER_SUIT, contents(player).with(piece.ordinal(), stack));
	}

	/** Out of there: whoever asks has it now. */
	public static ItemStack take(ServerPlayer player, SuitPiece piece) {
		ItemStack under = get(player, piece);
		set(player, piece, ItemStack.EMPTY);
		return under;
	}

	/** A piece that closes over whatever is worn already. */
	public static boolean goesOver(ItemStack stack) {
		return stack.getItem() instanceof MarkSuitPieceItem piece && switch (piece.equipMode()) {
			case SUITCASE, POD, ORBITAL, NANOTECH -> true;
			default -> false;
		};
	}

	/** Something is under that piece already, and another layer would not fit. */
	public static boolean isFull(ServerPlayer player) {
		for (SuitPiece piece : SuitPiece.values()) if (!get(player, piece).isEmpty()) return true;
		return false;
	}

	/** Leaves it under the piece being put on. False when there already is something there. */
	public static boolean keep(ServerPlayer player, SuitPiece piece, ItemStack stack) {
		if (!get(player, piece).isEmpty()) return false;
		set(player, piece, stack);
		return true;
	}

	/** Every piece with nothing over it any more is worn again; it waits if neither body nor inventory has room. */
	public static void update(ServerPlayer player) {
		if (!player.isAlive()) return;
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack under = get(player, piece);
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			ItemStack worn = player.getItemBySlot(slot);
			if (under.isEmpty() || goesOver(worn)) continue;
			int free = player.getInventory().getFreeSlot();
			if (worn.isEmpty()) player.setItemSlot(slot, under);
			else if (free >= 0) player.getInventory().setItem(free, under);
			else continue;
			set(player, piece, ItemStack.EMPTY);
		}
	}
}
