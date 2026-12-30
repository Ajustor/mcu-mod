package com.mcumod.phases.phase3.block;

import com.mcumod.McuMod;
import com.mcumod.phases.phase1.world.VibraniumMeteoriteFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Phase 3 blocks. */
public final class Phase3Blocks {

	private static final ResourceKey<Block> HERB_KEY = ResourceKey.create(Registries.BLOCK, McuMod.id("heart_shaped_herb"));

	/** Changed by the metal: only grows around vibranium meteorites. */
	public static final Block HEART_SHAPED_HERB = Registry.register(BuiltInRegistries.BLOCK, HERB_KEY,
			new FlowerBlock(MobEffects.NIGHT_VISION, 8f, BlockBehaviour.Properties.of().setId(HERB_KEY).mapColor(MapColor.COLOR_PURPLE)
					.noCollision().instabreak().sound(SoundType.GRASS).offsetType(BlockBehaviour.OffsetType.XZ)
					.pushReaction(PushReaction.POPPED).lightLevel(s -> 7)));

	public static final BlockItem HEART_SHAPED_HERB_ITEM = herbItem();

	private Phase3Blocks() {
	}

	private static BlockItem herbItem() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, McuMod.id("heart_shaped_herb"));
		return Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(HEART_SHAPED_HERB,
				new Item.Properties().rarity(Rarity.RARE).setId(key).useBlockDescriptionPrefix()));
	}

	public static void bootstrap() {
		VibraniumMeteoriteFeature.around((sketch, spots) -> {
			int wanted = sketch.grain.between(2, 4, 77);
			for (BlockPos spot : spots.subList(0, Math.min(wanted, spots.size()))) sketch.rest(spot.getX(), 0, spot.getZ(), HEART_SHAPED_HERB);
		});
	}
}
