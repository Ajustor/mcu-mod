package com.mcumod.phases.winter;

import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Serum;
import com.mcumod.phases.phase1.item.SerumItem;
import com.mcumod.phases.story.Stories;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;

/** What HYDRA gave its best weapon. One for each player who decided what became of him, and another if they give its power up; never crafted. */
public final class WinterSerum extends SerumItem {

	private static final String GIVEN = "mcu:winter_serum";

	public WinterSerum(Properties properties) {
		super(properties, Serum.WINTER);
	}

	/** Theirs, once in a life or since they gave its power up. False if they had it already. */
	public static boolean give(ServerPlayer player) {
		if (!Stories.giveOnce(player, GIVEN)) return false;
		player.getInventory().placeItemBackInInventory(new ItemStack(WinterModule.SERUM), Prediction.SERVER_ONLY);
		return true;
	}

	/** Given up: another is with whoever keeps watch over what he left, see {@link #owed}. */
	static void renounced(ServerPlayer player) {
		if (HeroPowers.serum(player) == Serum.WINTER) Stories.giveAgain(player, GIVEN);
	}

	/** Whether they may have another: they had decided of his fate, and gave its power up since. */
	public static boolean owed(ServerPlayer player) {
		return Stories.progress(player).isDone("mcu:ghost/friend") || Stories.progress(player).isDone("mcu:ghost_orders/friend");
	}
}
