package com.mcumod.phases.ultron;

import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase3.ability.NanoSuit;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** What the core of Ultron teaches: the suit that is worn mends itself, slowly, once nobody has struck it for a while.
 * One of nanites does not while it is worn, but mends faster in its housing, see {@link NanoSuit}. */
public final class SelfRepair {

	/** Ticks between two mends, and what part of a piece each brings back. */
	private static final int PERIOD = 40, PARTS = 100;

	private SelfRepair() {
	}

	public static boolean has(Player player) {
		return player.getAttachedOrElse(UltronModule.SELF_REPAIR, false);
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % PERIOD != 0) return;
			for (ServerPlayer player : server.getPlayerList().getPlayers()) if (has(player) && player.isAlive()) mend(player);
		});
	}

	private static void mend(ServerPlayer player) {
		// Remembered for two seconds: not in the middle of a fight.
		if (player.getLastDamageSource() != null) return;
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
			if (worn.getItem() instanceof MarkSuitPieceItem item && !NanoSuit.isNanites(item.suit()) && worn.isDamaged()) worn.setDamageValue(mended(worn.getDamageValue(), worn.getMaxDamage()));
		}
	}

	/** @return the damage that is left */
	static int mended(int damage, int most) {
		return Math.max(0, damage - Math.max(1, most / PARTS));
	}
}
