package com.mcumod.phases.story.world;

import com.mcumod.McuMod;
import com.mcumod.phases.phase2.world.HydraBaseRooms;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.Baron;
import com.mcumod.phases.story.entity.Barnes;
import com.mcumod.phases.story.entity.Barton;
import com.mcumod.phases.story.entity.CaptainRogers;
import com.mcumod.phases.story.entity.OutpostHero;
import com.mcumod.phases.story.entity.RedSkull;
import com.mcumod.phases.story.entity.StoryBoss;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.item.InsigniaItem;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Whoever receives those of HYDRA in a base: Strucker, Zemo, and the Red Skull on his throne. One for each, whatever becomes of him: its radio remembers which
 * one he is and when he was beaten, and it looks for him each time somebody comes, so that a base from before he existed has him too.
 */
public final class Hosts {

	private static final long NEVER = -1;
	/** Ticks: the time it takes the garrison to come back; how long a comrade who comes right after waits; and how long they may stand where he is to appear. */
	private static final int DAYS = 24000 * 3, SOON = 200, WAITS = 10;
	private static final double UNSEEN = 14;
	/** Of the bases that have no rooms of their own: see {@link HydraBaseRooms}. */
	private static final BlockPos STRUCKER = new BlockPos(-3, -10, 6), ZEMO = new BlockPos(-3, -12, 5);
	/** On the roof of an outpost, and the foot of the ladder that goes up there, against its corner. */
	private static final BlockPos BARTON = new BlockPos(-3, 5, 2), LADDER = new BlockPos(7, 0, 4);
	private static final int RUNGS = 5;
	/** Beside Fury. */
	private static final BlockPos ROGERS = new BlockPos(2, 0, 0), BARNES = new BlockPos(3, 0, 1);
	/** Towards whoever comes in. */
	private static final float NORTH = 180;

	/** @param who the one of this base, once there was one @param beaten when he last was */
	private record Host(UUID who, long beaten) {
		private static final Codec<Host> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.optionalFieldOf("who", net.minecraft.util.Util.NIL_UUID).forGetter(Host::who),
				Codec.LONG.optionalFieldOf("beaten", NEVER).forGetter(Host::beaten)
		).apply(i, Host::new));
	}

	private static final Host NOBODY = new Host(net.minecraft.util.Util.NIL_UUID, NEVER);
	/** On the machine of the base. */
	private static final AttachmentType<Host> HOST = AttachmentRegistry.create(McuMod.id("host"), b -> b.persistent(Host.CODEC));
	/** The same, of the second one an outpost may have. */
	private static final AttachmentType<Host> FRIEND = AttachmentRegistry.create(McuMod.id("host_friend"), b -> b.persistent(Host.CODEC));
	/** And of the one on its roof. */
	private static final AttachmentType<Host> ARCHER = AttachmentRegistry.create(McuMod.id("host_archer"), b -> b.persistent(Host.CODEC));
	/** How many times in a row he could not come because somebody was looking. */
	private static final Map<BlockPos, Integer> LOOKED_AT = new HashMap<>();

	private Hosts() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> LOOKED_AT.clear());
	}

	private static BlockPos spot(Post post) {
		return switch (post) {
			case HYDRA_BASE -> STRUCKER;
			case HYDRA_LABORATORY -> ZEMO;
			default -> null;
		};
	}

	/** Which way he looks when nobody is there. */
	public static float facing(Baron one) {
		return one.base() != null && one.level().isLoaded(one.base()) && one.level().getBlockEntity(one.base()) instanceof TransmitterBlockEntity radio ? facing(radio.rooms()) : NORTH;
	}

	private static float facing(HydraBaseRooms rooms) {
		return rooms == null ? NORTH : rooms.facing();
	}

	/** Whether that is the one his base knows. Those of no base are nobody's concern. */
	public static boolean knows(ServerLevel level, Trooper one) {
		if (one.base() == null || !level.isLoaded(one.base()) || !(level.getBlockEntity(one.base()) instanceof TransmitterBlockEntity radio)) return true;
		return radio.getAttachedOrElse(kind(one), NOBODY).who().equals(one.getUUID());
	}

	private static AttachmentType<Host> kind(Trooper one) {
		return one instanceof Barnes ? FRIEND : one instanceof Barton ? ARCHER : HOST;
	}

	/** One of those of an outpost fell back. */
	public static void beaten(ServerLevel level, Trooper one) {
		if (one.base() != null && level.getBlockEntity(one.base()) instanceof TransmitterBlockEntity radio) radio.setAttached(kind(one), new Host(one.getUUID(), level.getGameTime()));
	}

	/** He fell back, or fell: not before a few days for whoever did that. */
	public static void beaten(ServerLevel level, BlockPos base) {
		if (base == null || !(level.getBlockEntity(base) instanceof TransmitterBlockEntity radio)) return;
		radio.setAttached(HOST, new Host(radio.getAttachedOrElse(HOST, NOBODY).who(), level.getGameTime()));
	}

	/** Once a second while somebody is there, everybody of the base being loaded. @param manned when its garrison last came */
	static void tend(ServerLevel level, TransmitterBlockEntity radio, BlockPos origin, List<ServerPlayer> near, long manned) {
		Post post = radio.post();
		if (post == Post.SHIELD_OUTPOST) {
			visit(level, radio, origin, near, StoryEntities.CAPTAIN_ROGERS, HOST, CaptainRogers.AFTER, ROGERS);
			visit(level, radio, origin, near, StoryEntities.BARNES, FRIEND, Barnes.AFTER, BARNES);
			if (visit(level, radio, origin, near, StoryEntities.BARTON, ARCHER, Barton.AFTER, BARTON)) ladder(level, origin);
			return;
		}
		if (post != Post.HYDRA_FORTRESS && spot(post) == null) return;
		Host host = radio.getAttachedOrElse(HOST, NOBODY);
		boolean friends = near.stream().anyMatch(p -> !Sides.shoots(Side.HYDRA, p)), foes = near.stream().anyMatch(p -> Sides.shoots(Side.HYDRA, p));
		long since = level.getGameTime() - host.beaten();
		boolean first = host.beaten() == NEVER;
		if (post == Post.HYDRA_FORTRESS) {
			if (!friends || !first && since < DAYS || level.getDifficulty() == Difficulty.PEACEFUL) return;
			if (level.getEntitiesOfClass(StoryBoss.class, post.grounds(origin), StoryBoss::isAlive).isEmpty()) sit(level, radio, origin, near);
			return;
		}
		if (level.getEntity(host.who()) instanceof Baron one && one.isAlive()) return;
		boolean guest = near.stream().anyMatch(InsigniaItem::isGuest), silent = radio.getBlockState().getValue(TransmitterBlock.SILENT);
		// A base that was silenced stays without him for those who fight it, but not for whoever comes to talk.
		if (!first && manned <= host.beaten() && !(friends && !foes && since > SOON) && !(since > DAYS && (guest || !silent))) return;
		HydraBaseRooms rooms = radio.rooms();
		BlockPos at = rooms == null ? origin.offset(spot(post)) : rooms.host();
		Vec3 feet = free(level, at);
		if (feet == null || waits(level, radio, near, feet)) return;
		EntityType<Baron> type = post == Post.HYDRA_BASE ? StoryEntities.STRUCKER : StoryEntities.ZEMO;
		Baron one = type.create(level, EntitySpawnReason.STRUCTURE);
		if (one == null) return;
		put(one, feet, facing(rooms));
		one.station(radio.getBlockPos(), at, 6);
		// Like the others there: he has the alarm raised before he shoots.
		if (radio.layout() != null) one.watches(List.of());
		radio.setAttached(HOST, new Host(one.getUUID(), host.beaten()));
		if (!level.addFreshEntity(one)) beaten(level, radio.getBlockPos()); // he may not be there: not asked again every second
		else if (isSeen(near, feet)) one.smoke(level, 24);
	}

	/** Those who come to an outpost once somebody there has done what brings them, and stay as long as nobody gets the better of them. */
	private static boolean visit(ServerLevel level, TransmitterBlockEntity radio, BlockPos origin, List<ServerPlayer> near, EntityType<? extends OutpostHero> type, AttachmentType<Host> kind, String after, BlockPos beside) {
		Host host = radio.getAttachedOrElse(kind, NOBODY);
		if (level.getEntity(host.who()) instanceof OutpostHero one && one.isAlive()) return false;
		if (host.beaten() != NEVER && level.getGameTime() - host.beaten() < DAYS) return false;
		if (near.stream().noneMatch(p -> Sides.side(p) != Side.HYDRA && Stories.progress(p).isDone(after))) return false;
		Vec3 feet = free(level, origin.offset(beside));
		if (feet == null || waits(level, radio, near, feet)) return false;
		OutpostHero one = type.create(level, EntitySpawnReason.STRUCTURE);
		if (one == null) return false;
		put(one, feet, 0);
		one.station(radio.getBlockPos(), BlockPos.containing(feet), 4);
		radio.setAttached(kind, new Host(one.getUUID(), host.beaten()));
		if (level.addFreshEntity(one)) return true;
		beaten(level, one);
		return false;
	}

	/** So that one can go and see him. Only where there is nothing yet, and nothing of anybody's is touched. */
	private static void ladder(ServerLevel level, BlockPos origin) {
		BlockState rung = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST);
		for (int i = 0; i < RUNGS; i++) {
			BlockPos at = origin.offset(LADDER).above(i);
			if (level.getBlockState(at).isAir() && rung.canSurvive(level, at)) level.setBlockAndUpdate(at, rung);
		}
	}

	private static void sit(ServerLevel level, TransmitterBlockEntity radio, BlockPos origin, List<ServerPlayer> near) {
		Vec3 seat = RedSkull.seat(origin);
		if (waits(level, radio, near, seat)) return;
		RedSkull skull = new RedSkull(StoryEntities.RED_SKULL, level);
		put(skull, seat, 0);
		skull.station(radio.getBlockPos(), origin.offset(0, Post.HALL_FLOOR + 1, 0), Post.HALL_WIDE);
		skull.sit();
		if (!level.addFreshEntity(skull)) beaten(level, radio.getBlockPos());
		else if (isSeen(near, seat)) skull.appear(level);
	}

	private static void put(Trooper one, Vec3 at, float turn) {
		one.snapTo(at.x, at.y, at.z, turn, 0);
		one.setYHeadRot(turn);
		one.setYBodyRot(turn);
	}

	/** Players may have built there since. */
	private static Vec3 free(ServerLevel level, BlockPos at) {
		Vec3 feet = Vec3.atBottomCenterOf(at);
		return level.noCollision(new AABB(feet.x - 0.35, feet.y, feet.z - 0.35, feet.x + 0.35, feet.y + 2, feet.z + 0.35)) ? feet : Garrison.spot(level, feet, 0, 3, 30);
	}

	/** Not while they look, for a while: then he comes all the same, out of smoke. */
	private static boolean waits(ServerLevel level, TransmitterBlockEntity radio, List<ServerPlayer> near, Vec3 feet) {
		if (isSeen(near, feet) && LOOKED_AT.merge(radio.getBlockPos(), 1, Integer::sum) <= WAITS) return true;
		LOOKED_AT.remove(radio.getBlockPos());
		return false;
	}

	/** Whether one of them would see him appear, or go. */
	public static boolean isSeen(List<ServerPlayer> near, Vec3 feet) {
		return near.stream().anyMatch(p -> {
			Vec3 eyes = p.getEyePosition(), to = feet.add(0, 1, 0).subtract(eyes);
			if (to.length() > UNSEEN && to.dot(p.getLookAngle()) < 0) return false;
			for (double up : new double[]{0.4, 1.7}) {
				if (p.level().clip(new ClipContext(eyes, feet.add(0, up, 0), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) return true;
			}
			return false;
		});
	}
}
