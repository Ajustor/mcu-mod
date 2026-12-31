package com.mcumod.phases.falcon;

import com.mcumod.McuMod;
import com.mcumod.phases.story.Stories;
import com.mojang.serialization.Codec;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Read once, known for ever, and good for the next one to read: nobody makes wings without having seen them. */
public final class FalconPlans extends Item {

	/** On whoever has read them. Survives death. */
	public static final AttachmentType<Boolean> KNOWN = AttachmentRegistry.create(McuMod.id("falcon_plans"), b -> b.persistent(Codec.BOOL).copyOnDeath().syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	FalconPlans(Properties properties) {
		super(properties);
	}

	public static boolean knows(Player player) {
		return player.getAttachedOrElse(KNOWN, false);
	}

	/** Whether that may leave a workbench for them. They are told why not. */
	public static boolean mayMake(ServerPlayer player, ItemStack made) {
		if (!made.is(FalconItems.WINGS) || knows(player) || player.isCreative()) return true;
		player.sendOverlayMessage(Component.translatable("message.mcu.falcon.plans"));
		return false;
	}

	static void learn(ServerPlayer player) {
		player.setAttached(KNOWN, true);
		Stories.had(player, "mcu:falcon_plans");
		player.level().getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, McuMod.id("falcon_wings"))).ifPresent(recipe -> player.awardRecipes(List.of(recipe)));
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (user instanceof ServerPlayer player) {
			boolean known = knows(player);
			if (!known) learn(player);
			player.sendOverlayMessage(Component.translatable(known ? "message.mcu.falcon.known" : "message.mcu.falcon.learnt"));
			player.level().playSound(null, player.blockPosition(), known ? SoundEvents.BOOK_PAGE_TURN : SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 1f, 1f);
		}
		return InteractionResult.SUCCESS;
	}
}
