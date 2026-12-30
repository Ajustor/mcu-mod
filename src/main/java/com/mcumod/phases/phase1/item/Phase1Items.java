package com.mcumod.phases.phase1.item;

import com.mcumod.core.progression.ArcReactor;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.core.component.DataComponentType;
import com.mojang.serialization.Codec;
import com.mcumod.McuMod;
import com.mcumod.core.item.ItemHints;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.core.progression.Serum;
import com.mcumod.phases.phase1.ability.Worthiness;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

/** Phase 1 items. Ids are frozen: never rename a registered id (it would delete items from saves). */
public final class Phase1Items {

	private Phase1Items() {
	}

	/** Every suit piece, by suit id then piece. Insertion order = film order (creative tab, datagen). */
	public static final Map<String, Map<SuitPiece, MarkSuitPieceItem>> SUITS = new LinkedHashMap<>();

	public static final Item ARC_REACTOR = reactor(ArcReactor.PALLADIUM, Rarity.UNCOMMON);
	public static final Item ARC_REACTOR_MARK_2 = reactor(ArcReactor.REFINED, Rarity.RARE);
	public static final Item ARC_REACTOR_NEW_ELEMENT = reactor(ArcReactor.NEW_ELEMENT, Rarity.EPIC);
	public static final Item ARC_REACTOR_NANOTECH = reactor(ArcReactor.NANOTECH, Rarity.EPIC);

	// defense per piece: boots, leggings, chestplate, helmet (+ body, unused). Values tuned vs vanilla
	// (iron 2/5/6/2, diamond 3/6/8/3, netherite 3/6/8/3 + 3 toughness).
	static {
		suit(Phase1Suits.PROTOTYPE_RIG, material("prototype_rig", 12, new int[]{1, 0, 2, 0}, 0f, 0f, SoundEvents.ARMOR_EQUIP_CHAIN), Rarity.UNCOMMON);
		suit(Phase1Suits.MARK_I, material("mark1", 30, new int[]{3, 6, 7, 3}, 1.5f, 0.2f, SoundEvents.ARMOR_EQUIP_IRON), Rarity.RARE);
		suit(Phase1Suits.MARK_II, material("mark2", 35, new int[]{3, 6, 7, 3}, 2.0f, 0.05f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.RARE);
		suit(Phase1Suits.MARK_III, material("mark3", 45, new int[]{3, 6, 8, 3}, 3.0f, 0.1f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		suit(Phase1Suits.MARK_IV, material("mark4", 47, new int[]{3, 6, 8, 3}, 3.2f, 0.1f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		suit(Phase1Suits.MARK_V, material("mark5", 18, new int[]{2, 5, 6, 2}, 1.0f, 0f, SoundEvents.ARMOR_EQUIP_IRON), Rarity.EPIC);
		suit(Phase1Suits.MARK_VI, material("mark6", 50, new int[]{3, 6, 8, 3}, 3.5f, 0.1f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		suit(Phase1Suits.MARK_VII, material("mark7", 50, new int[]{3, 6, 8, 3}, 3.5f, 0.15f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		suit(Phase1Suits.MARK_VIII, material("mark8", 52, new int[]{3, 6, 8, 3}, 3.6f, 0.15f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		suit(Phase1Suits.MARK_IX, material("mark9", 54, new int[]{3, 6, 8, 3}, 3.8f, 0.15f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		suit(Phase1Suits.MARK_X, material("mark10", 56, new int[]{3, 6, 8, 3}, 4.0f, 0.15f, SoundEvents.ARMOR_EQUIP_NETHERITE), Rarity.EPIC);
		Costumes.register();
	}

	/**
	 * Guard = vanilla blocking through {@code blocks_attacks}: wider arc than a shield (120°), full reduction,
	 * {@code disableCooldownScale 0} so axes cannot disable it, no durability. Stamina gating: {@link VibraniumShieldItem}.
	 */
	public static final Item VIBRANIUM_SHIELD = register("vibranium_shield", VibraniumShieldItem::new,
			new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)
					.equippableUnswappable(EquipmentSlot.OFFHAND)
					.delayedComponent(DataComponents.BLOCKS_ATTACKS, registries -> new BlocksAttacks(0.1f, 0f,
							List.of(new BlocksAttacks.DamageReduction(120f, Optional.empty(), 0f, 1f)),
							BlocksAttacks.ItemDamageFunction.DEFAULT,
							Optional.of(registries.getOrThrow(DamageTypeTags.BYPASSES_SHIELD)),
							Optional.of(SoundEvents.SHIELD_BLOCK), Optional.empty())));

	// --- Materials. Palladium feeds the arc reactor, titanium the Mark II, its gold alloy the Mark III. ----------------
	public static final Item RAW_PALLADIUM = material("raw_palladium", Rarity.COMMON);
	public static final Item PALLADIUM_INGOT = material("palladium_ingot", Rarity.COMMON);
	public static final Item RAW_TITANIUM = material("raw_titanium", Rarity.COMMON);
	public static final Item TITANIUM_INGOT = material("titanium_ingot", Rarity.COMMON);
	public static final Item GOLD_TITANIUM_INGOT = material("gold_titanium_ingot", Rarity.UNCOMMON);
	public static final Item RAW_VIBRANIUM = material("raw_vibranium", Rarity.RARE);
	public static final Item VIBRANIUM_INGOT = material("vibranium_ingot", Rarity.RARE);
	public static final Item REPULSOR_EMITTER = material("repulsor_emitter", Rarity.UNCOMMON);

	public static final Item SUPER_SOLDIER_SERUM = register("super_soldier_serum",
			p -> new SerumItem(p, Serum.ERSKINE), ItemHints.hint(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), "super_soldier_serum")
					.component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK));
	public static final Item GAMMA_SERUM = register("gamma_serum",
			p -> new SerumItem(p, HulkAbilities.PATH), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)
					.component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK));

	/** Never crafted: found in its crater, and only by the worthy. */
	public static final Item MJOLNIR = register("mjolnir",
			p -> new ThorWeaponItem(p, new ThorWeaponItem.Might(10f, 3f, 0, 10f, 8f, 0, 7, 1f, false), Worthiness::isWorthy, "message.mcu.not_worthy"),
			new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)
					.component(DataComponents.USE_EFFECTS, new UseEffects(true, false, 1f)) // spun, it slows nobody down
					.attributes(ItemAttributeModifiers.builder()
							.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 9,
									AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
							.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.8,
									AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
							.build()));

	/** On a Mark VI chestplate whose laser cartridges are burnt out. The gantry takes it off. */
	public static final DataComponentType<Boolean> SPENT_LASERS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			McuMod.id("spent_lasers"), DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

	/** The last player this Mjolnir or Stormbreaker obeyed: they can call it. */
	public static final DataComponentType<java.util.UUID> HAMMER_OWNER = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			McuMod.id("hammer_owner"), DataComponentType.<java.util.UUID>builder().persistent(net.minecraft.core.UUIDUtil.CODEC)
					.networkSynchronized(net.minecraft.core.UUIDUtil.STREAM_CODEC).build());

	static {
		SuitParts.register();
	}

	private static Item material(String name, Rarity rarity) {
		return register(name, Item::new, new Item.Properties().rarity(rarity));
	}

	public static MarkSuitPieceItem piece(SuitDefinition suit, SuitPiece piece) {
		return SUITS.get(suit.id()).get(piece);
	}

	public static List<Item> allSuitPieces() {
		List<Item> out = new ArrayList<>();
		SUITS.values().forEach(m -> out.addAll(m.values()));
		return Collections.unmodifiableList(out);
	}

	/** Repair tag of a suit: {@code mcu:repairs_<suit>_armor} (datagen). */
	public static TagKey<Item> repairTag(String suitId) {
		return TagKey.create(Registries.ITEM, McuMod.id("repairs_" + suitId + "_armor"));
	}

	public static ResourceKey<EquipmentAsset> equipmentAsset(String suitId) {
		return ResourceKey.create(EquipmentAssets.ROOT_ID, McuMod.id(suitId));
	}

	public static ArmorMaterial material(String suitId, int durability, int[] defense, float toughness,
			float knockbackResistance, Holder<SoundEvent> sound) {
		return new ArmorMaterial(durability,
				Map.of(ArmorType.BOOTS, defense[0], ArmorType.LEGGINGS, defense[1], ArmorType.CHESTPLATE, defense[2],
						ArmorType.HELMET, defense[3], ArmorType.BODY, defense[2]),
				10, sound, toughness, knockbackResistance, repairTag(suitId), equipmentAsset(suitId));
	}

	/** Also used by later phases to add their suits. */
	public static void suit(SuitDefinition def, ArmorMaterial material, Rarity rarity) {
		Map<SuitPiece, MarkSuitPieceItem> pieces = new EnumMap<>(SuitPiece.class);
		for (SuitPiece piece : SuitPiece.values()) {
			if (!def.pieces().contains(piece)) continue;
			ArmorType type = armorType(piece);
			// humanoidArmor() gives attributes + an Equippable. For station-only and orbital suits we replace the Equippable with
			// a non-swappable one (no right-click equip); the rule itself is enforced server-side by
			// Phase1SuitRules for the first, ArmorSlotMixin for the second.
			Item.Properties props = new Item.Properties().humanoidArmor(material, type).rarity(rarity);
			if (def.isStationOnly() || def.isCarrierOnly()) {
				props.component(DataComponents.EQUIPPABLE, Equippable.builder(type.getSlot())
						.setEquipSound(material.equipSound())
						.setAsset(material.assetId())
						.setSwappable(false)
						.setDispensable(false)
						.build());
			}
			String name = def.id() + "_" + suffix(piece);
			pieces.put(piece, register(name, p -> new MarkSuitPieceItem(p, def, piece), props));
		}
		SUITS.put(def.id(), Collections.unmodifiableMap(pieces));
	}

	public static ArmorType armorType(SuitPiece piece) {
		return switch (piece) {
			case BOOTS -> ArmorType.BOOTS;
			case LEGS -> ArmorType.LEGGINGS;
			case CHEST -> ArmorType.CHESTPLATE;
			case HELMET -> ArmorType.HELMET;
		};
	}

	private static String suffix(SuitPiece piece) {
		return switch (piece) {
			case BOOTS -> "boots";
			case LEGS -> "leggings";
			case CHEST -> "chestplate";
			case HELMET -> "helmet";
		};
	}

	private static Item reactor(ArcReactor reactor, Rarity rarity) {
		Item.Properties properties = new Item.Properties().stacksTo(1).rarity(rarity);
		// The next one starts in a machine, not on a crafting table: nobody would guess.
		if (reactor == ArcReactor.REFINED) ItemHints.hint(properties, "arc_reactor_mark2");
		return register(reactor.id, p -> new ArcReactorItem(p, reactor), properties);
	}

	public static Item reactor(ArcReactor reactor) {
		return switch (reactor) {
			case PALLADIUM -> ARC_REACTOR;
			case REFINED -> ARC_REACTOR_MARK_2;
			case NEW_ELEMENT -> ARC_REACTOR_NEW_ELEMENT;
			case NANOTECH -> ARC_REACTOR_NANOTECH;
		};
	}

	/** Every reactor, from the first to the best. */
	public static List<Item> reactors() {
		return java.util.Arrays.stream(ArcReactor.values()).map(Phase1Items::reactor).toList();
	}

	public static <T extends Item> T register(String name, Function<Item.Properties, T> factory, Item.Properties props) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props.setId(key)));
	}

	public static void bootstrap() {
	}
}
