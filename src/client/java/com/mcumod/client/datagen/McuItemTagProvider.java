package com.mcumod.client.datagen;

import com.mcumod.core.assist.Assistants;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricTagsProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Repair ingredients per suit ({@code mcu:repairs_<suit>_armor}) — referenced by each ArmorMaterial. */
public class McuItemTagProvider extends FabricTagsProvider.ItemTagsProvider {

	public McuItemTagProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries);
	}

	@Override
	protected void addTags(HolderLookup.Provider registries) {
		builder(Phase1Items.repairTag("prototype_rig")).add(key(Items.IRON_INGOT));
		builder(Phase1Items.repairTag("mark1")).add(key(Items.IRON_INGOT));
		builder(Phase1Items.repairTag("mark2")).add(key(Phase1Items.TITANIUM_INGOT));
		builder(Phase1Items.repairTag("mark3")).add(key(Phase1Items.GOLD_TITANIUM_INGOT));
		for (String suit : List.of("mark4", "mark6", "mark7", "mark8", "mark9", "mark10", "mark39", "mark44", "mark46", "mark47", "mark50", "mark85")) builder(Phase1Items.repairTag(suit)).add(key(Phase1Items.GOLD_TITANIUM_INGOT));
		builder(Phase1Items.repairTag("mark5")).add(key(Phase1Items.TITANIUM_INGOT));
		builder(Phase1Items.repairTag("mark42")).add(key(Phase1Items.GOLD_TITANIUM_INGOT));
		builder(Phase1Items.repairTag("mark43")).add(key(Phase1Items.GOLD_TITANIUM_INGOT));
		builder(Phase1Items.repairTag("captain_america")).add(key(Items.LEATHER));
		builder(Phase1Items.repairTag("asgardian")).add(key(Phase1Items.TITANIUM_INGOT));
		builder(Phase1Items.repairTag("mystic_robes")).add(key(Items.LEATHER));
		builder(Phase1Items.repairTag("shield_suit")).add(key(Items.LEATHER));
		builder(Phase1Items.repairTag("scarlet_witch")).add(key(Items.LEATHER));
		builder(Phase1Items.repairTag("cosmic")).add(key(Items.LEATHER));
		builder(Phase1Items.repairTag("black_panther")).add(key(Phase1Items.VIBRANIUM_INGOT));
		builder(Phase1Items.repairTag("war_machine")).add(key(Phase1Items.TITANIUM_INGOT));
		builder(Phase1Items.repairTag("mark45")).add(key(Phase1Items.GOLD_TITANIUM_INGOT));
		builder(Phase1Items.repairTag("iron_spider")).add(key(Phase1Items.VIBRANIUM_INGOT));
		builder(Phase1Items.repairTag("wasp")).add(key(Items.LEATHER));
		builder(Phase1Items.repairTag("ant_man")).add(key(Items.LEATHER));
		builder(Phase1Items.repairTag("space_suit")).add(key(Items.LEATHER));
		builder(Phase1Items.repairTag("smart_glasses")).add(key(Items.GLASS_PANE));
		builder(Phase1Items.repairTag("loki")).add(key(Items.GOLD_INGOT));
		builder(Phase1Items.repairTag("thanos")).add(key(Items.NETHERITE_SCRAP));
		for (var trophy : com.mcumod.phases.rival.Trophies.ALL) builder(Phase1Items.repairTag(trophy.id())).add(key(Items.LEATHER));
		builder(Phase1Items.repairTag("hela")).add(key(Items.NETHERITE_SCRAP));
		builder(Assistants.SMART_GLASSES).add(key(Phase1Items.piece(Phase3Suits.SMART_GLASSES, SuitPiece.HELMET)));
		builder(Phase1Items.repairTag("space_mask")).add(key(Items.IRON_INGOT));
		builder(Phase1Items.repairTag("spider_man")).add(key(Items.STRING));
		builder(Phase1Items.repairTag("cloak_of_levitation")).add(key(Items.LEATHER));
		// Conventional tags, so that other mods' machines and recipes recognise our metals.
		ingredient("ingots", "palladium", Phase1Items.PALLADIUM_INGOT);
		ingredient("ingots", "titanium", Phase1Items.TITANIUM_INGOT);
		ingredient("ingots", "vibranium", Phase1Items.VIBRANIUM_INGOT);
		ingredient("raw_materials", "palladium", Phase1Items.RAW_PALLADIUM);
		ingredient("raw_materials", "titanium", Phase1Items.RAW_TITANIUM);
		ingredient("raw_materials", "vibranium", Phase1Items.RAW_VIBRANIUM);
	}

	private void ingredient(String kind, String metal, Item item) {
		TagKey<Item> all = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", kind));
		TagKey<Item> one = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", kind + "/" + metal));
		builder(one).add(key(item));
		builder(all).add(key(item));
	}

	private static ResourceKey<Item> key(Item item) {
		return BuiltInRegistries.ITEM.getResourceKey(item).orElseThrow();
	}
}
