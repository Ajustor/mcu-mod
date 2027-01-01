package com.mcumod.client.datagen;

import com.mcumod.McuMod;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.hela.HelaItems;
import com.mcumod.phases.outriders.OutriderItems;
import com.mcumod.phases.thanos.ThanosItems;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.item.Costumes;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase3.block.Phase3Blocks;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.phase3.space.Space;
import com.mcumod.phases.phase3.space.SpaceBlocks;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.phase3.morag.Morag;
import com.mcumod.phases.phase3.titan.Titan;
import net.minecraft.advancements.predicates.LocationPredicate;
import net.minecraft.advancements.predicates.entity.EntityFlagsPredicate;
import net.minecraft.advancements.predicates.entity.EntityPredicate;
import net.minecraft.advancements.triggers.ChangeDimensionTrigger;
import net.minecraft.advancements.triggers.PlayerTrigger;
import net.minecraft.world.item.Items;
import com.mcumod.phases.dormammu.DormammuItems;
import com.mcumod.phases.dormammu.entity.DormammuEntities;
import com.mcumod.phases.invasion.InvasionItems;
import com.mcumod.phases.story.item.Illusion;
import com.mcumod.phases.stark.StarkItems;
import com.mcumod.phases.story.item.StoryItems;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricAdvancementProvider;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.triggers.ConsumeItemTrigger;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.triggers.ImpossibleTrigger;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.advancements.triggers.KilledTrigger;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/** The advancement tab doubles as a guide: it follows the film order and says what to look for next. */
public class McuAdvancementProvider extends FabricAdvancementProvider {

	private HolderLookup.Provider registries;
	private Consumer<AdvancementHolder> out;

	public McuAdvancementProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries);
	}

	@Override
	public void generateAdvancement(HolderLookup.Provider registries, Consumer<AdvancementHolder> out) {
		this.registries = registries;
		this.out = out;
		AdvancementHolder root = Advancement.Builder.advancement()
				.rootDisplay(Phase1Items.ARC_REACTOR, text("root", "title"), text("root", "description"),
						Identifier.withDefaultNamespace("gui/advancements/backgrounds/stone"), AdvancementType.TASK, true, false, false)
				.addCriterion("palladium", has(Phase1Items.RAW_PALLADIUM))
				.addCriterion("titanium", has(Phase1Items.RAW_TITANIUM))
				.requirements(AdvancementRequirements.Strategy.OR)
				.build(McuMod.id("root"));
		out.accept(root);

		AdvancementHolder reactor = task("arc_reactor", root, Phase1Items.ARC_REACTOR);
		AdvancementHolder refined = task("arc_reactor_mark2", reactor, Phase1Items.ARC_REACTOR_MARK_2);
		AdvancementHolder element = add("arc_reactor_new_element", task("new_element", refined, StarkItems.NEW_ELEMENT), Phase1Items.ARC_REACTOR_NEW_ELEMENT, AdvancementType.GOAL, has(Phase1Items.ARC_REACTOR_NEW_ELEMENT));
		add("arc_reactor_nanotech", element, Phase1Items.ARC_REACTOR_NANOTECH, AdvancementType.CHALLENGE, has(Phase1Items.ARC_REACTOR_NANOTECH));
		task("mark1", reactor, Phase1Items.piece(Phase1Suits.MARK_I, SuitPiece.CHEST));
		AdvancementHolder rig = task("prototype_rig", reactor, Phase1Items.piece(Phase1Suits.PROTOTYPE_RIG, SuitPiece.CHEST));
		AdvancementHolder mark2 = task("mark2", rig, Phase1Items.piece(Phase1Suits.MARK_II, SuitPiece.CHEST));
		AdvancementHolder mark3 = add("mark3", mark2, Phase1Items.piece(Phase1Suits.MARK_III, SuitPiece.CHEST), AdvancementType.GOAL,
				has(Phase1Items.piece(Phase1Suits.MARK_III, SuitPiece.CHEST)));
		AdvancementHolder mark4 = task("mark4", mark3, Phase1Items.piece(Phase1Suits.MARK_IV, SuitPiece.CHEST));
		add("mark5", mark4, Phase2Items.MARK_5_CASE, AdvancementType.TASK, has(Phase2Items.MARK_5_CASE));
		AdvancementHolder mark6 = task("mark6", mark4, Phase1Items.piece(Phase1Suits.MARK_VI, SuitPiece.CHEST));
		AdvancementHolder mark7 = add("mark7", mark6, Phase2Items.MARK_7_BRACELETS, AdvancementType.GOAL, has(Phase2Items.MARK_7_BRACELETS));
		AdvancementHolder mark8 = task("mark8", mark7, Phase1Items.piece(Phase1Suits.MARK_VIII, SuitPiece.CHEST));
		AdvancementHolder mark9 = task("mark9", mark8, Phase1Items.piece(Phase1Suits.MARK_IX, SuitPiece.CHEST));
		AdvancementHolder mark10 = task("mark10", mark9, Phase1Items.piece(Phase1Suits.MARK_X, SuitPiece.CHEST));
		AdvancementHolder vibranium = task("vibranium", root, Phase1Items.RAW_VIBRANIUM);
		AdvancementHolder shield = task("shield", vibranium, Phase1Items.VIBRANIUM_SHIELD);
		task("captain_america", shield, Phase1Items.piece(Costumes.CAPTAIN_AMERICA, SuitPiece.CHEST));
		AdvancementHolder serum = add("serum", root, Phase1Items.SUPER_SOLDIER_SERUM, AdvancementType.TASK, drank(Phase1Items.SUPER_SOLDIER_SERUM));
		add("gamma", serum, Phase1Items.GAMMA_SERUM, AdvancementType.GOAL, drank(Phase1Items.GAMMA_SERUM));
		AdvancementHolder mjolnir = add("mjolnir", root, Phase1Items.MJOLNIR, AdvancementType.GOAL, has(Phase1Items.MJOLNIR));
		AdvancementHolder uru = task("uru", mjolnir, Phase3Items.RAW_URU);
		add("stormbreaker", uru, Phase3Items.STORMBREAKER, AdvancementType.CHALLENGE, has(Phase3Items.STORMBREAKER));
		task("asgardian", mjolnir, Phase1Items.piece(Costumes.ASGARDIAN, SuitPiece.CHEST));
		AdvancementHolder herb = task("heart_shaped_herb", vibranium, Phase3Blocks.HEART_SHAPED_HERB_ITEM);
		add("heart_shaped_elixir", herb, Phase3Items.HEART_SHAPED_ELIXIR, AdvancementType.GOAL, drank(Phase3Items.HEART_SHAPED_ELIXIR));
		task("black_panther", herb, Phase1Items.piece(Phase3Suits.BLACK_PANTHER, SuitPiece.CHEST));
		AdvancementHolder spear = task("wakandan_spear", vibranium, com.mcumod.phases.wakanda.item.WakandaItems.SPEAR);
		add("base_dome", spear, com.mcumod.phases.wakanda.dome.BaseDomes.ITEM, AdvancementType.GOAL, has(com.mcumod.phases.wakanda.dome.BaseDomes.ITEM));
		AdvancementHolder jar = task("spider_jar", root, Phase3Items.SPIDER_JAR);
		AdvancementHolder shooters = task("web_shooters", jar, Phase3Items.WEB_SHOOTERS);
		add("spider_man", shooters, Phase1Items.piece(Phase3Suits.SPIDER_MAN, SuitPiece.CHEST), AdvancementType.GOAL, has(Phase1Items.piece(Phase3Suits.SPIDER_MAN, SuitPiece.CHEST)));
		add("iron_spider", shooters, Phase1Items.piece(Phase3Suits.IRON_SPIDER, SuitPiece.CHEST), AdvancementType.CHALLENGE, has(Phase1Items.piece(Phase3Suits.IRON_SPIDER, SuitPiece.CHEST)));
		AdvancementHolder pym = task("pym_particles", root, Phase3Items.PYM_PARTICLES);
		add("ant_man", pym, Phase1Items.piece(Phase3Suits.ANT_MAN, SuitPiece.CHEST), AdvancementType.GOAL, has(Phase1Items.piece(Phase3Suits.ANT_MAN, SuitPiece.CHEST)));
		add("wasp", pym, Phase1Items.piece(Phase3Suits.WASP, SuitPiece.CHEST), AdvancementType.GOAL, has(Phase1Items.piece(Phase3Suits.WASP, SuitPiece.CHEST)));
		AdvancementHolder tesseract = add("tesseract", root, Phase1Blocks.TESSERACT_ITEM, AdvancementType.GOAL, has(Phase1Blocks.TESSERACT_ITEM));

		AdvancementHolder mark42 = task("mark42", mark7, Phase1Items.piece(Phase2Suits.MARK_42, SuitPiece.CHEST));
		AdvancementHolder mark43 = add("mark43", mark42, Phase1Items.piece(Phase2Suits.MARK_43, SuitPiece.CHEST), AdvancementType.GOAL,
				has(Phase1Items.piece(Phase2Suits.MARK_43, SuitPiece.CHEST)));
		task("war_machine", mark43, Phase1Items.piece(com.mcumod.phases.warmachine.WarMachine.SUIT, SuitPiece.CHEST));
		task("mark45", mark43, Phase1Items.piece(Phase3Suits.MARK_45, SuitPiece.CHEST));
		AdvancementHolder mark46 = task("mark46", mark43, Phase1Items.piece(Phase3Suits.MARK_46, SuitPiece.CHEST));
		AdvancementHolder mark47 = task("mark47", mark46, Phase1Items.piece(Phase3Suits.MARK_47, SuitPiece.CHEST));
		AdvancementHolder mark50 = add("mark50", mark47, Phase3Items.NANO_HOUSING, AdvancementType.CHALLENGE, has(Phase3Items.NANO_HOUSING));
		add("mark85", mark50, Phase1Items.piece(Phase3Suits.MARK_85, SuitPiece.CHEST), AdvancementType.CHALLENGE, has(Phase1Items.piece(Phase3Suits.MARK_85, SuitPiece.CHEST)));
		add("mark39", mark7, Phase1Items.piece(Phase3Suits.MARK_39, SuitPiece.CHEST), AdvancementType.GOAL, has(Phase1Items.piece(Phase3Suits.MARK_39, SuitPiece.CHEST)));
		AdvancementHolder bottle = task("oxygen_tank", root, Phase3Items.OXYGEN_TANK);
		task("space_suit", bottle, Phase1Items.piece(Phase3Suits.SPACE_SUIT, SuitPiece.CHEST));
		AdvancementHolder space = add("space", bottle, SpaceBlocks.VIBRANIUM_ORE.asItem(), AdvancementType.GOAL, ChangeDimensionTrigger.TriggerInstance.changedDimensionTo(Space.KEY));
		AdvancementHolder titan = add("titan", space, Items.RED_SAND, AdvancementType.GOAL, PlayerTrigger.TriggerInstance.located(EntityPredicate.Builder.entity()
				.located(LocationPredicate.Builder.inDimension(Titan.KEY)).flags(EntityFlagsPredicate.Builder.flags().setOnGround(true))));
		AdvancementHolder morag = add("morag", space, Items.PRISMARINE_BRICKS, AdvancementType.GOAL, PlayerTrigger.TriggerInstance.located(EntityPredicate.Builder.entity()
				.located(LocationPredicate.Builder.inDimension(Morag.KEY)).flags(EntityFlagsPredicate.Builder.flags().setOnGround(true))));
		add("korath", morag, Items.PRISMARINE_CRYSTALS, AdvancementType.CHALLENGE, CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance())); // see Korath.die
		add("thanos", titan, ThanosItems.BLADE, AdvancementType.CHALLENGE, has(ThanosItems.BLADE));
		add("hulkbuster", mark43, Phase2Items.VERONICA_BEACON, AdvancementType.GOAL, has(Phase2Items.VERONICA_BEACON));
		AdvancementHolder badge = task("shield_badge", root, Phase2Items.SHIELD_BADGE);
		task("shield_suit", badge, Phase1Items.piece(Costumes.SHIELD_SUIT, SuitPiece.CHEST));
		AdvancementHolder ring = task("sling_ring", root, Phase2Items.SLING_RING);
		task("mystic_robes", ring, Phase1Items.piece(Costumes.MYSTIC_ROBES, SuitPiece.CHEST));
		add("eye_of_agamotto", ring, Phase2Items.EYE_OF_AGAMOTTO, AdvancementType.GOAL, has(Phase2Items.EYE_OF_AGAMOTTO));
		task("cloak_of_levitation", ring, Phase1Items.piece(Phase2Suits.CLOAK, SuitPiece.CHEST));
		AdvancementHolder breach = add("dark_breach", ring, DormammuItems.SEAL, AdvancementType.TASK, KilledTrigger.TriggerInstance.playerKilledEntity(
				EntityPredicate.Builder.entity().of(registries.lookupOrThrow(Registries.ENTITY_TYPE), DormammuEntities.ZEALOTS)));
		AdvancementHolder pages = add("stolen_pages", breach, DormammuItems.PAGES, AdvancementType.GOAL, has(DormammuItems.PAGES));
		add("dormammu", pages, DormammuItems.BOOK, AdvancementType.CHALLENGE, has(DormammuItems.BOOK));
		add("mirror_dimension", ring, Items.AMETHYST_SHARD, AdvancementType.GOAL,
				ChangeDimensionTrigger.TriggerInstance.changedDimensionTo(MirrorDimension.KEY));
		add("power_orb", vibranium, Phase2Items.POWER_ORB, AdvancementType.GOAL, has(Phase2Items.POWER_ORB));
		add("space_stone", tesseract, Phase2Items.SPACE_STONE, AdvancementType.GOAL, has(Phase2Items.SPACE_STONE));
		AdvancementHolder scepter = add("loki_scepter", badge, Phase2Items.LOKI_SCEPTER, AdvancementType.GOAL, has(Phase2Items.LOKI_SCEPTER));
		add("fury_pager", badge, StoryItems.FURY_PAGER, AdvancementType.TASK, has(StoryItems.FURY_PAGER));
		add("red_skull", scepter, StoryItems.SKULL_PISTOL, AdvancementType.CHALLENGE, CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance())); // see Stories.honour
		add("scarlet_witch", scepter, Phase1Items.piece(Costumes.SCARLET_WITCH, SuitPiece.HELMET), AdvancementType.CHALLENGE, CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance())); // see Awakening
		add("cosmic", scepter, com.mcumod.phases.cosmic.LightEngineBlock.ENGINE.asItem(), AdvancementType.CHALLENGE, CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance())); // see LightEngineBlock
		AdvancementHolder symbiote = add("symbiote", badge, Items.INK_SAC, AdvancementType.GOAL, CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance())); // see Symbiote.join
		add("carnage", symbiote, Items.REDSTONE, AdvancementType.CHALLENGE, CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance())); // see Carnage.die
		add("leviathan", scepter, InvasionItems.LEVIATHAN_TROPHY, AdvancementType.CHALLENGE, has(InvasionItems.LEVIATHAN_TROPHY));
		add("ultron", vibranium, com.mcumod.phases.ultron.UltronItems.ULTRON_CORE, AdvancementType.CHALLENGE, has(com.mcumod.phases.ultron.UltronItems.ULTRON_CORE));
		add("hela", mjolnir, HelaItems.headdress(), AdvancementType.CHALLENGE, has(HelaItems.headdress()));
		add("proxima_spear", spear, OutriderItems.SPEAR, AdvancementType.CHALLENGE, has(OutriderItems.SPEAR));
		add("necrosword", mjolnir, HelaItems.NECROSWORD, AdvancementType.GOAL, has(HelaItems.NECROSWORD));
		add("loki", scepter, Illusion.helmet(), AdvancementType.CHALLENGE, has(Illusion.helmet()));
		AdvancementHolder mind = task("mind_stone", scepter, Phase2Items.MIND_STONE);
		AdvancementHolder cradle = task("regeneration_cradle", mind, Phase2Items.CRADLE_ITEM);
		task("vibranium_body", cradle, Phase2Items.VIBRANIUM_BODY);
		task("ultron_body", cradle, Phase2Items.ULTRON_BODY);
		add("neural_link", cradle, Phase2Items.NEURAL_LINK, AdvancementType.GOAL, has(Phase2Items.NEURAL_LINK));
		add("infinity_gauntlet", vibranium, Phase2Items.INFINITY_GAUNTLET, AdvancementType.CHALLENGE, has(Phase2Items.INFINITY_GAUNTLET));
		add("soul_stone", vibranium, Phase2Items.SOUL_STONE, AdvancementType.CHALLENGE, has(Phase2Items.SOUL_STONE));
		AdvancementHolder dark = add("svartalfheim", vibranium, Items.BASALT, AdvancementType.TASK, ChangeDimensionTrigger.TriggerInstance.changedDimensionTo(com.mcumod.phases.phase3.svartalfheim.Svartalfheim.KEY));
		add("malekith", dark, Items.NETHERITE_SCRAP, AdvancementType.CHALLENGE, CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance())); // see AetherWatch.beaten
		add("aether", dark, Phase2Items.AETHER_VESSEL, AdvancementType.GOAL, has(Phase2Items.AETHER_VESSEL));
	}

	private AdvancementHolder task(String id, AdvancementHolder parent, Item icon) {
		return add(id, parent, icon, AdvancementType.TASK, has(icon));
	}

	private AdvancementHolder add(String id, AdvancementHolder parent, Item icon, AdvancementType type, Criterion<?> criterion) {
		AdvancementHolder holder = Advancement.Builder.advancement().parent(parent)
				.display(icon, text(id, "title"), text(id, "description"), type, true, true, false)
				.addCriterion("done", criterion).build(McuMod.id(id));
		out.accept(holder);
		return holder;
	}

	private Criterion<?> has(Item item) {
		return InventoryChangeTrigger.TriggerInstance.hasItems(item);
	}

	private Criterion<?> drank(Item item) {
		return ConsumeItemTrigger.TriggerInstance.usedItem(registries.lookupOrThrow(Registries.ITEM), item);
	}

	private static Component text(String id, String part) {
		return Component.translatable("advancements.mcu." + id + "." + part);
	}
}
