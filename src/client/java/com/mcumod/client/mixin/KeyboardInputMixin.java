package com.mcumod.client.mixin;

import com.mcumod.client.anim.CaseStep;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Neither a step nor a jump with a foot in a suitcase. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {

	@Inject(method = "tick", at = @At("TAIL"))
	private void mcu$stay(CallbackInfo ci) {
		LocalPlayer me = Minecraft.getInstance().player;
		if (me == null || !CaseStep.holds(me)) return;
		keyPresses = Input.EMPTY;
		moveVector = Vec2.ZERO;
	}
}
