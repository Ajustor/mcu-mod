package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mcumod.phases.phase3.space.Benatar;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A chunk just asked for is first taken for one nobody needs any more, and put away with all it holds. That is where a jump
 * ends: a ship with two players aboard would go with it, and leave them in the void. (With one, the game keeps it for them.)
 */
@Mixin(PersistentEntitySectionManager.class)
public class EntityUnloadMixin<T extends EntityAccess> {

	@Shadow
	@Final
	EntitySectionStorage<T> sectionStorage;

	@WrapOperation(method = {"lambda$processUnloads$0", "lambda$autoSave$0"}, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/entity/PersistentEntitySectionManager;processChunkUnload(J)Z"))
	private boolean mcu$notUnderTheirFeet(PersistentEntitySectionManager<T> self, long chunk, Operation<Boolean> original) {
		boolean flown = sectionStorage.getExistingSectionsInChunk(chunk).flatMap(section -> section.getEntities())
				.anyMatch(entity -> entity instanceof Benatar ship && ship.hasPlayer());
		return !flown && original.call(self, chunk);
	}
}
