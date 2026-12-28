package com.mcumod.phases.phase1.entity;

import com.mcumod.core.McuSounds;
import com.mcumod.core.entity.ReturningWeapon;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.ability.ThorTactics;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Mjolnir or Stormbreaker in flight. Each target struck is also hit by a small arc of lightning (more with Chain Lightning). */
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

	private ThorWeaponItem.Might might() {
		return ((ThorWeaponItem) (getItem().getItem() instanceof ThorWeaponItem w ? w : Phase1Items.MJOLNIR)).might();
	}

	@Override
	protected boolean glances() {
		return false;
	}

	@Override
	protected float against(Entity target, float damage) {
		return target instanceof Player ? damage * might().players() : damage;
	}

	@Override
	protected Component getTypeName() {
		return getItem().getItemName();
	}

	@Override
	protected int maxOutboundTicks() {
		return 24;
	}

	@Override
	protected void onStrike(ServerLevel level, LivingEntity target) {
		if (getOwner() instanceof ServerPlayer owner) ThorAbilities.chain(owner, level, might(), target, might().arc(), e -> false);
	}

	@Override
	protected boolean cutsOnReturn() {
		return getOwner() instanceof ServerPlayer owner && HeroPowers.rank(owner, ThorTactics.CUTTING) > 0;
	}

	@Override
	protected SoundEvent catchSound() {
		return McuSounds.HAMMER_CATCH;
	}

	@Override
	protected void impactSound(boolean onEntity) {
		playSound(SoundEvents.MACE_SMASH_GROUND, 1.0f, onEntity ? 0.9f : 1.2f);
	}
}
