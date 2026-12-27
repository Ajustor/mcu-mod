package com.mcumod.phases.hela;

import com.mcumod.McuMod;
import com.mcumod.core.item.ItemHints;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase3.item.Phase3Suits;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** What Hela leaves. Ids are frozen. Her antlers are a suit of one piece, {@link Phase3Suits#HELA}. */
public final class HelaItems {

	private static final ResourceKey<Item> KEY = ResourceKey.create(Registries.ITEM, McuMod.id("necrosword"));
	public static final Item NECROSWORD = Registry.register(BuiltInRegistries.ITEM, KEY, new NecroswordItem(ItemHints.hint(new Item.Properties().setId(KEY)
			.durability(1400).repairable(Items.NETHERITE_SCRAP).fireResistant().rarity(Rarity.EPIC)
			.attributes(ItemAttributeModifiers.builder()
					.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 8, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.3, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.build()), "necrosword")));

	private HelaItems() {
	}

	public static Item headdress() {
		return Phase1Items.piece(Phase3Suits.HELA, SuitPiece.HELMET);
	}

	/** On the head, or in the hero equipment with nothing over it. */
	public static boolean wearsHeaddress(Player player) {
		ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
		return head.is(headdress()) || head.isEmpty() && Gear.get(player, GearSlot.FACE).is(headdress());
	}

	public static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> out.accept(new ItemStack(NECROSWORD), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
	}
}
