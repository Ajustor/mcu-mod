package com.mcumod.phases.phase3.entity;

import com.mcumod.phases.phase3.ability.SpiderGadgets;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** A ball of web under pressure: opens where it lands and wraps everyone around. Leaves nothing on the ground. */
public class WebGrenade extends ThrowableItemProjectile {

	private static final int FUSE = 60;

	public WebGrenade(EntityType<? extends WebGrenade> type, Level level) {
		super(type, level);
	}

	public WebGrenade(ServerLevel level, LivingEntity owner) {
		super(Phase3Entities.WEB_GRENADE, owner, level, new ItemStack(Items.COBWEB));
	}

	@Override
	protected Item getDefaultItem() {
		return Items.COBWEB;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.04;
	}

	@Override
	public void tick() {
		if (level().isClientSide()) level().addParticle(ParticleTypes.ITEM_COBWEB, getX(), getY(), getZ(), 0, 0, 0);
		super.tick();
		if (level() instanceof ServerLevel server && !isRemoved() && tickCount > FUSE) burst(server);
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && com.mcumod.core.combat.Combat.canHit(getOwner(), entity);
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (level() instanceof ServerLevel server && !isRemoved()) burst(server);
	}

	private void burst(ServerLevel server) {
		if (getOwner() instanceof ServerPlayer owner && owner.level() == server) SpiderGadgets.burst(owner, server, position());
		discard();
	}
}
