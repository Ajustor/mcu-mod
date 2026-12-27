package com.mcumod.phases.wakanda.item;

import com.mcumod.McuMod;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** What Shuri's bench adds to a piece of the panther's suit, three times at most: more of each blow is kept. */
public final class VibraniumWeave {

	public static final int MOST = 3;
	/** For each time, on each piece worn. */
	public static final float MORE = 0.08f;

	public static final DataComponentType<Integer> LEVEL = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, McuMod.id("vibranium_weave"),
			DataComponentType.<Integer>builder().persistent(Codec.intRange(1, MOST)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

	private VibraniumWeave() {
	}

	/** Forces class loading, thus registration. */
	public static void bootstrap() {
	}

	public static int of(ItemStack stack) {
		return stack.getOrDefault(LEVEL, 0);
	}

	/** Ingots for the next one. */
	public static int price(int had) {
		return 2 + 2 * had;
	}

	/** How much more the suit keeps, 0 for one that never saw the bench. */
	public static float worn(Player player) {
		int all = 0;
		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack stack = player.getItemBySlot(slot);
			if (stack.getItem() instanceof MarkSuitPieceItem) all += of(stack);
		}
		return all * MORE;
	}
}
