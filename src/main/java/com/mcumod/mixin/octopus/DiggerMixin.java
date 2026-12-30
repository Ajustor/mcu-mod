package com.mcumod.mixin.octopus;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mcumod.phases.octopus.ClawDig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mechanical arms dig with whoever wears them, and make something of their bare hands. */
@Mixin(Player.class)
public abstract class DiggerMixin {

	@ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"))
	private float mcu$claws(float speed, BlockState state) {
		return ClawDig.speed((Player) (Object) this, state, speed);
	}

	@ModifyReturnValue(method = "hasCorrectToolForDrops", at = @At("RETURN"))
	private boolean mcu$iron(boolean correct, BlockState state) {
		return correct || ClawDig.harvests((Player) (Object) this, state);
	}
}
