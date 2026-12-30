package com.mcumod.phases.phase3.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.combo.TeamCombos;
import com.mcumod.phases.phase3.ability.AntAbilities;
import com.mcumod.phases.phase3.ability.AntTactics;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A pebble that a red disc makes a boulder, above somebody's head. It shrinks back once down: no block comes of it, none is hit. */
public class GrownPebble extends Entity {

	/** Tossed, grown, fallen, and small again: the tick each ends at. */
	private static final int TOSSED = 10, GROWN = 17, DOWN = 24, GONE = 34;
	private static final double HIGH = 8, LOWEST = 2.5;
	private static final float PEBBLE = 0.09f, DAMAGE = 16f, PLAYERS = 0.5f;
	public static final double WIDE = 2.8;

	private ServerPlayer thrower;
	private LivingEntity target;
	private Vec3 from = Vec3.ZERO, mark = Vec3.ZERO;
	/** Where the thrower stood: a dome stops it, and whatever it does, from there. */
	private Vec3 thrown = Vec3.ZERO;
	private double high = HIGH;

	public GrownPebble(EntityType<? extends GrownPebble> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** On whoever is aimed at, else where one looks. False if there is no ground there, or a dome in between. */
	public static boolean toss(ServerLevel level, ServerPlayer by) {
		Vec3 end = Combat.lookEnd(by, AntTactics.THROW);
		LivingEntity target = Combat.alongBeam(by, end, 0.7).stream().findFirst().orElse(null);
		Vec3 mark = target == null ? ground(level, by, end.subtract(by.getLookAngle().scale(0.3))) : target.position();
		if (mark == null || EnergyDomes.shelters(level, by.getEyePosition(), mark.add(0, 0.5, 0))) return false;
		GrownPebble one = new GrownPebble(Phase3Entities.GROWN_PEBBLE, level);
		one.thrower = by;
		one.target = target;
		one.thrown = by.getEyePosition();
		one.from = by.getEyePosition().add(by.getLookAngle().scale(0.6 * by.getScale())).add(0, -0.25 * by.getScale(), 0);
		one.aim(level, mark);
		one.snapTo(one.from.x, one.from.y, one.from.z, 0f, 0f);
		return level.addFreshEntity(one);
	}

	private static Vec3 ground(ServerLevel level, Entity by, Vec3 above) {
		HitResult hit = level.clip(new ClipContext(above, above.add(0, -12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, by));
		return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
	}

	/** As high as the ceiling lets it. */
	private void aim(ServerLevel level, Vec3 at) {
		mark = at;
		Vec3 low = at.add(0, 0.5, 0);
		HitResult roof = level.clip(new ClipContext(low, at.add(0, HIGH + 1.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		high = Math.max(LOWEST, Math.min(HIGH, roof.getLocation().y - at.y - 1.5));
	}

	/** Its size at that age, as a share of the boulder. */
	public static float grown(float age) {
		if (age < TOSSED) return PEBBLE;
		if (age < DOWN) return Mth.lerp(Mth.clamp((age - TOSSED) / (GROWN - TOSSED), 0f, 1f), PEBBLE, 1f);
		return Mth.clamp(1 - (age - DOWN) / (GONE - DOWN), 0f, 1f);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (thrower == null || thrower.isRemoved() || !thrower.isAlive() || thrower.level() != level || tickCount >= GONE) {
			discard();
			return;
		}
		// It follows them until it falls: then there is still time to leave.
		if (tickCount < GROWN && target != null && target.isAlive() && target.level() == level && target.position().distanceTo(mark) < 6 && !AntTactics.isSheltered(target, thrown)) aim(level, target.position());
		Vec3 top = mark.add(0, high, 0);
		if (tickCount <= TOSSED) {
			double t = tickCount / (double) TOSSED;
			Vec3 at = from.lerp(top, t);
			setPos(at.x, at.y + Math.sin(Math.PI * t) * 1.2, at.z);
			level.sendParticles(new DustParticleOptions(0xFF3B2E, 0.6f), getX(), getY(), getZ(), 1, 0, 0, 0, 0);
		} else if (tickCount <= GROWN) {
			setPos(top.x, top.y, top.z);
			if (tickCount == TOSSED + 1) {
				level.sendParticles(new DustParticleOptions(0xFF3B2E, 1.6f), top.x, top.y, top.z, 50, 0.8, 0.8, 0.8, 0.1);
				level.playSound(null, top.x, top.y, top.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2f, 1.6f);
			}
		} else if (tickCount <= DOWN) {
			double t = (tickCount - GROWN) / (double) (DOWN - GROWN);
			setPos(mark.x, mark.y + high * (1 - t * t), mark.z);
			if (tickCount == DOWN) TeamCombos.later(thrower, AntTactics.PROJECTION, () -> lands(level));
		} else {
			level.sendParticles(new DustParticleOptions(0x3FA9FF, 1f), getX(), getY() + 0.5, getZ(), 3, 0.7, 0.4, 0.7, 0);
		}
	}

	private void lands(ServerLevel level) {
		float damage = HeroPowers.damage(thrower, AntAbilities.PATH, DAMAGE);
		for (LivingEntity e : Combat.inRadius(thrower, mark, WIDE)) {
			if (AntTactics.isSheltered(e, thrown)) continue;
			Combat.burn(e, level, damageSources().thrown(this, thrower), e instanceof Player ? damage * PLAYERS : damage);
			Combat.knock(e, e.position().subtract(mark), 0.7, 0.3);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, mark.x, mark.y + 0.5, mark.z, 2, 0.6, 0.2, 0.6, 0);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, mark.x, mark.y + 0.2, mark.z, 10, 1.2, 0.1, 1.2, 0.01);
		level.playSound(null, mark.x, mark.y, mark.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 1.8f, 0.5f);
		level.playSound(null, mark.x, mark.y, mark.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.1f, 0.7f);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
