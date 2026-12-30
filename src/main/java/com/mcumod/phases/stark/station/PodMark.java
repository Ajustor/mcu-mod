package com.mcumod.phases.stark.station;

import com.mcumod.McuMod;
import java.util.UUID;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** What the pieces of a suit have on them from the moment its pod takes them off its ramp until they are back: a new one each time, that this ramp alone waits for. */
public final class PodMark {

	/** Of a ramp that waits for nothing. */
	public static final UUID NONE = new UUID(0, 0);
	private static final DataComponentType<UUID> MARK = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, McuMod.id("pod_station"),
			DataComponentType.<UUID>builder().persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC).build());

	private PodMark() {
	}

	/** Loads the class while registries are open. */
	public static void register() {
	}

	static void put(Iterable<ItemStack> pieces, UUID mark) {
		for (ItemStack piece : pieces) if (!piece.isEmpty()) piece.set(MARK, mark);
	}

	static void remove(ItemStack piece) {
		piece.remove(MARK);
	}

	static boolean is(ItemStack piece, UUID mark) {
		return !NONE.equals(mark) && mark != null && mark.equals(piece.get(MARK));
	}

	static boolean isOnAny(Iterable<ItemStack> pieces, UUID mark) {
		for (ItemStack piece : pieces) if (is(piece, mark)) return true;
		return false;
	}
}
