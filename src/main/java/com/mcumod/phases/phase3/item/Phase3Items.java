package com.mcumod.phases.phase3.item;

import com.mcumod.core.item.ItemHints;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.ReactorCells;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.item.ReactorCellItem;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase1.ability.HeroHealth;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.SerumItem;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.space.OxygenTankItem;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumables;

/** Phase 3 items. Ids are frozen. */
public final class Phase3Items {

	static {
		Phase1Items.suit(Phase3Suits.BLACK_PANTHER, Phase1Items.material("black_panther", 45, new int[]{3, 6, 8, 3}, 3f, 0.1f, SoundEvents.ARMOR_EQUIP_LEATHER), Rarity.EPIC);
		HeroHealth.add("black_panther", 12);
		Phase1Items.suit(Phase3Suits.SPIDER_MAN, Phase1Items.material("spider_man", 32, new int[]{2, 5, 6, 2}, 2f, 0f, SoundEvents.ARMOR_EQUIP_LEATHER), Rarity.EPIC);
		HeroHealth.add("spider_man", 10);
		Phase1Items.suit(Phase3Suits.ANT_MAN, Phase1Items.material("ant_man", 32, new int[]{2, 5, 6, 2}, 2f, 0f, SoundEvents.ARMOR_EQUIP_LEATHER), Rarity.EPIC);
		HeroHealth.add("ant_man", 10);
		Phase1Items.suit(Phase3Suits.WASP, Phase1Items.material("wasp", 32, new int[]{2, 5, 6, 2}, 2f, 0f, SoundEvents.ARMOR_EQUIP_LEATHER), Rarity.EPIC);
		HeroHealth.add("wasp", 10);
		Phase1Items.suit(Phase3Suits.IRON_SPIDER, Phase1Items.material("iron_spider", 55, new int[]{3, 6, 8, 3}, 3.5f, 0.1f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		HeroHealth.add("iron_spider", 18);
		Phase1Items.suit(Phase3Suits.MARK_45, Phase1Items.material("mark45", 54, new int[]{3, 6, 8, 3}, 3.5f, 0.12f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		Phase1Items.suit(com.mcumod.phases.warmachine.WarMachine.SUIT, Phase1Items.material("war_machine", 60, new int[]{4, 7, 9, 4}, 4f, 0.2f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		Phase1Items.suit(Phase3Suits.MARK_39, Phase1Items.material("mark39", 50, new int[]{3, 6, 8, 3}, 3.5f, 0.1f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		Phase1Items.suit(Phase3Suits.SPACE_SUIT, Phase1Items.material("space_suit", 24, new int[]{2, 4, 5, 2}, 0f, 0f, SoundEvents.ARMOR_EQUIP_LEATHER), Rarity.RARE);
		Phase1Items.suit(Phase3Suits.SPACE_MASK, Phase1Items.material("space_mask", 15, new int[]{1, 1, 1, 1}, 0f, 0f, SoundEvents.ARMOR_EQUIP_GENERIC), Rarity.RARE);
		Phase1Items.suit(Phase3Suits.SMART_GLASSES, Phase1Items.material("smart_glasses", 15, new int[]{0, 0, 0, 0}, 0f, 0f, SoundEvents.ARMOR_EQUIP_GENERIC), Rarity.RARE);
		Phase1Items.suit(Phase3Suits.LOKI, Phase1Items.material("loki", 37, new int[]{0, 0, 0, 3}, 2f, 0f, SoundEvents.ARMOR_EQUIP_GOLD), Rarity.EPIC);
		Phase1Items.suit(Phase3Suits.HELA, Phase1Items.material("hela", 40, new int[]{0, 0, 0, 3}, 3f, 0.05f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		// Better than netherite by a little on every count; it cannot be crafted.
		Phase1Items.suit(Phase3Suits.THANOS, Phase1Items.material("thanos", 45, new int[]{4, 7, 9, 4}, 4f, 0.15f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		Phase1Items.suit(Phase3Suits.MARK_46, Phase1Items.material("mark46", 55, new int[]{3, 6, 8, 3}, 3.5f, 0.12f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		Phase1Items.suit(Phase3Suits.MARK_47, Phase1Items.material("mark47", 60, new int[]{3, 6, 8, 3}, 4f, 0.12f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		Phase1Items.suit(Phase3Suits.MARK_50, Phase1Items.material("mark50", 70, new int[]{4, 7, 9, 4}, 4.5f, 0.15f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		Phase1Items.suit(Phase3Suits.MARK_85, Phase1Items.material("mark85", 80, new int[]{4, 7, 9, 4}, 5f, 0.18f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
	}

	/** The herb crushed and drunk, as Zuri prepares it. */
	public static final Item HEART_SHAPED_ELIXIR = Phase1Items.register("heart_shaped_elixir",
			p -> new SerumItem(p, PantherAbilities.PATH), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)
					.component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK));

	/** Genetically altered, and in a bad mood. */
	public static final Item SPIDER_JAR = Phase1Items.register("spider_jar", SpiderBiteItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
	/** Worn on the wrists or simply carried. */
	public static final Item WEB_SHOOTERS = Phase1Items.register("web_shooters", Item::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

	/** Found empty of course, see {@link com.mcumod.phases.phase3.space.OxygenCompressorBlock}. */
	public static final Item OXYGEN_TANK = Phase1Items.register("oxygen_tank", OxygenTankItem::new, new Item.Properties().stacksTo(1));

	/** What goes into the reactor in one's chest: it holds more, fills up faster, or goes on doing so in a suit. */
	public static final Item REACTOR_STORE = cell("reactor_store", ReactorCells.Kind.STORE), REACTOR_COIL = cell("reactor_coil", ReactorCells.Kind.COIL),
			REACTOR_TRICKLE = cell("reactor_trickle", ReactorCells.Kind.TRICKLE);

	private static Item cell(String id, ReactorCells.Kind kind) {
		return Phase1Items.register(id, p -> new ReactorCellItem(p, kind), new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
	}

	/** A vial of Hank Pym's secret. */
	public static final Item PYM_PARTICLES = Phase1Items.register("pym_particles", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
	/** Where the Mark 50 is kept: worn on the belt or carried. */
	public static final Item NANO_HOUSING = Phase1Items.register("nano_housing", p -> new SuitCarrierItem(p, Phase3Suits.MARK_50), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
	/** Its own for the Mark 85. */
	public static final Item MARK_85_HOUSING = Phase1Items.register("mark85_housing", p -> new SuitCarrierItem(p, Phase3Suits.MARK_85), new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
	/** What turns a piece of the Mark 50 into one of the Mark 85: four out of the core of Ultron, or two at the price of a star. */
	public static final Item ENERGY_CONDENSER = Phase1Items.register("energy_condenser", Item::new, ItemHints.hint(new Item.Properties().stacksTo(16).fireResistant().rarity(Rarity.EPIC), "energy_condenser"));
	public static final Item RAW_URU = Phase1Items.register("raw_uru", Item::new, new Item.Properties().fireResistant().rarity(Rarity.RARE));
	public static final Item URU_INGOT = Phase1Items.register("uru_ingot", Item::new, new Item.Properties().fireResistant().rarity(Rarity.RARE));
	/** Given by Groot for the handle of an axe; two of them are kept at PEGASUS, and in the vaults of Morag. */
	public static final Item GROOT_BRANCH = Phase1Items.register("groot_branch", Item::new, new Item.Properties().rarity(Rarity.RARE));
	/** Forged, not earned: it obeys whoever has the powers of Thor, worthy or not. */
	public static final Item STORMBREAKER = Phase1Items.register("stormbreaker",
			p -> new ThorWeaponItem(p, new ThorWeaponItem.Might(14f, 5f, 2, 14f, 10f, 2, 9, 0.5f, true),
					player -> player.isCreative() || HeroPowers.has(player, ThorAbilities.PATH), "message.mcu.not_thor"),
			new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC).attributes(ItemAttributeModifiers.builder()
					.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 12, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -3, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.build()));
	/** What flies when a disc is thrown; the suit makes them as it goes. */
	public static final Item BLUE_DISC = Phase1Items.register("pym_disc_blue", Item::new, new Item.Properties());
	public static final Item RED_DISC = Phase1Items.register("pym_disc_red", Item::new, new Item.Properties());

	private Phase3Items() {
	}

	/** Everything with a flat icon. */
	public static List<Item> all() {
		return List.of(HEART_SHAPED_ELIXIR, SPIDER_JAR, WEB_SHOOTERS, PYM_PARTICLES, NANO_HOUSING, RAW_URU, URU_INGOT, GROOT_BRANCH, OXYGEN_TANK, REACTOR_STORE, REACTOR_COIL, REACTOR_TRICKLE, MARK_85_HOUSING, ENERGY_CONDENSER);
	}

	public static void bootstrap() {
	}
}
