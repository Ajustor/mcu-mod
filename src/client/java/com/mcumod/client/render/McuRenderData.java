package com.mcumod.client.render;

import com.mcumod.McuMod;
import net.minecraft.resources.Identifier;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;

/**
 * Extra data copied from synced attachments into entity render states during extraction
 * ({@code AvatarRendererMixin}). Layers only read render states, never entities (26.x render-state split).
 */
public final class McuRenderData {

	private McuRenderData() {
	}

	/** Player has the Iron Man path (arc reactor installed). */
	public static final RenderStateDataKey<Boolean> IRON_MAN = RenderStateDataKey.create(() -> "mcu:iron_man");
	/** Player is currently the Hulk. */
	public static final RenderStateDataKey<Boolean> HULK = RenderStateDataKey.create(() -> "mcu:hulk");
	/** The synthetic body their mind is in, 0 for their own. */
	public static final RenderStateDataKey<Integer> SYNTHETIC = RenderStateDataKey.create(() -> "mcu:synthetic");
	/** The stones in the chest of the Hexarch, and his mask: see {@code InfiniteBody#of}. */
	public static final RenderStateDataKey<Integer> INFINITE = RenderStateDataKey.create(() -> "mcu:infinite");
	/** Which of the colours of Vision, and whether the stone is missing: see {@code SynthezoidRenderer#skin}. */
	public static final RenderStateDataKey<Integer> SYNTH_LOOK = RenderStateDataKey.create(() -> "mcu:synth_look");
	/** The stones to be seen in the body of Vision, one bit each. */
	public static final RenderStateDataKey<Integer> SYNTH_STONES = RenderStateDataKey.create(() -> "mcu:synth_stones");
	/** How much of the Hulk they are, 0 to 1, while transforming too. */
	public static final RenderStateDataKey<Float> BULK = RenderStateDataKey.create(() -> "mcu:bulk");
	/** Seen from the Mirror Dimension, while they are in the real world. */
	public static final RenderStateDataKey<Boolean> GHOST = RenderStateDataKey.create(() -> "mcu:ghost");
	/** The connected glasses of the hero equipment. */
	public static final RenderStateDataKey<Boolean> GLASSES = RenderStateDataKey.create(() -> "mcu:glasses");
	/** Loki's helmet, in the hero equipment. */
	/** Which trophy of a rival is on the face, see {@link com.mcumod.phases.rival.Trophies#ALL}; none when absent. */
	public static final RenderStateDataKey<Integer> TROPHY = RenderStateDataKey.create(() -> "mcu:trophy");
	public static final RenderStateDataKey<Boolean> HORNS = RenderStateDataKey.create(() -> "mcu:horns");
	/** Hela's, worn in the hero equipment. */
	public static final RenderStateDataKey<Boolean> ANTLERS = RenderStateDataKey.create(() -> "mcu:antlers");
	/** The Cloak of Levitation on the back. */
	public static final RenderStateDataKey<Boolean> MASK = RenderStateDataKey.create(() -> "mcu:mask");
	public static final RenderStateDataKey<Boolean> CLOAK = RenderStateDataKey.create(() -> "mcu:cloak");
	/** 1 closed, 0 open, for a helmet that folds away: one with plates only lifts its mask, see {@link #PLATES}. */
	public static final RenderStateDataKey<Float> HELMET = RenderStateDataKey.create(() -> "mcu:helmet");
	/** Energy kept by the vibranium suit, 0 to 1: its veins glow that much. */
	public static final RenderStateDataKey<Float> KINETIC = RenderStateDataKey.create(() -> "mcu:kinetic");
	/** Gestures, leaning, and since when each part of a suit is on. */
	public static final RenderStateDataKey<com.mcumod.client.anim.BodyAnim.Frame> BODY = RenderStateDataKey.create(() -> "mcu:body");
	/** Mjolnir turning in one of the hands, or null. */
	public static final RenderStateDataKey<com.mcumod.client.anim.HammerSpinView.Frame> HAMMER_SPIN = RenderStateDataKey.create(() -> "mcu:hammer_spin");
	public static final Identifier HULK_SKIN = McuMod.id("textures/entity/hulk.png");
	/** How far a standing suit is open, 0 to 1. */
	public static final RenderStateDataKey<Float> OPENING = RenderStateDataKey.create(() -> "mcu:opening");
	/** How the plates of a suit are open, or null when none of them moves. */
	public static final RenderStateDataKey<SuitPlates> PLATES = RenderStateDataKey.create(() -> "mcu:plates");
	/** How much bigger than whoever wears it a piece of the Hulkbuster is, as long as they have not grown. */
	public static final RenderStateDataKey<Float> FRAME = RenderStateDataKey.create(() -> "mcu:frame");
	/** What was just taken off by hand. */
	public static final RenderStateDataKey<java.util.List<com.mcumod.client.anim.BodyAnim.Leaving>> LEAVING = RenderStateDataKey.create(() -> "mcu:leaving");
	/** What a piece comes through, or null. */
	public static final RenderStateDataKey<Slit> SLIT = RenderStateDataKey.create(() -> "mcu:slit");
	/** A suit with a piece missing: no frame inside to stand for a body. */
	public static final RenderStateDataKey<Boolean> HOLLOW = RenderStateDataKey.create(() -> "mcu:hollow");
	/** How an empty suit in the air holds itself. */
	public static final RenderStateDataKey<com.mcumod.client.render.station.SuitPose> SUIT_POSE = RenderStateDataKey.create(() -> "mcu:suit_pose");
	/** How far the Mark 50 is over each {@code SuitPart}, 0 to 1. */
	public static final RenderStateDataKey<float[]> NANO = RenderStateDataKey.create(() -> "mcu:nano");
	/** How much of each {@code SuitPart} the nanites left can cover, 0 to 1; null for all of it. */
	public static final RenderStateDataKey<float[]> NANO_COVER = RenderStateDataKey.create(() -> "mcu:nano_cover");
	/** How much the nanites of each part are seen to move, or null for a suit without a hole. */
	public static final RenderStateDataKey<float[]> NANO_STIRS = RenderStateDataKey.create(() -> "mcu:nano_stirs");
	/** Ticks since they left to tap the reactor of their chest, less than 0 the rest of the time. */
	public static final RenderStateDataKey<Float> REACTOR_TAPS = RenderStateDataKey.create(() -> "mcu:reactor_taps");
	/** Whoever has a rifle, a cannon or a lance in the hands, and how; null the rest of the time. */
	public static final RenderStateDataKey<com.mcumod.client.anim.GunHold.Frame> GUN = RenderStateDataKey.create(() -> "mcu:gun");
	/** What its right arm has become, and how far. */
	public static final RenderStateDataKey<com.mcumod.client.anim.BodyAnim.Tool> NANO_TOOL = RenderStateDataKey.create(() -> "mcu:nano_tool");
	/** The Mark V suitcase becoming the armour on them, or the armour the suitcase; null the rest of the time. */
	/** Set while the arms of a suit-up platform are around them. */
	public static final RenderStateDataKey<com.mcumod.client.anim.RingStep.Frame> RING = RenderStateDataKey.create(() -> "mcu:ring");
	public static final RenderStateDataKey<com.mcumod.client.anim.PlatformStep.Frame> PLATFORM = RenderStateDataKey.create(() -> "mcu:platform");
	public static final RenderStateDataKey<com.mcumod.client.anim.CasePose.Frame> SUITCASE = RenderStateDataKey.create(() -> "mcu:suitcase");
	/** The pod of the Mark VII around them; null the rest of the time. */
	public static final RenderStateDataKey<com.mcumod.client.anim.PodPose.Frame> POD = RenderStateDataKey.create(() -> "mcu:pod");
	/** Legs, sails or wings that a suit adds. */
	public static final RenderStateDataKey<com.mcumod.client.anim.SuitLimbs.Frame> LIMBS = RenderStateDataKey.create(() -> "mcu:limbs");
	/** How far the thrusters on the back of the Mark 50 are out. */
	public static final RenderStateDataKey<Float> NANO_BOOST = RenderStateDataKey.create(() -> "mcu:nano_boost");
	/** The same for the boots, see {@code BodyAnim.jets}. */
	public static final RenderStateDataKey<Float> NANO_JETS = RenderStateDataKey.create(() -> "mcu:nano_jets");
	/** Held in webs. */
	public static final RenderStateDataKey<Boolean> WEBBED = RenderStateDataKey.create(() -> "mcu:webbed");
	/** The arc reactor of the very suit a player wears, or null. */
	public static final RenderStateDataKey<com.mcumod.core.progression.ArcReactor> SUIT_REACTOR = RenderStateDataKey.create(() -> "mcu:suit_reactor");
	/** Which arc reactor is in their chest, from 0. */
	public static final RenderStateDataKey<Integer> REACTOR = RenderStateDataKey.create(() -> "mcu:reactor");
	/** What the colours of a ghost are multiplied by: pale blue, see-through. */
	public static final int GLASS = 0x68BFE4FF;

	/** The same for a mind out of its body: golden. */
	public static final int GOLD = 0xB0FFB648;
	/** Its outline. */
	public static final int HALO = 0xFFFFC24A;
	public static final RenderStateDataKey<Boolean> ASTRAL = RenderStateDataKey.create(() -> "mcu:astral");

	public static boolean isGhost(net.minecraft.client.renderer.entity.state.EntityRenderState state) {
		return Boolean.TRUE.equals(state.getData(GHOST));
	}

	/** ARC_ENERGY ratio 0..1, drives the reactor pulse. Null for whoever has no such power. */
	public static final RenderStateDataKey<Float> ARC_RATIO = RenderStateDataKey.create(() -> "mcu:arc_ratio");
	/** OVERHEAT ratio 0..1 (surge flicker). */
	public static final RenderStateDataKey<Float> HEAT_RATIO = RenderStateDataKey.create(() -> "mcu:heat_ratio");
}
