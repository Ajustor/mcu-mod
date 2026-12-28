package com.mcumod.client.anim;

import com.mcumod.client.fx.GantryFx;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.client.fx.NanoFx;
import com.mcumod.client.fx.CastFxHandler;
import com.mcumod.phases.phase3.ability.IronSpider;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.ability.WallCrawl;
import com.mcumod.phases.phase3.ability.WebWings;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.client.fx.SuitUpFx;
import com.mcumod.client.fx.ThrusterFx;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.client.fx.HulkFx;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.WebLine;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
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

	private static final int RX = 0, LX = 3, RIGHT = 6, LEFT = 7, AIM = 8, LEAN = 9, ROLL = 10, AIR = 11, LEGS = 12, SIZE = 13;
	private static final float GLIDE = 0.5f, SLOW_GLIDE = 0.22f;
	/** Ticks a piece takes to close on the body. */
	public static final int CLAMP = 9;
	/** The same for a piece whose nanites run over it (the Iron Spider): no plate closes. */
	private static final int SPREAD = 28;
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
	private long moved = Long.MIN_VALUE / 2;
	/** When the Mark 50 as a whole began to spread, and to flow back. */
	private long formed = Long.MIN_VALUE / 2;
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
	private final long[] parted = new long[SuitPart.values().length];
	private final long[] clamped = {Long.MIN_VALUE / 2, Long.MIN_VALUE / 2, Long.MIN_VALUE / 2, Long.MIN_VALUE / 2};

	private static final int NANO_ALL = (1 << SuitPart.values().length) - 1;

	private BodyAnim() {
		Arrays.fill(parted, Long.MIN_VALUE / 2);
		Arrays.fill(nanoOn, Long.MIN_VALUE / 2);
		Arrays.fill(nanoOff, Long.MIN_VALUE / 2);
	}

	/** What the model needs for one frame. */
	public record Frame(float[] pose, float[] clamp, float[] parts) {

		/** A part joins others that are already on. */
		public boolean isClosingPartly() {
			for (float part : parts) if (part < 1f) return clamp[SuitPiece.CHEST.ordinal()] >= 1f;
			return false;
		}

		public float closed(SuitPart part) {
			return Math.min(parts[part.ordinal()], clamp[SuitPiece.CHEST.ordinal()]);
		}
	}

	public static void register() {
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			Set<Integer> awaiting = new HashSet<>();
			for (Entity e : level.entitiesForRendering()) {
				if (e instanceof FlyingSuitPiece piece && piece.wearerId() >= 0) awaiting.add(piece.wearerId());
			}
			for (Player player : level.players()) if (GantryFx.tick(level, player)) awaiting.add(player.getId());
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

	/** How far the thrusters on the back of the Mark 50 are out. */
	public static float thrusters(Player player, float partial) {
		BodyAnim anim = of(player);
		return Mth.lerp(partial, anim.thrustBefore, anim.thrustNow);
	}

	/** How far the Mark 50 is over that part, 0 to 1: what the dissolve of its texture is given. */
	public static float nano(Player player, SuitPart part, float partial) {
		BodyAnim anim = of(player);
		int i = part.ordinal();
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
			if (fresh != 0 && !alone) formed = time;
			for (SuitPart part : parts) {
				int bit = 1 << part.ordinal();
				if ((fresh & bit) == 0) continue;
				nanoOn[part.ordinal()] = time;
				nanoAlone = alone ? nanoAlone | bit : nanoAlone & ~bit;
			}
		}
		nanoParts = parts;
		for (SuitPart part : SuitPart.values()) if ((folding & ~nanoFolding & 1 << part.ordinal()) != 0) nanoOff[part.ordinal()] = time;
		nanoFolding = folding;
		if (time - formed < NanoSuit.FORM || folds) {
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
		boolean thrusts = NanoSuit.thrusts(player) && (time - thrust < THRUST_STAYS || FastFlight.isFast(player));
		thrustNow = Mth.clamp(thrustNow + (thrusts ? 0.2f : -0.12f), 0f, 1f);
	}

	/** Ticks a weapon stays out after it was used. */
	private static final int TOOL_STAYS = 100;
	/** Same for the thrusters on the back. */
	private static final int THRUST_STAYS = 24;
	private long thrust = Long.MIN_VALUE / 2;
	private float thrustNow, thrustBefore;

	/** A power was just used. */
	public static void cast(Player player, String ability) {
		if (ability.equals(NanoSuit.BOOST.toString())) of(player).thrust = player.level().getGameTime();
		else if (ability.startsWith("mcu:nano_") && !ability.equals(NanoSuit.REPAIR.toString())) of(player).toolUsed = player.level().getGameTime();
		if (ability.equals(IronSpider.LEGS.toString())) SuitLimbs.strike(player);
		Gesture gesture = Gesture.of(ability);
		if (gesture != null) of(player).play(gesture, player.level().getGameTime());
	}

	private void play(Gesture next, long time) {
		gesture = next;
		started = time;
	}

	/** Flying with a suit or the cloak. One's own game knows at once, the server tells about the others. */
	public static boolean flies(Player player) {
		int state = player.getAttachedOrElse(McuAttachments.HERO_FLIGHT, 0);
		return player == Minecraft.getInstance().player ? state > 0 && player.getAbilities().flying : state == 2;
	}

	/** Degrees the body leans forward. */
	public static float lean(Player player, float partial) {
		BodyAnim anim = of(player);
		return Mth.lerp(partial, anim.before[LEAN], anim.now[LEAN]);
	}

	/** 1 right after a shot, then back to 0: pushes the first person arm back. */
	public static float kick(Player player, float partial) {
		BodyAnim anim = of(player);
		if (SuitParts.isLeftHanded(player) || anim.gesture != Gesture.POINT && anim.gesture != Gesture.SWEEP) return 0f;
		float age = player.level().getGameTime() - anim.started + partial;
		return age < 0 || age > 7 ? 0f : (1 - age / 7) * (1 - age / 7);
	}

	private void tick(ClientLevel level, Player player, boolean awaiting) {
		System.arraycopy(now, 0, before, 0, SIZE);
		long time = level.getGameTime();
		suit(level, player, time);
		hulk(level, player, time);
		nano(level, player, time);
		boolean opened = player.getAttachedOrElse(McuAttachments.HELMET_OPEN, false);
		if (open != null && open != opened) moved = time;
		open = opened;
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
		if (player.isDeadOrDying()) {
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
		} else if (time - formed < NanoSuit.FORM || folds) {
			target = Gesture.FLOW.at(0);
		} else if (SuitStep.isStepping(player)) {
			target = Gesture.STEP_IN.at(0);
		} else if (time - awaited < KEEP_OPEN) {
			target = Gesture.ASSEMBLE.at(0);
		}

		if (holding != Gesture.PARRY && (holding != null || gesture != null)) target = SuitParts.isLeftHanded(player) ? target.mirrored() : target;

		// The whole body faces what it aims at, not only the head.
		if (target.aim > 0f) player.yBodyRot = Mth.rotLerp(0.6f, player.yBodyRot, player.getYHeadRot());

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
		arm(RX, RIGHT, target.right, target.rightWeight, air, fast ? 0.05f : 0.12f, fast ? 0.07f : 0.16f);
		arm(LX, LEFT, target.left, target.leftWeight, air, fast ? 0.05f : 0.12f, fast ? -0.07f : -0.16f);
		glide(AIM, target.aim, GLIDE);
		glide(LEAN, lean, air ? SLOW_GLIDE : GLIDE * 0.7f);
		glide(ROLL, now[ROLL] + Mth.wrapDegrees(roll - now[ROLL]), web != null ? 0.35f : SLOW_GLIDE); // the short way round
		glide(AIR, air || web != null || WebWings.glides(player) ? 1f : 0f, SLOW_GLIDE);
		glide(LEGS, target.legs, GLIDE);
	}

	private void arm(int first, int weight, float[] wanted, float wantedWeight, boolean air, float flyX, float flyZ) {
		float[] to = wanted;
		float w = wantedWeight;
		if (w == 0f && air) { // along the body
			to = new float[]{flyX, 0f, flyZ};
			w = 1f;
		}
		for (int i = 0; i < 3; i++) {
			if (w == 0f) continue; // fades out from where it is
			if (now[weight] < 0.05f) now[first + i] = before[first + i] = to[i];
			else glide(first + i, to[i], GLIDE);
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

	/** 1 a closed helmet, 0 an open one, in between while it folds behind the neck. */
	public static float helmet(Player player, float partial) {
		BodyAnim anim = of(player);
		if (anim.open == null) return player.getAttachedOrElse(McuAttachments.HELMET_OPEN, false) ? 0f : 1f;
		float done = (float) Mth.smoothstep(Mth.clamp((player.level().getGameTime() - anim.moved + partial) / HELMET, 0f, 1f));
		return anim.open ? 1f - done : done;
	}

	/** Worn piece by piece like any armour, but made of nanites: they spread instead of clamping shut. */
	public static boolean spreads(SuitDefinition suit) {
		return suit == Phase3Suits.IRON_SPIDER;
	}

	/** Where they run to, by {@link SuitPiece}. */
	private static final SuitPart[] NANITES = {SuitPart.BOOTS, SuitPart.LEGS, SuitPart.TORSO, SuitPart.HELMET};

	/** Notices the pieces that were just put on. */
	private void suit(ClientLevel level, Player player, long time) {
		boolean first = worn == null;
		if (first) worn = new Item[]{Items.AIR, Items.AIR, Items.AIR, Items.AIR};
		boolean closed = false;
		ItemStack plate = player.getItemBySlot(EquipmentSlot.CHEST);
		Set<SuitPart> parts = SuitParts.of(plate);
		if (!first && plate.getItem() == worn[SuitPiece.CHEST.ordinal()] && !NanoSuit.wears(player, SuitPiece.CHEST)) {
			for (SuitPart part : SuitPart.values()) {
				if (parts.contains(part) == chest.contains(part)) continue;
				if (parts.contains(part)) {
					parted[part.ordinal()] = time;
					closed = true;
					SuitUpFx.clamp(level, player, part.place(player));
				} else {
					SuitUpFx.release(level, player, part.place(player));
				}
			}
		}
		chest = parts;
		for (SuitPiece piece : SuitPiece.values()) {
			int i = piece.ordinal();
			Item item = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem();
			if (item == worn[i]) continue;
			Item old = worn[i];
			worn[i] = item;
			if (first || SuitStep.isStepping(player)) continue; // the plates themselves were seen closing
			if (item instanceof MarkSuitPieceItem nano && nano.equipMode() == SuitEquipMode.NANOTECH) continue; // see nano()
			if (old instanceof MarkSuitPieceItem nano && nano.equipMode() == SuitEquipMode.NANOTECH) continue; // it was seen leaving
			if (item instanceof MarkSuitPieceItem put && spreads(put.suit())) {
				closed = true;
				clamped[i] = time;
				CastFxHandler.sound(level, player, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 0.6f, 1.8f);
				continue;
			}
			if (item instanceof MarkSuitPieceItem put && put.suit().isPowered()) {
				closed = true;
				if (GantryFx.isHandled(level, player)) {
					SuitUpFx.release(level, player, piece);
					continue;
				}
				clamped[i] = time;
				SuitUpFx.clamp(level, player, piece);
			} else if (old instanceof MarkSuitPieceItem off && off.suit().isPowered()) {
				SuitUpFx.release(level, player, piece);
			}
		}
		for (int i = 0; i < 4; i++) {
			if (worn[i] instanceof MarkSuitPieceItem on && spreads(on.suit()) && time - clamped[i] < SPREAD) NanoFx.stream(level, player, NANITES[i]);
		}
		if (!closed || SuitParts.isShare(plate) || !(worn[0] instanceof MarkSuitPieceItem one)) return;
		for (Item item : worn) if (!(item instanceof MarkSuitPieceItem other) || other.suit() != one.suit()) return;
		play(Gesture.READY, time);
		awaited = Long.MIN_VALUE / 2;
		SuitUpFx.complete(level, player);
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
		float[] clamp = new float[4];
		long time = player.level().getGameTime();
		for (int i = 0; i < 4; i++) clamp[i] = Mth.clamp((time - anim.clamped[i] + partial) / (anim.worn != null && anim.worn[i] instanceof MarkSuitPieceItem on && spreads(on.suit()) ? SPREAD : CLAMP), 0f, 1f);
		float[] parts = new float[anim.parted.length];
		for (int i = 0; i < parts.length; i++) parts[i] = Mth.clamp((time - anim.parted[i] + partial) / CLAMP, 0f, 1f);
		if (time - anim.awaited < KEEP_OPEN && anim.worn != null) {
			// Has just come, and is only noticed at the end of this tick: as open already as it will be then.
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack on = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
				if (on.isEmpty()) continue;
				if (on.getItem() != anim.worn[piece.ordinal()]) clamp[piece.ordinal()] = 0f;
				else if (piece == SuitPiece.CHEST) for (SuitPart part : SuitParts.of(on)) if (!anim.chest.contains(part)) parts[part.ordinal()] = 0f;
			}
		}
		return new Frame(pose, clamp, parts);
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

	/** How far that piece has closed, 0 to 1. For one's own first person arm. */
	public static float clamp(Player player, SuitPiece piece, float partial) {
		return frame(player, partial).clamp[piece.ordinal()];
	}

	public static float leanOf(AvatarRenderState state) {
		Frame frame = state.getData(McuRenderData.BODY);
		return frame == null ? 0f : frame.pose[LEAN];
	}

	public static float rollOf(AvatarRenderState state) {
		Frame frame = state.getData(McuRenderData.BODY);
		return frame == null ? 0f : frame.pose[ROLL];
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
		float air = p[AIR];
		model.rightLeg.xRot = Mth.lerp(air, model.rightLeg.xRot, 0.1f);
		model.leftLeg.xRot = Mth.lerp(air, model.leftLeg.xRot, 0.02f);
		model.rightLeg.zRot += p[LEGS];
		model.leftLeg.zRot -= p[LEGS];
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
