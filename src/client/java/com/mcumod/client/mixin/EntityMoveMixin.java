package com.mcumod.client.mixin;

import com.mcumod.client.render.portal.PortalPassers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionPath;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Where the server says somebody is, by way of the ring they have just gone through. */
@Mixin(Entity.class)
public abstract class EntityMoveMixin {

	@ModifyVariable(method = "moveOrInterpolateTo(Lnet/minecraft/world/entity/PositionPath;FFZ)V", at = @At("HEAD"), argsOnly = true)
	private PositionPath mcu$throughTheRing(PositionPath path) {
		return PortalPassers.follow((Entity) (Object) this, path);
	}
}
