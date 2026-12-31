package com.mcumod.phases.falcon;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.story.entity.EnergyBolt;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The drone out of the pack of the Falcon: circles where it was sent, shows enemies to everybody, shoots a little, and comes back. A few blows bring it down; never saved. */
public class Redwing extends Entity {

	private static final int LIFE = 300, LONGER = 80, EVERY = 18, LOOKS = 10, HEALS = 40;
	private static final double SPEED = 0.95, SIGHT = 14, FURTHER = 3, CIRCLE = 3.2, HEALED = 10;
	private static final float BLOW = 2.5f;
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(Redwing.class, EntityDataSerializers.INT);

	private Vec3 post = Vec3.ZERO;
	private boolean home;
	private int wing;
	private float health = 8;

	public Redwing(EntityType<? extends Redwing> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	/** @param wing 0 for the first, 1 for the second: they do not circle side by side */
	static Redwing send(ServerLevel level, Player owner, Vec3 post, int wing) {
		Redwing one = new Redwing(RedwingPowers.TYPE, level);
		one.entityData.set(OWNER, owner.getId());
		one.post = post;
		one.wing = wing;
		Vec3 back = owner.position().add(0, 1.3, 0).subtract(Vec3.directionFromRotation(0, owner.yBodyRot).scale(0.5));
		one.snapTo(back.x, back.y, back.z, owner.getYRot(), 0f);
		one.setDeltaMovement(owner.getKnownMovement().add(0, 0.5, 0));
		level.addFreshEntity(one);
		return one;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(OWNER, 0);
	}

	/** Null once they are gone, or in another world. */
	public Player owner() {
		return level().getEntity(entityData.get(OWNER)) instanceof Player player ? player : null;
	}

	void recall() {
		home = true;
	}

	boolean isHome() {
		return home;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		Player owner = owner();
		if (owner == null || !Falcon.isReady(owner) || owner.distanceTo(this) > 128) {
			leave(level);
			return;
		}
		int eyes = HeroPowers.rank(owner, Falcon.EYES);
		if (tickCount > LIFE + LONGER * eyes) home = true;
		Vec3 goal = home ? owner.position().add(0, 1.2, 0) : post.add(Math.cos(tickCount * 0.09 + wing * Math.PI) * CIRCLE, Math.sin(tickCount * 0.05) * 0.4 + wing * 0.8, Math.sin(tickCount * 0.09 + wing * Math.PI) * CIRCLE);
		Vec3 way = goal.subtract(position());
		if (home && (way.length() < 1.2 || tickCount > LIFE + LONGER * eyes + 200)) {
			leave(level);
			return;
		}
		noPhysics = home; // the shortest way
		double top = home ? SPEED + owner.getKnownMovement().length() : SPEED;
		Vec3 pace = way.length() > top ? way.normalize().scale(top) : way.scale(0.4);
		setDeltaMovement(getDeltaMovement().lerp(pace, 0.3));
		move(MoverType.SELF, getDeltaMovement());
		Vec3 going = getDeltaMovement();
		if (going.horizontalDistanceSqr() > 1.0E-4) setYRot((float) Math.toDegrees(Math.atan2(-going.x, going.z)));
		if (!home) works(level, owner, SIGHT + FURTHER * eyes);
	}

	private void works(ServerLevel level, Player owner, double sight) {
		if (tickCount % LOOKS == 0) for (LivingEntity one : foes(owner, sight)) one.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false), owner);
		if (tickCount % HEALS == 0 && HeroPowers.rank(owner, Falcon.PILOT) > 0) heal(level, owner);
		if (tickCount % EVERY != wing * EVERY / 2) return;
		LivingEntity target = foes(owner, sight).stream().filter(this::sees).min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
		if (target == null) return;
		Vec3 at = target.getBoundingBox().getCenter(), from = position().add(at.subtract(position()).normalize().scale(0.5));
		EnergyBolt.fire(level, owner, from, at, 2.4, HeroPowers.damage(owner, Falcon.PATH, BLOW), 0, EnergyBolt.SHIELD).volley(0.5f);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, getSoundSource(), 0.5f, 2f);
	}

	private List<LivingEntity> foes(Player owner, double sight) {
		return Combat.inRadius(owner, position(), sight).stream().filter(one -> one instanceof Enemy || one instanceof Player other && com.mcumod.phases.side.Sides.areFoes(owner, other)).toList();
	}

	private void heal(ServerLevel level, Player owner) {
		for (Player one : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(HEALED), one -> one.isAlive() && (one == owner || Combat.isFriend(owner, one)) && one.getHealth() < one.getMaxHealth())) {
			one.heal(1.5f);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, one.getX(), one.getY() + 1.2, one.getZ(), 5, 0.3, 0.4, 0.3, 0);
		}
	}

	private boolean sees(LivingEntity target) {
		return level().clip(new ClipContext(position(), target.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
	}

	private void leave(ServerLevel level) {
		level.sendParticles(ParticleTypes.POOF, getX(), getY(), getZ(), 3, 0.1, 0.1, 0.1, 0.01);
		discard();
	}

	@Override
	public boolean isPickable() {
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (isRemoved() || source.getEntity() instanceof Player by && (by == owner() || owner() != null && Combat.isFriend(owner(), by))) return false;
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 10, 0.15, 0.1, 0.15, 0.3);
		if ((health -= amount) > 0) return true;
		playSound(SoundEvents.ITEM_BREAK.value(), 0.8f, 1.4f);
		discard();
		return true;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
