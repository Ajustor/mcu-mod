package com.mcumod.phases.phase3.svartalfheim;

import com.mcumod.McuMod;
import com.mcumod.core.McuSounds;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.story.Stories;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A ball of dark matter. One that Malekith throws opens after a second and pulls everybody towards its middle, then closes: whoever walks away gets out of it. One
 * that he goes through only shows where he leaves and where he comes out. Never saved.
 */
public class DarkSphere extends Entity {

	private static final EntityDataAccessor<Boolean> PULLS = SynchedEntityData.defineId(DarkSphere.class, EntityDataSerializers.BOOLEAN);
	/** What its middle does, a blow like any other of his but for one thing: it pushes nobody. Whoever walked out on his side was thrown back into it each time. */
	private static final ResourceKey<DamageType> CORE = ResourceKey.create(Registries.DAMAGE_TYPE, McuMod.id("dark_matter"));
	/** Ticks one that he goes through stays, once he has. */
	private static final int CLOSES = 9;
	private UUID owner;

	public DarkSphere(EntityType<? extends DarkSphere> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** @param at its middle */
	static void pull(ServerLevel level, LivingEntity by, Vec3 at) {
		DarkSphere one = put(level, at, true);
		one.owner = by.getUUID();
	}

	/** @param at where his feet are, or will be */
	static void pass(ServerLevel level, Vec3 at) {
		put(level, at.add(0, 1.1, 0), false);
	}

	private static DarkSphere put(ServerLevel level, Vec3 at, boolean pulls) {
		DarkSphere one = new DarkSphere(SvartalfEntities.DARK_SPHERE, level);
		one.entityData.set(PULLS, pulls);
		one.snapTo(at.x, at.y, at.z, 0, 0);
		level.addFreshEntity(one);
		return one;
	}

	public boolean pulls() {
		return entityData.get(PULLS);
	}

	/** Ticks since it opened, less than nothing while it is only announced. */
	public float open(float age) {
		return age - (pulls() ? MalekithRules.SINGULARITY_SIGN : MalekithRules.BLINK_SIGN);
	}

	private int lasts() {
		return pulls() ? MalekithRules.SINGULARITY_LASTS : CLOSES;
	}

	/** How wide it is, from 0 to 1: a seed while it is announced, all of it at once, and nothing again at the end. */
	public float width(float age) {
		float open = open(age), left = lasts() - open;
		if (!pulls()) return open < 0 ? Math.clamp(age / MalekithRules.BLINK_SIGN, 0f, 1f) : Math.clamp(left / CLOSES, 0f, 1f);
		if (open < 0) return 0.18f * Math.clamp(age / 8f, 0f, 1f);
		return Math.min(Math.min(1f, 0.18f + open / 5f), Math.clamp(left / 6f, 0f, 1f));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(PULLS, false);
	}

	@Override
	public void tick() {
		super.tick();
		int open = (int) open(tickCount);
		if (level().isClientSide()) {
			draw(open);
			// Players own their movement: each game pulls its own.
			if (pulls() && open >= 0) for (Player one : level().players()) if (one.isLocalPlayer() && Stories.takesPart(one) && !one.isCreative()) pull(one);
			return;
		}
		if (!(level() instanceof ServerLevel level)) return;
		if (tickCount == 1) level.playSound(null, getX(), getY(), getZ(), McuSounds.DARK_MATTER, SoundSource.HOSTILE, pulls() ? 1.6f : 0.9f, pulls() ? 1f : 1.35f);
		if (open > lasts()) {
			discard();
			return;
		}
		if (!pulls() || open < 0 || !(level.getEntity(owner) instanceof LivingEntity by)) return;
		boolean ends = open == lasts();
		double reach = ends ? MalekithRules.COLLAPSES : MalekithRules.CORE_WIDE;
		for (LivingEntity e : Combat.around(by, new AABB(position(), position()).inflate(MalekithRules.PULLS))) {
			double away = middle(e).distanceTo(position());
			if (!(e instanceof Player)) pull(e);
			if (away > reach + 0.3 || !ends && open % MalekithRules.CORE_EVERY != 5) continue;
			if (e.hurtServer(level, ends ? damageSources().mobAttack(by) : damageSources().source(CORE, by), ends ? MalekithRules.COLLAPSE : MalekithRules.CORE) && ends) Combat.knock(e, e.position().subtract(position()), 0.5, 0.3);
		}
	}

	private static Vec3 middle(Entity one) {
		return one.getBoundingBox().getCenter();
	}

	private void pull(LivingEntity one) {
		Vec3 way = position().subtract(middle(one)).multiply(1, one.onGround() ? 0 : 1, 1);
		double by = MalekithRules.pull(way.length(), one.onGround());
		if (by > 0) one.setDeltaMovement(one.getDeltaMovement().add(way.normalize().scale(by)));
	}

	/** What falls into it. */
	private void draw(int open) {
		if (!pulls() || open > lasts() - 4) return;
		for (int i = 0; i < (open < 0 ? 2 : 5); i++) {
			double angle = getRandom().nextDouble() * Math.PI * 2, far = MalekithRules.PULLS * (open < 0 ? 1 : 0.35 + 0.65 * getRandom().nextDouble());
			level().addParticle(new DustParticleOptions(getRandom().nextInt(4) == 0 ? 0xB59BE0 : Malekith.DARK, open < 0 ? 1f : 1.5f), getX() + Math.cos(angle) * far, getY() - 1 + (open < 0 ? 0.05 : getRandom().nextDouble() * 1.6), getZ() + Math.sin(angle) * far, 0, 0, 0);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 96 * 96;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
