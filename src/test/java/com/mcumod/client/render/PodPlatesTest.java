package com.mcumod.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.client.render.PodPictures.Face;
import com.mcumod.client.render.PodPlates.Skin;
import com.mcumod.core.suit.CaseRig.Limb;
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
		plates.draw(t, PodPictures.load(pieces), limb -> PodPictures.limb(limb, t), (skin, piece, part, at) -> faces.addAll(PodPictures.faces(skin, part, at)));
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
			assertTrue(drawn.stream().allMatch(face -> face.skin() == Skin.SUIT), "nothing but the suit");
			assertEquals(area(closed), area(drawn), area(closed) * 1e-3f, piece + ": all of it");
			for (Face face : drawn) for (float[] v : face.at()) assertTrue(closed.stream().anyMatch(one -> isOn(v, face, one)), piece + ": a corner that the worn suit does not have there");
		}
	}

	/** The hull, the arms and the rails go when they cannot be seen any more: all of them is in the torso, or in the helmet above it. */
	@Test
	void whatIsLeftOfThePodIsInsideTheSuitWhenItGoes() {
		for (float t = 0f; t < PodSequence.LENGTH; t += 0.02f) {
			Matrix4f back = PodPictures.limb(Limb.BODY, t).invert();
			List<Face> now = pod(t), then = pod(t + 0.02f);
			if (then.size() >= now.size()) continue;
			for (Face face : now) {
				if (then.stream().anyMatch(one -> corner(one.at()[0]).distance(corner(face.at()[0])) < 0.5f && one.at()[0][3] == face.at()[0][3] && one.at()[0][4] == face.at()[0][4])) continue;
				for (float[] v : face.at()) assertTrue(isInside(back.transformPosition(corner(v))), "gone at " + t + " while still seen at " + corner(v));
			}
		}
	}

	/** In the torso of the closed suit, or in its helmet. */
	private static boolean isInside(Vector3f p) {
		return Math.abs(p.x) < 4.45f && p.y > -0.3f && p.y < 12.3f && Math.abs(p.z) < 2.5f || Math.abs(p.x) < 4.4f && p.y > -8f && p.y < 0.5f && Math.abs(p.z) < 4.4f;
	}

	private List<Face> pod(float t) {
		return faces(t, EnumSet.allOf(SuitPiece.class)).stream().filter(face -> face.skin() == Skin.POD).toList();
	}

	/** On somebody who stands, whose feet are 24 pixels below their neck: nothing goes through the ground. */
	@Test
	void itStaysAboveTheGround() {
		for (Set<SuitPiece> pieces : List.of(EnumSet.allOf(SuitPiece.class), EnumSet.of(SuitPiece.HELMET, SuitPiece.LEGS, SuitPiece.BOOTS))) {
			for (float t = 0f; t <= PodSequence.LENGTH; t += 0.25f) for (Face face : faces(t, pieces)) for (float[] v : face.at()) {
				assertTrue(v[1] < 24.6f, face.skin() + " at " + t + ": " + v[1]);
			}
		}
	}

	/** Without a breastplate there is no back to go into: nothing of the pod is ever in the body, it takes its arms back and goes, far. */
	@Test
	void withoutABreastplateTheHullStaysBehindThenGoes() {
		Set<SuitPiece> pieces = EnumSet.of(SuitPiece.HELMET, SuitPiece.LEGS, SuitPiece.BOOTS);
		for (float t = PodSequence.BACK; t < PodSequence.LENGTH; t += 0.25f) for (Face face : faces(t, pieces)) {
			if (face.skin() != Skin.POD) continue;
			for (float[] v : face.at()) assertTrue(!isInside(corner(v).add(0f, 0f, 0.3f)), "in the body at " + t + ": " + corner(v));
		}
		List<Face> last = faces(PodSequence.LENGTH - 0.05f, pieces).stream().filter(face -> face.skin() == Skin.POD).toList();
		assertTrue(!last.isEmpty() && last.stream().allMatch(face -> face.at()[0][1] < -250f), "the whole of it is some fifteen blocks up as it is last seen");
		assertTrue(faces(PodSequence.LENGTH, pieces).stream().allMatch(face -> face.skin() == Skin.SUIT));
	}

	/**
	 * Two surfaces at the same place that look the same way flicker. What moves may cross at one instant, but no two stay together, unless the
	 * back hides them. Those the open or closed suit has between its own plates are its own.
	 */
	@Test
	void thePodFightsWithNothing() {
		Set<Long> before = Set.of();
		int count = 0;
		for (float t = 0f; t <= PodSequence.LENGTH; t += 0.25f) {
			List<Face> all = faces(t, EnumSet.allOf(SuitPiece.class));
			Set<Long> now = new HashSet<>();
			for (int i = 0; i < all.size(); i++) for (int j = i + 1; j < all.size(); j++) {
				Face a = all.get(i), b = all.get(j);
				if (a.skin() != Skin.POD && b.skin() != Skin.POD || a.normal().dot(b.normal()) < 0.9999f) continue;
				if (Math.abs(corner(a.at()[0]).sub(corner(b.at()[0])).dot(a.normal())) > 0.004f || apart(a, b)) continue;
				if (t > PodSequence.BACK && (isHidden(a) || isHidden(b))) continue;
				now.add((long) i << 32 | j);
				assertTrue(all.size() != count || !before.contains((long) i << 32 | j), "at " + t + ", around " + corner(a.at()[0]) + " and " + corner(b.at()[0]));
			}
			before = now;
			count = all.size();
		}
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

	/** Not a check: what tools/preview_pod.py draws, every tick and the moments of its sheet. */
	@Test
	@EnabledIfEnvironmentVariable(named = "MCU_POD_PICTURES", matches = "1")
	void pictures() throws IOException {
		float[] all = new float[PodSequence.LENGTH + 3];
		for (int i = 0; i < all.length - 2; i++) all[i] = i;
		all[all.length - 2] = 21.5f;
		all[all.length - 1] = 26.5f;
		PodPictures.write(Path.of("build", "mark7"), all);
	}
}
