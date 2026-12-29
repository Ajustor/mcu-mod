package com.mcumod.phases.phase1;

import com.mcumod.core.phase.ModPhase;
import com.mcumod.core.phase.PhaseModule;
import com.mcumod.phases.phase1.ability.HammerCall;
import com.mcumod.phases.phase1.ability.HammerSpin;
import com.mcumod.phases.phase1.ability.ThunderDive;
import com.mcumod.phases.phase1.ability.Phase1Abilities;
import com.mcumod.phases.phase1.ability.Worthiness;
import com.mcumod.phases.phase1.world.Phase1Features;
import java.util.List;
import net.minecraft.world.item.Item;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.entity.Phase1Entities;
import com.mcumod.phases.phase1.item.Phase1Items;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;

/** Phase 1 — Foundations & original heroes (mod v1.x). */
public final class Phase1Module implements PhaseModule {

	@Override
	public ModPhase phase() {
		return ModPhase.PHASE_1;
	}

	@Override
	public void register() {
		Phase1Items.bootstrap();
		Phase1Blocks.bootstrap();
		Phase1Entities.bootstrap();
		Phase1Abilities.register();
		Phase1SuitRules.register();
		Worthiness.register();
		HammerCall.register();
		HammerSpin.register();
		ThunderDive.register();
		Phase1Features.register();

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> {
			for (Item reactor : Phase1Items.reactors()) out.accept(new ItemStack(reactor), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
			for (var item : Phase1Items.allSuitPieces()) {
				out.accept(new ItemStack(item), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
			}
			for (Item item : List.of(Phase1Items.VIBRANIUM_SHIELD, Phase1Items.MJOLNIR, Phase1Items.SUPER_SOLDIER_SERUM, Phase1Items.GAMMA_SERUM)) {
				out.accept(new ItemStack(item), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
			}
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(out -> {
			out.accept(new ItemStack(Phase1Blocks.ARMOR_GANTRY_ITEM), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
			out.accept(new ItemStack(Phase1Blocks.TESSERACT_ITEM), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(out -> Phase1Blocks.ores()
				.forEach(ore -> out.accept(new ItemStack(ore), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS)));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(out -> {
			for (Item item : List.of(Phase1Items.RAW_PALLADIUM, Phase1Items.PALLADIUM_INGOT, Phase1Items.RAW_TITANIUM,
					Phase1Items.TITANIUM_INGOT, Phase1Items.GOLD_TITANIUM_INGOT, Phase1Items.RAW_VIBRANIUM,
					Phase1Items.VIBRANIUM_INGOT, Phase1Items.REPULSOR_EMITTER)) {
				out.accept(new ItemStack(item), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
			}
		});
	}
}
