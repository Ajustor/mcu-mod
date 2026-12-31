package com.mcumod.client.mixin;

import com.mcumod.client.render.DisguisedFaces;
import com.mcumod.phases.phase1.ability.FlightBoost;
import com.mcumod.phases.phase2.synth.Disguise;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vision in the looks of somebody: their skin, with its own arms and its own cape. And how wide one sees at full speed. */
@Mixin(AbstractClientPlayer.class)
public class AbstractClientPlayerMixin {

	@Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
	private void mcu$disguise(CallbackInfoReturnable<PlayerSkin> cir) {
		ResolvableProfile worn = Disguise.of((AbstractClientPlayer) (Object) this);
		if (worn != null) cir.setReturnValue(DisguisedFaces.skin(worn));
	}

	/** The land opens up in front of whoever pushes their flight. */
	@Inject(method = "getFieldOfViewModifier", at = @At("RETURN"), cancellable = true)
	private void mcu$rushes(boolean firstPerson, float effect, CallbackInfoReturnable<Float> cir) {
		float push = FlightBoost.push((AbstractClientPlayer) (Object) this);
		if (push > 0) cir.setReturnValue(cir.getReturnValue() + 0.2f * push * effect);
	}
}
