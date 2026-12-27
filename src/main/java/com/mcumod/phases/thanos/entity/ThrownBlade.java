package com.mcumod.phases.thanos.entity;

import com.mcumod.core.entity.ReturningWeapon;
import com.mcumod.phases.thanos.ThanosItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The double blade out of a player's hand: through one, on to the next, then home. */
public class ThrownBlade extends ReturningWeapon {

	public ThrownBlade(EntityType<? extends ThrownBlade> type, Level level) {
		super(type, level);
	}

	public ThrownBlade(ServerLevel level, LivingEntity owner, ItemStack stack) {
		super(ThanosEntities.THROWN_BLADE, level, owner, stack);
	}

	@Override
	protected Item getDefaultItem() {
		return ThanosItems.BLADE;
	}

	@Override
	protected boolean glances() {
		return false;
	}

	@Override
	protected int maxOutboundTicks() {
		return 18;
	}

	@Override
	protected void onStrike(ServerLevel level, LivingEntity target) {
	}

	@Override
	protected void impactSound(boolean onEntity) {
		playSound(onEntity ? SoundEvents.TRIDENT_HIT : SoundEvents.TRIDENT_HIT_GROUND, 1f, 0.7f);
	}
}
