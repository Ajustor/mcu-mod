package com.mcumod.client.render;

import com.mcumod.core.suit.PlateSequence.Plate;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.BiConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/**
 * One slot of a suit cut into what stays and what hangs on hinges ({@link SuitCut}): the mask and the nape of the helmet, two
 * doors on the chest, the shells of the arms and of the legs. The same model at any opening, for as many of its parts as are asked for: all
 * that changes is in the {@link Opening}, since it is only drawn later.
 */
final class OpenSuitModel extends Model<OpenSuitModel.Opening> {

	static final String SHELL = "shell", VISOR = "visor", NAPE = "nape", RIGHT = "right_door", LEFT = "left_door", UPPER = "upper", LOWER = "lower", FRONT = "front", BACK = "back";
	/** How far each goes, in radians. */
	private static final float UP = 1.22f, BEHIND = 1.05f, WIDE = 1.75f, SHELLS = 1.95f;
	/** Pixels the mask is pushed out before it goes over the brow, then above it; the doors, not to rub on the arms. */
	private static final float CLEAR = 1.5f, ABOVE = 1.1f, OUT = 0.9f;

	/**
	 * @param wearer how the body is held: its limbs are followed. Null for an arm on the screen, already in its place
	 * @param parts  what is drawn of the piece
	 * @param open   by {@link Plate}, 0 shut to 1 wide open
	 * @param hand   where the arm is then, or null
	 * @param spread how far arms and legs are held apart for somebody to step in
	 * @param toes   the boots open in front, for whoever steps in or has them brought from behind, and not at the heel
	 * @param shins  of the legs: hidden when there is a boot around them
	 */
	record Opening(HumanoidModel<HumanoidRenderState> wearer, HumanoidRenderState state, Set<SuitPart> parts, float[] open, PartPose hand, float spread, boolean toes, boolean shins) {

		static Opening onHand(Set<SuitPart> parts, float[] open) {
			return new Opening(null, null, parts, open, PartPose.ZERO, 0f, false, false);
		}

		Opening of(Set<SuitPart> some) {
			return some.equals(parts) ? this : new Opening(wearer, state, some, open, hand, spread, toes, shins);
		}
	}

	private final ModelPart head, body, rightArm, leftArm, rightLeg, leftLeg;
	private final boolean inside;

	/** @param inside it is what is seen inside, which a belt has none of */
	OpenSuitModel(ModelPart root, boolean inside) {
		super(root, RenderTypes::entityCutout);
		head = root.getChild("head");
		body = root.getChild("body");
		rightArm = root.getChild("right_arm");
		leftArm = root.getChild("left_arm");
		rightLeg = root.getChild("right_leg");
		leftLeg = root.getChild("left_leg");
		this.inside = inside;
	}

	@Override
	public void setupAnim(Opening o) {
		super.setupAnim(o);
		if (o.hand != null) {
			rightArm.loadPose(o.hand);
			leftArm.loadPose(o.hand);
			pose(o.parts, o.open, 0f, false, false);
			return;
		}
		HumanoidModel<HumanoidRenderState> wearer = o.wearer;
		wearer.setupAnim(o.state);
		head.loadPose(wearer.head.storePose());
		body.loadPose(wearer.body.storePose());
		rightArm.loadPose(wearer.rightArm.storePose());
		leftArm.loadPose(wearer.leftArm.storePose());
		rightLeg.loadPose(wearer.rightLeg.storePose());
		leftLeg.loadPose(wearer.leftLeg.storePose());
		pose(o.parts, o.open, o.spread, o.toes, o.shins);
	}

	/** For the arms of a gantry, which hold one limb of a piece at a time. @param right or left, or what else of that limb shuts first; other: the rest */
	ModelPart held(SuitPiece piece, GantryArms.Limb limb, boolean left, float right, float other) {
		float[] open = new float[Plate.values().length];
		for (Plate plate : Plate.values()) open[plate.ordinal()] = switch (plate) {
			case VISOR, LEFT_DOOR, RIGHT_CUFF, LEFT_CUFF, LEFT_LEG, LEFT_HEEL -> other;
			default -> right;
		};
		resetPose();
		Set<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		for (SuitPart part : SuitPart.values()) if (part.piece() == piece) parts.add(part);
		pose(parts, open, 0f, true, true);
		return switch (limb) {
			case HEAD -> head;
			case BODY -> body;
			case ARMS -> left ? leftArm : rightArm;
			case LEGS -> left ? leftLeg : rightLeg;
		};
	}

	static ModelPart limb(HumanoidModel<?> model, GantryArms.Limb limb, boolean left) {
		return switch (limb) {
			case HEAD -> model.head;
			case BODY -> model.body;
			case ARMS -> left ? model.leftArm : model.rightArm;
			case LEGS -> left ? model.leftLeg : model.rightLeg;
		};
	}

	/** What hangs from each hinge of a limb, the pose being there; and whether it is the mask. */
	static void eachGroup(ModelPart limb, PoseStack pose, BiConsumer<ModelPart, Boolean> what) {
		if (!limb.visible) return;
		for (String name : new String[]{SHELL, VISOR, NAPE, RIGHT, LEFT, FRONT, BACK, UPPER, LOWER}) {
			if (!limb.hasChild(name)) continue;
			ModelPart group = limb.getChild(name);
			if (!group.visible) continue;
			pose.pushPose();
			group.translateAndRotate(pose);
			if (name.equals(UPPER) || name.equals(LOWER)) eachGroup(group, pose, what);
			else what.accept(group, name.equals(VISOR));
			pose.popPose();
		}
	}

	/** Its plates alone, whatever the body does. */
	void pose(Set<SuitPart> parts, float[] open, float spread, boolean toes, boolean shins) {
		rightArm.zRot += 0.3f * spread;
		leftArm.zRot -= 0.3f * spread;
		rightLeg.zRot += 0.07f * spread;
		leftLeg.zRot -= 0.07f * spread;
		head.visible = parts.contains(SuitPart.HELMET);
		body.visible = parts.contains(SuitPart.TORSO) || !inside && parts.contains(SuitPart.LEGS);
		show(rightArm, parts.contains(SuitPart.RIGHT_ARM), parts.contains(SuitPart.RIGHT_GLOVE));
		show(leftArm, parts.contains(SuitPart.LEFT_ARM), parts.contains(SuitPart.LEFT_GLOVE));
		boolean legs = parts.contains(SuitPart.LEGS), under = parts.contains(SuitPart.BOOTS) || legs && shins;
		show(rightLeg, legs, under);
		show(leftLeg, legs, under);

		visor(head.getChild(VISOR), open[Plate.VISOR.ordinal()]);
		head.getChild(NAPE).xRot = BEHIND * open[Plate.NAPE.ordinal()];
		boolean belt = !parts.contains(SuitPart.TORSO);
		door(body.getChild(RIGHT), open[(belt ? Plate.RIGHT_LEG : Plate.RIGHT_DOOR).ordinal()], 1f);
		door(body.getChild(LEFT), open[(belt ? Plate.LEFT_LEG : Plate.LEFT_DOOR).ordinal()], -1f);
		rightArm.getChild(UPPER).getChild(FRONT).yRot = SHELLS * open[Plate.RIGHT_SLEEVE.ordinal()];
		leftArm.getChild(UPPER).getChild(FRONT).yRot = -SHELLS * open[Plate.LEFT_SLEEVE.ordinal()];
		rightArm.getChild(LOWER).getChild(FRONT).yRot = SHELLS * open[Plate.RIGHT_CUFF.ordinal()];
		leftArm.getChild(LOWER).getChild(FRONT).yRot = -SHELLS * open[Plate.LEFT_CUFF.ordinal()];
		rightLeg.getChild(UPPER).getChild(FRONT).yRot = SHELLS * open[Plate.RIGHT_LEG.ordinal()];
		leftLeg.getChild(UPPER).getChild(FRONT).yRot = -SHELLS * open[Plate.LEFT_LEG.ordinal()];
		// The same shells below the knee, for a leg or for a boot.
		boolean front = legs || toes;
		String moves = front ? FRONT : BACK;
		float way = front ? SHELLS : -SHELLS;
		rightLeg.getChild(LOWER).getChild(moves).yRot = way * open[(legs ? Plate.RIGHT_LEG : Plate.RIGHT_HEEL).ordinal()];
		leftLeg.getChild(LOWER).getChild(moves).yRot = -way * open[(legs ? Plate.LEFT_LEG : Plate.LEFT_HEEL).ordinal()];
	}

	private void show(ModelPart limb, boolean above, boolean under) {
		limb.visible = above || under;
		limb.getChild(UPPER).visible = above;
		limb.getChild(LOWER).visible = under;
	}

	/** Out of its frame, then up and over the brow. */
	private static void visor(ModelPart visor, float open) {
		float turn = -UP * open, out = CLEAR * Mth.sin(Math.min(1f, open) * Mth.PI) + ABOVE * open;
		visor.xRot = turn;
		visor.y += out * Mth.sin(turn);
		visor.z -= out * Mth.cos(turn);
	}

	/** What is fixed to the left door of a breastplate goes with it. The pose is that of the body. */
	static void onDoor(PoseStack pose, float open) {
		float x = SuitCut.HINGE / 16f, z = SuitCut.CHEST / 16f;
		pose.translate(x, 0f, z - OUT / 16f * Mth.sin(Math.min(1f, open) * Mth.HALF_PI));
		pose.rotateDegrees(Axis.YP, -WIDE * open * Mth.RAD_TO_DEG);
		pose.translate(-x, 0f, -z);
	}

	/** Forward by a little, then aside. */
	private static void door(ModelPart door, float open, float side) {
		door.yRot = side * WIDE * open;
		door.z -= OUT * Mth.sin(Math.min(1f, open) * Mth.HALF_PI);
	}
}
