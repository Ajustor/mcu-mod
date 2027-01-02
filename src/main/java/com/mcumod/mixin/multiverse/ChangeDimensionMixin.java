package com.mcumod.mixin.multiverse;

import com.mcumod.phases.multiverse.Universes;
import net.minecraft.advancements.triggers.ChangeDimensionTrigger;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** An advancement for going to a world is earned in any universe. */
@Mixin(ChangeDimensionTrigger.class)
public abstract class ChangeDimensionMixin {

	@ModifyVariable(method = "trigger", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private ResourceKey<Level> mcu$from(ResourceKey<Level> world) {
		return Universes.base(world);
	}

	@ModifyVariable(method = "trigger", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private ResourceKey<Level> mcu$to(ResourceKey<Level> world) {
		return Universes.base(world);
	}
}
