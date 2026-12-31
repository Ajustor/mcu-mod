package com.mcumod.client.render;

import com.mcumod.core.suit.PlateSequence.Plate;
import com.mcumod.core.suit.PlatformRig;
import com.mcumod.core.suit.PlatformRig.Load;
import com.mcumod.core.suit.SuitFilm;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * The plates of a suit on the platform, where a {@link SuitFilm} has each load: the closed model cut along its hinges ({@link SuitCut},
 * {@link OpenSuitModel}), its boxes held apart until the tool comes to them. Once a load has shut, those are the very faces of the armour as
 * it is worn. Works for any suit that has a model.
 */
final class PlatformPlates {

	interface Out {
		/** @param lining what is seen inside, not the suit itself @param at of that part, in blocks from the middle of the floor */
		void draw(SuitPiece piece, boolean lining, ModelPart part, Matrix4f at);
	}

	private static final Map<SuitPiece, String> SLOTS = new EnumMap<>(Map.of(SuitPiece.HELMET, "head", SuitPiece.CHEST, "chest", SuitPiece.LEGS, "legs", SuitPiece.BOOTS, "feet"));
	/** Blocks a box is held out by, and how far it is tilted. */
	private static final float APART = 0.16f, TILT = 0.5f;

	private final Map<SuitPiece, OpenSuitModel> suit = new EnumMap<>(SuitPiece.class);
	private final OpenSuitModel lining;

	/** The boxes that turn with the mask. */
	private final Set<ModelPart> visors = Collections.newSetFromMap(new IdentityHashMap<>());

	private final SuitFilm film;

	PlatformPlates(String id, boolean brow) {
		this(id, brow, SuitFilm.PLATFORM);
	}

	/** @param brow see {@link SuitCut} */
	PlatformPlates(String id, boolean brow, SuitFilm film) {
		this.film = film;
		lining = new OpenSuitModel(SuitCut.lining(SuitModelLoader.loadLining().bakeRoot(), false, brow), true);
		SLOTS.forEach((piece, slot) -> suit.put(piece, new OpenSuitModel(SuitCut.open(SuitModelLoader.load(id, slot).bakeRoot(), piece == SuitPiece.BOOTS, false, brow), false)));
		OpenSuitModel.eachGroup(suit.get(SuitPiece.HELMET).root().getChild("head"), new PoseStack(), (hung, visor) -> {
			for (int i = 0; visor && i < 64; i++) if (hung.hasChild("box" + i)) visors.add(hung.getChild("box" + i));
		});
	}

	static String slot(SuitPiece piece) {
		return SLOTS.get(piece);
	}

	/** From the space of a humanoid model, in blocks, y down from the neck, to that of the platform. */
	static Matrix4f standing() {
		float size = PlatformRig.PIXEL * 16f;
		return new Matrix4f().translation(0f, 24f * PlatformRig.PIXEL, 0f).scale(-size, -size, size);
	}

	/** @param pieces those there are: of the others nothing is drawn */
	void draw(Load load, float t, Set<SuitPiece> pieces, Out out) {
		draw(load, t, pieces, false, out);
	}

	/** @param ownEyes seen by whoever puts it on: of a helmet around their head, only the mask that comes down */
	void draw(Load load, float t, Set<SuitPiece> pieces, boolean ownEyes, Out out) {
		if (ownEyes && load == Load.HELMET && t > (film == SuitFilm.PLATFORM ? load.there - 1f : film.there(load) - 0.1f)) {
			if (pieces.contains(SuitPiece.HELMET) && t < film.shut(load)) mask(t, out);
			return;
		}
		float[] open = open(load, t);
		switch (load) {
			case LEGS -> {
				for (SuitPiece piece : new SuitPiece[]{SuitPiece.BOOTS, SuitPiece.LEGS}) if (pieces.contains(piece)) for (String limb : new String[]{"right_leg", "left_leg", "body"}) {
					limb(load, piece, limb, open, !pieces.contains(SuitPiece.BOOTS), t, out);
				}
			}
			case TORSO -> chest(load, "body", open, pieces, t, out);
			case RIGHT_ARM -> chest(load, "right_arm", open, pieces, t, out);
			case LEFT_ARM -> chest(load, "left_arm", open, pieces, t, out);
			case HELMET -> {
				if (pieces.contains(SuitPiece.HELMET)) limb(load, SuitPiece.HELMET, "head", open, false, t, out);
			}
		}
	}

	private void mask(float t, Out out) {
		Out masks = (piece, lining, part, at) -> {
			if (visors.contains(part)) out.draw(piece, lining, part, at);
		};
		limb(suit.get(SuitPiece.HELMET), false, Load.HELMET, SuitPiece.HELMET, "head", open(Load.HELMET, t), false, t, masks);
	}

	private void chest(Load load, String limb, float[] open, Set<SuitPiece> pieces, float t, Out out) {
		if (pieces.contains(SuitPiece.CHEST)) limb(load, SuitPiece.CHEST, limb, open, false, t, out);
	}

	/** Each hinge shuts with the plate the tool is on at that time. */
	float[] open(Load load, float t) {
		float[] open = new float[Plate.values().length];
		for (Plate plate : Plate.values()) {
			int at = switch (plate) {
				case RIGHT_HEEL -> load == Load.LEGS ? 0 : -1;
				case RIGHT_LEG -> load == Load.LEGS ? 2 : -1;
				case LEFT_LEG -> load == Load.LEGS ? 3 : -1;
				case LEFT_HEEL -> load == Load.LEGS ? 5 : -1;
				case RIGHT_DOOR -> load == Load.TORSO ? 1 : -1;
				case LEFT_DOOR -> load == Load.TORSO ? 3 : -1;
				case RIGHT_SLEEVE -> load == Load.RIGHT_ARM ? 0 : -1;
				case RIGHT_CUFF -> load == Load.RIGHT_ARM ? 2 : -1;
				case LEFT_SLEEVE -> load == Load.LEFT_ARM ? 0 : -1;
				case LEFT_CUFF -> load == Load.LEFT_ARM ? 2 : -1;
				case NAPE -> load == Load.HELMET ? 0 : -1;
				case VISOR -> load == Load.HELMET ? 2 : -1;
			};
			if (at >= 0) open[plate.ordinal()] = film.open(load, at, t);
		}
		return open;
	}

	private void limb(Load load, SuitPiece piece, String limb, float[] open, boolean shins, float t, Out out) {
		limb(suit.get(piece), false, load, piece, limb, open, shins, t, out);
		if (t > film.taken(load) && t < film.shut(load)) limb(lining, true, load, piece, limb, open, shins, t, out);
	}

	private void limb(OpenSuitModel model, boolean inside, Load load, SuitPiece piece, String name, float[] open, boolean shins, float t, Out out) {
		Set<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		for (SuitPart part : SuitPart.values()) if (part.piece() == piece) parts.add(part);
		model.resetPose();
		model.pose(parts, open, 0f, true, shins);
		ModelPart limb = model.root().getChild(name);
		PartPose joint = limb.getInitialPose();
		PoseStack pose = new PoseStack();
		pose.mulPose(film.place(load, name, t).mul(standing()).translate(joint.x() / 16f, joint.y() / 16f, joint.z() / 16f));
		int[] boxes = {0};
		OpenSuitModel.eachGroup(limb, pose, (hung, visor) -> {
			for (int i = 0; i < 64; i++) if (hung.hasChild("box" + i)) boxes[0] = Math.max(boxes[0], i + 1);
		});
		float middle = name.equals("right_arm") ? -1f : name.equals("left_arm") ? 1f : 0f;
		OpenSuitModel.eachGroup(limb, pose, (hung, visor) -> {
			for (int i = 0; i < 64; i++) {
				if (!hung.hasChild("box" + i)) continue;
				ModelPart box = hung.getChild("box" + i);
				// The shell itself, the first box, only turns on its hinges.
				float loose = inside || i == 0 ? 0f : film.loose(load, i * load.plates / boxes[0], t);
				pose.pushPose();
				if (load == Load.TORSO) loose *= 0.4f; // there are arms on both sides of it
				if (loose != 0f) apart(pose, box, hung, middle, loose);
				out.draw(piece, inside, box, new Matrix4f(pose.last().pose()));
				pose.popPose();
			}
		});
	}

	/** Straight out of the body, turned like a shutter. */
	private static void apart(PoseStack pose, ModelPart box, ModelPart hung, float middle, float loose) {
		PartPose at = box.getInitialPose(), hinge = hung.getInitialPose();
		float x = at.x() / 16f, y = at.y() / 16f, z = at.z() / 16f, outX = x + (hinge.x() - middle) / 16f, outZ = z + hinge.z() / 16f, far = Mth.sqrt(outX * outX + outZ * outZ);
		if (far < 0.04f) return;
		pose.translate(outX / far * APART * loose, 0f, outZ / far * APART * loose);
		pose.rotateAround(new Quaternionf().rotationAxis(TILT * loose, outZ / far, 0f, -outX / far), x, y, z);
	}
}
