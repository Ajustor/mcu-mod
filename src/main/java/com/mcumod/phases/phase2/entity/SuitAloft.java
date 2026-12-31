package com.mcumod.phases.phase2.entity;

import com.mcumod.McuMod;
import com.mcumod.core.suit.PlateSequence;
import com.mcumod.core.suit.SuitMotion;
import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitMotion.Kind;
import com.mcumod.core.suit.SuitMotion.Plan;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityDataRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * An empty suit or a part of one in the air. It follows a {@link Plan}, which each side works out for itself: whoever draws it asks where it
 * is at that very instant, and a new plan goes on from where it was last drawn. Nothing on the way depends on what the network does.
 */
public abstract class SuitAloft extends Entity {

	private static final EntityDataSerializer<Plan> PLANS = EntityDataSerializer.forValueType(StreamCodec.<RegistryFriendlyByteBuf, Plan>of((buf, plan) -> {
		buf.writeEnum(plan.kind());
		buf.writeBoolean(plan.whole());
		for (Vec3 v : new Vec3[]{plan.from(), plan.to(), plan.push(), plan.out()}) Vec3.STREAM_CODEC.encode(buf, v);
		buf.writeFloat(plan.yaw()).writeFloat(plan.turned()).writeInt(plan.rest()).writeInt(plan.ticks());
	}, buf -> {
		Kind kind = buf.readEnum(Kind.class);
		boolean whole = buf.readBoolean();
		Vec3 from = Vec3.STREAM_CODEC.decode(buf), to = Vec3.STREAM_CODEC.decode(buf), push = Vec3.STREAM_CODEC.decode(buf), out = Vec3.STREAM_CODEC.decode(buf);
		return new Plan(kind, whole, from, to, buf.readFloat(), buf.readFloat(), push, out, buf.readInt(), buf.readInt());
	}));

	static {
		FabricEntityDataRegistry.register(McuMod.id("suit_plan"), PLANS);
	}

	private static final EntityDataAccessor<Plan> PLAN = SynchedEntityData.defineId(SuitAloft.class, PLANS);
	/** The station it leaves or goes to. */
	private static final EntityDataAccessor<Optional<BlockPos>> DOCK = SynchedEntityData.defineId(SuitAloft.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);

	/** Ticks a part goes on turning with the body it leaves. */
	private static final int LETS_GO = 10;

	/** A flame that does not last, which only the client can make. */
	public interface Trail {
		void leave(Vec3 at, Vec3 speed);
	}

	public static Trail trail = (at, speed) -> {
	};

	/** Its age when the plan began, for whoever decides. */
	private int begun;

	/** The rest is for whoever looks: the plan being followed, since when, and how long it had been going when it came into view. */
	private Plan followed = Plan.NONE;
	private float since;
	private boolean turned;
	private int late;
	/** When it was last drawn, or less than 0. */
	private float drawn = -1;
	/** What it goes on from, or null. */
	private Frame seen, first;
	private Vec3 speed = Vec3.ZERO, firstSpeed = Vec3.ZERO;
	/** Whom that part comes off, or null: it stays on them until it goes. Looked for once, when all of it is known. */
	private Player body;
	private boolean sought, lost;

	protected SuitAloft(EntityType<? extends SuitAloft> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** Loads the class while registries are open. */
	static void register() {
	}

	// ------------------------------------------------------------------------------------------------ both sides

	public Plan plan() {
		return entityData.get(PLAN);
	}

	/** Null when no station has anything to do with it. */
	public BlockPos dock() {
		return entityData.get(DOCK).orElse(null);
	}

	protected void dock(BlockPos station) {
		entityData.set(DOCK, Optional.ofNullable(station));
	}

	/** What there is of the suit. */
	public abstract Set<SuitPart> parts();

	/** Where that plan has it, for a goal that may move. */
	protected Frame path(Plan plan, float t, float partial) {
		return plan.at(t);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(PLAN, Plan.NONE);
		builder.define(DOCK, Optional.empty());
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	// ------------------------------------------------------------------------------------------------ who decides

	protected void follow(Plan plan) {
		entityData.set(PLAN, plan);
		begun = tickCount;
	}

	/** Ticks since the plan began. */
	public int age() {
		return tickCount - begun;
	}

	/** Where it is, wherever the entity itself is kept. */
	public Frame now() {
		return path(plan(), age(), 1f);
	}

	/** Blocks a tick. */
	public Vec3 pace() {
		return path(plan(), age() + 0.05f, 1f).at().subtract(path(plan(), age() - 0.05f, 1f).at()).scale(10);
	}

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity tracked) {
		return new ClientboundAddEntityPacket(this, tracked, age());
	}

	// ------------------------------------------------------------------------------------------------ who looks

	@Override
	public void recreateFromPacket(ClientboundAddEntityPacket packet) {
		super.recreateFromPacket(packet);
		late = packet.getData();
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (!PLAN.equals(key) || !level().isClientSide() || plan().equals(followed)) return;
		if (followed == Plan.NONE) {
			followed = plan();
			since = -late;
			if (late < 5) takeOver();
		} else {
			float at = tickCount - drawn < 3 ? drawn : tickCount;
			Frame was = look(at, 1f);
			Vec3 pace = was.at().subtract(look(at - 0.1f, 1f).at()).scale(10);
			followed = plan();
			since = at;
			turned = true;
			goOn(was, pace);
		}
	}

	private Player undressed() {
		if (sought || parts().isEmpty()) return body;
		sought = true;
		if (followed.whole() || followed.rest() <= 0 || isLeavingDock() && dock() != null) return null;
		SuitPart part = parts().iterator().next();
		return body = level().getNearestPlayer(followed.from().x, followed.from().y, followed.from().z, 3, one -> part.place((Player) one).distanceTo(followed.from()) < 0.45);
	}

	/** Null once it has let go. */
	public Player body(float partial) {
		return holder(going(partial));
	}

	/** Whoever it comes off still has it on, as their slot may be told of a moment later: that is the one to be drawn. */
	public boolean isStillOn() {
		Player from = followed.whole() || going(0) >= 4 ? null : body(0f);
		if (from == null) return false;
		for (SuitPart part : parts()) {
			ItemStack worn = from.getItemBySlot(ArmorGantryBlockEntity.slotOf(part.piece()));
			if (!worn.is(piece(part).getItem()) || !SuitParts.of(worn).contains(part)) return false;
		}
		return true;
	}

	/** The piece of the suit that part of it belongs to. */
	protected abstract ItemStack piece(SuitPart part);

	private Player holder(float t) {
		if (followed.rest() <= 0 || t >= followed.rest() + LETS_GO || undressed() == null) return null;
		// Not all the way with somebody who is sent elsewhere at once: farther than the fastest suit flies.
		lost |= body.position().distanceTo(followed.from()) > 3 + 3.5 * Math.max(0, t);
		return lost ? null : body;
	}

	/** Somebody was in it, or a station had it: it opens, then goes. @return ticks since it was told to, less than 0 before that, or {@link Float#MAX_VALUE} if it was not in anything */
	public float leaving(float partial) {
		boolean docked = isLeavingDock() && dock() != null;
		if (followed.whole() || followed.rest() <= 0 || !docked && undressed() == null) return Float.MAX_VALUE;
		return going(partial) - Math.max(docked ? 4 : 0, followed.rest() - PlateSequence.LEAVES);
	}

	protected static Frame moved(Frame now, Vec3 by, float turn) {
		return new Frame(now.at().add(by), now.yaw() + turn, now.lean(), now.roll(), now.air(), now.crouch(), now.kick(), now.open(), now.thrust());
	}

	/** It has just come into view: something else may have been there until now. */
	protected void takeOver() {
	}

	/** From there, at that speed, onto the plan. */
	protected final void goOn(Frame was, Vec3 pace) {
		seen = was;
		speed = pace;
		first = path(followed, 0, 1f);
		firstSpeed = path(followed, 0.05f, 1f).at().subtract(first.at()).scale(20);
	}

	/** @param time its age, between two ticks too */
	private Frame look(float time, float partial) {
		Frame now = path(followed, time - since, partial);
		float held = holder(time - since) == null ? 0 : 1 - SuitMotion.ease(time - since, followed.rest(), followed.rest() + LETS_GO);
		if (held > 0) { // as they move meanwhile
			SuitPart part = parts().iterator().next();
			float round = Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot), turned = part == SuitPart.HELMET ? Mth.rotLerp(partial, body.yHeadRotO, body.yHeadRot) : round;
			Vec3 there = part.place(body.getPosition(partial), round, body.getBbHeight(), body.getScale());
			now = moved(now, there.subtract(followed.from()).scale(held), Mth.wrapDegrees(turned - followed.yaw()) * held);
		}
		return seen == null ? now : SuitMotion.join(seen, speed, first, firstSpeed, now, time - since);
	}

	/** Where it is and how it holds itself on this frame. */
	public Frame look(float partial) {
		return look(tickCount + partial, partial);
	}

	/** The same, for the screen: a new plan will go on from there. */
	public Frame draw(float partial) {
		drawn = tickCount + partial;
		return look(partial);
	}

	/** As it was last drawn, and its speed then. */
	protected Frame lastSeen() {
		return look(drawn < 0 ? tickCount : drawn, 1f);
	}

	protected Vec3 lastPace() {
		float at = drawn < 0 ? tickCount : drawn;
		return look(at, 1f).at().subtract(look(at - 0.1f, 1f).at()).scale(10);
	}

	/** It follows another plan than the one it left with. */
	protected boolean hasTurned() {
		return turned;
	}

	/** Ticks since the plan began, for whoever looks. */
	public float going(float partial) {
		return tickCount + partial - since;
	}

	/** The station still has it, or has it already: it is the one to be drawn. */
	public boolean isInStation() {
		if (dock() == null || !(level().getBlockEntity(dock()) instanceof SuitStationBlockEntity station)) return false;
		float t = going(0);
		return (followed.kind() == Kind.RISE || isLeavingDock() ? t < 4 : t > followed.end() - 6) && !Collections.disjoint(station.parts(), parts());
	}

	/** It goes from its station to something else than one. */
	protected boolean isLeavingDock() {
		return followed.kind() == Kind.RISE;
	}

	/** How far the holders of its station are open for it, 0 to 1. */
	public float holders(float partial) {
		float t = going(partial);
		int wait = Math.max(0, followed.rest());
		if (isLeavingDock()) {
			float gone = wait + (followed.whole() ? SuitMotion.CROUCH : 0);
			return SuitMotion.ease(t, 0, SuitMotion.HOLDERS) * (1 - SuitMotion.ease(t, gone + 12, gone + 20));
		}
		float there = followed.kind() == Kind.DESCEND ? SuitMotion.APPROACH : followed.end(), shut = followed.kind() == Kind.DESCEND ? SuitMotion.SETTLE - 6 : 0;
		return SuitMotion.ease(t, there - 24, there - 10) * (1 - SuitMotion.ease(t, there + shut, there + shut + 7));
	}

	/** Too close to where it goes to blow flames at it. */
	protected boolean isBraking() {
		return false;
	}

	/** Something happens at that moment, and this is the tick it does. */
	protected boolean passes(float moment) {
		float t = going(0);
		return t >= moment && t < moment + 1;
	}

	protected void watch() {
		Frame now = look(0f);
		setPos(now.at());
		if (dock() != null && level().getBlockEntity(dock()) instanceof SuitStationBlockEntity station) station.visit(this);
		if (isBraking()) return;
		hiss(this, now, followed.whole());
		burn(now, look(1f).at().subtract(now.at()), followed.whole());
	}

	/** @param whole a suit, not a part of one */
	static void hiss(Entity who, Frame now, boolean whole) {
		if (now.thrust() < 0.05f || who.tickCount % 5 != 0) return;
		who.level().playLocalSound(now.at().x, now.at().y, now.at().z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, (whole ? 0.6f : 0.18f) * now.thrust(), whole ? 0.5f : 1.2f, false);
	}

	/** What its thrusters leave behind within a tick, for whoever looks. */
	static void burn(Frame now, Vec3 moved, boolean whole) {
		// Only behind something that moves: it would heap up under one that is about to lock.
		if (now.thrust() < 0.05f || moved.length() < 0.2) return;
		Vec3 back = Vec3.directionFromRotation(0f, now.yaw()).scale(-Math.sin(Math.toRadians(now.lean()))), under = back.add(0, -Math.cos(Math.toRadians(now.lean())), 0);
		Vec3 at = whole ? now.at().add(0, 0.9, 0).add(under.scale(1)) : now.at().add(under.scale(0.25)), away = under.scale(0.2).add(moved.scale(0.3));
		trail.leave(at, away);
	}
}
