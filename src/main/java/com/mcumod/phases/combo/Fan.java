package com.mcumod.phases.combo;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.combo.Deed;
import com.mcumod.core.combo.Deed.Way;
import com.mcumod.core.combo.Relay;
import com.mcumod.core.combo.Relay.Link;
import com.mcumod.core.combo.Relay.Step;
import com.mcumod.core.combo.TeamCombo;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.Artillery;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A repulsor or the unibeam on the shield a friend holds up: the beam leaves it as a fan, on whoever is in front of it. */
public final class Fan implements ComboEffect {

	/** A unibeam that goes through a shield. On the shooter, for as long as it does. @param bearer of the shield; @param targets whom it goes to from there */
	public record Rays(int bearer, List<Integer> targets) {

		static final StreamCodec<ByteBuf, Rays> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Rays::bearer, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Rays::targets, Rays::new);
	}

	private static final AttachmentType<Rays> RAYS = AttachmentRegistry.create(McuMod.id("combo_fan"), b -> b.syncWith(Rays.CODEC, AttachmentSyncPredicate.all()));

	/** Of the fan: how far, how wide on each side, and to how many. */
	public static final double REACH = 16, SPREAD = 60;
	private static final int MOST = 5;
	private static final float SHOT = 8, BEAM = 2.5f;
	/** The unibeam goes on through it for that long. */
	private static final int LASTS = 100;
	private static final double RANGE = 24;

	private record Held(UUID bearer, long until) {
	}

	private static final Map<UUID, Held> HELD = new HashMap<>();
	private static final String REPULSOR = IronManAbilities.REPULSOR.toString(), UNIBEAM = IronManAbilities.UNIBEAM.toString();

	private final TeamCombo combo = new Relay("fan", Step.of(Way.STANDS, TeamCombos.GUARD), Step.of(Way.HIT, REPULSOR, UNIBEAM), Link.TO_FIRST);

	@Override
	public TeamCombo combo() {
		return combo;
	}

	@Override
	public Shown shown() {
		return Shown.SHIELD;
	}

	@Override
	public boolean offers(ServerPlayer first, ServerPlayer ally, Deed deed) {
		return Overcharge.canTake(ally) && ally.distanceToSqr(first) < RANGE * RANGE;
	}

	/** Asked by the beam before it burns anybody. @return whether a shield took it: nobody else is on its way */
	public static boolean takes(ServerPlayer shooter, AbilityId ability) {
		boolean held = ability.equals(IronManAbilities.UNIBEAM), through = held && Artillery.pierces(shooter);
		Vec3 end = through ? Combat.lookThrough(shooter, IronManAbilities.UNIBEAM_RANGE) : Combat.lookEnd(shooter, held ? IronManAbilities.UNIBEAM_RANGE : IronManAbilities.REPULSOR_RANGE);
		ServerPlayer bearer = bearer(shooter, end, held ? 0.5 : 0.3);
		// A repulsor stops at the first one it meets.
		if (bearer != null && !held && Combat.alongBeam(shooter, end, 0.3).stream().anyMatch(e -> e != bearer && e.distanceToSqr(shooter) < bearer.distanceToSqr(shooter))) return false;
		Held on = HELD.get(shooter.getUUID());
		if (held && on != null) {
			if (bearer != null && bearer.getUUID().equals(on.bearer) && TeamCombos.time(shooter) <= on.until) {
				TeamCombos.quietly(() -> burn(shooter, bearer, BEAM));
				return true;
			}
			shooter.removeAttached(RAYS);
		}
		return bearer != null && TeamCombos.onShield(shooter, Way.HIT, ability.toString(), bearer, null);
	}

	/** The nearest friend on that line whose shield is up, and turned to it. */
	private static ServerPlayer bearer(ServerPlayer shooter, Vec3 end, double width) {
		Vec3 eye = shooter.getEyePosition();
		ServerPlayer nearest = null;
		for (ServerPlayer player : shooter.level().players()) {
			if (player == shooter || !Shields.faces(player, eye) || !TeamCombos.partners(shooter, player)) continue;
			AABB box = player.getBoundingBox().inflate(width);
			if (!box.contains(eye) && box.clip(eye, end).isEmpty()) continue;
			if (nearest == null || player.distanceToSqr(shooter) < nearest.distanceToSqr(shooter)) nearest = player;
		}
		return nearest;
	}

	@Override
	public List<LivingEntity> go(Moment moment) {
		ServerPlayer shooter = moment.second(), bearer = moment.first();
		boolean held = moment.done().what().equals(UNIBEAM);
		if (held) HELD.put(shooter.getUUID(), new Held(bearer.getUUID(), TeamCombos.time(shooter) + LASTS));
		return burn(shooter, bearer, held ? BEAM : SHOT);
	}

	private static List<LivingEntity> burn(ServerPlayer shooter, ServerPlayer bearer, float damage) {
		List<LivingEntity> targets = Combat.inCone(bearer, REACH, SPREAD).stream().filter(e -> Blows.isFoe(shooter, bearer, e)).limit(MOST).toList();
		for (LivingEntity e : targets) {
			Blows.strike(shooter, e, HeroPowers.damage(shooter, IronManAbilities.PATH, damage));
			Blows.push(e, e.position().subtract(bearer.position()), damage * 0.06, 0.02);
		}
		if (HELD.containsKey(shooter.getUUID()) && Overcharge.isFiring(shooter)) {
			Rays rays = new Rays(bearer.getId(), targets.stream().map(Entity::getId).toList());
			if (!rays.equals(shooter.getAttached(RAYS))) shooter.setAttached(RAYS, rays);
		}
		return targets;
	}

	/** What becomes of the unibeam of that player, or null when no shield is on its way. The same for everybody. */
	public static Rays rays(Player shooter) {
		return shooter.getAttached(RAYS);
	}

	/** Where the unibeam of that player stops then, or null. */
	public static Vec3 end(Player shooter) {
		Rays rays = rays(shooter);
		return rays != null && shooter.level().getEntity(rays.bearer) instanceof Player bearer ? Shields.front(bearer) : null;
	}

	@Override
	public void tick(MinecraftServer server) {
		HELD.keySet().removeIf(id -> {
			ServerPlayer shooter = server.getPlayerList().getPlayer(id);
			if (shooter != null && Overcharge.isFiring(shooter)) return false;
			if (shooter != null) shooter.removeAttached(RAYS);
			return true;
		});
	}

	@Override
	public void clear() {
		HELD.clear();
	}
}
