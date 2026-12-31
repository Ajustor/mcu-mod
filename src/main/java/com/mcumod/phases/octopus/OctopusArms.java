package com.mcumod.phases.octopus;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The mechanical arms on somebody's back, and how to drive them. Everything here is for the server: it says what each arm is to do, everybody
 * is told, and each client moves them. All four hold themselves in some way ({@link #stance}), and any of them can be told something else
 * meanwhile ({@link #reach}, {@link #strike}, {@link #plant}); arms are numbered as in {@link ArmChain}. Nothing here costs any energy, see
 * {@link OctopusCharge#spend}.
 */
public final class OctopusArms {

	/** On a player, or on a double of one: what their arms do; absent without any. Never saved, seen by everybody. */
	public static final AttachmentType<ArmsState> STATE = AttachmentRegistry.create(McuMod.id("octopus_arms"), b -> b.syncWith(ArmsState.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** Blocks under the feet of whoever they carry, at most. */
	public static final double HIGHEST = 16;
	/** Pixels at most for an arm that is sent at something, and by how many of them they get longer: everybody is told each time. */
	private static final float SENT = 170f, STEPS = 16f;

	private static final Map<UUID, Worn> WORN = new ConcurrentHashMap<>();

	/** What those of one player have been told. */
	private static final class Worn {
		ArmMode stance = ArmMode.REST;
		/** How high they carry, or how far they hold a wall, in blocks. */
		double height, wall;
		/** What an arm does instead, or null. */
		final ArmOrder[] own = new ArmOrder[ArmChain.ARMS];
		final GripPlanner grips = new GripPlanner();
		final ArmBody body = new ArmBody();
		final ArmMode[] modes = new ArmMode[ArmChain.ARMS];
		/** The last time they came out, it was in a hurry. */
		boolean rushes;
	}

	private OctopusArms() {
	}

	/** Called as the game starts, and not left to the first tick: a client says once, on joining, which states it knows. */
	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(OctopusArms::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> forget());
	}

	// ------------------------------------------------------------------------------------------------ queries (both sides)

	/** They have them on and there is room for them on their back. */
	public static boolean wears(Player player) {
		return player.hasAttached(STATE);
	}

	/** They have them on, with some energy left. */
	public static boolean isPowered(Player player) {
		ArmsState state = player.getAttached(STATE);
		return state != null && state.powered();
	}

	/** They have them on, and nothing of them is wanted out of the harness. */
	public static boolean isStowed(Player player) {
		ArmsState state = player.getAttached(STATE);
		return state != null && !state.stow().isOut();
	}

	/** Theirs as if they did nothing with them: for somebody who only looks like them. */
	public static ArmsState atRest(Player player) {
		return new ArmsState(isPowered(player), isStowed(player) ? ArmsStow.IN : ArmsStow.OUT, ArmChain.LENGTH, java.util.Collections.nCopies(ArmChain.ARMS, ArmOrder.of(ArmMode.REST)));
	}

	/** Nothing they wear is in the way: wings, a cloak, what a suit unfolds there. The Hulk has no use for a harness. */
	public static boolean fits(Player player) {
		if (player.getAttachedOrElse(McuAttachments.HERO_PROFILE, HeroProfile.NONE).transformed()) return false;
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		return !chest.has(DataComponents.GLIDER) && !(SuitParts.overTorso(chest).getItem() instanceof MarkSuitPieceItem worn && fillsTheBack(worn.suit()));
	}

	public static boolean fillsTheBack(SuitDefinition suit) {
		return suit == Phase2Suits.CLOAK || suit == Phase2Suits.HULKBUSTER || suit == Phase3Suits.IRON_SPIDER || suit == Phase3Suits.WASP || suit.equipMode() == SuitEquipMode.NANOTECH;
	}

	/** What is left of a blow: a claw takes some of it, and whoever hangs from one strikes less hard. Server. */
	public static float blow(LivingEntity victim, DamageSource source, float damage) {
		damage = ClawGrab.tamed(source, damage);
		return victim instanceof ServerPlayer player && player.hasAttached(STATE) ? ClawWard.soften(player, source, damage) : damage;
	}

	// ------------------------------------------------------------------------------------------------ orders (server)

	/**
	 * How all four hold themselves from now on: {@link ArmMode#REST} (which also sways, trails and folds as its wearer walks, runs or
	 * crouches), {@link ArmMode#WALK} and {@link ArmMode#FOLD} for these alone, {@link ArmMode#HOLD} to hold the nearest wall or ceiling,
	 * {@link ArmMode#CARRY} to stand on the ground: up to a block under the feet, for all four to reach it, see {@link #carry} for more. With
	 * the last two the claws find their places on their own and step to others as the body moves: whoever calls this moves the body.
	 */
	public static void stance(ServerPlayer player, ArmMode mode) {
		if (mode.aims && !mode.isPlanted()) throw new IllegalArgumentException(mode + " is for one arm");
		Worn worn = of(player);
		worn.stance = mode;
		worn.height = worn.wall = 0;
	}

	/** {@link ArmMode#HOLD}, with arms that get long enough for a wall that far from the chest, in blocks. */
	public static void hold(ServerPlayer player, double far) {
		Worn worn = of(player);
		worn.stance = ArmMode.HOLD;
		worn.height = 0;
		worn.wall = far;
	}

	/**
	 * {@link ArmMode#CARRY}, with arms that get long enough to stand on ground that far under the feet, and to walk there. Whoever calls this
	 * lifts the body, at its own pace, and may call it again with another height at any time: arms only get as long as it takes to reach the
	 * ground, and slide in or out with the body. Over with any other stance.
	 *
	 * @param height in blocks, {@link #HIGHEST} at most; for somebody of the usual size, and as much more as they are taller
	 */
	public static void carry(ServerPlayer player, double height) {
		Worn worn = of(player);
		worn.stance = ArmMode.CARRY;
		worn.wall = 0;
		worn.height = Math.clamp(height, 0, HIGHEST);
	}

	public static ArmMode stance(ServerPlayer player) {
		return of(player).stance;
	}

	/** That claw holds this very place until it is told something else. @param normal out of the surface */
	public static void plant(ServerPlayer player, int arm, Vec3 at, Vec3 normal) {
		tell(player, arm, new ArmOrder(ArmMode.HOLD, at, normal.normalize(), ArmOrder.NOBODY, now(player)));
	}

	/** Goes there and stays, its claw shut, until it is told something else. */
	public static void reach(ServerPlayer player, int arm, Vec3 at) {
		tell(player, arm, new ArmOrder(ArmMode.REACH, at, Vec3.ZERO, ArmOrder.NOBODY, now(player)));
	}

	/** The same, wherever that one goes. */
	public static void reach(ServerPlayer player, int arm, Entity what) {
		tell(player, arm, new ArmOrder(ArmMode.REACH, what.getBoundingBox().getCenter(), Vec3.ZERO, what.getId(), now(player)));
	}

	/** Draws back for {@link ArmMotion#DRAWN} ticks, is there {@link ArmMotion#THROWN} later, and comes back on its own. Whatever that does to it is up to the caller. */
	public static void strike(ServerPlayer player, int arm, Vec3 at) {
		tell(player, arm, new ArmOrder(ArmMode.STRIKE, at, Vec3.ZERO, ArmOrder.NOBODY, now(player)));
	}

	public static void strike(ServerPlayer player, int arm, Entity whom) {
		tell(player, arm, new ArmOrder(ArmMode.STRIKE, whom.getBoundingBox().getCenter(), Vec3.ZERO, whom.getId(), now(player)));
	}

	/** Across the chest until it is told something else: for two of them, one of each side. */
	public static void cross(ServerPlayer player, int arm) {
		tell(player, arm, new ArmOrder(ArmMode.CROSS, Vec3.ZERO, Vec3.ZERO, ArmOrder.NOBODY, now(player)));
	}

	/** Back to what all of them do. */
	public static void release(ServerPlayer player, int arm) {
		of(player).own[arm] = null;
	}

	/** All of them, at rest. */
	public static void release(ServerPlayer player) {
		Worn worn = of(player);
		worn.stance = ArmMode.REST;
		worn.height = worn.wall = 0;
		Arrays.fill(worn.own, null);
	}

	/** Into the harness, or out of it. Kept with the arms themselves. What they do meanwhile is up to the caller: nothing, all the way. */
	static void stow(ServerPlayer player, ArmsStow how) {
		of(player).rushes = how == ArmsStow.RUSH;
		OctopusCharge.stow(player, !how.isOut());
	}

	/** What those they have on are told, before anybody else knows. */
	static ArmsStow stow(ServerPlayer player) {
		return OctopusCharge.isStowed(Gear.get(player, GearSlot.BACK)) ? ArmsStow.IN : of(player).rushes ? ArmsStow.RUSH : ArmsStow.OUT;
	}

	/** Whether that claw is, or is on its way, somewhere on a surface. */
	public static boolean holds(Player player, int arm) {
		ArmsState state = player.getAttached(STATE);
		return state != null && state.powered() && state.arm(arm).mode().isPlanted();
	}

	/** Not tied to the slot: told before they are put on, it is done once they are. */
	private static Worn of(ServerPlayer player) {
		return WORN.computeIfAbsent(player.getUUID(), id -> new Worn());
	}

	private static void tell(ServerPlayer player, int arm, ArmOrder order) {
		of(player).own[arm] = order;
	}

	private static long now(ServerPlayer player) {
		return player.level().getGameTime();
	}

	// ------------------------------------------------------------------------------------------------ ticking (server)

	private static void tick(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) tick(player);
		if (!WORN.isEmpty() && server.getTickCount() % 200 == 0) WORN.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
	}

	private static void forget() {
		WORN.clear();
	}

	private static void tick(ServerPlayer player) {
		ItemStack arms = Gear.get(player, GearSlot.BACK);
		boolean on = arms.is(OctopusItems.ARMS) && player.isAlive() && !player.isSpectator(), fits = on && fits(player);
		Worn worn = WORN.get(player.getUUID());
		if (!fits) {
			if (on && player.hasAttached(STATE)) player.sendOverlayMessage(Component.translatable("message.mcu.octopus_arms.no_room"));
			player.removeAttached(STATE);
			if (worn != null) worn.grips.forget();
			return;
		}
		if (worn == null) worn = of(player);
		boolean powered = OctopusCharge.get(arms) > 0;
		worn.body.length = powered && worn.stance == ArmMode.CARRY ? GripPlanner.length(worn.height) : powered && worn.stance == ArmMode.HOLD ? GripPlanner.holding(worn.wall) : ArmChain.LENGTH;
		worn.grips.farthest = Math.max(GripPlanner.WALL, worn.wall);
		List<ArmOrder> orders = orders(player, worn, powered);
		ArmsState state = new ArmsState(powered, stow(player), Math.max(worn.body.length, sent(player, worn)), orders);
		if (!state.equals(player.getAttached(STATE))) player.setAttached(STATE, state);
	}

	/** How long they have to be for the one that is sent furthest. As long as ever for whatever is within reach. */
	private static float sent(ServerPlayer player, Worn worn) {
		float most = 0;
		Vec3 back = player.position().add(0, 1.2 * player.getScale(), 0);
		for (ArmOrder own : worn.own) {
			if (own == null || !own.mode().aims) continue;
			Entity whom = own.entity() == ArmOrder.NOBODY ? null : player.level().getEntity(own.entity());
			Vec3 at = whom == null ? own.at() : whom.getBoundingBox().getCenter();
			most = Math.max(most, (float) (at.distanceTo(back) / BodyFrame.PIXEL / player.getScale()));
		}
		return most <= ArmChain.LENGTH ? 0 : Math.min(SENT, (float) Math.ceil(most * 1.05f / STEPS) * STEPS);
	}

	private static List<ArmOrder> orders(ServerPlayer player, Worn worn, boolean powered) {
		long now = now(player);
		for (int i = 0; i < ArmChain.ARMS; i++) {
			ArmOrder own = worn.own[i];
			if (own != null && (own.mode() == ArmMode.STRIKE && now - own.since() > ArmMotion.STRIKE || own.entity() != ArmOrder.NOBODY && player.level().getEntity(own.entity()) == null)) own = worn.own[i] = null;
			worn.modes[i] = own != null || !powered ? ArmMode.REST : worn.stance;
		}
		boolean planted = powered && worn.stance.isPlanted();
		if (planted) {
			ArmBody body = worn.body;
			body.x = player.getX();
			body.y = player.getY();
			body.z = player.getZ();
			body.yaw = player.yBodyRot;
			body.scale = player.getScale();
			worn.grips.tick(body, worn.modes, now, (x0, y0, z0, x1, y1, z1) -> surface(player, new Vec3(x0, y0, z0), new Vec3(x1, y1, z1)));
		}
		List<ArmOrder> orders = new ArrayList<>(ArmChain.ARMS);
		for (int i = 0; i < ArmChain.ARMS; i++) {
			GripPlanner.Spot spot = planted && worn.modes[i].isPlanted() ? worn.grips.spot(i) : null;
			if (worn.own[i] != null && powered) orders.add(worn.own[i]);
			else if (spot != null) orders.add(new ArmOrder(worn.stance, new Vec3(spot.x(), spot.y(), spot.z()), new Vec3(spot.nx(), spot.ny(), spot.nz()), ArmOrder.NOBODY, worn.grips.since(i)));
			else orders.add(ArmOrder.of(worn.stance.aims ? ArmMode.REST : worn.stance));
		}
		return List.copyOf(orders);
	}

	/** The first surface on that line, or null; also for whoever is carried, on their own side. */
	static GripPlanner.Spot surface(Player player, Vec3 from, Vec3 to) {
		if (from.distanceToSqr(to) < 1.0E-6) return null;
		BlockHitResult hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (hit.getType() == HitResult.Type.MISS || hit.isInside()) return null;
		Vec3 at = hit.getLocation(), out = hit.getDirection().getUnitVec3();
		return new GripPlanner.Spot(at.x, at.y, at.z, (float) out.x, (float) out.y, (float) out.z);
	}
}
