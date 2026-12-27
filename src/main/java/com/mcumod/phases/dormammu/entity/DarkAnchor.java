package com.mcumod.phases.dormammu.entity;

import com.mcumod.phases.dormammu.BreachRules;
import com.mcumod.phases.dormammu.Breaches;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** What holds a breach open: a splinter of the dark, driven into the ground. Out of reach while somebody guards it; then anything breaks it, bare hands too. */
public class DarkAnchor extends Entity {

	private static final EntityDataAccessor<Boolean> GUARDED = SynchedEntityData.defineId(DarkAnchor.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Float> LEFT = SynchedEntityData.defineId(DarkAnchor.class, EntityDataSerializers.FLOAT);
	private static final float LEAST = 3, MOST = 8;
	/** Tick of the last blow, for the picture. */
	private int struck = -100;

	public DarkAnchor(EntityType<? extends DarkAnchor> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(GUARDED, true);
		builder.define(LEFT, 1f);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
		super.onSyncedDataUpdated(data);
		if (LEFT.equals(data)) struck = tickCount;
	}

	public boolean isGuarded() {
		return entityData.get(GUARDED);
	}

	/** What is left of it, from 0 to 1. */
	public float left() {
		return entityData.get(LEFT);
	}

	public int sinceStruck() {
		return tickCount - struck;
	}

	/** Told by the breach. */
	public void show(boolean guarded, int left) {
		entityData.set(GUARDED, guarded);
		entityData.set(LEFT, left / (float) BreachRules.ANCHOR);
	}

	@Override
	public void tick() {
		super.tick();
		// Only a breach has them.
		if (level() instanceof ServerLevel level && tickCount % 20 == 5 && !Breaches.owns(level, this)) discard();
	}

	@Override
	public boolean isPickable() {
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (!(source.getEntity() instanceof ServerPlayer player)) return false;
		return struck(level, player, Math.clamp(amount, LEAST, MOST));
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
		if (!(level() instanceof ServerLevel level) || !(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		struck(level, server, LEAST);
		return InteractionResult.SUCCESS_SERVER;
	}

	private boolean struck(ServerLevel level, ServerPlayer player, float amount) {
		if (isGuarded()) {
			player.sendOverlayMessage(Component.translatable("message.mcu.anchor_guarded"));
			level.playSound(null, blockPosition(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.HOSTILE, 0.8f, 0.6f);
			return false;
		}
		level.playSound(null, blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.4f, 0.6f);
		Breaches.strike(level, this, Math.round(amount));
		return true;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
