package com.mcumod.phases.skull;

import com.mcumod.McuMod;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.phase3.ability.PantherTactics;
import com.mcumod.phases.story.entity.RedSkull;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumables;

/** The flawed serum, and what it makes of a super-soldier. All that it does is on the players themselves: nothing to forget between two worlds. */
public final class SkullModule {

	public static final Item FLAWED_SERUM = serum();

	private SkullModule() {
	}

	private static Item serum() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, McuMod.id("flawed_serum"));
		return Registry.register(BuiltInRegistries.ITEM, key, new FlawedSerum(ItemHints.hint(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)
				.component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK), "flawed_serum").setId(key)));
	}

	public static void register() {
		SkullAttachments.bootstrap();
		SkullFx.register();
		SkullPath.register();
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> out.accept(new ItemStack(FLAWED_SERUM), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				RedFace.tick(player);
				TesseractArms.tick(player);
				Commander.tick(player);
				LivingWeapon.tick(player);
			}
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (taken > 0 && !PantherTactics.isBleeding() && source.getEntity() instanceof ServerPlayer player && victim != player) LivingWeapon.struck(player);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (source.getEntity() instanceof ServerPlayer player && victim != player) LivingWeapon.struck(player);
			Commander.fell(victim, source);
			if (victim instanceof RedSkull skull) FlawedSerum.left(skull);
			else if (victim instanceof ServerPlayer player) undo(player);
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
			if (player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(SkullPath.BEAM.toString())) McuCore.PIPELINE.channels().end(new ServerPlayerCaster(player));
			undo(player);
		});
		ServerPlayConnectionEvents.JOIN.register((connection, sender, server) -> FlawedSerum.owed(connection.player));
	}

	/** Dead, in another world, or of another serum: nothing of what they had begun goes on. */
	public static void undo(ServerPlayer player) {
		TesseractArms.forget(player);
		player.removeAttached(SkullAttachments.ORDER);
		player.removeAttached(SkullAttachments.CHARGES);
	}
}
