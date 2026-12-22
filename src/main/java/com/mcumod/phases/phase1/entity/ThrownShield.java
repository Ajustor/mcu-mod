package com.mcumod.phases.phase1.entity;

import com.mcumod.core.entity.ReturningWeapon;
import com.mcumod.phases.phase1.item.Phase1Items;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The thrown vibranium shield. Ricochets between enemies and walls once that skill is learned. */
public class ThrownShield extends ReturningWeapon {

	public ThrownShield(EntityType<? extends ThrownShield> type, Level level) {
		super(type, level);
	}

	public ThrownShield(ServerLevel level, LivingEntity owner, ItemStack shield) {
		super(Phase1Entities.THROWN_SHIELD, level, owner, shield);
	}

	@Override
	protected Item getDefaultItem() {
		return Phase1Items.VIBRANIUM_SHIELD;
	}

	@Override
	protected int maxOutboundTicks() {
		return 16;
	}

	@Override
	protected void onStrike(ServerLevel level, LivingEntity target) {
	}

	@Override
	protected void impactSound(boolean onEntity) {
		playSound(SoundEvents.SHIELD_BLOCK.value(), onEntity ? 1.0f : 0.8f, onEntity ? 0.7f : 1.3f);
	}
}
