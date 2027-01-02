package com.mcumod.phases.phase3.bifrost;

import com.mcumod.McuMod;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.network.BifrostTravelPayload;
import com.mcumod.core.network.OpenDestinationsPayload;
import com.mcumod.core.portal.Destinations;
import com.mcumod.core.portal.PortalMark;
import com.mcumod.core.portal.Realm;
import com.mcumod.core.portal.Realms;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase2.ability.PortalPlaces;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.phase3.asgard.Asgard;
import com.mcumod.phases.phase3.entity.Asgardian;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.nidavellir.Nidavellir;
import com.mcumod.phases.phase3.svartalfheim.Svartalfheim;
import com.mcumod.phases.phase3.vormir.Vormir;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec3;

/**
 * Stormbreaker held to the sky calls the rainbow bridge: it carries its bearer, the players who crouch beside them and
 * their pets, to a remembered place or to another {@link Realm}. No ground is changed, no portal is left open.
 */
public final class Bifrost {

	public static final AbilityId ID = AbilityId.mcu("bifrost");
	/** Until they open the bridge themselves, the powers of Thor only let one ask: Heimdall opens the way to Asgard, and sends them on from there. */
	public static final AbilityId CALL = AbilityId.mcu("heimdall_call");
	private static final Identifier ASGARD = McuMod.id("asgard");
	/** Those nearer than this go along: players if they crouch, so that nobody is taken against their will. */
	public static final double REACH = 4.5;
	private static final double PUSH = 7, EARSHOT = 8;
	/** The creatures of a place that slept wake up a little after its ground. */
	private static final int SETTLING = 15;
	/** Time left to the far end to load once the sky is open. */
	private static final int PATIENCE = 200, LISTENS = 600;

	private record Way(ServerLevel level, BlockPos pos, float yaw) {
	}

	private record Travel(UUID bearer, List<Entity> travellers, ServerLevel from, Way to, int start) {
	}

	/** @param settled those who came, and those already thrown out */
	private record Landing(UUID host, ServerLevel level, Vec3 center, Set<UUID> settled, int until) {
	}

	/** Someone Heimdall sends on their way, once the far end is there. @param fetched taken from where they are, not from beside him */
	private record Request(UUID player, Way to, int until, boolean fetched) {
	}

	/** Until when Heimdall waits for each answer. */
	private static final Map<UUID, Integer> ASKED = new HashMap<>();
	private static final List<Request> REQUESTS = new ArrayList<>();
	private static final List<Travel> TRAVELS = new ArrayList<>();
	private static final List<Landing> LANDINGS = new ArrayList<>();

	private Bifrost() {
	}

	public static void register() {
		McuCore.ABILITIES.register(new Open(ID));
		McuCore.ABILITIES.register(new Open(CALL));
		Realms.register(new Realm(McuMod.id("midgard"), Level.OVERWORLD, level -> {
			LevelData.RespawnData spawn = level.getServer().getRespawnData();
			return new PortalMark(spawn.globalPos(), spawn.yaw());
		}));
		ServerTickEvents.END_SERVER_TICK.register(Bifrost::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			TRAVELS.clear();
			ASKED.clear();
			REQUESTS.clear();
			LANDINGS.clear();
		});
	}

	public static boolean holds(Player player) {
		InteractionHand hand = ThorAbilities.hand(player);
		return hand != null && player.getItemInHand(hand).is(Phase3Items.STORMBREAKER);
	}

	/** Also read by the client. */
	public static boolean able(Player player) {
		return holds(player) && HeroPowers.rank(player, ID.path()) > 0;
	}

	/** Heimdall hears whoever has the powers of Thor, even empty-handed; with Stormbreaker and the skill, the bridge is theirs. Also read by the client. */
	public static boolean calls(Player player) {
		return HeroPowers.has(player, ThorAbilities.PATH) && !able(player) && !MirrorDimension.isMirror(player.level()) && !Asgard.isAsgard(player.level());
	}

	/** Within earshot of Heimdall or of Eitri, who open the way to anyone. Also read by the client. */
	public static boolean atGate(Player player) {
		return (Asgard.isAsgard(player.level()) || Nidavellir.isNidavellir(player.level()) || Vormir.isVormir(player.level())
				|| Svartalfheim.isSvartalfheim(player.level())) && !player.level().getEntitiesOfClass(Asgardian.class, player.getBoundingBox().inflate(EARSHOT),
				a -> a.isAlive() && a.role().gatekeeper()).isEmpty();
	}

	/** Heimdall was spoken to, or Eitri who calls him: the next destination chosen is where he sends them, at once. */
	public static void ask(ServerPlayer player, Asgardian.Role gatekeeper) {
		PortalPlaces.of(player); // synced before the screen opens
		ASKED.put(player.getUUID(), player.level().getServer().getTickCount() + LISTENS);
		player.sendOverlayMessage(Component.translatable("message.mcu." + gatekeeper.getSerializedName() + "_where"));
		ServerPlayNetworking.send(player, new OpenDestinationsPayload());
	}

	/** @return whether Heimdall takes care of the journey to the place just chosen */
	public static boolean answered(ServerPlayer player) {
		Integer until = ASKED.remove(player.getUUID());
		if (until == null || player.level().getServer().getTickCount() > until || !atGate(player)) return false;
		Way way = way(player).orElse(null);
		if (way == null) return false;
		PortalPlaces.prepare(way.level(), way.pos());
		REQUESTS.removeIf(request -> request.player().equals(player.getUUID()));
		REQUESTS.add(new Request(player.getUUID(), way, player.level().getServer().getTickCount() + PATIENCE, false));
		player.sendOverlayMessage(Component.translatable("message.mcu.heimdall_opens"));
		return true;
	}

	/** Heimdall takes somebody to Asgard himself, whatever they are and wherever they stand. @return whether he can */
	public static boolean fetch(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		Way way = Asgard.isAsgard(player.level()) ? null : toAsgard(player.level()).orElse(null);
		if (way == null || TRAVELS.stream().anyMatch(travel -> travel.travellers().contains(player))) return false;
		PortalPlaces.prepare(way.level(), way.pos());
		REQUESTS.removeIf(request -> request.player().equals(player.getUUID()));
		REQUESTS.add(new Request(player.getUUID(), way, server.getTickCount() + PATIENCE, true));
		return true;
	}

	/** @return whether it is settled, one way or the other */
	private static boolean grant(MinecraftServer server, Request request) {
		ServerPlayer player = server.getPlayerList().getPlayer(request.player());
		if (player == null || !player.isAlive() || !request.fetched() && !atGate(player)) return true;
		Way way = request.to();
		boolean loaded = PortalPlaces.isLoaded(way.level(), way.pos());
		if (!loaded && server.getTickCount() < request.until()) return false;
		BlockPos landing = loaded ? PortalPlaces.landing(way.level(), way.pos(), way.yaw()).orElse(null) : null;
		if (landing == null) player.sendOverlayMessage(Component.translatable(loaded ? "message.mcu.portal_no_room" : "message.mcu.portal_unreachable"));
		else depart(player, player.level(), new Way(way.level(), landing, way.yaw()));
		return true;
	}

	private static Optional<Way> way(ServerPlayer player) {
		ServerLevel here = player.level();
		Destinations places = PortalPlaces.of(player);
		PortalMark mark;
		if (places.realm().isPresent()) {
			Realm realm = Realms.get(places.realm().get()).orElse(null);
			ServerLevel level = realm == null ? null : Universes.get(here, realm.level());
			mark = level == null ? null : realm.arrival().apply(level);
		} else {
			mark = places.target().orElse(null);
		}
		return way(here, mark);
	}

	private static Optional<Way> toAsgard(ServerLevel here) {
		ServerLevel level = Universes.get(here, Asgard.KEY);
		return level == null ? Optional.empty() : way(here, Realms.get(ASGARD).orElseThrow().arrival().apply(level));
	}

	private static Optional<Way> way(ServerLevel here, PortalMark mark) {
		// Heimdall sees one universe only: his own.
		ServerLevel there = mark == null ? null : Universes.get(here, mark.place().dimension());
		return there == null || MirrorDimension.isMirror(there) ? Optional.empty() : Optional.of(new Way(there, mark.place().pos(), mark.yaw()));
	}

	/** Hold the weapon up until the sky opens; crouching, choose where it leads. */
	private static final class Open extends PlayerAbility.Channeled {
		private final Map<UUID, Way> ways = new HashMap<>();
		/** Those the channel really carried off: the others get their strength back. */
		private final Set<UUID> carried = new HashSet<>();

		private final boolean call;

		Open(AbilityId id) {
			super(id, ThorAbilities.PATH, new AbilityCost(ResourceType.STAMINA, 60f, 0f, 100), new AbilityCost(ResourceType.STAMINA, 0f, 0f, 0),
					BifrostSequence.CHARGE, BifrostSequence.CHARGE + PATIENCE);
			call = id.equals(CALL);
		}

		@Override
		protected boolean canUse(Player player) {
			return call ? calls(player) : holds(player);
		}

		@Override
		public boolean brokenByDamage() {
			return true;
		}

		@Override
		public boolean endPrevious(AbilityContext ctx) {
			ServerPlayer player = ctx.caster().handle(ServerPlayer.class).orElse(null);
			if (call || player == null || !player.isShiftKeyDown()) return false;
			PortalPlaces.of(player); // synced before the screen opens
			ASKED.remove(player.getUUID());
			ServerPlayNetworking.send(player, new OpenDestinationsPayload());
			return true;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			ways.remove(player.getUUID());
			carried.remove(player.getUUID());
			if (MirrorDimension.isMirror(level)) {
				player.sendOverlayMessage(Component.translatable("message.mcu.bifrost_mirror"));
				return false;
			}
			Way way = (call ? toAsgard(level) : way(player)).orElse(null);
			if (way == null) {
				player.sendOverlayMessage(Component.translatable("message.mcu.bifrost_nowhere"));
				return false;
			}
			PortalPlaces.prepare(way.level(), way.pos());
			ways.put(player.getUUID(), way);
			for (ServerPlayer near : level.players()) {
				if (near != player && near.distanceTo(player) < REACH) near.sendOverlayMessage(Component.translatable("message.mcu.bifrost_crouch"));
			}
			return true;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			Way way = ways.get(player.getUUID());
			if (way == null) return false;
			if (!PortalPlaces.isLoaded(way.level(), way.pos())) {
				if (tick % 20 == 1) player.sendOverlayMessage(Component.translatable("message.mcu.portal_reaching"));
				if (tick < PATIENCE - 1) return true;
				player.sendOverlayMessage(Component.translatable("message.mcu.portal_unreachable"));
				ways.remove(player.getUUID());
				return false;
			}
			ways.remove(player.getUUID());
			BlockPos landing = PortalPlaces.landing(way.level(), way.pos(), way.yaw()).orElse(null);
			if (landing == null) player.sendOverlayMessage(Component.translatable("message.mcu.portal_no_room"));
			else {
				depart(player, level, new Way(way.level(), landing, way.yaw()));
				carried.add(player.getUUID());
			}
			return false;
		}

		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			ctx.caster().handle(ServerPlayer.class).ifPresent(player -> {
				ways.remove(player.getUUID());
				if (carried.remove(player.getUUID())) return;
				if (!player.isCreative()) ctx.caster().setResources(ctx.caster().resources().add(ResourceType.STAMINA, ctx.caster().adjustCost(this, cost()).amount()));
				if (elapsed < chargeTicks()) player.sendOverlayMessage(Component.translatable("message.mcu.bifrost_hold"));
			});
		}
	}

	private static void depart(ServerPlayer bearer, ServerLevel level, Way to) {
		ASKED.remove(bearer.getUUID());
		List<Entity> travellers = new ArrayList<>();
		travellers.add(bearer);
		for (ServerPlayer player : level.players()) {
			if (player != bearer && player.isAlive() && !player.isSpectator() && player.isShiftKeyDown() && player.distanceTo(bearer) < REACH) travellers.add(player);
		}
		List<Entity> players = List.copyOf(travellers);
		travellers.addAll(level.getEntitiesOfClass(LivingEntity.class, bearer.getBoundingBox().inflate(REACH), e ->
				e instanceof OwnableEntity pet && pet.getOwner() != null && players.contains(pet.getOwner())
						&& !(e instanceof TamableAnimal tame && tame.isOrderedToSit())));
		for (Entity traveller : players) {
			traveller.stopRiding();
			ServerPlayNetworking.send((ServerPlayer) traveller, new BifrostTravelPayload());
		}
		strike(level, bearer.position());
		TRAVELS.add(new Travel(bearer.getUUID(), travellers, level, to, level.getServer().getTickCount()));
	}

	private static void strike(ServerLevel level, Vec3 at) {
		BifrostColumn.strike(level, at);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.6f, 0.6f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.6f, 0.7f);
	}

	private static void tick(MinecraftServer server) {
		REQUESTS.removeIf(request -> grant(server, request));
		LANDINGS.removeIf(landing -> server.getTickCount() > landing.until() || !makeRoom(server, landing));
		for (Travel travel : List.copyOf(TRAVELS)) {
			int age = server.getTickCount() - travel.start();
			if (age == BifrostSequence.LIFT) {
				for (Entity e : travel.travellers()) {
					if (!goes(e, travel)) continue;
					e.setDeltaMovement(0, 1.5, 0);
					e.syncVelocity = true;
					e.resetFallDistance();
					if (e instanceof ServerPlayer player) FallGuard.protect(player, 200);
				}
			} else if (age >= BifrostSequence.CROSS) {
				TRAVELS.remove(travel);
				cross(travel);
			}
		}
	}

	/** Still there, and still where the column took them. */
	private static boolean goes(Entity e, Travel travel) {
		return e.isAlive() && !e.isRemoved() && e.level() == travel.from();
	}

	private static void cross(Travel travel) {
		ServerLevel there = travel.to().level();
		Vec3 center = Vec3.atBottomCenterOf(travel.to().pos());
		List<Entity> arrived = new ArrayList<>();
		int place = 0;
		for (Entity e : travel.travellers()) {
			if (!goes(e, travel)) continue;
			boolean bearer = e.getUUID().equals(travel.bearer());
			Vec3 at = bearer ? center : beside(e, there, center, place++);
			e.resetFallDistance();
			Entity other = e.teleport(new TeleportTransition(there, at, Vec3.ZERO, bearer ? travel.to().yaw() : e.getYRot(), 0f, TeleportTransition.DO_NOTHING));
			if (other instanceof ServerPlayer player) FallGuard.protect(player, 100);
			if (other != null) arrived.add(other);
		}
		if (arrived.isEmpty()) return;
		strike(there, center);
		Set<UUID> settled = new HashSet<>();
		arrived.forEach(e -> settled.add(e.getUUID()));
		arrived.stream().filter(ServerPlayer.class::isInstance).findFirst().ifPresent(host ->
				LANDINGS.add(new Landing(host.getUUID(), there, center, settled, there.getServer().getTickCount() + SETTLING)));
	}

	/** Whoever is there and means harm is thrown out of the circle, once. Villagers and cattle stay where they are. */
	private static boolean makeRoom(MinecraftServer server, Landing landing) {
		ServerPlayer host = server.getPlayerList().getPlayer(landing.host());
		if (host == null || host.level() != landing.level()) return false;
		for (LivingEntity e : Combat.inRadius(host, landing.center(), PUSH)) {
			boolean hostile = e instanceof Enemy || e instanceof Player || e instanceof Mob mob && mob.getTarget() == host;
			if (hostile && landing.settled().add(e.getUUID())) Combat.knock(e, e.position().subtract(landing.center()), 1.6, 0.5);
		}
		return true;
	}

	/** Around the bearer if one can stand there, at their side otherwise. */
	private static Vec3 beside(Entity e, ServerLevel there, Vec3 center, int place) {
		for (int i = 0; i < 6; i++) {
			double angle = (place + i) * Math.PI / 3;
			Vec3 at = center.add(Math.cos(angle) * 1.5, 0, Math.sin(angle) * 1.5);
			BlockPos below = BlockPos.containing(at).below();
			if (!there.getBlockState(below).getCollisionShape(there, below).isEmpty()
					&& there.noCollision(e.getBoundingBox().move(at.subtract(e.position())))) return at;
		}
		return center;
	}
}
