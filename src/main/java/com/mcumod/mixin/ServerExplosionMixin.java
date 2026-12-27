package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mcumod.core.energy.EnergyDomes;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An explosion does not go through a dome of energy, whichever side it is on. */
@Mixin(ServerExplosion.class)
public abstract class ServerExplosionMixin {

	@Shadow
	@Final
	private ServerLevel level;

	@Shadow
	@Final
	private Vec3 center;

	@Shadow
	@Final
	private float radius;

	@ModifyReturnValue(method = "calculateExplodedPositions", at = @At("RETURN"))
	private List<BlockPos> mcu$sheltered(List<BlockPos> broken) {
		if (EnergyDomes.all(level).isEmpty()) return broken;
		return broken.stream().filter(pos -> !EnergyDomes.shelters(level, center, Vec3.atCenterOf(pos))).collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
	}

	@WrapOperation(method = "hurtEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/ServerExplosion;getSeenPercent(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/Entity;)F"))
	private float mcu$unseen(Vec3 from, Entity entity, Operation<Float> original) {
		return EnergyDomes.shelters(level, from, entity.position()) ? 0f : original.call(from, entity);
	}

	/** Afterwards: a dome that breaks under a blow still stops that one. */
	@Inject(method = "explode", at = @At("RETURN"))
	private void mcu$felt(CallbackInfoReturnable<Integer> cir) {
		EnergyDomes.blast(level, center, radius);
	}
}
