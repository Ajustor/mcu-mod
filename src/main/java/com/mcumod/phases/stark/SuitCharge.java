package com.mcumod.phases.stark;

import com.mcumod.McuMod;
import com.mcumod.core.Leaving;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.stark.ward.Lent;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The battery of the suits that go on their own, in FE. It is in the chestplate, on the side of the torso when that comes apart, and
 * goes wherever the chestplate goes.
 */
public final class SuitCharge {

	/** Absent on a full suit: those made before there was any charge all are. */
	private static final DataComponentType<Long> CHARGE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, McuMod.id("suit_charge"),
			DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());
	/** The last station it was in. */
	private static final DataComponentType<GlobalPos> HOME = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, McuMod.id("suit_home"),
			DataComponentType.<GlobalPos>builder().persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC).build());

	/** Ticks between two bits of {@link #regain}: each of them is sent to all who see the suit. */
	public static final int PERIOD = 40;

	private SuitCharge() {
	}

	/** Loads the class while registries are open. */
	public static void register() {
		Leaving.listen(player -> WORN.remove(player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> WORN.clear());
	}

	/** Whether there is a battery in that stack. */
	public static boolean isIn(ItemStack stack) {
		return stack.getItem() instanceof MarkSuitPieceItem item && item.piece() == SuitPiece.CHEST && item.suit().isAutonomous() && SuitParts.of(stack).contains(SuitPart.TORSO);
	}

	public static long get(ItemStack chest) {
		return isIn(chest) ? Math.clamp(chest.getOrDefault(CHARGE, StarkPower.SUIT_CAPACITY), 0, StarkPower.SUIT_CAPACITY) : 0;
	}

	/** Between 0 and 1. */
	public static float ratio(ItemStack chest) {
		return get(chest) / (float) StarkPower.SUIT_CAPACITY;
	}

	/** Out of a hundred. */
	public static int percent(ItemStack chest) {
		return StarkPower.percent(get(chest), StarkPower.SUIT_CAPACITY);
	}

	public static void set(ItemStack chest, long charge) {
		if (!isIn(chest)) return;
		if (charge >= StarkPower.SUIT_CAPACITY) chest.remove(CHARGE);
		else chest.set(CHARGE, Math.max(0, charge));
	}

	/** @return what went in */
	public static long add(ItemStack chest, long most) {
		if (!isIn(chest)) return 0;
		long before = get(chest), given = Math.clamp(most, 0, StarkPower.SUIT_CAPACITY - before);
		if (given > 0) set(chest, before + given);
		return given;
	}

	/** @return what came out, less than asked when it runs empty */
	public static long take(ItemStack chest, long most) {
		long before = get(chest), taken = Math.clamp(most, 0, before);
		if (taken > 0) set(chest, before - taken);
		return taken;
	}

	/** All of it, or nothing at all. */
	public static boolean spend(ItemStack chest, long cost) {
		return get(chest) >= cost && take(chest, cost) == cost;
	}

	/** It has enough to come from that far. */
	public static boolean canCall(ItemStack chest, double blocks) {
		return get(chest) >= StarkPower.call(blocks);
	}

	/** Null if it never was in a station. */
	public static GlobalPos home(ItemStack chest) {
		return chest.get(HOME);
	}

	public static void setHome(ItemStack chest, GlobalPos station) {
		if (chest.getItem() instanceof MarkSuitPieceItem item && item.piece() == SuitPiece.CHEST && (isIn(chest) || !item.suit().isAutonomous())) chest.set(HOME, station);
	}

	/** It changed hands: where it was charged is none of the business of its new owner. */
	public static void leaveHome(ItemStack piece) {
		piece.remove(HOME);
	}

	/** For a share without the battery. */
	public static void forget(ItemStack share) {
		share.remove(CHARGE);
		share.remove(HOME);
	}

	/** The reactor of its owner fills it slowly while they wear it, or its own if that is a better one. */
	public static void regain(Player wearer) {
		if (!Lent.wears(wearer)) add(wearer.getItemBySlot(EquipmentSlot.CHEST), StarkPower.regain(ArcReactor.inChest(wearer), ArcReactor.inSuit(wearer)) * PERIOD);
	}

	/** The suit whose battery each of them had on the last time, null for none. */
	private static final Map<UUID, Optional<SuitDefinition>> WORN = new HashMap<>();

	/** Whoever steps into a suit has what is in it: the gauge comes up to its charge, and the battery pays. Often enough to be seen at once. */
	public static void enter(ServerPlayer player) {
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		Optional<SuitDefinition> now = isIn(chest) && !Lent.wears(player) ? Optional.of(((MarkSuitPieceItem) chest.getItem()).suit()) : Optional.empty();
		Optional<SuitDefinition> before = WORN.put(player.getUUID(), now);
		if (before == null || now.isEmpty() || now.equals(before) || !HeroPowers.has(player, HeroProfile.IRON_MAN)) return; // who has just joined was in it already
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		float most = ResourceType.ARC_ENERGY.max(), points = StarkPower.entering(pool.ratio(ResourceType.ARC_ENERGY), ratio(chest)) * most - pool.get(ResourceType.ARC_ENERGY);
		if (points <= 0) return;
		take(chest, StarkPower.entered(get(chest), points, ArcReactor.worth(player)));
		player.setAttached(McuAttachments.RESOURCES, pool.add(ResourceType.ARC_ENERGY, points));
	}

	/** Its own reactor alone does, once every {@link #PERIOD}, for a suit nobody wears. @return whether that changed anything */
	public static boolean regain(ItemStack chest) {
		return add(chest, StarkPower.regain(SuitReactor.get(chest)) * PERIOD) > 0;
	}
}
