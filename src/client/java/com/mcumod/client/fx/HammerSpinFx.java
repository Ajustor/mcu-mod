package com.mcumod.client.fx;

import com.mcumod.core.McuSounds;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The wind of a hammer that is spun, which rises with its speed, and its sparks at the highest. */
public final class HammerSpinFx {

	private static final float WINDY = 0.4f, FULL = 0.97f;
	private static final Map<Player, HeldSound> WINDS = new WeakHashMap<>();

	private HammerSpinFx() {
	}

	/** @param speed share of the full speed */
	public static void tick(ClientLevel level, Player player, Vec3 head, Vec3 centre, float speed) {
		float volume = 0.08f + 0.82f * speed * speed, pitch = 0.5f + 0.5f * speed; // the game plays nothing slower
		HeldSound wind = WINDS.get(player);
		if (wind == null || !wind.isPlaying()) WINDS.put(player, HeldSound.play(player, McuSounds.HAMMER_SPIN, volume, pitch, true));
		else wind.hold(volume, pitch);

		RandomSource random = player.getRandom();
		Vec3 out = head.subtract(centre).normalize().scale(0.12);
		if (speed > WINDY && player.tickCount % (speed >= FULL ? 3 : 6) == 0) level.addParticle(ParticleTypes.SMALL_GUST, head.x, head.y, head.z, 0, 0, 0);
		if (speed >= FULL && random.nextInt(3) != 0) level.addParticle(ParticleTypes.ELECTRIC_SPARK, head.x, head.y, head.z, out.x, out.y + 0.04, out.z);
	}
}
