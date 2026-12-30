package com.mcumod.phases.phase2.item;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.Registry;
import com.mcumod.phases.phase2.stone.InfinityGauntletItem;
import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.McuMod;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.phase2.stone.StoneVesselItem;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase2.synth.CradleBlock;
import java.util.List;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.ItemAttributeModifiers;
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
	public static final Item EYE_OF_AGAMOTTO = Phase1Items.register("eye_of_agamotto",
			p -> new StoneVesselItem(p, () -> Phase2Items.EYE_EMPTY, () -> Phase2Items.TIME_STONE, true), ItemHints.hint(single(Rarity.EPIC).fireResistant(), "vessel_full"));
	public static final Item EYE_EMPTY = Phase1Items.register("eye_of_agamotto_empty",
			p -> new StoneVesselItem(p, () -> EYE_OF_AGAMOTTO, () -> Phase2Items.TIME_STONE, false), ItemHints.hint(single(Rarity.RARE).fireResistant(), "vessel_empty"));

	public static final Item SHIELD_BADGE = Phase1Items.register("shield_badge",
			p -> new com.mcumod.phases.side.BadgeItem(p, AgentAbilities.PATH), ItemHints.hint(single(Rarity.UNCOMMON), "shield_badge"));
	public static final Item WIDOW_BITE = Phase1Items.register("widow_bite", Item::new, single(Rarity.UNCOMMON));
	public static final Item GRAPPLE_GUN = Phase1Items.register("grapple_gun", Item::new, single(Rarity.UNCOMMON));

	/** The pistol of the agents: it freezes rather than kills. */
	public static final Item ICER = Phase1Items.register("icer", Item::new, single(Rarity.UNCOMMON));

	/** Empty vessel: the only safe way to carry a stone. */
	public static final Item CONTAINMENT_ORB = Phase1Items.register("containment_orb", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item POWER_STONE = Phase1Items.register("power_stone", Item::new, single(Rarity.EPIC).fireResistant());
	public static final Item POWER_ORB = Phase1Items.register("power_orb", Item::new, single(Rarity.EPIC).fireResistant());
	public static final Item REALITY_STONE = Phase1Items.register("reality_stone", Item::new, single(Rarity.EPIC).fireResistant());
	public static final Item AETHER_VESSEL = Phase1Items.register("aether_vessel", Item::new, single(Rarity.EPIC).fireResistant());

	/** Found in the Tesseract, once it is broken for good. */
	public static final Item SPACE_STONE = Phase1Items.register("space_stone", Item::new, single(Rarity.EPIC).fireResistant());
	public static final Item SPACE_VESSEL = Phase1Items.register("space_vessel", Item::new, single(Rarity.EPIC).fireResistant());
	public static final Item TIME_STONE = Phase1Items.register("time_stone", Item::new, single(Rarity.EPIC).fireResistant());
	public static final Item SOUL_STONE = Phase1Items.register("soul_stone", Item::new, single(Rarity.EPIC).fireResistant());
	public static final Item SOUL_VESSEL = Phase1Items.register("soul_vessel", Item::new, single(Rarity.EPIC).fireResistant());
	public static final Item MIND_STONE = Phase1Items.register("mind_stone", Item::new, single(Rarity.EPIC).fireResistant());
	/** What Loki was lent, and HYDRA kept: it holds the Mind Stone. */
	public static final Item LOKI_SCEPTER = Phase1Items.register("loki_scepter",
			p -> new StoneVesselItem(p, () -> Phase2Items.SCEPTER_EMPTY, () -> MIND_STONE, true), ItemHints.hint(scepter(Rarity.EPIC), "vessel_full"));
	public static final Item SCEPTER_EMPTY = Phase1Items.register("loki_scepter_empty",
			p -> new StoneVesselItem(p, () -> LOKI_SCEPTER, () -> MIND_STONE, false), ItemHints.hint(scepter(Rarity.RARE), "vessel_empty"));

	/** What lies in the regeneration cradle before it is given a mind. */
	public static final Item VIBRANIUM_BODY = Phase1Items.register("vibranium_body", Item::new, ItemHints.hint(single(Rarity.RARE).fireResistant(), "vibranium_body"));
	public static final Item ULTRON_BODY = Phase1Items.register("ultron_body", Item::new, ItemHints.hint(single(Rarity.RARE).fireResistant(), "ultron_body"));
	/** Sends one's mind into Vision or Ultron. */
	public static final Item NEURAL_LINK = Phase1Items.register("neural_link", Item::new, ItemHints.hint(single(Rarity.RARE), "neural_link"));
	public static final Block CRADLE = Phase1Blocks.block("regeneration_cradle", CradleBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
			.strength(4f, 12f).requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion().lightLevel(s -> s.getValue(CradleBlock.CONTENT) == CradleBlock.STONE ? 12 : 5));
	public static final Item CRADLE_ITEM = Phase1Items.register("regeneration_cradle", p -> new BlockItem(CRADLE, p.useBlockDescriptionPrefix()), new Item.Properties().rarity(Rarity.RARE));

	public static final DataComponentType<GauntletStones> GAUNTLET_STONES = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, McuMod.id("gauntlet_stones"),
			DataComponentType.<GauntletStones>builder().persistent(GauntletStones.CODEC).networkSynchronized(GauntletStones.STREAM_CODEC).build());
	/** Forged at Nidavellir. */
	public static final Item INFINITY_GAUNTLET = Phase1Items.register("infinity_gauntlet", InfinityGauntletItem::new, ItemHints.hint(scepter(Rarity.EPIC), "gauntlet"));

	private Phase2Items() {
	}

	private static Item.Properties single(Rarity rarity) {
		return new Item.Properties().stacksTo(1).rarity(rarity);
	}

	private static Item.Properties scepter(Rarity rarity) {
		return single(rarity).fireResistant().attributes(ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 6, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.6, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.build());
	}

	/** Everything with a flat icon, in creative tab order. */
	public static List<Item> all() {
		return List.of(MARK_7_BRACELETS, VERONICA_BEACON, SLING_RING, EYE_OF_AGAMOTTO, EYE_EMPTY, SHIELD_BADGE, WIDOW_BITE, GRAPPLE_GUN, ICER, CONTAINMENT_ORB,
				POWER_STONE, POWER_ORB, REALITY_STONE, AETHER_VESSEL,
				SPACE_STONE, SPACE_VESSEL, TIME_STONE, MIND_STONE, SOUL_STONE, SOUL_VESSEL,
				VIBRANIUM_BODY, ULTRON_BODY, NEURAL_LINK);
	}

	public static void bootstrap() {
	}
}
