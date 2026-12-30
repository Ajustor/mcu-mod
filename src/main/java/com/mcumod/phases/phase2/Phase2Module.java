package com.mcumod.phases.phase2;

import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.McuMod;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.phase.ModPhase;
import com.mcumod.core.phase.PhaseModule;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.synth.CradleBlock;
import com.mcumod.phases.phase2.synth.Disguise;
import com.mcumod.phases.phase2.synth.SynthMind;
import com.mcumod.phases.phase2.synth.Synthezoid;
import com.mcumod.phases.phase1.Phase1SuitRules;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase2.ability.Phase2Abilities;
import com.mcumod.phases.phase2.ability.StoneAbilities;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.core.portal.PortalSight;
import com.mcumod.core.portal.PortalWorlds;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.GauntletAbilities;
import com.mcumod.phases.phase2.stone.InfinityGauntletItem;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.world.AetherBlocks;
import com.mcumod.phases.phase2.world.DarkMonolithFeature;
import com.mcumod.phases.phase2.world.HydraBaseFeature;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.phase2.world.MoragVaultFeature;
import com.mcumod.phases.phase2.world.SanctumFeature;
import com.mcumod.core.suit.SuitPiece;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.feature.Feature;

/** Phase 2 — Expansion, magic, portals and threats (mod v2.x). */
public final class Phase2Module implements PhaseModule {

	@Override
	public ModPhase phase() {
		return ModPhase.PHASE_2;
	}

	@Override
	public void register() {
		Phase2Items.bootstrap();
		AetherBlocks.bootstrap();
		Gear.register();
		UnderSuit.register();
		Phase2Entities.bootstrap();
		com.mcumod.phases.phase2.morag.MoragBlocks.bootstrap();
		Phase2Abilities.register();
		MirrorDimension.register();
		structures();
		CradleBlock.register();
		SynthMind.register();
		Disguise.register();
		com.mcumod.phases.phase2.stone.UniqueStones.register();
		com.mcumod.phases.phase2.astral.Astral.register();
		HoverFlight.addSource(HoverFlight.Source.free(SyntheticBody::is));

		HoverFlight.addSource(new HoverFlight.Source(player -> HeroPowers.has(player, MysticAbilities.PATH)
				&& (player.getItemBySlot(EquipmentSlot.CHEST).is(cloak()) || Gear.wears(player, cloak())),
				ResourceType.MYSTIC_MANA, 1.1f));
		ServerLifecycleEvents.SERVER_STOPPED.register(SlingPortal::clear);
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
			SuitCarrier.followOwner(player, from);
			Synthezoid.followOwner(player, from);
		});
		PortalSight.register();
		PortalWorlds.register();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % Phase1SuitRules.PERIOD != 0) return;
			// Copied: leaving the Mirror Dimension changes a player's level.
			for (ServerPlayer player : java.util.List.copyOf(server.getPlayerList().getPlayers())) update(player);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> {
			out.accept(new ItemStack(Phase2Items.MARK_5_CASE), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
			for (Item other : new Item[]{Phase2Items.LOKI_SCEPTER, Phase2Items.CRADLE_ITEM, Phase2Items.INFINITY_GAUNTLET}) out.accept(new ItemStack(other), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
			out.accept(InfinityGauntletItem.complete(), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
			Phase2Items.all().forEach(item -> out.accept(new ItemStack(item), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
		});
	}

	private static Item cloak() {
		return Phase1Items.piece(Phase2Suits.CLOAK, SuitPiece.CHEST);
	}

	private static void update(ServerPlayer player) {
		boolean cloaked = Gear.wears(player, cloak());
		if (player.getAttachedOrElse(McuAttachments.CLOAKED, false) != cloaked) player.setAttached(McuAttachments.CLOAKED, cloaked);
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		boolean mystic = HeroPowers.has(player, MysticAbilities.PATH) || HeroPowers.has(player, com.mcumod.phases.loki.LokiPath.PATH);
		if (pool.isEnabled(ResourceType.MYSTIC_MANA) != mystic) {
			player.setAttached(McuAttachments.RESOURCES, pool.setEnabled(ResourceType.MYSTIC_MANA, mystic));
		}
		UnderSuit.update(player);
		Hulkbuster.update(player);
		if (player.getAttachedOrElse(McuAttachments.REMOTE_SUIT, false) && Hulkbuster.wearsAll(player, Phase2Suits.MARK_42)) {
			player.setAttached(McuAttachments.REMOTE_SUIT, false);
		}
		AgentAbilities.update(player, Phase1SuitRules.PERIOD);
		StoneAbilities.update(player, Phase1SuitRules.PERIOD);
		GauntletAbilities.update(player);
		SynthMind.update(player);
		MirrorDimension.update(player);
	}

	private static void structures() {
		type("sanctum", SanctumFeature.CODEC);
		type("morag_vault", MoragVaultFeature.CODEC);
		type("dark_monolith", DarkMonolithFeature.CODEC);
		type("hydra_base", HydraBaseFeature.CODEC);
	}

	private static void type(String name, MapCodec<? extends Feature> codec) {
		Registry.register(BuiltInRegistries.FEATURE_TYPE, McuMod.id(name), codec);
	}
}
