package com.mcumod.mixin.multiverse;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mcumod.phases.multiverse.Universes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The gateways of the End lead to its outer islands in every universe. */
@Mixin(TheEndGatewayBlockEntity.class)
public abstract class EndGatewayMixin {

	@ModifyExpressionValue(method = "getPortalPosition", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;dimension()Lnet/minecraft/resources/ResourceKey;"))
	private ResourceKey<Level> mcu$asInOurs(ResourceKey<Level> world) {
		return Universes.base(world);
	}
}
