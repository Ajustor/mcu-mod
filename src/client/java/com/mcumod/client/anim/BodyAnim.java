package com.mcumod.client.anim;

import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.client.fx.NanoFx;
import com.mcumod.client.fx.CastFxHandler;
import com.mcumod.phases.phase3.ability.IronSpider;
import com.mcumod.phases.phase3.ability.NanoMatter;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.ability.ReactorTaps;
import com.mcumod.phases.phase3.ability.WallCrawl;
import com.mcumod.phases.chaos.ChaosGlide;
import com.mcumod.phases.phase3.ability.WebWings;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.client.fx.SuitUpFx;
import com.mcumod.client.fx.ThorFlightFx;
import com.mcumod.client.fx.ThrusterFx;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.client.render.SuitPlates;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.client.fx.HulkFx;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.WebLine;
import com.mcumod.core.suit.PlateSequence;
import com.mcumod.core.suit.PlateSequence.Plate;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.FlightBoost;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mcumod.phases.phase2.entity.SuitAloft;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Moves the body of every player: gestures of their powers, leaning in flight, suiting up. The pose is a handful of
 * numbers that glide towards what the current {@link Gesture} asks for, so any gesture blends into any other.
 */
public final class BodyAnim {

	private static final int RX = 0, LX = 3, RIGHT = 6, LEFT = 7, AIM = 8, LEAN = 9, ROLL = 10, AIR = 11, LEGS = 12, PULL = 13, KICK = 14, RAISED = 15, SIZE = 16;
	private static final float GLIDE = 0.5f, SLOW_GLIDE = 0.22f;
	/** Ticks the nanites of the Iron Spider take to run over a piece: no plate closes there, see {@link PlateSequence}. */
	private static final int SPREAD = 28;
	/** Ticks each part of a whole chestplate waits for the others before it shuts, in the order of the enum. */
	private static final int[] LATER = {0, 0, 0, 3, 5, 6, 8, 0};
	private static final int KEEP_OPEN = 12;
	/** The body turns around this height. */
	public static final double HIPS = 0.9;
	/** Ticks a helmet takes to open or close. */
	private static final int HELMET = 7;

	/** The clothes give way in the second surge. */
	public static final int TEAR = 14;

	private static final Map<Player, BodyAnim> ALL = new WeakHashMap<>();

	private final float[] now = new float[SIZE];
	private final float[] before = new float[SIZE];
	private int gripped;
	private Gesture gesture;
	/** The arm with the weapon that has just been used; null when it was none. */
	private HumanoidArm armed;
	/** When a gun that takes both hands last fired, and ticks it stays at the shoulder. */
	private long shot = Long.MIN_VALUE / 2;
	private static final int STAYS_UP = 16;
	private long started = Long.MIN_VALUE / 2;
	private String channel = "";
	private long channelStart;
	private long awaited = Long.MIN_VALUE / 2;
	private Item[] worn;
	/** Null until first seen: no transformation is played for somebody who already was the Hulk. */
	private Boolean hulk;
	private long turned = Long.MIN_VALUE / 2;
	/** Null until first seen, like the Hulk. */
	private Boolean open;
	/** The helmet on their head, or the last one, is plain iron: see {@link SuitDefinition#crude}. */
	private boolean crude;
	private double moved = Long.MIN_VALUE / 2;
	/** When the Mark 50 as a whole began to spread, and to flow back. */
	private long formed = Long.MIN_VALUE / 2;
	/** Ticks what somebody wears may take to be known here, when they come into sight or into another world: they called nothing. */
	private static final int ARRIVES = 20;
	/** When the hand left for the reactor, and how old that was a tick ago: {@link #formed} is still ahead until it has tapped it twice. */
	private long tapped = Long.MIN_VALUE / 2;
	private float tapping = ReactorTaps.OVER;
	private boolean folds;
	/** The same, part by part. Those that come or go on their own take less time than all of them together. */
	private final long[] nanoOn = new long[SuitPart.values().length], nanoOff = new long[SuitPart.values().length];
	private int nanoAlone, nanoFolding;
	/** Null until first seen. */
	private Set<SuitPart> nanoParts;
	private NanoSuit.Weapon tool = NanoSuit.Weapon.BLADE;
	private float toolNow, toolBefore;
	private long toolUsed = Long.MIN_VALUE / 2;
	private Set<SuitPart> chest = Set.of();
	/** When each part is in its place, or was; and how long it waits there before it shuts. */
	private final long[] placed = new long[SuitPart.values().length];
	private final int[] later = new int[SuitPart.values().length];
	/** What is worn, to go on drawing it once it is not; and those pieces. */
	private final ItemStack[] had = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
	private final List<Off> off = new ArrayList<>();
	/** When all the lamps of a suit that is being put on are on. */
	private long completes = Long.MIN_VALUE / 2;
	private boolean stepped;

	private static final int NANO_ALL = (1 << SuitPart.values().length) - 1;

	private BodyAnim() {
		Arrays.fill(placed, Long.MIN_VALUE / 2);
		Arrays.fill(nanoOn, Long.MIN_VALUE / 2);
		Arrays.fill(nanoOff, Long.MIN_VALUE / 2);
	}

	/**
	 * What the model needs for one frame.
	 *
	 * @param since ticks since each part of a suit is in its place, or less than 0 while it is on its way there
	 */
	public record Frame(float[] pose, float[] since) {

		/** How far the nanites of the Iron Spider are over it. */
		public float closed(SuitPart part) {
			return Mth.clamp(since[part.ordinal()] / SPREAD, 0f, 1f);
		}
	}

	/** A piece somebody has just taken off, on one frame. */
	public record Leaving(ItemStack stack, EquipmentSlot slot, SuitPlates plates) {
	}

	/** @param up how far its visor was lifted, for a helmet */
	private record Off(ItemStack stack, SuitPiece piece, long since, float up) {

		private float at(long time, float partial) {
			return PlateSequence.leaving(piece, time - since + partial);
		}
	}

	public static void register() {
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			Set<Integer> awaiting = new HashSet<>();
			for (Entity e : level.entitiesForRendering()) {
				if (e instanceof FlyingSuitPiece piece && piece.wearerId() >= 0) awaiting.add(piece.wearerId());
			}
			for (Player player : level.players()) of(player).tick(level, player, awaiting.contains(player.getId()));
		});
	}

	private static BodyAnim of(Player player) {
		return ALL.computeIfAbsent(player, p -> new BodyAnim());
	}

	/** What the nanites make at the end of the right arm. */
	public record Tool(NanoSuit.Weapon weapon, float grown) {
	}

	/** Null when it is just a hand. */
	public static Tool tool(Player player, float partial) {
		BodyAnim anim = of(player);
		float grown = Mth.lerp(partial, anim.toolBefore, anim.toolNow);
		return grown <= 0.01f ? null : new Tool(anim.tool, grown);
	}

	/** How far the thrusters on the back of the Mark 50 are out, or of the Mark 85 while it is pushed. */
	public static float thrusters(Player player, float partial) {
		BodyAnim anim = of(player);
		return Mth.lerp(partial, anim.thrustBefore, anim.thrustNow);
	}

	/** How far the boots of a suit of nanites are one big thruster, 0 to 1. */
	public static float jets(Player player, float partial) {
		BodyAnim anim = of(player);
		return Mth.lerp(partial, anim.jetsBefore, anim.jetsNow);
	}

	/** How far the Mark 50 is over that part, 0 to 1: what the dissolve of its texture is given. */
	public static float nano(Player player, SuitPart part, float partial) {
		BodyAnim anim = of(player);
		int i = part.ordinal();
		// Has just come, and is only noticed at the end of this tick: no flash of a finished part before then.
		if (anim.nanoParts != null && !anim.nanoParts.contains(part) && NanoSuit.worn(player).contains(part)) return 0f;
		boolean alone = (anim.nanoAlone & 1 << i) != 0;
		long time = player.level().getGameTime();
		float on = Mth.clamp((time - anim.nanoOn[i] + partial) / (alone ? NanoSuit.PART : NanoSuit.FORM), 0f, 1f);
		if ((anim.nanoFolding & 1 << i) != 0) on = Math.min(on, Mth.clamp(1f - (time - anim.nanoOff[i] + partial) / (anim.folds ? NanoSuit.FOLD : NanoSuit.PART), 0f, 1f));
		return on <= 0f || on >= 1f || anim.folds || !alone && anim.nanoFolding == 0 ? on : Mth.lerp(on, NANO_FROM[i], NANO_TO[i]);
	}

	/** When the wave from the reactor enters each part and is done with it, in the order of the enum. From the masks, see tools/gen_suit_models.py. */
	private static final float[] NANO_FROM = {0.34f, 0.04f, 0.01f, 0.15f, 0.15f, 0.17f, 0.17f, 0.17f};
	private static final float[] NANO_TO = {1f, 1f, 0.6f, 0.66f, 0.66f, 0.7f, 0.7f, 0.91f};

	/** The same for all of them. */
	public static float[] nano(Player player, float partial) {
		float[] all = new float[SuitPart.values().length];
		for (SuitPart part : SuitPart.values()) all[part.ordinal()] = nano(player, part, partial);
		return all;
	}

	private void nano(ClientLevel level, Player player, long time) {
		Set<SuitPart> parts = NanoSuit.worn(player);
		int folding = player.getAttachedOrElse(McuAttachments.NANO_FOLDING, 0);
		folds = folding == NANO_ALL;
		if (nanoParts != null && !parts.equals(nanoParts)) {
			int fresh = 0;
			for (SuitPart part : parts) if (!nanoParts.contains(part)) fresh |= 1 << part.ordinal();
			boolean alone = Integer.bitCount(fresh) == 1;
			if (fresh != 0 && !alone) {
				formed = time;
				if (player.tickCount > ARRIVES && ReactorTaps.call(player, Integer.bitCount(fresh))) {
					formed += ReactorTaps.SECOND;
					tapped = time;
					tapping = -1f;
					if (gesture == Gesture.CALL) gesture = null; // that hand has something else to do
				}
			}
			for (SuitPart part : parts) {
				int bit = 1 << part.ordinal();
				if ((fresh & bit) == 0) continue;
				nanoOn[part.ordinal()] = alone ? time : formed;
				nanoAlone = alone ? nanoAlone | bit : nanoAlone & ~bit;
			}
		}
		nanoParts = parts;
		for (SuitPart part : SuitPart.values()) if ((folding & ~nanoFolding & 1 << part.ordinal()) != 0) nanoOff[part.ordinal()] = time;
		nanoFolding = folding;
		taps(level, player, time);
		if (time < formed) {
			// Nothing has come out yet.
		} else if (time - formed < NanoSuit.FORM || folds) {
			NanoFx.flow(level, player, nano(player, SuitPart.TORSO, 0f));
		} else {
			for (SuitPart part : parts) {
				float covered = nano(player, part, 0f);
				if (covered < 1f) NanoFx.stream(level, player, part);
			}
		}
		NanoSuit.Weapon wanted = NanoSuit.Weapon.of(player);
		if (channel.equals(NanoSuit.Weapon.SHIELD.id.toString())) toolUsed = time;
		toolBefore = toolNow;
		boolean out = time - toolUsed < TOOL_STAYS && NanoSuit.armed(player);
		if (tool != wanted || !out) {
			toolNow = Math.max(0f, toolNow - 0.34f);
			if (toolNow == 0f) tool = wanted;
		} else {
			toolNow = Math.min(1f, toolNow + 0.2f);
		}
		thrustBefore = thrustNow;
		jetsBefore = jetsNow;
		boolean reshaped = FlightBoost.isReshaped(player) && FastFlight.isFast(player);
		jetsNow = Mth.clamp(jetsNow + (reshaped ? 0.1f : -0.12f), 0f, 1f);
		boolean thrusts = reshaped || NanoSuit.thrusts(player) && (time - thrust < THRUST_STAYS || FastFlight.isFast(player));
		thrustNow = Mth.clamp(thrustNow + (thrusts ? 0.2f : -0.12f), 0f, 1f);
	}

	/** Cut short, they leave a suit that spreads from where it is: it has been on since the call. */
	private void taps(ClientLevel level, Player player, long time) {
		if (time < formed && (folds || player.isDeadOrDying() || CaseStep.isPlaying(player) || isHolding(player))) {
			for (int i = 0; i < nanoOn.length; i++) nanoOn[i] = Math.min(nanoOn[i], time);
			formed = time;
			tapped = Long.MIN_VALUE / 2;
			ReactorTapView.comesOut(level, player);
		}
		float age = tapAge(time);
		if (age >= 0f) ReactorTapView.tick(level, player, tapping, age);
		tapping = age;
	}

	/** A power that has the arms for as long as it is held. */
	private static boolean isHolding(Player player) {
		ChannelState held = player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE);
		return held.isActive() && Gesture.of(held.ability()) != null;
	}

	private float tapAge(long time) {
		return time - tapped >= ReactorTaps.OVER ? -1f : time - tapped;
	}

	/** Ticks since the hand left to tap the reactor of the chest, or less than 0. */
	public static float taps(Player player, float partial) {
		float age = of(player).tapAge(player.level().getGameTime());
		return age < 0f ? -1f : age + partial;
	}

	/** Ticks a weapon stays out after it was used. */
	private static final int TOOL_STAYS = NanoMatter.STAYS;
	/** Same for the thrusters on the back. */
	private static final int THRUST_STAYS = 24;
	private long thrust = Long.MIN_VALUE / 2;
	private float thrustNow, thrustBefore, jetsNow, jetsBefore;

	/** In the air a tick ago. Null for somebody who only comes into sight: they took off long before. */
	private Boolean flew;

	/** A power was just used. */
	public static void cast(Player player, String ability) {
		if (ability.equals(NanoSuit.BOOST.toString())) of(player).thrust = player.level().getGameTime();
		else if (ability.startsWith("mcu:nano_") && !ability.equals(NanoSuit.REPAIR.toString())) of(player).toolUsed = player.level().getGameTime();
		if (ability.equals(IronSpider.LEGS.toString())) SuitLimbs.strike(player);
		OwnWeapons.cast(player, ability);
		HumanoidArm arm = GunHold.arm(player, ability);
		if (GunHold.gun(ability) != null && GunHold.of(player, 1f, 1f, 0f) instanceof GunHold.Frame gun && gun.arm() == arm) {
			of(player).shot = player.level().getGameTime();
			return;
		}
		Gesture gesture = GunHold.gun(ability) != null ? Gesture.POINT : Gesture.of(ability);
		if (gesture == null || gesture == Gesture.CALL && player.level().getGameTime() < of(player).formed) return; // the call itself may be heard of last
		of(player).play(gesture, player.level().getGameTime());
		of(player).armed = arm;
	}

	/** How that player holds a gun that takes both hands; null without one. @param free how much of the arms nothing else needs */
	public static GunHold.Frame gun(Player player, float partial, float free) {
		float[] p = frame(player, partial).pose;
		return GunHold.of(player, GunHold.smooth(p[RAISED]), free * (1f - Math.max(p[RIGHT], p[LEFT])), 0f);
	}

	/** Whether what the right arm of a gesture does is done with the left one. @param armed the one with the weapon it takes, or null */
	private static boolean isLeft(Player player, HumanoidArm armed) {
		return armed == null ? SuitParts.isLeftHanded(player) || PulledFlight.arm(player) == HumanoidArm.LEFT : armed == HumanoidArm.LEFT;
	}

	private void play(Gesture next, long time) {
		gesture = next;
		started = time;
		armed = null;
	}

	/** Flying with a suit, the cloak or a hammer. One's own game knows at once, the server tells about the others. */
	public static boolean flies(Player player) {
		return player == Minecraft.getInstance().player ? HoverFlight.isReady(player) && player.getAbilities().flying : HoverFlight.isUp(player);
	}

	/** How much the weapon held in that arm pulls its owner through the air: 0 as long as they hang there. */
	public static float pull(Player player, HumanoidArm arm, float partial) {
		BodyAnim anim = of(player);
		return PulledFlight.share(Mth.lerp(partial, anim.before[PULL], anim.now[PULL]), arm);
	}

	/** Degrees the body leans forward. */
	public static float lean(Player player, float partial) {
		BodyAnim anim = of(player);
		return Mth.lerp(partial, anim.before[LEAN], anim.now[LEAN]);
	}

	/** Degrees to the right. */
	public static float roll(Player player, float partial) {
		BodyAnim anim = of(player);
		return Mth.lerp(partial, anim.before[ROLL], anim.now[ROLL]);
	}

	/** How far the right leg is out in front, 0 to 1. */
	public static float kicks(Player player, float partial) {
		BodyAnim anim = of(player);
		return Mth.lerp(partial, anim.before[KICK], anim.now[KICK]);
	}

	/** 1 right after a shot, then back to 0: pushes the first person arm back. */
	public static float kick(Player player, float partial) {
		BodyAnim anim = of(player);
		if (SuitParts.isLeftHanded(player) || anim.armed == HumanoidArm.LEFT || anim.gesture != Gesture.POINT && anim.gesture != Gesture.SWEEP) return 0f;
		float age = player.level().getGameTime() - anim.started + partial;
		return age < 0 || age > 7 ? 0f : (1 - age / 7) * (1 - age / 7);
	}

	private void tick(ClientLevel level, Player player, boolean awaiting) {
		System.arraycopy(now, 0, before, 0, SIZE);
		long time = level.getGameTime();
		suit(level, player, time);
		hulk(level, player, time);
		nano(level, player, time);
		boolean flying = flies(player);
		if (flying && Boolean.FALSE.equals(flew)) {
			ThrusterFx.takeOff(level, player);
			ThorFlightFx.takeOff(level, player);
		}
		flew = flying;
		if (player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof MarkSuitPieceItem helmet) crude = helmet.suit().crude();
		boolean opened = player.getAttachedOrElse(McuAttachments.HELMET_OPEN, false);
		if (open != null && open != opened) visor(opened, time);
		open = opened;
		double shutting = time - moved;
		if (!open && shutting >= PlateSequence.CLICK && shutting < PlateSequence.CLICK + 1 && plated(player, SuitPiece.HELMET)) SuitUpFx.click(level, player, SuitPart.HELMET.place(player));
		if (awaiting) awaited = time;

		Gesture.Target target = new Gesture.Target();
		ChannelState held = player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE);
		if (!held.ability().equals(channel)) {
			channel = held.ability();
			channelStart = time;
		}
		int grip = WallCrawl.known(player);
		if (grip != gripped) {
			gripped = grip;
			player.refreshDimensions();
		}
		WebLine web = player.getAttached(McuAttachments.WEB_LINE);
		Gesture holding = held.isActive() ? Gesture.of(channel) : null;
		if (player.isDeadOrDying() || CaseStep.isPlaying(player)) { // the suitcase has the arms, see CasePose
			gesture = null;
		} else if (holding == Gesture.HANG && grip == WallCrawl.HEAD_DOWN) {
			target = Gesture.HEAD_DOWN.at(0);
		} else if (holding != null) {
			target = holding.at(time - channelStart);
		} else if (gesture != null && time - started < gesture.life) {
			target = gesture.at(time - started);
		} else if (grip != WallCrawl.NONE) {
			boolean moves = player.position().distanceToSqr(player.xo, player.yo, player.zo) > 1.0E-4;
			target = Gesture.CRAWL.at(moves ? time : 0);
		} else if (WebWings.glides(player)) {
			target = Gesture.GLIDE.at(0);
		} else if (ChaosGlide.glides(player)) {
			target = Gesture.HOVER.at(0);
		} else if (time >= formed && time - formed < NanoSuit.FORM || folds) {
			target = Gesture.FLOW.at(0);
		} else if (SuitStep.isStepping(player)) {
			target = Gesture.STEP_IN.at(0);
		} else if (time - awaited < KEEP_OPEN) {
			target = Gesture.ASSEMBLE.at(0);
		}

		HumanoidArm puller = PulledFlight.arm(player);
		HammerSpinView.Frame spin = HammerSpinView.frame(player, 1f);
		if (holding != Gesture.PARRY && (holding != null || gesture != null)) target = isLeft(player, holding != null ? GunHold.arm(player, channel) : time - started < gesture.life ? armed : null) ? target.mirrored() : target;

		if (holding == null && !player.isDeadOrDying()) target = HammerSpinView.arm(player, target);

		// The whole body faces what it aims at, not only the head.
		boolean raised = time - shot < STAYS_UP;
		if (target.aim > 0f || raised) player.yBodyRot = Mth.rotLerp(0.6f, player.yBodyRot, player.getYHeadRot());

		boolean air = flies(player) && !player.onGround() && !player.isPassenger();
		float lean = target.lean, roll = 0f;
		boolean fast = false;
		if (air) {
			Vec3 moved = new Vec3(player.getX() - player.xo, 0, player.getZ() - player.zo);
			Vec3 ahead = Vec3.directionFromRotation(0f, player.yBodyRot);
			fast = FastFlight.isFast(player) && moved.length() + Math.abs(player.getY() - player.yo) > 0.35;
			if (fast) {
				// Stretched out along the way one goes, and leaning into the turns like a plane.
				if (moved.length() > 0.1) player.yBodyRot = Mth.rotLerp(0.5f, player.yBodyRot, (float) Math.toDegrees(Math.atan2(-moved.x, moved.z)));
				lean += Mth.clamp((float) Math.toDegrees(Math.atan2(moved.length(), player.getY() - player.yo)), 12f, 155f);
				roll = Mth.clamp(Mth.wrapDegrees(player.yBodyRot - player.yBodyRotO) * 5f, -50f, 50f);
			} else {
				lean += Mth.clamp((float) moved.dot(ahead) * 95f, -25f, 60f);
				roll = Mth.clamp((float) moved.dot(new Vec3(-ahead.z, 0, ahead.x)) * 45f, -28f, 28f);
			}
			ThrusterFx.tick(level, player, now[LEAN], fast);
		}
		if (grip == WallCrawl.CEILING) {
			roll = 180f; // feet up there
		} else if (web != null && !player.onGround()) {
			// In line with the web, as anything that hangs. The body faces the way it swings.
			Vec3 moved = new Vec3(player.getX() - player.xo, 0, player.getZ() - player.zo);
			if (moved.length() > 0.15) {
				float way = (float) Math.toDegrees(Math.atan2(-moved.x, moved.z));
				if (Math.abs(Mth.wrapDegrees(way - player.getYHeadRot())) > 90f) way += 180f; // swinging back
				player.yBodyRot = Mth.rotLerp(0.3f, player.yBodyRot, way);
			}
			Vec3 up = web.anchor().subtract(player.position().add(0, HIPS, 0)).normalize().scale(grip == WallCrawl.HEAD_DOWN ? -1 : 1);
			Vec3 ahead = Vec3.directionFromRotation(0f, player.yBodyRot);
			lean = (float) Math.toDegrees(Math.asin(Mth.clamp(up.dot(ahead), -1, 1)));
			roll = (float) Math.toDegrees(Math.atan2(up.dot(new Vec3(-ahead.z, 0, ahead.x)), up.y));
		}
		boolean wings = com.mcumod.phases.falcon.FalconFlight.glides(player);
		if (wings) air = fast = true; // the wings do the work: arms along the body, legs together
		float[] right = air ? new float[]{fast ? 0.05f : 0.12f, 0f, fast ? 0.07f : 0.16f} : null; // along the body
		float[] left = air ? new float[]{fast ? 0.05f : 0.12f, 0f, fast ? -0.07f : -0.16f} : null;
		if (puller != null) {
			Vec3 moves = new Vec3(player.getX() - player.xo, player.getY() - player.yo, player.getZ() - player.zo).yRot(player.yBodyRot * Mth.DEG_TO_RAD);
			glide(PULL, PulledFlight.pull(moves) * PulledFlight.side(puller), SLOW_GLIDE);
			PulledFlight.stretch(puller, puller == HumanoidArm.RIGHT ? right : left, moves, now[LEAN], HammerSpinView.pullLeft(spin, puller, now[PULL]));
		} else {
			glide(PULL, 0f, SLOW_GLIDE);
		}
		float speed = puller == null ? GLIDE : spin != null ? SLOW_GLIDE : SLOW_GLIDE * 1.4f; // it swings from one way to another with the weight of what it holds
		arm(RX, RIGHT, target.right, target.rightWeight, right, speed);
		arm(LX, LEFT, target.left, target.leftWeight, left, speed);
		glide(AIM, target.aim, GLIDE);
		glide(LEAN, lean, air ? SLOW_GLIDE : GLIDE * 0.7f);
		glide(ROLL, now[ROLL] + Mth.wrapDegrees(roll - now[ROLL]), web != null ? 0.35f : SLOW_GLIDE); // the short way round
		glide(AIR, air || web != null || WebWings.glides(player) || ChaosGlide.glides(player) ? 1f : 0f, SLOW_GLIDE);
		glide(LEGS, target.legs, GLIDE);
		glide(KICK, target.kick, GLIDE);
		glide(RAISED, raised ? 1f : 0f, GLIDE);
	}

	/** @param flying where it is in the air, for as long as no gesture needs it; null on the ground */
	private void arm(int first, int weight, float[] wanted, float wantedWeight, float[] flying, float flyingSpeed) {
		float[] to = wanted;
		float w = wantedWeight, speed = GLIDE;
		if (w == 0f && flying != null) {
			to = flying;
			w = 1f;
			speed = flyingSpeed;
		}
		for (int i = 0; i < 3; i++) {
			if (w == 0f) continue; // fades out from where it is
			if (now[weight] < 0.05f) now[first + i] = before[first + i] = to[i];
			else glide(first + i, to[i], speed);
		}
		glide(weight, w, GLIDE);
	}

	private void glide(int i, float to, float speed) {
		now[i] += (to - now[i]) * speed;
	}

	/** Notices who becomes the Hulk, or stops being him, whatever the reason. */
	private void hulk(ClientLevel level, Player player, long time) {
		boolean is = player.getAttachedOrElse(McuAttachments.HERO_PROFILE, HeroProfile.NONE).transformed();
		if (hulk != null && hulk != is) {
			turned = time;
			if (!player.isDeadOrDying()) play(is ? Gesture.TRANSFORM : Gesture.CALM, time);
		}
		hulk = is;
		if (time - turned <= HulkAbilities.GROW) HulkFx.tick(level, player, time - turned, is);
	}

	/** 0 an ordinary body, 1 the Hulk, in between while changing. */
	public static float bulk(Player player, float partial) {
		BodyAnim anim = of(player);
		if (anim.hulk == null) return player.getAttachedOrElse(McuAttachments.HERO_PROFILE, HeroProfile.NONE).transformed() ? 1f : 0f;
		float age = player.level().getGameTime() - anim.turned + partial;
		return HulkAbilities.bulk(anim.hulk, age);
	}

	/** It changes its way, from wherever it is by then. */
	private void visor(boolean opens, long time) {
		float now = lifted(time), back = 0f;
		for (float t = 0f; t <= (crude ? PlateSequence.HEAVES : PlateSequence.OPEN); t += 0.25f) {
			if (Math.abs(visor(opens, t) - now) < Math.abs(visor(opens, back) - now)) back = t;
		}
		moved = time - back;
	}

	/** 1 a closed helmet, 0 an open one, in between while it folds behind the neck: for those without plates. */
	public static float helmet(Player player, float partial) {
		BodyAnim anim = of(player);
		if (anim.open == null) return player.getAttachedOrElse(McuAttachments.HELMET_OPEN, false) ? 0f : 1f;
		float done = (float) Mth.smoothstep(Mth.clamp((float) (player.level().getGameTime() - anim.moved + partial) / HELMET, 0f, 1f));
		return anim.open ? 1f - done : done;
	}

	/** Worn piece by piece like any armour, but made of nanites: they spread instead of clamping shut. */
	public static boolean spreads(SuitDefinition suit) {
		return suit == Phase3Suits.IRON_SPIDER;
	}

	/** Where they run to, by {@link SuitPiece}. */
	private static final SuitPart[] NANITES = {SuitPart.BOOTS, SuitPart.LEGS, SuitPart.TORSO, SuitPart.HELMET};

	/** Notices the pieces that were just put on, or taken off. */
	private void suit(ClientLevel level, Player player, long time) {
		boolean first = worn == null, stepping = SuitStep.isStepping(player), folding = CaseStep.isPlaying(player), closed = false;
		if (first) worn = new Item[]{Items.AIR, Items.AIR, Items.AIR, Items.AIR};
		ItemStack plate = player.getItemBySlot(EquipmentSlot.CHEST);
		Set<SuitPart> parts = SuitParts.of(plate);
		if (!first && plate.getItem() == worn[SuitPiece.CHEST.ordinal()] && !NanoSuit.wears(player, SuitPiece.CHEST)) {
			for (SuitPart part : SuitPart.values()) {
				if (parts.contains(part) == chest.contains(part)) continue;
				if (parts.contains(part)) {
					place(player, part, time, false);
					closed = true;
				} else {
					SuitUpFx.release(level, player, part.place(player));
				}
			}
			if (!parts.equals(chest)) had[SuitPiece.CHEST.ordinal()] = plate.copy();
		}
		chest = parts;
		for (SuitPiece piece : SuitPiece.values()) {
			int i = piece.ordinal();
			ItemStack stack = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)), before = had[i];
			Item item = stack.getItem();
			if (item == worn[i]) continue;
			Item old = worn[i];
			boolean gone = comesOff(player, piece);
			worn[i] = item;
			had[i] = stack.copy();
			if (first || stepping || folding) continue; // the plates themselves were seen closing
			if (item instanceof MarkSuitPieceItem nano && nano.equipMode() == SuitEquipMode.NANOTECH) continue; // see nano()
			if (old instanceof MarkSuitPieceItem nano && nano.equipMode() == SuitEquipMode.NANOTECH) continue; // it was seen leaving
			boolean handled = PlatformStep.isHandled(player);
			if (gone) off.add(new Off(before, piece, time, piece == SuitPiece.HELMET ? lifted(time) : 0f));
			if (goesOver(old) && item instanceof MarkSuitPieceItem) continue;
			if (item instanceof MarkSuitPieceItem put && spreads(put.suit())) {
				closed = true;
				for (SuitPart part : SuitPart.values()) if (part.piece() == piece) placed[part.ordinal()] = time;
				CastFxHandler.sound(level, player, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 0.6f, 1.8f);
				continue;
			}
			if (item instanceof MarkSuitPieceItem put && put.suit().isPowered()) {
				closed = true;
				if (handled) {
					SuitUpFx.release(level, player, piece);
					if (put.equipMode().isPlated()) for (SuitPart part : SuitPart.values()) if (part.piece() == piece) lights(part, time);
				} else if (put.equipMode().isPlated()) {
					for (SuitPart part : SuitPart.values()) if (part.piece() == piece && (piece != SuitPiece.CHEST || parts.contains(part))) place(player, part, time + (off.stream().anyMatch(one -> one.piece == piece) ? PlateSequence.LEAVES : 0), parts.size() > 1);
				} else {
					SuitUpFx.clamp(level, player, piece);
				}
			} else if (old instanceof MarkSuitPieceItem it && it.suit().isPowered()) {
				SuitUpFx.release(level, player, piece);
			}
		}
		for (int i = 0; i < 4; i++) {
			if (worn[i] instanceof MarkSuitPieceItem on && spreads(on.suit()) && time - placed[NANITES[i].ordinal()] < SPREAD) NanoFx.stream(level, player, NANITES[i]);
		}
		// Somebody has just stepped into it: the lamps come on once it has shut.
		if (stepped && !stepping) for (SuitPart part : SuitPart.values()) if (plated(player, part.piece())) lights(part, time);
		stepped = stepping;
		off.removeIf(piece -> piece.at(time, 0f) <= -PlateSequence.COMES || !player.isAlive() || flies(player, piece));
		shut(level, player, time);
		if (closed && !SuitParts.isShare(plate) && isWhole()) {
			completes = time;
			for (SuitPart part : SuitPart.values()) if (plated(player, part.piece())) completes = Math.max(completes, placed[part.ordinal()] + later[part.ordinal()] + PlateSequence.shut(part.piece()) + 2);
		}
		if (time != completes || !isWhole()) return;
		play(Gesture.READY, time);
		awaited = Long.MIN_VALUE / 2;
		SuitUpFx.complete(level, player);
	}

	/** Plates that somebody no longer has on, which this has not noticed yet. The Hulkbuster goes over another suit, which is there all along. */
	private boolean comesOff(Player player, SuitPiece piece) {
		if (worn == null || SuitStep.isStepping(player) || CaseStep.isPlaying(player) || !player.isAlive()) return false;
		Item on = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem();
		return on != worn[piece.ordinal()] && worn[piece.ordinal()] instanceof MarkSuitPieceItem old && old.equipMode().isPlated() && !goesOver(on)
				&& !(on instanceof MarkSuitPieceItem nano && nano.equipMode() == SuitEquipMode.NANOTECH) && !(PlatformStep.isHandled(player));
	}

	private float lifted(long time) {
		return open == null ? 0f : visor(open, (float) (time - moved));
	}

	/** How far up the front of the helmet they have on is, that long after it began to move. */
	private float visor(boolean opens, float t) {
		return crude ? PlateSequence.heavyVisor(opens, t) : PlateSequence.visor(opens, t);
	}

	private static boolean goesOver(Item item) {
		return item instanceof MarkSuitPieceItem piece && piece.equipMode() == SuitEquipMode.ORBITAL;
	}

	/** Four pieces of the same suit. */
	private boolean isWhole() {
		if (!(worn[0] instanceof MarkSuitPieceItem one)) return false;
		for (Item item : worn) if (!(item instanceof MarkSuitPieceItem other) || other.suit() != one.suit()) return false;
		return true;
	}

	private static boolean plated(Player player, SuitPiece piece) {
		return player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem on && on.equipMode().isPlated();
	}

	/** Its plates have been seen shutting already: only its lamps are left. */
	private void lights(SuitPart part, long time) {
		placed[part.ordinal()] = time - PlateSequence.shut(part.piece());
		later[part.ordinal()] = 0;
	}

	/** It has come through the air, wide open by now; put on by hand, it still has to come round from behind. */
	private void place(Player player, SuitPart part, long time, boolean whole) {
		placed[part.ordinal()] = time + (came(player, part) ? 0 : PlateSequence.COMES);
		later[part.ordinal()] = whole ? LATER[part.ordinal()] : 0;
	}

	private static boolean came(Player player, SuitPart part) {
		return !player.level().getEntitiesOfClass(FlyingSuitPiece.class, player.getBoundingBox().inflate(3), piece -> piece.target() == player && piece.isWorn() && piece.parts().contains(part)).isEmpty();
	}

	/** It has left on its own: that is the one to be seen. */
	private static boolean flies(Player player, Off piece) {
		if (player.level().getGameTime() - piece.since >= 4) return false;
		Set<SuitPart> parts = SuitParts.of(piece.stack);
		return !player.level().getEntitiesOfClass(SuitAloft.class, player.getBoundingBox().inflate(64), one -> one.going(0f) < 6f && !Collections.disjoint(one.parts(), parts)
				&& one.plan().from().distanceToSqr(player.position()) < Mth.square(3 + 3.5 * Math.max(0, one.going(0f)))).isEmpty();
	}

	/** Metal on metal, when a piece is in its place and each time one of its plates shuts. */
	private void shut(ClientLevel level, Player player, long time) {
		for (SuitPart part : SuitPart.values()) {
			long on = time - placed[part.ordinal()], t = on - later[part.ordinal()];
			if (on < 0 || t > PlateSequence.shut(part.piece()) || !plated(player, part.piece())) continue;
			Vec3 at = Hulkbuster.place(part, player.getItemBySlot(ArmorGantryBlockEntity.slotOf(part.piece())), player);
			if (on == 0) SuitUpFx.clamp(level, player, at);
			for (Plate plate : SuitPlates.of(part)) if (t >= plate.meets() && t - 1 < plate.meets()) SuitUpFx.click(level, player, at);
		}
	}

	// ------------------------------------------------------------------------------------------------ rendering

	private static float framePartial;

	/** The very instant the bodies of this frame are drawn at. */
	public static float framePartial() {
		return framePartial;
	}

	public static Frame extract(Player player, float partial) {
		framePartial = partial;
		return frame(player, partial);
	}

	public static Frame frame(Player player, float partial) {
		BodyAnim anim = of(player);
		float[] pose = new float[SIZE];
		for (int i = 0; i < SIZE; i++) pose[i] = Mth.lerp(partial, anim.before[i], anim.now[i]);
		float[] since = new float[SuitPart.values().length];
		long time = player.level().getGameTime();
		for (SuitPart part : SuitPart.values()) since[part.ordinal()] = anim.isNew(player, part) ? begins(player, part) : time - anim.placed[part.ordinal()] + partial;
		return new Frame(pose, since);
	}

	/** Has just come, and is only noticed at the end of this tick: as open already as it will be then. */
	private boolean isNew(Player player, SuitPart part) {
		if (worn == null || SuitStep.isStepping(player) || CaseStep.isPlaying(player)) return false;
		ItemStack on = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(part.piece()));
		if (!(on.getItem() instanceof MarkSuitPieceItem piece) || !piece.equipMode().isPlated() && !spreads(piece.suit())) return false;
		return on.getItem() != worn[part.piece().ordinal()] || part.piece() == SuitPiece.CHEST && SuitParts.of(on).contains(part) && !chest.contains(part);
	}

	private static float begins(Player player, SuitPart part) {
		if (PlatformStep.isHandled(player)) return PlateSequence.shut(part.piece());
		return came(player, part) ? 0f : -PlateSequence.COMES;
	}

	/** How the plates of what that player wears are open, whoever looks and whoever the suit belongs to; null when nothing of it moves. */
	public static SuitPlates plates(Player player, float partial) {
		BodyAnim anim = of(player);
		Frame frame = frame(player, partial);
		SuitPlates plates = null;
		for (SuitPart part : SuitPart.values()) {
			int i = part.ordinal();
			if (frame.since[i] >= anim.later[i] + PlateSequence.done(part.piece()) || !plated(player, part.piece())) continue;
			if (plates == null) plates = SuitPlates.shut(true);
			plates.at(part, frame.since[i] < 0f ? frame.since[i] : Math.max(0f, frame.since[i] - anim.later[i]));
			plates.coming()[i] = Math.min(0f, frame.since[i]);
		}
		if (anim.open == null || !plated(player, SuitPiece.HELMET)) return plates;
		float t = (float) (player.level().getGameTime() - anim.moved + partial), up = anim.visor(anim.open, t), eyes = PlateSequence.eyes(anim.open, t);
		if (up <= 0f && eyes >= 1f) return plates;
		if (plates == null) plates = SuitPlates.shut(true);
		plates.visor(up, eyes);
		return plates;
	}

	/** What that player has just taken off by hand. */
	public static List<Leaving> leaving(Player player, float partial) {
		BodyAnim anim = of(player);
		List<Leaving> all = new ArrayList<>();
		long time = player.level().getGameTime();
		List<Off> off = new ArrayList<>(anim.off);
		// Only noticed at the end of this tick: still there until then.
		for (SuitPiece piece : SuitPiece.values()) {
			if (anim.comesOff(player, piece)) off.add(new Off(anim.had[piece.ordinal()], piece, time + 1, piece == SuitPiece.HELMET ? anim.lifted(time) : 0f));
		}
		for (Off piece : off) {
			if (flies(player, piece)) continue;
			float t = piece.at(time, partial);
			SuitPlates plates = SuitPlates.shut(true);
			for (SuitPart part : SuitPart.values()) {
				if (part.piece() != piece.piece) continue;
				plates.at(part, t);
				plates.coming()[part.ordinal()] = Math.min(0f, t);
			}
			if (piece.up > 0f) plates.visor(piece.up, 0f);
			all.add(new Leaving(piece.stack, ArmorGantryBlockEntity.slotOf(piece.piece), plates));
		}
		return all;
	}

	/** Limbs of somebody standing still, in radians: head x, y; right arm x, y, z; left arm x, y, z; legs apart. */
	public static float[] standing(Player player, float partial) {
		float[] p = frame(player, partial).pose, out = new float[9];
		out[0] = player.getXRot(partial) * Mth.DEG_TO_RAD;
		out[1] = Mth.wrapDegrees(Mth.rotLerp(partial, player.yHeadRotO, player.yHeadRot) - Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot)) * Mth.DEG_TO_RAD;
		for (int i = 0; i < 3; i++) {
			out[2 + i] = p[RX + i] * p[RIGHT];
			out[5 + i] = p[LX + i] * p[LEFT];
		}
		out[8] = p[LEGS];
		return out;
	}

	public static float leanOf(AvatarRenderState state) {
		Frame frame = state.getData(McuRenderData.BODY);
		return frame == null ? 0f : frame.pose[LEAN];
	}

	public static float rollOf(AvatarRenderState state) {
		Frame frame = state.getData(McuRenderData.BODY);
		return frame == null ? 0f : frame.pose[ROLL];
	}

	/** How much the weapon in that arm pulls. */
	public static float pullOf(AvatarRenderState state, HumanoidArm arm) {
		Frame frame = state.getData(McuRenderData.BODY);
		return frame == null ? 0f : PulledFlight.share(frame.pose[PULL], arm);
	}

	/** Last word on the limbs, after the vanilla animation. */
	public static void apply(HumanoidModel<?> model, AvatarRenderState state) {
		float bulk = state.getDataOrDefault(McuRenderData.BULK, 0f);
		if (bulk > 0f) model.head.xScale = model.head.yScale = model.head.zScale = 1f - 0.14f * bulk; // small above such shoulders
		Frame frame = state.getData(McuRenderData.BODY);
		if (frame == null) return;
		float[] p = frame.pose;
		float aimX = model.head.xRot * p[AIM], aimY = model.head.yRot * p[AIM];
		// Head down, up is down and left is right.
		float upright = Mth.clamp(Mth.cos(p[ROLL] * Mth.DEG_TO_RAD) * 3f, -1f, 1f);
		model.head.xRot *= upright;
		model.head.yRot *= upright;
		blend(model.rightArm, p, RX, p[RIGHT], aimX, aimY);
		blend(model.leftArm, p, LX, p[LEFT], aimX, aimY);
		ReactorTapView.pose(model, state);
		float air = p[AIR];
		model.rightLeg.xRot = Mth.lerp(air, model.rightLeg.xRot, 0.1f);
		model.leftLeg.xRot = Mth.lerp(air, model.leftLeg.xRot, 0.02f);
		model.rightLeg.zRot += p[LEGS];
		model.leftLeg.zRot -= p[LEGS];
		float jets = state.getDataOrDefault(McuRenderData.NANO_JETS, 0f);
		if (jets > 0f) for (ModelPart leg : new ModelPart[]{model.rightLeg, model.leftLeg}) { // each wears half of the thruster
			leg.xRot = Mth.lerp(jets, leg.xRot, 0.06f);
			leg.yRot *= 1 - jets;
			leg.zRot *= 1 - jets;
		}
		model.rightLeg.xRot = Mth.lerp(p[KICK], model.rightLeg.xRot, -1.5f);
		model.leftLeg.xRot = Mth.lerp(p[KICK], model.leftLeg.xRot, -0.35f);
		// The eyes stay on what is ahead.
		model.head.xRot = Math.max(-1.45f, model.head.xRot - p[LEAN] * Mth.DEG_TO_RAD * 0.9f);
	}

	private static void blend(net.minecraft.client.model.geom.ModelPart arm, float[] p, int first, float weight, float aimX, float aimY) {
		if (weight < 0.01f) return;
		arm.xRot = Mth.lerp(weight, arm.xRot, p[first] + aimX);
		arm.yRot = Mth.lerp(weight, arm.yRot, p[first + 1] + aimY);
		arm.zRot = Mth.lerp(weight, arm.zRot, p[first + 2]);
	}
}
