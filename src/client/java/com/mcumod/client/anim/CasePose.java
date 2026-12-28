package com.mcumod.client.anim;

import com.mcumod.client.render.McuRenderData;
import com.mcumod.core.suit.CaseRig;
import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.CaseSequence;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Set;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How whoever puts on the Mark V, or stores it, holds themselves, see {@link CaseSequence}. */
public final class CasePose {

	/** How far the arms are raised for the plates to run along them. */
	private static final float WIDE = 1.35f;
	/** What the hands hold: the sides of the case, or its handle. */
	private static final Vector3f HANDLE = new Vector3f(0f, -5.4f, 0f);
	private static final float SIDES = CaseRig.WIDE + 1f;

	/** One player, on one frame. */
	public static final class Frame {
		/** Of {@link CaseSequence}. */
		public final float t;
		public final boolean storing;
		/** The hand the case is in when it is a case, or null if it is in none. */
		public final HumanoidArm hand;
		/** What there is of the suit, and what of it is enchanted. */
		public final Set<SuitPiece> pieces, foil;
		/** Where that hand had the case, once the body has been posed; null for a case that comes from the back. */
		private Matrix4f held;
		private Matrix4f body = new Matrix4f();

		public Frame(float t, boolean storing, HumanoidArm hand, Set<SuitPiece> pieces, Set<SuitPiece> foil) {
			this.t = t;
			this.storing = storing;
			this.hand = hand;
			this.pieces = pieces;
			this.foil = foil;
		}

		/** What the plates are, or are about to close over, is not drawn a second time; nor what the hands had. */
		public void strip(AvatarRenderState state) {
			if (hides(SuitPiece.HELMET, state.headEquipment)) state.headEquipment = ItemStack.EMPTY;
			if (hides(SuitPiece.CHEST, state.chestEquipment)) state.chestEquipment = ItemStack.EMPTY;
			if (hides(SuitPiece.LEGS, state.legsEquipment)) state.legsEquipment = ItemStack.EMPTY;
			if (hides(SuitPiece.BOOTS, state.feetEquipment)) state.feetEquipment = ItemStack.EMPTY;
			state.rightHandItemState.clear();
			state.leftHandItemState.clear();
			state.setData(McuRenderData.PLATES, null);
			state.setData(McuRenderData.LEAVING, List.of());
		}

		private boolean hides(SuitPiece piece, ItemStack worn) {
			return pieces.contains(piece) && (t >= CaseSequence.covers(piece) || worn.getItem() instanceof MarkSuitPieceItem suit && suit.suit() == Phase1Suits.MARK_V);
		}

		/** In one's own eyes: that hand hangs down. */
		public Frame hanging() {
			if (hand != null) held = new Matrix4f().translation(hand == HumanoidArm.RIGHT ? -5f : 5f, 2f, 0f).rotateX(-0.3f).mul(inHand(hand));
			return this;
		}

		/** Where the case is, in the space of the body, in pixels. */
		public Matrix4f suitcase() {
			return CaseRig.suitcase(t, held, body);
		}
	}

	private CasePose() {
	}

	/** Last word on the limbs, after everything else. */
	public static void apply(HumanoidModel<?> model, AvatarRenderState state, Frame frame) {
		if (frame.hand != null && frame.held == null) {
			PoseStack pose = new PoseStack();
			hold(model, state, frame.hand, pose);
			frame.held = pixels(pose.last().pose()).mul(inHand(frame.hand));
		}
		pose(model, frame);
	}

	@SuppressWarnings("unchecked")
	private static <S extends AvatarRenderState> void hold(HumanoidModel<?> model, S state, HumanoidArm arm, PoseStack pose) {
		((HumanoidModel<S>) model).translateToHand(state, arm, pose);
	}

	/** The same matrix with its lengths in pixels. */
	static Matrix4f pixels(Matrix4f blocks) {
		Matrix4f m = new Matrix4f(blocks);
		return m.setTranslation(m.m30() * 16f, m.m31() * 16f, m.m32() * 16f);
	}

	/** From an arm to the case it carries: what the game does for any item, then what its model says. */
	static Matrix4f inHand(HumanoidArm arm) {
		float side = arm == HumanoidArm.RIGHT ? 1f : -1f;
		return new Matrix4f().rotateX(-Mth.HALF_PI).rotateY(Mth.PI).translate(side, 2f, -10f)
				.translate(0f, -4.5f, 1f).rotateY(side * Mth.HALF_PI).translate(0f, -0.85f, 0f).rotateX(Mth.PI);
	}

	static void pose(HumanoidModel<?> model, Frame frame) {
		float t = frame.t, held = CaseSequence.held(t), bend = CaseSequence.bend(t);
		model.head.yRot = Mth.clamp(model.head.yRot, -1.3f, 1.3f);
		bend(model.head, bend);
		bend(model.body, bend);
		model.body.xRot += bend;
		frame.body = of(model.body);
		bend(model.rightArm, bend);
		bend(model.leftArm, bend);
		for (ModelPart leg : new ModelPart[]{model.rightLeg, model.leftLeg}) {
			leg.xRot = Mth.lerp(held, leg.xRot, leg == model.rightLeg ? -CaseSequence.leg(t) : 0f);
			leg.yRot = Mth.lerp(held, leg.yRot, 0f);
			leg.zRot = Mth.lerp(held, leg.zRot, 0f);
		}
		Matrix4f suitcase = frame.suitcase();
		arm(model.rightArm, suitcase, frame, HumanoidArm.RIGHT);
		arm(model.leftArm, suitcase, frame, HumanoidArm.LEFT);
	}

	/** Around the hips, forward. */
	private static void bend(ModelPart part, float by) {
		float up = 12f - part.y, z = part.z, cos = Mth.cos(by), sin = Mth.sin(by);
		part.y = 12f - up * cos - z * sin;
		part.z = z * cos - up * sin;
	}

	/** Where a limb is, in pixels. */
	public static Matrix4f of(ModelPart part) {
		return new Matrix4f().translation(part.x, part.y, part.z).rotateZYX(part.zRot, part.yRot, part.xRot);
	}

	/** The helmet comes out of the collar, then goes with the head. */
	public static Matrix4f limb(HumanoidModel<?> model, Limb limb, Frame frame) {
		return switch (limb) {
			case HEAD -> {
				Matrix4f body = of(model.body), head = of(model.head);
				float follows = CaseRig.followsHead(frame.t);
				yield new Matrix4f().translationRotate(body.getTranslation(new Vector3f()).lerp(head.getTranslation(new Vector3f()), follows),
						body.getNormalizedRotation(new Quaternionf()).slerp(head.getNormalizedRotation(new Quaternionf()), follows));
			}
			case BODY -> of(model.body);
			case RIGHT_ARM -> of(model.rightArm);
			case LEFT_ARM -> of(model.leftArm);
			case RIGHT_LEG -> of(model.rightLeg);
			case LEFT_LEG -> of(model.leftLeg);
			case CASE -> frame.suitcase();
		};
	}

	/** In one's own eyes: both hands come from behind and take the case, then both arms held out in front, until the helmet. @param side -1 for the right one */
	public static Matrix4f ownArm(Frame frame, int side) {
		float out = CaseSequence.ownArms(frame.t);
		Vector3f grip = frame.suitcase().transformPosition(new Vector3f(side * 5.2f, -CaseRig.TALL - 1.1f, 0f)), held = new Vector3f(-side * 0.42f, -0.12f, -1f).normalize(), ahead = new Vector3f(side * 0.06f, 0.15f, -1f).normalize();
		float away = 1f - CaseSequence.grips(Math.min(frame.t, CaseSequence.GRIP));
		grip.add(side * 4f * away, -6f * away, 24f * away);
		Vector3f hand = grip.lerp(new Vector3f(side * 5.6f, 2f + 14f * CaseSequence.lowered(frame.t), 0f).add(ahead.x * 10f, ahead.y * 10f, ahead.z * 10f), out), way = held.lerp(ahead, out).normalize();
		float[] turn = CaseRig.aim(new Vector3f(), way);
		return new Matrix4f().translation(hand.sub(way.x * 10f, way.y * 10f, way.z * 10f)).rotateZYX(0f, turn[1], turn[0]);
	}

	private static void arm(ModelPart arm, Matrix4f suitcase, Frame frame, HumanoidArm which) {
		float side = which == HumanoidArm.RIGHT ? -1f : 1f, both = CaseSequence.grips(frame.t), points = which == frame.hand ? CaseSequence.carries(frame.t) : both, wide = CaseSequence.spread(frame.t);
		Vector3f grip = new Vector3f(side * SIDES, 0f, 0f);
		if (which == frame.hand) grip = HANDLE.lerp(grip, both, new Vector3f());
		float[] to = CaseRig.aim(new Vector3f(arm.x, arm.y, arm.z), suitcase.transformPosition(grip));
		arm.xRot = Mth.lerp(wide, Mth.lerp(points, arm.xRot, to[0]), 0f);
		arm.yRot = Mth.lerp(wide, Mth.lerp(points, arm.yRot, to[1]), 0f);
		arm.zRot = Mth.lerp(wide, Mth.lerp(points, arm.zRot, 0f), -side * WIDE);
	}
}
