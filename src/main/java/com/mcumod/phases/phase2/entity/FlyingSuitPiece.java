package com.mcumod.phases.phase2.entity;

import net.minecraft.server.level.ServerPlayer;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.core.suit.SuitPiece;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.core.suit.SuitMotion;
import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitMotion.Plan;
import com.mcumod.core.suit.SuitPart;
import java.util.Comparator;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A piece of a suit, or one part of it, on its way to (or off) its owner. It holds the real item: whatever happens it ends up worn, in the
 * inventory, or on the ground, never lost.
 */
public class FlyingSuitPiece extends SuitAloft {

	private static final EntityDataAccessor<ItemStack> STACK =
			SynchedEntityData.defineId(FlyingSuitPiece.class, EntityDataSerializers.ITEM_STACK);
	/** Entity id of the player it goes to, or -1. */
	private static final EntityDataAccessor<Integer> TARGET =
			SynchedEntityData.defineId(FlyingSuitPiece.class, EntityDataSerializers.INT);
	/** It is about to dress them. */
	private static final EntityDataAccessor<Boolean> EQUIP =
			SynchedEntityData.defineId(FlyingSuitPiece.class, EntityDataSerializers.BOOLEAN);
	/** How it comes into view: out of the pack of its owner, whom it then goes around, or out of a case. */
	private static final EntityDataAccessor<Integer> SOURCE =
			SynchedEntityData.defineId(FlyingSuitPiece.class, EntityDataSerializers.INT);
	private static final int IN_SIGHT = 0, PACK = 1, CASE = 2;
	/** Ticks it takes to grow out of there, or to shrink into it; that it opens in to let the body in; that it is still there once it is on. */
	private static final int GROW = 6, OPEN = 8, LINGER = 6;

	private UUID owner;
	/** How its owner is turned, without a jump when they go round; since that plan. */
	private float facing;
	private Plan chased;
	private boolean worn;
	/** Its owner has it now: ticks it still has to be there for whoever looks, or 0 before that. */
	private int left;

	public FlyingSuitPiece(EntityType<? extends FlyingSuitPiece> type, Level level) {
		super(type, level);
	}

	/**
	 * Out of something that opens, or from wherever it was hidden.
	 *
	 * @param push  what it does first, and how far
	 * @param wait  ticks before it does
	 * @param equip true to put the piece on, false to store it in the inventory
	 * @return whether it is in the world, and has the piece
	 */
	public static boolean launch(ServerLevel level, Player owner, ItemStack stack, Vec3 from, Vec3 push, int wait, boolean equip) {
		return launch(level, owner, stack, from, owner.yBodyRot, push, wait, equip, CASE, null) != null;
	}

	/** From a suit that stands there, or a body: it stays in its place until it leaves. @param dock the station it was in, or null. @return null if the world would not have it */
	public static FlyingSuitPiece launch(ServerLevel level, Player owner, ItemStack stack, Vec3 from, float yaw, Vec3 push, int wait, boolean equip, BlockPos dock) {
		return launch(level, owner, stack, from, yaw, push, wait, equip, IN_SIGHT, dock);
	}

	/** Out of their own inventory, round them and onto them. */
	public static boolean unpack(ServerLevel level, Player owner, ItemStack stack, Vec3 push, int wait) {
		return launch(level, owner, stack, pack(owner.yBodyRot, owner.getBbHeight()), owner.yBodyRot, push, wait, true, PACK, null) != null;
	}

	private static FlyingSuitPiece launch(ServerLevel level, Player owner, ItemStack stack, Vec3 from, float yaw, Vec3 push, int wait, boolean equip, int source, BlockPos dock) {
		FlyingSuitPiece piece = new FlyingSuitPiece(Phase2Entities.FLYING_SUIT_PIECE, level);
		piece.owner = owner.getUUID();
		piece.entityData.set(STACK, stack.copy());
		piece.entityData.set(TARGET, owner.getId());
		piece.entityData.set(EQUIP, equip);
		piece.entityData.set(SOURCE, source);
		piece.dock(dock);
		piece.snapTo(source == PACK ? owner.position().add(from) : from, yaw, 0f);
		piece.follow(piece.towards(owner, from, yaw, push, wait));
		return level.addFreshEntity(piece) ? piece : null;
	}

	private Plan towards(Player target, Vec3 from, float yaw, Vec3 push, int wait) {
		Vec3 start = entityData.get(SOURCE) == PACK ? target.position().add(from) : from, goal = goal(target, 1f);
		return Plan.glide(from, goal, yaw, target.yBodyRot, push, out(target.yBodyRot), wait, SuitMotion.crossing(start.distanceTo(goal)));
	}

	/** Its owner went to another dimension: it is there at once, for the land it was crossing may stop with them gone. */
	void follow(Player target) {
		if (belongsTo(target)) arrive((ServerLevel) target.level(), target);
	}

	/** Will put itself on this player. */
	public boolean isComingTo(Player player) {
		return left == 0 && equips() && belongsTo(player);
	}

	public boolean belongsTo(Player player) {
		return player.getUUID().equals(owner);
	}

	/** Out of its battery, for a torso that is asked to pay while it flies. @return whether there was enough */
	public boolean spend(long cost) {
		ItemStack stack = getItem().copy();
		if (left > 0 || !SuitCharge.spend(stack, cost)) return false;
		entityData.set(STACK, stack);
		return true;
	}

	private boolean equips() {
		return entityData.get(EQUIP);
	}

	/** Entity id of the player it is about to dress, or -1. */
	public int wearerId() {
		return equips() && !(level().isClientSide() && isWorn()) ? entityData.get(TARGET) : -1;
	}

	/** Empty once it has been handed over. */
	public ItemStack getItem() {
		return left > 0 ? ItemStack.EMPTY : entityData.get(STACK);
	}

	private EquipmentSlot slot() {
		return entityData.get(STACK).getItem() instanceof MarkSuitPieceItem piece ? ArmorGantryBlockEntity.slotOf(piece.piece()) : EquipmentSlot.CHEST;
	}

	@Override
	public Set<SuitPart> parts() {
		return SuitParts.of(entityData.get(STACK));
	}

	/** What stands for it where it goes: the torso for a whole chestplate. */
	public SuitPart part() {
		Set<SuitPart> parts = parts();
		return parts.isEmpty() ? SuitPart.TORSO : parts.iterator().next();
	}

	// ------------------------------------------------------------------------------------------------ the way

	private static Vec3 pack(float yaw, float tall) {
		return Vec3.directionFromRotation(0f, yaw).scale(-0.25).add(0, tall * 0.62, 0);
	}

	private Vec3 goal(Player target, float partial) {
		Vec3 feet = target.getPosition(partial);
		float yaw = Mth.rotLerp(partial, target.yBodyRotO, target.yBodyRot);
		return equips() ? part().place(feet, yaw, target.getBbHeight(), target.getScale()) : feet.add(pack(yaw, target.getBbHeight()));
	}

	private Vec3 out(float yaw) {
		return equips() ? part().out(yaw, true) : Vec3.directionFromRotation(0f, yaw).scale(-1);
	}

	/** Null when they are not in sight. */
	public Player target() {
		return entityData.get(TARGET) >= 0 && level().getEntity(entityData.get(TARGET)) instanceof Player player ? player : null;
	}

	/** To wherever its owner is by now. */
	@Override
	protected Frame path(Plan plan, float t, float partial) {
		Player target = target();
		if (target == null) return plan.at(t);
		if (plan != chased) {
			chased = plan;
			facing = plan.turned();
		}
		facing += Mth.wrapDegrees(Mth.rotLerp(partial, target.yBodyRotO, target.yBodyRot) - facing);
		return plan.at(t, entityData.get(SOURCE) == PACK ? target.getPosition(partial).add(plan.from()) : plan.from(), goal(target, partial), facing, out(facing));
	}

	/** Its owner has that part on, or had it already: it is the one to be drawn. */
	public boolean isWorn() {
		if (!worn) worn = equips() && target() instanceof Player target && target.getItemBySlot(slot()).is(entityData.get(STACK).getItem()) && SuitParts.of(target.getItemBySlot(slot())).containsAll(parts());
		return worn;
	}

	/** Out of a pack and into one, it is not seen at its full size. */
	public float size(float partial) {
		float t = going(partial);
		float size = entityData.get(SOURCE) == IN_SIGHT ? 1 : SuitMotion.ease(t, plan().rest(), plan().rest() + GROW);
		return equips() ? size : size * (1 - SuitMotion.ease(t, plan().end() - GROW, plan().end()));
	}

	/** How much of the way is behind it, 0 to 1. */
	public float nearness(float partial) {
		return SuitMotion.ease(going(partial), plan().rest(), plan().end() - SuitMotion.LOCK);
	}

	/** How far it has opened to let the body in, 0 to 1. */
	public float open(float partial) {
		return equips() ? SuitMotion.ease(going(partial), plan().end() - OPEN, plan().end()) : 0;
	}

	@Override
	protected boolean isLeavingDock() {
		return true;
	}

	/** It was one of those pictures until now: goes on from where that was seen. */
	@Override
	protected void takeOver() {
		SuitFlight flight = level().getEntitiesOfClass(SuitFlight.class, getBoundingBox().inflate(16), f -> !f.isReplaced() && f.parts().equals(parts())).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
		if (flight == null) return;
		goOn(flight.lastSeen(), flight.lastPace());
		flight.replaced();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(STACK, ItemStack.EMPTY);
		builder.define(TARGET, -1);
		builder.define(EQUIP, false);
		builder.define(SOURCE, IN_SIGHT);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (!isWorn() && size(0f) > 0.05f) watch();
			return;
		}
		if (left > 0) {
			if (--left == 0) discard();
			return;
		}
		ServerLevel level = (ServerLevel) level();
		Player target = owner == null ? null : level.getPlayerInAnyDimension(owner);
		if (getItem().isEmpty()) {
			discard();
			return;
		}
		if (target == null) { // disconnected: stays here until its owner is back
			if (entityData.get(TARGET) < 0) return;
			entityData.set(TARGET, -1);
			entityData.set(SOURCE, IN_SIGHT);
			follow(Plan.glide(position(), position(), getYRot(), getYRot(), Vec3.ZERO, Vec3.ZERO, 0, 20));
			return;
		}
		if (!target.isAlive()) {
			spawnAtLocation(level, getItem());
			discard();
			return;
		}
		if (target.level() != level) {
			arrive((ServerLevel) target.level(), target);
			return;
		}
		if (entityData.get(TARGET) != target.getId()) { // they have reconnected or respawned, or this land has just been loaded
			entityData.set(TARGET, target.getId());
			follow(towards(target, position(), getYRot(), Vec3.ZERO, 0));
		}
		Frame now = now();
		setPos(now.at());
		setYRot(now.yaw());
		if (age() >= plan().end()) arrive(level, target);
	}

	private void arrive(ServerLevel level, Player target) {
		ItemStack stack = getItem();
		if (equips()) {
			ItemStack before = target.getItemBySlot(slot());
			SuitPiece piece = stack.getItem() instanceof MarkSuitPieceItem item ? item.piece() : SuitPiece.CHEST;
			ItemStack joined = SuitParts.join(before, stack);
			target.setItemSlot(slot(), joined.isEmpty() ? stack : joined);
			boolean over = UnderSuit.goesOver(stack) && !before.is(stack.getItem());
			stack = joined.isEmpty() ? before : ItemStack.EMPTY;
			if (over && !stack.isEmpty() && UnderSuit.keep((ServerPlayer) target, piece, stack)) stack = ItemStack.EMPTY;
		}
		NonNullList<ItemStack> stored = target.getInventory().getNonEquipmentItems();
		for (int i = 0; i < stored.size() && !stack.isEmpty(); i++) {
			ItemStack joined = SuitParts.join(stored.get(i), stack);
			if (joined.isEmpty()) continue;
			target.getInventory().setItem(i, joined);
			stack = ItemStack.EMPTY;
		}
		if (!stack.isEmpty() && !target.getInventory().add(stack)) target.drop(stack, true, Prediction.SERVER_ONLY);
		level.playSound(null, target.blockPosition(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1f, 1.2f);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 8, 0.2, 0.2, 0.2, 0.05);
		left = LINGER; // whoever looks sees it here until they see it on
		if (!equips() || target.level() != level()) discard();
	}

	/** Nothing left to save once it has been handed over. */
	@Override
	public boolean shouldBeSaved() {
		return left == 0 && super.shouldBeSaved();
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		entityData.set(STACK, input.read("item", ItemStack.CODEC).orElse(ItemStack.EMPTY));
		owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
		entityData.set(EQUIP, input.getIntOr("equip", 0) == 1);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		if (!getItem().isEmpty()) output.store("item", ItemStack.CODEC, getItem());
		output.storeNullable("owner", UUIDUtil.CODEC, owner);
		output.putInt("equip", equips() ? 1 : 0);
	}
}
