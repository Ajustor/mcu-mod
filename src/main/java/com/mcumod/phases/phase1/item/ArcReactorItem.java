package com.mcumod.phases.phase1.item;

import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Using it installs the reactor in the player's chest: sets the "Iron Man" path in {@link HeroProfile}
 * (synced to every client, which makes the chest layer visible) and consumes the item. If there is already another
 * one, they are swapped, even in a suit: it never goes without power.
 */
public class ArcReactorItem extends Item {

	private final ArcReactor reactor;

	public ArcReactorItem(Properties properties, ArcReactor reactor) {
		super(properties);
		this.reactor = reactor;
	}

	public ArcReactor reactor() {
		return reactor;
	}

	/** The reactor in the player's chest as an item, empty without one. */
	public static ItemStack installed(Player player) {
		ArcReactor reactor = ArcReactor.inChest(player);
		return reactor == null ? ItemStack.EMPTY : new ItemStack(Phase1Items.reactor(reactor));
	}

	/** Out of the chest, for good; the item is the caller's to give back. What they know is kept, for the day they have one again. */
	public static void uninstall(ServerPlayer player) {
		HeroPowers.remember(player);
		player.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(player).without(HeroProfile.IRON_MAN));
	}

	/** Puts it in the chest; whatever was there is the caller's to give back. */
	public static void install(ServerPlayer player, ArcReactor reactor) {
		player.setAttached(McuAttachments.ARC_REACTOR, reactor.ordinal());
		HeroPowers.grantPath(player, HeroProfile.IRON_MAN);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack before = installed(player);
		if (before.is(this) || HeroPowers.refuses(player, HeroProfile.IRON_MAN)) return InteractionResult.FAIL;
		if (player instanceof ServerPlayer serverPlayer) {
			install(serverPlayer, reactor);
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.6f);
			ItemStack held = player.getItemInHand(hand);
			held.consume(1, player);
			// The game empties the hand afterwards: what is put there has to be handed over to it.
			if (held.isEmpty()) return InteractionResult.SUCCESS.heldItemTransformedTo(before);
			if (!before.isEmpty()) player.getInventory().placeItemBackInInventory(before, Prediction.SERVER_ONLY);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		if (reactor == ArcReactor.PALLADIUM) return;
		line(lines, "energy", reactor.output / ArcReactor.PALLADIUM.output - 1f);
		line(lines, "power", reactor.power);
		line(lines, "cooling", reactor.cooling);
	}

	private static void line(Consumer<Component> lines, String what, float amount) {
		lines.accept(Component.translatable("tooltip.mcu.reactor_" + what, Math.round(amount * 100)).withStyle(ChatFormatting.AQUA));
	}
}
