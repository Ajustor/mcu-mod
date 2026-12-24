package com.mcumod.phases.phase2.gear;

import com.mcumod.phases.phase1.item.ArcReactorItem;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.McuMod;
import com.mcumod.core.attachment.GearContents;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase2.item.PathItem;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * The hero equipment of a player: what they wear works as if it were in the inventory, without taking room there or
 * having to be held. The arc reactor slot is not storage: it shows and changes the one in the player's chest.
 */
public final class Gear {

	public static final MenuType<GearMenu> MENU = Registry.register(BuiltInRegistries.MENU, McuMod.id("gear"),
			new MenuType<>(GearMenu::new, FeatureFlags.VANILLA_SET));

	private Gear() {
	}

	public static void register() {
		// Lost and dropped like the rest of the inventory. The reactor stays in the chest.
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (!(victim instanceof ServerPlayer player) || player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) return;
			for (ItemStack stack : contents(player).stacks()) if (!stack.isEmpty()) player.spawnAtLocation(player.level(), stack.copy());
			player.setAttached(McuAttachments.GEAR, GearContents.EMPTY);
		});
	}

	public static void open(ServerPlayer player) {
		if (!player.isAlive() || player.isSpectator() || !player.inventoryMenu.getCarried().isEmpty()) return;
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new GearMenu(id, inventory, new GearContainer(p)),
				Component.translatable("screen.mcu.gear")));
	}

	private static GearContents contents(Player player) {
		return player.getAttachedOrElse(McuAttachments.GEAR, GearContents.EMPTY);
	}

	/** A copy: to change it, {@link #set} it again. */
	public static ItemStack get(Player player, GearSlot slot) {
		if (slot == GearSlot.REACTOR) {
			return ArcReactorItem.installed(player);
		}
		return contents(player).get(slot.ordinal()).copy();
	}

	public static void set(ServerPlayer player, GearSlot slot, ItemStack stack) {
		if (slot == GearSlot.REACTOR) {
			boolean had = HeroPowers.has(player, HeroProfile.IRON_MAN);
			ArcReactor next = stack.getItem() instanceof ArcReactorItem item ? item.reactor() : null;
			if (next == null ? !had : had && next == ArcReactor.of(player)) return;
			if (next == null) player.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(player).without(HeroProfile.IRON_MAN));
			else ArcReactorItem.install(player, next);
			sound(player, next == null ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.BEACON_ACTIVATE);
			return;
		}
		player.setAttached(McuAttachments.GEAR, contents(player).with(slot.ordinal(), stack));
		if (stack.getItem() instanceof PathItem item) HeroPowers.grantPath(player, item.path());
	}

	private static void sound(ServerPlayer player, SoundEvent sound) {
		player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 0.8f, 1.6f);
	}

	public static boolean wears(Player player, Item item) {
		return !find(player, stack -> stack.is(item)).isEmpty();
	}

	/** A copy of the first one like that. */
	public static ItemStack find(Player player, Predicate<ItemStack> which) {
		for (ItemStack stack : contents(player).stacks()) if (!stack.isEmpty() && which.test(stack)) return stack.copy();
		return ItemStack.EMPTY;
	}

	/** Puts back something taken with {@link #find} and changed since. */
	public static void replace(ServerPlayer player, ItemStack before, ItemStack after) {
		for (GearSlot slot : GearSlot.values()) {
			if (slot == GearSlot.REACTOR || !ItemStack.matches(contents(player).get(slot.ordinal()), before)) continue;
			set(player, slot, after);
			return;
		}
	}

	/** Suits need it: not out of the chest while one is on. */
	public static boolean isLocked(Player player, GearSlot slot) {
		return slot == GearSlot.REACTOR && ArmorGantryBlockEntity.needsReactor(player);
	}
}
