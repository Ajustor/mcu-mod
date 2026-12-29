package com.mcumod.phases.stark;

import com.mcumod.McuMod;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.ArcReactorItem;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.stark.ward.Lent;
import com.mojang.serialization.Codec;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The arc reactor of a suit itself. It is in the chestplate, on the side of the torso when that comes apart, and goes wherever the chestplate
 * goes: always moved, never copied. What it does for whoever wears it is for {@link ArcReactor} and {@link HeroPowers} to say, what it does for
 * the battery for {@link StarkPower}.
 */
public final class SuitReactor {

	/** Absent without one: so it is in the suits of before. */
	private static final DataComponentType<ArcReactor> REACTOR = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, McuMod.id("suit_reactor"),
			DataComponentType.<ArcReactor>builder().persistent(Codec.INT.xmap(ArcReactor::at, ArcReactor::ordinal))
					.networkSynchronized(ByteBufCodecs.VAR_INT.map(ArcReactor::at, ArcReactor::ordinal)).build());

	private SuitReactor() {
	}

	/** While registries are open. */
	public static void register() {
		ArcReactor.suit = player -> get(player.getItemBySlot(EquipmentSlot.CHEST));
		// Those who have one from before there was anything to remember.
		ServerPlayConnectionEvents.JOIN.register((connection, sender, server) -> HeroPowers.remember(connection.player));
	}

	/** There is room for one in that chestplate. The nanites live on the one in the chest, the Hulkbuster takes none. */
	public static boolean fits(ItemStack chest) {
		return chest.getItem() instanceof MarkSuitPieceItem item && item.piece() == SuitPiece.CHEST && item.suit().isPowered() && !item.suit().isCarrierOnly() && SuitParts.of(chest).contains(SuitPart.TORSO);
	}

	/** A chestplate of Iron Man all the same, whose wearer has to be told why it does not take any. */
	private static boolean isClosed(ItemStack chest) {
		return chest.getItem() instanceof MarkSuitPieceItem item && item.piece() == SuitPiece.CHEST && item.suit().isPowered() && item.suit().isCarrierOnly();
	}

	/** The one in that chestplate, or null. */
	public static ArcReactor get(ItemStack chest) {
		return chest.has(REACTOR) && fits(chest) ? chest.get(REACTOR) : null;
	}

	/** The same as an item, empty without one. */
	public static ItemStack item(ItemStack chest) {
		ArcReactor reactor = get(chest);
		return reactor == null ? ItemStack.EMPTY : new ItemStack(Phase1Items.reactor(reactor));
	}

	/** @param reactor null to leave it without one; whatever was there is the caller's to give back */
	public static void set(ItemStack chest, ArcReactor reactor) {
		if (reactor == null) chest.remove(REACTOR);
		else if (fits(chest)) chest.set(REACTOR, reactor);
	}

	/** For a share without the torso. */
	public static void forget(ItemStack share) {
		share.remove(REACTOR);
	}

	/** Takes it out of a chestplate that is no more. */
	public static ItemStack takeOut(ItemStack chest) {
		ItemStack reactor = item(chest);
		set(chest, null);
		return reactor;
	}

	/** The name of what is in there, and what the battery gets out of it. */
	public static void describe(ItemStack chest, Consumer<Component> lines) {
		ArcReactor reactor = get(chest);
		if (reactor == null) return;
		Component name = item(chest).getHoverName();
		lines.accept((SuitCharge.isIn(chest) ? Component.translatable("tooltip.mcu.suit_reactor_regain", name, StarkPower.regain(reactor)) : Component.translatable("tooltip.mcu.suit_reactor", name))
				.withStyle(ChatFormatting.AQUA));
	}

	// ------------------------------------------------------------------------------------------------ by hand

	/**
	 * A right click on a chestplate in an inventory, as on a bag: a reactor goes in, and the one that was there comes out; with nothing in hand it
	 * comes out. Both sides do it, and in creative the player's own alone.
	 *
	 * @return whether the click is used up
	 */
	public static boolean click(ItemStack chest, ItemStack held, Slot slot, ClickAction click, Player player, SlotAccess hand) {
		ArcReactorItem in = held.getItem() instanceof ArcReactorItem item ? item : null;
		if (click != ClickAction.SECONDARY || in == null && (!held.isEmpty() || get(chest) == null)) return false;
		if (isClosed(chest)) return refuse(player, "no_room");
		if (!fits(chest)) return false;
		if (Lent.is(chest)) return refuse(player, "lent");
		// One bolted on cannot be taken off by hand, but its reactor can.
		boolean own = slot.container instanceof Inventory inventory && inventory.player == player && slot.getContainerSlot() == Inventory.INVENTORY_SIZE + EquipmentSlot.CHEST.getIndex();
		if (!own && !slot.allowModification(player)) return false;
		ItemStack before = item(chest);
		if (in != null && (in.reactor() == get(chest) || held.getCount() > 1 && !before.isEmpty())) return true; // nothing to change, or nowhere to put the other
		set(chest, in == null ? null : in.reactor());
		slot.set(chest); // the hero equipment only hands out copies
		if (in != null && held.getCount() > 1) held.shrink(1);
		else hand.set(before);
		player.playSound(in == null ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.BEACON_ACTIVATE, 0.8f, 1.6f);
		return true;
	}

	/** Only once: the click is seen by both sides, and in creative by the player's alone. */
	private static boolean refuse(Player player, String why) {
		if (player.level().isClientSide()) player.sendOverlayMessage(words(why));
		return true;
	}

	private static Component words(String why) {
		return Component.translatable("message.mcu.suit_reactor." + why).withStyle(ChatFormatting.RED);
	}

	/** Somebody clicks with a reactor in hand on a suit that is not theirs. */
	public static void notTheirs(ServerPlayer player) {
		player.sendOverlayMessage(words("not_yours"));
	}

	/**
	 * The owner of a suit that stands there clicks on it with a reactor in hand, which goes in; the one that was there is in their hand instead.
	 *
	 * @param chest its chestplate, changed in place, or whatever is there of it
	 * @return whether it was changed
	 */
	public static boolean give(ServerPlayer player, InteractionHand hand, ItemStack chest) {
		ItemStack held = player.getItemInHand(hand);
		if (!(held.getItem() instanceof ArcReactorItem in)) return false;
		if (!fits(chest)) {
			player.sendOverlayMessage(words(isClosed(chest) ? "no_room" : "no_torso"));
			return false;
		}
		if (in.reactor() == get(chest)) return false;
		ItemStack before = item(chest);
		set(chest, in.reactor());
		// In creative too: it is moved, like any other.
		ItemStack left = held.copyWithCount(held.getCount() - 1);
		player.setItemInHand(hand, left.isEmpty() ? before : left);
		if (!left.isEmpty() && !before.isEmpty()) player.getInventory().placeItemBackInInventory(before, Prediction.SERVER_ONLY);
		return true;
	}

	/** It starts. */
	public static void sound(ServerLevel level, LivingEntity suit) {
		level.playSound(null, suit.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.6f);
	}

	// ------------------------------------------------------------------------------------------------ when the chestplate is no more

	/** Worn out by the blows: whoever has it on keeps the reactor. That of a suit they were lent is left on the ground, for its owner. */
	public static void broken(LivingEntity wearer, ItemStack chest) {
		ItemStack reactor = takeOut(chest);
		if (reactor.isEmpty() || !(wearer.level() instanceof ServerLevel level)) return;
		if (wearer instanceof ServerPlayer player && player.isAlive() && !Lent.is(chest)) player.getInventory().placeItemBackInInventory(reactor, Prediction.SERVER_ONLY);
		else wearer.spawnAtLocation(level, reactor);
	}
}
