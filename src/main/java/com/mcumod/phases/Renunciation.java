package com.mcumod.phases;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.RenounceRefusedPayload;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroExperience;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.RenounceRules.Obstacle;
import com.mcumod.phases.combo.TeamCombos;
import com.mcumod.phases.octopus.ClawGrab;
import com.mcumod.phases.octopus.Octopus;
import com.mcumod.phases.octopus.OctopusItems;
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.ArcReactorItem;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.item.PathItem;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.phase3.ability.AntAbilities;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Giving up a power for good, as its owner may from the skill screen. What was learnt stays for the day it comes back, the items stay theirs, and
 * everything the power was doing ends. What gave it only by being worn comes off, so that it takes putting it on again; the hammer of Thor, which
 * need only be carried, is remembered as laid down until it is used again or lifted off the ground.
 */
public final class Renunciation {

	/** By path, what each phase has to end. */
	private static final Map<String, List<Consumer<ServerPlayer>>> ENDS = new HashMap<>();

	private Renunciation() {
	}

	/** What goes on without its power, and has to be ended with it. Called once the power is gone. */
	public static void ends(String path, Consumer<ServerPlayer> end) {
		ENDS.computeIfAbsent(path, p -> new ArrayList<>()).add(end);
	}

	/** The power goes, and nothing else: also when an operator gives another that keeps it out. Its levels are kept. */
	public static void forget(ServerPlayer player, String path) {
		if (path.equals(HulkAbilities.PATH) && HulkAbilities.isHulk(player)) HulkAbilities.calm(player);
		player.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(player).without(path));
		player.sendSystemMessage(Component.translatable("message.mcu.path_lost", HeroPowers.pathName(player, path)));
	}

	/** Asked on their screen, which is told why when it cannot be. */
	public static void ask(ServerPlayer player, String path) {
		if (!player.isAlive() || player.isSpectator() || !HeroPowers.has(player, path)) return;
		Component why = refusal(player, path);
		if (why == null) renounce(player, path);
		else ServerPlayNetworking.send(player, new RenounceRefusedPayload(path, why));
	}

	/** Why they cannot give up that power, which they have, right now; null when they can. */
	public static Component refusal(ServerPlayer player, String path) {
		Obstacle why = RenounceRules.first(path, one -> isThere(player, one));
		return why == null ? null : Component.translatable(why.key());
	}

	private static boolean isThere(ServerPlayer player, Obstacle one) {
		return switch (one) {
			case FIGHTING -> HeroExperience.isFighting(player);
			case ASTRAL -> Astral.is(player);
			case SYNTHETIC -> SyntheticBody.is(player);
			case MIRROR -> MirrorDimension.isMirror(player.level());
			case HELD -> ClawGrab.isHeld(player) || Hulkbuster.isGripped(player);
			case RIDING -> player.isPassenger();
			case CARRYING -> player.isVehicle();
			case ARRIVING -> SuitCarrier.isPlaying(player) || SuitCarrier.isDelivering(player);
			case SUIT -> ArmorGantryBlockEntity.needsReactor(player) || ArcReactor.inSuit(player) != null;
			case AIR -> !player.onGround() && !player.isInWater() && !player.isCreative();
		};
	}

	/** Ask {@link #refusal} first. */
	public static void renounce(ServerPlayer player, String path) {
		McuCore.PIPELINE.channels().end(new ServerPlayerCaster(player));
		McuCore.COMBOS.forget(player.getUUID());
		TeamCombos.forget(player);

		List<ItemStack> back = takeOff(player, path);
		if (path.equals(HeroProfile.IRON_MAN)) {
			back.add(ArcReactorItem.installed(player));
			ArcReactorItem.uninstall(player);
			player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8f, 1.6f);
		}
		forget(player, path);
		if (path.equals(ThorAbilities.PATH)) player.setAttached(McuAttachments.HAMMER_LAID_DOWN, true);
		ENDS.getOrDefault(path, List.of()).forEach(end -> end.accept(player));
		HeroStats.update(player);
		HoverFlight.update(player, 0);
		// At their feet when there is no room.
		for (ItemStack stack : back) if (!stack.isEmpty()) player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
	}

	/** Off their body, whatever gives that power just by being there. */
	private static List<ItemStack> takeOff(ServerPlayer player, String path) {
		List<ItemStack> off = new ArrayList<>();
		if (path.equals(AntAbilities.PATH)) {
			EquipmentSlot chest = ArmorGantryBlockEntity.slotOf(SuitPiece.CHEST);
			if (AntAbilities.isPym(player.getItemBySlot(chest))) {
				off.add(player.getItemBySlot(chest).copy());
				player.setItemSlot(chest, ItemStack.EMPTY);
			}
			if (AntAbilities.isPym(UnderSuit.get(player, SuitPiece.CHEST))) off.add(UnderSuit.take(player, SuitPiece.CHEST)); // it would be worn again by itself
		}
		for (GearSlot slot : GearSlot.values()) {
			if (slot == GearSlot.REACTOR) continue;
			ItemStack worn = Gear.get(player, slot);
			if (!(worn.getItem() instanceof PathItem item && item.path().equals(path)) && !(path.equals(Octopus.PATH) && worn.is(OctopusItems.ARMS)) && !(path.equals(com.mcumod.phases.falcon.Falcon.PATH) && worn.is(com.mcumod.phases.falcon.FalconItems.WINGS))) continue;
			off.add(worn);
			Gear.set(player, slot, ItemStack.EMPTY);
		}
		return off;
	}

	/** For the operators: the same, without the screen. @return why it was not done, or null */
	public static Component command(ServerPlayer player, String path) {
		if (!HeroPowers.has(player, path)) return Component.translatable("message.mcu.renounce_none", player.getDisplayName(), HeroPowers.pathName(player, path)).withStyle(ChatFormatting.RED);
		Component why = refusal(player, path);
		if (why == null) renounce(player, path);
		return why;
	}
}
