package com.mcumod.phases.loki;

import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.Loki;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** What Loki wrote down for himself. Read once, it opens his path, and burns: each of those who beat him finds their own. */
public final class GrimoireItem extends Item {

	private static final double SHARED = 48;
	private static final String GIVEN = "mcu:loki_grimoire", BEATEN = Goal.deed(Goal.Kind.DEFEAT, "mcu:loki");

	public GrimoireItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (HeroPowers.has(player, LokiPath.PATH) || HeroPowers.refuses(player, LokiPath.PATH)) return InteractionResult.PASS;
		if (player instanceof ServerPlayer reader) {
			HeroPowers.grantPath(reader, LokiPath.PATH);
			LokiFx.show(reader.level(), LokiFx.Kind.COMES, reader.position(), reader.getBbHeight());
			level.playSound(null, reader.blockPosition(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.PLAYERS, 0.9f, 0.8f);
			player.getItemInHand(hand).consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}

	/** He fell: one for each of those who were there and neither know what is in it nor have one. */
	static void left(Loki fallen) {
		for (ServerPlayer player : ((net.minecraft.server.level.ServerLevel) fallen.level()).players()) {
			if (!Stories.takesPart(player) || player.distanceTo(fallen) > SHARED) continue;
			Stories.giveOnce(player, GIVEN);
			if (!HeroPowers.has(player, LokiPath.PATH) && !carries(player)) give(player);
		}
	}

	/** Those who beat him before there was anything to find: given when they come back, once. */
	static void owed(ServerPlayer player) {
		if (Stories.progress(player).deed(BEATEN) == 0 || !Stories.giveOnce(player, GIVEN) || HeroPowers.has(player, LokiPath.PATH) || carries(player)) return;
		give(player);
		player.sendSystemMessage(Component.translatable("message.mcu.loki_grimoire_owed"));
	}

	/** They gave its power up: another is for whoever beats him again, not for whoever comes back into the game. */
	static void renounced(ServerPlayer player) {
		Stories.giveOnce(player, GIVEN);
	}

	private static boolean carries(ServerPlayer player) {
		return player.getInventory().contains(stack -> stack.is(LokiModule.GRIMOIRE));
	}

	private static void give(ServerPlayer player) {
		player.getInventory().placeItemBackInInventory(new ItemStack(LokiModule.GRIMOIRE), Prediction.SERVER_ONLY);
	}
}
