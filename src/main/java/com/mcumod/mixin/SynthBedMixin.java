package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mcumod.core.progression.SyntheticBody;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A synthetic body lies down in no bed; it can still come back to life there. */
@Mixin(ServerPlayer.class)
public abstract class SynthBedMixin {

	@ModifyExpressionValue(method = "startSleepInBed", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/attribute/BedRule;canSleep(Lnet/minecraft/world/level/Level;)Z"))
	private boolean mcu$neverSleeps(boolean may) {
		return may && !SyntheticBody.is((ServerPlayer) (Object) this);
	}

	@ModifyExpressionValue(method = "startSleepInBed", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/attribute/BedRule;asProblem()Lnet/minecraft/world/entity/player/Player$BedSleepingProblem;"))
	private Player.BedSleepingProblem mcu$saysWhy(Player.BedSleepingProblem problem) {
		return SyntheticBody.is((ServerPlayer) (Object) this) ? new Player.BedSleepingProblem(Component.translatable("message.mcu.synth_sleepless")) : problem;
	}
}
