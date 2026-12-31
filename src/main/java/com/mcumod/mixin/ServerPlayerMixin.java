package com.mcumod.mixin;

import com.mcumod.phases.phase2.synth.Disguise;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.ability.SpiderTactics;
import com.mcumod.phases.stark.ward.Wards;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A suit that was lent leaves whoever dies in it before what they had is dropped, or kept. The player list believes in a disguised Vision. What a player runs into on their way is looked at step by step. */
@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {

	@Inject(method = "die", at = @At("HEAD"))
	private void mcu$givesBackTheSuit(DamageSource source, CallbackInfo ci) {
		Wards.detach((ServerPlayer) (Object) this, Wards.Why.DIED);
	}

	/** Several times in a tick when the server has fallen behind, or the line has: each step they took is said, and none may be left out. */
	@Inject(method = "setKnownMovement", at = @At("TAIL"))
	private void mcu$steps(Vec3 way, CallbackInfo ci) {
		SpiderTactics.steps((ServerPlayer) (Object) this, way);
		PantherAbilities.steps((ServerPlayer) (Object) this);
	}

	@Inject(method = "getTabListDisplayName", at = @At("HEAD"), cancellable = true)
	private void mcu$disguise(CallbackInfoReturnable<Component> cir) {
		Component name = Disguise.name((ServerPlayer) (Object) this);
		if (name != null) cir.setReturnValue(name);
	}
}
