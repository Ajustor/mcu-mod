package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mcumod.phases.phase2.synth.SynthLife;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.sensing.VillagerHostilesSensor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Villagers run from Ultron as from a zombie. */
@Mixin(VillagerHostilesSensor.class)
public abstract class VillagerHostilesSensorMixin {

	@ModifyReturnValue(method = "isMatchingEntity", at = @At("RETURN"))
	private boolean mcu$fearsUltron(boolean fears, ServerLevel level, LivingEntity villager, LivingEntity other) {
		return fears || SynthLife.frightens(other, villager);
	}
}
