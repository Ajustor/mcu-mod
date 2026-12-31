package com.mcumod.phases.combo;

import com.mcumod.core.combo.Deed;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * A combo being played.
 *
 * @param first    who prepared it
 * @param second   who sets it off
 * @param prepared what the first did
 * @param done     what the second has just done
 * @param marked   who the first did it to, or null
 * @param targets  who both did it to
 * @param dealt    what the gesture of the second asked of each one it touched
 * @param thrown   what that gesture sent flying
 */
public record Moment(ServerLevel level, ServerPlayer first, ServerPlayer second, Deed prepared, Deed done, LivingEntity marked,
		List<LivingEntity> targets, Map<LivingEntity, Float> dealt, List<Entity> thrown) {
}
