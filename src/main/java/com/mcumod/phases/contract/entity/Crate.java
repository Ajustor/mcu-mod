package com.mcumod.phases.contract.entity;

import com.mcumod.McuMod;
import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.side.Side;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** A strapped case with something in it. Never in anybody's pockets: it lies there, or is on somebody's back. Who may take it is for the contract to say. */
public class Crate extends Entity {

	/** On a player who has one on the back: whose it is, for all to see. Gone with them. */
	private static final AttachmentType<Integer> ON_BACK = AttachmentRegistry.create(McuMod.id("contract_crate"), b -> b.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(Crate.class, EntityDataSerializers.INT);
	/** The entity number of whoever has it, or -1. Not saved: whoever had it is not there any more. */
	private static final EntityDataAccessor<Integer> CARRIER = SynchedEntityData.defineId(Crate.class, EntityDataSerializers.INT);

	/** Whether those who have it are the ones it was brought to. */
	private boolean given;

	/** As the game starts: a client says what it can be told as it connects, long before there is a first crate. */
	public static void bootstrap() {
	}

	public Crate(EntityType<? extends Crate> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(OWNER, Side.FREE.ordinal());
		builder.define(CARRIER, -1);
	}

	/** Whose mark it bears. */
	public Side owner() {
		return Side.values()[Math.clamp(entityData.get(OWNER), 0, Side.values().length - 1)];
	}

	public void owner(Side side) {
		entityData.set(OWNER, side.ordinal());
	}

	/** Of the one on that player's back, or null. On both sides. */
	public static Side onBack(Player player) {
		Integer side = player.getAttached(ON_BACK);
		return side == null ? null : Side.values()[Math.clamp(side, 0, Side.values().length - 1)];
	}

	/** Off the back of whoever had one, wherever they are by now: the crate itself only knows those of its own world. */
	public static void takeOff(ServerPlayer player) {
		player.removeAttached(ON_BACK);
	}

	/** Whoever has it, or null. On both sides. */
	public Entity carrier() {
		return entityData.get(CARRIER) < 0 ? null : level().getEntity(entityData.get(CARRIER));
	}

	public boolean isCarried() {
		return entityData.get(CARRIER) >= 0;
	}

	/** On the back of somebody. The one who had it before lets go. */
	public void follow(Entity one) {
		release();
		given = !(one instanceof Player);
		entityData.set(CARRIER, one.getId());
		if (one instanceof ServerPlayer player) player.setAttached(ON_BACK, owner().ordinal());
		setDeltaMovement(Vec3.ZERO);
		snapTo(one.position());
	}

	/** On the ground, where it is. */
	public void release() {
		if (carrier() instanceof ServerPlayer player) player.removeAttached(ON_BACK);
		entityData.set(CARRIER, -1);
	}

	/** Gone with one of those it was brought to: not left behind. */
	public boolean isTakenAway() {
		return isCarried() && carrier() != null && !(carrier() instanceof Player);
	}

	@Override
	public void tick() {
		super.tick();
		if (isCarried()) {
			Entity carrier = carrier();
			if (level().isClientSide()) return;
			if (carrier instanceof Player) return; // the contract moves it, and says when it falls
			if (carrier != null) {
				snapTo(carrier.position());
				if (!carrier.isAlive()) release();
			} else if (given) discard(); // they are away with it
			return; // or whoever had it left the game a moment ago, and the contract has yet to say so
		}
		applyGravity();
		move(MoverType.SELF, getDeltaMovement());
		setDeltaMovement(onGround() ? Vec3.ZERO : getDeltaMovement().scale(isInWater() ? 0.8 : 0.98));
	}

	@Override
	protected double getDefaultGravity() {
		return 0.04;
	}

	@Override
	public boolean isPickable() {
		return !isCarried() && !isRemoved();
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
		if (hand != InteractionHand.MAIN_HAND || isCarried() || player.isSecondaryUseActive()) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer one)) return InteractionResult.SUCCESS;
		return Contracts.use(one, this) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	/** It has to be there for whoever comes back: see the contract, which puts it back where it was. */
	@Override
	protected void onBelowWorld() {
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	/** Somebody takes it elsewhere, or it stays in this world. */
	@Override
	public boolean canUsePortal(boolean passenger) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		owner(Side.of(input.getStringOr("owner", "")));
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.putString("owner", owner().id());
	}
}
