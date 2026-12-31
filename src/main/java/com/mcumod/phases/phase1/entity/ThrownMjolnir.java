package com.mcumod.phases.phase1.entity;

import com.mcumod.core.McuSounds;
import com.mcumod.core.entity.ReturningWeapon;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.combo.ChargedWeb;
import com.mcumod.phases.combo.Gong;
import com.mcumod.phases.phase1.ability.SpinMotion;
import com.mcumod.phases.phase1.ability.SpunThrow;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.ability.ThorTactics;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Mjolnir or Stormbreaker in flight. Each target struck is also hit by a small arc of lightning (more with Chain Lightning).
 * Spun first ({@link SpunThrow}), Mjolnir leaves stronger, faster and further.
 */
public class ThrownMjolnir extends ReturningWeapon {

	/** Ticks it was spun before it left. Known by all: it draws its trail. */
	private static final EntityDataAccessor<Float> SPUN = SynchedEntityData.defineId(ThrownMjolnir.class, EntityDataSerializers.FLOAT);

	public ThrownMjolnir(EntityType<? extends ThrownMjolnir> type, Level level) {
		super(type, level);
	}

	public ThrownMjolnir(ServerLevel level, LivingEntity owner, ItemStack hammer) {
		super(Phase1Entities.THROWN_MJOLNIR, level, owner, hammer);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(SPUN, 0f);
	}

	/** @param ticks spent spinning it, on the server's own count. Louder than a plain throw. */
	public void charge(float ticks) {
		entityData.set(SPUN, ticks);
		float share = spun();
		if (share > 0.1f) level().playSound(null, getX(), getY(), getZ(), McuSounds.HAMMER_HURL, SoundSource.PLAYERS, 0.4f + 0.8f * share, 1.15f - 0.15f * share);
	}

	/** Share of the full charge it left with. */
	public float spun() {
		return Math.clamp(entityData.get(SPUN) / SpinMotion.FULL_AFTER, 0f, 1f);
	}

	private SpunThrow strength() {
		return SpunThrow.after(entityData.get(SPUN));
	}

	/** Never into a chunk that does not live: it would stay there, stuck in the air. */
	@Override
	public void tick() {
		if (level() instanceof ServerLevel server && !isReturning()
				&& !server.isPositionEntityTicking(BlockPos.containing(position().add(getDeltaMovement())))) comeBack();
		super.tick();
	}

	@Override
	protected Item getDefaultItem() {
		return Phase1Items.MJOLNIR;
	}

	private ThorWeaponItem.Might might() {
		return ((ThorWeaponItem) (getItem().getItem() instanceof ThorWeaponItem w ? w : Phase1Items.MJOLNIR)).might();
	}

	@Override
	protected boolean glances() {
		return false;
	}

	@Override
	protected float against(Entity target, float damage) {
		return target instanceof Player ? damage * might().players() * strength().players() : damage * strength().damage();
	}

	@Override
	protected Component getTypeName() {
		return getItem().getItemName();
	}

	@Override
	protected int maxOutboundTicks() {
		return strength().ticks();
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		if (Gong.rings(this, hit.getEntity())) {
			comeBack();
			return;
		}
		if (!level().isClientSide()) ChargedWeb.struck(this, hit.getEntity().position());
		super.onHitEntity(hit);
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		if (!level().isClientSide()) ChargedWeb.struck(this, hit.getLocation());
		super.onHitBlock(hit);
	}

	@Override
	protected void onStrike(ServerLevel level, LivingEntity target) {
		if (getOwner() instanceof ServerPlayer owner) ThorAbilities.chain(owner, level, might(), target, might().arc(), e -> false);
	}

	@Override
	protected boolean cutsOnReturn() {
		return getOwner() instanceof ServerPlayer owner && HeroPowers.rank(owner, ThorTactics.CUTTING) > 0;
	}

	@Override
	protected SoundEvent catchSound() {
		return McuSounds.HAMMER_CATCH;
	}

	@Override
	protected void impactSound(boolean onEntity) {
		playSound(SoundEvents.MACE_SMASH_GROUND, 1.0f, onEntity ? 0.9f : 1.2f);
	}
}
