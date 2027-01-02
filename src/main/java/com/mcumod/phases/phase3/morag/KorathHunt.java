package com.mcumod.phases.phase3.morag;

import com.mcumod.McuMod;
import com.mcumod.core.McuSounds;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase2.morag.LightBlock;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.UniqueStones;
import com.mcumod.phases.phase3.morag.KorathRules.Stage;
import com.mcumod.phases.phase3.morag.TempleWays.Place;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.world.Garrison;
import com.mojang.brigadier.context.CommandContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Korath and his men after the Orb: they come from outside once somebody has taken it, walk in, fight as far as the place where ships come down, and go
 * when everybody has. All it has to remember is a {@link HuntState}, kept with Morag. They are never put down nor taken away where somebody would see it.
 */
public final class KorathHunt {

	/** On Morag. Saved, server-only. */
	public static final AttachmentType<HuntState> STATE = AttachmentRegistry.create(McuMod.id("korath"), b -> b.persistent(HuntState.CODEC));
	private static final Map<ServerLevel, KorathHunt> NOW = new WeakHashMap<>();
	/** Seconds after which one that is not loaded any more is taken off the list, and after which one who does not get on is helped. */
	private static final int MISSING = 45, STUCK = 10;
	/** Those who go do it out of sight, and that far from everybody; after so many ticks, out of sight is enough. */
	private static final int FAR = 16, GONE = 600;
	private static final double SIGHT = 200, CLOSE = 24, WALKS = 1.05, FOLLOWS = 1.25, RUNS = 1.3;
	private static final AABB TEMPLE = new AABB(-22, 46, -88, 40, 86, 2);
	private static final BlockPos FIELD = new BlockPos(0, Tide.HIGH + 1, -60), WAY_OUT = new BlockPos(23, Tide.HIGH + 1, -45);

	private record Halt(Vec3 at, int seconds) {
	}

	private final ServerLevel level;
	private final Set<UUID> soldiers = new LinkedHashSet<>();
	private final Map<UUID, Integer> unseen = new HashMap<>();
	private final Map<UUID, Halt> halts = new HashMap<>();
	private boolean beaten, sought, second, met;
	private Stage stage;
	private int clock, owed, deserted;
	private UUID korath;

	private KorathHunt(ServerLevel level) {
		this.level = level;
		HuntState state = level.getAttachedOrElse(STATE, HuntState.NONE);
		beaten = state.beaten();
		sought = state.sought();
		stage = state.stage();
		clock = state.clock();
		korath = state.korath().orElse(null);
		soldiers.addAll(state.soldiers());
		second = state.second();
		owed = state.owed();
	}

	private void save() {
		HuntState now = new HuntState(beaten, sought, stage, clock, Optional.ofNullable(korath), List.copyOf(soldiers), second, owed);
		if (!now.equals(level.getAttachedOrElse(STATE, HuntState.NONE))) level.setAttached(STATE, now);
	}

	static void register() {
		OrbTaken.EVENT.register((level, player, stand) -> {
			if (player.isCreative() || !Morag.isMorag(level)) return;
			of(level).taken();
		});
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (Morag.isMorag(level)) of(level).tick();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> NOW.clear());
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("mcu").then(Commands.literal("korath").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("start").executes(c -> say(c, "started", hunt -> {
					hunt.vanish();
					hunt.beaten = false;
					hunt.taken();
				})))
				.then(Commands.literal("stop").executes(c -> say(c, "stopped", hunt -> {
					hunt.vanish();
					hunt.sought = false;
					hunt.save();
				})))
				.then(Commands.literal("beaten").executes(c -> say(c, "gone", hunt -> {
					hunt.vanish();
					hunt.beaten = true;
					hunt.save();
				}))))));
	}

	private static int say(CommandContext<CommandSourceStack> context, String what, Consumer<KorathHunt> does) {
		ServerLevel morag = Universes.get(context.getSource().getLevel(), Morag.KEY);
		if (morag == null) return 0;
		does.accept(of(morag));
		context.getSource().sendSuccess(() -> Component.translatable("message.mcu.korath_" + what), true);
		return 1;
	}

	private static KorathHunt of(ServerLevel level) {
		return NOW.computeIfAbsent(level, KorathHunt::new);
	}

	// ------------------------------------------------------------------------------------------------ what his men and he ask

	/** Whether that one belongs to what goes on. All the others who say they do are gone with theirs. */
	static boolean has(ServerLevel level, UUID one) {
		KorathHunt hunt = of(level);
		return hunt.soldiers.contains(one) || one.equals(hunt.korath);
	}

	static boolean fights(ServerLevel level) {
		return of(level).stage == Stage.FIGHT;
	}

	/** Somebody whom they are after: of this world, not in creative mode, and not further than where ships come down. */
	static boolean isFoe(ServerPlayer player) {
		return Stories.takesPart(player) && !player.isCreative() && KorathRules.isInGrounds(player.getX(), player.getY(), player.getZ());
	}

	/** Somebody strikes one of them on their way. */
	static void struck(ServerLevel level) {
		KorathHunt hunt = of(level);
		if (hunt.stage == Stage.COMES) hunt.met = true;
	}

	static void fell(ServerLevel level, UUID soldier) {
		of(level).soldiers.remove(soldier);
	}

	/** Half beaten, he calls for the rest of them. Once. */
	static void calls(ServerLevel level) {
		KorathHunt hunt = of(level);
		if (hunt.second) return;
		hunt.second = true;
		hunt.owed = KorathRules.SECOND_GROUP;
		hunt.save();
	}

	/** In this world, once and for all. Those of his who still stand run. */
	static void beaten(ServerLevel level) {
		KorathHunt hunt = of(level);
		hunt.beaten = true;
		hunt.korath = null;
		hunt.owed = 0;
		hunt.enter(Stage.LEAVES);
	}

	/** To there, or to the next place on the way. The light that shuts it is put out before them. */
	static void walk(ServerLevel level, Trooper one, Vec3 to, double speed) {
		// Near enough to find the way alone: from one of these places to the next one would turn one's back on somebody close by.
		if (one.position().distanceTo(to) < CLOSE) {
			Path way = one.getNavigation().createPath(to.x, to.y, to.z, 1);
			if (way != null && way.canReach()) {
				one.getNavigation().moveTo(way, speed);
				return;
			}
		}
		int surface = Tide.surface(level.getGameTime());
		Place goal = TempleWays.near(to.x, to.y, to.z), here = TempleWays.near(one.getX(), one.getY(), one.getZ()), next = TempleWays.onTheWay(one.getX(), one.getY(), one.getZ(), goal, surface);
		if (next == null) one.getNavigation().moveTo(to.x, to.y, to.z, speed);
		else one.getNavigation().moveTo(next.x + 0.5, next.y, next.z + 0.5, speed);
		if (here == goal) return;
		List<Place> way = TempleWays.way(here, goal, surface);
		if (!TempleWays.isShut(way.get(0), way.get(1))) return;
		BlockPos light = way.get(0) == Place.INNER || way.get(0) == Place.FIELD ? FIELD : WAY_OUT;
		if (Vec3.atCenterOf(light).distanceTo(one.position()) < 4.5) LightBlock.putOut(level, light);
	}

	// ------------------------------------------------------------------------------------------------ as time goes

	private void enter(Stage to) {
		stage = to;
		clock = 0;
		met = false;
		save();
	}

	private void taken() {
		if (beaten) return;
		sought = true;
		if (stage == Stage.AWAY && level.getDifficulty() != Difficulty.PEACEFUL) enter(Stage.LANDS);
		save();
	}

	private List<ServerPlayer> foes() {
		return level.players().stream().filter(KorathHunt::isFoe).toList();
	}

	private void tick() {
		long time = level.getGameTime();
		if (stage == Stage.AWAY) {
			if (beaten || !sought || time % 20 != 0 || level.getDifficulty() == Difficulty.PEACEFUL) return;
			List<ServerPlayer> foes = foes();
			if (KorathRules.comes(false, false, true, foes.stream().anyMatch(p -> UniqueStones.onThem(p).contains(InfinityStone.POWER)), isSoughtBy(foes))) enter(Stage.LANDS);
			return;
		}
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			vanish();
			return;
		}
		clock++;
		List<ServerPlayer> foes = foes();
		deserted = foes.isEmpty() ? deserted + 1 : 0;
		if (level.players().isEmpty() && deserted > 100 || stage == Stage.LANDS && deserted > KorathRules.DESERTED) {
			// Nobody to see it. Those who are not loaded go as soon as they are.
			vanish();
			return;
		}
		if (time % 20 == 0) {
			muster();
			if (stage == Stage.COMES || stage == Stage.FIGHT) mine().forEach(one -> help(one, foes));
			save();
		}
		switch (stage) {
			case LANDS -> lands(foes);
			case COMES -> comes(foes);
			case FIGHT -> fight(foes);
			case LEAVES -> leave(foes);
			case AWAY -> { }
		}
		Stage next = KorathRules.after(stage, clock, !foes.isEmpty(), deserted, met, soldiers.size() + (korath == null ? 0 : 1));
		if (next == stage) return;
		if (next == Stage.AWAY) vanish();
		else {
			enter(next);
			if (next == Stage.FIGHT) speak(foes);
			else if (leader() != null) leader().march();
		}
	}

	/** It lies in the temple, and somebody is there for it. */
	private boolean isSoughtBy(List<ServerPlayer> foes) {
		return foes.stream().anyMatch(p -> KorathRules.isInTemple(p.getX(), p.getY(), p.getZ()))
				&& !level.getEntitiesOfClass(ItemEntity.class, TEMPLE, item -> UniqueStones.in(item.getItem()).contains(InfinityStone.POWER)).isEmpty();
	}

	/** Nothing of it is there any more; it may begin again. */
	private void vanish() {
		mine().forEach(Trooper::discard);
		soldiers.clear();
		korath = null;
		second = false;
		owed = deserted = 0;
		unseen.clear();
		halts.clear();
		enter(Stage.AWAY);
	}

	private Korath leader() {
		return korath != null && level.getEntity(korath) instanceof Korath one ? one : null;
	}

	/** Those who are loaded, him first. */
	private List<Trooper> mine() {
		List<Trooper> all = new ArrayList<>();
		if (leader() != null) all.add(leader());
		for (UUID one : soldiers) if (level.getEntity(one) instanceof Sakaaran soldier) all.add(soldier);
		return all;
	}

	private void muster() {
		int most = stage == Stage.LEAVES ? 2 : MISSING;
		soldiers.removeIf(one -> isLost(one, most));
		if (korath == null || !isLost(korath, most)) return;
		korath = null;
		if (stage != Stage.LEAVES) enter(Stage.LEAVES);
	}

	private boolean isLost(UUID one, int most) {
		if (level.getEntity(one) != null) {
			unseen.remove(one);
			return false;
		}
		return unseen.merge(one, 1, Integer::sum) > most;
	}

	// ------------------------------------------------------------------------------------------------ they come

	private void lands(List<ServerPlayer> foes) {
		if (clock == 2) for (ServerPlayer player : foes) {
			Vec3 way = new Vec3(Place.DOOR.x, player.getY() + 12, Place.DOOR.z).subtract(player.position()).normalize().scale(12).add(player.position());
			player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(McuSounds.KORATH_SHIP), SoundSource.HOSTILE, way.x, way.y, way.z, 2f, 1f, level.getRandom().nextLong()));
		}
		if (clock == 50) for (ServerPlayer player : foes) {
			Alerts.send(player, new Alert(Component.translatable("alert.mcu.korath_lands"), Component.translatable("alert.mcu.korath_lands.text"), Alert.HOSTILE, SoundEvents.RAVAGER_STEP, 130));
		}
		if (clock >= KorathRules.ENGINES && clock % 10 == 0 && !foes.isEmpty() && place(foes, KorathRules.SOLDIERS, true)) enter(Stage.COMES);
	}

	private boolean place(List<ServerPlayer> foes, int count, boolean lead) {
		List<Place> all = new ArrayList<>(KorathRules.entrances(level.getGameTime()));
		if (foes.stream().noneMatch(p -> KorathRules.isInTemple(p.getX(), p.getY(), p.getZ()))) all.sort(Comparator.comparingDouble(at -> away(at, foes)));
		for (Place at : all) {
			if (away(at, foes) < 18) continue;
			List<Vec3> spots = spots(at, count + (lead ? 1 : 0));
			if (spots == null) continue;
			Vec3 to = foes.getFirst().position();
			for (int i = 0; i < spots.size(); i++) {
				boolean him = lead && i == 0;
				Trooper one = (him ? MoragEntities.KORATH : MoragEntities.SAKAARAN).create(level, EntitySpawnReason.EVENT);
				if (one == null) return false;
				float yaw = (float) Math.toDegrees(Math.atan2(spots.get(i).x - to.x, to.z - spots.get(i).z));
				one.snapTo(spots.get(i).x, spots.get(i).y, spots.get(i).z, yaw, 0);
				one.setYHeadRot(yaw);
				one.setYBodyRot(yaw);
				if (him) {
					((Korath) one).enlist();
					korath = one.getUUID();
				} else {
					((Sakaaran) one).enlist();
					soldiers.add(one.getUUID());
				}
				level.addFreshEntity(one);
			}
			save();
			return true;
		}
		return false;
	}

	private static double away(Place at, List<ServerPlayer> all) {
		return all.stream().mapToDouble(p -> p.position().distanceTo(new Vec3(at.x + 0.5, at.y, at.z + 0.5))).min().orElse(99);
	}

	/** Dry, on the ground, seen by nobody: null if there is no room for all of them. */
	private List<Vec3> spots(Place at, int count) {
		Vec3 middle = new Vec3(at.x + 0.5, at.y, at.z + 0.5);
		if (!level.isPositionEntityTicking(BlockPos.containing(middle))) return null;
		List<Vec3> all = new ArrayList<>();
		for (int i = 0; i < 40 && all.size() < count; i++) {
			Vec3 one = Garrison.spot(level, middle, 0, 3.4, 6);
			if (one == null || Math.abs(one.y - at.y) > 2.5 || all.stream().anyMatch(other -> other.distanceTo(one) < 0.9)) continue;
			if (isSeen(one)) return null;
			all.add(one);
		}
		return all.size() < count ? null : all;
	}

	/** By anybody at all, whichever way they look: they may turn around. */
	private boolean isSeen(Vec3 feet) {
		for (ServerPlayer player : level.players()) {
			Vec3 eyes = player.getEyePosition();
			if (eyes.distanceTo(feet) > SIGHT) continue;
			if (eyes.distanceTo(feet) < 4) return true;
			for (double up : new double[]{0.2, 1.1, 2}) {
				if (level.clip(new ClipContext(eyes, feet.add(0, up, 0), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) return true;
			}
		}
		return false;
	}

	private void comes(List<ServerPlayer> foes) {
		if (foes.isEmpty()) return;
		for (Trooper one : mine()) {
			ServerPlayer near = nearest(one, foes);
			if (near.distanceTo(one) < KorathRules.SPEAKS && one.hasLineOfSight(near)) met = true;
			if (clock % 10 == one.getId() % 10) walk(level, one, near.position(), WALKS);
		}
	}

	private static ServerPlayer nearest(Trooper one, List<ServerPlayer> foes) {
		return foes.stream().min(Comparator.comparingDouble(one::distanceToSqr)).orElseThrow();
	}

	/** Said once each time they come. */
	private void speak(List<ServerPlayer> foes) {
		Korath one = leader();
		if (one == null) return;
		one.unleash();
		foes.forEach(player -> Stories.hear(player, one.getDisplayName(), "story.mcu.korath.comes"));
	}

	// ------------------------------------------------------------------------------------------------ they fight, they go

	private void fight(List<ServerPlayer> foes) {
		if (foes.isEmpty()) return;
		if (leader() != null && leader().isWaiting()) leader().unleash();
		if (owed > 0 && clock % 10 == 0 && place(foes, owed, false)) {
			owed = 0;
			save();
		}
		for (Trooper one : mine()) if (one instanceof Sakaaran && one.getTarget() == null && clock % 10 == one.getId() % 10) walk(level, one, nearest(one, foes).position(), FOLLOWS);
	}

	private void leave(List<ServerPlayer> foes) {
		if (!beaten && !foes.isEmpty() && leader() != null) {
			enter(Stage.FIGHT);
			leader().unleash();
			return;
		}
		List<double[]> all = level.players().stream().map(p -> new double[]{p.getX(), p.getY(), p.getZ()}).toList();
		int surface = Tide.surface(level.getGameTime());
		for (Trooper one : mine()) {
			if (one instanceof Korath him) him.march();
			one.setTarget(null);
			if (clock % 10 != one.getId() % 10) continue;
			// Behind the next pillar is not far enough: they may be there still when one looks.
			if (!isSeen(one.position()) && (clock > GONE || level.players().stream().noneMatch(p -> p.distanceTo(one) < FAR))) {
				one.discard();
				soldiers.remove(one.getUUID());
				if (one.getUUID().equals(korath)) korath = null;
				continue;
			}
			Place exit = KorathRules.exit(one.getX(), one.getY(), one.getZ(), all, surface);
			if (exit != null) walk(level, one, new Vec3(exit.x + 0.5, exit.y, exit.z + 0.5), RUNS);
		}
	}

	/** One who does not get on, or has been thrown out of reach: a few steps further if nobody sees it, else he leaps back. */
	private void help(Trooper one, List<ServerPlayer> foes) {
		Halt before = halts.get(one.getUUID());
		boolean busy = one.getTarget() != null && one.hasLineOfSight(one.getTarget()), out = !KorathRules.isInGrounds(one.getX(), one.getY(), one.getZ());
		if (before == null || !out && (busy || before.at.distanceTo(one.position()) > 2)) {
			halts.put(one.getUUID(), new Halt(one.position(), 0));
			return;
		}
		halts.put(one.getUUID(), new Halt(before.at, before.seconds + 1));
		if (before.seconds < STUCK || foes.isEmpty()) return;
		Vec3 to = nearest(one, foes).position();
		Place next = TempleWays.onTheWay(one.getX(), one.getY(), one.getZ(), TempleWays.near(to.x, to.y, to.z), Tide.surface(level.getGameTime()));
		if (next == null) next = TempleWays.near(one.getX(), one.getY(), one.getZ());
		Vec3 at = Garrison.spot(level, new Vec3(next.x + 0.5, next.y, next.z + 0.5), 0, 2.5, 12);
		if (at == null) at = new Vec3(next.x + 0.5, next.y, next.z + 0.5);
		if (!isSeen(one.position()) && !isSeen(at)) one.teleportTo(at.x, at.y, at.z);
		else if (one instanceof Korath him && at.distanceTo(one.position()) < 26) him.vault(at);
		halts.remove(one.getUUID());
	}
}
