package com.mcumod.phases.thanos.entity;

import com.mcumod.core.combat.Combat;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** The double blade of Thanos in the air: out to where it was aimed, high or low, then back to his hand. It strikes once each way. */
public class HurledBlade extends Entity {

	private static final double SPEED = 1.05;
	private static final int LASTS = 100;
	private final Set<UUID> struck = new HashSet<>();
	private Thanos owner;
	private Vec3 to = Vec3.ZERO;
	private boolean back;

	public HurledBlade(EntityType<? extends HurledBlade> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	static void hurl(ServerLevel level, Thanos by, Vec3 from, Vec3 to) {
		HurledBlade one = new HurledBlade(ThanosEntities.HURLED_BLADE, level);
		one.owner = by;
		one.to = to;
		one.snapTo(from.x, from.y, from.z, by.getYRot(), 0);
		level.addFreshEntity(one);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (owner == null || !owner.isAlive() || owner.isRemoved() || tickCount > LASTS) {
			if (owner != null) owner.caught();
			discard();
			return;
		}
		Vec3 aim = back ? owner.grip() : to, way = aim.subtract(position());
		if (way.length() <= SPEED) {
			if (back) {
				owner.caught();
				discard();
				return;
			}
			back = true;
			struck.clear();
			return;
		}
		Vec3 step = way.normalize().scale(SPEED);
		setPos(position().add(step));
		if (tickCount % 5 == 0) level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 0.8f, 0.6f);
		for (LivingEntity e : Combat.around(owner, getBoundingBox().inflate(0.3, 0.35, 0.3))) {
			if (struck.add(e.getUUID()) && e.hurtServer(level, damageSources().mobAttack(owner), ThanosRules.HURLED)) Combat.knock(e, step, 0.5, 0.25);
		}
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
