package com.mcumod.phases.phase3.space;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Bottles of oxygen, and what they are plugged into: two on the back of the space suit, one on the mask of the Guardians. */
public final class Oxygen {

	/** What a full bottle holds, in ticks: five minutes. */
	public static final int FULL = 6000;

	/** What is left in a bottle. */
	public static final DataComponentType<Integer> LEFT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, McuMod.id("oxygen"),
			DataComponentType.<Integer>builder().persistent(Codec.intRange(0, FULL)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
	/** What is left in each of the bottles plugged into a suit or a mask. */
	public static final DataComponentType<List<Integer>> TANKS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, McuMod.id("oxygen_tanks"),
			DataComponentType.<List<Integer>>builder().persistent(Codec.intRange(0, FULL).listOf(0, 2)).networkSynchronized(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(2))).build());

	private Oxygen() {
	}

	/** Loads the class, and so registers the two components while it is still time. */
	static void bootstrap() {
	}

	/** How many bottles can be plugged into that, 0 for most things. */
	public static int room(ItemStack stack) {
		if (!(stack.getItem() instanceof MarkSuitPieceItem worn)) return 0;
		return worn.suit() == Phase3Suits.SPACE_SUIT && worn.piece() == SuitPiece.CHEST ? 2 : worn.suit() == Phase3Suits.SPACE_MASK ? 1 : 0;
	}

	public static List<Integer> tanks(ItemStack stack) {
		return stack.getOrDefault(TANKS, List.of());
	}

	public static int left(ItemStack stack) {
		int sum = 0;
		for (int one : tanks(stack)) sum += one;
		return sum;
	}

	public static ItemStack bottle(int left) {
		ItemStack bottle = new ItemStack(Phase3Items.OXYGEN_TANK);
		bottle.set(LEFT, left);
		return bottle;
	}

	/** Plugs in a bottle; what comes out in exchange: nothing, the emptiest one if there was no room, or null if it has no less. */
	static ItemStack plug(ItemStack into, int left) {
		List<Integer> now = new ArrayList<>(tanks(into));
		ItemStack out = ItemStack.EMPTY;
		if (now.size() >= room(into)) {
			int least = now.indexOf(java.util.Collections.min(now));
			if (now.get(least) >= left) return null;
			out = bottle(now.remove(least));
		}
		now.add(left);
		into.set(TANKS, List.copyOf(now));
		return out;
	}

	/** Takes one out, the emptiest first; empty if there is none. */
	public static ItemStack unplug(ItemStack from) {
		List<Integer> now = new ArrayList<>(tanks(from));
		if (now.isEmpty()) return ItemStack.EMPTY;
		int one = java.util.Collections.min(now);
		now.remove((Integer) one);
		from.set(TANKS, List.copyOf(now));
		return bottle(one);
	}

	/** Changes what is left, spread over the bottles: the emptiest is used up first, the fullest topped up first. */
	private static List<Integer> change(List<Integer> tanks, int by) {
		List<Integer> now = new ArrayList<>(tanks);
		now.sort(null);
		for (int i = 0; i < now.size() && by != 0; i++) {
			int at = by < 0 ? i : now.size() - 1 - i, next = Math.clamp((long) now.get(at) + by, 0, FULL);
			by -= next - now.get(at);
			now.set(at, next);
		}
		return List.copyOf(now);
	}

	/** Whole suits only: a hole anywhere, and the air is gone. */
	public static boolean suited(Player player) {
		return complete(player, Phase3Suits.SPACE_SUIT) && closed(player);
	}

	public static boolean complete(Player player, com.mcumod.core.suit.SuitDefinition suit) {
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			if (!(player.getItemBySlot(slot).getItem() instanceof MarkSuitPieceItem worn) || worn.suit() != suit || SuitParts.isShare(player.getItemBySlot(slot))) return false;
		}
		return true;
	}

	static boolean closed(Player player) {
		return !player.getAttachedOrElse(McuAttachments.HELMET_OPEN, false);
	}

	/** A mask on the face, whatever the rest: in the hero equipment or on the head. A copy for the first. */
	private static ItemStack mask(Player player) {
		ItemStack worn = player.getItemBySlot(EquipmentSlot.HEAD);
		return room(worn) == 1 ? worn : Gear.get(player, GearSlot.FACE);
	}

	/** What one breathes from: the suit if it is whole, else the mask, else nothing. */
	public static ItemStack source(Player player) {
		if (suited(player)) return player.getItemBySlot(EquipmentSlot.CHEST);
		return mask(player);
	}

	/** Of the player's own bottles, those plugged into what they wear. Negative to breathe. */
	static void change(ServerPlayer player, int by) {
		ItemStack from = source(player);
		if (from.isEmpty() || tanks(from).isEmpty()) return;
		List<Integer> next = change(tanks(from), by);
		if (next.equals(tanks(from))) return;
		from.set(TANKS, next);
		if (from != player.getItemBySlot(EquipmentSlot.CHEST) && from != player.getItemBySlot(EquipmentSlot.HEAD)) Gear.set(player, GearSlot.FACE, from);
	}

	/** Uses a bottle held in the hand: it goes into what one wears. False when that is no use. */
	static boolean plugIntoWorn(ServerPlayer player, ItemStack bottle) {
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST), into = room(chest) > 0 ? chest : mask(player);
		if (room(into) == 0) {
			player.sendOverlayMessage(Component.translatable("message.mcu.oxygen_no_suit"));
			return false;
		}
		ItemStack out = plug(into, bottle.getOrDefault(LEFT, 0));
		if (out == null) {
			player.sendOverlayMessage(Component.translatable("message.mcu.oxygen_better"));
			return false;
		}
		if (into != chest && into != player.getItemBySlot(EquipmentSlot.HEAD)) Gear.set(player, GearSlot.FACE, into);
		bottle.shrink(1);
		if (!out.isEmpty()) player.getInventory().placeItemBackInInventory(out, Prediction.SERVER_ONLY);
		player.level().playSound(null, player.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.6f, 1.7f);
		player.sendOverlayMessage(Component.translatable("message.mcu.oxygen_plugged", percent(into)));
		return true;
	}

	/** In the inventory, with what the cursor holds. False when it is something else: the game goes on as usual. */
	public static boolean click(ItemStack mine, ItemStack held, SlotAccess hand) {
		if (held.isEmpty()) {
			if (tanks(mine).isEmpty()) return false;
			hand.set(unplug(mine));
			return true;
		}
		if (!held.is(Phase3Items.OXYGEN_TANK)) return false;
		ItemStack out = plug(mine, held.getOrDefault(LEFT, 0));
		if (out != null) hand.set(out);
		return true;
	}

	/** Of all that could be plugged in. */
	public static int percent(ItemStack stack) {
		return room(stack) == 0 ? 0 : Math.round(100f * left(stack) / (FULL * room(stack)));
	}
}
