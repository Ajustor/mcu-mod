package com.mcumod.phases.outriders.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.energy.EnergyDomes;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** The head of Cull Obsidian's hammer at the end of its chain: straight ahead, then back to his hand. It hurts both ways, once each. */
public class ChainHammer extends Entity {

	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(ChainHammer.class, EntityDataSerializers.INT);
	private Vec3 to = Vec3.ZERO;
	private boolean turned;
	private final Set<UUID> struck = new HashSet<>();

	public ChainHammer(EntityType<? extends ChainHammer> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	static ChainHammer hurl(ServerLevel level, CullObsidian by, Vec3 at) {
		ChainHammer one = new ChainHammer(OutriderEntities.HAMMER, level);
		Vec3 from = by.grip(), end = from.add(at.subtract(from).normalize().scale(OutriderNumbers.CHAIN));
		end = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, by)).getLocation();
		one.to = EnergyDomes.clip(level, from, end);
		one.entityData.set(OWNER, by.getId());
		one.snapTo(from.x, from.y, from.z, by.getYRot(), 0);
		level.addFreshEntity(one);
		return one;
	}

	/** Whose chain it hangs on; null when he is not there. */
	public CullObsidian owner() {
		return level().getEntity(entityData.get(OWNER)) instanceof CullObsidian one ? one : null;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(OWNER, 0);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		CullObsidian by = owner();
		double out = OutriderNumbers.chain(tickCount);
		if (by == null || !by.isAlive() || by.action() != CullObsidian.HURL || out < 0) {
			discard();
			return;
		}
		if (tickCount == OutriderNumbers.CHAIN_OUT) {
			level.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 24, 0.4, 0.4, 0.4, 0.3);
			playSound(SoundEvents.ANVIL_LAND, 1.2f, 0.5f);
		}
		if (tickCount > OutriderNumbers.CHAIN_OUT + 3 && !turned) {
			turned = true;
			struck.clear();
			playSound(SoundEvents.CHAIN_BREAK, 1.5f, 0.6f);
		}
		Vec3 hand = by.grip(), at = hand.lerp(to, out);
		setPos(at.x, at.y, at.z);
		for (LivingEntity e : Horde.foes(by, getBoundingBox().inflate(0.35))) {
			if (struck.add(e.getUUID()) && Horde.hurt(level, by, e, OutriderNumbers.HAMMER)) Combat.knock(e, turned ? hand.subtract(at) : to.subtract(hand), 0.8, 0.3);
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
