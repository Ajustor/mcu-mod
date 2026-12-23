package com.mcumod.core.suit;

import java.util.Locale;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What a modular suit (Mark 42) comes apart into, in assembly order. The game only has four armour slots: the torso,
 * the arms and the gauntlets share the chestplate, see {@code SuitParts}.
 */
public enum SuitPart {
	BOOTS(SuitPiece.BOOTS, 0.08, 0),
	LEGS(SuitPiece.LEGS, 0.35, 0),
	TORSO(SuitPiece.CHEST, 0.65, 0),
	RIGHT_ARM(SuitPiece.CHEST, 0.72, 0.36),
	LEFT_ARM(SuitPiece.CHEST, 0.72, -0.36),
	RIGHT_GLOVE(SuitPiece.CHEST, 0.48, 0.38),
	LEFT_GLOVE(SuitPiece.CHEST, 0.48, -0.38),
	HELMET(SuitPiece.HELMET, 0.9, 0);

	private final SuitPiece piece;
	private final double height;
	private final double side;

	SuitPart(SuitPiece piece, double height, double side) {
		this.piece = piece;
		this.height = height;
		this.side = side;
	}

	/** The armour piece it belongs to. */
	public SuitPiece piece() {
		return piece;
	}

	/** Its share of the chestplate; 0 for the parts that are a piece of their own. */
	public int bit() {
		return piece == SuitPiece.CHEST ? 1 << (ordinal() - TORSO.ordinal()) : 0;
	}

	/** Where it sits on that body. */
	public Vec3 place(Player player) {
		Vec3 ahead = Vec3.directionFromRotation(0f, player.yBodyRot);
		return player.position().add(new Vec3(-ahead.z, 0, ahead.x).scale(side * player.getScale())).add(0, player.getBbHeight() * height, 0);
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}
}
