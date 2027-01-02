package com.mcumod.mixin.multiverse;

import com.mcumod.phases.multiverse.Universes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Out of the End of another universe, one is not sent to one's bed in ours. */
@Mixin(EndPortalBlock.class)
public abstract class EndPortalMixin {

	@Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
	private void mcu$staysInIt(ServerLevel level, Entity entity, BlockPos pos, CallbackInfoReturnable<TeleportTransition> cir) {
		if (Universes.of(level) == 0 || !Universes.is(level, Level.END)) return;
		ServerLevel there = Universes.get(level, Level.OVERWORLD);
		BlockPos spawn = there.getRespawnData().pos();
		there.getChunkAt(spawn);
		Vec3 at = Vec3.atBottomCenterOf(there.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn));
		cir.setReturnValue(new TeleportTransition(there, at, Vec3.ZERO, entity.getYRot(), 0f, TeleportTransition.PLAY_PORTAL_SOUND.then(TeleportTransition.PLACE_PORTAL_TICKET)));
	}
}
