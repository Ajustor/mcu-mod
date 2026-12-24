package com.mcumod.village;

import com.google.common.collect.ImmutableSet;
import com.mcumod.McuMod;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase2.item.PathItem;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.List;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.world.poi.PoiHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Villagers of the mod. Each works at a block of its own; clothes, blocks and trades are written by
 * tools/gen_villagers.py.
 */
public final class McuVillagers {

	/** Read once, it opens the mystic path: the way to learn magic without finding a sling ring first. */
	public static final Item MYSTIC_TOME = Phase1Items.register("mystic_tome",
			p -> new PathItem(p, MysticAbilities.PATH), new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

	public static final Job MYSTIC_MASTER = job("mystic_master", "mystic_lectern", MapColor.COLOR_RED, SoundType.WOOD, SoundEvents.BOOK_PAGE_TURN);
	public static final Job STARK_ENGINEER = job("stark_engineer", "stark_workbench", MapColor.METAL, SoundType.METAL, SoundEvents.SMITHING_TABLE_USE);
	public static final Job WAKANDAN_TRADER = job("wakandan_trader", "wakandan_stall", MapColor.COLOR_PURPLE, SoundType.WOOD, SoundEvents.AMETHYST_BLOCK_CHIME);

	private McuVillagers() {
	}

	public record Job(ResourceKey<VillagerProfession> key, Block block, BlockItem item) {
	}

	public static List<Job> all() {
		return List.of(MYSTIC_MASTER, STARK_ENGINEER, WAKANDAN_TRADER);
	}

	private static Job job(String name, String workplace, MapColor colour, SoundType sound, SoundEvent work) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, McuMod.id(workplace));
		Block block = Registry.register(BuiltInRegistries.BLOCK, blockKey, new JobBlock(BlockBehaviour.Properties.of()
				.setId(blockKey).mapColor(colour).strength(2.5f).sound(sound).noOcclusion().lightLevel(s -> 6)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, McuMod.id(workplace));
		BlockItem item = Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));

		var place = PoiHelper.register(McuMod.id(name), 1, 1, block);
		Int2ObjectMap<ResourceKey<TradeSet>> trades = new Int2ObjectOpenHashMap<>();
		for (int level = 1; level <= 5; level++) trades.put(level, ResourceKey.create(Registries.TRADE_SET, McuMod.id(name + "/level_" + level)));
		ResourceKey<VillagerProfession> key = ResourceKey.create(Registries.VILLAGER_PROFESSION, McuMod.id(name));
		Registry.register(BuiltInRegistries.VILLAGER_PROFESSION, key, new VillagerProfession(Component.translatable("entity.mcu.villager." + name),
				poi -> poi.value() == place, poi -> poi.value() == place, ImmutableSet.of(), ImmutableSet.of(), work, trades));
		return new Job(key, block, item);
	}

	/** Someone who already works there, and keeps the job even away from the block. */
	public static void settle(WorldGenLevel level, BlockPos pos, Job job) {
		Villager villager = EntityTypes.VILLAGER.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (villager == null) return;
		villager.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
		villager.setVillagerData(villager.getVillagerData().withProfession(level.registryAccess(), job.key()));
		villager.setVillagerXp(1);
		level.addFreshEntityWithPassengers(villager);
	}

	public static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(out ->
				all().forEach(job -> out.accept(new ItemStack(job.item()), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS)));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out ->
				out.accept(new ItemStack(MYSTIC_TOME), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
	}
}
