package com.mcumod.client.mixin;

import com.mcumod.client.anim.CaseStep;
import com.mcumod.client.assistant.travel.Autopilot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Neither a step nor a jump with a foot in a suitcase; and whoever is flown by their assistant holds the key ahead, for all the game knows. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {

	/** Enough to go on sprinting: the pilot does the rest. */
	@Unique
	private static final Vec2 HARDLY = new Vec2(0, 0.001f);

	@Inject(method = "tick", at = @At("TAIL"))
	private void mcu$stay(CallbackInfo ci) {
		LocalPlayer me = Minecraft.getInstance().player;
		if (me == null) return;
		if (Autopilot.takes(keyPresses) instanceof Input flown) {
			keyPresses = flown;
			moveVector = flown.forward() ? HARDLY : Vec2.ZERO;
			return;
		}
		if (!CaseStep.holds(me)) return;
		keyPresses = Input.EMPTY;
		moveVector = Vec2.ZERO;
	}
}
