package com.mcumod.mixin;

import com.mcumod.phases.phase2.ability.AgentTactics;
import com.mcumod.phases.phase1.ability.SoldierTactics;
import com.mcumod.phases.phase1.ability.ThorTactics;
import com.mcumod.phases.phase3.ability.Phase3SuitWeapons;
import com.mcumod.phases.phase2.stone.MindControl;
import net.minecraft.world.phys.Vec3;
import com.mcumod.phases.phase3.ability.PymSize;
import com.mcumod.phases.phase3.ability.WallCrawl;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.dimension.Ghosts;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mobs cannot pick a cloaked agent, or a suit behind its flares, as a target. Suits with weak spots take more. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

	@Inject(method = "canBeSeenAsEnemy", at = @At("HEAD"), cancellable = true)
	private void mcu$stealth(CallbackInfoReturnable<Boolean> cir) {
		if (((LivingEntity) (Object) this).getAttachedOrElse(McuAttachments.STEALTH, false)
				|| SuitWeapons.isCovered((LivingEntity) (Object) this)) cir.setReturnValue(false);
	}

	/** The Mind Stone decides whom they hate. */
	@Inject(method = "canAttack(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
	private void mcu$sway(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
		if (!MindControl.mayAttack((LivingEntity) (Object) this, target)) cir.setReturnValue(false);
	}

	/** Hands that stick make a ladder of any wall. */
	@Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
	private void mcu$wallCrawl(CallbackInfoReturnable<Boolean> cir) {
		if (WallCrawl.holds((LivingEntity) (Object) this)) cir.setReturnValue(true);
	}

	/** Except that one stays where one is, and climbs faster. */
	@ModifyReturnValue(method = "handleOnClimbable", at = @At("RETURN"))
	private Vec3 mcu$hold(Vec3 speed) {
		LivingEntity self = (LivingEntity) (Object) this;
		return WallCrawl.holds(self) ? new Vec3(speed.x, WallCrawl.climb(self, speed.y), speed.z) : speed;
	}

	/** Nobody watches the floor for a man the size of an ant. */
	@ModifyReturnValue(method = "getVisibilityPercent", at = @At("RETURN"))
	private double mcu$tiny(double visibility) {
		return PymSize.isSmall((LivingEntity) (Object) this) ? visibility * 0.15 : visibility;
	}

	/** One neither bumps into nor aims at someone who stands in the other world. */
	@Inject(method = {"isPushable", "isPickable"}, at = @At("HEAD"), cancellable = true)
	private void mcu$ghost(CallbackInfoReturnable<Boolean> cir) {
		if (Ghosts.isGhost((LivingEntity) (Object) this)) cir.setReturnValue(false);
	}

	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float mcu$weakSpots(float damage, ServerLevel level, DamageSource source) {
		damage = Phase3SuitWeapons.studied((LivingEntity) (Object) this, source, damage);
		damage = ThorTactics.blow(source, damage);
		damage = AgentTactics.marked((LivingEntity) (Object) this, source, damage);
		damage = SoldierTactics.shared((LivingEntity) (Object) this, level, source, damage);
		return (Object) this instanceof Player player ? SuitTraits.exposed(player, source, damage) : damage;
	}
}
