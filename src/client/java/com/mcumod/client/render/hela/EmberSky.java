package com.mcumod.client.render.hela;

import com.mcumod.McuMod;
import com.mcumod.client.render.PlanetSky;
import com.mcumod.phases.hela.Embers;
import com.mcumod.phases.hela.HelaModule;
import com.mcumod.phases.phase3.asgard.Asgard;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Vector4f;

/**
 * The sky of Asgard while Ragnarok lasts: two more pictures laid over its own (tools/gen_hela.py), smoke lit from below in green, then
 * in red. All of it follows from the {@link Embers} of the level.
 */
public final class EmberSky {

	private static final Identifier GREEN = McuMod.id("textures/environment/embers_green.png"), RED = McuMod.id("textures/environment/embers_red.png");

	private EmberSky() {
	}

	static Embers now() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level == null || !Asgard.isAsgard(mc.level) ? null : mc.level.getAttached(HelaModule.EMBERS);
	}

	static double time() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level.getGameTime() + (double) mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
	}

	public static void prepare() {
		if (now() == null) return;
		PlanetSky.prepare(GREEN);
		PlanetSky.prepare(RED);
	}

	/** What the fog of that level becomes. */
	public static void tint(ClientLevel level, Vector4f fog) {
		Embers embers = level == null || !Asgard.isAsgard(level) ? null : level.getAttached(HelaModule.EMBERS);
		if (embers == null) return;
		float red = embers.red(level.getGameTime()), much = 0.85f * embers.strength(level.getGameTime());
		fog.x = Mth.lerp(much, fog.x, Mth.lerp(red, 0.05f, 0.36f));
		fog.y = Mth.lerp(much, fog.y, Mth.lerp(red, 0.24f, 0.11f));
		fog.z = Mth.lerp(much, fog.z, Mth.lerp(red, 0.17f, 0.06f));
	}

	/** Over the sky just drawn. */
	public static void render(RenderPass pass) {
		Embers embers = now();
		if (embers == null) return;
		double time = time();
		float strength = embers.strength(time), red = embers.red(time);
		// It breathes, like something that burns behind it.
		float beat = 0.92f + 0.08f * Mth.sin((float) (time % 72000) * 0.045f);
		if (strength * (1 - red) > 0.01f) PlanetSky.render(pass, GREEN, beat, strength * (1 - red * red));
		if (strength * red > 0.01f) PlanetSky.render(pass, RED, beat, strength * red);
	}
}
