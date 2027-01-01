package com.mcumod.client.mixin;

import com.mcumod.client.render.octopus.ArmsWalk;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Whoever is carried by their arms neither jumps nor crouches: these two keys take them up and down, and the eyes stay where they are. The first
 * one, twice in a row, is also how they are carried and put down.
 */
@Mixin(KeyboardInput.class)
public abstract class OctopusInputMixin extends ClientInput {

	@Inject(method = "tick", at = @At("TAIL"))
	private void mcu$carried(CallbackInfo ci) {
		ArmsWalk.jumps(Minecraft.getInstance().player, keyPresses.jump());
		com.mcumod.client.render.chaos.ChaosClient.jumps(Minecraft.getInstance().player, keyPresses.jump());
		if (!ArmsWalk.steers(Minecraft.getInstance().player) || !keyPresses.jump() && !keyPresses.shift()) return;
		keyPresses = new Input(keyPresses.forward(), keyPresses.backward(), keyPresses.left(), keyPresses.right(), false, false, keyPresses.sprint());
	}
}
