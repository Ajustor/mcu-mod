package com.mcumod.phases.stark.platform;

import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.stark.jarvis.NamedMachine;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity.Ready;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** A machine that puts one of the first six suits on somebody, or takes it off them. Between two people, it holds the pieces. */
public interface SuitDresser extends NamedMachine {

	BlockPos place();

	/** Where one stands, or walks through. */
	Vec3 middle();

	boolean isInMiddle(Player player);

	/** At work on somebody. */
	boolean isBusy();

	/** The suit that is there, null without any. */
	SuitDefinition suit();

	/** What it holds, empty stacks included; not to be changed. */
	List<ItemStack> rack();

	/** Whose suit that is, null if nobody knows. */
	UUID keeper();

	/** Replaces all it holds: whoever calls has taken charge of what was there. @param whose null for nobody */
	void rack(List<ItemStack> pieces, UUID whose);

	/** What it would do for them, wherever they are if that is not to be looked at. */
	Ready ready(Player player, boolean anywhere);

	/** FE it needs to put that many pieces on, 0 if it has enough. */
	long lacks(int pieces);

	/** Somebody wants their suit: at once if they are there, or as soon as they are. */
	Ready call(ServerPlayer player);

	/** Somebody had it called and is not there yet. */
	boolean isAwaiting();

	default boolean isEmpty() {
		return rack().stream().allMatch(ItemStack::isEmpty);
	}

	default int count() {
		return (int) rack().stream().filter(piece -> !piece.isEmpty()).count();
	}
}
