package com.mcumod.client.render;

import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.PlateSequence.Plate;
import com.mcumod.core.suit.PodRig;
import com.mcumod.core.suit.PodRig.Group;
import com.mcumod.core.suit.PodRig.Holder;
import com.mcumod.core.suit.PodRig.Shell;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;

/**
 * Everything the Mark VII pod is made of, ready to be drawn where {@link PodRig} has it: the closed model of the suit cut along its hinges, as
 * for the suits one steps into ({@link SuitCut}, {@link OpenSuitModel}), and the pod and its arms of tools/gen_pod.py. In the hold, and once
 * all of it has shut, there is no telling it from the armour as it is worn, since those are its very faces.
 */
final class PodPlates {

	/** What a part is painted with. */
	enum Skin {
		SUIT, LINING, POD
	}

	interface Out {
		/** @param piece null for the pod itself @param at of that part, in blocks; its own pose comes on top */
		void draw(Skin skin, SuitPiece piece, ModelPart part, Matrix4f at);
	}

	private static final String MODEL = "mark7_pod";
	private static final Map<SuitPiece, String> SLOTS = new EnumMap<>(Map.of(SuitPiece.HELMET, "head", SuitPiece.CHEST, "chest", SuitPiece.LEGS, "legs", SuitPiece.BOOTS, "feet"));

	private final Map<SuitPiece, OpenSuitModel> suit = new EnumMap<>(SuitPiece.class);
	private final OpenSuitModel lining = new OpenSuitModel(SuitCut.lining(SuitModelLoader.loadLining().bakeRoot(), false), true);
	private final Map<Shell, ModelPart> shells = new EnumMap<>(Shell.class);
	private final ModelPart bone = load("bone"), fore = load("fore"), joint = load("joint"), claw = load("claw"), rail = load("rail"), tube = load("tube"), rod = load("rod");

	PodPlates() {
		SLOTS.forEach((piece, slot) -> suit.put(piece, new OpenSuitModel(SuitCut.open(SuitModelLoader.load("mark7", slot).bakeRoot(), piece == SuitPiece.BOOTS, false), false)));
		for (Shell shell : Shell.values()) shells.put(shell, load(shell.name().toLowerCase(Locale.ROOT)));
	}

	private static ModelPart load(String group) {
		return SuitModelLoader.loadShip(MODEL, group).bakeRoot();
	}

	/** @param worn what of the suit is drawn too once it is shut: the game does not have it on them yet, or no more @param limb where each limb of its owner is, in pixels */
	void draw(float t, PodRig.Load load, Set<SuitPiece> worn, Function<Limb, Matrix4f> limb, Out out) {
		Set<SuitPiece> pieces = load.pieces();
		if (t > PodSequence.DOORS) {
			float[] open = PodSequence.open(t), belt = open.clone();
			// What is around the hips shuts with the torso, which is over it.
			belt[Plate.RIGHT_LEG.ordinal()] = open[Plate.RIGHT_DOOR.ordinal()];
			belt[Plate.LEFT_LEG.ordinal()] = open[Plate.LEFT_DOOR.ordinal()];
			for (SuitPiece piece : t > PodSequence.LENGTH ? worn : pieces) {
				OpenSuitModel model = suit.get(piece);
				if (piece == SuitPiece.LEGS) {
					suit(Skin.SUIT, piece, model, belt, load, EnumSet.of(Group.TORSO), t, limb, out);
					suit(Skin.SUIT, piece, model, open, load, EnumSet.complementOf(EnumSet.of(Group.TORSO)), t, limb, out);
				} else {
					suit(Skin.SUIT, piece, model, open, load, EnumSet.allOf(Group.class), t, limb, out);
				}
				if (t < PodSequence.LENGTH) suit(Skin.LINING, piece, lining, open, load, EnumSet.allOf(Group.class), t, limb, out);
			}
			if (PodRig.isRailSeen(t, load)) draw(rail, PodRig.rail(t, limb, load), out);
		}
		if (PodRig.isOpen(t)) for (Holder holder : Holder.values()) {
			arm(PodRig.arm(holder, t, limb, load), out);
		}
		if (t >= PodSequence.GONE) return;
		for (Shell shell : Shell.values()) draw(shells.get(shell), PodRig.place(shell, t, limb.apply(Limb.BODY), load), out);
		for (int side = -1; side <= 1; side += 2) {
			Matrix4f[] strut = PodRig.strut(side, t, limb.apply(Limb.BODY), load);
			draw(tube, strut[0], out);
			draw(rod, strut[1], out);
		}
	}

	void arm(PodRig.Arm arm, Out out) {
		draw(bone, arm.bone(), out);
		draw(fore, arm.fore(), out);
		draw(joint, arm.shoulder(), out);
		draw(joint, arm.elbow(), out);
		draw(claw, arm.claw(), out);
	}

	private static void draw(ModelPart part, Matrix4f at, Out out) {
		out.draw(Skin.POD, null, part, blocks(at));
	}

	/** The groups that piece has, each as open as it is then. */
	private static void suit(Skin skin, SuitPiece piece, OpenSuitModel model, float[] open, PodRig.Load load, Set<Group> some, float t, Function<Limb, Matrix4f> limb, Out out) {
		Set<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		for (SuitPart part : SuitPart.values()) if (part.piece() == piece) parts.add(part);
		model.resetPose();
		model.pose(parts, open, 0f, true, !load.pieces().contains(SuitPiece.BOOTS));
		for (Group group : some) {
			ModelPart part = model.root().getChild(group.limb.name().toLowerCase(Locale.ROOT));
			if (!part.visible) continue;
			if (part.hasChild(OpenSuitModel.UPPER)) part = part.getChild(group.end ? OpenSuitModel.LOWER : OpenSuitModel.UPPER);
			PoseStack pose = new PoseStack();
			pose.mulPose(blocks(PodRig.place(group, t, limb, load)));
			OpenSuitModel.eachGroup(part, pose, (hung, visor) -> {
				for (int i = 0; i < 64; i++) if (hung.hasChild("box" + i)) out.draw(skin, piece, hung.getChild("box" + i), new Matrix4f(pose.last().pose()));
			});
		}
	}

	/** The same matrix, whose lengths were in pixels, as the game wants it. */
	static Matrix4f blocks(Matrix4f pixels) {
		Matrix4f m = new Matrix4f(pixels);
		return m.setTranslation(m.m30() / 16f, m.m31() / 16f, m.m32() / 16f);
	}
}
