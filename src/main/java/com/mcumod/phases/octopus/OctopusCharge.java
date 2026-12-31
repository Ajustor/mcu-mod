package com.mcumod.phases.octopus;

import com.mcumod.McuMod;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.stark.StarkPower;
import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** What the harness keeps, wherever it goes: the battery of the arms, in FE like those of the suits, and whether they are drawn into it. */
public final class OctopusCharge {

	/** Half of what is in a suit. */
	public static final long CAPACITY = 100_000;
	/** Ticks between two bits of current: each of them is sent to its wearer. */
	private static final int PERIOD = 10;

	/** Absent when it is full, as it is when it has just been made. */
	private static final DataComponentType<Long> CHARGE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, McuMod.id("octopus_charge"),
			DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());

	/** Absent when they are out. */
	private static final DataComponentType<Boolean> STOWED = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, McuMod.id("octopus_stowed"),
			DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

	private OctopusCharge() {
	}

	/** Loads the class while registries are open. */
	static void register() {
	}

	public static long get(ItemStack arms) {
		return arms.is(OctopusItems.ARMS) ? Math.clamp(arms.getOrDefault(CHARGE, CAPACITY), 0, CAPACITY) : 0;
	}

	/** Out of a hundred. */
	public static int percent(ItemStack arms) {
		return StarkPower.percent(get(arms), CAPACITY);
	}

	public static void set(ItemStack arms, long charge) {
		if (!arms.is(OctopusItems.ARMS)) return;
		if (charge >= CAPACITY) arms.remove(CHARGE);
		else arms.set(CHARGE, Math.max(0, charge));
	}

	static boolean isStowed(ItemStack arms) {
		return arms.getOrDefault(STOWED, false);
	}

	/** Those they have on. */
	static void stow(ServerPlayer wearer, boolean on) {
		ItemStack arms = Gear.get(wearer, GearSlot.BACK);
		if (!arms.is(OctopusItems.ARMS) || isStowed(arms) == on) return;
		if (on) arms.set(STOWED, true);
		else arms.remove(STOWED);
		Gear.set(wearer, GearSlot.BACK, arms);
	}

	/** All of it, or nothing at all, from those they have on. */
	public static boolean spend(ServerPlayer wearer, long cost) {
		ItemStack arms = Gear.get(wearer, GearSlot.BACK);
		long left = get(arms);
		if (left < cost || left == 0) return false;
		set(arms, left - cost);
		Gear.set(wearer, GearSlot.BACK, arms);
		return true;
	}

	/**
	 * Into the arms of those who stand on a charging station.
	 *
	 * @param stored what it has
	 * @return what it gave
	 */
	public static long charge(List<ServerPlayer> there, long stored, long now) {
		if (now % PERIOD != 0) return 0;
		long given = 0;
		for (ServerPlayer player : there) {
			ItemStack arms = Gear.get(player, GearSlot.BACK);
			if (!arms.is(OctopusItems.ARMS)) continue;
			long before = get(arms), more = Math.min(Math.min(StarkPower.STATION_RATE * PERIOD, CAPACITY - before), stored - given);
			if (more <= 0) continue;
			set(arms, before + more);
			Gear.set(player, GearSlot.BACK, arms);
			given += more;
		}
		return given;
	}
}
