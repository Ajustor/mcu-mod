package com.mcumod.client.fx;

import com.mcumod.phases.phase3.ability.AntAbilities;
import com.mcumod.phases.phase3.ability.AntTactics;
import com.mcumod.phases.phase3.ability.PymSize;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Changing size: a pulse of light as wide as the body, and dust drawn in or thrown out. Also for whoever just watches. */
final class PymFx {

	private static final int RED = 0xFF4A38, BLUE = 0x4FB4FF;
	/** Size of each one at the last tick. */
	private static final Map<Player, Float> BEFORE = new WeakHashMap<>();

	private PymFx() {
	}

	static void register() {
		CastFxHandler.add(AntAbilities.SHRINK, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.BEACON_POWER_SELECT, 0.6f, PymSize.isSmall(p) ? 1.5f : 2f));
		CastFxHandler.add(AntAbilities.GIANT, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.WARDEN_SONIC_CHARGE, 0.7f, 0.7f));
		CastFxHandler.add(AntAbilities.DISC, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.SNOWBALL_THROW, 0.8f, 0.9f));
		CastFxHandler.add(AntTactics.PROJECTION, (level, p) -> CastFxHandler.sound(level, p, SoundEvents.SNOWBALL_THROW, 0.8f, 0.6f));
		CastFxHandler.add(AntTactics.PASS, (level, p) -> {
			CastFxHandler.sound(level, p, SoundEvents.BEACON_POWER_SELECT, 0.7f, 2f);
			MysticFx.shock(p.getBoundingBox().getCenter(), p.getLookAngle(), BLUE, 0.9, 0.1, 7); // closes on him as he shrinks
		});
		CastFxHandler.add(AntAbilities.ANTS, (level, p) -> {
			CastFxHandler.sound(level, p, SoundEvents.SILVERFISH_AMBIENT, 1f, 1.5f);
			for (int i = 0; i < 3; i++) MysticFx.shock(p.getEyePosition(), new Vec3(0, 1, 0), 0xFFB04A, 0.1, 1.2 + i * 0.7, 8 + 4 * i); // what the helmet sends out
		});
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			for (Player p : level.players()) {
				Float before = BEFORE.put(p, p.getScale());
				if (before != null && Math.abs(before - p.getScale()) > 0.01f && AntAbilities.pym(p)) pulse(level, p, p.getScale() > before);
			}
		});
	}

	private static void pulse(ClientLevel level, Player p, boolean growing) {
		int colour = growing ? RED : BLUE;
		Vec3 middle = p.position().add(0, p.getBbHeight() / 2, 0);
		BeamRenderer.glow(middle, colour, Math.min(6f, p.getBbHeight() * 0.9f), 3);
		int count = 6 + (int) (4 * Math.min(5, p.getScale()));
		for (int i = 0; i < count; i++) {
			Vec3 way = new Vec3(level.getRandom().nextGaussian(), level.getRandom().nextGaussian(), level.getRandom().nextGaussian()).normalize();
			Vec3 at = middle.add(way.scale(p.getBbHeight() * 0.6));
			Vec3 speed = way.scale((growing ? 0.12 : -0.12) * Math.min(1, p.getScale()));
			level.addParticle(new DustParticleOptions(colour, Math.clamp(0.8f * p.getScale(), 0.15f, 2.5f)), at.x, at.y, at.z, speed.x, speed.y, speed.z);
		}
	}
}
