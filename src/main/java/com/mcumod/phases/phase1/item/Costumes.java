package com.mcumod.phases.phase1.item;

import com.mcumod.McuMod;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.HeroHealth;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;

/** What the other heroes wear. Drawn like the suits of Stark, but plain clothes: put on by hand, no power of their own. */
public final class Costumes {

	private static final Set<SuitPiece> NO_HELMET = EnumSet.of(SuitPiece.CHEST, SuitPiece.LEGS, SuitPiece.BOOTS);

	public static final SuitDefinition CAPTAIN_AMERICA = costume("captain_america", EnumSet.allOf(SuitPiece.class));
	public static final SuitDefinition ASGARDIAN = costume("asgardian", EnumSet.allOf(SuitPiece.class));
	public static final SuitDefinition MYSTIC_ROBES = costume("mystic_robes", NO_HELMET);
	public static final SuitDefinition SHIELD_SUIT = costume("shield_suit", NO_HELMET);
	public static final SuitDefinition SCARLET_WITCH = costume("scarlet_witch", EnumSet.allOf(SuitPiece.class));
	public static final SuitDefinition COSMIC = costume("cosmic", NO_HELMET);
	public static final List<SuitDefinition> ALL = List.of(CAPTAIN_AMERICA, ASGARDIAN, MYSTIC_ROBES, SHIELD_SUIT, SCARLET_WITCH, COSMIC);

	private Costumes() {
	}

	private static SuitDefinition costume(String id, Set<SuitPiece> pieces) {
		return new SuitDefinition(id, SuitEquipMode.MANUAL, pieces, Map.of());
	}

	static void register() {
		BuiltInRegistries.ITEM.addAlias(McuMod.id("cosmic_helmet"), BuiltInRegistries.ITEM.getKey(Items.GOLD_INGOT)); // the diadem of 1.15.4, in the chests of whoever made one
		Phase1Items.suit(CAPTAIN_AMERICA, Phase1Items.material("captain_america", 35, new int[]{2, 5, 7, 2}, 1f, 0f, SoundEvents.ARMOR_EQUIP_LEATHER), Rarity.RARE);
		Phase1Items.suit(ASGARDIAN, Phase1Items.material("asgardian", 40, new int[]{3, 6, 8, 3}, 2.5f, 0.1f, SoundEvents.ARMOR_EQUIP_CHAIN), Rarity.EPIC);
		Phase1Items.suit(MYSTIC_ROBES, Phase1Items.material("mystic_robes", 25, new int[]{1, 3, 4, 0}, 0f, 0f, SoundEvents.ARMOR_EQUIP_LEATHER), Rarity.RARE);
		Phase1Items.suit(SHIELD_SUIT, Phase1Items.material("shield_suit", 28, new int[]{2, 4, 5, 0}, 0.5f, 0f, SoundEvents.ARMOR_EQUIP_LEATHER), Rarity.UNCOMMON);
		Phase1Items.suit(SCARLET_WITCH, Phase1Items.material("scarlet_witch", 28, new int[]{2, 4, 5, 2}, 1f, 0f, SoundEvents.ARMOR_EQUIP_LEATHER), Rarity.RARE);
		Phase1Items.suit(COSMIC, Phase1Items.material("cosmic", 33, new int[]{2, 5, 6, 0}, 1f, 0f, SoundEvents.ARMOR_EQUIP_LEATHER), Rarity.RARE);
	}

	/** Extra health of a whole costume; Thor's own bonus is better than what his armour lends to anybody. */
	public static void registerHealth() {
		HeroHealth.add("captain_america", 6);
		HeroHealth.add("asgardian", 8);
		HeroHealth.add("mystic_robes", 4);
		HeroHealth.add("shield_suit", 4);
		HeroHealth.add("scarlet_witch", 4);
		HeroHealth.add("cosmic", 6);
	}
}
