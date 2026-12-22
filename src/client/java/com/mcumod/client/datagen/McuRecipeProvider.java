package com.mcumod.client.datagen;

import com.mcumod.McuMod;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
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
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ItemLike;

/**
 * Phase 1 progression, in film order. Mjolnir and the Tesseract are found, never crafted.
 * <pre>
 *   palladium ──► arc reactor, repulsor emitter ──► prototype rig ──► consumed by Mark II and Mark III
 *   iron blocks + flint and steel + gunpowder ──► Mark I (a cave, a box of scraps)
 *   titanium ──► Mark II;  gold + titanium ──► alloy ──► Mark III
 *   vibranium ──► shield;  serum ──► gamma serum
 * </pre>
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

				smelt(Phase1Items.PALLADIUM_INGOT, 1f, Phase1Items.RAW_PALLADIUM, Phase1Blocks.PALLADIUM_ORE, Phase1Blocks.DEEPSLATE_PALLADIUM_ORE);
				smelt(Phase1Items.TITANIUM_INGOT, 0.8f, Phase1Items.RAW_TITANIUM, Phase1Blocks.TITANIUM_ORE, Phase1Blocks.DEEPSLATE_TITANIUM_ORE);
				oreBlasting(List.of(Phase1Items.RAW_VIBRANIUM, Phase1Blocks.VIBRANIUM_ORE), RecipeCategory.MISC, CookingBookCategory.MISC,
						Phase1Items.VIBRANIUM_INGOT, 2f, 400, "vibranium_ingot"); // an ordinary furnace is not hot enough
				shapeless(RecipeCategory.MISC, Phase1Items.GOLD_TITANIUM_INGOT, 2)
						.requires(Items.GOLD_INGOT, 2).requires(Phase1Items.TITANIUM_INGOT, 2)
						.unlockedBy("has_titanium", has(Phase1Items.TITANIUM_INGOT)).save(output, key("gold_titanium_ingot"));

				save(shaped(RecipeCategory.COMBAT, Phase1Items.ARC_REACTOR)
						.pattern("CLC").pattern("PRP").pattern("CLC")
						.define('C', Items.COPPER_INGOT).define('L', Items.GLASS_PANE)
						.define('R', Items.REDSTONE_BLOCK).define('P', Phase1Items.PALLADIUM_INGOT)
						.unlockedBy("has_palladium", has(Phase1Items.PALLADIUM_INGOT)), "arc_reactor");
				save(shaped(RecipeCategory.MISC, Phase1Items.REPULSOR_EMITTER, 2)
						.pattern("CLC").pattern("RPR").pattern("CQC")
						.define('C', Items.COPPER_INGOT).define('L', Items.GLASS_PANE).define('R', Items.REDSTONE)
						.define('P', Phase1Items.PALLADIUM_INGOT).define('Q', Items.QUARTZ)
						.unlockedBy("has_palladium", has(Phase1Items.PALLADIUM_INGOT)), "repulsor_emitter");
				save(shaped(RecipeCategory.DECORATIONS, Phase1Blocks.ARMOR_GANTRY)
						.pattern("TIT").pattern("IRI").pattern("BBB")
						.define('T', Items.PISTON).define('I', Items.IRON_INGOT)
						.define('R', Items.REDSTONE_BLOCK).define('B', Items.IRON_BLOCK)
						.unlockedBy("has_arc_reactor", has(Phase1Items.ARC_REACTOR)), "armor_gantry");

				// Prototype rig: leather straps, copper wiring, bare emitters
				save(shaped(RecipeCategory.COMBAT, protoChest)
						.pattern("L L").pattern("ECE").pattern("I I")
						.define('L', Items.LEATHER).define('E', Phase1Items.REPULSOR_EMITTER)
						.define('C', Items.COPPER_INGOT).define('I', Items.IRON_INGOT)
						.unlockedBy("has_emitter", has(Phase1Items.REPULSOR_EMITTER)), "prototype_rig_chestplate");
				save(shaped(RecipeCategory.COMBAT, protoBoots)
						.pattern("C C").pattern("I I").pattern("E E")
						.define('C', Items.COPPER_INGOT).define('I', Items.IRON_INGOT).define('E', Phase1Items.REPULSOR_EMITTER)
						.unlockedBy("has_emitter", has(Phase1Items.REPULSOR_EMITTER)), "prototype_rig_boots");

				// Mark I: scrap iron, a flamethrower and gunpowder rockets
				Item iron = Items.IRON_INGOT;
				piece(Phase1Suits.MARK_I, SuitPiece.HELMET, iron, b -> b.pattern("BMB").pattern("M M").define('B', Items.IRON_BLOCK).define('M', iron));
				piece(Phase1Suits.MARK_I, SuitPiece.CHEST, iron, b -> b.pattern("B B").pattern("MFM").pattern("BMB")
						.define('B', Items.IRON_BLOCK).define('M', iron).define('F', Items.FLINT_AND_STEEL));
				piece(Phase1Suits.MARK_I, SuitPiece.LEGS, iron, b -> b.pattern("BMB").pattern("M M").pattern("M M").define('B', Items.IRON_BLOCK).define('M', iron));
				piece(Phase1Suits.MARK_I, SuitPiece.BOOTS, iron, b -> b.pattern("M M").pattern("BGB")
						.define('B', Items.IRON_BLOCK).define('M', iron).define('G', Items.GUNPOWDER));

				stark(Phase1Suits.MARK_II, Phase1Items.TITANIUM_INGOT, Items.REDSTONE, protoChest, protoBoots);
				stark(Phase1Suits.MARK_III, Phase1Items.GOLD_TITANIUM_INGOT, Items.DYE.pick(DyeColor.RED), protoChest, protoBoots);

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
				piece(Phase2Suits.MARK_42, SuitPiece.HELMET, emitter, b -> b.pattern("MMM").pattern("MEM").pattern(" C ")
						.define('M', alloy).define('E', emitter).define('C', Items.COMPARATOR));
				piece(Phase2Suits.MARK_42, SuitPiece.CHEST, emitter, b -> b.pattern("MCM").pattern("EDE").pattern("MMM")
						.define('M', alloy).define('E', emitter).define('C', Items.COMPARATOR).define('D', Items.DIAMOND));
				piece(Phase2Suits.MARK_42, SuitPiece.LEGS, emitter, b -> b.pattern("MCM").pattern("E E").pattern("M M")
						.define('M', alloy).define('E', emitter).define('C', Items.COMPARATOR));
				piece(Phase2Suits.MARK_42, SuitPiece.BOOTS, emitter, b -> b.pattern("MCM").pattern("E E")
						.define('M', alloy).define('E', emitter).define('C', Items.COMPARATOR));
				// Mark 43: the Mark 42 rebuilt sturdier, with a mind of its own.
				for (SuitPiece piece : SuitPiece.values()) {
					Item before = Phase1Items.piece(Phase2Suits.MARK_42, piece);
					piece(Phase2Suits.MARK_43, piece, before, b -> b.pattern("RMR").pattern("DPD").pattern("RMR")
							.define('R', Items.DYE.pick(DyeColor.RED)).define('M', alloy).define('D', Items.DIAMOND).define('P', before));
				}

				// S.H.I.E.L.D. equipment
				save(shaped(RecipeCategory.TOOLS, Phase2Items.SHIELD_BADGE)
						.pattern("LLL").pattern("LIL").pattern("LLL").define('L', Items.LEATHER).define('I', Items.IRON_BLOCK)
						.unlockedBy("has_leather", has(Items.LEATHER)), "shield_badge");
				save(shaped(RecipeCategory.COMBAT, Phase2Items.WIDOW_BITE)
						.pattern("CTC").pattern("RPR").pattern("CTC").define('C', Items.COPPER_INGOT).define('T', Phase1Items.TITANIUM_INGOT)
						.define('R', Items.REDSTONE).define('P', Phase1Items.PALLADIUM_INGOT)
						.unlockedBy("has_badge", has(Phase2Items.SHIELD_BADGE)), "widow_bite");
				save(shaped(RecipeCategory.TOOLS, Phase2Items.GRAPPLE_GUN)
						.pattern("HSS").pattern("TPS").pattern(" T ").define('H', Items.TRIPWIRE_HOOK).define('S', Items.STRING)
						.define('T', Phase1Items.TITANIUM_INGOT).define('P', Items.PISTON)
						.unlockedBy("has_badge", has(Phase2Items.SHIELD_BADGE)), "grapple_gun");

				// Relics are found. Only the sling ring, a tool made in Kamar-Taj, can be made again.
				save(shaped(RecipeCategory.TOOLS, Phase2Items.SLING_RING)
						.pattern("GAG").pattern("PEP").define('G', Items.GOLD_INGOT).define('A', Items.AMETHYST_SHARD)
						.define('P', Items.COPPER_INGOT).define('E', Items.ENDER_EYE)
						.unlockedBy("has_ender_eye", has(Items.ENDER_EYE)), "sling_ring");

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
			}

			/** Mark II onwards: sheet metal {@code m}, accent {@code x}, and the prototype pieces built into chest and boots. */
			private void stark(SuitDefinition suit, Item m, Item x, Item protoChest, Item protoBoots) {
				piece(suit, SuitPiece.HELMET, m, b -> b.pattern("MXM").pattern("MLM").define('M', m).define('X', x).define('L', Items.GLASS_PANE));
				piece(suit, SuitPiece.CHEST, protoChest, b -> b.pattern("M M").pattern("MPM").pattern("XMX").define('M', m).define('X', x).define('P', protoChest));
				piece(suit, SuitPiece.LEGS, m, b -> b.pattern("MMM").pattern("X X").pattern("M M").define('M', m).define('X', x));
				piece(suit, SuitPiece.BOOTS, protoBoots, b -> b.pattern("MPM").pattern("X X").define('M', m).define('X', x).define('P', protoBoots));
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
