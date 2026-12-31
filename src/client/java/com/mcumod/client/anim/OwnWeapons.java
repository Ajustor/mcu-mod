package com.mcumod.client.anim;

import com.mcumod.client.OldWorld;
import com.mcumod.client.anim.OwnSight.Arms;
import com.mcumod.client.anim.OwnSight.Mount;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.energy.EnergyShot;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.ability.Artillery;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import com.mcumod.phases.phase1.entity.HeavyMissile;
import com.mcumod.phases.phase1.entity.MicroMissile;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import com.mcumod.phases.phase2.ability.Phase2SuitWeapons;
import com.mcumod.phases.phase3.ability.IronSpider;
import com.mcumod.phases.phase3.ability.Mark45Weapons;
import com.mcumod.phases.warmachine.WarMachine;
import com.mcumod.phases.phase3.ability.Mark85Weapons;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.ability.PantherTactics;
import com.mcumod.phases.phase3.ability.Phase3SuitWeapons;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.phases.phase3.ability.SpiderGadgets;
import com.mcumod.phases.phase3.ability.SpiderTactics;
import com.mcumod.phases.phase3.ability.WaspAbilities;
import com.mcumod.phases.phase3.ability.AntTactics;
import com.mcumod.phases.phase3.entity.SwarmDart;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * One's own weapons through one's own eyes: which arms come up when something is fired, and where from what is fired is seen leaving. Only
 * ever about the player of this game in first person: the others, and third person, keep what they had.
 */
public final class OwnWeapons {

	/** What a shot does to them. */
	private enum Move {
		STILL, KICK, IN_TURN
	}

	private record Row(Arms arms, Move move) {
	}

	private static final Map<String, Row> ROWS = new HashMap<>();

	private static void put(Arms arms, Move move, AbilityId... abilities) {
		for (AbilityId ability : abilities) ROWS.put(ability.toString(), new Row(arms, move));
	}

	static {
		put(Arms.ONE, Move.KICK, IronManAbilities.REPULSOR, SuitWeapons.SCRAP_ROCKET, SuitWeapons.WRIST_MISSILE, Phase2SuitWeapons.BUNKER_BUSTER, SuitWeapons.HAND_LASERS,
				SuitWeapons.WRIST_LASERS, SpiderAbilities.SHOT, SpiderGadgets.Gadget.ELECTRIC_WEB.id);
		put(Arms.ONE, Move.STILL, IronManAbilities.FLAMETHROWER, SuitWeapons.GRENADES, Hulkbuster.GRIP, Phase3SuitWeapons.RESCUE, SpiderAbilities.PULL, SpiderAbilities.SWING,
				SpiderGadgets.Gadget.WEB_GRENADE.id);
		put(Arms.RIGHT, Move.KICK, NanoSuit.Weapon.CANNON.id, NanoSuit.Weapon.CLAMPS.id);
		put(Arms.RIGHT, Move.STILL, NanoSuit.Weapon.BLADE.id, NanoSuit.Weapon.SHIELD.id, NanoSuit.Weapon.HAMMER.id, NanoSuit.Weapon.SENTRIES.id, Mark85Weapons.BLADE);
		put(Arms.LEFT, Move.STILL, Mark85Weapons.SHIELD);
		put(Arms.BOTH, Move.KICK, Mark85Weapons.BOLTS, Mark85Weapons.BURST, WaspAbilities.STING, Phase2SuitWeapons.SLEEPING_GAS, com.mcumod.phases.falcon.Falcon.GUNS);
		// Fists that strike in turn move by themselves, and the palms of the salvo are told one at a time.
		put(Arms.BOTH, Move.STILL, Mark45Weapons.BEAM, WarMachine.CANNONS, Mark85Weapons.COLLECTOR, Artillery.SALVO, Hulkbuster.JACKHAMMER);
		put(Arms.BOTH, Move.IN_TURN, PantherAbilities.CLAWS);
		put(Arms.BOTH, Move.STILL, PantherTactics.ROYAL_GUARD);
		put(Arms.ONE, Move.STILL, PantherTactics.HUNT);
		put(Arms.BOTH, Move.KICK, SpiderTactics.TRAP);
		put(Arms.ONE, Move.STILL, AntTactics.PROJECTION, AntTactics.PASS);
		// From the shoulders, the back, the chest or the helmet: the arms have nothing to do with it.
		put(Arms.NONE, Move.STILL, IronManAbilities.UNIBEAM, IronManAbilities.MISSILES, IronManAbilities.ROCKET_JUMP, SuitWeapons.SHOULDER_GUNS, SuitWeapons.FLARES, SuitWeapons.SIDE_THRUSTERS,
				SuitWeapons.FLANK_REPULSORS, SuitWeapons.OPEN_HELMET, Artillery.BARRAGE, Artillery.VOLLEY, Artillery.VENT, Phase2SuitWeapons.SHOULDER_MUNITIONS, Phase2SuitWeapons.INFRARED,
				Phase2SuitWeapons.REMOTE, Phase2SuitWeapons.SPARE_MODULE, Hulkbuster.CAGE, Phase3SuitWeapons.ANALYSIS, Mark45Weapons.DARTS, WarMachine.MINIGUN, WarMachine.EX_WIFE, NanoSuit.SWITCH, NanoSuit.REPAIR, NanoSuit.BOOST,
				IronSpider.LEGS);
	}

	/** Null for what is not a weapon of a suit. */
	private static Row row(String ability) {
		return ROWS.get(ability);
	}

	/** Ticks an arm stays up after a shot, and once a held weapon is let go; and those between two claws. */
	private static final int STAYS = 16, LINGERS = 4, TURN = 4;
	/** Blocks from the eyes where what leaves a weapon begins to be drawn. */
	private static final float REACH = 0.6f, LEAST = 0.12f;
	private static final long NEVER = Long.MIN_VALUE / 2;

	/** The right arm, then the left one. */
	private static final float[] now = new float[2], before = new float[2];
	private static final long[] used = {NEVER, NEVER}, shot = {NEVER, NEVER}, struck = {NEVER, NEVER};
	/** Drawn on this frame; and, in front of the camera, where the end of each arm was when it last was, and when that is. */
	private static final boolean[] drawn = new boolean[2];
	private static final Vector3f[] ends = {new Vector3f(), new Vector3f()};
	private static final double[] seen = {NEVER, NEVER};
	/** What the steps do to the view, and that with the hands lagging a little behind it. */
	private static final Matrix4f bob = new Matrix4f(), sway = new Matrix4f();
	private static double shaken = NEVER;
	/** Those this game has played. The clock of the world leaps whenever the server sets it right, and what was drawn just before would count as long gone. */
	private static long ticks;
	/** The places given last: a beam or a light that starts at one of them stays on it. */
	private static final Vec3[] given = new Vec3[Mount.values().length];
	/** How far from each shot in flight the weapon it left was. */
	private static final Map<Entity, Vec3> STRAY = new WeakHashMap<>();

	private OwnWeapons() {
	}

	public static void register() {
		OldWorld.forget(OwnWeapons::forget);
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			LocalPlayer me = Minecraft.getInstance().player;
			if (me == null || me.level() != level) return;
			ticks++;
			tick(me, level.getGameTime());
		});
	}

	/** Those of the shots are hours of its clock: an arm would come up by itself at the same one in the next world. */
	private static void forget() {
		Arrays.fill(used, NEVER);
		Arrays.fill(shot, NEVER);
		Arrays.fill(struck, NEVER);
		Arrays.fill(seen, NEVER);
		shaken = NEVER;
		Arrays.fill(now, 0f);
		Arrays.fill(before, 0f);
	}

	private static int index(int side) {
		return side < 0 ? 1 : 0;
	}

	private static int side(HumanoidArm arm) {
		return arm == HumanoidArm.LEFT ? -1 : 1;
	}

	private static void tick(LocalPlayer me, long time) {
		ChannelState held = me.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE);
		Row row = held.isActive() ? row(held.ability()) : null;
		boolean tool = BodyAnim.tool(me, 1f) != null || Mark85Weapons.isBladeLit(me);
		for (int side = -1; side <= 1; side += 2) {
			int i = index(side);
			if (row != null && fires(me, row, side)) used[i] = Math.max(used[i] > time ? 0 : used[i], time - STAYS + LINGERS);
			before[i] = now[i];
			boolean wanted = time >= used[i] && time - used[i] < STAYS || side > 0 && tool;
			now[i] = OwnSight.raise(now[i], wanted && !me.isDeadOrDying());
		}
	}

	/** That arm, if its gauntlet is there. */
	private static boolean fires(Player me, Row row, int side) {
		if (!row.arms.has(side, SuitParts.isLeftHanded(me))) return false;
		Set<SuitPart> parts = SuitParts.of(me.getItemBySlot(EquipmentSlot.CHEST));
		return parts.isEmpty() || parts.contains(side < 0 ? SuitPart.LEFT_GLOVE : SuitPart.RIGHT_GLOVE);
	}

	/** Something was just used. */
	static void cast(Player player, String ability) {
		Row row = row(ability);
		if (row == null || player != Minecraft.getInstance().player) return;
		for (int side = -1; side <= 1; side += 2) if (fires(player, row, side)) {
			if (row.move == Move.KICK) shot(player, side);
			else if (row.move == Move.IN_TURN) struck[index(side)] = player.level().getGameTime() + (side < 0 ? TURN : 0);
			raise(player, side);
		}
	}

	/** That palm has just fired, among others that go on. @param side 1 the right one, -1 the left one */
	public static void shot(Player player, int side) {
		if (player != Minecraft.getInstance().player) return;
		shot[index(side)] = player.level().getGameTime();
		raise(player, side);
	}

	private static void raise(Player player, int side) {
		int i = index(side);
		used[i] = player.level().getGameTime();
		if (now[i] < 0.5f) now[i] = before[i] = 0.5f; // half up at once: the shot does not wait for it
	}

	// ------------------------------------------------------------------------------------------------ the arms

	/** How far that arm is up, 0 to 1. @param side 1 the right one, -1 the left one */
	public static float raised(int side, float partial) {
		int i = index(side);
		return Mth.lerp(partial, before[i], now[i]);
	}

	/** How far a shot throws it back; below 0 for a blow, which goes forward. */
	public static float kick(Player me, boolean right, float partial) {
		int i = index(right ? 1 : -1);
		long time = me.level().getGameTime();
		float back = Math.max(right ? BodyAnim.kick(me, partial) : 0f, OwnSight.kick(time - shot[i] + partial));
		return back > 0f ? back : OwnSight.blow(time - struck[i] + partial);
	}

	/** What is held in an arm that fires goes down for it, like when one changes it. A map takes both. */
	public static float lowered(float lowered, InteractionHand hand, ItemStack held, float partial) {
		LocalPlayer me = Minecraft.getInstance().player;
		if (me == null || held.isEmpty()) return lowered;
		int side = side(hand.asArm(me.getMainArm()));
		if (side > 0 && hand == InteractionHand.MAIN_HAND && BodyAnim.tool(me, partial) != null) return lowered; // the weapon itself is what is drawn
		float up = raised(side, partial);
		if (held.has(DataComponents.MAP_ID)) up = Math.max(up, raised(-side, partial));
		return Math.max(lowered, up);
	}

	/** Before the hands of a frame. @param pose that of the hands, shaken by the steps */
	public static void begin(PoseStack pose, float partial) {
		view().mul(pose.last().pose(), bob);
		sway.set(bob);
		drawn[0] = drawn[1] = false;
		shaken = time(partial);
	}

	/** Once the game has drawn its own. @param pose the same, turned as the hands are */
	public static void swayed(PoseStack pose) {
		view().mul(pose.last().pose(), sway);
	}

	/** An arm is on the screen. @param pose before it, @param arm already posed */
	public static void drawn(PoseStack pose, ModelPart arm, boolean right, float partial) {
		LocalPlayer me = Minecraft.getInstance().player;
		if (me == null) return;
		int side = right ? 1 : -1, i = index(side);
		pose.pushPose();
		arm.translateAndRotate(pose);
		view().mul(pose.last().pose(), new Matrix4f()).transformPosition(OwnSight.along(side, reach(me, side)), ends[i]);
		pose.popPose();
		drawn[i] = true;
		seen[i] = time(partial);
	}

	/** Whether it already is on the frame being drawn. */
	public static boolean isDrawn(int side) {
		return drawn[index(side)];
	}

	/** Where a shot leaves the arm, in pixels from the shoulder: the palm, or the end of what the nanites have made there. */
	private static float reach(Player me, int side) {
		BodyAnim.Tool tool = side < 0 ? null : BodyAnim.tool(me, 1f);
		if (tool == null) return 10f;
		return switch (tool.weapon()) {
			case CANNON -> 15.5f;
			case CLAMPS -> 17.5f;
			default -> 10f;
		};
	}

	private static Matrix4f view() {
		return Minecraft.getInstance().gameRenderer.mainCamera().getViewRotationMatrix(new Matrix4f());
	}

	private static double time(float partial) {
		LocalPlayer me = Minecraft.getInstance().player;
		return me == null ? NEVER : ticks + (double) partial;
	}

	private static boolean isFresh(double when) {
		return Math.abs(time(0.5f) - when) < 2;
	}

	// ------------------------------------------------------------------------------------------------ where it all leaves from

	/** Whether that is the player of this game, looking through their own eyes. */
	public static boolean own(Player player) {
		Minecraft mc = Minecraft.getInstance();
		return player != null && player == mc.player && player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
	}

	/** Whether the end of that arm can be seen, or is about to be. */
	private static boolean isOut(int side) {
		return now[index(side)] > 0f || isFresh(seen[index(side)]);
	}

	/** In front of the camera, for the lens of the hands. */
	private static Vector3f place(Player me, Mount mount) {
		if (!mount.isHand()) return isFresh(shaken) ? sway.transformPosition(mount.place()) : mount.place();
		int i = index(mount.side);
		if (isFresh(seen[i])) return new Vector3f(ends[i]);
		return OwnSight.arm(mount.side, 0f, 0f).transformPosition(OwnSight.along(mount.side, reach(me, mount.side)));
	}

	private static float lens() {
		Minecraft mc = Minecraft.getInstance();
		float hands = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.hudFov;
		return OwnSight.lens(mc.gameRenderer.mainCamera().getFov(), hands > 1f ? hands : Camera.BASE_HUD_FOV);
	}

	private static Vector3f away(Player me, Vector3f place, float lens) {
		return OwnSight.world(view(), isFresh(shaken) ? bob : new Matrix4f(), place, lens).mul(Math.min(1f, me.getScale()));
	}

	/**
	 * Where in the world something leaves that weapon.
	 *
	 * @param others where everybody else sees it leave from, and oneself in third person or when that arm is not to be seen
	 */
	public static Vec3 from(Player player, Mount mount, Vec3 others) {
		if (!own(player) || mount.isHand() && !isOut(mount.side)) return others;
		Vector3f away = away(player, place(player, mount), lens());
		return given[mount.ordinal()] = Minecraft.getInstance().gameRenderer.mainCamera().position().add(away.x, away.y, away.z);
	}

	/** The same from the arm that fires when only one does. */
	public static Vec3 hand(Player player, Vec3 others) {
		return from(player, Mount.hand(SuitParts.isLeftHanded(player) ? -1 : 1), others);
	}

	/** The same from the end of a pistol, which is held up in front of the eyes without the arm being seen. */
	public static Vec3 pistol(Player player, boolean left, Vec3 others) {
		if (!own(player)) return others;
		Vector3f end = new Vector3f(left ? -0.45f : 0.45f, -0.14f, -0.7f), away = away(player, isFresh(shaken) ? sway.transformPosition(end) : end, lens());
		return Minecraft.getInstance().gameRenderer.mainCamera().position().add(away.x, away.y, away.z);
	}

	/** The same from one palm or the other. */
	public static Vec3 palm(Player player, int side) {
		return from(player, Mount.hand(side), Mark85Weapons.palm(player, side));
	}

	/** The weapon that place was given for, null if it is just a place. */
	public static Mount at(Vec3 place) {
		for (Mount mount : Mount.values()) if (place.equals(given[mount.ordinal()])) return mount;
		return null;
	}

	/**
	 * Something that leaves a weapon, on this frame.
	 *
	 * @param at    where it starts: on the same spot of the screen as the weapon, but close to the eyes
	 * @param start how wide it is there, whatever the field of view
	 * @param end   how wide it is at the other end, no wider on the screen than with the usual lens
	 */
	public record Seen(Vec3 at, float start, float end) {
	}

	/** Null when it is to be drawn as the others see it. @param wide the width of a beam, or half the side of a light */
	public static Seen seen(Mount mount, float wide, boolean beam) {
		LocalPlayer me = Minecraft.getInstance().player;
		if (mount == null || !own(me) || mount.isHand() && !isOut(mount.side) || LivePortals.isDrawing()) return null;
		float lens = lens();
		Vector3f place = place(me, mount), away = away(me, place, lens);
		float nearer = OwnSight.nearer(away, Math.max(LEAST, REACH * Math.min(1f, me.getScale()))), width = beam ? OwnSight.beam(wide, place) : OwnSight.glow(wide, place);
		away.mul(nearer);
		return new Seen(Minecraft.getInstance().gameRenderer.mainCamera().position().add(away.x, away.y, away.z), width * lens * nearer, wide * Math.min(1f, lens));
	}

	// ------------------------------------------------------------------------------------------------ what flies by itself

	/** How far from where it is one sees one's own shot, on its first ticks: it leaves the weapon that is seen, and joins its way. */
	public static Vec3 stray(Entity shot, float partial) {
		if (!(shot instanceof Projectile flying) || flying.getOwner() == null || flying.getOwner() != Minecraft.getInstance().player) return Vec3.ZERO;
		float left = OwnSight.strays(shot.tickCount + partial);
		if (left <= 0f) return Vec3.ZERO;
		Vec3 stray = STRAY.computeIfAbsent(shot, s -> left(s, (Player) flying.getOwner()));
		return own((Player) flying.getOwner()) ? stray.scale(left) : Vec3.ZERO;
	}

	private static Vec3 left(Entity shot, Player me) {
		if (shot.tickCount > 2 || !own(me)) return Vec3.ZERO;
		Vec3 at = shot.position();
		double aside = at.subtract(me.getEyePosition()).dot(Vec3.directionFromRotation(0f, me.getYRot() + 90f));
		int side = aside < 0 ? -1 : 1;
		Vec3 from = switch (shot) {
			case HeavyMissile missile -> hand(me, at);
			case MicroMissile missile -> from(me, Mount.shoulder(side), at);
			case SwarmDart dart -> from(me, Mount.shoulder(side), at);
			// The big one was between both palms. Whatever else fires those is held in a hand.
			case EnergyShot bolt when now[0] > 0f || now[1] > 0f -> Math.abs(aside) < 0.1 ? from(me, Mount.BETWEEN, at) : from(me, Mount.hand(side), at);
			default -> at;
		};
		Vec3 eye = me.getEyePosition(), way = shot.getDeltaMovement().normalize();
		// Not as far as the weapon yet: on the same spot of the screen, or it would start even further aside than it.
		double gone = at.subtract(eye).dot(way), held = from.subtract(eye).dot(way);
		if (gone > 0 && gone < held) from = eye.add(from.subtract(eye).scale(gone / held));
		// Only to the side of its way: how far it already is on it is what everybody sees.
		Vec3 stray = from.subtract(at);
		return stray.subtract(way.scale(stray.dot(way)));
	}

	// ------------------------------------------------------------------------------------------------ for the scenes

	/** Whether it is settled what one sees of it. */
	public static boolean knows(AbilityId ability) {
		return row(ability.toString()) != null;
	}

	/** Where on the screen that weapon is, see {@link OwnSight#screen}; null when it is not there. */
	public static Vector2f screen(Mount mount) {
		LocalPlayer me = Minecraft.getInstance().player;
		return !own(me) || mount.isHand() && !isFresh(seen[index(mount.side)]) ? null : OwnSight.screen(place(me, mount));
	}
}
