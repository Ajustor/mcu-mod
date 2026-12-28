package com.mcumod.core.suit;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.world.entity.LivingEntity;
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

	/** A whole suit. */
	public static final Set<SuitPart> ALL = Collections.unmodifiableSet(EnumSet.allOf(SuitPart.class));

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
		return place(player.position(), player.yBodyRot, player.getBbHeight(), player.getScale());
	}

	/** Where it sits on a body that stands there. */
	public Vec3 place(Vec3 feet, float yaw, double tall, double scale) {
		Vec3 ahead = Vec3.directionFromRotation(0f, yaw);
		return feet.add(new Vec3(-ahead.z, 0, ahead.x).scale(side * scale)).add(0, tall * height, 0);
	}

	/** The way it is turned on that body: a helmet looks where the head does. */
	public float turned(LivingEntity body) {
		return this == HELMET ? body.yHeadRot : body.yBodyRot;
	}

	/** The side it is put on from: its own, or the front when there is something around the body. */
	public Vec3 out(float yaw, boolean free) {
		if (this == HELMET) return new Vec3(0, 1, 0);
		Vec3 ahead = Vec3.directionFromRotation(0f, yaw);
		return side == 0 || !free ? ahead : new Vec3(-ahead.z, 0, ahead.x).scale(Math.signum(side));
	}

	/** The side of a body it comes from to close on it: its plates open on the other side, but for a boot, which opens at the heel. */
	public Vec3 from(float yaw) {
		return this == HELMET ? new Vec3(0, 1, 0) : Vec3.directionFromRotation(0f, yaw).scale(this == BOOTS ? 1 : -1);
	}

	/** Which way it goes round a body: those of the middle do not all go the same way. */
	public boolean isLeft() {
		return side < 0 || this == LEGS;
	}

	/** Some of them in one number, a bit each. */
	public static int mask(Collection<SuitPart> parts) {
		int mask = 0;
		for (SuitPart part : parts) mask |= 1 << part.ordinal();
		return mask;
	}

	/** The other way round. */
	public static Set<SuitPart> of(int mask) {
		EnumSet<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		for (SuitPart part : values()) if ((mask >> part.ordinal() & 1) != 0) parts.add(part);
		return parts;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}
}
