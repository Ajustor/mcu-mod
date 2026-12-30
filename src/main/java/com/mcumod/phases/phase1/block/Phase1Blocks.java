package com.mcumod.phases.phase1.block;

import com.mcumod.McuMod;
import com.mcumod.core.world.VeinBlock;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import java.util.List;
import java.util.function.Function;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class Phase1Blocks {

	private Phase1Blocks() {
	}

	public static final ResourceKey<Block> ARMOR_GANTRY_KEY = ResourceKey.create(Registries.BLOCK, McuMod.id("armor_gantry"));

	public static final ArmorGantryBlock ARMOR_GANTRY = Registry.register(BuiltInRegistries.BLOCK, ARMOR_GANTRY_KEY,
			new ArmorGantryBlock(BlockBehaviour.Properties.of()
					.setId(ARMOR_GANTRY_KEY)
					.mapColor(MapColor.METAL)
					.strength(5.0f, 6.0f)
					.requiresCorrectToolForDrops()
					.sound(SoundType.NETHERITE_BLOCK)
					.noOcclusion()
					.lightLevel(s -> 4)));

	public static final BlockItem ARMOR_GANTRY_ITEM = registerBlockItem(ARMOR_GANTRY, com.mcumod.core.item.ItemHints.hint(new Item.Properties(), "armor_gantry"));

	public static final BlockEntityType<ArmorGantryBlockEntity> ARMOR_GANTRY_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, McuMod.id("armor_gantry"),
			FabricBlockEntityTypeBuilder.create(ArmorGantryBlockEntity::new, ARMOR_GANTRY).build());

	// --- Ores -------------------------------------------------------------------------------------------------------
	public static final Block PALLADIUM_ORE = ore("palladium_ore", 3f, SoundType.STONE);
	public static final Block DEEPSLATE_PALLADIUM_ORE = ore("deepslate_palladium_ore", 4.5f, SoundType.DEEPSLATE);
	public static final Block TITANIUM_ORE = ore("titanium_ore", 3f, SoundType.STONE);
	public static final Block DEEPSLATE_TITANIUM_ORE = ore("deepslate_titanium_ore", 4.5f, SoundType.DEEPSLATE);
	/** Fell from space: only under Wakanda-like lands (savannas, jungles) and inside meteorites. */
	public static final Block VIBRANIUM_ORE = ore("vibranium_ore", 25f, SoundType.DEEPSLATE);
	/** Forged in the heart of a star: a few splinters fell to Earth and sank as deep as they could. */
	public static final Block URU_ORE = ore("uru_ore", 30f, SoundType.DEEPSLATE);

	public static final Block MJOLNIR_ROCK = block("mjolnir_rock", MjolnirRockBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.STONE).strength(-1f, 3600000f).noLootTable().noOcclusion().randomTicks().lightLevel(s -> 5).sound(SoundType.STONE));
	public static final Block TESSERACT = block("tesseract", TesseractBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.DIAMOND).strength(3f, 1200f).noOcclusion().randomTicks().lightLevel(s -> 15).sound(SoundType.AMETHYST));
	public static final BlockItem TESSERACT_ITEM = registerBlockItem(TESSERACT,
			com.mcumod.core.item.ItemHints.hint(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC), "tesseract"));

	/** The wall that hides it. */
	public static final WorldTreeBlock WORLD_TREE = (WorldTreeBlock) block("world_tree", WorldTreeBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.DEEPSLATE).strength(3f, 6f).noLootTable().noOcclusion().lightLevel(state -> 9).sound(SoundType.DEEPSLATE_TILES));

	public static final BlockEntityType<WorldTreeBlockEntity> WORLD_TREE_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, McuMod.id("world_tree"),
			FabricBlockEntityTypeBuilder.create(WorldTreeBlockEntity::new, WORLD_TREE).build());

	/** What runs in the stone that came with the vibranium: a light that breathes, and no metal. */
	public static final VeinBlock VIOLET_VEIN = (VeinBlock) block("violet_vein", p -> new VeinBlock(p, new DustParticleOptions(0x9D5CFF, 0.7f), new VeinBlock.Voice(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.3f, 0.5f, 0.75f, 90)),
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(4f, 6f).noLootTable().lightLevel(state -> 10).sound(SoundType.AMETHYST));

	/** Blocks dug with a pickaxe, for tags and loot. */
	public static List<Block> ores() {
		return List.of(PALLADIUM_ORE, DEEPSLATE_PALLADIUM_ORE, TITANIUM_ORE, DEEPSLATE_TITANIUM_ORE, VIBRANIUM_ORE, URU_ORE);
	}

	private static Block ore(String name, float hardness, SoundType sound) {
		Block block = block(name, Block::new, BlockBehaviour.Properties.of()
				.mapColor(MapColor.STONE).strength(hardness, Math.max(3f, hardness)).requiresCorrectToolForDrops().sound(sound));
		registerBlockItem(block);
		return block;
	}

	public static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, McuMod.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	private static BlockItem registerBlockItem(Block block) {
		return registerBlockItem(block, new Item.Properties());
	}

	private static BlockItem registerBlockItem(Block block, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BuiltInRegistries.BLOCK.getKey(block));
		return Registry.register(BuiltInRegistries.ITEM, key,
				new BlockItem(block, properties.setId(key).useBlockDescriptionPrefix()));
	}

	public static void bootstrap() {
	}
}
