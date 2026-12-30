package com.mcumod.client.render;

import com.mcumod.core.suit.LineRig;
import com.mcumod.core.suit.LineRig.Size;
import com.mcumod.core.suit.SuitPiece;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The plates of a suit on the production line, where {@link LineRig} has the piece that is made: the very boxes of the closed model, held apart
 * until the tool that is the nearest comes to them. Works for any suit that has a model.
 */
final class LinePlates {

	interface Out {
		/** @param at of that part, in blocks from the middle of the machine */
		void draw(SuitPiece piece, ModelPart part, Matrix4f at);
	}

	/** Blocks a plate is held out by, and how far it is tilted. */
	private static final float APART = 0.1f, TILT = 0.4f;
	private static final String[] LIMBS = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};

	/** @param touch the one that shuts it, or -1 for the shell the others are put on @param out of the limb, across */
	private record Plate(ModelPart box, Matrix4f limb, Vector3f middle, int touch, Vector3f out) {
	}

	final Size size;
	private final Map<SuitPiece, List<Plate>> plates = new EnumMap<>(SuitPiece.class);

	LinePlates(String id) {
		size = size(id);
		for (SuitPiece piece : SuitPiece.values()) plates.put(piece, plates(SuitModelLoader.load(id, PlatformPlates.slot(piece)).bakeRoot(), size.of(piece)));
	}

	static Size size(String id) {
		return id.equals("mark44") ? Size.WIDE : Size.PLAIN;
	}

	private static List<Plate> plates(ModelPart root, LineRig.Form form) {
		List<Plate> all = new ArrayList<>();
		for (String name : LIMBS) {
			ModelPart limb = root.getChild(name);
			PartPose joint = limb.getInitialPose();
			Matrix4f at = new Matrix4f().translation(joint.x() / 16f, joint.y() / 16f, joint.z() / 16f);
			float axis = name.equals("right_arm") ? -1f : name.equals("left_arm") ? 1f : 0f;
			for (int i = 0; limb.hasChild("box" + i); i++) {
				ModelPart box = limb.getChild("box" + i);
				PartPose pose = box.getInitialPose();
				// As one stands: the right hand towards +x, up from the ground.
				Vector3f body = new Vector3f(-joint.x() - pose.x(), 24f - joint.y() - pose.y(), joint.z() + pose.z()), out = new Vector3f(pose.x() - axis, 0f, pose.z());
				all.add(new Plate(box, at, new Vector3f(pose.x(), pose.y(), pose.z()).div(16f), i == 0 ? -1 : nearest(form, body), out.length() < 0.6f ? out.zero() : out.normalize()));
			}
		}
		return all;
	}

	private static int nearest(LineRig.Form form, Vector3f middle) {
		int nearest = 0;
		float least = Float.MAX_VALUE;
		for (int i = 0; i < LineRig.TOUCHES; i++) {
			float[] at = form.touches()[i];
			float far = middle.distanceSquared(at[0], at[1], at[2]);
			if (far >= least) continue;
			least = far;
			nearest = i;
		}
		return nearest;
	}

	/** The piece that is made, at that tick of it; nothing as long as it is only hot metal. */
	void draw(SuitPiece piece, float t, Out out) {
		if (t < LineRig.DRAWN) return;
		Matrix4f place = LineRig.place(size, piece, t).mul(PlatformPlates.standing());
		for (Plate plate : plates.get(piece)) {
			Matrix4f at = new Matrix4f(place).mul(plate.limb);
			float open = plate.touch < 0 ? 0f : LineRig.open(plate.touch, t);
			if (open != 0f && plate.out.lengthSquared() > 0f) {
				// Straight out of the body, turned like a shutter.
				at.translate(new Vector3f(plate.out).mul(APART * open));
				at.rotateAround(new Quaternionf().rotationAxis(TILT * open, plate.out.z, 0f, -plate.out.x), plate.middle.x, plate.middle.y, plate.middle.z);
			}
			out.draw(piece, plate.box, at);
		}
	}

	/** One that is done, on the stand. */
	void standing(SuitPiece piece, Out out) {
		draw(piece, LineRig.PLACED, out);
	}
}
