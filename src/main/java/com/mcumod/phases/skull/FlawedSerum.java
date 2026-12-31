package com.mcumod.phases.skull;

import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Serum;
import com.mcumod.phases.phase1.item.SerumItem;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.RedSkull;
import com.mcumod.phases.story.item.StoryItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** What HYDRA stole from Erskine before it was ready. One for each player, whoever they have it from, and another if they give its power up; never crafted. */
public final class FlawedSerum extends SerumItem {

	private static final double SHARED = 48;
	private static final String GIVEN = "mcu:flawed_serum", ARMED = "mcu:skull_pistol", BEATEN = Goal.deed(Goal.Kind.DEFEAT, "mcu:red_skull");

	public FlawedSerum(Properties properties) {
		super(properties, Serum.FLAWED);
	}

	/** The first time, with something to use it with. */
	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
		ItemStack left = super.finishUsingItem(stack, level, user);
		if (user instanceof ServerPlayer player && HeroPowers.has(player, Serum.FLAWED) && Stories.giveOnce(player, ARMED) && !player.getInventory().contains(s -> s.is(StoryItems.SKULL_PISTOL))) hand(player, new ItemStack(StoryItems.SKULL_PISTOL));
		return left;
	}

	/** They gave up what it made of them: they may earn another, by either of the ways there are. */
	static void renounced(ServerPlayer player) {
		if (HeroPowers.serum(player) == Serum.FLAWED) Stories.giveAgain(player, GIVEN);
	}

	/** Theirs, once in a life or since they gave its power up, however they earned it. False if they had it already. */
	public static boolean give(ServerPlayer player) {
		if (!Stories.giveOnce(player, GIVEN)) return false;
		hand(player, new ItemStack(SkullModule.FLAWED_SERUM));
		return true;
	}

	/** He fell: one for each of those who were there against him. */
	static void left(RedSkull fallen) {
		for (ServerPlayer player : ((ServerLevel) fallen.level()).players()) {
			if (Stories.takesPart(player) && player.distanceTo(fallen) <= SHARED && !Sides.areComrades(fallen, player)) give(player);
		}
	}

	/** Those who beat him before he had any on him: when they come back. Not whoever had theirs and gave its power up, who has to earn it again. */
	static void owed(ServerPlayer player) {
		if (Stories.progress(player).deed("given:" + GIVEN) == 0 && Stories.progress(player).deed(BEATEN) > 0 && give(player)) player.sendSystemMessage(Component.translatable("message.mcu.flawed_serum_owed"));
	}

	private static void hand(ServerPlayer player, ItemStack stack) {
		player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
	}
}
