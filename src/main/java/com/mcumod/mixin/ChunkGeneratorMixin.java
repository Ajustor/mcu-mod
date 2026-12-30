package com.mcumod.mixin;

import com.mcumod.core.world.LaidStructure;
import com.mojang.datafixers.util.Pair;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game answers with the spot it drew for a structure: ours may stand a few dozen blocks away from it, and that is where one is sent. */
@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {

	@Inject(method = "getStructureGeneratingAt", at = @At("RETURN"), cancellable = true)
	private static void mcu$whereItStands(Set<Holder<Structure>> wanted, LevelReader level, StructureManager structures, boolean unknown, StructurePlacement placement, ChunkPos chunk, CallbackInfoReturnable<Pair<BlockPos, Holder<Structure>>> cir) {
		Pair<BlockPos, Holder<Structure>> found = cir.getReturnValue();
		if (found == null || !(found.getSecond().value() instanceof LaidStructure laid)) return;
		BlockPos middle = LaidStructure.middle(level, chunk, laid);
		if (middle != null) cir.setReturnValue(Pair.of(middle, found.getSecond()));
	}
}
