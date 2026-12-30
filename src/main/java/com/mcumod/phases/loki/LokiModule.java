package com.mcumod.phases.loki;

import com.mcumod.McuMod;
import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.phase3.ability.PantherTactics;
import com.mcumod.phases.story.entity.Loki;
import java.util.UUID;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

/** The hero path of Loki. What he is as an enemy, and what he leaves, belong to the story. */
public final class LokiModule {

	public static final Item GRIMOIRE = grimoire();

	private LokiModule() {
	}

	private static Item grimoire() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, McuMod.id("loki_grimoire"));
		return Registry.register(BuiltInRegistries.ITEM, key, new GrimoireItem(ItemHints.hint(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), "loki_grimoire").setId(key)));
	}

	public static void register() {
		LokiAttachments.bootstrap();
		LokiFx.register();
		LokiPath.register();
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> out.accept(new ItemStack(GRIMOIRE), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				Vanish.tick(player);
				BorrowedFace.tick(player);
			}
			ThroneBlades.tick(server);
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (!(source.getEntity() instanceof ServerPlayer player) || victim == player || PantherTactics.isBleeding()) return;
			unveil(player);
			TwinDaggers.struck(player, victim, source);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (victim instanceof Loki loki) GrimoireItem.left(loki);
			else if (victim instanceof ServerPlayer player) undo(player);
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> undo(player));
		ServerPlayConnectionEvents.JOIN.register((connection, sender, server) -> GrimoireItem.owed(connection.player));
		ServerPlayConnectionEvents.DISCONNECT.register((connection, server) -> {
			UUID left = connection.player.getUUID();
			WalkingDouble.dismiss(left);
			BentWill.free(left);
			ThroneBlades.forget(left);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			WalkingDouble.clear();
			BentWill.clear();
			ThroneBlades.clear();
			BorrowedFace.clear();
		});
	}

	/** They have laid a hand on somebody, or a claw: seen, and as they are. */
	public static void unveil(ServerPlayer player) {
		Vanish.end(player);
		BorrowedFace.drop(player);
	}

	/** Dead, or in another world: nothing of what they had about them stays. */
	private static void undo(ServerPlayer player) {
		unveil(player);
		WalkingDouble.dismiss(player.getUUID());
		BentWill.free(player.getUUID());
		ThroneBlades.forget(player.getUUID());
	}
}
