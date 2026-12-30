package com.mcumod.client.anim;

import com.mcumod.client.render.McuRenderData;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.PodRig;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Suits;
import java.util.List;
import java.util.Set;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** How somebody holds themselves while the pod of the Mark VII shuts it on them, or takes it off, see {@link PodSequence}. */
public final class PodPose {

	/** Flat on their front, in degrees, as they fall. */
	private static final float PRONE = 90f;
	/** From the feet to the neck in blocks, upside down, and how big a pixel is, as the game draws a player. */
	private static final float NECK = 1.501f, PIXEL = 0.9375f / 16f;

	/**
	 * One arrival, on one frame.
	 *
	 * @param t       of {@link PodSequence}
	 * @param storing it goes the other way
	 * @param pieces  what there is of the suit
	 * @param foil    what of it is enchanted
	 * @param drawn   what of it is still to be drawn by whoever draws the pod: the rest is worn like any other armour
	 * @param reactor that of the suit itself, or null
	 * @param prone   how far they lie on their front, 0 to 1
	 * @param turn    see {@link PodRig.Load#turn}
	 * @param base    where the pod goes on its own, or null while it is around its owner
	 * @param stands  they do not fly
	 * @param late    see {@link PodRig.Load#late}
	 */
	public record Frame(float t, boolean storing, Set<SuitPiece> pieces, Set<SuitPiece> foil, Set<SuitPiece> drawn, ArcReactor reactor, float prone, float turn, Base base, boolean stands, Matrix4f late) {

		public Frame(float t, boolean storing, Set<SuitPiece> pieces, Set<SuitPiece> foil, Set<SuitPiece> drawn, ArcReactor reactor, float prone, float turn, Base base, boolean stands) {
			this(t, storing, pieces, foil, drawn, reactor, prone, turn, base, stands, null);
		}

		/** The same at another moment. */
		public Frame at(float t) {
			return new Frame(t, storing, pieces, foil, drawn, reactor, prone, turn, base, stands, late);
		}

		Frame late(Matrix4f late) {
			return late == null ? this : new Frame(t, storing, pieces, foil, drawn, reactor, prone, turn, base, stands, late);
		}

		/** Leaning as they do, in degrees. */
		public PodRig.Load load(float lean) {
			float tilt = (base == null ? lean : base.lean) * Mth.DEG_TO_RAD;
			return new PodRig.Load(pieces, new Vector3f(0f, -Mth.cos(tilt), Mth.sin(tilt)), base == null ? turn : 0f, late);
		}

		/** What the pod draws, or is about to close over, is not drawn a second time. */
		public void strip(AvatarRenderState state) {
			if (hides(SuitPiece.HELMET, state.headEquipment)) state.headEquipment = ItemStack.EMPTY;
			if (hides(SuitPiece.CHEST, state.chestEquipment)) state.chestEquipment = ItemStack.EMPTY;
			if (hides(SuitPiece.LEGS, state.legsEquipment)) state.legsEquipment = ItemStack.EMPTY;
			if (hides(SuitPiece.BOOTS, state.feetEquipment)) state.feetEquipment = ItemStack.EMPTY;
			if (held() <= 0f) return;
			state.isCrouching = false; // held straight
			state.setData(McuRenderData.PLATES, null);
			state.setData(McuRenderData.LEAVING, List.of());
		}

		private boolean hides(SuitPiece piece, ItemStack worn) {
			return drawn.contains(piece) && (t >= PodSequence.covers(piece) || worn.getItem() instanceof MarkSuitPieceItem suit && suit.suit() == Phase1Suits.MARK_VII);
		}

		float held() {
			return PodSequence.held(t);
		}

		/** The breastplate is shut, and its reactor on: 0 to 1, or less than 0 before that. */
		public float reactorLight() {
			if (!drawn.contains(SuitPiece.CHEST) || t < PodSequence.ARMS + 3f) return -1f;
			return storing ? 1f : Math.max(0f, PodSequence.eyes(t));
		}
	}

	/** A place in the world, and how a body there is turned. @param at its feet */
	public record Base(Vec3 at, float yaw, float lean, float scale) {

		/** From the space of the models there, in pixels, to the axes of the world around that place, in blocks. */
		public Matrix4f matrix() {
			return new Matrix4f().scale(scale).rotateY((180f - yaw) * Mth.DEG_TO_RAD).translate(0f, (float) BodyAnim.HIPS, 0f).rotateX(-lean * Mth.DEG_TO_RAD).translate(0f, (float) -BodyAnim.HIPS, 0f)
					.scale(-PIXEL, -PIXEL, PIXEL).translate(0f, -NECK * 16f, 0f);
		}

		/** The same body, moved for its eyes to be where one looks from. @param eyes in the world */
		public Base behind(Vec3 eyes) {
			Vector3f own = matrix().transformPosition(new Vector3f(0f, -OwnSight.EYES, 0f));
			return new Base(eyes.subtract(own.x, own.y, own.z), yaw, lean, scale);
		}
	}

	private PodPose() {
	}

	/** How much they lean forward in all, degrees. */
	public static float lean(AvatarRenderState state) {
		Frame frame = state.getData(McuRenderData.POD);
		float lean = BodyAnim.leanOf(state);
		return frame == null ? lean : lean(lean, frame.prone);
	}

	public static float lean(float lean, float prone) {
		return Mth.lerp(prone, lean, PRONE);
	}

	/** Nobody rolls while they are held. */
	public static float roll(AvatarRenderState state) {
		Frame frame = state.getData(McuRenderData.POD);
		return BodyAnim.rollOf(state) * (frame == null ? 1f : 1f - frame.prone);
	}

	/** Last word on the limbs, after everything else: arms and legs held out for the plates to shut around them. */
	public static void apply(HumanoidModel<?> model, Frame frame) {
		float held = frame.held();
		model.head.xRot = Math.max(-1.45f, model.head.xRot - PRONE * Mth.DEG_TO_RAD * 0.9f * frame.prone);
		if (held <= 0f) return;
		hold(model.body, 0f, held);
		hold(model.rightArm, PodSequence.arms(frame.t), held);
		hold(model.leftArm, -PodSequence.arms(frame.t), held);
		hold(model.rightLeg, PodSequence.legs(frame.t), held);
		hold(model.leftLeg, -PodSequence.legs(frame.t), held);
	}

	private static void hold(ModelPart limb, float out, float held) {
		limb.xRot = Mth.lerp(held, limb.xRot, 0f);
		limb.yRot = Mth.lerp(held, limb.yRot, 0f);
		limb.zRot = Mth.lerp(held, limb.zRot, out);
	}

	/** Where each limb is, in pixels. */
	public static Matrix4f limb(HumanoidModel<?> model, Limb limb) {
		return CasePose.of(switch (limb) {
			case HEAD -> model.head;
			case RIGHT_ARM -> model.rightArm;
			case LEFT_ARM -> model.leftArm;
			case RIGHT_LEG -> model.rightLeg;
			case LEFT_LEG -> model.leftLeg;
			default -> model.body;
		});
	}

	/** The same for a body that does nothing else, or for nobody. */
	public static Matrix4f rest(Limb limb, float t) {
		float held = PodSequence.held(t), s = Math.signum(limb.x);
		Matrix4f at = new Matrix4f().translation(limb.x, limb.y, 0f);
		return switch (limb) {
			case RIGHT_ARM, LEFT_ARM -> at.rotateZ(-s * (0.05f + (PodSequence.arms(t) - 0.05f) * held));
			case RIGHT_LEG, LEFT_LEG -> at.rotateZ(-s * PodSequence.legs(t) * held);
			default -> at;
		};
	}
}
