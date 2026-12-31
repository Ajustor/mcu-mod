package com.mcumod.client.fx;

import com.mcumod.client.OldWorld;
import com.mcumod.core.McuSounds;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.FastFlight;
import com.mcumod.client.anim.PodStep;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.core.suit.SuitStance.Mode;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase2.entity.SuitAloft;
import com.mcumod.phases.phase2.entity.SuitSentry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Boots, and the palms of the older suits, burning for as long as a suit is in the air. */
public final class ThrusterFx {

	static final int JET = 0x7FDFFF;
	/** Above this, the light would not reach the ground: no need to redraw anything for it. */
	private static final int GROUND = 6;

	/** Where the boots were a tick ago, for those who fly fast. */
	private static final Map<Player, List<Vec3>> TRAILS = new WeakHashMap<>();

	private static final Map<Entity, HeldSound> LOOPS = new HashMap<>();

	static {
		OldWorld.forget(LOOPS::clear);
	}

	private ThrusterFx() {
	}

	private static boolean burns(Player player) {
		return BodyAnim.flies(player) && IronManAbilities.canHover(player);
	}

	/** The boots light up, however one was told to fly. */
	public static void takeOff(ClientLevel level, Player player) {
		if (burns(player) && !ForeignWorlds.isActing()) CastFxHandler.thrusters(level, player, blinds(player) ? 0 : 12);
	}

	private interface Nozzle {
		void at(Vec3 place, Vec3 up, double scale);
	}

	/** Boots, then palms, of a body standing there and leaning that much. */
	private static void nozzles(Player player, Vec3 position, float lean, float bodyYaw, Nozzle nozzle) {
		double scale = player.getScale(), tilt = Math.toRadians(lean);
		Vec3 ahead = Vec3.directionFromRotation(0f, bodyYaw);
		Vec3 right = new Vec3(-ahead.z, 0, ahead.x);
		Vec3 up = ahead.scale(Math.sin(tilt)).add(0, Math.cos(tilt), 0);
		Vec3 middle = position.add(0, 0.9 * scale, 0);
		Minecraft mc = Minecraft.getInstance();
		boolean own = player == mc.player && mc.options.getCameraType().isFirstPerson();
		for (int side = -1; side <= 1; side += 2) {
			nozzle.at(middle.subtract(up.scale(0.95 * scale)).add(right.scale(0.13 * side * scale)), up, scale);
			if (!own && !SuitTraits.of(player, SuitPiece.CHEST).steady()) {
				nozzle.at(middle.subtract(up.scale(0.15 * scale)).add(right.scale(0.42 * side * scale)), up, scale * 0.7);
			}
			if (!own && BodyAnim.thrusters(player, 0f) > 0.8f) {
				Vec3 back = ahead.scale(Math.cos(tilt)).add(0, -Math.sin(tilt), 0).scale(-0.33 * scale);
				nozzle.at(middle.add(back).subtract(up.scale(0.1 * scale)).add(right.scale(0.29 * side * scale)), up, scale * 1.35);
			}
		}
	}

	/** For as long as it is asked for every tick. */
	public static void roar(Entity who, float volume, float pitch) {
		LOOPS.keySet().removeIf(Entity::isRemoved);
		HeldSound loop = LOOPS.get(who);
		if (loop == null || !loop.isPlaying()) LOOPS.put(who, HeldSound.play(who, McuSounds.THRUSTERS, volume, pitch, true));
		else loop.hold(volume, pitch);
	}

	/** Behind a suit that flies on its own: gone before it hangs in the air. */
	public static void trail(Vec3 at, Vec3 speed) {
		Particle flame = Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, speed.x, speed.y, speed.z);
		if (flame != null) flame.setLifetime(5 + (int) (Math.random() * 4));
	}

	/** Whoever stops their fall with the Mark VII would go through all of its flames with their own eyes. */
	private static boolean blinds(Player player) {
		Minecraft mc = Minecraft.getInstance();
		return player.getY() < player.yo - 0.05 && PodStep.isAround(player) && player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
	}

	/** What is left behind: flames and smoke. */
	public static void tick(ClientLevel level, Player player, float lean, boolean fast) {
		if (!burns(player)) return; // the cloak has no engine
		if (!ForeignWorlds.isActing()) roar(player, fast ? 1f : 0.6f, fast ? 1.25f : 1f);
		if (fast) {
			trail(player, lean);
			return;
		}
		TRAILS.remove(player);
		Vec3 moved = player.position().subtract(player.xo, player.yo, player.zo);
		if (blinds(player)) return;
		nozzles(player, player.position(), lean, player.yBodyRot, (at, up, scale) -> {
			Vec3 v = up.scale(-0.22).add(moved.scale(0.4));
			level.addParticle(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, v.x, v.y, v.z);
			if (player.tickCount % 3 == 0) level.addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, v.x * 0.5, v.y * 0.5, v.z * 0.5);
		});
	}

	/** At speed, particles would be scattered dots: two lines of light that fade behind the boots instead. */
	private static void trail(Player player, float lean) {
		List<Vec3> feet = new ArrayList<>();
		nozzles(player, player.position(), lean, player.yBodyRot, (at, up, scale) -> {
			if (scale == player.getScale()) feet.add(at.subtract(up.scale(0.4 * scale)));
		});
		List<Vec3> before = TRAILS.put(player, feet);
		if (before == null) return;
		for (int i = 0; i < 2; i++) {
			if (before.get(i).distanceToSqr(feet.get(i)) < 36) BeamRenderer.add(before.get(i), feet.get(i), JET, (0.05f + 0.07f * BodyAnim.jets(player, 1f)) * player.getScale(), 9);
		}
	}

	/** The jets themselves, every frame, so that they stay on the body at any speed. */
	static void draw(ClientLevel level, float partial, BeamRenderer.Pen pen) {
		for (Player player : level.players()) {
			if (player.onGround() || player.isInvisible() || !burns(player)) continue;
			float jets = BodyAnim.jets(player, partial);
			double length = (FastFlight.isFast(player) ? 1.1 : 0.55) * (1 + 1.4 * jets), width = 0.13 * (1 + jets);
			float flicker = 0.9f + 0.2f * (float) Math.sin((player.tickCount + partial) * 2.3f);
			nozzles(player, player.getPosition(partial), BodyAnim.lean(player, partial), Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot),
					(at, up, scale) -> pen.beam(at, at.subtract(up.scale(length * scale * flicker)), JET, (float) (width * scale)));
		}
	}

	/** For the ground below. */
	public static int light(Entity e) {
		if (e instanceof SuitAloft suit) return suit.look(1f).thrust() > 0.1f ? suit.plan().whole() ? 11 : 7 : 0;
		if (e instanceof SuitSentry suit) return suit.mode() == Mode.APART ? 8 : suit.mode() != Mode.GROUND && suit.look(1f).thrust() > 0.1f ? 11 : 0;
		if (!(e instanceof Player player) || !burns(player)) return 0;
		var pos = player.blockPosition().mutable();
		for (int i = 0; i < GROUND; i++) if (!player.level().getBlockState(pos.move(0, -1, 0)).isAir()) return 11;
		return 0;
	}
}
