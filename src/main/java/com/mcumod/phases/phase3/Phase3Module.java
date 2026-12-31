package com.mcumod.phases.phase3;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.ability.IronSpider;
import com.mcumod.phases.phase3.ability.Mark85Weapons;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.village.McuVillagers;
import com.mcumod.phases.phase3.ability.AntAbilities;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.core.phase.ModPhase;
import com.mcumod.core.phase.PhaseModule;
import com.mcumod.phases.phase1.Phase1SuitRules;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.ability.Phase3Abilities;
import com.mcumod.phases.phase3.asgard.Asgard;
import com.mcumod.phases.phase3.block.Phase3Blocks;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.nidavellir.Nidavellir;
import com.mcumod.phases.phase3.space.BenatarWreckFeature;
import com.mcumod.phases.phase3.space.Space;
import com.mcumod.phases.phase3.space.SpaceBlocks;
import com.mcumod.phases.phase3.titan.Titan;
import com.mcumod.phases.phase3.vormir.Vormir;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;

/** Phase 3 — Civil War to Endgame (mod v3.x). */
public final class Phase3Module implements PhaseModule {

	@Override
	public ModPhase phase() {
		return ModPhase.PHASE_3;
	}

	@Override
	public void register() {
		Phase3Items.bootstrap();
		Phase3Blocks.bootstrap();
		SpaceBlocks.bootstrap();
		Phase3Entities.bootstrap();
		McuVillagers.bootstrap();
		Phase3Abilities.register();
		Asgard.register();
		Nidavellir.register();
		Vormir.register();
		Titan.register();
		Space.register();
		Registry.register(BuiltInRegistries.FEATURE_TYPE, McuMod.id("benatar_wreck"), BenatarWreckFeature.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % Phase1SuitRules.PERIOD == 0) server.getPlayerList().getPlayers().forEach(player -> {
				PantherAbilities.update(player);
				SpiderAbilities.update(player);
				AntAbilities.update(player);
				IronSpider.update(player);
				NanoSuit.update(player);
				Mark85Weapons.update(player);
				NanoGauntlet.update(player);
			});
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> {
			Phase3Items.all().forEach(item -> out.accept(new ItemStack(item), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
			out.accept(new ItemStack(Phase3Items.STORMBREAKER), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(out ->
				out.accept(new ItemStack(Phase3Blocks.HEART_SHAPED_HERB_ITEM), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
	}
}
