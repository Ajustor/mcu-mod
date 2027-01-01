package com.mcumod.client.anim;

import com.mcumod.client.render.McuRenderData;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.hawkeye.Hawkeye;
import com.mcumod.phases.hawkeye.HawkeyeItems;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.ability.AgentTactics;
import com.mcumod.phases.phase2.ability.StoneAbilities;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.skull.SkullPath;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.item.EnergyWeaponItem;
import com.mcumod.phases.story.item.EnergyWeaponItem.Grip;
import com.mcumod.phases.story.item.StoryItems;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How a gun is carried and aimed by whoever has one, a player or not. The game points whatever is held along the arm: right for a pistol, but a rifle would
 * stand on its muzzle beside the leg. Here the gun points where it should, the arm that holds it follows, and the other hand goes to it.
 */
public final class GunHold {

	/** Angles as the game gives them to the parts of a body, in radians. */
	record Turn(float x, float y, float z) {
		Turn to(Turn other, float t) {
			return new Turn(Mth.lerp(t, x, other.x), Mth.lerp(t, y, other.y), Mth.lerp(t, z, other.z));
		}

		Turn plus(float x, float y) {
			return new Turn(this.x + x, this.y + y, z);
		}

		/** The same on the other side of the body. */
		Turn mirrored(boolean is) {
			return is ? new Turn(x, -y, -z) : this;
		}

		Quaternionf rotation() {
			return new Quaternionf().rotationZYX(z, y, x);
		}
	}

	/**
	 * What the model needs for one frame.
	 *
	 * @param both   it takes two hands, and the other one is free
	 * @param raised from 0, carried, to 1, aimed
	 * @param weight how much of all this there is: something else may want the arms
	 * @param shakes added to where it points, up and down
	 */
	public record Frame(HumanoidArm arm, Grip grip, boolean both, float raised, float weight, float shakes) {
	}

	/** Across the belly, the barrel low; then at the shoulder. A lance is carried level instead, its tip a little up, in a hand that swings; then under the arm, past the body. */
	static final Turn CARRIED = new Turn(-0.7f, -0.7f, 0), LOW = new Turn(0.4f, -0.8f, 0.1f), LEVEL = new Turn(-0.22f, -0.05f, 0), AIMED = new Turn(-Mth.HALF_PI, -0.5f, 0), COUCHED = new Turn(-1.25f, 0, 0), AHEAD = new Turn(0, 0, 0);
	/** Where the other hand goes, from the fist: under the barrel. In pixels of the model, as all that follows. */
	static final Vector3f FORE = new Vector3f(0, 0.8f, -3);
	/** The middle of the closed hand in the right arm; and where the game holds things in it. */
	static final Vector3f FIST = new Vector3f(-1, 8.5f, -0.7f), HELD = new Vector3f(-1, 10, -2);
	/** From the shoulder to the palm; and how far a shoulder goes with the hand that lacks a little. */
	private static final float ARM = 10, GIVES = 2;

	/** Apart from the rest, which needs nothing of the game. */
	private static final class Weapons {
		/** What each power comes out of. */
		private static final Map<String, Item> POWERS = Map.of(AgentTactics.ICER.toString(), Phase2Items.ICER, AgentAbilities.GRAPPLE.toString(), Phase2Items.GRAPPLE_GUN,
				StoneAbilities.SCEPTER_BOLT.toString(), Phase2Items.LOKI_SCEPTER, SkullPath.VOLLEY.toString(), StoryItems.SKULL_PISTOL, SkullPath.BEAM.toString(), StoryItems.SKULL_PISTOL);
	}

	private GunHold() {
	}

	// ------------------------------------------------------------------------------------------------ who holds what

	/** Null for a pistol, which the game holds as it should, and for anything else. */
	private static Grip grip(ItemStack held) {
		return held.getItem() instanceof EnergyWeaponItem gun && gun.grip() != Grip.PISTOL ? gun.grip() : null;
	}

	/** The gun that fires under that name; null for a power. */
	static EnergyWeaponItem gun(String shot) {
		return BuiltInRegistries.ITEM.getValue(Identifier.parse(shot)) instanceof EnergyWeaponItem gun ? gun : null;
	}

	/** The arm that has what this shot or this power comes out of; null when no weapon is needed, or none is held. */
	public static HumanoidArm arm(Player player, String power) {
		Item gun = gun(power), weapon = gun != null ? gun : Hawkeye.isShot(power) ? HawkeyeItems.BOW : Weapons.POWERS.get(power);
		InteractionHand hand = weapon == null ? null : SoldierAbilities.handHolding(player, weapon);
		return hand == null ? null : hand.asArm(player.getMainArm());
	}

	/** For somebody with a gun longer than a pistol in either hand; null without one. */
	public static Frame of(LivingEntity who, float raised, float weight, float shakes) {
		ItemStack main = who.getMainHandItem(), off = who.getOffhandItem();
		boolean first = grip(main) != null;
		Grip grip = grip(first ? main : off);
		if (grip == null || weight <= 0f) return null;
		return new Frame(first ? who.getMainArm() : who.getMainArm().getOpposite(), grip, grip == Grip.RIFLE && (first ? off : main).isEmpty(), raised, weight, shakes);
	}

	/** The same for a soldier, by what he is doing; null while that takes his arms. */
	public static Frame of(Trooper who, float time) {
		return switch (who.action()) {
			case Trooper.NONE -> of(who, 0f, 1f, 0f);
			case Trooper.AIM -> of(who, smooth(time / 6f), 1f, 0f);
			case Trooper.CHARGE -> of(who, smooth(time / 6f), 1f, Mth.sin(time * 2.2f) * 0.04f * Mth.clamp(time / 30f, 0f, 1f));
			case Trooper.RADIO -> of(who, 0f, 1f, 0f) instanceof Frame one ? new Frame(one.arm, one.grip, false, 0f, 1f, 0f) : null;
			default -> null;
		};
	}

	/** From one stance to another, without a jolt. */
	static float smooth(float t) {
		return (float) Mth.smoothstep(Mth.clamp(t, 0f, 1f));
	}

	// ------------------------------------------------------------------------------------------------ how it shows

	/** Which way the gun points, whatever the arms do. @param x and y: the look, seen from the body */
	private static Turn points(Frame frame, float x, float y, float pace, float stride, float age) {
		float sway = sway(pace, stride), breath = breath(age);
		Turn rest = frame.grip == Grip.LANCE ? LEVEL.plus(breath * 0.5f, 0) : LOW.plus(breath * 1.5f, sway);
		return rest.mirrored(frame.arm == HumanoidArm.LEFT).to(AHEAD.plus(x, y), frame.raised).plus(frame.shakes, 0);
	}

	private static float sway(float pace, float stride) {
		return Mth.sin(pace * 0.6662f) * 0.10f * Math.min(1f, stride);
	}

	private static float breath(float age) {
		return Mth.sin(age * 0.08f) * 0.03f;
	}

	private static Turn points(Frame frame, ArmedEntityRenderState state) {
		return points(frame, state.xRot * Mth.DEG_TO_RAD, state.yRot * Mth.DEG_TO_RAD, state.walkAnimationPos, state.walkAnimationSpeed, state.ageInTicks);
	}

	/** The arms, after the vanilla animation and before the gestures of a power. */
	public static void apply(HumanoidModel<?> model, HumanoidRenderState state) {
		Frame frame = state.getData(McuRenderData.GUN);
		if (frame == null) return;
		boolean left = frame.arm == HumanoidArm.LEFT;
		ModelPart hand = left ? model.leftArm : model.rightArm, other = left ? model.rightArm : model.leftArm;
		// The arm with a lance swings as usual until it is aimed.
		float weight = frame.weight * (frame.grip == Grip.LANCE ? frame.raised : 1f);
		if (weight <= 0f) return;
		float sway = sway(state.walkAnimationPos, state.walkAnimationSpeed) * 0.6f;
		Turn aimed = (frame.grip == Grip.LANCE ? COUCHED : AIMED).mirrored(left).plus(state.xRot * Mth.DEG_TO_RAD + frame.shakes, state.yRot * Mth.DEG_TO_RAD);
		Turn wanted = frame.grip == Grip.LANCE ? aimed : CARRIED.plus(breath(state.ageInTicks), sway).mirrored(left).to(aimed, frame.raised);
		turn(hand, wanted, weight);
		if (!frame.both) return;
		Vector3f shoulder = new Vector3f(other.x, other.y, other.z);
		Vector3f fore = fore(new Vector3f(hand.x, hand.y, hand.z), new Turn(hand.xRot, hand.yRot, hand.zRot), points(frame, state), left);
		turn(other, reach(shoulder, fore), weight);
		Vector3f lean = lean(shoulder, fore).mul(weight);
		other.x += lean.x;
		other.y += lean.y;
		other.z += lean.z;
	}

	private static void turn(ModelPart part, Turn to, float weight) {
		part.setRotation(Mth.lerp(weight, part.xRot, to.x), Mth.lerp(weight, part.yRot, to.y), Mth.lerp(weight, part.zRot, to.z));
	}

	/** Where the other hand goes. */
	static Vector3f fore(Vector3f shoulder, Turn arm, Turn gun, boolean left) {
		Vector3f fist = new Vector3f(left ? -FIST.x : FIST.x, FIST.y, FIST.z);
		return gun.rotation().transform(new Vector3f(FORE)).add(arm.rotation().transform(fist)).add(shoulder);
	}

	/** How an arm that hangs turns for its hand to go towards that point. */
	static Turn reach(Vector3f shoulder, Vector3f point) {
		Vector3f way = new Vector3f(point).sub(shoulder).normalize();
		return new Turn((float) -Math.acos(way.y), (float) Math.atan2(-way.x, -way.z), 0);
	}

	/** How much of the way to that point an arm lacks: the shoulder moves by it. */
	static Vector3f lean(Vector3f shoulder, Vector3f point) {
		Vector3f way = new Vector3f(point).sub(shoulder);
		return way.normalize(Mth.clamp(way.length() - ARM, 0f, GIVES));
	}

	/** Once at the fist: the gun turns in it, from along the arm to where it points. */
	public static void turn(PoseStack pose, ArmedEntityRenderState state, HumanoidModel<?> model, HumanoidArm arm, ItemStack held) {
		Frame frame = state.getData(McuRenderData.GUN);
		if (frame == null || frame.arm != arm || grip(held) != frame.grip) return;
		ModelPart hand = arm == HumanoidArm.LEFT ? model.leftArm : model.rightArm;
		Quaternionf turned = new Quaternionf().slerp(turned(new Turn(hand.xRot, hand.yRot, hand.zRot), points(frame, state)), frame.weight);
		// Both given in the axes of the item: up is forward for an arm that hangs, and back is up along it.
		float up = (HELD.z - FIST.z) / 16f, back = (HELD.y - FIST.y) / 16f;
		pose.translate(0f, up, back);
		pose.rotate(turned);
		pose.translate(0f, -up, -back);
	}

	/** From the item as an arm holds it to a gun that points there. The game lays what is held along the arm: a quarter turn, then half of one. */
	static Quaternionf turned(Turn arm, Turn gun) {
		Quaternionf laid = new Quaternionf().rotationX(-Mth.HALF_PI).rotateY(Mth.PI);
		return laid.invert().mul(arm.rotation().invert()).mul(gun.rotation()).rotateZ(Mth.PI);
	}
}
