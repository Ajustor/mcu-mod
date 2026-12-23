package com.mcumod.phases.phase2.item;

import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** Phase 2 items. Ids are frozen. */
public final class Phase2Items {

	static {
		Phase1Items.suit(Phase2Suits.MARK_42, Phase1Items.material("mark42", 42, new int[]{3, 6, 8, 3}, 2.5f, 0.05f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		Phase1Items.suit(Phase2Suits.MARK_43, Phase1Items.material("mark43", 50, new int[]{3, 6, 8, 3}, 3.5f, 0.12f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		Phase1Items.suit(Phase2Suits.HULKBUSTER, Phase1Items.material("mark44", 70, new int[]{4, 8, 10, 4}, 5f, 0.25f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		Phase1Items.suit(Phase2Suits.CLOAK, Phase1Items.material("cloak_of_levitation", 60, new int[]{0, 0, 4, 0}, 1f, 0.1f, SoundEvents.ARMOR_EQUIP_LEATHER), Rarity.EPIC);
	}

	/** Phase 1 suits that travel with their owner; here because they share the flying pieces of the later ones. */
	public static final Item MARK_5_CASE = Phase1Items.register("mark5_case",
			p -> new SuitCarrierItem(p, Phase1Suits.MARK_V), single(Rarity.EPIC));
	public static final Item MARK_7_BRACELETS = Phase1Items.register("mark7_bracelets",
			p -> new SuitCarrierItem(p, Phase1Suits.MARK_VII), single(Rarity.EPIC));

	/** Calls Veronica, the satellite the Hulkbuster waits in. */
	public static final Item VERONICA_BEACON = Phase1Items.register("veronica_beacon",
			p -> new SuitCarrierItem(p, Phase2Suits.HULKBUSTER), single(Rarity.EPIC));

	public static final Item SLING_RING = Phase1Items.register("sling_ring",
			p -> new PathItem(p, MysticAbilities.PATH), single(Rarity.RARE));
	public static final Item EYE_OF_AGAMOTTO = Phase1Items.register("eye_of_agamotto", Item::new, single(Rarity.EPIC).fireResistant());

	public static final Item SHIELD_BADGE = Phase1Items.register("shield_badge",
			p -> new PathItem(p, AgentAbilities.PATH), single(Rarity.UNCOMMON));
	public static final Item WIDOW_BITE = Phase1Items.register("widow_bite", Item::new, single(Rarity.UNCOMMON));
	public static final Item GRAPPLE_GUN = Phase1Items.register("grapple_gun", Item::new, single(Rarity.UNCOMMON));

	/** Empty vessel: the only safe way to carry a stone. */
	public static final Item CONTAINMENT_ORB = Phase1Items.register("containment_orb", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item POWER_STONE = Phase1Items.register("power_stone", Item::new, single(Rarity.EPIC).fireResistant());
	public static final Item POWER_ORB = Phase1Items.register("power_orb", Item::new, single(Rarity.EPIC).fireResistant());
	public static final Item REALITY_STONE = Phase1Items.register("reality_stone", Item::new, single(Rarity.EPIC).fireResistant());
	public static final Item AETHER_VESSEL = Phase1Items.register("aether_vessel", Item::new, single(Rarity.EPIC).fireResistant());

	private Phase2Items() {
	}

	private static Item.Properties single(Rarity rarity) {
		return new Item.Properties().stacksTo(1).rarity(rarity);
	}

	/** Everything with a flat icon, in creative tab order. */
	public static List<Item> all() {
		return List.of(MARK_7_BRACELETS, VERONICA_BEACON, SLING_RING, EYE_OF_AGAMOTTO, SHIELD_BADGE, WIDOW_BITE, GRAPPLE_GUN, CONTAINMENT_ORB,
				POWER_STONE, POWER_ORB, REALITY_STONE, AETHER_VESSEL);
	}

	public static void bootstrap() {
	}
}
