package com.mcumod.phases.dormammu.entity;

import com.mcumod.core.combat.Combat;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Blades of space along a line: a crack runs on the ground first, then they come out of it one after the other, and vanish. */
public class BladeRow extends Entity {

	private static final EntityDataAccessor<Integer> SIGN = SynchedEntityData.defineId(BladeRow.class, EntityDataSerializers.INT);
	private final Set<UUID> struck = new HashSet<>();
	private LivingEntity owner;

	public BladeRow(EntityType<? extends BladeRow> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** @param yaw which way it runs */
	static void draw(ServerLevel level, LivingEntity owner, Vec3 from, float yaw, int sign) {
		BladeRow one = new BladeRow(DormammuEntities.BLADES, level);
		one.owner = owner;
		one.entityData.set(SIGN, sign);
		one.snapTo(from.x, from.y, from.z, yaw, 0);
		level.addFreshEntity(one);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(SIGN, KaeciliusRules.BLADES_SIGN);
	}

	public int sign() {
		return entityData.get(SIGN);
	}

	/** Along the ground, from where it starts. */
	public Vec3 way() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		int since = tickCount - sign();
		if (since > KaeciliusRules.ROW_LASTS || owner == null || !owner.isAlive()) {
			discard();
			return;
		}
		for (int i = 0; i < KaeciliusRules.BLADES; i++) {
			if (KaeciliusRules.risesAt(i) != since) continue;
			Vec3 at = position().add(way().scale(KaeciliusRules.bladeAway(i)));
			double ground = Footing.at(level, at.x, getY(), at.z);
			if (Double.isNaN(ground)) continue;
			if (i % 3 == 0) level.playSound(null, at.x, ground, at.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 0.8f, 1.5f);
			AABB box = new AABB(at.x - 0.85, ground - 0.3, at.z - 0.85, at.x + 0.85, ground + KaeciliusRules.BLADE_HIGH, at.z + 0.85);
			for (LivingEntity e : Combat.around(owner, box)) {
				if (struck.add(e.getUUID()) && e.hurtServer(level, damageSources().mobAttack(owner), KaeciliusRules.BLADE)) Combat.knock(e, way(), 0.3, 0.35);
			}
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
