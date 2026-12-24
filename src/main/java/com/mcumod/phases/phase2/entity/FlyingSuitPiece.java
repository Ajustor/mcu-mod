package com.mcumod.phases.phase2.entity;

import net.minecraft.server.level.ServerPlayer;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.core.suit.SuitPiece;
import net.minecraft.util.Prediction;
import com.mcumod.core.abilities.hooks.TrajectorySolver;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.core.suit.SuitPart;
import java.util.UUID;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A Mark 42 piece on its way to (or off) its owner. It holds the real item: whatever happens it ends up worn, in the
 * inventory, or on the ground, never lost.
 */
public class FlyingSuitPiece extends Entity {

	private static final EntityDataAccessor<ItemStack> STACK =
			SynchedEntityData.defineId(FlyingSuitPiece.class, EntityDataSerializers.ITEM_STACK);
	/** Entity id of the player it is about to dress, or -1. */
	private static final EntityDataAccessor<Integer> WEARER =
			SynchedEntityData.defineId(FlyingSuitPiece.class, EntityDataSerializers.INT);
	private static final int MAX_TICKS = 200;
	private static final double SPEED = 1.3;

	private UUID owner;
	private boolean equip;
	/** Ticks of free flight before homing. */
	private int delay;

	public FlyingSuitPiece(EntityType<? extends FlyingSuitPiece> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** @param equip true to put the piece on, false to store it in the inventory */
	public static void launch(ServerLevel level, Player owner, ItemStack stack, Vec3 from, Vec3 velocity, int delay, boolean equip) {
		FlyingSuitPiece piece = new FlyingSuitPiece(Phase2Entities.FLYING_SUIT_PIECE, level);
		piece.owner = owner.getUUID();
		piece.equip = equip;
		piece.delay = delay;
		piece.entityData.set(STACK, stack.copy());
		piece.entityData.set(WEARER, equip ? owner.getId() : -1);
		piece.snapTo(from);
		piece.setDeltaMovement(velocity);
		level.addFreshEntity(piece);
	}

	/** Its owner went to another dimension: it is there at once, for the land it was crossing may stop with them gone. */
	void follow(Player target) {
		if (target.getUUID().equals(owner)) arrive((ServerLevel) target.level(), target);
	}

	/** Will put itself on this player. */
	boolean isComingTo(Player player) {
		return equip && player.getUUID().equals(owner);
	}

	public int wearerId() {
		return entityData.get(WEARER);
	}

	public ItemStack getItem() {
		return entityData.get(STACK);
	}

	private EquipmentSlot slot() {
		return getItem().getItem() instanceof MarkSuitPieceItem piece ? ArmorGantryBlockEntity.slotOf(piece.piece()) : EquipmentSlot.CHEST;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(STACK, ItemStack.EMPTY);
		builder.define(WEARER, -1);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			level().addParticle(ParticleTypes.SMALL_FLAME, getX(), getY(), getZ(), 0, -0.05, 0);
			return;
		}
		ServerLevel level = (ServerLevel) level();
		Player target = owner == null ? null : level.getPlayerInAnyDimension(owner);
		if (getItem().isEmpty()) {
			discard();
			return;
		}
		if (target == null) return; // disconnected: hovers here until its owner is back
		if (!target.isAlive()) {
			spawnAtLocation(level, getItem());
			discard();
			return;
		}
		if (target.level() != level) {
			arrive((ServerLevel) target.level(), target);
			return;
		}
		entityData.set(WEARER, equip ? target.getId() : -1); // they may have reconnected or respawned
		if (tickCount <= delay) {
			setPos(position().add(getDeltaMovement()));
			setDeltaMovement(getDeltaMovement().scale(0.85));
			return;
		}
		SuitPart part = SuitParts.single(getItem());
		Vec3 goal = part != null ? part.place(target) : target.position().add(0, target.getBbHeight() * switch (slot()) {
			case HEAD -> 0.9;
			case CHEST -> 0.65;
			case LEGS -> 0.35;
			default -> 0.1;
		}, 0);
		Vec3 velocity = TrajectorySolver.homing(position(), goal, SPEED);
		setDeltaMovement(velocity);
		setPos(position().add(velocity));
		if (TrajectorySolver.reached(position(), goal, 0.6) || tickCount > MAX_TICKS) arrive(level, target);
	}

	private void arrive(ServerLevel level, Player target) {
		ItemStack stack = getItem();
		if (equip) {
			ItemStack before = target.getItemBySlot(slot());
			SuitPiece piece = stack.getItem() instanceof MarkSuitPieceItem item ? item.piece() : SuitPiece.CHEST;
			ItemStack joined = SuitParts.join(before, stack);
			target.setItemSlot(slot(), joined.isEmpty() ? stack : joined);
			boolean over = stack.is(Phase1Items.piece(Phase2Suits.HULKBUSTER, piece)) && !before.is(stack.getItem());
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
		discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		entityData.set(STACK, input.read("item", ItemStack.CODEC).orElse(ItemStack.EMPTY));
		owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
		equip = input.getIntOr("equip", 0) == 1;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		if (!getItem().isEmpty()) output.store("item", ItemStack.CODEC, getItem());
		output.storeNullable("owner", UUIDUtil.CODEC, owner);
		output.putInt("equip", equip ? 1 : 0);
	}
}
