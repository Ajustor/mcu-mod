package com.mcumod.phases.stark.ward;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.StarkPower;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * The mark on every piece of a suit that closed on somebody it does not belong to. Whoever may move a piece asks here first: it is not theirs
 * to take off, store or give. Seen by both sides, so everybody knows who wears one. {@link Wards} puts it there and takes it away.
 */
public final class Lent {

	private static final DataComponentType<UUID> OWNER = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, McuMod.id("suit_lent"),
			DataComponentType.<UUID>builder().persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC).build());
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	private Lent() {
	}

	/** While registries are open. */
	static void register() {
		PlayerCaster.lent = new PlayerCaster.Lent() {
			@Override
			public boolean is(Player player) {
				return wears(player);
			}

			@Override
			public float ratio(Player player) {
				ItemStack chest = battery(player);
				return (float) Math.clamp(SuitCharge.get(chest) - (player instanceof ServerPlayer server ? Wards.owed(server) : 0), 0, StarkPower.SUIT_CAPACITY) / StarkPower.SUIT_CAPACITY;
			}

			@Override
			public void spend(ServerPlayer player, float share) {
				Wards.owes(player, share * StarkPower.SUIT_CAPACITY);
			}
		};
	}

	public static boolean is(ItemStack stack) {
		return stack.has(OWNER);
	}

	/** Whose it is, or null when it is no such piece. */
	public static UUID owner(ItemStack stack) {
		return stack.get(OWNER);
	}

	static ItemStack mark(ItemStack stack, UUID owner) {
		stack.set(OWNER, owner);
		return stack;
	}

	static ItemStack clear(ItemStack stack) {
		stack.remove(OWNER);
		return stack;
	}

	/** Is in somebody else's suit, or in some of it. */
	public static boolean wears(Player player) {
		for (EquipmentSlot slot : ARMOR) if (is(player.getItemBySlot(slot))) return true;
		return false;
	}

	/** What pays for all they do in it; empty while its torso is not there. */
	public static ItemStack battery(Player player) {
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		return is(chest) && SuitCharge.isIn(chest) ? chest : ItemStack.EMPTY;
	}
}
