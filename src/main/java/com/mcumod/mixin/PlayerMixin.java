package com.mcumod.mixin;

import com.mcumod.phases.combo.ShoulderRide;
import com.mcumod.phases.phase1.ability.FlightBoost;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mcumod.phases.phase2.synth.Disguise;
import com.mcumod.phases.phase3.space.Benatar;
import com.mcumod.phases.phase3.space.Vacuum;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** One's arm goes through portals: blocks near the other end are within reach. And the name one reads on a disguised Vision. */
@Mixin(Player.class)
public class PlayerMixin {

	/** Nobody steps out by mistake where there is nothing to breathe. */
	@Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
	private void mcu$stayAboard(CallbackInfoReturnable<Boolean> cir) {
		Player self = (Player) (Object) this;
		if (!self.isShiftKeyDown() || !Benatar.carries(self) || !Vacuum.isAirless(self.level()) || Vacuum.canGoOut(self)) return;
		if (self instanceof ServerPlayer player) player.sendOverlayMessage(Component.translatable("message.mcu.ship_no_air"));
		cir.setReturnValue(false);
	}

	/** Too small there to be told from the shoulder he sits on. */
	@Inject(method = "isPickable", at = @At("HEAD"), cancellable = true)
	private void mcu$onAShoulder(CallbackInfoReturnable<Boolean> cir) {
		if (ShoulderRide.isAboard((Player) (Object) this)) cir.setReturnValue(false);
	}

	/** The sprint key held in the air. */
	@Inject(method = "getFlyingSpeed", at = @At("RETURN"), cancellable = true)
	private void mcu$boostsTheFlight(CallbackInfoReturnable<Float> cir) {
		Player self = (Player) (Object) this;
		if (self.getAbilities().flying && FlightBoost.push(self) > 0) cir.setReturnValue(cir.getReturnValueF() * FlightBoost.factor(self));
	}

	/** Not through a closed helmet: neither food nor cake. Said by the server, only when one would have eaten. */
	@Inject(method = "canEat", at = @At("RETURN"), cancellable = true)
	private void mcu$openTheHelmet(boolean always, CallbackInfoReturnable<Boolean> cir) {
		Player self = (Player) (Object) this;
		if (!cir.getReturnValueZ() || !SuitTraits.isFaceShut(self)) return;
		SuitTraits.askToOpen(self);
		cir.setReturnValue(false);
	}

	/** Above the head, and in all the server says. */
	@Inject(method = "getDisplayName", at = @At("HEAD"), cancellable = true)
	private void mcu$disguise(CallbackInfoReturnable<Component> cir) {
		Component name = Disguise.name((Player) (Object) this);
		if (name != null) cir.setReturnValue(name);
	}

	@Inject(method = "isWithinBlockInteractionRange", at = @At("RETURN"), cancellable = true)
	private void mcu$throughPortals(BlockPos pos, double extra, CallbackInfoReturnable<Boolean> cir) {
		Player self = (Player) (Object) this;
		if (!cir.getReturnValueZ() && SlingPortal.reaches(self, pos, self.blockInteractionRange() + extra)) cir.setReturnValue(true);
	}
}
