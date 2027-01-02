package com.mcumod.client.datagen;

import com.mcumod.phases.wakanda.block.WakandaBlocks;
import com.mcumod.phases.wakanda.item.WakandaItems;
import com.mcumod.village.McuVillagers;
import com.mcumod.McuMod;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.item.Costumes;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase3.block.Phase3Blocks;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.phase3.space.SpaceBlocks;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.invasion.InvasionBlocks;
import com.mcumod.phases.invasion.InvasionItems;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.octopus.OctopusItems;
import com.mcumod.phases.stark.StarkItems;
import com.mcumod.phases.story.item.StoryItems;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricRecipeProvider;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.data.recipes.SmithingTransformRecipeBuilder;
import com.mcumod.phases.ultron.UltronItems;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ItemLike;

/**
 * No suit asks for another one: whoever has the materials builds the one they want, the later ones being dearer. The Mark 85
 * alone is made out of the Mark 50, whose nanites it keeps.
 * Reactors do grow out of each other. Whatever is electronic has a circuit in it, always {@code #}: a simple one, an advanced
 * one or one of Stark's, in the place of one of its parts rather than on top of them. The Tesseract is found, never crafted; the weapons of Thor
 * are forged in the light of a star (see {@code StarCrucibleBlockEntity}).
 */
public class McuRecipeProvider extends FabricRecipeProvider {

	public McuRecipeProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries);
	}

	@Override
	public String getName() {
		return "MCU recipes";
	}

	@Override
	protected RecipeProvider createRecipeProvider(HolderLookup.Provider registries,
			BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements) {
		return new RecipeProvider(recipes, advancements) {
			@Override
			public void buildRecipes() {
				Item protoChest = Phase1Items.piece(Phase1Suits.PROTOTYPE_RIG, SuitPiece.CHEST);
				Item protoBoots = Phase1Items.piece(Phase1Suits.PROTOTYPE_RIG, SuitPiece.BOOTS);

				smelt(Phase1Items.PALLADIUM_INGOT, 1f, Phase1Items.RAW_PALLADIUM, Phase1Blocks.PALLADIUM_ORE, Phase1Blocks.DEEPSLATE_PALLADIUM_ORE, SpaceBlocks.PALLADIUM_ORE);
				smelt(Phase1Items.TITANIUM_INGOT, 0.8f, Phase1Items.RAW_TITANIUM, Phase1Blocks.TITANIUM_ORE, Phase1Blocks.DEEPSLATE_TITANIUM_ORE);
				oreBlasting(List.of(Phase1Items.RAW_VIBRANIUM, Phase1Blocks.VIBRANIUM_ORE), RecipeCategory.MISC, CookingBookCategory.MISC,
						Phase1Items.VIBRANIUM_INGOT, 2f, 400, "vibranium_ingot"); // an ordinary furnace is not hot enough
				oreBlasting(List.of(Phase3Items.RAW_URU, Phase1Blocks.URU_ORE), RecipeCategory.MISC, CookingBookCategory.MISC,
						Phase3Items.URU_INGOT, 3f, 600, "uru_ingot");
				shapeless(RecipeCategory.MISC, Phase1Items.GOLD_TITANIUM_INGOT, 2)
						.requires(Items.GOLD_INGOT, 2).requires(Phase1Items.TITANIUM_INGOT, 2)
						.unlockedBy("has_titanium", has(Phase1Items.TITANIUM_INGOT)).save(output, key("gold_titanium_ingot"));

				// Three circuits, each made of the one before.
				shapeless(RecipeCategory.MISC, StarkItems.CIRCUIT, 2)
						.requires(Items.COPPER_INGOT).requires(Items.REDSTONE).requires(Items.QUARTZ)
						.unlockedBy("has_quartz", has(Items.QUARTZ)).save(output, key("circuit"));
				shapeless(RecipeCategory.MISC, StarkItems.ADVANCED_CIRCUIT)
						.requires(StarkItems.CIRCUIT, 2).requires(Items.GOLD_INGOT).requires(Items.COMPARATOR)
						.unlockedBy("has_circuit", has(StarkItems.CIRCUIT)).save(output, key("advanced_circuit"));
				shapeless(RecipeCategory.MISC, StarkItems.STARK_CIRCUIT)
						.requires(StarkItems.ADVANCED_CIRCUIT, 2).requires(Items.DIAMOND).requires(Phase1Items.VIBRANIUM_INGOT)
						.unlockedBy("has_advanced_circuit", has(StarkItems.ADVANCED_CIRCUIT)).save(output, key("stark_circuit"));

				save(shaped(RecipeCategory.COMBAT, Phase1Items.ARC_REACTOR)
						.pattern("CLC").pattern("PRP").pattern("CLC")
						.define('C', Items.COPPER_INGOT).define('L', Items.GLASS_PANE)
						.define('R', Items.REDSTONE_BLOCK).define('P', Phase1Items.PALLADIUM_INGOT)
						.unlockedBy("has_palladium", has(Phase1Items.PALLADIUM_INGOT)), "arc_reactor");
				// Each reactor is built around the one before
				save(shaped(RecipeCategory.COMBAT, Phase1Items.ARC_REACTOR_MARK_2)
						.pattern("T#T").pattern("PRP").pattern("TPT")
						.define('#', StarkItems.CIRCUIT).define('T', Phase1Items.TITANIUM_INGOT).define('P', Phase1Items.PALLADIUM_INGOT).define('R', Phase1Items.ARC_REACTOR)
						.unlockedBy("has_arc_reactor", has(Phase1Items.ARC_REACTOR)), "arc_reactor_mark2");
				save(shaped(RecipeCategory.COMBAT, Phase1Items.ARC_REACTOR_NEW_ELEMENT)
						.pattern(" E ").pattern("#RG").pattern(" V ")
						.define('#', StarkItems.ADVANCED_CIRCUIT).define('E', StarkItems.NEW_ELEMENT).define('V', Phase1Items.VIBRANIUM_INGOT).define('G', Phase1Items.GOLD_TITANIUM_INGOT)
						.define('R', Phase1Items.ARC_REACTOR_MARK_2)
						.unlockedBy("has_new_element", has(StarkItems.NEW_ELEMENT)), "arc_reactor_new_element");
				save(shaped(RecipeCategory.COMBAT, Phase1Items.ARC_REACTOR_NANOTECH)
						.pattern("#NV").pattern("GRG").pattern("VNV")
						.define('#', StarkItems.STARK_CIRCUIT).define('N', Items.NETHERITE_INGOT).define('V', Phase1Items.VIBRANIUM_INGOT).define('G', Phase1Items.GOLD_TITANIUM_INGOT)
						.define('R', Phase1Items.ARC_REACTOR_NEW_ELEMENT)
						.unlockedBy("has_arc_reactor", has(Phase1Items.ARC_REACTOR_NEW_ELEMENT)), "arc_reactor_nanotech");
				save(shaped(RecipeCategory.MISC, Phase1Items.REPULSOR_EMITTER, 2)
						.pattern("CLC").pattern("RPR").pattern("C#C")
						.define('C', Items.COPPER_INGOT).define('L', Items.GLASS_PANE).define('R', Items.REDSTONE)
						.define('P', Phase1Items.PALLADIUM_INGOT).define('#', StarkItems.CIRCUIT)
						.unlockedBy("has_palladium", has(Phase1Items.PALLADIUM_INGOT)), "repulsor_emitter");
				// Four arms, then a harness to hold them.
				save(shaped(RecipeCategory.COMBAT, OctopusItems.MECHANICAL_ARM)
						.pattern("TRT").pattern(" P ").pattern("T#T")
						.define('T', Phase1Items.TITANIUM_INGOT).define('R', Items.REDSTONE).define('#', StarkItems.CIRCUIT).define('P', Items.PISTON)
						.unlockedBy("has_circuit", has(StarkItems.CIRCUIT)), "mechanical_arm");
				save(shaped(RecipeCategory.COMBAT, OctopusItems.HARNESS)
						.pattern("L L").pattern("T#T").pattern("LTL")
						.define('T', Phase1Items.TITANIUM_INGOT).define('L', Items.LEATHER).define('#', StarkItems.ADVANCED_CIRCUIT)
						.unlockedBy("has_advanced_circuit", has(StarkItems.ADVANCED_CIRCUIT)), "arm_harness");
				save(shaped(RecipeCategory.COMBAT, OctopusItems.ARMS)
						.pattern("A A").pattern(" H ").pattern("A A")
						.define('A', OctopusItems.MECHANICAL_ARM).define('H', OctopusItems.HARNESS)
						.unlockedBy("has_mechanical_arm", has(OctopusItems.MECHANICAL_ARM)), "octopus_arms");
				// Only for whoever has read the plans, see FalconPlans.
				save(shaped(RecipeCategory.COMBAT, com.mcumod.phases.falcon.FalconItems.WINGS)
						.pattern("TTT").pattern("EHE").pattern("T#T")
						.define('T', Phase1Items.TITANIUM_INGOT).define('E', Phase1Items.REPULSOR_EMITTER).define('H', OctopusItems.HARNESS).define('#', StarkItems.ADVANCED_CIRCUIT)
						.unlockedBy("has_falcon_plans", has(com.mcumod.phases.falcon.FalconItems.PLANS)), "falcon_wings");
				// The bow of Hawkeye, and what goes with it: see HawkeyeItems.
				save(shaped(RecipeCategory.COMBAT, com.mcumod.phases.hawkeye.HawkeyeItems.BOW)
						.pattern("TLT").pattern("#B ").pattern("T  ")
						.define('T', Phase1Items.TITANIUM_INGOT).define('L', Items.LEATHER).define('#', StarkItems.CIRCUIT).define('B', Items.BOW)
						.unlockedBy("has_badge", has(Phase2Items.SHIELD_BADGE)), "hawkeye_bow");
				save(shaped(RecipeCategory.COMBAT, com.mcumod.phases.hawkeye.HawkeyeItems.QUIVER)
						.pattern("LAL").pattern("LAL").pattern("TLT")
						.define('T', Phase1Items.TITANIUM_INGOT).define('L', Items.LEATHER).define('A', Items.ARROW)
						.unlockedBy("has_badge", has(Phase2Items.SHIELD_BADGE)), "hawkeye_quiver");
				arrows(com.mcumod.phases.hawkeye.HawkeyeItems.EXPLOSIVE, Items.GUNPOWDER, "explosive_arrow");
				arrows(com.mcumod.phases.hawkeye.HawkeyeItems.SHOCK, Items.REDSTONE, "shock_arrow");
				arrows(com.mcumod.phases.hawkeye.HawkeyeItems.NET, Items.STRING, "net_arrow");
				arrows(com.mcumod.phases.hawkeye.HawkeyeItems.PARASITE, com.mcumod.phases.hawkeye.HawkeyeItems.DISC, "parasite_arrow");
				arrows(com.mcumod.phases.hawkeye.HawkeyeItems.GRAPPLE, Items.TRIPWIRE_HOOK, "grapple_arrow");
				save(shaped(RecipeCategory.REDSTONE, StarkBlocks.PLATFORM)
						.pattern("TGT").pattern("I#I").pattern("BWB")
						.define('T', Items.PISTON).define('G', Items.GLASS).define('I', Items.IRON_INGOT)
						.define('#', StarkItems.CIRCUIT).define('B', Items.IRON_BLOCK).define('W', StarkBlocks.CABLE)
						.unlockedBy("has_arc_reactor", has(Phase1Items.ARC_REACTOR)), "suit_platform");
				save(shaped(RecipeCategory.REDSTONE, StarkBlocks.RING)
						.pattern("AIA").pattern("I#I").pattern("BWB")
						.define('A', OctopusItems.MECHANICAL_ARM).define('I', Items.IRON_INGOT)
						.define('#', StarkItems.ADVANCED_CIRCUIT).define('B', Items.IRON_BLOCK).define('W', StarkBlocks.CABLE)
						.unlockedBy("has_suit_platform", has(StarkBlocks.PLATFORM)), "suit_ring");
				save(shaped(RecipeCategory.REDSTONE, StarkBlocks.LINE)
						.pattern("TPT").pattern("B#B").pattern("CWC").define('T', Phase1Items.TITANIUM_INGOT).define('P', Items.PISTON)
						.define('#', StarkItems.ADVANCED_CIRCUIT).define('W', Items.CRAFTING_TABLE).define('B', Items.IRON_BLOCK).define('C', StarkBlocks.CABLE)
						.unlockedBy("has_generator", has(StarkBlocks.GENERATOR)), "production_line");

				save(shaped(RecipeCategory.REDSTONE, StarkBlocks.GENERATOR)
						.pattern("ICI").pattern("C#C").pattern("III").define('I', Items.IRON_INGOT).define('C', Items.COPPER_INGOT).define('#', StarkItems.CIRCUIT)
						.unlockedBy("has_arc_reactor", has(Phase1Items.ARC_REACTOR)), "arc_generator");
				save(shaped(RecipeCategory.REDSTONE, StarkBlocks.CABLE, 16)
						.pattern("CCC").pattern("RRR").pattern("CCC").define('C', Items.COPPER_INGOT).define('R', Items.REDSTONE)
						.unlockedBy("has_generator", has(StarkBlocks.GENERATOR)), "stark_cable");
				save(shaped(RecipeCategory.REDSTONE, StarkBlocks.ACCELERATOR)
						.pattern("CGC").pattern("#VR").pattern("IBI").define('#', StarkItems.ADVANCED_CIRCUIT).define('C', Items.COPPER_BLOCK.weathering().unaffected()).define('G', Phase1Items.GOLD_TITANIUM_INGOT).define('R', Items.REDSTONE)
						.define('V', Phase1Items.VIBRANIUM_INGOT).define('I', Items.IRON_INGOT).define('B', Items.IRON_BLOCK)
						.unlockedBy("has_arc_reactor", has(Phase1Items.ARC_REACTOR_MARK_2)), "particle_accelerator");
				save(shaped(RecipeCategory.REDSTONE, StarkBlocks.STATION)
						.pattern("EIE").pattern("C#C").pattern("BWB").define('E', Phase1Items.REPULSOR_EMITTER).define('I', Phase1Items.TITANIUM_INGOT)
						.define('C', Items.COPPER_INGOT).define('#', StarkItems.CIRCUIT).define('B', Items.IRON_BLOCK).define('W', StarkBlocks.CABLE)
						.unlockedBy("has_generator", has(StarkBlocks.GENERATOR)), "suit_station");
				save(shaped(RecipeCategory.REDSTONE, StarkBlocks.POD_STATION)
						.pattern("T T").pattern("E#E").pattern("BWB").define('T', Phase1Items.TITANIUM_INGOT).define('E', Phase1Items.REPULSOR_EMITTER)
						.define('#', StarkItems.ADVANCED_CIRCUIT).define('B', Items.IRON_BLOCK).define('W', StarkBlocks.CABLE)
						.unlockedBy("has_station", has(StarkBlocks.STATION)), "pod_station");

				// The server is an advanced machine; what is fixed to the walls around it is simple
				save(shaped(RecipeCategory.REDSTONE, StarkBlocks.JARVIS_SERVER)
						.pattern("TGT").pattern("R#R").pattern("BWB").define('T', Phase1Items.TITANIUM_INGOT).define('G', Items.GLASS)
						.define('R', Items.REDSTONE).define('#', StarkItems.ADVANCED_CIRCUIT).define('B', Items.IRON_BLOCK).define('W', StarkBlocks.CABLE)
						.unlockedBy("has_generator", has(StarkBlocks.GENERATOR)), "jarvis_server");
				save(shaped(RecipeCategory.REDSTONE, StarkBlocks.JARVIS_SPEAKER)
						.pattern("INI").pattern("C#C").define('I', Items.IRON_INGOT).define('N', Items.NOTE_BLOCK).define('C', Items.COPPER_INGOT).define('#', StarkItems.CIRCUIT)
						.unlockedBy("has_server", has(StarkBlocks.JARVIS_SERVER)), "jarvis_speaker");
				save(shaped(RecipeCategory.REDSTONE, StarkBlocks.JARVIS_RELAY)
						.pattern("ITI").pattern("C#C").define('I', Items.IRON_INGOT).define('T', Items.REDSTONE_TORCH).define('C', Items.COPPER_INGOT).define('#', StarkItems.CIRCUIT)
						.unlockedBy("has_server", has(StarkBlocks.JARVIS_SERVER)), "jarvis_relay");
				save(shaped(RecipeCategory.REDSTONE, StarkBlocks.JARVIS_SENSOR)
						.pattern("IOI").pattern("C#C").define('I', Items.IRON_INGOT).define('O', Items.OBSERVER).define('C', Items.COPPER_INGOT).define('#', StarkItems.CIRCUIT)
						.unlockedBy("has_server", has(StarkBlocks.JARVIS_SERVER)), "jarvis_sensor");
				save(shaped(RecipeCategory.REDSTONE, StarkBlocks.WORKSHOP)
						.pattern("P#P").pattern("ICI").pattern("IWI").define('P', Items.PISTON).define('#', StarkItems.CIRCUIT).define('I', Items.IRON_INGOT).define('C', Items.CRAFTING_TABLE).define('W', StarkBlocks.CABLE)
						.unlockedBy("has_server", has(StarkBlocks.JARVIS_SERVER)), "jarvis_workshop");

				// Prototype rig: leather straps, a first circuit, bare emitters
				save(shaped(RecipeCategory.COMBAT, protoChest)
						.pattern("L L").pattern("E#E").pattern("I I")
						.define('L', Items.LEATHER).define('E', Phase1Items.REPULSOR_EMITTER)
						.define('#', StarkItems.CIRCUIT).define('I', Items.IRON_INGOT)
						.unlockedBy("has_emitter", has(Phase1Items.REPULSOR_EMITTER)), "prototype_rig_chestplate");
				save(shaped(RecipeCategory.COMBAT, protoBoots)
						.pattern("# C").pattern("I I").pattern("E E")
						.define('#', StarkItems.CIRCUIT).define('C', Items.COPPER_INGOT).define('I', Items.IRON_INGOT).define('E', Phase1Items.REPULSOR_EMITTER)
						.unlockedBy("has_emitter", has(Phase1Items.REPULSOR_EMITTER)), "prototype_rig_boots");

				// Mark I: scrap iron, a flamethrower and gunpowder rockets
				Item iron = Items.IRON_INGOT;
				piece(Phase1Suits.MARK_I, SuitPiece.HELMET, iron, b -> b.pattern("BMB").pattern("M M").define('B', Items.IRON_BLOCK).define('M', iron));
				piece(Phase1Suits.MARK_I, SuitPiece.CHEST, iron, b -> b.pattern("B B").pattern("MFM").pattern("BMB")
						.define('B', Items.IRON_BLOCK).define('M', iron).define('F', Items.FLINT_AND_STEEL));
				piece(Phase1Suits.MARK_I, SuitPiece.LEGS, iron, b -> b.pattern("BMB").pattern("M M").pattern("M M").define('B', Items.IRON_BLOCK).define('M', iron));
				piece(Phase1Suits.MARK_I, SuitPiece.BOOTS, iron, b -> b.pattern("M M").pattern("BGB")
						.define('B', Items.IRON_BLOCK).define('M', iron).define('G', Items.GUNPOWDER));

				stark(Phase1Suits.MARK_II, Phase1Items.TITANIUM_INGOT, Items.REDSTONE);
				stark(Phase1Suits.MARK_III, Phase1Items.GOLD_TITANIUM_INGOT, Items.DYE.pick(DyeColor.RED));

				// Any suit can be built without the ones before it: plates and a circuit around an ordinary piece of armour.
				Item gold = Phase1Items.GOLD_TITANIUM_INGOT, repulsor = Phase1Items.REPULSOR_EMITTER;
				for (SuitPiece piece : SuitPiece.values()) {
					Item plain = armour(piece, false), strong = armour(piece, true);
					piece(Phase1Suits.MARK_IV, piece, gold, b -> b.pattern("M#M").pattern("QPQ").pattern("MQM")
							.define('#', StarkItems.CIRCUIT).define('M', gold).define('Q', Items.QUARTZ).define('P', plain));
					piece(Phase1Suits.MARK_VI, piece, gold, b -> b.pattern("MEM").pattern("#PD").pattern("MMM")
							.define('#', StarkItems.ADVANCED_CIRCUIT).define('M', gold).define('E', repulsor).define('D', Items.DIAMOND).define('P', plain));
					piece(Phase1Suits.MARK_VII, piece, gold, b -> b.pattern("MEM").pattern("TPT").pattern("M#M")
							.define('#', StarkItems.ADVANCED_CIRCUIT).define('M', gold).define('E', repulsor).define('T', Phase1Items.TITANIUM_INGOT).define('P', strong));
					piece(Phase1Suits.MARK_VIII, piece, gold, b -> b.pattern("M#M").pattern("TPT").pattern("MCM")
							.define('#', StarkItems.ADVANCED_CIRCUIT).define('M', gold).define('C', Items.COMPARATOR).define('T', Phase1Items.TITANIUM_INGOT).define('P', strong));
					piece(Phase1Suits.MARK_IX, piece, gold, b -> b.pattern("GEG").pattern("MPM").pattern("G#G")
							.define('#', StarkItems.ADVANCED_CIRCUIT).define('M', gold).define('E', repulsor).define('G', Items.GOLD_INGOT).define('P', strong));
					piece(Phase1Suits.MARK_X, piece, gold, b -> b.pattern("T#T").pattern("MPM").pattern("TDT")
							.define('#', StarkItems.ADVANCED_CIRCUIT).define('M', gold).define('D', Items.DIAMOND).define('T', Phase1Items.TITANIUM_INGOT).define('P', strong));
				}
				// Mark V: thin plates, hinges and a circuit, folded in a suitcase.
				Item titanium = Phase1Items.TITANIUM_INGOT, hinge = Items.PISTON;
				piece(Phase1Suits.MARK_V, SuitPiece.HELMET, hinge, b -> b.pattern("T#T").pattern("T T").define('T', titanium).define('#', StarkItems.CIRCUIT));
				piece(Phase1Suits.MARK_V, SuitPiece.CHEST, hinge, b -> b.pattern("T T").pattern("HEH").pattern("T#T").define('#', StarkItems.CIRCUIT).define('T', titanium).define('H', hinge).define('E', repulsor));
				piece(Phase1Suits.MARK_V, SuitPiece.LEGS, hinge, b -> b.pattern("T#T").pattern("T T").pattern("T T").define('T', titanium).define('#', StarkItems.CIRCUIT));
				piece(Phase1Suits.MARK_V, SuitPiece.BOOTS, hinge, b -> b.pattern("T T").pattern("# H").define('T', titanium).define('#', StarkItems.CIRCUIT).define('H', hinge));
				save(shaped(RecipeCategory.COMBAT, Phase2Items.MARK_5_CASE)
						.pattern(" L ").pattern("TRT").pattern("T#T").define('L', Items.LEATHER).define('T', titanium)
						.define('R', Items.DYE.pick(DyeColor.RED)).define('#', StarkItems.CIRCUIT)
						.unlockedBy("has_mark5", has(Phase1Items.piece(Phase1Suits.MARK_V, SuitPiece.CHEST))), "mark5_case");
				save(shaped(RecipeCategory.COMBAT, Phase2Items.MARK_7_BRACELETS)
						.pattern("T#T").pattern("EPE").pattern("TRT").define('T', titanium).define('#', StarkItems.ADVANCED_CIRCUIT).define('R', Items.REDSTONE_BLOCK)
						.define('E', repulsor).define('P', Phase1Items.PALLADIUM_INGOT)
						.unlockedBy("has_mark7", has(Phase1Items.piece(Phase1Suits.MARK_VII, SuitPiece.CHEST))), "mark7_bracelets");

				save(shaped(RecipeCategory.COMBAT, Phase1Items.VIBRANIUM_SHIELD)
						.pattern("RVR").pattern("VWV").pattern("BVB")
						.define('V', Phase1Items.VIBRANIUM_INGOT).define('W', Items.DYE.pick(DyeColor.WHITE))
						.define('R', Items.DYE.pick(DyeColor.RED)).define('B', Items.DYE.pick(DyeColor.BLUE))
						.unlockedBy("has_vibranium", has(Phase1Items.VIBRANIUM_INGOT)), "vibranium_shield");
				shapeless(RecipeCategory.BREWING, Phase1Items.SUPER_SOLDIER_SERUM)
						.requires(Items.GLASS_BOTTLE).requires(Items.GOLDEN_APPLE).requires(Items.BLAZE_POWDER)
						.requires(Items.GLOWSTONE_DUST).requires(Items.SUGAR)
						.unlockedBy("has_blaze_powder", has(Items.BLAZE_POWDER)).save(output, key("super_soldier_serum"));
				shapeless(RecipeCategory.BREWING, Phase1Items.GAMMA_SERUM)
						.requires(Phase1Items.SUPER_SOLDIER_SERUM).requires(Items.EMERALD).requires(Items.GLOWSTONE_DUST)
						.requires(Items.FERMENTED_SPIDER_EYE)
						.unlockedBy("has_serum", has(Phase1Items.SUPER_SOLDIER_SERUM)).save(output, key("gamma_serum"));

				// Mark 42: every piece flies on its own, so every piece has its own emitter.
				Item alloy = Phase1Items.GOLD_TITANIUM_INGOT, emitter = Phase1Items.REPULSOR_EMITTER;
				piece(Phase2Suits.MARK_42, SuitPiece.HELMET, emitter, b -> b.pattern("MMM").pattern("MEM").pattern(" # ")
						.define('M', alloy).define('E', emitter).define('#', StarkItems.ADVANCED_CIRCUIT));
				piece(Phase2Suits.MARK_42, SuitPiece.CHEST, emitter, b -> b.pattern("M#M").pattern("EDE").pattern("MMM")
						.define('M', alloy).define('E', emitter).define('#', StarkItems.ADVANCED_CIRCUIT).define('D', Items.DIAMOND));
				piece(Phase2Suits.MARK_42, SuitPiece.LEGS, emitter, b -> b.pattern("M#M").pattern("E E").pattern("M M")
						.define('M', alloy).define('E', emitter).define('#', StarkItems.ADVANCED_CIRCUIT));
				piece(Phase2Suits.MARK_42, SuitPiece.BOOTS, emitter, b -> b.pattern("M#M").pattern("E E")
						.define('M', alloy).define('E', emitter).define('#', StarkItems.ADVANCED_CIRCUIT));
				for (SuitPiece piece : SuitPiece.values()) {
					Item strong = armour(piece, true);
					// Mark 43: sturdier, with a mind of its own.
					piece(Phase2Suits.MARK_43, piece, alloy, b -> b.pattern("RMR").pattern("#PD").pattern("MEM")
							.define('#', StarkItems.ADVANCED_CIRCUIT).define('R', Items.DYE.pick(DyeColor.RED)).define('M', alloy).define('D', Items.DIAMOND).define('E', emitter).define('P', strong));
					piece(Phase3Suits.MARK_46, piece, emitter, b -> b.pattern("TET").pattern("#PD").pattern("TET")
							.define('#', StarkItems.STARK_CIRCUIT).define('T', Phase1Items.TITANIUM_INGOT).define('E', emitter).define('D', Items.DIAMOND).define('P', strong));
					// Mark 39: sealed, for where there is no air.
					piece(Phase3Suits.MARK_39, piece, Phase1Items.TITANIUM_INGOT, b -> b.pattern("T#T").pattern("BPB").pattern("TET")
							.define('T', Phase1Items.TITANIUM_INGOT).define('#', StarkItems.ADVANCED_CIRCUIT).define('B', Phase3Items.OXYGEN_TANK).define('E', emitter).define('P', strong));
					piece(Phase3Suits.MARK_47, piece, alloy, b -> b.pattern("MGM").pattern("EPE").pattern("M#M")
							.define('M', alloy).define('G', Items.GOLD_BLOCK).define('E', emitter).define('#', StarkItems.STARK_CIRCUIT).define('P', strong));
					// Mark 45: rounded plates, and an amethyst behind the six sides of its reactor.
					piece(Phase3Suits.MARK_45, piece, alloy, b -> b.pattern("RAR").pattern("EPE").pattern("M#M")
							.define('R', Items.DYE.pick(DyeColor.RED)).define('A', Items.AMETHYST_SHARD).define('E', emitter).define('P', strong).define('M', alloy).define('#', StarkItems.STARK_CIRCUIT));
					// War Machine: thick plates, and what it takes to load the guns.
					piece(com.mcumod.phases.warmachine.WarMachine.SUIT, piece, Phase1Items.TITANIUM_INGOT, b -> b.pattern("TGT").pattern("BPB").pattern("T#T")
							.define('T', Phase1Items.TITANIUM_INGOT).define('G', Items.GUNPOWDER).define('B', Items.IRON_BLOCK).define('P', strong).define('#', StarkItems.STARK_CIRCUIT));
					// Mark 50: nanites instead of plates, in a housing of their own.
					piece(Phase3Suits.MARK_50, piece, Phase1Items.VIBRANIUM_INGOT, b -> b.pattern("VDV").pattern("EPE").pattern("D#D")
							.define('V', Phase1Items.VIBRANIUM_INGOT).define('D', Items.DIAMOND).define('E', emitter).define('#', StarkItems.STARK_CIRCUIT).define('P', strong));
				}
				save(shaped(RecipeCategory.COMBAT, Phase3Items.NANO_HOUSING)
						.pattern("MGM").pattern("#DV").pattern("MGM").define('#', StarkItems.STARK_CIRCUIT).define('M', alloy).define('G', Items.GLOWSTONE).define('V', Phase1Items.VIBRANIUM_INGOT).define('D', Items.DIAMOND_BLOCK)
						.unlockedBy("has_mark50", has(Phase1Items.piece(Phase3Suits.MARK_50, SuitPiece.CHEST))), "nano_housing");

				// Mark 85: each piece of the Mark 50 keeps its wear and its enchantments. The vibranium is in the circuit.
				for (SuitPiece piece : SuitPiece.values()) {
					Item result = Phase1Items.piece(Phase3Suits.MARK_85, piece);
					SmithingTransformRecipeBuilder.smithing(Ingredient.of(StarkItems.STARK_CIRCUIT), Ingredient.of(Phase1Items.piece(Phase3Suits.MARK_50, piece)),
							Ingredient.of(Phase3Items.ENERGY_CONDENSER), RecipeCategory.COMBAT, result).unlocks("has_condenser", has(Phase3Items.ENERGY_CONDENSER))
							.save(output, key(BuiltInRegistries.ITEM.getKey(result).getPath()));
				}
				save(shaped(RecipeCategory.COMBAT, Phase3Items.MARK_85_HOUSING)
						.pattern("MNM").pattern("#DV").pattern("MNM").define('#', StarkItems.STARK_CIRCUIT).define('M', alloy).define('N', Items.NETHERITE_INGOT).define('V', Phase1Items.VIBRANIUM_INGOT).define('D', Items.DIAMOND_BLOCK)
						.unlockedBy("has_condenser", has(Phase3Items.ENERGY_CONDENSER)), "mark85_housing");
				// The core of Ultron holds enough for a whole suit; far from Sokovia, a star does for half of it.
				save(shaped(RecipeCategory.MISC, Phase3Items.ENERGY_CONDENSER, 4)
						.pattern("GVG").pattern("VUV").pattern("GVG").define('G', alloy).define('V', Phase1Items.VIBRANIUM_INGOT).define('U', UltronItems.ULTRON_CORE)
						.unlockedBy("has_ultron_core", has(UltronItems.ULTRON_CORE)), "energy_condenser");
				save(shaped(RecipeCategory.MISC, Phase3Items.ENERGY_CONDENSER, 2)
						.pattern("BVB").pattern("VSV").pattern("BVB").define('B', Items.BREEZE_ROD).define('V', Phase1Items.VIBRANIUM_INGOT).define('S', Items.NETHER_STAR)
						.unlockedBy("has_mark50", has(Phase1Items.piece(Phase3Suits.MARK_50, SuitPiece.CHEST))), "energy_condenser_from_star");

				save(shaped(RecipeCategory.MISC, com.mcumod.phases.dormammu.DormammuItems.SEAL)
						.pattern("GAG").pattern("ECE").pattern("GAG").define('G', Items.GOLD_INGOT).define('A', Items.AMETHYST_SHARD).define('E', Items.ENDER_PEARL).define('C', Items.CLOCK)
						.unlockedBy("has_clock", has(Items.CLOCK)), "sanctum_seal");

				// Mark 44: built to hold the Hulk. Blocks of iron, pistons and vibranium where it hurts.
				piece(Phase2Suits.HULKBUSTER, SuitPiece.HELMET, emitter, b -> b.pattern("B#B").pattern("MEM")
						.define('#', StarkItems.ADVANCED_CIRCUIT).define('B', Items.IRON_BLOCK).define('M', alloy).define('E', emitter));
				piece(Phase2Suits.HULKBUSTER, SuitPiece.CHEST, emitter, b -> b.pattern("BVB").pattern("HEH").pattern("B#B")
						.define('B', Items.IRON_BLOCK).define('V', Phase1Items.VIBRANIUM_INGOT).define('H', Items.PISTON).define('E', emitter).define('#', StarkItems.ADVANCED_CIRCUIT));
				piece(Phase2Suits.HULKBUSTER, SuitPiece.LEGS, emitter, b -> b.pattern("B#B").pattern("H H").pattern("B B")
						.define('B', Items.IRON_BLOCK).define('#', StarkItems.ADVANCED_CIRCUIT).define('H', Items.PISTON));
				piece(Phase2Suits.HULKBUSTER, SuitPiece.BOOTS, emitter, b -> b.pattern("# H").pattern("BEB")
						.define('#', StarkItems.ADVANCED_CIRCUIT).define('B', Items.IRON_BLOCK).define('H', Items.PISTON).define('E', emitter));
				save(shaped(RecipeCategory.COMBAT, Phase2Items.VERONICA_BEACON)
						.pattern("TET").pattern("#OR").pattern("TPT").define('#', StarkItems.ADVANCED_CIRCUIT).define('T', Phase1Items.TITANIUM_INGOT).define('E', emitter)
						.define('R', Items.REDSTONE_BLOCK).define('O', Items.ENDER_EYE).define('P', Phase1Items.PALLADIUM_INGOT)
						.unlockedBy("has_hulkbuster", has(Phase1Items.piece(Phase2Suits.HULKBUSTER, SuitPiece.CHEST))), "veronica_beacon");

				// S.H.I.E.L.D. equipment
				save(shaped(RecipeCategory.TOOLS, Phase2Items.SHIELD_BADGE)
						.pattern("LLL").pattern("LIL").pattern("LLL").define('L', Items.LEATHER).define('I', Items.IRON_BLOCK)
						.unlockedBy("has_leather", has(Items.LEATHER)), "shield_badge");
				save(shaped(RecipeCategory.COMBAT, Phase2Items.WIDOW_BITE)
						.pattern("CTC").pattern("#PR").pattern("CTC").define('#', StarkItems.CIRCUIT).define('C', Items.COPPER_INGOT).define('T', Phase1Items.TITANIUM_INGOT)
						.define('R', Items.REDSTONE).define('P', Phase1Items.PALLADIUM_INGOT)
						.unlockedBy("has_badge", has(Phase2Items.SHIELD_BADGE)), "widow_bite");
				save(shaped(RecipeCategory.COMBAT, Phase2Items.ICER)
						.pattern("T#T").pattern("LPI").pattern("L  ").define('#', StarkItems.CIRCUIT).define('T', Phase1Items.TITANIUM_INGOT).define('L', Items.LEATHER)
						.define('P', Items.PRISMARINE_CRYSTALS).define('I', Items.BLUE_ICE)
						.unlockedBy("has_badge", has(Phase2Items.SHIELD_BADGE)), "icer");
				save(shaped(RecipeCategory.TOOLS, Phase2Items.GRAPPLE_GUN)
						.pattern("HSS").pattern("TPS").pattern(" T ").define('H', Items.TRIPWIRE_HOOK).define('S', Items.STRING)
						.define('T', Phase1Items.TITANIUM_INGOT).define('P', Items.PISTON)
						.unlockedBy("has_badge", has(Phase2Items.SHIELD_BADGE)), "grapple_gun");

				save(shaped(RecipeCategory.TOOLS, StoryItems.FURY_PAGER)
						.pattern("I  ").pattern("I#I").pattern("ICI").define('I', Items.IRON_INGOT).define('#', StarkItems.CIRCUIT).define('C', Items.COMPASS)
						.unlockedBy("has_compass", has(Items.COMPASS)), "fury_pager");

				save(shaped(RecipeCategory.MISC, InvasionBlocks.PORTAL_DEVICE_ITEM)
						.pattern("MGM").pattern("T#T").pattern("MIM").define('M', InvasionItems.CHITAURI_METAL).define('G', Items.GLASS).define('T', StoryItems.TESSERACT_CELL)
						.define('#', StarkItems.STARK_CIRCUIT).define('I', Items.IRON_BLOCK)
						.unlockedBy("has_chitauri_metal", has(InvasionItems.CHITAURI_METAL)), "portal_device");

				// What the others wear: tailored from leather, or from diamond for the armour of Asgard.
				Item[] leather = {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS};
				SuitPiece[] pieces = {SuitPiece.HELMET, SuitPiece.CHEST, SuitPiece.LEGS, SuitPiece.BOOTS};
				Item blue = Items.DYE.pick(DyeColor.BLUE), red = Items.DYE.pick(DyeColor.RED), black = Items.DYE.pick(DyeColor.BLACK);
				for (int i = 0; i < 4; i++) {
					Item base = leather[i], strong = armour(pieces[i], true);
					piece(Costumes.CAPTAIN_AMERICA, pieces[i], Phase1Items.VIBRANIUM_SHIELD, b -> b.pattern(" T ").pattern("BPB").pattern("RWR")
							.define('T', Phase1Items.TITANIUM_INGOT).define('B', blue).define('P', base).define('R', red).define('W', Items.DYE.pick(DyeColor.WHITE)));
					piece(Costumes.ASGARDIAN, pieces[i], Phase1Items.MJOLNIR, b -> b.pattern("TAT").pattern("GPG").pattern(" R ")
							.define('T', Phase1Items.TITANIUM_INGOT).define('A', Items.AMETHYST_SHARD).define('G', Items.GOLD_INGOT).define('P', strong).define('R', red));
					// Cloth, rubber, titanium and a circuit: everything one needs is found on Earth.
					piece(Phase3Suits.SPACE_SUIT, pieces[i], Phase3Items.OXYGEN_TANK, b -> b.pattern("OTO").pattern("SPS").pattern(" # ")
							.define('O', Items.DYE.pick(DyeColor.ORANGE)).define('T', Phase1Items.TITANIUM_INGOT).define('S', Items.SLIME_BALL).define('P', base).define('#', StarkItems.CIRCUIT));
					piece(Phase3Suits.SPIDER_MAN, pieces[i], Phase3Items.WEB_SHOOTERS, b -> b.pattern("RSR").pattern("BPB").pattern("S#S")
							.define('R', red).define('S', Items.STRING).define('B', blue).define('P', base).define('#', StarkItems.ADVANCED_CIRCUIT));
					piece(Phase3Suits.ANT_MAN, pieces[i], Phase3Items.PYM_PARTICLES, b -> b.pattern("R#R").pattern("KPK").pattern("RYR")
							.define('R', red).define('#', StarkItems.ADVANCED_CIRCUIT).define('K', black).define('P', base).define('Y', Phase3Items.PYM_PARTICLES));
					piece(Phase3Suits.WASP, pieces[i], Phase3Items.PYM_PARTICLES, b -> b.pattern("G#G").pattern("BPB").pattern("GYG")
							.define('G', Items.GOLD_INGOT).define('#', StarkItems.ADVANCED_CIRCUIT).define('B', blue).define('P', base).define('Y', Phase3Items.PYM_PARTICLES));
					// No reactor in it: vibranium for the nanites, a circuit to wake them.
					piece(Phase3Suits.IRON_SPIDER, pieces[i], Phase3Items.WEB_SHOOTERS, b -> b.pattern("RMB").pattern("VPV").pattern("M#M")
							.define('R', red).define('B', blue).define('M', Phase1Items.GOLD_TITANIUM_INGOT).define('V', Phase1Items.VIBRANIUM_INGOT).define('P', strong).define('#', StarkItems.STARK_CIRCUIT));
					piece(Phase3Suits.BLACK_PANTHER, pieces[i], Phase1Items.VIBRANIUM_INGOT, b -> b.pattern("KVK").pattern("#PT").pattern("K K")
							.define('#', StarkItems.ADVANCED_CIRCUIT).define('V', Phase1Items.VIBRANIUM_INGOT).define('K', black).define('T', Phase1Items.TITANIUM_INGOT).define('P', strong));
					piece(Costumes.SCARLET_WITCH, pieces[i], Items.AMETHYST_SHARD, b -> b.pattern(" A ").pattern("RPR").pattern("KRK")
							.define('A', Items.AMETHYST_SHARD).define('R', red).define('K', black).define('P', base));
					if (i == 0) continue; // bare-headed
					piece(Costumes.COSMIC, pieces[i], Phase3Items.URU_INGOT, b -> b.pattern(" G ").pattern("BPB").pattern("KAK")
							.define('G', Items.GLOWSTONE_DUST).define('B', blue).define('K', black).define('A', Items.GOLD_INGOT).define('P', base));
					piece(Costumes.MYSTIC_ROBES, pieces[i], Phase2Items.SLING_RING, b -> b.pattern(" A ").pattern("BPB").pattern(" G ")
							.define('A', Items.AMETHYST_SHARD).define('B', blue).define('P', base).define('G', Items.GOLD_INGOT));
					piece(Costumes.SHIELD_SUIT, pieces[i], Phase2Items.SHIELD_BADGE, b -> b.pattern(" T ").pattern("KPK").pattern(" C ")
							.define('T', Phase1Items.TITANIUM_INGOT).define('K', black).define('P', base).define('C', Items.COPPER_INGOT));
				}

				save(shaped(RecipeCategory.TOOLS, Phase3Items.OXYGEN_TANK)
						.pattern(" C ").pattern("IGI").pattern(" I ").define('C', Items.COPPER_INGOT).define('I', Items.IRON_INGOT).define('G', Items.GLASS_BOTTLE)
						.unlockedBy("has_iron", has(Items.IRON_INGOT)), "oxygen_tank");
				save(shaped(RecipeCategory.DECORATIONS, com.mcumod.phases.cosmic.LightEngineBlock.ENGINE)
						.pattern("UCU").pattern("CEC").pattern("U#U").define('U', Phase3Items.URU_INGOT).define('C', com.mcumod.phases.story.item.StoryItems.TESSERACT_CELL)
						.define('#', StarkItems.STARK_CIRCUIT).define('E', com.mcumod.phases.phase3.knowhere.KnowhereItems.SHIP_ENGINE)
						.unlockedBy("has_ship_engine", has(com.mcumod.phases.phase3.knowhere.KnowhereItems.SHIP_ENGINE)), "light_engine");
				save(shaped(RecipeCategory.DECORATIONS, com.mcumod.phases.multiverse.MultiverseModule.BREACHER)
						.pattern("CEC").pattern("TNT").pattern("P#P").define('C', Items.COPPER_INGOT).define('E', Items.ENDER_EYE).define('N', Items.NETHER_STAR)
						.define('T', com.mcumod.phases.story.item.StoryItems.TESSERACT_CELL).define('P', Phase1Items.VIBRANIUM_INGOT).define('#', StarkItems.STARK_CIRCUIT)
						.unlockedBy("has_cell", has(com.mcumod.phases.story.item.StoryItems.TESSERACT_CELL)), "universe_breacher");
				save(shaped(RecipeCategory.DECORATIONS, SpaceBlocks.COMPRESSOR)
						.pattern("IPI").pattern("CBC").pattern("I#I").define('I', Items.IRON_INGOT).define('P', Items.PISTON).define('C', Items.COPPER_INGOT)
						.define('B', Phase3Items.OXYGEN_TANK).define('#', StarkItems.CIRCUIT)
						.unlockedBy("has_tank", has(Phase3Items.OXYGEN_TANK)), "oxygen_compressor");
				piece(Phase3Suits.SPACE_MASK, SuitPiece.HELMET, Phase3Items.OXYGEN_TANK, b -> b.pattern("LTL").pattern("G#G").pattern(" C ")
						.define('L', Items.LEATHER).define('T', Phase1Items.TITANIUM_INGOT).define('G', Items.GLASS_PANE).define('#', StarkItems.CIRCUIT).define('C', Items.COPPER_INGOT));

				piece(Phase3Suits.SMART_GLASSES, SuitPiece.HELMET, Phase1Items.PALLADIUM_INGOT, b -> b.pattern("T T").pattern("G#G").pattern(" P ")
						.define('T', Phase1Items.TITANIUM_INGOT).define('G', Items.GLASS_PANE).define('#', StarkItems.CIRCUIT).define('P', Phase1Items.PALLADIUM_INGOT));
				save(shaped(RecipeCategory.COMBAT, Phase3Items.REACTOR_STORE)
						.pattern("T#T").pattern("PLP").pattern("TPT").define('#', StarkItems.ADVANCED_CIRCUIT).define('T', Phase1Items.TITANIUM_INGOT).define('P', Phase1Items.PALLADIUM_INGOT).define('L', Items.LAPIS_BLOCK)
						.unlockedBy("has_arc_reactor", has(Phase1Items.ARC_REACTOR)), "reactor_store");
				save(shaped(RecipeCategory.COMBAT, Phase3Items.REACTOR_COIL)
						.pattern("C#C").pattern("GPG").pattern("CCC").define('#', StarkItems.ADVANCED_CIRCUIT).define('C', Items.COPPER_INGOT).define('G', Phase1Items.GOLD_TITANIUM_INGOT).define('P', Phase1Items.PALLADIUM_INGOT)
						.unlockedBy("has_arc_reactor", has(Phase1Items.ARC_REACTOR)), "reactor_coil");
				save(shaped(RecipeCategory.COMBAT, Phase3Items.REACTOR_TRICKLE)
						.pattern("TVT").pattern("#PR").pattern("TVT").define('#', StarkItems.ADVANCED_CIRCUIT).define('T', Phase1Items.TITANIUM_INGOT).define('V', Phase1Items.VIBRANIUM_INGOT).define('R', Items.REDSTONE_BLOCK).define('P', Phase1Items.PALLADIUM_INGOT)
						.unlockedBy("has_arc_reactor", has(Phase1Items.ARC_REACTOR)), "reactor_trickle");

				// Crushed in water with a little of the metal it grew on.
				shapeless(RecipeCategory.BREWING, Phase3Items.HEART_SHAPED_ELIXIR)
						.requires(Phase3Blocks.HEART_SHAPED_HERB_ITEM).requires(Items.GLASS_BOTTLE).requires(Phase1Items.RAW_VIBRANIUM)
						.unlockedBy("has_herb", has(Phase3Blocks.HEART_SHAPED_HERB_ITEM)).save(output, key("heart_shaped_elixir"));

				save(shaped(RecipeCategory.DECORATIONS, McuVillagers.MYSTIC_MASTER.item())
						.pattern("ABA").pattern("DDD").pattern(" D ").define('A', Items.AMETHYST_SHARD).define('B', Items.BOOK).define('D', Items.DARK_OAK_PLANKS)
						.unlockedBy("has_amethyst", has(Items.AMETHYST_SHARD)), "mystic_lectern");
				save(shaped(RecipeCategory.DECORATIONS, McuVillagers.STARK_ENGINEER.item())
						.pattern("TGT").pattern("I#I").pattern("I I").define('T', Phase1Items.TITANIUM_INGOT).define('G', Items.GLASS_PANE)
						.define('I', Items.IRON_INGOT).define('#', StarkItems.CIRCUIT)
						.unlockedBy("has_titanium", has(Phase1Items.TITANIUM_INGOT)), "stark_workbench");
				save(shaped(RecipeCategory.DECORATIONS, McuVillagers.WAKANDAN_TRADER.item())
						.pattern("AGA").pattern("BBB").pattern("BBB").define('A', Items.AMETHYST_SHARD).define('G', Items.GOLD_INGOT).define('B', Items.BLACKSTONE)
						.unlockedBy("has_blackstone", has(Items.BLACKSTONE)), "wakandan_stall");
				save(shaped(RecipeCategory.COMBAT, WakandaItems.SPEAR)
						.pattern(" V ").pattern("AVA").pattern(" B ").define('V', Phase1Items.VIBRANIUM_INGOT).define('A', Items.AMETHYST_SHARD).define('B', Items.BREEZE_ROD)
						.unlockedBy("has_vibranium", has(Phase1Items.VIBRANIUM_INGOT)), "wakandan_spear");
				save(shaped(RecipeCategory.DECORATIONS, WakandaBlocks.BENCH)
						.pattern("AGA").pattern("VVV").pattern("N#N").define('A', Items.AMETHYST_SHARD).define('G', Items.GLASS_PANE).define('V', Phase1Items.VIBRANIUM_INGOT)
						.define('N', Items.NETHERITE_SCRAP).define('#', StarkItems.ADVANCED_CIRCUIT)
						.unlockedBy("has_vibranium", has(Phase1Items.VIBRANIUM_INGOT)), "shuri_bench");
				save(shaped(RecipeCategory.BREWING, Phase3Items.SPIDER_JAR)
						.pattern("PEP").pattern("GFG").pattern("PBP").define('P', Phase1Items.RAW_PALLADIUM).define('E', Items.SPIDER_EYE)
						.define('G', Items.GLOWSTONE_DUST).define('F', Items.FERMENTED_SPIDER_EYE).define('B', Items.GLASS_BOTTLE)
						.unlockedBy("has_spider_eye", has(Items.SPIDER_EYE)), "spider_jar");
				// Two vials at a time: red to grow, blue to shrink.
				save(shaped(RecipeCategory.BREWING, Phase3Items.PYM_PARTICLES, 2)
						.pattern("RQR").pattern("BPB").pattern("LGL").define('R', Items.REDSTONE).define('Q', Items.QUARTZ).define('B', Items.GLASS_BOTTLE)
						.define('P', Phase1Items.RAW_PALLADIUM).define('L', Items.LAPIS_LAZULI).define('G', Items.GLOWSTONE_DUST)
						.unlockedBy("has_palladium", has(Phase1Items.RAW_PALLADIUM)), "pym_particles");
				save(shaped(RecipeCategory.TOOLS, Phase3Items.WEB_SHOOTERS)
						.pattern("SCS").pattern("I#I").pattern("SCS").define('S', Items.STRING).define('C', Items.COPPER_INGOT)
						.define('I', Items.IRON_INGOT).define('#', StarkItems.CIRCUIT)
						.unlockedBy("has_string", has(Items.STRING)), "web_shooters");

				// Relics are found. Only the sling ring, a tool made in Kamar-Taj, can be made again.
				save(shaped(RecipeCategory.TOOLS, Phase2Items.SLING_RING)
						.pattern("GAG").pattern("PEP").define('G', Items.GOLD_INGOT).define('A', Items.AMETHYST_SHARD)
						.define('P', Items.COPPER_INGOT).define('E', Items.ENDER_EYE)
						.unlockedBy("has_ender_eye", has(Items.ENDER_EYE)), "sling_ring");

				save(shaped(RecipeCategory.DECORATIONS, Phase2Items.CRADLE_ITEM)
						.pattern("GGG").pattern("QVQ").pattern("I#I").define('G', Items.GLASS).define('Q', Items.QUARTZ_BLOCK).define('V', Phase1Items.VIBRANIUM_INGOT)
						.define('I', Items.IRON_BLOCK).define('#', StarkItems.ADVANCED_CIRCUIT)
						.unlockedBy("has_vibranium", has(Phase1Items.VIBRANIUM_INGOT)), "regeneration_cradle");
				save(shaped(RecipeCategory.MISC, Phase2Items.VIBRANIUM_BODY)
						.pattern(" V ").pattern("VDV").pattern("V V").define('V', Phase1Items.VIBRANIUM_INGOT).define('D', Items.DIAMOND_BLOCK)
						.unlockedBy("has_cradle", has(Phase2Items.CRADLE_ITEM)), "vibranium_body");
				save(shaped(RecipeCategory.MISC, Phase2Items.ULTRON_BODY)
						.pattern("ETE").pattern("TVT").pattern("T#T").define('E', Phase1Items.REPULSOR_EMITTER).define('T', Phase1Items.TITANIUM_INGOT)
						.define('V', Phase1Items.VIBRANIUM_INGOT).define('#', StarkItems.STARK_CIRCUIT)
						.unlockedBy("has_cradle", has(Phase2Items.CRADLE_ITEM)), "ultron_body");
				save(shaped(RecipeCategory.MISC, Phase2Items.NEURAL_LINK)
						.pattern("T#T").pattern("E E").define('T', Phase1Items.TITANIUM_INGOT).define('#', StarkItems.STARK_CIRCUIT).define('E', Items.ENDER_PEARL)
						.unlockedBy("has_cradle", has(Phase2Items.CRADLE_ITEM)), "neural_link");

				// Infinity Stones can be sealed, never made.
				save(shaped(RecipeCategory.MISC, Phase2Items.CONTAINMENT_ORB)
						.pattern("TOT").pattern("OVO").pattern("TOT").define('T', Phase1Items.TITANIUM_INGOT)
						.define('O', Items.OBSIDIAN).define('V', Phase1Items.VIBRANIUM_INGOT)
						.unlockedBy("has_vibranium", has(Phase1Items.VIBRANIUM_INGOT)), "containment_orb");
				shapeless(RecipeCategory.COMBAT, Phase2Items.POWER_ORB).requires(Phase2Items.CONTAINMENT_ORB).requires(Phase2Items.POWER_STONE)
						.unlockedBy("has_stone", has(Phase2Items.POWER_STONE)).save(output, key("power_orb"));
				shapeless(RecipeCategory.COMBAT, Phase2Items.AETHER_VESSEL).requires(Phase2Items.CONTAINMENT_ORB).requires(Phase2Items.REALITY_STONE)
						.unlockedBy("has_stone", has(Phase2Items.REALITY_STONE)).save(output, key("aether_vessel"));
				shapeless(RecipeCategory.MISC, Phase2Items.POWER_STONE).requires(Phase2Items.POWER_ORB)
						.unlockedBy("has_orb", has(Phase2Items.POWER_ORB)).save(output, key("power_stone"));
				shapeless(RecipeCategory.MISC, Phase2Items.REALITY_STONE).requires(Phase2Items.AETHER_VESSEL)
						.unlockedBy("has_vessel", has(Phase2Items.AETHER_VESSEL)).save(output, key("reality_stone"));
				shapeless(RecipeCategory.COMBAT, Phase2Items.SPACE_VESSEL).requires(Phase2Items.CONTAINMENT_ORB).requires(Phase2Items.SPACE_STONE)
						.unlockedBy("has_stone", has(Phase2Items.SPACE_STONE)).save(output, key("space_vessel"));
				shapeless(RecipeCategory.COMBAT, Phase2Items.SOUL_VESSEL).requires(Phase2Items.CONTAINMENT_ORB).requires(Phase2Items.SOUL_STONE)
						.unlockedBy("has_stone", has(Phase2Items.SOUL_STONE)).save(output, key("soul_vessel"));
				shapeless(RecipeCategory.MISC, Phase2Items.SOUL_STONE).requires(Phase2Items.SOUL_VESSEL)
						.unlockedBy("has_vessel", has(Phase2Items.SOUL_VESSEL)).save(output, key("soul_stone"));
				shapeless(RecipeCategory.MISC, Phase2Items.SPACE_STONE).requires(Phase2Items.SPACE_VESSEL)
						.unlockedBy("has_vessel", has(Phase2Items.SPACE_VESSEL)).save(output, key("space_stone"));
			}

			/** Mark II and III: sheet metal {@code m}, accent {@code x}, a circuit, and emitters in chest and boots. */
			/** Four ordinary arrows, and what goes on their heads. */
			private void arrows(Item made, Item head, String name) {
				save(shaped(RecipeCategory.COMBAT, made, 4).pattern(" A ").pattern("AHA").pattern(" A ").define('A', Items.ARROW).define('H', head)
						.unlockedBy("has_bow", has(com.mcumod.phases.hawkeye.HawkeyeItems.BOW)), name);
			}

			private void stark(SuitDefinition suit, Item m, Item x) {
				Item emitter = Phase1Items.REPULSOR_EMITTER;
				piece(suit, SuitPiece.HELMET, m, b -> b.pattern("M#M").pattern("MLM").define('M', m).define('#', StarkItems.CIRCUIT).define('L', Items.GLASS_PANE));
				piece(suit, SuitPiece.CHEST, m, b -> b.pattern("M M").pattern("MPM").pattern("#MX").define('#', StarkItems.CIRCUIT).define('M', m).define('X', x).define('P', emitter));
				piece(suit, SuitPiece.LEGS, m, b -> b.pattern("MMM").pattern("# X").pattern("M M").define('#', StarkItems.CIRCUIT).define('M', m).define('X', x));
				piece(suit, SuitPiece.BOOTS, m, b -> b.pattern("MPM").pattern("# X").define('#', StarkItems.CIRCUIT).define('M', m).define('X', x).define('P', emitter));
			}

			/** The ordinary armour a suit is built around. */
			private static Item armour(SuitPiece piece, boolean diamond) {
				return switch (piece) {
					case HELMET -> diamond ? Items.DIAMOND_HELMET : Items.IRON_HELMET;
					case CHEST -> diamond ? Items.DIAMOND_CHESTPLATE : Items.IRON_CHESTPLATE;
					case LEGS -> diamond ? Items.DIAMOND_LEGGINGS : Items.IRON_LEGGINGS;
					case BOOTS -> diamond ? Items.DIAMOND_BOOTS : Items.IRON_BOOTS;
				};
			}

			private void piece(SuitDefinition suit, SuitPiece piece, Item unlock, UnaryOperator<ShapedRecipeBuilder> shape) {
				Item result = Phase1Items.piece(suit, piece);
				save(shape.apply(shaped(RecipeCategory.COMBAT, result)).unlockedBy("has_material", has(unlock)),
						BuiltInRegistries.ITEM.getKey(result).getPath());
			}

			private void smelt(Item ingot, float xp, ItemLike... sources) {
				String group = BuiltInRegistries.ITEM.getKey(ingot).getPath();
				oreSmelting(List.of(sources), RecipeCategory.MISC, CookingBookCategory.MISC, ingot, xp, 200, group);
				oreBlasting(List.of(sources), RecipeCategory.MISC, CookingBookCategory.MISC, ingot, xp, 100, group);
			}

			private static ResourceKey<Recipe<?>> key(String name) {
				return ResourceKey.create(Registries.RECIPE, McuMod.id(name));
			}

			private void save(ShapedRecipeBuilder builder, String name) {
				builder.save(output, key(name));
			}
		};
	}
}
