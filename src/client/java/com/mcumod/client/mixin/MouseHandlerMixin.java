package com.mcumod.client.mixin;

import com.mcumod.client.hud.SuitWheel;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While the wheel of the suits is there, the mouse picks one of them: it neither turns the head nor strikes. */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

	@Shadow
	private double accumulatedDX;
	@Shadow
	private double accumulatedDY;

	@Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
	private void mcu$picks(double time, CallbackInfo ci) {
		if (!SuitWheel.isOpen()) return;
		SuitWheel.move(accumulatedDX, accumulatedDY);
		ci.cancel();
	}

	/** Only when it goes down: what was held before has to be let go of. */
	@Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
	private void mcu$chooses(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
		if (action != 1 || !SuitWheel.isOpen()) return;
		SuitWheel.click(button.button());
		ci.cancel();
	}
}
