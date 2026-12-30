package com.mcumod.phases.story;

import com.mcumod.core.world.LaidStructure;
import com.mcumod.phases.stark.ward.Lent;
import java.util.Set;
import com.mcumod.phases.outriders.Assaults;
import com.mcumod.phases.ultron.Uprisings;
import com.mcumod.phases.hela.Ragnaroks;
import com.mcumod.phases.dormammu.TimeLoop;
import com.mcumod.phases.dormammu.Breaches;
import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.Sway;
import com.mcumod.core.progression.HeroExperience;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.invasion.entity.Flyer;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.UniqueStones;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Prediction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Follows what each player does and tells the story whenever it moves on. Nothing here stands in anybody's way: a goal is only
 * ever noticed. What an act asks for is data, see {@link Act}; the client gets it with the other registries of the world.
 */
public final class Stories {

	public static final ResourceKey<Registry<Act>> ACTS = ResourceKey.createRegistryKey(McuMod.id("act"));
	private static final int PERIOD = 20;
	private static final String RED_SKULL = Goal.deed(Goal.Kind.DEFEAT, "mcu:red_skull");
	/** A fight is shared by whoever is that close to its end; a place is reached from that far. */
	private static final double SHARED = 48, REACHED = 26, FROM_BELOW = 128;
	/** In squares of the structure's own spacing. Looked for again after that many blocks, when there was none. */
	private static final int SEARCH = 24, AGAIN = 800;

	private static final Map<Registry<Act>, Story> TOLD = new WeakHashMap<>();
	/** The game's own experience, for one of ours: those without powers are not paid less than the others. */
	private static final int HUMAN = 4;
	/** What is said to be used when a whole event was held to its end: worth something every time. */
	private static final Set<String> EVENTS = Set.of("mcu:portal_device", Uprisings.HELD, Ragnaroks.HELD, Breaches.CLOSED, TimeLoop.BARGAIN, Assaults.HELD);
	/** Where each player stood when what they look for was not found. */
	private static final Map<UUID, BlockPos> IN_VAIN = new HashMap<>();

	private Stories() {
	}

	public static void register() {
		DynamicRegistries.registerSynced(ACTS, Act.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(QuietPayload.TYPE, QuietPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(QuietPayload.TYPE, (payload, context) -> update(context.player(), progress -> progress.quiet(payload.quiet())));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
				if ((server.getTickCount() + player.getId()) % PERIOD == 0 && takesPart(player)) look(player);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register(Stories::fell);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> IN_VAIN.clear());
	}

	/** The same on both sides. */
	public static Story of(RegistryAccess registries) {
		Optional<Registry<Act>> acts = registries.lookup(ACTS);
		if (acts.isEmpty()) return Story.NONE;
		synchronized (TOLD) {
			return TOLD.computeIfAbsent(acts.get(), all -> {
				Map<String, Act> named = new HashMap<>();
				all.entrySet().forEach(act -> named.put(act.getKey().identifier().toString(), act.getValue()));
				return new Story(named);
			});
		}
	}

	public static StoryProgress progress(Player player) {
		return player.getAttachedOrElse(McuAttachments.STORY, StoryProgress.NEW);
	}

	/** Somebody of this world: neither a spectator nor a mind out of its body. */
	public static boolean takesPart(Player player) {
		return player.isAlive() && !player.isSpectator() && !Astral.is(player);
	}

	// ------------------------------------------------------------------------------------------------ what is noticed

	private static void update(ServerPlayer player, UnaryOperator<StoryProgress> change) {
		StoryProgress before = progress(player), after = change.apply(before);
		if (after != before) player.setAttached(McuAttachments.STORY, after);
	}

	private static void did(ServerPlayer player, String deed, int more) {
		if (of(player.registryAccess()).asksFor(deed)) update(player, progress -> progress.add(deed, more));
	}

	/** Whether a mission asks for that and they have yet to do it. */
	public static boolean stillAsks(ServerPlayer player, String deed) {
		return of(player.registryAccess()).asksFor(deed) && progress(player).deed(deed) == 0;
	}

	/** Whether a mission they have not finished waits for more of that. */
	public static boolean needs(ServerPlayer player, String deed) {
		StoryProgress progress = progress(player);
		return of(player.registryAccess()).entries().stream().anyMatch(entry -> !progress.isDone(entry.id())
				&& entry.mission().goals().stream().anyMatch(goal -> goal.deed().equals(deed) && progress.deed(deed) < goal.count()));
	}

	/** A machine was used: what of is for it to say. */
	public static void used(ServerPlayer player, String what) {
		did(player, Goal.deed(Goal.Kind.USE, what), 1);
		moveOn(player);
		if (EVENTS.contains(what)) HeroExperience.won(player, what, HeroExperience.EVENT);
	}

	/** @param at where exactly: from now on this is the one the journal points at */
	public static void reached(ServerPlayer player, String structure, BlockPos at) {
		String deed = Goal.deed(Goal.Kind.REACH, structure);
		if (progress(player).deed(deed) > 0 || !of(player.registryAccess()).asksFor(deed)) return;
		update(player, progress -> progress.atLeast(deed, 1).found(structure, new StoryProgress.Place(world(player.level()), at.getX(), at.getZ())));
		moveOn(player);
	}

	/** Whoever they were to find there came to them instead: as good as having been, without knowing the way. */
	public static void met(ServerPlayer player, String structure) {
		String deed = Goal.deed(Goal.Kind.REACH, structure);
		if (of(player.registryAccess()).asksFor(deed)) update(player, progress -> progress.atLeast(deed, 1));
	}

	/** Shared by everybody around, whoever struck last, as long as a player or something of theirs had a hand in it. */
	private static void fell(LivingEntity victim, DamageSource source) {
		if (!(victim.level() instanceof ServerLevel level) || victim instanceof Player || !byPlayers(victim, source)) return;
		Story story = of(level.registryAccess());
		List<String> deeds = java.util.stream.Stream.concat(
				java.util.stream.Stream.of(BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString()),
				victim.getType().builtInRegistryHolder().tags().map(tag -> "#" + tag.location()))
				.map(target -> Goal.deed(Goal.Kind.DEFEAT, target)).filter(story::asksFor).toList();
		if (deeds.isEmpty()) return;
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (!takesPart(player) || player.distanceTo(victim) > (victim instanceof Flyer ? FROM_BELOW : SHARED)) continue;
			for (String deed : deeds) did(player, deed, 1);
			moveOn(player);
		}
	}

	private static boolean byPlayers(LivingEntity victim, DamageSource source) {
		if (victim.getLastHurtByPlayer() != null || source.getEntity() instanceof Player) return true;
		Entity by = source.getEntity();
		if (by == null) return false;
		Sway sway = by.getAttached(McuAttachments.SWAYED);
		return sway != null || by instanceof OwnableEntity pet && pet.getOwner() instanceof Player;
	}

	/** Every second: places, things carried, and where to go next. */
	private static void look(ServerPlayer player) {
		ServerLevel level = player.level();
		Story story = of(level.registryAccess());
		if (story.entries().isEmpty()) return;
		around(player, level, story);
		for (Story.Entry entry : story.open(progress(player))) for (Goal goal : entry.mission().goals()) remember(player, goal);
		moveOn(player);
		honour(player);
		seek(player, level, story);
	}

	/** Whoever was there when the Red Skull fell has beaten him, now or long ago, and whoever got his pistol. */
	private static void honour(ServerPlayer player) {
		if (progress(player).deed(RED_SKULL) == 0) return;
		var challenge = player.level().getServer().getAdvancements().get(McuMod.id("red_skull"));
		if (challenge != null) player.getAdvancements().award(challenge, "done");
	}

	private static void around(ServerPlayer player, ServerLevel level, Story story) {
		Registry<Structure> structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
		int cx = player.chunkPosition().x(), cz = player.chunkPosition().z();
		for (int x = cx - 2; x <= cx + 2; x++) for (int z = cz - 2; z <= cz + 2; z++) {
			var chunk = level.getChunkSource().getChunkNow(x, z);
			if (chunk == null) continue;
			chunk.getAllStarts().forEach((structure, start) -> {
				Identifier id = structures.getKey(structure);
				if (id == null || !start.isValid() || !story.asksFor(Goal.deed(Goal.Kind.REACH, id.toString()))) return;
				arrive(player, id.toString(), start.getBoundingBox().getCenter());
			});
		}
		// Those that stand further than that from the chunk they were drawn for.
		for (var start : level.structureManager().startsForStructure(cx, cz, structure -> structure instanceof LaidStructure)) {
			Identifier id = structures.getKey(start.getStructure());
			if (id != null && start.isValid() && story.asksFor(Goal.deed(Goal.Kind.REACH, id.toString()))) arrive(player, id.toString(), start.getBoundingBox().getCenter());
		}
	}

	private static void arrive(ServerPlayer player, String structure, BlockPos middle) {
		if (Math.hypot(middle.getX() - player.getX(), middle.getZ() - player.getZ()) < REACHED) reached(player, structure, middle);
	}

	/** Things carried now, and what an advancement tells of the time before the story. */
	private static void remember(ServerPlayer player, Goal goal) {
		if (progress(player).deed(goal.deed()) >= goal.count()) return;
		if (!goal.proof().isEmpty()) {
			var proof = player.level().getServer().getAdvancements().get(Identifier.parse(goal.proof()));
			if (proof != null && player.getAdvancements().getOrStartProgress(proof).isDone()) update(player, progress -> progress.atLeast(goal.deed(), goal.count()));
		}
		if (goal.kind() != Goal.Kind.OBTAIN) return;
		int carried = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (!stack.isEmpty() && !Lent.is(stack) && matches(stack, goal.target())) carried += stack.getCount();
		}
		int had = carried;
		update(player, progress -> progress.atLeast(goal.deed(), had));
	}

	private static boolean matches(ItemStack stack, String target) {
		return target.startsWith("#") ? stack.is(TagKey.create(Registries.ITEM, Identifier.parse(target.substring(1))))
				: BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(target);
	}

	/** The next place is looked for once, then remembered: the search is slow where land has yet to be made. */
	private static void seek(ServerPlayer player, ServerLevel level, Story story) {
		StoryProgress progress = progress(player);
		for (Story.Entry entry : story.open(progress)) {
			int goal = story.current(progress, entry);
			String place = entry.place(goal);
			if (isGone(player, level, place, progress.places().get(place))) return;
			if (place.isEmpty() || progress.places().containsKey(place) || !entry.world(goal).equals(world(level))) continue;
			int[] fixed = Goal.fixed(place);
			if (fixed != null) {
				update(player, p -> p.found(place, new StoryProgress.Place(world(level), fixed[0], fixed[1])));
				return;
			}
			// A place this world does not have holds up nothing else.
			if (!level.registryAccess().lookupOrThrow(Registries.STRUCTURE).containsKey(Identifier.parse(place))) continue;
			BlockPos before = IN_VAIN.get(player.getUUID());
			if (before != null && Math.hypot(before.getX() - player.getX(), before.getZ() - player.getZ()) < AGAIN) return;
			BlockPos at = nearest(level, place, player.blockPosition());
			if (at == null) IN_VAIN.put(player.getUUID(), player.blockPosition());
			else {
				IN_VAIN.remove(player.getUUID());
				update(player, p -> p.found(place, new StoryProgress.Place(world(level), at.getX(), at.getZ())));
			}
			return;
		}
	}

	/**
	 * Known since a version that would have built it there, on land made since by one that does not: another one has to be looked for, unless
	 * it only stands a little further.
	 *
	 * @return whether what they know was wrong
	 */
	private static boolean isGone(ServerPlayer player, ServerLevel level, String place, StoryProgress.Place at) {
		if (at == null || Goal.fixed(place) != null || !at.world().equals(world(level)) || progress(player).deed(Goal.deed(Goal.Kind.REACH, place)) > 0) return false;
		if (Math.hypot(at.x() - player.getX(), at.z() - player.getZ()) > REACHED) return false;
		var chunk = level.getChunkSource().getChunkNow(at.x() >> 4, at.z() >> 4);
		Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Identifier.parse(place));
		if (chunk == null || structure == null) return false;
		var start = chunk.getStartForStructure(structure);
		BlockPos middle = start != null && start.isValid() ? start.getBoundingBox().getCenter() : LaidStructure.around(level, chunk.getPos(), structure).stream().findFirst().orElse(null);
		if (middle != null && Math.hypot(middle.getX() - at.x(), middle.getZ() - at.z()) < REACHED) return false;
		update(player, p -> middle == null ? p.lost(place) : p.found(place, new StoryProgress.Place(at.world(), middle.getX(), middle.getZ())));
		return true;
	}

	private static BlockPos nearest(ServerLevel level, String structure, BlockPos from) {
		Optional<Holder.Reference<Structure>> wanted = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(Identifier.parse(structure));
		if (wanted.isEmpty()) return null;
		long start = System.nanoTime();
		var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(wanted.get()), from, SEARCH, false);
		long ms = (System.nanoTime() - start) / 1_000_000;
		McuMod.LOGGER.info("Story: {} {} in {} ms", structure, found == null ? "not found" : "is at " + found.getFirst().toShortString(), ms);
		// Where it stands, or the middle of the chunk of those that stand there.
		return found == null ? null : wanted.get().value() instanceof LaidStructure ? found.getFirst() : new BlockPos((found.getFirst().getX() & ~15) + 8, 0, (found.getFirst().getZ() & ~15) + 8);
	}

	private static String world(ServerLevel level) {
		return level.dimension().identifier().toString();
	}

	// ------------------------------------------------------------------------------------------------ the story goes on

	/** Gives what the missions just ended were worth. */
	private static void moveOn(ServerPlayer player) {
		for (Story.Entry entry : of(player.registryAccess()).finished(progress(player))) {
			update(player, progress -> progress.finish(entry.id()));
			for (Mission.Reward reward : entry.mission().rewards()) {
				BuiltInRegistries.ITEM.getOptional(Identifier.parse(reward.item())).ifPresent((Item item) -> {
					for (int left = reward.count(); left > 0; left -= item.getDefaultMaxStackSize()) {
						player.getInventory().placeItemBackInInventory(new ItemStack(item, Math.min(left, item.getDefaultMaxStackSize())), Prediction.SERVER_ONLY);
					}
				});
			}
			int experience = entry.mission().experience();
			if (experience <= 0) continue;
			if (HeroPowers.paths(player).isEmpty()) player.giveExperiencePoints(experience * HUMAN);
			else HeroExperience.share(player, experience);
		}
	}

	/**
	 * A word with somebody of the story. They end what can be ended, then say what comes next.
	 *
	 * @param name how their lines are signed
	 */
	public static void talk(ServerPlayer player, String who, Component name) {
		Story story = of(player.registryAccess());
		remindOfAll(player, story);
		StoryProgress before = progress(player);
		// The next one may be done already, all but this very word: they will not send anybody where they come from.
		for (int ended = -1; ended < progress(player).done().size(); ) {
			ended = progress(player).done().size();
			update(player, progress -> story.talk(progress, who));
			moveOn(player);
		}
		StoryProgress after = progress(player);
		boolean moved = false;
		for (Story.Entry entry : story.entries()) {
			if (!entry.mission().giver().equals(who) || !after.isDone(entry.id()) || before.isDone(entry.id())) continue;
			Speech.say(player, name, entry.key() + ".done");
			moved = true;
		}
		List<Story.Entry> open = story.open(after).stream().filter(entry -> entry.mission().giver().equals(who)).toList();
		if (open.isEmpty()) {
			if (!moved) Speech.say(player, name, "story.mcu." + who + ".idle." + player.getRandom().nextInt(3));
			return;
		}
		Story.Entry next = open.getFirst();
		// Asked again, they put it shortly.
		Speech.say(player, name, next.key() + (moved || story.current(after, next) == 0 ? ".brief" : ".hint"));
	}

	/** Somebody else than those who give missions has something to say. */
	public static void hear(ServerPlayer player, Component name, String key) {
		Speech.say(player, name, key);
	}

	/** Loki's scepter closes the portal: Fury finds another for whoever beat Loki and no longer has it, once a day. */
	public static void lend(ServerPlayer player, Component name) {
		String given = "given:" + BuiltInRegistries.ITEM.getKey(Phase2Items.LOKI_SCEPTER);
		StoryProgress progress = progress(player);
		int today = (int) (player.level().getServer().overworld().getGameTime() / 24000) + 1;
		if (progress.deed(Goal.deed(Goal.Kind.DEFEAT, "mcu:loki")) == 0 || !needs(player, Goal.deed(Goal.Kind.USE, "mcu:portal_device"))) return;
		if (progress.deed(given) >= today || player.getInventory().contains(stack -> stack.is(Phase2Items.LOKI_SCEPTER) || stack.is(Phase2Items.SCEPTER_EMPTY))) return;
		update(player, p -> p.atLeast(given, today));
		player.getInventory().placeItemBackInInventory(new ItemStack(UniqueStones.isFound(player.level().getServer(), InfinityStone.MIND) ? Phase2Items.SCEPTER_EMPTY : Phase2Items.LOKI_SCEPTER), Prediction.SERVER_ONLY);
		Speech.say(player, name, "story.mcu.nick_fury.scepter");
	}

	/** @return whether that is given to them now: it only ever is once */
	public static boolean giveOnce(ServerPlayer player, String what) {
		String given = "given:" + what;
		if (progress(player).deed(given) > 0) return false;
		update(player, p -> p.atLeast(given, 1));
		return true;
	}

	private static void remindOfAll(ServerPlayer player, Story story) {
		for (Story.Entry entry : story.open(progress(player))) for (Goal goal : entry.mission().goals()) remember(player, goal);
	}

	/** For operators: everything of that mission, as if it had been done. All of them when it is null. */
	static int skip(ServerPlayer player, String mission) {
		int count = 0;
		for (Story.Entry entry : of(player.registryAccess()).entries()) {
			if (mission != null && !entry.id().equals(mission) || progress(player).isDone(entry.id())) continue;
			update(player, progress -> progress.finish(entry.id()));
			count++;
		}
		return count;
	}

	static void restart(ServerPlayer player) {
		player.setAttached(McuAttachments.STORY, StoryProgress.NEW);
	}

	static List<String> missions(MinecraftServer server) {
		return of(server.registryAccess()).entries().stream().map(Story.Entry::id).toList();
	}
}
