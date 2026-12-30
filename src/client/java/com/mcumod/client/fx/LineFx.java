package com.mcumod.client.fx;

import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.ProductionLineRenderer;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.core.suit.LineRig;
import com.mcumod.core.suit.LineSequence.Phase;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity.Held;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Sparks, light and noise of the production lines, where their press, their tools and their gate are on each tick of their clock. */
public final class LineFx {

	/** Ticks at which the press strikes. */
	private static final float[] STRIKES = {26f, 41f, 56f};
	private static final DustParticleOptions MIST = new DustParticleOptions(0xDDEBF2, 0.5f);

	private static final Set<ProductionLineBlockEntity> ALL = new HashSet<>();

	private LineFx() {
	}

	public static void register() {
		ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof ProductionLineBlockEntity line) ALL.add(line);
		});
		ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((entity, level) -> {
			if (entity instanceof ProductionLineBlockEntity line) ALL.remove(line);
		});
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(ALL::clear));
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			for (ProductionLineBlockEntity line : ALL) if (line.getLevel() == level && !line.isRemoved() && line.sequence().phase() == Phase.MAKING && line.held() == Held.NO) tick(level, line);
		});
	}

	private static void tick(ClientLevel level, ProductionLineBlockEntity line) {
		float to = line.time(0f), from = to - 1f;
		if (to <= 0f) return;
		LineRig.Size size = ProductionLineRenderer.size(line.suit());
		RandomSource random = level.getRandom();
		Vec3 press = ProductionLineRenderer.inWorld(line, new Vector3f(LineRig.PRESS, LineRig.BELT + 0.05f, 0f)), work = ProductionLineRenderer.inWorld(line, new Vector3f(LineRig.WORK, LineRig.BELT + 0.4f, 0f));
		if (passes(2f, from, to)) sound(level, press, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, 1f, 0.8f);
		if (to > 2f && to < LineRig.DRAWN) DynamicLights.flash(press, 7, 2); // the metal glows
		for (float strike : STRIKES) if (passes(strike, from, to)) {
			sound(level, press, SoundEvents.ANVIL_LAND, 0.28f, 0.6f);
			DynamicLights.flash(press, 11, 5);
			for (int i = 0; i < 12; i++) {
				double way = random.nextDouble() * Math.PI * 2, far = 0.05 + random.nextDouble() * 0.06;
				level.addParticle(i % 3 == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.ELECTRIC_SPARK, press.x + Math.cos(way) * 0.45, press.y, press.z + Math.sin(way) * 0.45, Math.cos(way) * far, 0.03, Math.sin(way) * far);
			}
		}
		if (passes(LineRig.DRAWN + 6f, from, to)) sound(level, press, SoundEvents.PISTON_CONTRACT, 0.35f, 0.7f);
		if (passes(99f, from, to)) sound(level, work, SoundEvents.CHAIN_STEP, 0.7f, 0.6f);
		for (int touch = 0; touch < LineRig.TOUCHES; touch++) tool(level, line, size, touch, from, to);
		if (passes(279f, from, to)) sound(level, work, SoundEvents.FIRE_EXTINGUISH, 0.18f, 1.7f);
		if (to > 279f && to < LineRig.PAINTED) for (int i = 0; i < 4; i++) {
			float side = random.nextBoolean() ? 1f : -1f;
			Vec3 at = ProductionLineRenderer.inWorld(line, new Vector3f(LineRig.gate(to), LineRig.BELT + 0.1f + random.nextFloat() * 0.95f, side * (0.2f + 0.3f * random.nextFloat())));
			level.addParticle(MIST, at.x, at.y, at.z, 0, 0, 0);
		}
		if (passes(LineRig.PAINTED + 6f, from, to)) sound(level, work, SoundEvents.BEACON_ACTIVATE, 0.25f, 1.9f);
		if (passes(LineRig.HELD - 1f, from, to)) sound(level, work, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.4f, 0.8f);
		if (passes(350f, from, to)) sound(level, work, SoundEvents.PISTON_EXTEND, 0.25f, 1.5f);
		if (passes(LineRig.PLACED, from, to)) sound(level, ProductionLineRenderer.inWorld(line, new Vector3f(LineRig.STAND, 1f, 0f)), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.8f, 1f);
	}

	/** One screws, the other welds. */
	private static void tool(ClientLevel level, ProductionLineBlockEntity line, LineRig.Size size, int touch, float from, float to) {
		float at = LineRig.at(touch);
		if (to < at || to > at + 5f) return;
		int arm = LineRig.arm(touch);
		Vec3 tip = ProductionLineRenderer.inWorld(line, LineRig.arm(size, line.sequence().piece(), arm, to).bones().tip());
		boolean hits = passes(at, from, to);
		RandomSource random = level.getRandom();
		for (int i = 0; i < (hits ? 5 : 2); i++) level.addParticle(ParticleTypes.ELECTRIC_SPARK, tip.x, tip.y, tip.z, random.nextGaussian() * 0.13, 0.08 + random.nextDouble() * 0.14, random.nextGaussian() * 0.13);
		if (!hits) return;
		DynamicLights.flash(tip, 9, 4);
		sound(level, tip, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.3f, 1.6f + random.nextFloat() * 0.4f);
		if (arm == 1) sound(level, tip, SoundEvents.GRINDSTONE_USE, 0.12f, 1.9f);
	}

	private static boolean passes(float moment, float from, float to) {
		return from < moment && moment <= to;
	}

	private static void sound(ClientLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch, false);
	}
}
