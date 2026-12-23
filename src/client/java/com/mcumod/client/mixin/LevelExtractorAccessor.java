package com.mcumod.client.mixin;

import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The part of the compiled terrain kept by the extractor: which sections must be compiled again. */
@Mixin(LevelExtractor.class)
public interface LevelExtractorAccessor {

	@Accessor("sectionUpdateTracker")
	SectionUpdateTracker mcu$tracker();

	@Accessor("sectionUpdateTracker")
	void mcu$setTracker(SectionUpdateTracker tracker);

	@Accessor("level")
	void mcu$setLevel(ClientLevel level);

	/** Any other value than the current pitch makes it sort out what is in sight again. */
	@Accessor("prevCamRotX")
	void mcu$setLastPitch(double pitch);
}
