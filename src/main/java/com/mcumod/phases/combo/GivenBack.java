package com.mcumod.phases.combo;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.combo.Deed;
import com.mcumod.core.combo.Deed.Way;
import com.mcumod.core.combo.Relay;
import com.mcumod.core.combo.Relay.Link;
import com.mcumod.core.combo.Relay.Step;
import com.mcumod.core.combo.TeamCombo;
import com.mcumod.core.combo.TeamComboTracker;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.entity.ThrownMjolnir;
import com.mcumod.phases.phase1.entity.ThrownShield;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A friend strikes the Black Panther: his suit keeps the blow, which does not hurt him, and he lets it out wider and stronger than his own. */
public final class GivenBack implements ComboEffect {

	/** What friends may give in one go: never more than a third of what the suit holds, and once in a while, so that a fight is worth more. */
	public static final float MOST = PantherAbilities.KINETIC.max() / 3;
	/** Of the burst, on top of his own. */
	public static final double RADIUS = 9;
	private static final float DAMAGE = 8;
	private static final double WIDTH = 0.3;

	/** @param given what the suit has kept of it since then */
	record Feed(UUID by, long since, float given) {

		/** One friend at a time, for as long as the combo waits, then none before it has rested. @return what it goes on with, null if the suit takes nothing */
		static Feed taking(Feed now, UUID friend, long time) {
			if (now == null || time - now.since >= TeamComboTracker.REST) return new Feed(friend, time, 0);
			return now.by.equals(friend) && time - now.since <= Relay.WINDOW ? now : null;
		}

		float room() {
			return Math.max(0, MOST - given);
		}
	}

	/** The blow of an arm: told by the game right before it lands. */
	private record Swing(ServerPlayer by, Entity at, long when) {
	}

	/** By panther: one friend at a time. */
	private static final Map<UUID, Feed> FEEDS = new HashMap<>();
	private static Swing swing;
	private static final String SHIELD = SoldierAbilities.SHIELD_THROW.toString(), REPULSOR = IronManAbilities.REPULSOR.toString();

	private final TeamCombo combo = new Relay("given_back", Step.of(Way.FEEDS, TeamCombos.MELEE, SHIELD, TeamCombos.HAMMER, REPULSOR), Step.of(Way.CAST, PantherAbilities.BURST.toString()), Link.TO_SECOND);

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(SuitFed.TYPE, SuitFed.CODEC);
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (player instanceof ServerPlayer by) swing = new Swing(by, entity, TeamCombos.time(by));
			return InteractionResult.PASS;
		});
	}

	@Override
	public TeamCombo combo() {
		return combo;
	}

	@Override
	public boolean offers(ServerPlayer first, ServerPlayer ally, Deed deed) {
		return PantherAbilities.canBurst(ally);
	}

	/** Asked before anything else is known of the blow, not even whether players may hurt each other here. @return whether the suit took it all */
	public static boolean takes(ServerPlayer panther, DamageSource source, float amount) {
		if (!(source.getEntity() instanceof ServerPlayer friend) || amount <= 0) return false;
		Entity direct = source.getDirectEntity();
		if (direct instanceof ThrownShield) return feeds(friend, panther, SHIELD, amount, touched(panther, direct.position()), direct);
		if (direct instanceof ThrownMjolnir) return feeds(friend, panther, TeamCombos.HAMMER, amount, touched(panther, direct.position()), direct);
		// The powers that strike in the name of somebody are no blow of their arm, even at the very moment they strike too.
		if (direct != friend || Combat.isBurning() || swing == null || swing.by != friend || swing.at != panther || swing.when != TeamCombos.time(friend)) return false;
		Vec3 eye = friend.getEyePosition();
		return feeds(friend, panther, TeamCombos.MELEE, amount, panther.getBoundingBox().clip(eye, eye.add(friend.getLookAngle().scale(8))).orElseGet(() -> touched(panther, eye)), null);
	}

	/** Asked by a repulsor before it burns anybody. @return whether a suit took it: nobody else is on its way */
	public static boolean takes(ServerPlayer shooter, float damage) {
		Vec3 eye = shooter.getEyePosition(), end = Combat.lookEnd(shooter, IronManAbilities.REPULSOR_RANGE), at = null;
		ServerPlayer panther = null;
		for (ServerPlayer player : shooter.level().players()) {
			if (!PantherAbilities.suited(player) || !TeamCombos.partners(shooter, player) || panther != null && player.distanceToSqr(shooter) > panther.distanceToSqr(shooter)) continue;
			AABB box = player.getBoundingBox().inflate(WIDTH);
			Vec3 met = box.contains(eye) ? touched(player, eye) : box.clip(eye, end).orElse(null);
			if (met == null) continue;
			panther = player;
			at = met;
		}
		if (panther == null) return false;
		ServerPlayer first = panther;
		if (Combat.alongBeam(shooter, end, WIDTH).stream().anyMatch(e -> e != first && e.distanceToSqr(shooter) < first.distanceToSqr(shooter))) return false;
		return feeds(shooter, first, REPULSOR, damage, touched(first, at), null);
	}

	private static Vec3 touched(ServerPlayer panther, Vec3 from) {
		AABB box = panther.getBoundingBox();
		return new Vec3(Math.clamp(from.x, box.minX, box.maxX), Math.clamp(from.y, box.minY, box.maxY), Math.clamp(from.z, box.minZ, box.maxZ));
	}

	private static boolean feeds(ServerPlayer friend, ServerPlayer panther, String what, float blow, Vec3 at, Entity thrown) {
		// Whom he has just struck himself is not giving him anything.
		if (TeamCombos.isQuiet() || !PantherAbilities.suited(panther) || !TeamCombos.partners(friend, panther) || friend.getLastHurtByPlayer() == panther
				|| TeamCombos.isResting("given_back", friend, panther)) return false;
		Feed feed = Feed.taking(FEEDS.get(panther.getUUID()), friend.getUUID(), TeamCombos.time(panther));
		if (feed == null) return false;
		float kept = PantherAbilities.store(panther, blow, feed.room());
		FEEDS.put(panther.getUUID(), new Feed(feed.by, feed.since, feed.given + kept));
		SuitFed fed = new SuitFed(panther.getId(), friend.getId(), at.subtract(panther.position()), what.equals(REPULSOR));
		PlayerLookup.tracking(panther).forEach(player -> ServerPlayNetworking.send(player, fed));
		ServerPlayNetworking.send(panther, fed);
		TeamCombos.tell(friend, Way.FEEDS, what, panther, panther.position(), thrown);
		return true;
	}

	/** Whoever gave him that energy is not to have it back in the face. */
	public static boolean gave(ServerPlayer panther, LivingEntity friend) {
		Feed feed = FEEDS.get(panther.getUUID());
		return feed != null && feed.by.equals(friend.getUUID()) && TeamCombos.time(panther) - feed.since <= 2 * Relay.WINDOW;
	}

	@Override
	public List<LivingEntity> go(Moment moment) {
		ServerPlayer friend = moment.first(), panther = moment.second();
		Vec3 at = panther.position();
		List<LivingEntity> foes = Blows.foes(panther, friend, at, RADIUS);
		for (LivingEntity e : foes) {
			double near = 1 - 0.6 * Math.min(1, Blows.distance(e, at) / RADIUS);
			Blows.strike(panther, friend, e, (float) (HeroPowers.damage(panther, PantherAbilities.PATH, DAMAGE) * near));
			Blows.push(e, e.position().subtract(at), 1.2 * near, 0.2 + 0.25 * near);
		}
		return foes;
	}

	@Override
	public void clear() {
		FEEDS.clear();
		swing = null;
	}
}
