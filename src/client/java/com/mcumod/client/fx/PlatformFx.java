package com.mcumod.client.fx;

import com.mcumod.client.anim.PlatformStep;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.client.render.SuitPlatformRenderer;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.core.suit.PlatformRig;
import com.mcumod.core.suit.PlatformRig.Load;
import com.mcumod.core.suit.PlatformSequence;
import com.mcumod.core.suit.PlatformSequence.Manner;
import com.mcumod.core.suit.PlatformSequence.Phase;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Sparks, light and noise of the suit-up platform, where its tools and its hatches are on each tick of its clock. */
public final class PlatformFx {

	/** Ticks between two pulls of the chains of the rough manner. */
	private static final int PULL = 12;

	private PlatformFx() {
	}

	public static void register() {
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			for (SuitPlatformBlockEntity platform : PlatformStep.all()) if (platform.getLevel() == level && !platform.isRemoved() && platform.sequence().isRunning()) tick(level, platform);
		});
	}

	private static void tick(ClientLevel level, SuitPlatformBlockEntity platform) {
		PlatformSequence sequence = platform.sequence();
		float now = sequence.beat(0f), before = sequence.beat(-1f), from = Math.min(now, before), to = Math.max(now, before);
		if (from == to) return;
		boolean retreats = sequence.phase() == Phase.RETREATING;
		if (!retreats) for (int pair = 0; pair < 2; pair++) {
			PlatformRig.Arm tool = PlatformRig.tool(pair, now);
			if (tool.hold() < 0.5f) continue;
			Vec3 at = SuitPlatformRenderer.inWorld(platform, tool.bones().tip());
			boolean hits = PlatformRig.tool(pair, before).hold() < 0.5f;
			sparks(level, at, dazzles(platform, at) ? hits ? 1 : 0 : hits ? 5 : 2);
			if (!hits) continue;
			DynamicLights.flash(at, 9, 4);
			sound(level, at, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.3f, 1.6f + level.getRandom().nextFloat() * 0.4f);
			if (pair == 1) sound(level, at, SoundEvents.GRINDSTONE_USE, 0.12f, 1.9f);
		}
		Vec3 middle = platform.middle();
		for (int hatch = 0; hatch < 4; hatch++) {
			Vec3 at = SuitPlatformRenderer.inWorld(platform, PlatformRig.corner(hatch));
			if (passes(2f + hatch, from, to)) sound(level, at, SoundEvents.PISTON_EXTEND, 0.25f, 1.5f);
			if (passes(150f + 2 * hatch, from, to)) sound(level, at, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.3f, 0.9f);
		}
		if (!retreats) for (Load load : Load.values()) {
			if (passes(load.taken, from, to)) sound(level, SuitPlatformRenderer.inWorld(platform, PlatformRig.corner(load.hatch)), SoundEvents.PISTON_EXTEND, 0.35f, 1.7f);
			if (passes(load.there, from, to)) sound(level, SuitPlatformRenderer.inWorld(platform, load.middle()), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.7f, 1.1f);
		}
		if (sequence.manner() == Manner.ROUGH && !retreats && sequence.ticks() % PULL == 0) sound(level, middle, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 0.7f, 0.7f);
	}

	/** Right in front of one's own eyes, they would hide everything. */
	private static boolean dazzles(SuitPlatformBlockEntity platform, Vec3 at) {
		Minecraft minecraft = Minecraft.getInstance();
		return platform.wearer() != null && platform.wearer() == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson() && at.distanceTo(minecraft.getCameraEntity().getEyePosition()) < 0.9;
	}

	private static void sparks(ClientLevel level, Vec3 at, int count) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < count; i++) level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, random.nextGaussian() * 0.15, 0.1 + random.nextDouble() * 0.15, random.nextGaussian() * 0.15);
	}

	private static boolean passes(float moment, float from, float to) {
		return from < moment && moment <= to;
	}

	private static void sound(ClientLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch, false);
	}
}
