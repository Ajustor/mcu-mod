package com.mcumod.client.render.outworld;

import com.mcumod.client.render.outworld.KorathMoves.Pose;
import com.mcumod.client.render.outworld.OutworldRenderer.Look;
import com.mcumod.client.render.outworld.OutworldRenderer.State;
import com.mcumod.client.render.outworld.Stance.Turn;
import com.mcumod.phases.phase3.entity.Outworlder;
import com.mcumod.phases.phase3.morag.Sakaaran;
import com.mcumod.phases.phase3.svartalfheim.MalekithRules;
import com.mcumod.phases.story.entity.Trooper;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** The four of them. A rifle turns by itself and the arms follow it; what hangs behind them never goes into their legs. */
final class OutworldModel extends HumanoidModel<State> {

	private static final float SHOULDER = 5;
	/** Ticks to leave what was broken off. */
	private static final float SETTLES = 5;

	// Rifles: across the chest, at the shoulder; drawn back to one side, then shoved forward in both hands, low enough for the face to show.
	/** What the shots leave from: {@link com.mcumod.phases.phase3.entity.Barrel}. */
	static final Stance AIMED = Stance.both(new Turn(-Mth.HALF_PI, -0.42f, 0), Turn.NONE, 0, 0);
	private static final Stance READY = Stance.both(new Turn(-0.52f, -0.30f, 0.10f), new Turn(0.72f, -0.75f, 0.10f), 0, 0),
			DRAWN = Stance.both(new Turn(-0.62f, 0, 0.22f), new Turn(0, -Mth.HALF_PI, -0.80f), 0.35f, 0), SHOVED = Stance.both(new Turn(-1.28f, 0.10f, 0), new Turn(0, 0.15f - Mth.HALF_PI, -0.12f), -0.15f, 0.15f),
			LOWERED = Stance.both(new Turn(-0.45f, -0.25f, 0.10f), new Turn(0.60f, -0.70f, 0), 0, 0.40f);
	// The long blade of the elves.
	private static final Turn SABRE = new Turn(0.55f, 0, 0);
	private static final Stance GUARD = new Stance(new Turn(-1.0f, -0.35f, 0.10f), new Turn(-0.35f, 0, -0.20f), new Turn(-0.50f, 0, 0), 0, 0),
			RAISED = new Stance(new Turn(-2.6f, 0.10f, 0.35f), new Turn(-0.90f, -0.40f, 0), new Turn(-0.20f, 0, 0), 0.4f, 0), CUT = new Stance(new Turn(-0.95f, -0.75f, 0.10f), new Turn(0.35f, 0, -0.25f), new Turn(0.35f, 0, 0), -0.45f, 0.2f);
	// The two short ones of Korath.
	private static final Stance CROSSED = new Stance(new Turn(-0.55f, -0.35f, 0.25f), new Turn(-0.55f, 0.35f, -0.25f), new Turn(-0.35f, 0, 0), 0, 0.05f),
			ONE_UP = new Stance(new Turn(-2.5f, 0.20f, 0.50f), new Turn(-0.80f, 0.70f, 0), Turn.NONE, 0.35f, 0), BOTH_THROUGH = new Stance(new Turn(-0.90f, -0.80f, 0.10f), new Turn(-1.50f, 0.50f, -0.30f), Turn.NONE, -0.4f, 0.2f);
	// Malekith has only his hands.
	private static final Stance CASTS = new Stance(new Turn(-1.50f, -0.25f, 0.10f), new Turn(-0.40f, 0, -0.60f), Turn.NONE, 0, 0),
			GATHERS = new Stance(new Turn(-2.3f, 0.50f, 0.60f), new Turn(-0.60f, -0.40f, 0), Turn.NONE, 0.5f, 0), SWEEPS = new Stance(new Turn(-1.25f, -0.90f, 0), new Turn(0.50f, 0, -0.60f), Turn.NONE, -0.45f, 0.15f);
	// The same hand on its way back; both up, then down to the ground; closed on himself; both towards what he calls.
	private static final Stance BACKHAND = new Stance(new Turn(-1.6f, -1.1f, 0), new Turn(-0.30f, 0, -0.30f), Turn.NONE, -0.6f, 0.05f), BACKSWEEP = new Stance(new Turn(-1.35f, 0.80f, 0.20f), new Turn(0.35f, 0, -0.40f), Turn.NONE, 0.45f, 0.15f),
			LIFTS = new Stance(new Turn(-2.5f, 0.25f, 0.35f), new Turn(-2.5f, -0.25f, -0.35f), Turn.NONE, 0, -0.10f), PRESSES = new Stance(new Turn(-0.75f, 0.10f, 0.30f), new Turn(-0.75f, -0.10f, -0.30f), Turn.NONE, 0, 0.45f),
			FOLDS = new Stance(new Turn(-0.95f, -0.75f, 0), new Turn(-0.95f, 0.75f, 0), Turn.NONE, 0, 0.20f), DRAWS = new Stance(new Turn(-1.75f, 0.35f, 0.15f), new Turn(-1.75f, -0.35f, -0.15f), Turn.NONE, 0, -0.12f);
	private static final Stance BEATEN = new Stance(new Turn(-0.45f, 0, 0.15f), new Turn(-0.65f, 0, -0.10f), SABRE, 0, 0.45f);

	private final Look look;
	private final ModelPart rifle, slung, sabre, cape, mane, rightCoat, leftCoat;
	private final ModelPart[] hilts, blades, aether, faces, gear;

	OutworldModel(ModelPart root, Look look) {
		super(root);
		this.look = look;
		boolean korath = look == Look.KORATH, sakaaran = look == Look.SAKAARAN, malekith = look == Look.MALEKITH;
		rifle = malekith ? null : root.getChild("rifle");
		slung = korath ? body.getChild("slung") : null;
		sabre = look == Look.DARK_ELF ? rightArm.getChild("sabre") : null;
		cape = malekith ? body.getChild("cape") : null;
		mane = malekith ? body.getChild("mane") : null;
		rightCoat = korath ? body.getChild("right_coat") : null;
		leftCoat = korath ? body.getChild("left_coat") : null;
		hilts = korath ? new ModelPart[]{rightLeg.getChild("right_hilt"), leftLeg.getChild("left_hilt")} : new ModelPart[0];
		blades = korath ? new ModelPart[]{rightArm.getChild("right_blade"), leftArm.getChild("left_blade")} : new ModelPart[0];
		aether = malekith ? new ModelPart[]{rightArm.getChild("right_aether"), leftArm.getChild("left_aether"), body.getChild("right_wisps"), body.getChild("left_wisps")} : new ModelPart[0];
		faces = new ModelPart[sakaaran ? Sakaaran.LOOKS : 0];
		gear = new ModelPart[faces.length];
		for (int i = 0; i < faces.length; i++) {
			faces[i] = head.getChild("face_" + i);
			gear[i] = (i == 2 ? rightArm : body).getChild("gear_" + i);
		}
	}

	private static void show(ModelPart[] parts, boolean visible) {
		for (ModelPart part : parts) part.visible = visible;
	}

	@Override
	public void setupAnim(State state) {
		super.setupAnim(state);
		for (int i = 0; i < faces.length; i++) faces[i].visible = gear[i].visible = i == state.look;
		// Between the two, see gesture().
		float drawn = look == Look.KORATH ? KorathMoves.drawn(state.action, state.time, state.last, state.lasted, !state.rifle) : 0;
		if (rifle != null) rifle.visible = state.rifle;
		if (sabre != null) sabre.visible = !state.rifle;
		if (slung != null) slung.visible = !state.rifle;
		show(hilts, state.rifle);
		show(blades, !state.rifle);
		show(aether, state.aether);
		float stride = Math.min(1f, state.walkAnimationSpeed), breath = Mth.sin(state.ageInTicks * 0.08f) * 0.03f;
		if (cape != null || rightCoat != null) {
			rightLeg.xRot *= 0.8f;
			leftLeg.xRot *= 0.8f;
		}
		if (drawn > 0 && drawn < 1) gesture(state, drawn, stride, breath);
		else hold(stance(state, stride, breath));
		hang(state, stride, breath);
	}

	// ------------------------------------------------------------------------------------------------ what they are doing

	private Stance stance(State state, float stride, float breath) {
		if (look != Look.KORATH && look != Look.SAKAARAN) return stance(state, state.action, state.time, stride, breath);
		// What was broken off is left from where it was: neither an arm nor a rifle is suddenly somewhere else.
		Pose now = pose(state, state.action, state.time, stride, breath);
		if (state.time < SETTLES && state.last != state.action) now = pose(state, state.last, state.lasted, stride, breath).to(now, Stance.smooth(state.time / SETTLES));
		head.xRot += now.nod();
		lower(now.low());
		return now.stance();
	}

	private Pose pose(State state, int action, float time, float stride, float breath) {
		if (look == Look.KORATH) {
			Stance rest = rest(state, stride, breath);
			Pose own = state.rifle ? KorathMoves.rifle(action, time, state.lit, rest, aimed(true), LOWERED) : KorathMoves.blades(action, time, state.lit, rest);
			if (own != null) return own;
		}
		float chin = head.xRot;
		Stance to = stance(state, action, time, stride, breath);
		float nod = head.xRot - chin;
		head.xRot = chin;
		return new Pose(to, 0, nod);
	}

	/** The hips down, one leg in front and the other behind. */
	private void lower(float by) {
		if (by <= 0) return;
		for (ModelPart part : new ModelPart[]{body, head, rightArm, leftArm, rightLeg, leftLeg}) part.y += by;
		float apart = (float) Math.acos(1 - by / 12), in = Math.min(1, by / 2);
		rightLeg.xRot = Mth.lerp(in, rightLeg.xRot, apart);
		leftLeg.xRot = Mth.lerp(in, leftLeg.xRot, -apart);
	}

	/** The rifle to his back and the blades into his hands, or the other way. */
	private void gesture(State state, float drawn, float stride, float breath) {
		boolean rifled = state.rifle;
		state.rifle = false;
		Stance rest = rest(state, stride, breath);
		state.rifle = true;
		Stance ready = rest(state, stride, breath);
		state.rifle = rifled;
		float turned = 0.32f * Mth.sin(Mth.PI * Math.min(1, drawn / KorathMoves.GRASPED));
		hold(Stance.both(ready.right(), ready.held(), Mth.lerp(drawn, ready.twist(), rest.twist()) + turned, Mth.lerp(drawn, ready.bend(), rest.bend())));
		// The other shoulder comes back from where the rifle had drawn it.
		float sin = Mth.sin(body.yRot) * SHOULDER, cos = Mth.cos(body.yRot) * SHOULDER, back = Stance.smooth(drawn * 4), leans = body.xRot * 10;
		leftArm.setPos(Mth.lerp(back, leftArm.x, cos), Mth.lerp(back, leftArm.y, rightArm.y), Mth.lerp(back, leftArm.z, -sin - leans));
		KorathMoves.Gesture at = KorathMoves.gesture(drawn, new Vector3f(rightArm.x, rightArm.y, rightArm.z), new Vector3f(leftArm.x, leftArm.y, leftArm.z), new Vector3f(body.x, body.y, body.z), KorathMoves.quaternion(turn(body)),
				turn(rightArm), turn(leftArm), ready.held(), rest);
		turn(rightArm, at.right());
		turn(leftArm, at.left());
		rifle.visible = !at.hung();
		slung.visible = at.hung();
		rifle.setPos(at.rifle().x, at.rifle().y, at.rifle().z);
		turn(rifle, at.turned());
		show(hilts, !at.grasped());
		show(blades, at.grasped());
		for (ModelPart blade : blades) {
			turn(blade, at.blade());
			blade.zScale = Math.max(0.05f, at.out());
		}
	}

	private Stance stance(State state, int action, float time, float stride, float breath) {
		float in = Stance.smooth(time / 6f);
		Stance rest = rest(state, stride, breath);
		return switch (action) {
			case Trooper.AIM -> rest.to(aimed(state.rifle), in);
			case Outworlder.STRIKE -> Stance.blow(time, Outworlder.STRIKE_SIGN, Outworlder.STRIKE_LASTS, rest, raised(state.rifle), struck(state.rifle));
			case MalekithRules.CUTS -> cuts(state, rest);
			case MalekithRules.SINGULARITY -> rest.to(aimed(false), in);
			case MalekithRules.WAVES, MalekithRules.UPHEAVAL -> {
				int sign = state.action == MalekithRules.WAVES ? MalekithRules.WAVE_SIGN : MalekithRules.UPHEAVAL_SIGN;
				yield state.time < sign ? rest.to(LIFTS, Stance.smooth(state.time / (sign * 0.6f))) : LIFTS.to(PRESSES, Stance.smooth((state.time - sign) / 5));
			}
			case MalekithRules.LANCES -> rest.to(LIFTS, Stance.smooth(state.time / 14));
			case MalekithRules.BLINK -> rest.to(FOLDS, in);
			case Trooper.AWAKEN -> rest.to(DRAWS, in * (1 - Stance.smooth((state.time - 48) / 12)));
			case Trooper.STAGGER, Trooper.DAZED -> {
				head.xRot = Mth.lerp(in, head.xRot, 0.6f);
				yield rest.to(state.rifle ? LOWERED : BEATEN, in);
			}
			default -> rest;
		};
	}

	/** Both hands on the rifle, which sways as they walk; or arms that swing, and what is in them. */
	private Stance rest(State state, float stride, float breath) {
		if (state.rifle) {
			float sway = Mth.sin(state.walkAnimationPos * 0.6662f) * 0.10f * stride;
			return new Stance(READY.right().plus(breath, sway * 0.6f, 0), null, READY.held().plus(breath * 1.5f, sway, 0), sway * 0.5f, 0);
		}
		if (look == Look.KORATH) return CROSSED.to(new Stance(turn(rightArm), turn(leftArm), CROSSED.held(), 0, 0.05f), 0.35f * stride);
		float open = state.aether ? 0.20f + breath : 0.06f;
		// The blade keeps its slope while the arm swings: its point would scrape the ground.
		return new Stance(turn(rightArm).plus(0, 0, open), turn(leftArm).plus(0, 0, -open), SABRE.plus(-rightArm.xRot, 0, 0), 0, 0);
	}

	private Stance aimed(boolean gun) {
		Stance to = gun ? AIMED : look == Look.DARK_ELF ? GUARD : look == Look.KORATH ? CROSSED : CASTS;
		if (to == CROSSED || to == GUARD) return to;
		return new Stance(to.right().plus(head.xRot, head.yRot, 0), to.left(), gun ? to.held().plus(head.xRot, head.yRot, 0) : to.held(), to.twist(), to.bend());
	}

	/** One blow after the other, each from the side where the last one ended. */
	private Stance cuts(State state, Stance rest) {
		int every = MalekithRules.CUT_AGAIN, count = MalekithRules.cuts(state.aether);
		float since = Math.max(0, state.time - (MalekithRules.CUT_SIGN - every));
		int row = (int) (since / every);
		if (row >= count) return (count % 2 == 1 ? SWEEPS : BACKSWEEP).to(rest, Stance.smooth((since - count * every) / 10));
		boolean out = row % 2 == 0;
		Stance from = row == 0 ? rest : out ? BACKSWEEP : SWEEPS;
		return Stance.blow(since - row * every, every, every * 2, from, out ? GATHERS : BACKHAND, out ? SWEEPS : BACKSWEEP);
	}

	private Stance raised(boolean gun) {
		return gun ? DRAWN : look == Look.DARK_ELF ? RAISED : look == Look.KORATH ? ONE_UP : GATHERS;
	}

	private Stance struck(boolean gun) {
		return gun ? SHOVED : look == Look.DARK_ELF ? CUT : look == Look.KORATH ? BOTH_THROUGH : SWEEPS;
	}

	// ------------------------------------------------------------------------------------------------ and how it shows

	private static Turn turn(ModelPart part) {
		return new Turn(part.xRot, part.yRot, part.zRot);
	}

	private static void turn(ModelPart part, Turn to) {
		part.setRotation(to.x(), to.y(), to.z());
	}

	private void hold(Stance stance) {
		float sin = Mth.sin(stance.twist()) * SHOULDER, cos = Mth.cos(stance.twist()) * SHOULDER;
		body.yRot = stance.twist();
		body.xRot += stance.bend();
		rightArm.x = -cos;
		rightArm.z = sin;
		leftArm.x = cos;
		leftArm.z = -sin;
		for (ModelPart part : new ModelPart[]{body, head, rightArm, leftArm}) {
			part.y += stance.bend() * 2;
			part.z -= stance.bend() * 10;
		}
		Turn right = stance.right().plus(0, stance.twist(), 0);
		turn(rightArm, right);
		if (stance.isTwoHanded()) {
			Vector3f hand = Stance.at(new Vector3f(rightArm.x, rightArm.y, rightArm.z), right, Stance.GRIP);
			rifle.setPos(hand.x, hand.y, hand.z);
			turn(rifle, stance.held());
			Vector3f fore = stance.held().apply(Stance.FORE).add(hand), shoulder = new Vector3f(leftArm.x, leftArm.y, leftArm.z);
			turn(leftArm, Stance.reach(shoulder, fore));
			shoulder.add(Stance.lean(shoulder, fore));
			leftArm.setPos(shoulder.x, shoulder.y, shoulder.z);
			return;
		}
		turn(leftArm, stance.left().plus(0, stance.twist(), 0));
		if (sabre != null) turn(sabre, stance.held());
		for (ModelPart blade : blades) turn(blade, stance.held());
	}

	private void hang(State state, float stride, float breath) {
		if (slung != null) turn(slung, KorathMoves.ACROSS);
		if (rightCoat != null) {
			// Each half with the leg under it.
			rightCoat.xRot = Math.max(0.10f + stride * 0.18f + breath, rightLeg.xRot) - body.xRot * 0.5f;
			leftCoat.xRot = Math.max(0.10f + stride * 0.18f + breath, leftLeg.xRot) - body.xRot * 0.5f;
			rightCoat.zRot = 0.04f * stride;
			leftCoat.zRot = -0.04f * stride;
		}
		if (cape == null) return;
		cape.xRot = Math.max(0.10f, 0.10f + stride * 0.70f + breath - body.xRot * 0.4f) + body.yRot * body.yRot;
		// His hair follows half of what the head does, over the cloak.
		float aside = (head.yRot - body.yRot) * 0.5f;
		mane.x = 4.5f * Mth.sin(aside);
		mane.yRot = aside;
		mane.xRot = cape.xRot + 0.03f + Math.abs(aside) * 0.12f;
		mane.zRot = -Mth.sin(state.walkAnimationPos * 0.6662f) * 0.05f * stride;
		if (!state.aether) return;
		for (int i = 0; i < 2; i++) {
			float side = i == 0 ? 1 : -1, t = state.ageInTicks * 0.09f + i * 2;
			aether[2 + i].zRot = side * Mth.sin(t) * 0.09f;
			aether[2 + i].xRot = Mth.sin(t * 0.7f + 1) * 0.10f;
			aether[i].yRot = Mth.sin(t * 0.5f) * 0.12f;
			aether[i].y = Mth.sin(t * 0.8f) * 0.25f;
		}
	}
}
