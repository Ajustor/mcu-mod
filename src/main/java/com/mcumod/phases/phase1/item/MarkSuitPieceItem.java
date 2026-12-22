package com.mcumod.phases.phase1.item;

import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitPiece;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A piece of an Iron Man suit. It carries no gameplay effect itself: abilities are granted by providers reading
 * its {@link SuitDefinition}. {@link #equipMode()} drives how it may be put on.
 */
public class MarkSuitPieceItem extends Item {

	private final SuitDefinition suit;
	private final SuitPiece piece;

	public MarkSuitPieceItem(Properties properties, SuitDefinition suit, SuitPiece piece) {
		super(properties);
		this.suit = suit;
		this.piece = piece;
	}

	public SuitDefinition suit() {
		return suit;
	}

	public SuitPiece piece() {
		return piece;
	}

	public SuitEquipMode equipMode() {
		return suit.equipMode();
	}

	/** True if {@code stack} is a piece that only a gantry may put on / take off. */
	public static boolean isStationOnly(ItemStack stack) {
		return stack.getItem() instanceof MarkSuitPieceItem m && m.suit().isStationOnly();
	}
}
