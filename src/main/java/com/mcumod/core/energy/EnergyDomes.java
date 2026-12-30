package com.mcumod.core.energy;

import com.mcumod.McuMod;
import com.mcumod.core.entity.ReturningWeapon;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Domes of energy over places. Each kind of threat is stopped in one place: what flies and what walks here, at the start of a tick, before
 * either has moved; beams by {@link #clip}; explosions by {@link #shelters}. What comes from inside goes out freely, and what a
 * {@link DomeGuard} of it shoots comes in as freely.
 */
public final class EnergyDomes {

	/** Saved with the level, and synced: a client hides and draws them by itself. */
	public static final AttachmentType<List<EnergyDome>> DOMES = AttachmentRegistry.create(McuMod.id("energy_domes"),
			b -> b.persistent(EnergyDome.CODEC.listOf()).syncWith(EnergyDome.LIST_STREAM, AttachmentSyncPredicate.all()));
	/** What a dome loses to what does not come through. */
	private static final float SHOT = 6, PUSH = 1, BEAM = 3, BLAST = 9;
	private static final double SEEN = 160;

	/** Too much brought a dome down. */
	@FunctionalInterface
	public interface Fell {
		void fell(ServerLevel level, EnergyDome dome);
	}

	public static final Event<Fell> FELL = EventFactory.createArrayBacked(Fell.class, all -> (level, dome) -> {
		for (Fell one : all) one.fell(level, dome);
	});

	/** What may have to be stopped, and whether it was inside when last looked at. */
	private static final Map<ServerLevel, Map<Entity, Vec3>> WATCHED = new WeakHashMap<>();

	private EnergyDomes() {
	}

	static void register() {
		DomeGaps.register();
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (stoppable(entity)) WATCHED.computeIfAbsent(level, l -> new java.util.LinkedHashMap<>()).put(entity, entity.position());
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			Map<Entity, Vec3> watched = WATCHED.get(level);
			if (watched != null) watched.remove(entity);
		});
		ServerTickEvents.START_LEVEL_TICK.register(EnergyDomes::tick);
	}

	private static boolean stoppable(Entity entity) {
		return entity instanceof Mob && entity instanceof Enemy
				|| entity instanceof Projectile && !(entity instanceof ThrownEnderpearl || entity instanceof FishingHook || entity instanceof FireworkRocketEntity);
	}

	public static List<EnergyDome> all(Level level) {
		List<EnergyDome> domes = level.getAttached(DOMES);
		return domes == null ? List.of() : domes;
	}

	/** The one fed by this source, or null. */
	public static EnergyDome of(Level level, BlockPos source) {
		for (EnergyDome dome : all(level)) if (dome.source().equals(source)) return dome;
		return null;
	}

	/** The one, standing, that covers this place, or null. */
	public static EnergyDome covering(Level level, Vec3 at) {
		for (EnergyDome dome : all(level)) if (dome.up(level.getGameTime()) && dome.sphere().holds(at)) return dome;
		return null;
	}

	/** Puts a dome over a place, instead of the one with the same source if there was one. */
	public static void raise(ServerLevel level, EnergyDome dome) {
		// While there is no dome nobody looks where they are: whoever is inside when it closes stays free.
		Map<Entity, Vec3> watched = WATCHED.get(level);
		if (watched != null) watched.replaceAll((entity, last) -> dome.sphere().holds(entity.position()) ? entity.position() : last);
		List<EnergyDome> domes = new ArrayList<>(all(level));
		domes.removeIf(other -> other.source().equals(dome.source()));
		domes.add(dome);
		level.setAttached(DOMES, List.copyOf(domes));
	}

	/** Gone for good, without a show. */
	public static void remove(ServerLevel level, BlockPos source) {
		List<EnergyDome> domes = new ArrayList<>(all(level));
		if (domes.removeIf(other -> other.source().equals(source))) level.setAttached(DOMES, List.copyOf(domes));
	}

	/** Switches it on or off. @return whether that changed anything */
	public static boolean power(ServerLevel level, BlockPos source, boolean on) {
		EnergyDome dome = of(level, source);
		if (dome == null || dome.powered() == on) return false;
		change(level, dome, d -> d.power(level.getGameTime(), on));
		Vec3 top = dome.centre().add(0, dome.radius(), 0);
		for (ServerPlayer player : PlayerLookup.around(level, dome.centre(), SEEN)) {
			player.level().playSound(null, player.getX(), Math.min(top.y, player.getY() + 12), player.getZ(), on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.4f, 0.6f);
		}
		return true;
	}

	private static void change(ServerLevel level, EnergyDome dome, UnaryOperator<EnergyDome> how) {
		EnergyDome after = how.apply(dome);
		if (after == dome) return;
		List<EnergyDome> domes = new ArrayList<>(all(level));
		domes.replaceAll(d -> d.source().equals(dome.source()) ? after : d);
		level.setAttached(DOMES, List.copyOf(domes));
	}

	/** A wave starts there, for whoever may see it. It costs nothing. */
	public static void ripple(ServerLevel level, Vec3 at, float strength) {
		EnergyRipplePayload payload = new EnergyRipplePayload(-1, at, strength);
		for (ServerPlayer player : PlayerLookup.around(level, at, SEEN)) ServerPlayNetworking.send(player, payload);
	}

	/** Says how much it has left, for whoever counts that themselves. */
	public static void refill(ServerLevel level, BlockPos source, EnergyReserve reserve) {
		EnergyDome dome = of(level, source);
		if (dome != null && !dome.reserve().equals(reserve)) change(level, dome, d -> new EnergyDome(d.source(), d.centre(), d.radius(), d.core(), d.ground(), d.colour(), d.rules(), reserve, d.powered(), d.since()));
	}

	/** Something struck it there. */
	public static void strike(ServerLevel level, EnergyDome dome, Vec3 at, float cost) {
		EnergyDome now = of(level, dome.source());
		if (now == null) return;
		change(level, now, d -> d.struck(level.getGameTime(), cost));
		EnergyDome after = of(level, dome.source());
		ripple(level, at, Math.clamp(cost / 8, 0.25f, 3));
		level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, Math.min(2.5f, 0.6f + cost / 12), 0.7f);
		if (after != null && now.up(level.getGameTime()) && !after.up(level.getGameTime())) {
			level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 4f, 0.5f);
			FELL.invoker().fell(level, after);
		}
	}

	private static void tick(ServerLevel level) {
		Map<Entity, Vec3> watched = WATCHED.get(level);
		if (watched == null || watched.isEmpty()) return;
		List<EnergyDome> domes = all(level);
		if (domes.isEmpty()) return;
		long now = level.getGameTime();
		for (Map.Entry<Entity, Vec3> each : List.copyOf(watched.entrySet())) {
			Entity entity = each.getKey();
			if (entity.isRemoved()) continue;
			for (EnergyDome dome : domes) if (dome.up(now)) {
				if (entity instanceof Projectile shot) shot(level, dome, shot, each.getValue());
				else walker(level, dome, entity, each.getValue(), now);
			}
			if (!entity.isRemoved()) watched.replace(entity, entity.position());
		}
	}

	/** @param last where it was a tick ago, or where it left from */
	private static void shot(ServerLevel level, EnergyDome dome, Projectile shot, Vec3 last) {
		if (shot.getOwner() instanceof DomeGuard one && one.guards(dome)) return;
		EnergySphere sphere = dome.sphere();
		Vec3 here = shot.position(), to = here.add(shot.getDeltaMovement());
		if (sphere.beyond(here) > shot.getDeltaMovement().length() + 1 && sphere.beyond(last) > 0) return;
		boolean through = !sphere.holds(last) && sphere.holds(here);
		Vec3 entry = through ? sphere.entry(last, here) : sphere.entry(here, to);
		if (entry == null || DomeGaps.lets(level, dome, entry)) return;
		if (shot instanceof ReturningWeapon weapon) {
			Entity owner = shot.getOwner();
			if (weapon.isReturning() || owner != null && sphere.holds(owner.position())) return;
			strike(level, dome, entry, SHOT);
			weapon.comeBack();
			return;
		}
		boolean fast = shot.getDeltaMovement().lengthSqr() > 0.09;
		if (fast) strike(level, dome, entry, SHOT);
		if (shot instanceof AbstractArrow) {
			Vec3 out = sphere.surface(entry, 0.3);
			shot.setPos(out);
			shot.setDeltaMovement(sphere.bounce(entry, shot.getDeltaMovement(), 0.18).add(sphere.outwards(entry).scale(0.05)));
			shot.needsSync = true;
		} else shot.discard();
	}

	private static void walker(ServerLevel level, EnergyDome dome, Entity walker, Vec3 last, long now) {
		if (walker.isPassenger()) return;
		EnergySphere sphere = dome.sphere();
		Vec3 here = walker.position();
		if (sphere.holds(last) || sphere.beyond(here) > 0.4 || DomeGaps.lets(level, dome, here)) return;
		Vec3 out = sphere.surface(here, 0.6);
		// Along the ground: pushed up in the air it would walk on the dome.
		Vec3 flat = new Vec3(here.x - sphere.centre().x, 0, here.z - sphere.centre().z);
		if (flat.lengthSqr() > 1) {
			double wide = Math.sqrt(Math.max(1, (sphere.radius() + 0.6) * (sphere.radius() + 0.6) - (here.y - sphere.centre().y) * (here.y - sphere.centre().y)));
			Vec3 level0 = flat.normalize().scale(wide);
			out = new Vec3(sphere.centre().x + level0.x, here.y, sphere.centre().z + level0.z);
			if (!level.noCollision(walker, walker.getBoundingBox().move(out.subtract(here)))) out = sphere.holds(last) ? here : last;
		}
		walker.teleportTo(out.x, out.y, out.z);
		Vec3 away = sphere.outwards(out);
		walker.setDeltaMovement(away.x * 0.35, 0.15, away.z * 0.35);
		walker.syncVelocity = true;
		if (walker instanceof Mob mob) mob.getNavigation().stop();
		if ((now + walker.getId()) % 10 == 0 && !(walker instanceof Besieger one && one.isCounted())) strike(level, dome, sphere.surface(here.add(0, walker.getBbHeight() / 2, 0), 0), PUSH);
	}

	/** Where a look or a beam from one place to another stops because of a dome: {@code to} if nothing is in the way. */
	public static Vec3 clip(Level level, Vec3 from, Vec3 to) {
		List<EnergyDome> domes = all(level);
		for (EnergyDome dome : domes) {
			if (!dome.up(level.getGameTime())) continue;
			Vec3 entry = dome.sphere().entry(from, to);
			if (entry != null && !DomeGaps.lets(level, dome, entry)) to = entry;
		}
		return to;
	}

	/** A beam ended there: if that is on a dome, it feels it. */
	public static void burnt(ServerLevel level, Vec3 from, Vec3 end) {
		for (EnergyDome dome : all(level)) {
			if (dome.up(level.getGameTime()) && Math.abs(dome.sphere().beyond(end)) < 0.05 && !dome.sphere().holds(from.lerp(end, 0.9))) {
				strike(level, dome, end, BEAM);
				return;
			}
		}
	}

	/** Whether a dome keeps what bursts in one place from reaching the other. */
	public static boolean shelters(Level level, Vec3 burst, Vec3 other) {
		for (EnergyDome dome : all(level)) if (dome.up(level.getGameTime()) && dome.sphere().separates(burst, other)) return true;
		return false;
	}

	/** Something burst there: the domes it reaches from outside pay for it. */
	public static void blast(ServerLevel level, Vec3 at, float radius) {
		for (EnergyDome dome : all(level)) {
			double beyond = dome.sphere().beyond(at);
			if (dome.up(level.getGameTime()) && beyond > 0 && beyond < radius * 2) strike(level, dome, dome.sphere().surface(at, 0), BLAST * radius);
		}
	}
}
