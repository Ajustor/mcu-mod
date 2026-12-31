package com.mcumod.phases.phase2.entity;

import com.mcumod.core.suit.SuitMotion;
import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitMotion.Kind;
import com.mcumod.core.suit.SuitMotion.Plan;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.core.suit.SuitStance.Mode;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * An empty suit, or one part of it, that takes off, comes down or goes over to a station. Only a picture: whoever sent it has the pieces, and
 * it is neither saved nor to be touched. The entity itself stays on the ground, at the end of the way that can be seen.
 */
public class SuitFlight extends SuitAloft {

	private static final List<EntityDataAccessor<ItemStack>> PIECES = List.of(
			SynchedEntityData.defineId(SuitFlight.class, EntityDataSerializers.ITEM_STACK), SynchedEntityData.defineId(SuitFlight.class, EntityDataSerializers.ITEM_STACK),
			SynchedEntityData.defineId(SuitFlight.class, EntityDataSerializers.ITEM_STACK), SynchedEntityData.defineId(SuitFlight.class, EntityDataSerializers.ITEM_STACK));
	/** Where it comes from when there is nothing above; further than that, a new one starts there rather than this one turning round. */
	private static final int HIGH = 36, FAR = 26;
	public static final int SIGHT = 64;
	/** Ticks it is still there, unseen, once somebody else has the pieces. */
	private static final int LINGER = 9;

	/** Ticks left, or less than 0 while it is needed. */
	private int left = -1;
	/** What the suit was doing on the ground, for whoever looks: its age, its steps, and where it was looking. */
	private float idle, stride, stepping, aside, down;

	public SuitFlight(EntityType<? extends SuitFlight> type, Level level) {
		super(type, level);
	}

	// ------------------------------------------------------------------------------------------------ taking off

	/** Takes off from there. @param dock the station it leaves, or null. @return null if nobody would see it */
	public static SuitFlight leave(ServerLevel level, List<ItemStack> pieces, Vec3 from, float yaw, Vec3 towards, BlockPos dock) {
		return show(level, pieces, Plan.rise(true, from, towards, yaw, Vec3.ZERO, dock == null ? 0 : SuitMotion.HOLDERS), dock);
	}

	/** The same for one that was in the air already. */
	public static SuitFlight goOn(ServerLevel level, List<ItemStack> pieces, Vec3 from, float yaw, Vec3 towards) {
		return show(level, pieces, Plan.rise(true, from, towards, yaw, Vec3.ZERO, -SuitMotion.CROUCH), null);
	}

	/** One part of a suit leaves for the sky. @param from its middle; push: what it does first; wait: ticks before it does */
	public static SuitFlight leave(ServerLevel level, ItemStack piece, Vec3 from, float yaw, Vec3 push, Vec3 towards, BlockPos dock, int wait) {
		return show(level, List.of(piece), Plan.rise(false, from, towards, yaw, push, wait), dock);
	}

	// ------------------------------------------------------------------------------------------------ coming down

	/** Comes down there, in {@link SuitMotion#DESCENT} ticks. @param from which way it comes from */
	public static SuitFlight arrive(ServerLevel level, List<ItemStack> pieces, Vec3 from, Vec3 goal, float yaw, BlockPos dock) {
		Vec3 sky = sky(level, from, goal);
		return show(level, pieces, Plan.descend(sky, goal, (float) Math.toDegrees(Math.atan2(sky.x - goal.x, goal.z - sky.z)), yaw), dock);
	}

	/** The same for one part of a suit that would stand there. */
	public static SuitFlight arrive(ServerLevel level, ItemStack piece, SuitPart part, Vec3 from, Vec3 feet, float yaw, BlockPos dock) {
		Vec3 goal = middle(part, feet, yaw);
		return show(level, List.of(piece), Plan.glide(sky(level, from, goal), goal, yaw, yaw, Vec3.ZERO, part.out(yaw, false), 0, SuitMotion.DESCENT), dock);
	}

	/** One part goes straight to its place in a station close by. @param from its middle; push: what it does first */
	public static SuitFlight cross(ServerLevel level, ItemStack piece, SuitPart part, Vec3 from, float yaw, Vec3 push, Vec3 feet, float turned, BlockPos dock, int wait, int ticks) {
		return show(level, List.of(piece), Plan.glide(from, middle(part, feet, turned), yaw, turned, push, part.out(turned, false), wait, ticks), dock);
	}

	/** Straight down out of what is above, or from the side it comes from when that is only sky. */
	private static Vec3 sky(ServerLevel level, Vec3 from, Vec3 goal) {
		int free = 0;
		while (free < HIGH && level.noCollision(Phase2Entities.SUIT_FLIGHT.getDimensions().makeBoundingBox(goal.add(0, free + 1, 0)))) free++;
		if (free < HIGH) return goal.add(0, free + 2.2, 0);
		Vec3 way = new Vec3(from.x - goal.x, 0, from.z - goal.z);
		return goal.add(way.length() < 1 ? Vec3.ZERO : way.normalize().scale(FAR)).add(0, HIGH, 0);
	}

	private static Vec3 middle(SuitPart part, Vec3 feet, float yaw) {
		return part.place(feet, yaw, SuitSentry.TALL, 1);
	}

	/** Out of a station by the front, each on its own side. */
	public static Vec3 push(SuitPart part, float yaw) {
		Vec3 ahead = Vec3.directionFromRotation(0f, yaw), aside = part.out(yaw, true);
		return ahead.scale(1.1).add(aside.scale(0.5)).add(0, 0.25 + 0.05 * part.ordinal(), 0);
	}

	private static SuitFlight show(ServerLevel level, List<ItemStack> pieces, Plan plan, BlockPos dock) {
		Vec3 ground = plan.kind() == Kind.RISE ? plan.from() : plan.to();
		if (!level.isPositionEntityTicking(BlockPos.containing(ground))) return null; // nobody is there to see it
		SuitFlight flight = new SuitFlight(Phase2Entities.SUIT_FLIGHT, level);
		for (ItemStack stack : pieces) if (stack.getItem() instanceof MarkSuitPieceItem item) flight.entityData.set(PIECES.get(item.piece().ordinal()), stack.copy());
		flight.snapTo(ground, plan.yaw(), 0f);
		flight.dock(dock);
		flight.follow(plan);
		return level.addFreshEntity(flight) ? flight : null;
	}

	// ------------------------------------------------------------------------------------------------ changing one's mind

	/** It can go there from where it is, in full view. */
	private boolean sees(Vec3 goal) {
		Vec3 here = now().at();
		return !isRemoved() && left < 0 && here.distanceTo(goal) < SIGHT
				&& level().clip(new ClipContext(here.add(0, 1, 0), goal.add(0, 1.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
	}

	/** It was going somewhere else: lands there instead, from where it is. @return whether it can */
	public boolean turnTo(Vec3 goal, float yaw, BlockPos dock) {
		if (!sees(goal)) return false;
		Frame here = now();
		dock(dock);
		follow(Plan.descend(here.at(), goal, here.yaw(), yaw));
		snapTo(goal, yaw, 0f);
		return true;
	}

	/** The same for one part, to its place on a suit that would stand there. */
	public boolean turnTo(SuitPart part, Vec3 feet, float yaw, BlockPos dock) {
		Vec3 goal = middle(part, feet, yaw);
		if (!sees(goal)) return false;
		Frame here = now();
		Vec3 pace = pace();
		dock(dock);
		follow(Plan.glide(here.at(), goal, here.yaw(), yaw, pace.scale(5), part.out(yaw, false), 0, SuitMotion.DESCENT));
		snapTo(goal, yaw, 0f);
		return true;
	}

	/** Up again, from where it is. */
	public void climb(Vec3 towards) {
		Frame here = now();
		dock(null);
		follow(Plan.rise(plan().whole(), here.at(), towards, here.yaw(), Vec3.ZERO, -SuitMotion.CROUCH));
	}

	/** Somebody has the pieces now: whoever looks goes on seeing it until they see them there. */
	public void finish() {
		left = LINGER;
	}

	/** Not worth going on from any more. */
	public boolean isOver() {
		return isRemoved() || left >= 0;
	}

	/** For whoever looks: the real thing is there now. */
	void replaced() {
		left = 0;
	}

	public boolean isReplaced() {
		return left == 0;
	}

	// ------------------------------------------------------------------------------------------------ being looked at

	@Override
	protected ItemStack piece(SuitPart part) {
		return piece(ArmorGantryBlockEntity.slotOf(part.piece()));
	}

	public ItemStack piece(EquipmentSlot slot) {
		for (SuitPiece piece : SuitPiece.values()) if (ArmorGantryBlockEntity.slotOf(piece) == slot) return entityData.get(PIECES.get(piece.ordinal()));
		return ItemStack.EMPTY;
	}

	@Override
	public Set<SuitPart> parts() {
		EnumSet<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		for (EntityDataAccessor<ItemStack> piece : PIECES) parts.addAll(SuitParts.of(entityData.get(piece)));
		return parts;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		PIECES.forEach(piece -> builder.define(piece, ItemStack.EMPTY));
	}

	/** From a suit that stood there: with its breath, and the step it was taking. Or off a head, which looked up or down. */
	@Override
	protected void takeOver() {
		if (!plan().whole() && plan().kind() != Kind.DESCEND && parts().contains(SuitPart.HELMET)) {
			for (LivingEntity body : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.5))) down = body.getXRot();
		}
		if (plan().kind() != Kind.RISE || !plan().whole()) return;
		for (SuitSentry sentry : level().getEntitiesOfClass(SuitSentry.class, getBoundingBox().inflate(0.5))) {
			idle = sentry.tickCount;
			stride = sentry.walkAnimation.position();
			stepping = sentry.walkAnimation.speed();
			aside = Mth.wrapDegrees(sentry.yHeadRot - sentry.yBodyRot);
			down = sentry.getXRot();
			goOn(sentry.mode() == Mode.GROUND ? Frame.still(sentry.position(), sentry.yBodyRot) : sentry.look(1f), sentry.position().subtract(sentry.xo, sentry.yo, sentry.zo));
			return;
		}
	}

	/** Its breath goes on from that of the suit that stood, and is where that of the next one begins. */
	public float breath(float partial) {
		return plan().kind() == Kind.RISE ? idle + going(partial) : 0;
	}

	public float stride() {
		return stride;
	}

	public float stepping(float partial) {
		return stepping * settled(partial);
	}

	/** Degrees its head is turned to a side, then down. */
	public float aside(float partial) {
		return aside * settled(partial);
	}

	public float down(float partial) {
		return down * settled(partial);
	}

	private float settled(float partial) {
		return hasTurned() ? 0 : 1 - SuitMotion.ease(going(partial), 0, 6);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			watch();
			return;
		}
		if (left >= 0 && --left < 0 || age() > plan().end() + 40 || plan().kind() == Kind.RISE && age() > plan().end()) discard();
	}

	@Override
	protected void watch() {
		super.watch();
		Plan plan = plan();
		if (plan.kind() == Kind.DESCEND && passes(SuitMotion.APPROACH - 1)) touch(plan.to());
		if (plan.kind() == Kind.RISE && plan.whole() && passes(plan.rest() + 4)) {
			level().playLocalSound(getX(), getY(), getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.9f, 0.6f, false);
			if (plan.rest() >= 0) dust(level(), plan.from(), 16, 0.1);
		}
		if (plan.kind() == Kind.GLIDE && passes(plan.end())) {
			Vec3 at = plan.to();
			for (int i = 0; i < 9; i++) level().addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, random.nextGaussian() * 0.25, random.nextGaussian() * 0.25, random.nextGaussian() * 0.25);
		}
	}

	private void touch(Vec3 at) {
		level().playLocalSound(at.x, at.y, at.z, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1f, 0.7f, false);
		dust(level(), at, 24, 0.14);
	}

	/** A ring of it along the ground, and some of the ground itself. */
	static void dust(Level level, Vec3 at, int grains, double speed) {
		BlockState ground = level.getBlockState(BlockPos.containing(at.add(0, -0.2, 0)));
		for (int i = 0; i < grains; i++) {
			double angle = Math.PI * 2 * i / grains, x = Math.cos(angle), z = Math.sin(angle);
			level.addParticle(i % 4 == 0 ? ParticleTypes.CLOUD : ParticleTypes.DUST_PLUME, at.x + x * 0.4, at.y + 0.06, at.z + z * 0.4, x * speed, 0.01, z * speed);
			if (i % 2 == 0 && !ground.isAir()) level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x + x * 0.5, at.y + 0.1, at.z + z * 0.5, x * 0.2, 0.15, z * 0.2);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
