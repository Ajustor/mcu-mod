package com.mcumod.phases.phase3.titan;

import com.mcumod.McuMod;
import com.mcumod.phases.multiverse.Universes;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** Titan: a dead world where one breathes, and weighs little. Only ships go there; nobody lives there to send anyone back. */
public final class Titan {

	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, McuMod.id("titan"));
	/** What is left of one's weight: one jumps two and a half blocks high, and falls as if from two and a half times lower. */
	public static final double WEIGHT = 0.4;
	private static final Identifier LIGHT = McuMod.id("titan_weight");

	private Titan() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, McuMod.id("titan"), TitanGenerator.CODEC);
		// Whoever comes into any world is weighed again: it is never carried elsewhere, nor saved.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (!(entity instanceof LivingEntity one)) return;
			boolean here = isTitan(level);
			weigh(one, Attributes.GRAVITY, here ? WEIGHT : 1);
			// The game counts blocks fallen, not speed.
			weigh(one, Attributes.SAFE_FALL_DISTANCE, here ? 1 / WEIGHT : 1);
			weigh(one, Attributes.FALL_DAMAGE_MULTIPLIER, here ? WEIGHT : 1);
		});
	}

	public static boolean isTitan(Level level) {
		return Universes.is(level, KEY);
	}

	private static void weigh(LivingEntity one, Holder<Attribute> what, double times) {
		AttributeInstance value = one.getAttribute(what);
		if (value == null) return;
		if (times == 1) value.removeModifier(LIGHT);
		else value.addOrUpdateTransientModifier(new AttributeModifier(LIGHT, times - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}
}
