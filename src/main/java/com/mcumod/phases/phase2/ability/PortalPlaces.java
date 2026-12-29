package com.mcumod.phases.phase2.ability;

import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.DestinationPayload;
import com.mcumod.core.portal.Destinations;
import com.mcumod.core.portal.PortalMark;
import com.mcumod.core.portal.Realms;
import com.mcumod.core.portal.Tilt;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.phase3.bifrost.Bifrost;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import com.mcumod.phases.phase2.stone.InfinityStone;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Rules of the far destinations of portals and of the Bifrost: saving and choosing them, what they cost, where one can set foot. */
public final class PortalPlaces {

	/** Skill allowing any coordinates. */
	public static final String COORDINATES = "portal_coordinates";
	private static final float SAVE_COST = 20f;
	private static final int SEARCH = 48;
	private static final int AROUND = 6;
	/** How far from what one looks at the far end may be set, down and up. */
	private static final int EXIT_DOWN = 24, EXIT_UP = 32;
	/** Whoever just picked a place: their next portal leads there, crouching or not. */
	private static final Set<UUID> PICKED = ConcurrentHashMap.newKeySet();

	static {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> PICKED.clear());
	}

	private PortalPlaces() {
	}

	/** The player's places. A place remembered before there was a list becomes its first entry. */
	public static Destinations of(ServerPlayer player) {
		PortalMark old = player.getAttached(McuAttachments.PORTAL_MARK);
		Destinations places = player.getAttachedOrElse(McuAttachments.DESTINATIONS, Destinations.NONE);
		if (old == null) return places;
		player.removeAttached(McuAttachments.PORTAL_MARK);
		places = places.add("", old);
		player.setAttached(McuAttachments.DESTINATIONS, places);
		return places;
	}

	public static void handle(ServerPlayer player, DestinationPayload request) {
		if (!player.isAlive() || !opens(player) && !rides(player)) return;
		Destinations before = of(player);
		Destinations after = switch (request.action()) {
			case DestinationPayload.SAVE -> save(player, before, request.name());
			case DestinationPayload.CHOOSE -> before.choose(request.index());
			case DestinationPayload.REMOVE -> before.remove(request.index());
			case DestinationPayload.AIM -> aim(player, before, request);
			case DestinationPayload.REALM -> rides(player) && Realms.get(request.dimension()).isPresent() ? before.towards(request.dimension()) : before;
			default -> before;
		};
		if (!after.equals(before)) player.setAttached(McuAttachments.DESTINATIONS, after);
		boolean picks = request.action() == DestinationPayload.CHOOSE || request.action() == DestinationPayload.AIM && !after.equals(before);
		if ((picks || request.action() == DestinationPayload.REALM) && Bifrost.answered(player)) {
			PICKED.remove(player.getUUID());
			return;
		}
		boolean bridge = Bifrost.able(player) && (picks || request.action() == DestinationPayload.REALM);
		if (bridge) player.sendOverlayMessage(Component.translatable("message.mcu.bifrost_next"));
		if (picks && opens(player) && after.target().isPresent()) {
			PICKED.add(player.getUUID());
			if (!bridge) player.sendOverlayMessage(Component.translatable("message.mcu.portal_next"));
		} else {
			PICKED.remove(player.getUUID());
		}
	}

	/** How far around a gap is looked for, and how far beyond a wall. */
	private static final int HOLLOW = 8, BEYOND = 24;

	/** With Stormbreaker, or by the grace of Heimdall. */
	private static boolean rides(ServerPlayer player) {
		return Bifrost.able(player) || Bifrost.atGate(player);
	}

	/** A sorcerer, or whoever holds the Space Stone. */
	private static boolean opens(ServerPlayer player) {
		return HeroPowers.rank(player, "sling_mark") > 0 || InfinityStone.SPACE.inHand(player);
	}

	/** Magic has its price; Stormbreaker's bearer only has to look around. */
	private static Destinations save(ServerPlayer player, Destinations places, String name) {
		if (MirrorDimension.isMirror(player.level())) return refuse(player, places, "message.mcu.not_here");
		if (places.places().size() >= Destinations.MAX_PLACES) return refuse(player, places, "message.mcu.too_many_places");
		if (!rides(player) && !InfinityStone.SPACE.inHand(player) && !pay(player, SAVE_COST)) return refuse(player, places, "message.mcu.cast.not_enough_resource");
		return places.add(name, new PortalMark(GlobalPos.of(player.level().dimension(), player.blockPosition()), player.getYRot()));
	}

	private static Destinations aim(ServerPlayer player, Destinations places, DestinationPayload request) {
		if (!knowsCoordinates(player)) return places;
		ServerLevel level = player.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, request.dimension()));
		if (level == null || MirrorDimension.isMirror(level) || !level.getWorldBorder().isWithinBounds(request.pos())
				|| level.isOutsideBuildHeight(request.pos().getY())) {
			return refuse(player, places, "message.mcu.out_of_world");
		}
		return places.aim(new PortalMark(GlobalPos.of(level.dimension(), request.pos()), player.getYRot()));
	}

	/** Anywhere at all: a sorcerer has to learn it, the Space Stone knows. Read by both sides. */
	public static boolean knowsCoordinates(Player player) {
		return HeroPowers.rank(player, COORDINATES) > 0 || InfinityStone.SPACE.inHand(player);
	}

	private static Destinations refuse(ServerPlayer player, Destinations unchanged, String why) {
		player.sendSystemMessage(Component.translatable(why));
		return unchanged;
	}

	/** Whether the next portal goes to the chosen place even without crouching. */
	static boolean picked(ServerPlayer player) {
		return PICKED.contains(player.getUUID());
	}

	static void used(ServerPlayer player) {
		PICKED.remove(player.getUUID());
	}

	/** Remembers where the player opens a portal from: that place stays in their list until the next one. */
	static void opened(ServerPlayer player) {
		if (MirrorDimension.isMirror(player.level())) return;
		player.setAttached(McuAttachments.DESTINATIONS, of(player).openedFrom(
				new PortalMark(GlobalPos.of(player.level().dimension(), player.blockPosition()), player.getYRot())));
	}

	/** Mana on top of the portal's own: the further, the harder. */
	public static float distanceCost(ResourceKey<Level> from, BlockPos here, GlobalPos there) {
		if (!there.dimension().equals(from)) return 100f;
		double away = Math.sqrt(here.distSqr(there.pos()));
		return (float) Math.min(160, away / 40);
	}

	static boolean canPay(ServerPlayer player, float amount) {
		return player.isCreative() || player.getAttachedOrCreate(McuAttachments.RESOURCES).canAfford(ResourceType.MYSTIC_MANA, amount);
	}

	static boolean pay(ServerPlayer player, float amount) {
		if (!canPay(player, amount)) return false;
		if (player.isCreative()) return true;
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		player.setAttached(McuAttachments.RESOURCES, pool.add(ResourceType.MYSTIC_MANA, -amount));
		return true;
	}

	/** Starts loading the far end, without making the server wait for it. */
	public static void prepare(ServerLevel level, BlockPos pos) {
		level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(pos), 3);
	}

	public static boolean isLoaded(ServerLevel level, BlockPos pos) {
		ChunkPos center = ChunkPos.containing(pos);
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				if (level.getChunkSource().getChunkNow(center.x() + x, center.z() + z) == null) return false;
			}
		}
		return true;
	}

	/**
	 * Where a portal to {@code wanted} opens: one step behind it, so that crossing brings one exactly there. If that is
	 * blocked, the best spot around: on ground, clear of water, lava and walls, in the same room, under a low ceiling if
	 * there is nothing better. Straight above or below when there is nothing around at all; then any hollow, even without
	 * ground. Empty only in the thick of the rock.
	 */
	public static Optional<BlockPos> landing(ServerLevel level, BlockPos wanted, float yaw) {
		Vec3 out = Vec3.directionFromRotation(0f, yaw);
		BlockPos ideal = BlockPos.containing(Vec3.atBottomCenterOf(wanted).subtract(out));
		Vec3 eye = Vec3.atBottomCenterOf(wanted).add(0, 1.4, 0);
		int top = Math.min(level.getMaxY(), level.getMinY() + level.dimensionType().logicalHeight() - 1) - 3;
		BlockPos best = null;
		double least = Double.MAX_VALUE;
		for (int x = -AROUND; x <= AROUND; x++) for (int z = -AROUND; z <= AROUND; z++) {
			int tall = Math.abs(x) <= 1 && Math.abs(z) <= 1 ? SEARCH : AROUND;
			for (int y = -tall; y <= tall; y++) {
				BlockPos pos = ideal.offset(x, y, z);
				double cost = Math.sqrt(x * x + z * z) + Math.abs(y) * 1.2;
				if (cost >= least || pos.getY() <= level.getMinY() || pos.getY() > top) continue;
				if (level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty() || !isFree(level, pos) || !isFree(level, pos.above())) continue;
				cost += crowding(level, pos, out);
				if (cost < least && level.clip(new ClipContext(eye, Vec3.atBottomCenterOf(pos).add(0, 1.4, 0), ClipContext.Block.COLLIDER,
						ClipContext.Fluid.NONE, CollisionContext.empty())).getType() != HitResult.Type.MISS) cost += 4; // another room
				if (cost >= least) continue;
				best = pos;
				least = cost;
			}
		}
		return best != null ? Optional.of(best) : hollow(level, ideal);
	}

	/** Height of a flat ring over the feet: just out of reach of someone standing, within that of a jump. */
	private static final double JUMP = 2.6, DROP = 3;
	/** Under a ceiling, a little lower: a head that bumps into it has its eyes through the ring. */
	private static final double UNDER = 0.3;
	private static final double DEPTH = 6;

	/** The near end of a flat pair: on the ground under one's feet, right below them in the air, or overhead. */
	static SlingPortal.End flatEntry(ServerPlayer player, ServerLevel level, Tilt tilt) {
		Vec3 middle = Vec3.atBottomCenterOf(player.blockPosition()), feet = new Vec3(middle.x, player.getY(), middle.z);
		float yaw = net.minecraft.util.Mth.wrapDegrees(player.getYRot() + 180f);
		if (tilt == Tilt.CEILING) return SlingPortal.End.flat(level, feet.with(net.minecraft.core.Direction.Axis.Y, overhead(level, feet, JUMP)), yaw, tilt);
		HitResult ground = level.clip(new ClipContext(player.position().add(0, 0.2, 0), player.position().add(0, -DEPTH, 0),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		double y = ground.getType() == HitResult.Type.MISS ? player.getY() - 1 : ground.getLocation().y;
		return new SlingPortal.End(level, new Vec3(middle.x, y, middle.z), yaw, tilt);
	}

	/** Its far end: one lands, or stands, exactly on the chosen place if there is room, else on the best spot around. */
	static SlingPortal.End flatExit(ServerLevel level, PortalMark mark, Tilt tilt) {
		BlockPos wanted = mark.place().pos();
		boolean fine = passes(level, wanted) && !level.getBlockState(wanted.below()).getCollisionShape(level, wanted.below()).isEmpty();
		BlockPos pos = fine ? wanted : landing(level, wanted, mark.yaw()).orElseGet(() -> forced(level, wanted));
		Vec3 feet = Vec3.atBottomCenterOf(pos);
		if (tilt == Tilt.FLOOR) return new SlingPortal.End(level, feet, mark.yaw(), tilt);
		return SlingPortal.End.flat(level, feet.with(net.minecraft.core.Direction.Axis.Y, overhead(level, feet, DROP)), mark.yaw(), tilt);
	}

	private static double overhead(ServerLevel level, Vec3 feet, double height) {
		BlockPos pos = BlockPos.containing(feet.add(0, 0.2, 0));
		int room = 2;
		while (room < 5 && isFree(level, pos.above(room))) room++;
		return Math.min(feet.y + height, pos.getY() + room - UNDER);
	}

	/** Where the ring hangs when {@link #landing} finds nothing: right there, half in the wall. */
	static BlockPos forced(ServerLevel level, BlockPos wanted) {
		return wanted.atY(Math.clamp(wanted.getY(), level.getMinY() + 1, level.getMaxY() - 3));
	}

	/** The nearest gap a body fits in, lava excepted. Hanging above water, down on it. */
	private static Optional<BlockPos> hollow(ServerLevel level, BlockPos around) {
		BlockPos best = null;
		for (BlockPos pos : BlockPos.betweenClosed(around.offset(-HOLLOW, -HOLLOW, -HOLLOW), around.offset(HOLLOW, HOLLOW, HOLLOW))) {
			if (level.isOutsideBuildHeight(pos) || best != null && pos.distSqr(around) >= best.distSqr(around)) continue;
			if (holds(level, pos) && holds(level, pos.above())) best = pos.immutable();
		}
		if (best == null) return Optional.empty();
		for (int down = 0; down < SEARCH && isFree(level, best.below(down)); down++) {
			if (level.getFluidState(best.below(down + 1)).is(FluidTags.WATER)) return Optional.of(best.below(down));
		}
		return Optional.of(best);
	}

	private static boolean holds(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && !level.getFluidState(pos).is(FluidTags.LAVA);
	}

	/** Looking at something too near: beyond it, on the first ground where one can step out. */
	static BlockPos beyond(ServerPlayer player, ServerLevel level) {
		Vec3 ahead = Vec3.directionFromRotation(0f, player.getYRot());
		BlockPos feet = BlockPos.containing(player.position().add(0, 0.2, 0));
		for (int away = 5; away <= BEYOND; away++) {
			BlockPos at = BlockPos.containing(player.position().add(ahead.scale(away))).atY(feet.getY());
			for (int up : new int[]{0, 1, -1, 2, -2, 3, -3}) {
				BlockPos pos = at.above(up);
				if (stands(level, pos) && passes(level, BlockPos.containing(Vec3.atBottomCenterOf(pos).add(ahead)))) return pos;
			}
		}
		BlockPos near = BlockPos.containing(player.position().add(ahead.scale(5))).atY(feet.getY());
		return hollow(level, near).orElseGet(() -> forced(level, near));
	}

	/** What stands in the way of a ring there: a low ceiling, walls at its sides, and worst, nowhere to step out to. */
	private static double crowding(ServerLevel level, BlockPos pos, Vec3 out) {
		double cost = isFree(level, pos.above(2)) ? 0 : 3;
		Vec3 feet = Vec3.atBottomCenterOf(pos), side = new Vec3(-out.z, 0, out.x);
		for (int s = -1; s <= 1; s += 2) if (!passes(level, BlockPos.containing(feet.add(side.scale(s))))) cost += 1.5;
		if (!passes(level, BlockPos.containing(feet.add(out)))) cost += 12;
		else if (!passes(level, BlockPos.containing(feet.add(out.scale(2))))) cost += 1;
		return cost;
	}

	private static boolean passes(ServerLevel level, BlockPos pos) {
		return isFree(level, pos) && isFree(level, pos.above());
	}

	private static boolean stands(ServerLevel level, BlockPos pos) {
		BlockPos below = pos.below();
		return !level.getBlockState(below).getCollisionShape(level, below).isEmpty() && opens(level, pos);
	}

	/** Nothing in the way of the ring, whatever is under it. */
	private static boolean opens(ServerLevel level, BlockPos pos) {
		return isFree(level, pos) && isFree(level, pos.above()) && isFree(level, pos.above(2));
	}

	/**
	 * Where the near end goes: a step or two ahead, on ground at about the height of one's feet. At the edge of a cliff it
	 * hangs right in front of the edge, where one can walk into it: never lower, out of sight.
	 */
	static BlockPos entry(ServerPlayer player, ServerLevel level) {
		Vec3 ahead = Vec3.directionFromRotation(0f, player.getYRot());
		BlockPos feet = BlockPos.containing(player.position().add(0, 0.2, 0));
		for (double away = 2.6; away > 1.2; away -= 0.4) {
			BlockPos at = BlockPos.containing(player.position().add(ahead.scale(away))).atY(feet.getY());
			for (BlockPos pos : new BlockPos[]{at, at.above(), at.below()}) if (stands(level, pos)) return pos;
		}
		// A low tunnel: the ring bites into its ceiling.
		for (double away = 2.6; away > 1.2; away -= 0.4) {
			BlockPos at = BlockPos.containing(player.position().add(ahead.scale(away))).atY(feet.getY());
			if (passes(level, at) && !isFree(level, at.below())) return at;
		}
		for (double away = 1; away < 2; away += 0.4) {
			BlockPos at = BlockPos.containing(player.position().add(ahead.scale(away))).atY(feet.getY());
			if (opens(level, at)) return at;
		}
		return feet; // nose against a wall
	}

	/**
	 * Where the far end goes for someone looking at {@code hit}: on ground, as near as possible to that point, at the foot
	 * of a wall or on top of it. Never in a cave behind the wall. Empty if there is nowhere to stand around.
	 */
	static Optional<BlockPos> exit(ServerPlayer player, ServerLevel level, Vec3 hit) {
		boolean solid = !level.noCollision(AABB.ofSize(hit, 0.1, 0.1, 0.1)); // or the open sky
		Vec3 ahead = Vec3.directionFromRotation(0f, player.getYRot());
		BlockPos best = null;
		double least = Double.MAX_VALUE;
		for (double step = -1.5; step <= 3; step += 1.5) {
			BlockPos column = BlockPos.containing(hit.add(ahead.scale(step)));
			for (int up = -(solid ? EXIT_DOWN : SEARCH + EXIT_DOWN); up <= EXIT_UP; up++) {
				BlockPos pos = column.above(up);
				// A little further up is better than all the way down.
				double cost = (up < 0 ? -1.5 * up : up) + Math.abs(step + 1.5) * 0.4;
				if (cost >= least || !stands(level, pos) || !level.canSeeSky(pos.above(2)) && !sees(player, level, pos)) continue;
				cost += crowding(level, pos, ahead);
				if (cost >= least) continue;
				best = pos;
				least = cost;
			}
		}
		return Optional.ofNullable(best);
	}

	private static boolean sees(ServerPlayer player, ServerLevel level, BlockPos pos) {
		return level.clip(new ClipContext(player.getEyePosition(), Vec3.atBottomCenterOf(pos).add(0, 1.4, 0), ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
	}

	private static boolean isFree(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
	}
}
