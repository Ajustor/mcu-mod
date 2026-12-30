package com.mcumod.client.fx;

import com.mcumod.client.OldWorld;
import com.mcumod.McuMod;
import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.core.McuSounds;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.combo.ComboEffect.Shown;
import com.mcumod.phases.combo.ComboFired;
import com.mcumod.phases.combo.ComboReady;
import com.mcumod.phases.combo.Fan;
import com.mcumod.phases.combo.GivenBack;
import com.mcumod.phases.combo.Gong;
import com.mcumod.phases.combo.Overcharge;
import com.mcumod.phases.combo.Passenger;
import com.mcumod.phases.combo.Shields;
import com.mcumod.phases.combo.SuitFed;
import com.mcumod.phases.phase1.ability.Artillery;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The team combos, seen: what is ready glows in the colour of who prepared it, then what the two make of it. */
public final class ComboFx {

	/** Draws one combo as it goes off. */
	public interface Effect {
		/** @param others those it was for, in the order the server gave; some may not be known here */
		void play(ClientLevel level, Player first, Player second, List<Entity> others, int rgb);
	}

	private static final RenderType HALO = RenderTypes.eyes(McuMod.id("textures/entity/glow.png")), RING = RenderTypes.eyes(McuMod.id("textures/entity/shock_ring.png"));
	private static final Vec3 UP = new Vec3(0, 1, 0);
	/** Ticks a glow takes to come and to go. */
	private static final float COMES = 6, GOES = 8;
	private static final int BEAM = 0x5FE6FF, LIGHTNING = 0xBFD8FF, THREADS = 0x7FB4FF, VIOLET = 0xA66BFF, PALE_VIOLET = 0xD9BFFF;
	/** A band closes around whoever is pinned, and stays that long. */
	private static final int BANDS = 60;

	private static final Map<String, Effect> EFFECTS = new HashMap<>();

	private static final class Glow {
		final Shown shown;
		final int entity;
		final Vec3 at;
		final int rgb;
		final float since;
		float until;

		Glow(Shown shown, int entity, Vec3 at, int rgb, float since, float until) {
			this.shown = shown;
			this.entity = entity;
			this.at = at;
			this.rgb = rgb;
			this.since = since;
			this.until = until;
		}

		float strength(float now) {
			return Math.clamp((now - since) / COMES, 0f, 1f) * Math.clamp((until - now) / GOES, 0f, 1f);
		}
	}

	private record Bound(int entity, int rgb, long since) {
	}

	/** Something thrown that leaves a trail. */
	private static final class Trail {
		final int entity, rgb;
		final long since;
		Vec3 last;

		Trail(int entity, int rgb, long since) {
			this.entity = entity;
			this.rgb = rgb;
			this.since = since;
		}
	}

	private static final List<Glow> GLOWS = new ArrayList<>();
	private static final List<Bound> BOUND = new ArrayList<>();
	private static final List<Trail> TRAILS = new ArrayList<>();
	/** By player: until when their unibeam is wider, and when a shield took their repulsor. */
	private static final Map<Integer, Long> WIDE = new HashMap<>(), TAKEN = new HashMap<>();
	/** And whose shield, or suit. */
	private static final Map<Integer, Integer> TAKERS = new HashMap<>();
	/** Where on that suit, from the feet. */
	private static final Map<Integer, Vec3> TAKEN_AT = new HashMap<>();
	private static ClientLevel world;

	private ComboFx() {
	}

	public static void add(String combo, Effect effect) {
		EFFECTS.put(combo, effect);
	}

	public static void register() {
		OldWorld.forget(ComboFx::forget);
		ComboWires.register();
		add("overcharge", ComboFx::overcharge);
		add("gong", ComboFx::gong);
		add("fan", ComboFx::fan);
		add("springboard", ComboFx::springboard);
		add("thunder", ComboFx::thunder);
		add("vice", ComboFx::vice);
		add("double_hit", ComboFx::doubleHit);
		add("charged_web", ComboFx::chargedWeb);
		add("given_back", ComboFx::givenBack);
		add("passenger", ComboFx::passenger);
		add("assault", ComboFx::assault);
		ClientPlayNetworking.registerGlobalReceiver(SuitFed.TYPE, (fed, context) -> fed(context.client().level, fed));
		ClientPlayNetworking.registerGlobalReceiver(ComboReady.TYPE, (ready, context) -> ready(context.client().level, ready));
		ClientPlayNetworking.registerGlobalReceiver(ComboFired.TYPE, (fired, context) -> fired(context.client().level, fired));
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (!ForeignWorlds.isActing()) tick(level);
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null || mc.level != world || GLOWS.isEmpty() && BOUND.isEmpty() && ComboWires.isEmpty()) return;
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			draw(mc, context.submitNodeCollector(), context.poseStack(), context.levelState().cameraRenderState.pos, partial);
		});
	}

	/** What is shown to be ready right now, on that one or in all: for the scenes. */
	public static long glowing(Shown shown, Entity on) {
		Minecraft mc = Minecraft.getInstance();
		return mc.level == null ? 0 : GLOWS.stream().filter(g -> g.shown == shown && (on == null || g.entity == on.getId()) && g.until > mc.level.getGameTime()).count();
	}

	/** Threads that carry the lightning right now, and suits a blow still runs over: for the scenes. */
	public static int threads() {
		return ComboWires.threads();
	}

	public static int fedSuits() {
		return ComboWires.streaking();
	}

	// ------------------------------------------------------------------------------------------------ ready

	/** Forgets what was in another world. */
	private static void enter(ClientLevel level) {
		if (level == world) return;
		forget();
		world = level;
	}

	private static void forget() {
		world = null;
		GLOWS.clear();
		BOUND.clear();
		TRAILS.clear();
		WIDE.clear();
		TAKEN.clear();
		TAKERS.clear();
		TAKEN_AT.clear();
	}

	private static void ready(ClientLevel level, ComboReady ready) {
		if (level == null) return;
		enter(level);
		Shown shown = Shown.values()[ready.shown()];
		long now = level.getGameTime();
		// Told again: the same light goes on.
		for (Glow glow : GLOWS) {
			if (glow.shown == shown && glow.rgb == ready.rgb() && (ready.entity() >= 0 ? glow.entity == ready.entity() : glow.at.distanceToSqr(ready.at()) < 1) && glow.until - now >= GOES / 2) {
				glow.until = Math.max(glow.until, now + ready.ticks());
				return;
			}
		}
		GLOWS.add(new Glow(shown, ready.entity(), ready.at(), ready.rgb(), now, now + ready.ticks()));
	}

	private static void fired(ClientLevel level, ComboFired fired) {
		if (level == null) return;
		enter(level);
		float now = level.getGameTime();
		for (Glow glow : GLOWS) {
			boolean spent = glow.shown == Shown.GROUND ? fired.combo().equals("thunder") : glow.entity == fired.first() || glow.entity == fired.second() || fired.others().contains(glow.entity);
			if (spent) glow.until = Math.min(glow.until, now + GOES);
		}
		Effect effect = EFFECTS.get(fired.combo());
		if (effect == null || !(level.getEntity(fired.first()) instanceof Player first) || !(level.getEntity(fired.second()) instanceof Player second)) return;
		List<Entity> others = new ArrayList<>();
		for (int id : fired.others()) if (level.getEntity(id) != null) others.add(level.getEntity(id));
		if (fired.combo().equals("double_hit") && fired.others().size() > 1) TRAILS.add(new Trail(fired.others().getLast(), fired.rgb(), level.getGameTime())); // not there yet
		effect.play(level, first, second, others, fired.rgb());
	}

	private static void draw(Minecraft mc, SubmitNodeCollector out, PoseStack pose, Vec3 camera, float partial) {
		float now = world.getGameTime() + partial;
		boolean inside = mc.options.getCameraType().isFirstPerson();
		GLOWS.removeIf(g -> now >= g.until);
		for (Glow g : GLOWS) {
			float strength = g.strength(now) * (0.85f + 0.15f * (float) Math.sin(now * 0.25));
			Entity on = g.entity < 0 ? null : world.getEntity(g.entity);
			if (g.entity >= 0 && on == null) continue;
			boolean own = inside && on == mc.getCameraEntity();
			if (g.shown == Shown.SHIELD) {
				if (!(on instanceof Player bearer)) continue;
				Vec3 at = Shields.front(bearer, bearer.getPosition(partial)).subtract(camera), look = bearer.getViewVector(partial);
				// Behind one's own shield it must not be in the way.
				RuneDisc.submit(out, pose, HALO, at.add(look.scale(0.12)), look, 0.85, 0, RuneDisc.argb(g.rgb, strength * (own ? 0.25f : 0.8f)));
				if (!own) RuneDisc.submit(out, pose, RING, at.add(look.scale(0.16)), look, 0.75, now * 0.05, RuneDisc.argb(g.rgb, strength));
				continue;
			}
			Vec3 feet = (on == null ? g.at : on.getPosition(partial)).add(0, 0.08, 0).subtract(camera);
			double wide = on == null ? 1.6 : on.getBbWidth() * 1.3 + 0.2;
			RuneDisc.submit(out, pose, RING, feet, UP, wide, now * 0.05, RuneDisc.argb(g.rgb, strength));
			RuneDisc.submit(out, pose, HALO, feet, UP, wide * 1.3, 0, RuneDisc.argb(g.rgb, strength * 0.5f));
			if (on == null || own) continue;
			Vec3 middle = feet.add(0, on.getBbHeight() * 0.5, 0);
			RuneDisc.submit(out, pose, HALO, middle, middle.scale(-1).normalize(), on.getBbHeight() * 0.75, 0, RuneDisc.argb(g.rgb, strength * 0.55f));
		}
		BOUND.removeIf(b -> now >= b.since + BANDS);
		for (Bound b : BOUND) {
			Entity on = world.getEntity(b.entity);
			if (on == null) continue;
			float age = now - b.since, closes = Math.clamp(age / COMES, 0f, 1f), strength = closes * Math.clamp((BANDS - age) / GOES, 0f, 1f);
			for (int i = 0; i < 3; i++) {
				Vec3 at = on.getPosition(partial).add(0, on.getBbHeight() * (0.2 + 0.3 * i), 0).subtract(camera);
				Vec3 tilt = new Vec3(Math.sin(i * 2.1) * 0.25, 1, Math.cos(i * 2.1) * 0.25).normalize();
				RuneDisc.submit(out, pose, RING, at, tilt, on.getBbWidth() * (2.4 - 1.5 * closes), age * (i % 2 == 0 ? 0.08 : -0.08), RuneDisc.argb(b.rgb, strength));
			}
		}
		ComboWires.draw(world, out, pose, camera, partial, inside, mc.getCameraEntity());
	}

	// ------------------------------------------------------------------------------------------------ what lasts

	private static void tick(ClientLevel level) {
		if (level != Minecraft.getInstance().level) return;
		enter(level);
		long now = level.getGameTime();
		for (Player player : level.players()) {
			Fan.Rays rays = Fan.rays(player);
			if (rays != null && level.getEntity(rays.bearer()) instanceof Player bearer) spread(level, bearer, entities(level, rays.targets()), 0.16f, 3);
		}
		WIDE.entrySet().removeIf(wide -> now >= wide.getValue() || !(level.getEntity(wide.getKey()) instanceof Player player) || !isFiring(player));
		WIDE.keySet().forEach(id -> {
			Player player = (Player) level.getEntity(id);
			Vec3 chest = player.position().add(0, player.getBbHeight() * 0.72, 0).add(player.getLookAngle().scale(0.35)), end = Artillery.beamEnd(player);
			BeamRenderer.add(chest, end, LIGHTNING, 0.95f, 3);
			if (now % 2 == 0) jagged(level, chest, end, 0.7, LIGHTNING, 0.06f, 4, 0);
			if (now % 4 == 0) CastFxHandler.impact(level, end, LIGHTNING, 10);
		});
		for (Iterator<Trail> it = TRAILS.iterator(); it.hasNext(); ) {
			Trail trail = it.next();
			Entity thrown = level.getEntity(trail.entity);
			if (thrown == null) {
				if (trail.last != null || now - trail.since > 20) it.remove();
				continue;
			}
			Vec3 at = thrown.getBoundingBox().getCenter();
			if (trail.last != null) BeamRenderer.add(trail.last, at, trail.rgb, 0.13f, 8);
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 0, 0, 0);
			trail.last = at;
			if (now - trail.since > 60) it.remove();
		}
	}

	private static boolean isFiring(Player player) {
		return player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(IronManAbilities.UNIBEAM.toString());
	}

	private static List<Entity> entities(ClientLevel level, List<Integer> ids) {
		return ids.stream().map(level::getEntity).filter(e -> e != null).toList();
	}

	/** Where the repulsor this player has just fired stops: at the shield or the suit that took it, else at {@code end}. */
	static Vec3 stops(Player shooter, Vec3 end) {
		Long taken = TAKEN.remove(shooter.getId());
		Vec3 on = TAKEN_AT.remove(shooter.getId());
		if (taken == null || shooter.level().getGameTime() - taken > 2 || !(shooter.level().getEntity(TAKERS.getOrDefault(shooter.getId(), -1)) instanceof Player taker)) return end;
		return on == null ? Shields.front(taker) : taker.position().add(on);
	}

	// ------------------------------------------------------------------------------------------------ going off

	/** Lightning from one place to another: never the straight way. */
	private static void jagged(ClientLevel level, Vec3 from, Vec3 to, double strays, int rgb, float width, int life, int delay) {
		RandomSource random = level.getRandom();
		int steps = Math.max(2, (int) (from.distanceTo(to) / 1.6));
		Vec3 last = from;
		for (int i = 1; i <= steps; i++) {
			Vec3 next = i == steps ? to : from.lerp(to, i / (double) steps).add((random.nextDouble() - 0.5) * strays, (random.nextDouble() - 0.5) * strays, (random.nextDouble() - 0.5) * strays);
			BeamRenderer.later(delay, last, next, rgb, width, life);
			last = next;
		}
	}

	private static void overcharge(ClientLevel level, Player thor, Player iron, List<Entity> others, int rgb) {
		CastFxHandler.sound(level, iron, McuSounds.LIGHTNING, 0.8f, 1.3f);
		CastFxHandler.ring(level, iron, ParticleTypes.ELECTRIC_SPARK, 24, 0.3);
		if (isFiring(iron)) {
			WIDE.put(iron.getId(), level.getGameTime() + Overcharge.BEAM_TICKS);
			return;
		}
		Vec3 palm = OwnWeapons.hand(iron, ChannelFx.hand(iron, 0.8)), end = Combat.lookEnd(iron, IronManAbilities.REPULSOR_RANGE);
		BeamRenderer.add(palm, end, BEAM, 0.5f, 9);
		for (int i = 0; i < 3; i++) jagged(level, palm, end, 1.4, rgb, 0.07f, 6 + 2 * i, i);
		BeamRenderer.glow(palm, rgb, 0.8f, 9);
		DynamicLights.flash(palm, 15, 8);
		CastFxHandler.impact(level, end, rgb, 30);
	}

	private static void gong(ClientLevel level, Player bearer, Player thor, List<Entity> others, int rgb) {
		Vec3 at = Shields.front(bearer), ground = bearer.position().add(0, 0.3, 0);
		MysticFx.shock(at, bearer.getLookAngle(), rgb, 0.4, 2.6, 10);
		MysticFx.shock(ground, UP, rgb, 0.8, Gong.RADIUS, 16);
		MysticFx.shock(at, UP, 0xFFFFFF, 0.5, Gong.RADIUS * 0.8, 12);
		CastFxHandler.ring(level, bearer, ParticleTypes.CLOUD, 40, 0.5);
		CastFxHandler.ring(level, bearer, ParticleTypes.ELECTRIC_SPARK, 30, 0.6);
		BeamRenderer.glow(at, LIGHTNING, 1.4f, 8);
		DynamicLights.flash(at, 15, 10);
		CastFxHandler.sound(level, bearer, SoundEvents.BELL_BLOCK, 2f, 0.5f);
		CastFxHandler.sound(level, bearer, SoundEvents.BELL_RESONATE, 1f, 0.8f);
		CastFxHandler.sound(level, bearer, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2f, 0.7f);
	}

	/** From the shield to each of them, or straight on, spread out, when there is nobody. */
	private static void spread(ClientLevel level, Player bearer, List<Entity> targets, float width, int life) {
		Vec3 at = Shields.front(bearer);
		if (!targets.isEmpty()) {
			for (Entity target : targets) {
				Vec3 to = target.getBoundingBox().getCenter();
				BeamRenderer.add(at, to, BEAM, width, life);
				if (level.getGameTime() % 3 == 0) CastFxHandler.impact(level, to, BEAM, 4);
			}
			return;
		}
		Vec3 look = bearer.getLookAngle();
		for (int i = -2; i <= 2; i++) BeamRenderer.add(at, at.add(look.yRot((float) Math.toRadians(i * 22)).scale(Fan.REACH * 0.6)), BEAM, width, life);
	}

	private static void fan(ClientLevel level, Player bearer, Player iron, List<Entity> others, int rgb) {
		Vec3 at = Shields.front(bearer);
		MysticFx.shock(at, bearer.getLookAngle(), BEAM, 0.3, 1.8, 9);
		BeamRenderer.glow(at, BEAM, 1.1f, 9);
		DynamicLights.flash(at, 15, 8);
		CastFxHandler.sound(level, bearer, McuSounds.SHIELD_BOUNCE, 1.2f, 1.2f);
		if (isFiring(iron)) return; // drawn as long as it lasts
		TAKEN.put(iron.getId(), level.getGameTime());
		TAKERS.put(iron.getId(), bearer.getId());
		spread(level, bearer, others, 0.18f, 9);
		others.forEach(e -> CastFxHandler.impact(level, e.getBoundingBox().getCenter(), BEAM, 12));
	}

	private static void springboard(ClientLevel level, Player bearer, Player jumper, List<Entity> others, int rgb) {
		Vec3 at = Shields.front(bearer);
		MysticFx.shock(at, UP, rgb, 0.3, 2.2, 10);
		for (int i = 0; i < 24; i++) level.addParticle(ParticleTypes.CLOUD, jumper.getRandomX(0.8), jumper.getY() + 0.1, jumper.getRandomZ(0.8), 0, 0.15 + 0.03 * i, 0);
		BeamRenderer.glow(at, rgb, 0.9f, 8);
		CastFxHandler.sound(level, bearer, McuSounds.SHIELD_BOUNCE, 1.2f, 0.7f);
		CastFxHandler.sound(level, jumper, SoundEvents.WIND_CHARGE_BURST.value(), 1f, 0.9f);
	}

	private static void thunder(ClientLevel level, Player thor, Player hulk, List<Entity> chain, int rgb) {
		Vec3 last = ChannelFx.hand(hulk, 1.2);
		int delay = 0;
		for (Entity next : chain) {
			Vec3 to = next.getBoundingBox().getCenter();
			for (int i = 0; i < 2; i++) jagged(level, last, to, 1.1, rgb, i == 0 ? 0.16f : 0.07f, 9, delay);
			CastFxHandler.impact(level, to, rgb, 14);
			last = to;
			delay++;
		}
		DynamicLights.flash(last, 15, 10);
		BeamRenderer.glow(ChannelFx.hand(hulk, 1.2), rgb, 1.2f, 8);
		CastFxHandler.sound(level, hulk, McuSounds.LIGHTNING, 1.4f, 0.9f);
		CastFxHandler.sound(level, hulk, SoundEvents.TRIDENT_THUNDER.value(), 0.8f, 1.2f);
	}

	private static void vice(ClientLevel level, Player mystic, Player hulk, List<Entity> caught, int rgb) {
		for (Entity e : caught) {
			BOUND.add(new Bound(e.getId(), MysticFx.AMBER, level.getGameTime()));
			CastFxHandler.ring(level, e, ParticleTypes.CLOUD, 24, 0.3);
			CastFxHandler.impact(level, e.getBoundingBox().getCenter(), MysticFx.AMBER, 20);
			CastFxHandler.sound(level, e, SoundEvents.CHAIN_PLACE, 1.4f, 0.6f);
			CastFxHandler.sound(level, e, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1f, 0.5f);
		}
	}

	private static void doubleHit(ClientLevel level, Player agent, Player thrower, List<Entity> others, int rgb) {
		if (others.isEmpty()) return;
		Vec3 at = others.getFirst().getBoundingBox().getCenter();
		jagged(level, at.add(0, others.getFirst().getBbHeight() * 0.5, 0), at.subtract(0, others.getFirst().getBbHeight() * 0.5, 0), 0.8, rgb, 0.08f, 8, 0);
		MysticFx.shock(at, thrower.position().subtract(at).horizontal().normalize(), rgb, 1.6, 0.5, 10);
		CastFxHandler.sound(level, thrower, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8f, 1.3f);
	}

	/** From the one it came down on to each of the others in turn, along the threads. */
	private static void chargedWeb(ClientLevel level, Player spider, Player thor, List<Entity> chain, int rgb) {
		if (chain.isEmpty()) return;
		Vec3 struck = chain.getFirst().getBoundingBox().getCenter();
		CastFxHandler.impact(level, struck, THREADS, 24);
		for (int i = 0; i < chain.size(); i++) {
			Entity e = chain.get(i);
			int delay = i * ComboWires.RUNS;
			if (i > 0) ComboWires.thread(level, chain.get(i - 1), e, THREADS, delay - ComboWires.RUNS);
			// The web around them crackles as long as they cannot move.
			ComboWires.crackle(level, e, THREADS, delay);
			for (int k = 0; k < 10; k++) level.addParticle(ParticleTypes.ELECTRIC_SPARK, e.getRandomX(0.8), e.getRandomY(), e.getRandomZ(0.8), 0, 0.05, 0);
			CastFxHandler.sound(level, e, SoundEvents.TRIDENT_HIT, 0.5f, 1.7f);
		}
		DynamicLights.flash(struck, 15, 12);
		CastFxHandler.sound(level, thor, McuSounds.LIGHTNING, 1.1f, 1.4f);
	}

	/** What a friend gives runs over the suit from there. */
	private static void fed(ClientLevel level, SuitFed fed) {
		if (level == null || !(level.getEntity(fed.panther()) instanceof Player panther)) return;
		enter(level);
		Vec3 at = panther.position().add(fed.at());
		ComboWires.streaks(level, panther, fed.at(), VIOLET);
		BeamRenderer.glow(at, VIOLET, 0.55f, 7);
		DynamicLights.flash(at, 10, 6);
		CastFxHandler.sound(level, panther, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 0.7f);
		if (!fed.beam()) return;
		TAKEN.put(fed.by(), level.getGameTime());
		TAKERS.put(fed.by(), fed.panther());
		TAKEN_AT.put(fed.by(), fed.at());
	}

	/** Over his own burst: further out, and with the colour of whoever fed it. */
	private static void givenBack(ClientLevel level, Player friend, Player panther, List<Entity> others, int rgb) {
		Vec3 feet = panther.position(), chest = feet.add(0, 1.1, 0);
		MysticFx.shock(feet.add(0, 0.14, 0), UP, VIOLET, 1.2, GivenBack.RADIUS, 18);
		MysticFx.shock(feet.add(0, 0.3, 0), UP, rgb, 0.8, GivenBack.RADIUS * 0.82, 15);
		MysticFx.shock(chest, UP, PALE_VIOLET, 0.6, GivenBack.RADIUS * 0.6, 12);
		RandomSource random = level.getRandom();
		for (int i = 0; i < 16; i++) {
			double a = i * Math.PI * 2 / 16 + random.nextDouble() * 0.4, far = 2.2 + 2.4 * random.nextDouble();
			jagged(level, chest, feet.add(Math.cos(a) * far, 0.1 + random.nextDouble() * 1.4, Math.sin(a) * far), 0.8, i % 3 == 0 ? PALE_VIOLET : VIOLET, 0.04f, 7, i % 3);
		}
		CastFxHandler.ring(level, panther, ParticleTypes.CLOUD, 48, 0.75);
		BeamRenderer.glow(chest, VIOLET, 2.2f, 9);
		DynamicLights.flash(chest, 15, 14);
		others.forEach(e -> CastFxHandler.impact(level, e.getBoundingBox().getCenter(), VIOLET, 8));
		CastFxHandler.sound(level, panther, SoundEvents.WARDEN_SONIC_BOOM, 1f, 0.8f);
		CastFxHandler.sound(level, panther, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1f, 0.8f);
	}

	/** He comes down from the height of a flight with his own weight again. */
	private static void passenger(ClientLevel level, Player iron, Player ant, List<Entity> others, int rgb) {
		Vec3 feet = ant.position().add(0, 0.12, 0);
		MysticFx.shock(feet, UP, rgb, 0.6, Passenger.RADIUS, 15);
		MysticFx.shock(feet.add(0, 0.15, 0), UP, 0xFFFFFF, 0.4, Passenger.RADIUS * 0.7, 11);
		BlockState ground = level.getBlockState(BlockPos.containing(ant.position().subtract(0, 0.5, 0)));
		RandomSource random = level.getRandom();
		if (!ground.isAir()) for (int i = 0; i < 90; i++) {
			double a = random.nextDouble() * Math.PI * 2, r = 0.5 + random.nextDouble() * Passenger.RADIUS * 0.8;
			level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), feet.x + Math.cos(a) * r, feet.y + 0.1, feet.z + Math.sin(a) * r, Math.cos(a) * 0.1, 0.3 + random.nextDouble() * 0.3, Math.sin(a) * 0.1);
		}
		CastFxHandler.ring(level, ant, ParticleTypes.CLOUD, 44, 0.6);
		CastFxHandler.ring(level, ant, ParticleTypes.CAMPFIRE_COSY_SMOKE, 16, 0.12);
		BeamRenderer.glow(feet, rgb, 1.6f, 8);
		DynamicLights.flash(feet.add(0, 1, 0), 15, 10);
		CastFxHandler.sound(level, ant, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4f, 0.6f);
		CastFxHandler.sound(level, ant, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 0.7f);
	}

	private static void assault(ClientLevel level, Player first, Player second, List<Entity> others, int rgb) {
		for (Entity e : others) {
			Vec3 at = e.getBoundingBox().getCenter(), way = second.getEyePosition().subtract(at).horizontal().normalize();
			Vec3 side = way.cross(UP).scale(0.9);
			for (int i = -1; i <= 1; i += 2) BeamRenderer.add(at.add(side.scale(i)).add(0, 0.8, 0), at.subtract(side.scale(i)).subtract(0, 0.8, 0), rgb, 0.09f, 8);
			MysticFx.shock(at, way, rgb, 0.3, 1.4, 9);
			CastFxHandler.impact(level, at, rgb, 10);
			CastFxHandler.sound(level, e, SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.8f);
			CastFxHandler.sound(level, e, SoundEvents.PLAYER_ATTACK_STRONG, 1f, 0.7f);
		}
	}
}
