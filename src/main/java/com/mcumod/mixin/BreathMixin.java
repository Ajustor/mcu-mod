package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mcumod.phases.phase3.space.Vacuum;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The game gives breath back to whoever is not under water, and takes it from whoever is. */
@Mixin(LivingEntity.class)
public class BreathMixin {

	@ModifyReturnValue(method = "increaseAirSupply", at = @At("RETURN"))
	private int mcu$noAir(int more, int now) {
		return (Object) this instanceof Player player && Vacuum.suffocates(player) ? now : more;
	}

	/** Only asked of those nothing else lets breathe. */
	@ModifyReturnValue(method = "decreaseAirSupply", at = @At("RETURN"))
	private int mcu$bottles(int less, int now) {
		return (Object) this instanceof Player player && Vacuum.breathesBottled(player) ? Math.min(now + 4, player.getMaxAirSupply()) : less;
	}
}
