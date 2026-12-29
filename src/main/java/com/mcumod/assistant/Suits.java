package com.mcumod.assistant;

import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase3.space.Oxygen;
import com.mcumod.phases.phase3.space.Space;
import com.mcumod.phases.phase3.space.Vacuum;
import com.mcumod.phases.stark.ward.Lent;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What an assistant can read on the player it is with. All of it is known on both sides. */
public final class Suits {

	private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

	private Suits() {
	}

	/** Null if there is no such suit. */
	public static SuitDefinition byId(String id) {
		for (Item item : BuiltInRegistries.ITEM) if (item instanceof MarkSuitPieceItem piece && piece.suit().isPowered() && piece.suit().id().equals(id)) return piece.suit();
		return null;
	}

	/** The powered suit being worn, whole or not; null if none. */
	public static SuitDefinition worn(Player player) {
		for (SuitPiece piece : new SuitPiece[]{SuitPiece.CHEST, SuitPiece.HELMET, SuitPiece.LEGS, SuitPiece.BOOTS}) {
			if (player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem worn && worn.suit().isPowered()) return worn.suit();
		}
		return null;
	}

	/** As it is said: "Mark VII", "Mark 42". */
	public static Component name(String id) {
		if (id.equals("mark44")) return Component.literal("Hulkbuster");
		if (!id.matches("mark\\d{1,4}")) return Component.translatable("assistant.mcu.the_suit");
		int number = Integer.parseInt(id.substring(4));
		return Component.literal("Mark " + (number >= 1 && number <= ROMAN.length ? ROMAN[number - 1] : String.valueOf(number)));
	}

	/** Between 0 and 1; negative without a reactor. */
	public static float energy(Player player) {
		if (!HeroPowers.has(player, HeroProfile.IRON_MAN) && !Lent.wears(player)) return -1;
		return PlayerCaster.resources(player).ratio(ResourceType.ARC_ENERGY);
	}

	/** What is left of each piece of the suit, between 0 and 1. */
	public static Map<SuitPiece, Float> armor(Player player) {
		Map<SuitPiece, Float> left = new EnumMap<>(SuitPiece.class);
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack stack = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
			if (!(stack.getItem() instanceof MarkSuitPieceItem worn) || !worn.suit().isPowered() || stack.getMaxDamage() == 0) continue;
			left.put(piece, 1f - stack.getDamageValue() / (float) stack.getMaxDamage());
		}
		return left;
	}

	/** What is left to breathe where one is, between 0 and 1. */
	public static float air(Player player) {
		if (Space.isSpace(player.level())) {
			if (Vacuum.airtight(player)) return 1;
			ItemStack from = Oxygen.source(player);
			if (Oxygen.left(from) > 0) return Oxygen.percent(from) / 100f;
		}
		return Math.clamp(player.getAirSupply() / (float) player.getMaxAirSupply(), 0f, 1f);
	}
}
