package com.mcumod.mixin.multiverse;

import java.util.Map;
import java.util.concurrent.Executor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What it takes to add worlds to a server that runs. */
@Mixin(MinecraftServer.class)
public interface MinecraftServerAccessor {

	@Accessor("levels")
	Map<ResourceKey<Level>, ServerLevel> mcu$levels();

	@Accessor("executor")
	Executor mcu$executor();

	@Accessor("storageSource")
	LevelStorageSource.LevelStorageAccess mcu$storage();
}
