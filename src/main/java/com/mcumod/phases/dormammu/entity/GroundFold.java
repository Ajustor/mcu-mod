package com.mcumod.phases.dormammu.entity;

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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The ground folds: a wave of it comes along, and whoever stands on it is thrown up. One jumps over it, or steps aside. The blocks stay
 * where they are, only their picture is lifted.
 */
public class GroundFold extends Entity {

	private final Set<UUID> struck = new HashSet<>();
	private LivingEntity owner;

	public GroundFold(EntityType<? extends GroundFold> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	static void lift(ServerLevel level, LivingEntity owner, Vec3 from, float yaw) {
		GroundFold one = new GroundFold(DormammuEntities.FOLD, level);
		one.owner = owner;
		one.snapTo(from.x, from.y, from.z, yaw, 0);
		level.addFreshEntity(one);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	public Vec3 way() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		double far = KaeciliusRules.foldAt(tickCount);
		if (far > KaeciliusRules.FOLD_REACH || owner == null || !owner.isAlive()) {
			discard();
			return;
		}
		if (far <= 0) return;
		Vec3 way = way(), aside = new Vec3(-way.z, 0, way.x), crest = position().add(way.scale(far));
		if (tickCount % 3 == 0) level.playSound(null, crest.x, crest.y, crest.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 1.2f, 0.5f);
		for (LivingEntity e : Combat.around(owner, AABB.ofSize(crest, 7, 8, 7))) {
			Vec3 off = e.position().subtract(position());
			if (Math.abs(off.dot(way) - far) > KaeciliusRules.FOLD_THICK || Math.abs(off.dot(aside)) > KaeciliusRules.FOLD_WIDE) continue;
			double ground = Footing.at(level, e.getX(), e.getY(), e.getZ());
			// Over it is over it.
			if (Double.isNaN(ground) || e.getY() - ground > KaeciliusRules.FOLD_CLEARS || !struck.add(e.getUUID())) continue;
			if (e.hurtServer(level, damageSources().mobAttack(owner), KaeciliusRules.FOLD)) Combat.knock(e, way, 0.5, 0.75);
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
