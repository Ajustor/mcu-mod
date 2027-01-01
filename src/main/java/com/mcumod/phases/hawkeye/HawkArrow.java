package com.mcumod.phases.hawkeye;

import net.minecraft.network.chat.Component;
import com.mcumod.phases.ultron.entity.UltronDrone;
import com.mcumod.phases.phase2.synth.Synthezoid;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.synth.Infinite;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.story.Stories;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** An arrow that looks for the one it was let go for, and for nobody else; walls stop it. What it does there depends on its head. It breaks no block. */
public class HawkArrow extends AbstractArrow {

	/** What the missions call an arrow that hit an enemy. */
	public static final String ID = "mcu:hawk_arrow";
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(HawkArrow.class, EntityDataSerializers.INT);
	/** The number of whom it looks for, or -1: everybody's game turns it the same way, and sees it go smoothly. */
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(HawkArrow.class, EntityDataSerializers.INT);
	private static final int STUCK = 60, LOST = 120, SHOCKED = 40, NETTED = 70, ARCS = 2;
	private static final double BLAST = 3.2, ARC = 3.5;
	private static final float PLAYERS = 0.5f;

	private float damage;

	public HawkArrow(EntityType<? extends HawkArrow> type, Level level) {
		super(type, level);
	}

	/** @param target whom it looks for, null for straight ahead */
	public HawkArrow(ServerLevel level, LivingEntity owner, ArrowKind kind, Entity target, float damage) {
		super(HawkeyeModule.ARROW, owner, level, new ItemStack(Items.ARROW), null);
		entityData.set(KIND, kind.ordinal());
		entityData.set(TARGET, target == null ? -1 : target.getId());
		this.damage = damage;
		pickup = Pickup.DISALLOWED;
	}

	public ArrowKind kind() {
		return ArrowKind.at(entityData.get(KIND));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(KIND, 0);
		builder.define(TARGET, -1);
	}

	@Override
	protected ItemStack getDefaultPickupItem() {
		return new ItemStack(Items.ARROW);
	}

	@Override
	protected double getDefaultGravity() {
		return 0.015;
	}

	@Override
	public void tick() {
		if (!level().isClientSide() && (isInGround() ? inGroundTime > STUCK : tickCount > LOST)) {
			discard();
			return;
		}
		if (!isInGround() && kind() != ArrowKind.PARASITE && tickCount > HomingRules.STRAIGHT && tickCount < HomingRules.GIVES_UP && level().getEntity(entityData.get(TARGET)) instanceof Entity goal) {
			if (goal.isAlive()) setDeltaMovement(HomingRules.steer(getDeltaMovement(), goal.getBoundingBox().getCenter().subtract(position()), goal instanceof Player ? HomingRules.TURN_PLAYER : HomingRules.TURN));
			else if (!level().isClientSide()) entityData.set(TARGET, -1); // straight on from here
		}
		super.tick();
	}

	/** Never a friend, even one who walks into it. */
	@Override
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && (entity instanceof Clay || Combat.canHit(getOwner(), entity));
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		if (!(level() instanceof ServerLevel level) || isRemoved()) return;
		if (hit.getEntity() instanceof LivingEntity one) {
			if (one instanceof Enemy && getOwner() instanceof ServerPlayer archer) Stories.used(archer, ID);
			strike(level, one, damage);
			playSound(SoundEvents.ARROW_HIT, 1f, 1.3f);
			land(level, hit.getLocation(), one);
			if (kind() == ArrowKind.PARASITE) parasite(level, one, hit.getLocation());
		} else {
			hit.getEntity().hurtServer(level, damageSources().arrow(this, getOwner()), damage);
		}
		discard();
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		super.onHitBlock(hit);
		if (!(level() instanceof ServerLevel level) || isRemoved() || kind() == ArrowKind.PLAIN) return;
		land(level, hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getUnitVec3i()).scale(0.2)), null);
		discard();
	}

	private void strike(ServerLevel level, LivingEntity one, float amount) {
		Combat.burn(one, level, damageSources().arrow(this, getOwner()), one instanceof Player ? amount * PLAYERS : amount);
	}

	private static int held(LivingEntity one, int ticks) {
		return one instanceof Player || Combat.isMassive(one) ? ticks / 2 : ticks;
	}

	/** What its head does there. @param struck whoever it went into, or null */
	private void land(ServerLevel level, Vec3 at, LivingEntity struck) {
		if (!(getOwner() instanceof LivingEntity owner)) return;
		switch (kind()) {
			case PLAIN, PARASITE -> { }
			case EXPLOSIVE -> {
				for (LivingEntity one : Combat.inRadius(owner, at, BLAST)) {
					if (one != struck) strike(level, one, damage * (float) (1 - 0.5 * Math.min(1, one.getBoundingBox().getCenter().distanceTo(at) / BLAST)));
					Combat.knock(one, one.position().subtract(at), 0.6, 0.35);
				}
				level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.4, 0.3, 0.4, 0);
				level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 30, 0.5, 0.4, 0.5, 0.08);
				playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.1f, 1.3f);
			}
			case SHOCK -> {
				if (struck != null) {
					stun(level, struck);
					Combat.inRadius(owner, struck.getBoundingBox().getCenter(), ARC).stream().filter(one -> one != struck).limit(ARCS).forEach(one -> {
						strike(level, one, damage * 0.6f);
						stun(level, one);
					});
				}
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 30, 0.3, 0.3, 0.3, 0.35);
				playSound(SoundEvents.TRIDENT_THUNDER.value(), 0.35f, 2f);
			}
			case NET -> {
				if (struck != null) {
					int ticks = held(struck, NETTED);
					struck.setDeltaMovement(Vec3.ZERO);
					struck.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 9, false, false, true), owner);
					struck.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 3, false, false, true), owner);
					struck.setAttached(McuAttachments.WEBBED, Math.max(struck.getAttachedOrElse(McuAttachments.WEBBED, 0L), level.getGameTime() + ticks));
				}
				level.sendParticles(ParticleTypes.ITEM_COBWEB, at.x, at.y, at.z, 24, 0.4, 0.4, 0.4, 0.05);
				playSound(SoundEvents.COBWEB_PLACE, 1f, 0.7f);
			}
			case GRAPPLE -> {
				playSound(SoundEvents.CHAIN_PLACE, 1f, 1.2f);
				if (struck == null) {
					if (owner instanceof ServerPlayer player && player.level() == level && player.isAlive()) AgentAbilities.reel(player, at);
				} else if (!Combat.isMassive(struck)) {
					double away = struck.distanceTo(owner);
					Combat.knock(struck, owner.position().subtract(struck.position()), Math.min(2.2, 0.3 + away * 0.11) * (struck instanceof Player ? PLAYERS : 1), 0.3);
				}
			}
		}
	}

	/** In the eye, the mind in it gets in: the stones of Ultron hear him no more. Any other machine is only stunned. */
	private void parasite(ServerLevel level, LivingEntity one, Vec3 at) {
		boolean machine = SyntheticBody.is(one) || one instanceof Synthezoid || one instanceof UltronDrone;
		if (!machine) return;
		if (!HomingRules.inTheEye(at.y - one.getY(), one.getEyeHeight(), one.getBbHeight())) {
			if (getOwner() instanceof ServerPlayer archer) archer.sendOverlayMessage(Component.translatable("message.mcu.parasite_eye"));
			return;
		}
		stun(level, one);
		if (one instanceof ServerPlayer player && Infinite.cut(player) && getOwner() instanceof ServerPlayer archer) archer.sendSystemMessage(Component.translatable("message.mcu.parasite_cut", player.getDisplayName()));
	}

	private void stun(ServerLevel level, LivingEntity one) {
		int ticks = held(one, SHOCKED);
		one.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 6, false, false));
		one.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 2, false, false));
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, one.getX(), one.getY(0.5), one.getZ(), 12, 0.3, 0.5, 0.3, 0.2);
	}
}
