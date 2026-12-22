package com.mcumod.phases.phase1.entity;

import com.mcumod.core.entity.ReturningWeapon;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.item.Phase1Items;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Mjolnir in flight. Each target struck is also hit by a small arc of lightning (more with Chain Lightning). */
public class ThrownMjolnir extends ReturningWeapon {

	public ThrownMjolnir(EntityType<? extends ThrownMjolnir> type, Level level) {
		super(type, level);
	}

	public ThrownMjolnir(ServerLevel level, LivingEntity owner, ItemStack hammer) {
		super(Phase1Entities.THROWN_MJOLNIR, level, owner, hammer);
	}

	@Override
	protected Item getDefaultItem() {
		return Phase1Items.MJOLNIR;
	}

	@Override
	protected int maxOutboundTicks() {
		return 24;
	}

	@Override
	protected void onStrike(ServerLevel level, LivingEntity target) {
		if (getOwner() instanceof ServerPlayer owner) ThorAbilities.chain(owner, level, target, 3f, e -> false);
	}

	@Override
	protected void impactSound(boolean onEntity) {
		playSound(SoundEvents.MACE_SMASH_GROUND, 1.0f, onEntity ? 0.9f : 1.2f);
	}
}
