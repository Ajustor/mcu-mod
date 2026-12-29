package com.mcumod.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.client.render.PodPictures.Face;
import com.mcumod.client.render.PodPlates.Skin;
import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.PodRig;
import com.mcumod.core.suit.PodRig.Shell;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.core.suit.SuitPiece;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** What is really drawn of the Mark VII's arrival, face by face. */
class PodPlatesTest {

	private final PodPlates plates = new PodPlates();

	private List<Face> faces(float t, Set<SuitPiece> pieces) {
		List<Face> faces = new ArrayList<>();
		plates.draw(t, PodPictures.load(pieces), Set.of(), limb -> PodPictures.limb(limb, t), (skin, piece, part, at) -> faces.addAll(PodPictures.faces(skin, part, at)));
		return faces;
	}

	private static Vector3f corner(float[] v) {
		return new Vector3f(v[0], v[1], v[2]);
	}

	private static float area(List<Face> faces) {
		float all = 0f;
		for (Face face : faces) for (int i = 1; i + 1 < face.at().length; i++) {
			Vector3f a = corner(face.at()[0]);
			all += corner(face.at()[i]).sub(a).cross(corner(face.at()[i + 1]).sub(a)).length() / 2f;
		}
		return all;
	}

	/** The colour of the closed model there is that of the plate: the same place on the same face, with the same pixels. */
	private static boolean isOn(float[] v, Face plate, Face closed) {
		if (plate.normal().dot(closed.normal()) < 0.999f) return false;
		Vector3f from = corner(closed.at()[0]), a = corner(closed.at()[1]).sub(from), b = corner(closed.at()[3]).sub(from), p = corner(v).sub(from);
		if (Math.abs(p.dot(closed.normal())) > 0.01f) return false;
		float s = p.dot(a) / a.lengthSquared(), r = p.dot(b) / b.lengthSquared();
		if (s < -0.01f || s > 1.01f || r < -0.01f || r > 1.01f) return false;
		for (int k = 3; k < 5; k++) if (Math.abs(closed.at()[0][k] + s * (closed.at()[1][k] - closed.at()[0][k]) + r * (closed.at()[3][k] - closed.at()[0][k]) - v[k]) > 0.002f) return false;
		return true;
	}

	@Test
	void theLastFrameIsTheSuitAsItIsWorn() {
		float end = PodSequence.LENGTH;
		for (SuitPiece piece : SuitPiece.values()) {
			String slot = switch (piece) {
				case HELMET -> "head";
				case CHEST -> "chest";
				case LEGS -> "legs";
				case BOOTS -> "feet";
			};
			ModelPart root = SuitModelLoader.load("mark7", slot).bakeRoot();
			List<Face> closed = new ArrayList<>();
			for (Limb limb : Limb.values()) {
				if (limb == Limb.CASE) continue;
				ModelPart part = root.getChild(limb.name().toLowerCase(Locale.ROOT));
				for (int i = 0; part.hasChild("box" + i); i++) closed.addAll(PodPictures.faces(Skin.SUIT, part.getChild("box" + i), PodPlates.blocks(PodPictures.limb(limb, end))));
			}
			// On its own, a pair of leggings has its shins as well.
			List<Face> drawn = faces(end, EnumSet.of(piece));
			drawn.removeIf(face -> face.skin() == Skin.POD); // which goes on its own
			assertTrue(drawn.stream().allMatch(face -> face.skin() == Skin.SUIT), "nothing but the suit");
			assertEquals(area(closed), area(drawn), area(closed) * 1e-3f, piece + ": all of it");
			for (Face face : drawn) for (float[] v : face.at()) assertTrue(closed.stream().anyMatch(one -> isOn(v, face, one)), piece + ": a corner that the worn suit does not have there");
		}
	}

	/** The pod is a container: shut, it has the whole suit at its full size in its hold, and its arms, and nothing sticks out of it. */
	@Test
	void theShutPodHoldsTheWholeSuit() {
		for (Set<SuitPiece> pieces : SOME) for (float t : new float[]{PodSequence.DOORS + 0.01f, PodSequence.LEAVES - 0.01f}) {
			Matrix4f pod = PodRig.place(Shell.HULL, t, PodPictures.limb(Limb.BODY, t), PodPictures.load(pieces)).invert();
			List<Face> shut = faces(0f, pieces), now = faces(t, pieces);
			int inside = 0;
			for (Face face : now.subList(0, now.size() - shut.size())) {
				if (t > PodSequence.THERE && face.skin() != Skin.POD) continue; // the suit is on its owner
				inside++;
				for (float[] v : face.at()) {
					Vector3f p = pod.transformPosition(corner(v));
					assertTrue(isInHold(p), face.skin() + " sticks out of the pod at " + t + ": " + p);
				}
			}
			assertTrue(inside > 20, "all of it is there");
		}
		assertTrue(faces(PodSequence.DOORS, EnumSet.allOf(SuitPiece.class)).stream().allMatch(face -> face.skin() == Skin.POD), "nothing of it is drawn before the doors move");
	}

	/** Between the walls of tools/gen_pod.py: straight sides, then bevels, the front and the back. */
	private static boolean isInHold(Vector3f p) {
		float x = Math.abs(p.x), bevel = p.z < 0f ? -p.z : p.z + 0.5f;
		return x < 10.5f && x + bevel < 16.35f && bevel < 9.5f && p.y > PodRig.TOP - 0.5f && p.y < 25f;
	}

	/** Neither the suit on its way out, nor the arms, goes through the walls. */
	@Test
	void nothingGoesThroughTheWalls() {
		for (float t = PodSequence.DOORS + 0.1f; t < PodSequence.LEAVES; t += 0.1f) {
			Matrix4f pod = PodRig.place(Shell.HULL, t, PodPictures.limb(Limb.BODY, t), PodRig.Load.WHOLE).invert();
			List<Face> all = faces(t, EnumSet.allOf(SuitPiece.class));
			for (Face face : all.subList(0, all.size() - faces(0f, EnumSet.allOf(SuitPiece.class)).size())) for (float[] v : face.at()) {
				Vector3f p = pod.transformPosition(corner(v));
				if (p.z > -PodRig.HINGE + 0.2f) assertTrue(isInHold(p), face.skin() + " goes through the hull at " + t + ": " + p);
			}
		}
	}

	private static final List<Set<SuitPiece>> SOME = List.of(EnumSet.allOf(SuitPiece.class), EnumSet.of(SuitPiece.HELMET, SuitPiece.LEGS, SuitPiece.BOOTS), EnumSet.of(SuitPiece.CHEST), EnumSet.of(SuitPiece.BOOTS));

	/** In the torso of the closed suit, or in its helmet. */
	private static boolean isInside(Vector3f p) {
		return Math.abs(p.x) < 4.45f && p.y > -0.3f && p.y < 12.3f && Math.abs(p.z) < 2.5f || Math.abs(p.x) < 4.4f && p.y > -8f && p.y < 0.5f && Math.abs(p.z) < 4.4f;
	}

	/** On somebody who stands, whose feet are 24 pixels below their neck: nothing goes through the ground. */
	@Test
	void itStaysAboveTheGround() {
		for (Set<SuitPiece> pieces : SOME) {
			for (float t = 0f; t <= PodSequence.GONE; t += 0.25f) for (Face face : faces(t, pieces)) for (float[] v : face.at()) {
				assertTrue(v[1] < 24.6f, face.skin() + " at " + t + ": " + v[1]);
			}
		}
	}

	/** Never a part of the pod: it keeps its distance, is whole again as it leaves, and ends far up. */
	@Test
	void thePodStaysApartThenGoes() {
		int whole = faces(0f, EnumSet.allOf(SuitPiece.class)).size();
		for (float t = 0f; t < PodSequence.GONE; t += 0.25f) {
			List<Face> all = faces(t, EnumSet.allOf(SuitPiece.class));
			for (Face face : all.subList(all.size() - whole, all.size())) for (float[] v : face.at()) assertTrue(v[2] > 10f, "the pod itself comes no closer than half a block, at " + t + ": " + v[2]);
			if (t > PodSequence.LENGTH) assertEquals(whole, all.size(), "the armour is worn like any other");
		}
		assertTrue(faces(PodSequence.GONE - 0.01f, EnumSet.allOf(SuitPiece.class)).stream().allMatch(face -> face.at()[0][1] < -450f), "some thirty blocks up as it is last seen");
		assertTrue(faces(PodSequence.GONE, EnumSet.allOf(SuitPiece.class)).isEmpty());
	}

	/**
	 * Two surfaces at the same place that look the same way flicker. What moves may cross at one instant, but no two stay together, unless the
	 * back hides them. Those the open or closed suit has between its own plates are its own.
	 */
	@Test
	void thePodFightsWithNothing() {
		List<String> fights = new ArrayList<>();
		Set<Long> before = Set.of();
		int count = 0;
		for (float t = 0f; t < PodSequence.GONE; t += 0.25f) {
			List<Face> all = faces(t, EnumSet.allOf(SuitPiece.class));
			Set<Long> now = new HashSet<>();
			for (int i = 0; i < all.size(); i++) for (int j = i + 1; j < all.size(); j++) {
				Face a = all.get(i), b = all.get(j);
				if (a.skin() != Skin.POD && b.skin() != Skin.POD || a.normal().dot(b.normal()) < 0.9999f) continue;
				if (Math.abs(corner(a.at()[0]).sub(corner(b.at()[0])).dot(a.normal())) > 0.004f || apart(a, b)) continue;
				if (t > PodSequence.BACK && (isHidden(a) || isHidden(b))) continue;
				now.add((long) i << 32 | j);
				if (all.size() == count && before.contains((long) i << 32 | j)) fights.add("at " + t + ", " + a.skin() + " and " + b.skin() + " facing " + a.normal() + " around " + corner(a.at()[0]) + " and " + corner(b.at()[0]));
			}
			before = now;
			count = all.size();
		}
		assertTrue(fights.isEmpty(), fights.size() + "\n" + String.join("\n", fights.subList(0, Math.min(20, fights.size()))));
	}

	private static boolean isHidden(Face face) {
		for (float[] v : face.at()) if (!isInside(corner(v))) return false;
		return true;
	}

	private static boolean apart(Face a, Face b) {
		for (Face one : new Face[]{a, b}) for (int i = 0; i < one.at().length; i++) {
			Vector3f across = corner(one.at()[(i + 1) % one.at().length]).sub(corner(one.at()[i])).cross(one.normal());
			if (across.length() < 1e-3f) continue;
			across.normalize();
			float[] first = reach(a, across), second = reach(b, across);
			if (first[1] < second[0] + 0.05f || second[1] < first[0] + 0.05f) return true;
		}
		return false;
	}

	private static float[] reach(Face face, Vector3f along) {
		float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
		for (float[] v : face.at()) {
			float p = corner(v).dot(along);
			low = Math.min(low, p);
			high = Math.max(high, p);
		}
		return new float[]{low, high};
	}

	/** Not a check: what tools/preview_pod.py draws, every tick. */
	@Test
	@EnabledIfEnvironmentVariable(named = "MCU_POD_PICTURES", matches = "1")
	void pictures() throws IOException {
		float[] all = new float[PodSequence.GONE + 1];
		for (int i = 0; i < all.length; i++) all[i] = i;
		PodPictures.write(Path.of("build", "mark7"), all);
	}
}
