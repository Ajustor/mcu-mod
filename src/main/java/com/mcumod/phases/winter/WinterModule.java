package com.mcumod.phases.winter;

import com.mcumod.McuMod;
import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.Renunciation;
import com.mcumod.core.progression.Serum;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumables;

/** The Winter Soldier: when he comes, see {@link WinterNights}, and what his serum makes of somebody, see {@link WinterPath}. */
public final class WinterModule {

	public static final Item SERUM = serum();

	private WinterModule() {
	}

	private static Item serum() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, McuMod.id("winter_serum"));
		return Registry.register(BuiltInRegistries.ITEM, key, new WinterSerum(ItemHints.hint(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)
				.component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK), "winter_serum").setId(key)));
	}

	public static void register() {
		WinterAttachments.bootstrap();
		WinterPath.register();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			WinterNights.tick(server);
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				Rage.tick(player);
				MetalArm.tick(player);
				Smoke.tick(player);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			WinterNights.clear();
			Rage.clear();
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !(victim instanceof ServerPlayer player) || !MetalArm.stops(player, source, amount));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (taken <= 0 || source.getEntity() == victim) return;
			if (source.getEntity() instanceof ServerPlayer player) {
				Rage.rises(player, WinterRules.GIVEN);
				Smoke.end(player);
			}
			if (victim instanceof ServerPlayer player && source.getEntity() != null) Rage.rises(player, WinterRules.TAKEN);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (victim instanceof ServerPlayer player) undo(player);
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> undo(player));
		Renunciation.ends(Serum.PATH, player -> {
			undo(player);
			WinterSerum.renounced(player);
		});
	}

	/** Dead, in another world, or of another serum: nothing of what they had begun goes on. */
	public static void undo(ServerPlayer player) {
		Smoke.end(player);
		player.removeAttached(WinterAttachments.OPEN);
		Rage.forget(player);
	}
}
