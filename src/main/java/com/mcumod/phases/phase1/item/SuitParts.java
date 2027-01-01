package com.mcumod.phases.phase1.item;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.SuitReactor;
import com.mojang.serialization.Codec;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Chestplates in several stacks. A share is the same item with a mask of the parts it holds; shares always add up to
 * the chestplate they came from, and give it back untouched once together.
 */
public final class SuitParts {

	private static final int FULL = 0b11111;
	/** Absent on a whole chestplate. */
	public static final DataComponentType<Integer> PARTS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			McuMod.id("suit_parts"), DataComponentType.<Integer>builder().persistent(Codec.intRange(1, FULL)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

	private SuitParts() {
	}

	/** Loads the class while registries are open. */
	public static void register() {
	}

	private static int mask(ItemStack stack) {
		return stack.getOrDefault(PARTS, FULL) & FULL;
	}

	public static boolean isShare(ItemStack stack) {
		return mask(stack) != FULL;
	}

	public static Set<SuitPart> of(ItemStack stack) {
		EnumSet<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		if (stack.getItem() instanceof MarkSuitPieceItem item) {
			for (SuitPart part : SuitPart.values()) {
				if (part.piece() == item.piece() && (part.bit() == 0 || (mask(stack) & part.bit()) != 0)) parts.add(part);
			}
		}
		return parts;
	}

	public static boolean holds(ItemStack stack, SuitDefinition suit, SuitPart part) {
		return stack.getItem() instanceof MarkSuitPieceItem item && item.suit() == suit && of(stack).contains(part);
	}

	/** The only part of that stack, or null: a whole chestplate counts for none. */
	public static SuitPart single(ItemStack stack) {
		Set<SuitPart> parts = of(stack);
		return parts.size() == 1 ? parts.iterator().next() : null;
	}

	/** Takes a part out of the stack, which may be left empty. */
	public static ItemStack take(ItemStack stack, SuitPart part) {
		int left = part.bit() == 0 ? 0 : mask(stack) & ~part.bit();
		if (left == 0) return stack.split(1);
		ItemStack taken = stack.copyWithCount(1);
		// Enchantments stay whole, on the side of the torso.
		ItemStack light = part == SuitPart.TORSO ? stack : taken;
		light.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		SuitCharge.forget(light); // so do the battery, the reactor and the stones
		SuitReactor.forget(light);
		NanoGauntlet.forget(light);
		dress(taken, part.bit());
		dress(stack, left);
		return taken;
	}

	/** Both stacks in one, or an empty stack when they are not shares that go together. */
	public static ItemStack join(ItemStack a, ItemStack b) {
		if (a.isEmpty() || !a.is(b.getItem()) || !isShare(a) || !isShare(b) || (mask(a) & mask(b)) != 0) return ItemStack.EMPTY;
		boolean torsoInB = (mask(b) & SuitPart.TORSO.bit()) != 0;
		ItemStack base = (torsoInB ? b : a).copy(), other = torsoInB ? a : b;
		if (!base.isEnchanted() && other.isEnchanted()) base.set(DataComponents.ENCHANTMENTS, other.getEnchantments());
		base.setDamageValue(Math.max(a.getDamageValue(), b.getDamageValue()));
		dress(base, mask(a) | mask(b));
		return base;
	}

	/** As if it had just been taken out: whatever was added to its protection since is gone. */
	public static void refresh(ItemStack stack) {
		dress(stack, mask(stack));
	}

	/** Name, look and protection of a share; a whole chestplate gets its own back. */
	private static void dress(ItemStack stack, int mask) {
		if (mask == FULL) {
			stack.remove(PARTS);
			reset(stack, DataComponents.ITEM_NAME);
			reset(stack, DataComponents.ITEM_MODEL);
			reset(stack, DataComponents.LORE);
			reset(stack, DataComponents.ATTRIBUTE_MODIFIERS);
			return;
		}
		stack.set(PARTS, mask);
		String suit = ((MarkSuitPieceItem) stack.getItem()).suit().id();
		SuitPart one = single(stack);
		stack.set(DataComponents.ITEM_NAME, Component.translatable("item.mcu." + suit + "_" + (one == null ? "shares" : one.id())));
		if (one == null) {
			MutableComponent list = Component.empty().withStyle(ChatFormatting.GRAY);
			String comma = "";
			for (SuitPart part : of(stack)) {
				list.append(comma).append(name(part));
				comma = ", ";
			}
			stack.set(DataComponents.LORE, new ItemLore(List.of(list)));
			reset(stack, DataComponents.ITEM_MODEL);
		} else {
			reset(stack, DataComponents.LORE);
			stack.set(DataComponents.ITEM_MODEL, McuMod.id(suit + "_" + one.id()));
		}
		double share = share(stack);
		ItemAttributeModifiers whole = stack.getPrototype().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		stack.set(DataComponents.ATTRIBUTE_MODIFIERS, new ItemAttributeModifiers(whole.modifiers().stream().map(e -> new ItemAttributeModifiers.Entry(e.attribute(),
				new AttributeModifier(e.modifier().id(), protection(e, share), e.modifier().operation()), e.slot(), e.display())).toList()));
	}

	/** In proportion, but never so little that it is rounded down to no armour at all: a gauntlet alone still stops something. */
	private static double protection(ItemAttributeModifiers.Entry whole, double share) {
		double part = whole.modifier().amount() * share;
		return whole.attribute().is(Attributes.ARMOR) ? Math.max(1, part) : part;
	}

	/** How much of the piece is there, 0 to 1. The torso counts as much as both arms and gauntlets together. */
	public static double share(ItemStack stack) {
		int mask = mask(stack);
		return (Integer.bitCount(mask) + ((mask & SuitPart.TORSO.bit()) != 0 ? 3 : 0)) / 8.0;
	}

	private static <T> void reset(ItemStack stack, DataComponentType<T> type) {
		stack.set(type, stack.getPrototype().get(type));
	}

	public static Component name(SuitPart part) {
		return Component.translatable("suit_part.mcu." + part.id());
	}

	/** What a worn stack puts on that key: shots leave from a gauntlet, everything else is in the torso. */
	public static Optional<AbilityId> grant(ItemStack stack, ActionSlot slot) {
		if (!(stack.getItem() instanceof MarkSuitPieceItem worn)) return Optional.empty();
		if (worn.piece() == SuitPiece.CHEST) {
			int needed = slot == ActionSlot.PRIMARY ? SuitPart.RIGHT_GLOVE.bit() | SuitPart.LEFT_GLOVE.bit() : SuitPart.TORSO.bit();
			// The nanites make their weapons out of a whole arm, and mend from anywhere.
			int arm = NanoSuit.madeOf(worn.suit(), slot);
			if (arm != 0) needed = (mask(stack) & arm) == arm ? arm : 0;
			if ((mask(stack) & needed) == 0) return Optional.empty();
		}
		return worn.suit().grant(worn.piece(), slot);
	}

	/** What covers the chest itself: a chestplate without its torso leaves whatever is under it to see, or nothing. */
	public static ItemStack overTorso(ItemStack chest) {
		return isShare(chest) && !of(chest).contains(SuitPart.TORSO) ? NanoSuit.below(chest) : chest;
	}

	/** Their only gauntlet is the left one. */
	public static boolean isLeftHanded(Player player) {
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		if (!(chest.getItem() instanceof MarkSuitPieceItem)) return false;
		int mask = mask(chest);
		return (mask & SuitPart.LEFT_GLOVE.bit()) != 0 && (mask & SuitPart.RIGHT_GLOVE.bit()) == 0;
	}
}
