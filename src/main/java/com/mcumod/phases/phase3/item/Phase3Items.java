package com.mcumod.phases.phase3.item;

import com.mcumod.phases.phase1.ability.HeroHealth;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.SerumItem;
import com.mcumod.phases.phase3.ability.PantherAbilities;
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
	}

	/** The herb crushed and drunk, as Zuri prepares it. */
	public static final Item HEART_SHAPED_ELIXIR = Phase1Items.register("heart_shaped_elixir",
			p -> new SerumItem(p, PantherAbilities.PATH), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)
					.component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK));

	/** Genetically altered, and in a bad mood. */
	public static final Item SPIDER_JAR = Phase1Items.register("spider_jar", SpiderBiteItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
	/** Worn on the wrists or simply carried. */
	public static final Item WEB_SHOOTERS = Phase1Items.register("web_shooters", Item::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

	/** A vial of Hank Pym's secret. */
	public static final Item PYM_PARTICLES = Phase1Items.register("pym_particles", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
	/** What flies when a disc is thrown; the suit makes them as it goes. */
	public static final Item BLUE_DISC = Phase1Items.register("pym_disc_blue", Item::new, new Item.Properties());
	public static final Item RED_DISC = Phase1Items.register("pym_disc_red", Item::new, new Item.Properties());

	private Phase3Items() {
	}

	/** Everything with a flat icon, in creative tab order. */
	public static List<Item> all() {
		return List.of(HEART_SHAPED_ELIXIR, SPIDER_JAR, WEB_SHOOTERS, PYM_PARTICLES);
	}

	public static void bootstrap() {
	}
}
