package com.mcumod.phases.contract;

import com.mcumod.McuMod;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.SideRules;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.StoryProgress;
import com.mcumod.phases.story.entity.NickFury;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Work for whoever wants some: what is offered to each player, taking it alone or together, and those that go on. They all take place in the overworld.
 * What may be asked of a player is answered with the key of the reason why not, or null once it is done.
 */
public final class Contracts {

	public static final ResourceKey<Registry<Contract>> CONTRACTS = ResourceKey.createRegistryKey(McuMod.id("contract"));

	/** On a player. Survives death, theirs alone. */
	private static final AttachmentType<ContractLog> LOG = AttachmentRegistry.create(McuMod.id("contract_log"), b -> b.persistent(ContractLog.CODEC).copyOnDeath());
	/** On a player: what their client shows. Made again every second, never saved. */
	private static final AttachmentType<ContractView> VIEW = AttachmentRegistry.create(McuMod.id("contracts"), b -> b.syncWith(ContractView.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));
	/** On the overworld: those that go on. */
	private static final AttachmentType<List<JobState>> RUNNING = AttachmentRegistry.create(McuMod.id("running_contracts"), b -> b.persistent(JobState.CODEC.listOf()));

	/** Not saved: nobody answers half a minute later in another session. @param rival whether they are called to stop it */
	private record Asked(UUID job, String from, long when, boolean rival) {
	}

	private static final Map<ServerLevel, List<Job>> NOW = new WeakHashMap<>();
	private static final Map<UUID, Asked> ASKED = new HashMap<>();

	private Contracts() {
	}

	public static void register() {
		DynamicRegistries.registerSynced(CONTRACTS, Contract.CODEC);
		Errand.register(Contract.Kind.TARGET, TargetErrand.TYPE);
		Errand.register(Contract.Kind.RETRIEVE, RetrieveErrand.TYPE);
		Errand.register(Contract.Kind.SABOTAGE, SabotageErrand.TYPE);
		Errand.register(Contract.Kind.EXTRACTION, ExtractionErrand.TYPE);
		Errand.register(Contract.Kind.DEFENCE, DefenceErrand.TYPE);
		ContractEntities.bootstrap();
		Crew.register();
		Bases.register();
		Squads.register();
		ContractCommands.register();
		PayloadTypeRegistry.serverboundPlay().register(ContractPayload.TYPE, ContractPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ContractPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			String no = switch (payload.choice()) {
				case ACCEPT -> accept(player, payload.contract());
				case JOIN -> answer(player, payload.contract(), true);
				case DECLINE -> answer(player, payload.contract(), false);
				case ABANDON -> of(player) != null && of(player).name().equals(payload.contract()) ? abandon(player) : null;
				case DROP -> {
					if (of(player) instanceof Job job) job.errand().drop(player);
					yield null;
				}
			};
			if (no != null) player.sendOverlayMessage(Component.translatable(no));
		});
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (Universes.is(level, Level.OVERWORLD)) {
				List<Job> all = jobs(level);
				for (Job job : all) job.tick();
				if (all.isEmpty()) save(level); // what could not be read again is not kept
			}
			Crew.tick(level);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) if ((server.getTickCount() + player.getId()) % 20 == 0) refresh(player);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> fell(victim));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> Universes.overworlds(server).forEach(Contracts::save));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			NOW.clear();
			ASKED.clear();
			Crew.clear();
			Bases.clear();
		});
	}

	// ------------------------------------------------------------------------------------------------ what there is

	private static Map<String, Contract> all(RegistryAccess registries) {
		Map<String, Contract> all = new TreeMap<>();
		registries.lookup(CONTRACTS).ifPresent(some -> some.entrySet().forEach(one -> all.put(one.getKey().identifier().toString(), one.getValue())));
		return all;
	}

	/** What that one says, on both sides; null if it does not exist any more. */
	public static Contract get(RegistryAccess registries, String id) {
		Identifier key = Identifier.tryParse(id);
		return key == null ? null : registries.lookup(CONTRACTS).map(some -> some.getValue(key)).orElse(null);
	}

	private static boolean isPlayed(Contract contract) {
		Errand.Type type = Errand.type(contract.kind());
		return type != null && type.isPossible(contract);
	}

	/** Those a command may name. */
	static List<String> names(RegistryAccess registries) {
		return all(registries).entrySet().stream().filter(one -> isPlayed(one.getValue())).map(Map.Entry::getKey).toList();
	}

	/** What a player is told, on both sides: for the client, that is its own only. */
	public static ContractView view(Player player) {
		return player.getAttachedOrElse(VIEW, ContractView.NONE);
	}

	private static long time(ServerPlayer player) {
		return player.level().getServer().overworld().getGameTime();
	}

	private static void log(ServerPlayer player, UnaryOperator<ContractLog> change) {
		ContractLog before = player.getAttachedOrElse(LOG, ContractLog.NEW), after = change.apply(before);
		if (!after.equals(before)) player.setAttached(LOG, after);
	}

	/** They spoke to somebody who gives work: from now on it is offered to them wherever they are. See {@link ContractRules#side(String)}. */
	public static void met(ServerPlayer player, String giver) {
		if (ContractRules.side(giver) == Side.FREE) return;
		log(player, log -> log.meet(giver));
		refresh(player);
	}

	/** Those who did something for Fury before there were contracts know him well. */
	private static boolean hasMet(ServerPlayer player, Side side) {
		if (player.getAttachedOrElse(LOG, ContractLog.NEW).hasMet(side)) return true;
		if (side != Side.SHIELD) return false;
		StoryProgress story = Stories.progress(player);
		return Stories.of(player.registryAccess()).entries().stream().anyMatch(entry -> entry.mission().giver().equals(NickFury.ID) && story.isDone(entry.id()));
	}

	/** Today's, but for those they took: the same whenever it is asked. */
	public static List<ContractView.Offer> offers(ServerPlayer player) {
		Side side = ContractRules.worksFor(Sides.side(player));
		if (!hasMet(player, side)) return List.of();
		Map<String, Integer> ranks = new HashMap<>();
		all(player.registryAccess()).forEach((id, contract) -> {
			if (contract.side() == side && isPlayed(contract)) ranks.put(id, contract.rank());
		});
		ServerLevel level = Universes.get(player.level(), Level.OVERWORLD);
		long today = ContractRules.day(level.getGameTime());
		ContractLog log = player.getAttachedOrElse(LOG, ContractLog.NEW);
		int trust = Sides.of(player).trust();
		return ContractRules.offers(ranks, level.getSeed(), player.getUUID(), today, id -> mayBe(level, player, get(player.registryAccess(), id))).stream().filter(id -> !log.isTaken(id, today))
				.map(id -> new ContractView.Offer(id, ranks.get(id), ContractRules.isOpen(ranks.get(id), trust))).toList();
	}

	private static boolean mayBe(ServerLevel level, ServerPlayer player, Contract contract) {
		return Errand.type(contract.kind()).mayBe(level, player.position(), contract);
	}

	static void refresh(ServerPlayer player) {
		List<ContractView.Offer> offers = offers(player);
		Asked asked = asked(player);
		Job job = of(player), other = asked == null ? null : job(player.level().getServer(), asked.job());
		ContractView view = new ContractView(offers, !hasMet(player, ContractRules.worksFor(Sides.side(player))) ? 0 : (ContractRules.day(time(player)) + 1) * ContractRules.DAY, Optional.ofNullable(job).map(one -> one.view(player)),
				Optional.ofNullable(other).map(one -> new ContractView.Invitation(one.name(), asked.from(), !asked.rival() && Sides.side(player) != one.contract().side(), asked.when() + ContractRules.ANSWERS, asked.rival())));
		if (!view.equals(view(player))) player.setAttached(VIEW, view);
	}

	// ------------------------------------------------------------------------------------------------ what players decide

	/** One of today's offers. */
	public static String accept(ServerPlayer player, String id) {
		ContractView.Offer offer = offers(player).stream().filter(one -> one.contract().equals(id)).findFirst().orElse(null);
		if (offer == null) return "message.mcu.contract.no_offer";
		if (!offer.open()) return "message.mcu.contract.locked";
		String no = start(player, id, ContractRules.NEAR, ContractRules.FAR);
		if (no == null) taken(player, id);
		return no;
	}

	/** Whatever they are offered. @param near how far from them it may be, when it is in the wild */
	public static String start(ServerPlayer player, String id, double near, double far) {
		Contract contract = get(player.registryAccess(), id);
		if (contract == null || !isPlayed(contract)) return "message.mcu.contract.no_offer";
		if (!Stories.takesPart(player)) return "message.mcu.contract.not_now";
		if (of(player) != null) return "message.mcu.contract.busy";
		if (!Universes.is(player.level(), Level.OVERWORLD)) return "message.mcu.contract.elsewhere";
		ServerLevel level = player.level();
		Errand.Type type = Errand.type(contract.kind());
		if (type.fights() && level.getDifficulty() == Difficulty.PEACEFUL) return "message.mcu.contract.peaceful";
		BlockPos place = type.place(level, player.position(), contract, near, far);
		if (place == null) return "message.mcu.contract.nowhere";
		if (Sites.isBusy(level, place.getX(), place.getZ())) return "message.mcu.contract.busy_place";
		// Last of all: there is no going back on it today.
		String no = side(player, contract);
		if (no != null) return no;
		Job job = new Job(level, id, contract, place);
		jobs(level); // they are read before one is added
		NOW.get(level).add(job);
		enter(player, job);
		boolean disputed = type.mayBeDisputed(contract);
		for (ServerPlayer other : level.players()) {
			if (other == player || !Stories.takesPart(other)) continue;
			ask(other, player, job);
			if (disputed) call(other, player, job);
		}
		return null;
	}

	/** On its side, if need be from now on. */
	private static String side(ServerPlayer player, Contract contract) {
		Side side = Sides.side(player);
		if (side == contract.side()) return null;
		return ContractRules.maySide(contract.side(), side) ? Sides.join(player, contract.side()) : "message.mcu.contract.wrong_side";
	}

	private static void enter(ServerPlayer player, Job job) {
		ASKED.remove(player.getUUID());
		job.join(player);
		save(job.level());
		job.refresh();
	}

	private static void taken(ServerPlayer player, String id) {
		log(player, log -> log.take(id, ContractRules.day(time(player))));
		refresh(player);
	}

	private static void ask(ServerPlayer player, ServerPlayer by, Job job) {
		if (!ContractRules.isInvited(job.contract().side(), Sides.side(player), of(player) != null || asked(player) != null, player.distanceTo(by))) return;
		ASKED.put(player.getUUID(), new Asked(job.id(), by.getGameProfile().name(), job.accepted(), false));
		player.sendOverlayMessage(Component.translatable("message.mcu.contract.asked" + (Sides.side(player) == Side.FREE ? ".joins" : ""), by.getDisplayName(), Component.translatable(Contract.key(job.name()))));
		refresh(player);
	}

	/** Somebody of the other side, to stop it. */
	private static void call(ServerPlayer player, ServerPlayer by, Job job) {
		if (!ContractRules.isRival(job.contract().side(), Sides.side(player), of(player) != null || asked(player) != null, Combat.canHit(player, by) && Combat.canHit(by, player), player.distanceTo(by))) return;
		if (!hasMet(player, Sides.side(player))) return;
		ASKED.put(player.getUUID(), new Asked(job.id(), by.getGameProfile().name(), job.accepted(), true));
		player.sendOverlayMessage(Component.translatable("message.mcu.contract.called", Component.translatable(Contract.key(job.name()))));
		refresh(player);
	}

	/** What they are asked, while they still may answer. */
	private static Asked asked(ServerPlayer player) {
		Asked asked = ASKED.get(player.getUUID());
		if (asked == null) return null;
		Job job = job(player.level().getServer(), asked.job());
		if (job != null && ContractRules.mayJoin(asked.when(), job.isReached(), time(player))
				&& (asked.rival() ? SideRules.areFoes(job.contract().side(), Sides.side(player)) : ContractRules.maySide(job.contract().side(), Sides.side(player)))) return asked;
		ASKED.remove(player.getUUID());
		return null;
	}

	/** @param id the contract they were asked to */
	public static String answer(ServerPlayer player, String id, boolean yes) {
		Asked asked = asked(player);
		Job job = asked == null ? null : job(player.level().getServer(), asked.job());
		if (job == null || !job.name().equals(id)) return yes ? "message.mcu.contract.too_late" : null;
		if (!yes) {
			ASKED.remove(player.getUUID());
			refresh(player);
			return null;
		}
		if (!Stories.takesPart(player)) return "message.mcu.contract.not_now";
		if (of(player) != null) return "message.mcu.contract.busy";
		if (asked.rival()) {
			// Not one of their own offers: it is not counted among them.
			ASKED.remove(player.getUUID());
			job.oppose(player);
			save(job.level());
			job.refresh();
			return null;
		}
		String no = side(player, job.contract());
		if (no != null) return no;
		enter(player, job);
		taken(player, id);
		return null;
	}

	/** It goes on for the others. */
	public static String abandon(ServerPlayer player) {
		Job job = of(player);
		if (job == null) return "message.mcu.contract.none";
		job.leave(player);
		save(job.level());
		refresh(player);
		player.sendOverlayMessage(Component.translatable("message.mcu.contract.abandoned"));
		return null;
	}

	// ------------------------------------------------------------------------------------------------ those that go on

	/** All of those of that world: a copy. One whose contract this world does not have any more is forgotten, and its people go. */
	static List<Job> jobs(ServerLevel level) {
		return new ArrayList<>(NOW.computeIfAbsent(level, l -> {
			List<Job> all = new ArrayList<>();
			for (JobState state : l.getAttachedOrElse(RUNNING, List.of())) {
				Contract contract = get(l.registryAccess(), state.contract());
				if (contract != null && isPlayed(contract)) all.add(new Job(l, contract, state));
			}
			return all;
		}));
	}

	static Job job(MinecraftServer server, UUID id) {
		return Universes.overworlds(server).stream().flatMap(level -> jobs(level).stream()).filter(job -> job.id().equals(id)).findFirst().orElse(null);
	}

	/** The one that player is on, be it to stop it, or null. */
	public static Job of(ServerPlayer player) {
		return Universes.overworlds(player.level().getServer()).stream().flatMap(level -> jobs(level).stream()).filter(job -> job.isOn(player.getUUID())).findFirst().orElse(null);
	}

	static void save(ServerLevel level) {
		List<Job> all = NOW.getOrDefault(level, List.of());
		if (!all.isEmpty()) level.setAttached(RUNNING, all.stream().map(Job::state).toList());
		else if (NOW.containsKey(level) && level.hasAttached(RUNNING)) level.removeAttached(RUNNING);
	}

	static void forget(Job job) {
		List<Job> all = NOW.get(job.level());
		if (all != null) all.remove(job);
		save(job.level());
	}

	private static void fell(LivingEntity victim) {
		if (victim.level() instanceof ServerLevel level && Crew.job(level, victim) instanceof Job job) job.fell(victim.getUUID());
	}

	/** Whether that one still goes on. */
	public static boolean goesOn(MinecraftServer server, UUID job) {
		return job(server, job) != null;
	}

	/** Whether that one is there for a contract that goes on: gone elsewhere, it would count as fallen. */
	public static boolean isNeeded(ServerLevel level, Entity one) {
		return Crew.job(level, one) != null;
	}

	/** Somebody uses what is there for a contract. @return whether they are on it, and that did something */
	public static boolean use(ServerPlayer player, Entity what) {
		return Crew.job(player.level(), what) instanceof Job job && job.isReached() && job.isOn(player.getUUID()) && Stories.takesPart(player) && job.errand().use(player, what);
	}

	/** Somebody uses the radio of a base. @return whether they are there for that: then it is for their contract to say what happens */
	public static boolean use(ServerPlayer player, BlockPos radio) {
		return of(player) instanceof Job job && job.level() == player.level() && job.has(player.getUUID()) && job.errand().use(player, radio);
	}

	/** Somebody they called to their help: there for the same reason, but nobody asks for them. */
	public static void follow(ServerLevel level, LivingEntity caller, LivingEntity one) {
		if (Crew.job(level, caller) instanceof Job job) job.enlist(one, false);
	}
}
