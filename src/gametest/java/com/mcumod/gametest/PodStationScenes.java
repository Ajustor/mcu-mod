package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.anim.PodPose;
import com.mcumod.client.anim.PodSight;
import com.mcumod.client.anim.PodStep;
import com.mcumod.client.assistant.AssistantHud;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.PodLaunch;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.core.suit.PodSortie.Phase;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.jarvis.Answer;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.JarvisRelayBlockEntity;
import com.mcumod.phases.stark.jarvis.JarvisServerBlock;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.Probes;
import com.mcumod.phases.stark.jarvis.ServerState;
import com.mcumod.phases.stark.jarvis.talk.Departures;
import com.mcumod.phases.stark.jarvis.talk.Routine.Kind;
import com.mcumod.phases.stark.jarvis.talk.Routine.Step;
import com.mcumod.phases.stark.jarvis.talk.Routine;
import com.mcumod.phases.stark.jarvis.talk.RoutinePayloads;
import com.mcumod.phases.stark.station.KnownStation;
import com.mcumod.phases.stark.station.PodCells;
import com.mcumod.phases.stark.station.PodStationBlock;
import com.mcumod.phases.stark.station.PodStationBlockEntity;
import com.mcumod.phases.stark.station.PodStationItem;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import team.reborn.energy.api.EnergyStorage;

/**
 * The ramp of the pod of the Mark VII: what it takes and refuses, how its pod leaves, comes and goes home, and what becomes of the suit when
 * that is cut short. The pieces are counted at the end of every tick of the server, in every land; and at every tick of the client there is
 * one pod in the world, that never jumps. Parts of {@code podstation}: block, trips, falls, jarvis, mishaps, far, save, films.
 */
final class PodStationScenes extends HeroScenes {

	private static final int SUIT = 4, NEAR = 5;
	private static final double X = 60.5, Z = 0.5;

	/** Looked at every tick of the server. */
	private static volatile int least, most;
	private static volatile BlockPos ramp;
	private static final Set<SuitCarrier> CARRIERS = new HashSet<>();
	/** Looked at every tick of the client: what the ramp was doing, one thing after the other, and what went wrong with what is seen. */
	private static final List<Phase> SEEN = new ArrayList<>();
	private static final List<String> WRONG = new ArrayList<>();
	/** Each of those ticks, for when something was: what the ramp says, who is there, and where the pod is. */
	private static final List<String> TICKS = new ArrayList<>();
	private static Vec3 pod, speed;
	private static Player viewer;
	/** The largest change of its move, the largest move, and the farthest from where it was said to be. */
	private static double jolt, fastest, behind;
	/** It has been to be seen since its ramp is there: whoever arrives while it is around somebody may have their land, and them, well after that. */
	private static boolean shown;
	/** Ticks it was not to be seen; and ticks its ramp was not, since it was: back from the dead, everything around is read again. */
	private static int gap, blind;
	/** Where it was once whoever looks was back, and what its ramp was doing. */
	private static String back = "";
	private static double farther, across;
	/** Called in a fall, it comes from the sky at once, while the ramp still shows it leave: two of them for that long. */
	private static boolean falls;
	/** After somebody who falls it goes as fast as they do, and more. */
	private static boolean dives;
	private static Function<Vec3, Vec3[]> camera;
	private static boolean watching;
	/** Broken, its pod is still seen for a moment. */
	private static PodStationBlockEntity last;
	/** Blocks a tick, and what of that may change in one: at its usual, then after somebody who falls. */
	private static final double FAST = 5.5, JOLT = 1.6, FAST_FALL = 10, JOLT_FALL = 3;

	private PodStationScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		ramp = PodCells.main(new BlockPos(60, y, -12), 0, 0, 0, Direction.SOUTH);
	}

	/** From now on, in this game, for the ramp there: also with two players, whose games each have their own. */
	static void follow(BlockPos corner) {
		ramp = PodCells.main(corner, 0, 0, 0, Direction.SOUTH);
		least = most = SUIT;
		if (!watching) {
			ServerTickEvents.END_SERVER_TICK.register(PodStationScenes::look);
			ClientTickEvents.END_CLIENT_TICK.register(PodStationScenes::look);
		}
		watching = true;
	}

	/** On the client: what was seen since this was last asked, what the ramp did first and what was wrong last. */
	static List<String> told() {
		List<String> all = new ArrayList<>();
		for (Phase phase : SEEN) all.add(phase.name());
		all.addAll(WRONG);
		if (gap > 0) all.add("unseen for " + gap);
		if (gap > 0 || !WRONG.isEmpty()) note();
		McuMod.LOGGER.info("[check] the pod: {}", moves());
		forget();
		return all;
	}

	private static void note() {
		McuMod.LOGGER.info("[check] note: tick by tick {}", String.join(", ", TICKS));
	}

	private static void forget() {
		SEEN.clear();
		WRONG.clear();
		TICKS.clear();
		pod = speed = null;
		jolt = fastest = behind = farther = across = 0;
		gap = blind = 0;
		back = "";
	}

	private static String moves() {
		return String.format(java.util.Locale.ROOT, "at most %.2f blocks a tick and %.2f of a jolt, %.2f from where it was said to be, unseen for %d", fastest, jolt, behind, gap);
	}

	/** On the server: the fewest and the most pieces at any tick, how many are in the ramp, and what that does. */
	static String count(MinecraftServer server) {
		if (!(server.overworld().getBlockEntity(ramp) instanceof PodStationBlockEntity station)) return least + " " + most + " -1 -1";
		return least + " " + most + " " + (SUIT - station.missing().size()) + " " + station.sortie().phase().ordinal();
	}

	/** A ramp of theirs with its suit, and the bracelets, empty. */
	static void give(ServerPlayer p, BlockPos corner) {
		HeroPowers.grantPath(p, IronManAbilities.PATH);
		maxOut(p, IronManAbilities.PATH);
		Gear.set(p, GearSlot.WRISTS, new ItemStack(Phase2Items.MARK_7_BRACELETS));
		PodStationBlockEntity station = PodStationItem.set(p.level(), corner, Direction.SOUTH);
		follow(corner);
		hold(p, ItemStack.EMPTY, () -> use(p));
		List<ItemStack> suit = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) suit.add(piece(piece));
		if (!station.accept(p.getUUID(), suit)) McuMod.LOGGER.error("[check] FAIL the ramp refused the suit");
	}

	static void play(ClientGameTestContext ctx) {
		follow(new BlockPos(60, 0, -12));
		String part = Played.part("");
		boolean all = part.isEmpty();
		int ground, failures;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			PodStationScenes scenes = new PodStationScenes(ctx, sp, ground);
			scenes.stage();
			if (all || part.equals("block")) scenes.block();
			if (all || part.equals("trips")) scenes.trips();
			if (all || part.equals("falls")) scenes.falls();
			if (all || part.equals("jarvis")) scenes.jarvis();
			if (all || part.equals("mishaps")) scenes.mishaps();
			if (all || part.equals("far")) scenes.far();
			if (part.equals("films")) scenes.films();
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		for (Stop stop : all || part.equals("save") ? Stop.values() : new Stop[0]) {
			try (TestSingleplayerContext sp = save.open()) {
				sp.getConnection().waitForChunksRender();
				PodStationScenes scenes = new PodStationScenes(ctx, sp, ground);
				scenes.stops(stop);
				failures += scenes.failures;
				save = sp.getWorldSave();
			}
			try (TestSingleplayerContext sp = save.open()) {
				sp.getConnection().waitForChunksRender();
				PodStationScenes scenes = new PodStationScenes(ctx, sp, ground);
				scenes.again(stop);
				failures += scenes.failures;
				save = sp.getWorldSave();
			}
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	// ------------------------------------------------------------------------------------------------ every tick

	private static int one(ItemStack stack) {
		int n = Phase1Items.SUITS.get(Phase1Suits.MARK_VII.id()).containsValue(stack.getItem()) ? stack.getCount() : 0;
		for (ItemStack in : SuitCarrierItem.contents(stack)) n += one(in);
		return n;
	}

	private static int everywhere(MinecraftServer server) {
		int n = 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) n += one(p.getInventory().getItem(i));
			for (SuitPiece piece : SuitPiece.values()) n += one(UnderSuit.get(p, piece));
			for (GearSlot slot : GearSlot.values()) n += one(Gear.get(p, slot));
		}
		for (ServerLevel level : server.getAllLevels()) {
			n += Stations.of(level).inTransit().mapToInt(PodStationScenes::one).sum();
			for (Entity e : level.getAllEntities()) {
				if (e instanceof SuitCarrier carrier) CARRIERS.add(carrier);
				if (e instanceof SuitSentry suit) for (ItemStack piece : suit.worn()) n += one(piece);
				if (e instanceof ItemEntity item) n += one(item.getItem());
			}
		}
		if (ramp != null) {
			ServerLevel land = server.overworld();
			if (land.getChunkSource().getChunkNow(ramp.getX() >> 4, ramp.getZ() >> 4) == null) {
				for (ServerPlayer p : server.getPlayerList().getPlayers()) for (KnownStation station : Stations.of(land).of(p.getUUID())) if (station.pos().equals(ramp)) n += pieces(station.mask());
			} else if (land.getBlockEntity(ramp) instanceof SuitStationBlockEntity station) for (SuitPiece piece : SuitPiece.values()) n += one(station.piece(piece));
		}
		CARRIERS.removeIf(carrier -> carrier.isRemoved() || carrier.level().getServer() != server);
		for (SuitCarrier carrier : CARRIERS) for (ItemStack held : carrier.held()) n += one(held);
		return n;
	}

	private static int pieces(int mask) {
		return (int) SuitPart.of(mask).stream().map(SuitPart::piece).distinct().count();
	}

	private static void look(MinecraftServer server) {
		int n = everywhere(server);
		least = Math.min(least, n);
		most = Math.max(most, n);
	}

	private static PodStationBlockEntity seen(Minecraft mc) {
		return ramp != null && mc.level != null && mc.level.getBlockEntity(ramp) instanceof PodStationBlockEntity station ? station : null;
	}

	private static void look(Minecraft mc) {
		if (mc.player == null) return;
		if (camera != null) {
			Vec3[] at = camera.apply(mc.player.position());
			FixedCamera.put(mc, at[0], at[1], 50);
		}
		PodStationBlockEntity station = seen(mc);
		if (station == null && last != null && last.getLevel() == mc.level && PodSight.of(last) != null) station = last;
		last = station;
		if (station == null) {
			blind++;
			speed = null;
			shown = false;
			if (TICKS.size() < 1000) TICKS.add(mc.level.getGameTime() + " no ramp");
			return;
		}
		Phase phase = station.sortie().phase();
		if (SEEN.isEmpty() || SEEN.getLast() != phase) SEEN.add(phase);
		PodSight sight = PodSight.of(station);
		Vec3[] both = sight == null ? new Vec3[2] : sight.seen(1f);
		if (TICKS.size() < 1000) TICKS.add(tick(mc, station, both));
		if (viewer != null && viewer != mc.player && both[0] == null && both[1] == null) {
			blind++;
			return;
		}
		int drawn = drawn(mc, station, sight);
		if (phase.isOut() && drawn > 1 && !(falls && phase == Phase.LEAVES)) wrong(drawn + " pods in " + phase + " " + station.sortie().ticks());
		if (drawn == 0 && (both[0] != null || both[1] != null)) wrong("none in " + phase + " " + station.sortie().ticks());
		Vec3 now = both[0] != null ? both[0] : both[1];
		boolean again = viewer != mc.player && viewer != null && now != null;
		if (again) {
			back = phase + " " + station.sortie().ticks() + " at " + now;
			across = pod == null ? Double.MAX_VALUE : now.distanceTo(pod);
			speed = null; // the game stands still for a moment then: only its place counts
			farther = now.distanceTo(station.middle().add(0, com.mcumod.core.suit.PodLaunch.HIGH, 0));
		}
		if (now != null) viewer = mc.player;
		shown |= now != null;
		if (now == null) {
			if (phase == Phase.SERVES && shown || phase == Phase.BRINGS || phase == Phase.FETCHES || phase == Phase.RETURNS || phase == Phase.DIVES) gap++;
			pod = speed = null;
			return;
		}
		behind = Math.max(behind, sight.behind(1f));
		if (pod != null && !(falls && phase == Phase.LEAVES)) {
			Vec3 goes = now.subtract(pod).scale(1.0 / (blind + 1));
			String what = "in " + phase + " " + station.sortie().ticks() + " it goes by " + speed + " then " + goes + " at " + now + (blind > 0 ? ", " + blind + " ticks later" : "");
			fastest = Math.max(fastest, goes.length());
			if (goes.length() > (dives ? FAST_FALL : FAST)) wrong(what);
			else if (speed != null && blind == 0) { // it may have turned round while it was not to be seen
				double off = goes.distanceTo(speed);
				if (off > jolt) jolt = off;
				if (off > (dives ? JOLT_FALL : JOLT)) wrong(what);
			}
			speed = blind > 0 || again ? null : goes;
		}
		blind = 0;
		pod = now;
	}

	private static String tick(Minecraft mc, PodStationBlockEntity station, Vec3[] both) {
		StringBuilder all = new StringBuilder().append(mc.level.getGameTime()).append(' ').append(station.sortie().phase()).append(' ').append(station.sortie().ticks()).append('/').append(station.sortie().crossing())
				.append(" to ").append(station.target()).append(mc.level.getEntity(station.target()) == null ? " not there" : "").append(" by ").append(station.carrier());
		for (Entity e : mc.level.entitiesForRendering()) if (e instanceof SuitCarrier carrier) all.append(" [").append(carrier.getId()).append(" on ").append(carrier.podWearerId()).append(" at ").append(carrier.played(0f)).append(']');
		for (int i = 0; i < 2; i++) if (both[i] != null) all.append(String.format(java.util.Locale.ROOT, i == 0 ? " ramp %.2f %.2f %.2f" : " carrier %.2f %.2f %.2f", both[i].x, both[i].y, both[i].z));
		return all.toString();
	}

	/** By each of those that draw one, whatever they know of one another: the ramp, around each player, and around nobody. */
	private static int drawn(Minecraft mc, PodStationBlockEntity station, PodSight sight) {
		int all = sight != null && !station.isRemoved() && sight.hull(1f) != null ? 1 : 0;
		for (Player player : mc.level.players()) if (draws(PodStep.frame(player, 1f))) all++;
		for (Entity e : mc.level.entitiesForRendering()) if (e instanceof SuitCarrier carrier && draws(PodStep.alone(carrier, 1f))) all++;
		return all;
	}

	private static boolean draws(PodPose.Frame frame) {
		return frame != null && (frame.storing() ? frame.t() > 0 : frame.t() < PodSequence.GONE);
	}

	private static void wrong(String what) {
		if (WRONG.size() >= 12) return;
		WRONG.add(what);
		McuMod.LOGGER.info("[check] wrong: {}", what);
	}

	private void watch(int pieces) {
		server(p -> least = most = pieces);
		ctx.runOnClient(mc -> forget());
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private void stage() {
		for (String rule : List.of("spawn_mobs false", "advance_time false", "show_advancement_messages false", "send_command_feedback false", "immediate_respawn true", "natural_health_regeneration false")) command("gamerule " + rule);
		command("time set 4000");
		command("gamemode survival @a");
		command("fill 40 " + (y - 1) + " -30 80 " + (y - 1) + " 20 minecraft:light_gray_concrete");
	}

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private <T> T station(Function<PodStationBlockEntity, T> what) {
		return level(l -> what.apply((PodStationBlockEntity) l.getBlockEntity(ramp)));
	}

	private Phase phase() {
		return station(s -> s.sortie().phase());
	}

	private static BlockPos corner() {
		return PodCells.corner(ramp, Direction.SOUTH);
	}

	/** Nothing left of what came before; then the ramp, with that much of a suit, and the bracelets, empty. */
	private void ready(SuitPiece... pieces) {
		ctx.runOnClient(mc -> mc.options.renderDistance().set(NEAR));
		camera = null;
		until(400, () -> sp.getServer().computeOnServer(s -> {
			everywhere(s);
			return CARRIERS.isEmpty();
		}));
		server(p -> {
			for (BlockPos pos : PodCells.all(corner())) if (p.level().getBlockEntity(pos) instanceof PodStationBlockEntity station) {
				for (SuitPart part : SuitPart.values()) station.release(part);
				p.level().removeBlock(pos, false);
			}
		});
		command("kill @e[type=!minecraft:player]");
		command("tp @a " + X + " " + y + " " + Z + " 180 0");
		server(p -> {
			reset(p);
			for (GearSlot slot : GearSlot.values()) Gear.set(p, slot, ItemStack.EMPTY);
			p.getInventory().clearContent();
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(new ItemStack(Phase2Items.MARK_7_BRACELETS)));
			Gear.set(p, GearSlot.WRISTS, new ItemStack(Phase2Items.MARK_7_BRACELETS));
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
			PodStationItem.set(p.level(), corner(), Direction.SOUTH);
			PodStationBlockEntity station = (PodStationBlockEntity) p.level().getBlockEntity(ramp);
			hold(p, ItemStack.EMPTY, () -> use(p)); // it is theirs from now on
			List<ItemStack> suit = new ArrayList<>();
			for (SuitPiece piece : pieces) suit.add(new ItemStack(Phase1Items.piece(Phase1Suits.MARK_VII, piece)));
			if (!suit.isEmpty() && !station.accept(p.getUUID(), suit)) McuMod.LOGGER.error("[check] FAIL the ramp refused the suit");
		});
		view(CameraType.FIRST_PERSON, 180, 0);
		check("on their feet to begin with, and a ramp at rest", until(200, () -> phase() == Phase.HOME && on() == 0 && ctx.computeOnClient(mc -> !mc.player.getAbilities().flying && mc.player.onGround() && seen(mc) != null && seen(mc).isWhole() == (pieces.length == SUIT))));
		server(p -> p.setHealth(p.getMaxHealth()));
		watch(pieces.length);
	}

	private static void hold(ServerPlayer p, ItemStack with, Runnable then) {
		p.setItemInHand(InteractionHand.MAIN_HAND, with);
		then.run();
	}

	/** Clicks on the middle of it with what is in the hand. */
	private static void use(ServerPlayer p) {
		BlockPos at = corner().above();
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false);
		BlockState state = p.level().getBlockState(at);
		ItemStack with = p.getMainHandItem();
		if (with.isEmpty() || !state.useItemOn(with, p.level(), p, InteractionHand.MAIN_HAND, hit).consumesAction()) state.useWithoutItem(p.level(), p, hit);
	}

	/** Told to come, or to take the suit away. */
	private void call() {
		server(p -> {
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
			p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(new ItemStack(Phase2Items.MARK_7_BRACELETS)));
		});
		refill();
		ctx.waitTicks(2);
		hush();
		press(key(ActionSlot.SLOT_5), 0);
	}

	private static int on(ServerPlayer p) {
		int n = 0;
		for (SuitPiece piece : SuitPiece.values()) if (p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).is(Phase1Items.piece(Phase1Suits.MARK_VII, piece))) n++;
		return n;
	}

	private int on() {
		return sp.getServer().computeOnServer(s -> on(s.getPlayerList().getPlayers().getFirst()));
	}

	private boolean worn() {
		return on() == SUIT;
	}

	private boolean home() {
		return phase() == Phase.HOME && station(PodStationBlockEntity::isWhole) && on() == 0;
	}

	/** The suit is on, and the pod waits on its ramp without it. */
	private boolean served() {
		return phase() == Phase.HOME && worn() && station(station -> station.isEmpty() && station.isReserved());
	}

	private void reaches(Phase phase, int ticks) {
		check("it " + phase + " for " + ticks, until(400, () -> station(s -> s.sortie().phase() == phase && s.sortie().ticks() >= ticks)));
	}

	private void breakIt() {
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
			p.gameMode.destroyBlock(corner().above());
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		check("all twelve blocks are gone, and it is given back once", until(20, () -> level(l -> PodCells.all(corner()).stream().allMatch(pos -> l.getBlockState(pos).isAir())) && dropped(StarkBlocks.POD_STATION.asItem()) == 1));
	}

	/** On the ground, or picked up. */
	private int dropped(Item item) {
		return sp.getServer().computeOnServer(s -> {
			int n = 0;
			for (Entity e : s.overworld().getAllEntities()) if (e instanceof ItemEntity one && one.getItem().is(item)) n += one.getItem().getCount();
			for (ServerPlayer p : s.getPlayerList().getPlayers()) for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(item)) n += p.getInventory().getItem(i).getCount();
			return n;
		});
	}

	private boolean isInBracelets() {
		return test(p -> on(p) == 0 && SuitCarrierItem.contents(Gear.get(p, GearSlot.WRISTS)).size() == SUIT);
	}

	private String overlay() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = net.minecraft.client.gui.Hud.class.getDeclaredField("overlayMessageString");
				field.setAccessible(true);
				return field.get(mc.gui.hud) instanceof net.minecraft.network.chat.Component text ? text.getString() : "";
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	/** What is said from now on, not what was said before. */
	private void hush() {
		ctx.runOnClient(mc -> mc.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false));
	}

	private void says(String what, String said) {
		boolean ok = until(40, () -> overlay().contains(said));
		check(what + ": " + overlay(), ok);
	}

	/** Clicks on it with that, and reads what it answers. */
	private void click(ItemStack with, boolean crouching, String said) {
		hush();
		server(p -> {
			p.setShiftKeyDown(crouching);
			hold(p, with, () -> use(p));
			p.setShiftKeyDown(false);
		});
		if (said != null) says("it says \"" + said + "\"", said);
	}

	private static ItemStack piece(SuitPiece piece) {
		return new ItemStack(Phase1Items.piece(Phase1Suits.MARK_VII, piece));
	}

	/** The pieces were four at every tick, whoever had them; and the pod went that way, one pod that never jumps. */
	private void went(String what, boolean ok, Phase... way) {
		until(100, () -> { // back from the dead, one only hears of it with the land there
			Phase now = phase();
			return ctx.computeOnClient(mc -> seen(mc) != null && seen(mc).sortie().phase() == now);
		});
		ctx.waitTicks(2);
		List<Phase> seen = ctx.computeOnClient(mc -> List.copyOf(SEEN));
		List<String> wrong = ctx.computeOnClient(mc -> List.copyOf(WRONG));
		if (!wrong.isEmpty() || gap > 0 || way.length > 0 && !seen.equals(List.of(way))) ctx.runOnClient(mc -> note());
		check(what + ": " + seen + " " + wrong + ", " + ctx.computeOnClient(mc -> moves()) + ", " + least + " to " + most + " pieces", ok && wrong.isEmpty() && least == SUIT && most == SUIT && gap == 0 && (way.length == 0 || seen.equals(List.of(way))));
		watch(SUIT);
	}

	// ------------------------------------------------------------------------------------------------ the block

	private void place(ServerPlayer p, BlockPos at) {
		p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).add(0.3, -0.5, 0), Direction.UP, at.below(), false)));
	}

	private void block() {
		BlockPos clicked = new BlockPos(60, y, -11);
		command("setblock 61 " + (y + 2) + " -12 minecraft:stone");
		command("tp @a 60.5 " + y + " -8.5 180 20");
		server(p -> hold(p, new ItemStack(StarkBlocks.POD_STATION), () -> place(p, clicked)));
		says("something in the way, and it is said", "Stone is in the way");
		check("nothing is put down", level(l -> PodCells.all(corner()).stream().noneMatch(pos -> l.getBlockState(pos).is(StarkBlocks.POD_STATION))) && test(p -> p.getMainHandItem().getCount() == 1));
		command("setblock 61 " + (y + 2) + " -12 minecraft:air");
		server(p -> place(p, clicked));
		check("twelve blocks of it, facing them, out of one item", level(l -> PodCells.all(corner()).stream().allMatch(pos -> l.getBlockState(pos).is(StarkBlocks.POD_STATION) && PodStationBlock.of(l, pos) == l.getBlockEntity(ramp))) && test(p -> p.getMainHandItem().isEmpty()) && station(s -> s.front() == Direction.SOUTH));
		check("sockets at its back alone", level(l -> EnergyStorage.SIDED.find(l, corner(), Direction.NORTH) != null && EnergyStorage.SIDED.find(l, corner(), Direction.WEST) != null && EnergyStorage.SIDED.find(l, corner().east(), Direction.EAST) != null
				&& EnergyStorage.SIDED.find(l, corner().south(), Direction.SOUTH) == null && EnergyStorage.SIDED.find(l, corner().above(), Direction.NORTH) == null));
		click(ItemStack.EMPTY, false, "Put the pieces");
		click(new ItemStack(Phase1Items.piece(Phase2Suits.MARK_43, SuitPiece.CHEST)), false, "Only the Mark VII");
		check("a piece of another suit stays in the hand", station(SuitStationBlockEntity::isEmpty) && test(p -> !p.getMainHandItem().isEmpty()));
		for (SuitPiece piece : List.of(SuitPiece.CHEST, SuitPiece.LEGS, SuitPiece.BOOTS)) click(piece(piece), false, null);
		check("three pieces, each in its place", station(s -> s.missing().equals(List.of(SuitPiece.HELMET))) && test(p -> p.getMainHandItem().isEmpty()));
		click(ItemStack.EMPTY, false, "the helmet missing");
		server(p -> Gear.set(p, GearSlot.WRISTS, new ItemStack(Phase2Items.MARK_7_BRACELETS)));
		grant();
		call();
		says("not whole, it says why", "the helmet missing");
		check("and does not leave", phase() == Phase.HOME);
		click(piece(SuitPiece.HELMET), false, null);
		click(ItemStack.EMPTY, false, "Pod ready");
		check("whole, seen by whoever looks", until(20, () -> ctx.computeOnClient(mc -> seen(mc).isWhole() && seen(mc).isPodThere())));
		watch(SUIT);
		click(ItemStack.EMPTY, true, null);
		check("crouched, with an empty hand, a piece comes back", test(p -> one(p.getMainHandItem()) == 1) && station(s -> s.missing().size() == 1));
		server(p -> use(p));
		check("and goes in again", station(PodStationBlockEntity::isWhole));
		long charge = station(s -> SuitCharge.get(s.chest()));
		charge(500);
		call();
		says("nothing left in it: it says so", "of its charge left");
		check("and it does not leave", phase() == Phase.HOME && station(PodStationBlockEntity::isWhole));
		charge(charge);
		current();
		breakIt();
		check("its suit is on the ground, whole", until(20, () -> everywhereNow() == SUIT));
		command("kill @e[type=minecraft:item]");
		server(p -> p.getInventory().clearContent());

		ready();
		command("setblock 61 " + (y + 2) + " -12 minecraft:air");
		check("one block of it taken away by a command, the rest goes too, and is given back once", until(60, () -> level(l -> PodCells.all(corner()).stream().allMatch(pos -> l.getBlockState(pos).isAir())) && dropped(StarkBlocks.POD_STATION.asItem()) == 1));
	}

	/** In the suit that is there; it hears of it as a piece comes and goes. */
	private void charge(long charge) {
		server(p -> SuitCharge.set(((PodStationBlockEntity) p.level().getBlockEntity(ramp)).chest(), charge));
		click(ItemStack.EMPTY, true, null);
		server(PodStationScenes::use);
		check("whole again, with " + charge + " FE", station(PodStationBlockEntity::isWhole));
	}

	private int onTheGround() {
		return sp.getServer().computeOnServer(s -> {
			int n = 0;
			for (Entity e : s.overworld().getAllEntities()) if (e instanceof ItemEntity item) n += one(item.getItem());
			return n;
		});
	}

	private int everywhereNow() {
		return sp.getServer().computeOnServer(PodStationScenes::everywhere);
	}

	private void grant() {
		server(p -> {
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
		});
	}

	/** Beside a charging station, with the same suit, as worn, and the same current: they do the same, tick for tick. */
	private void current() {
		BlockPos station = new BlockPos(66, y, -12);
		for (BlockPos at : List.of(corner(), station)) {
			String x = at.getX() + " " + y + " ";
			command("setblock " + x + "-14 mcu:arc_generator[facing=north,reactor=4]");
			String metals = "{Items:[{Slot:0b,id:'minecraft:iron_ingot',count:64},{Slot:1b,id:'minecraft:gold_ingot',count:64},{Slot:2b,id:'mcu:gold_titanium_ingot',count:64},{Slot:3b,id:'mcu:titanium_ingot',count:64}]}";
			command("setblock " + (at.getX() - 1) + " " + y + " " + (at == station ? -12 : -11) + " minecraft:barrel" + metals);
		}
		server(p -> {
			PodStationBlockEntity here = (PodStationBlockEntity) p.level().getBlockEntity(ramp);
			SuitPlace.set(p, station);
			for (SuitPiece piece : SuitPiece.values()) {
				here.piece(piece).setDamageValue(12);
				if (piece == SuitPiece.CHEST) SuitCharge.set(here.piece(piece), StarkPower.SUIT_CAPACITY - 4_000);
				SuitPlace.hang(p, station, here.piece(piece).copy());
			}
		});
		command("setblock " + corner().getX() + " " + y + " -13 mcu:stark_cable");
		command("setblock " + station.getX() + " " + y + " -13 mcu:stark_cable");
		int[] ticks = {0, 0};
		long started = level(ServerLevel::getGameTime);
		until(2400, () -> level(l -> {
			SuitStationBlockEntity[] both = {(SuitStationBlockEntity) l.getBlockEntity(ramp), (SuitStationBlockEntity) l.getBlockEntity(station)};
			for (int i = 0; i < 2; i++) if (ticks[i] == 0 && isAsNew(both[i])) ticks[i] = (int) (l.getGameTime() - started);
			return ticks[0] > 0 && ticks[1] > 0;
		}));
		check("charged and repaired, as fast as in a charging station: " + ticks[0] + " and " + ticks[1] + " ticks", ticks[0] > 20 && Math.abs(ticks[0] - ticks[1]) <= 4);
		int[] left = level(l -> new int[]{ingots(l, corner().offset(-1, 0, 1)), ingots(l, station.west())});
		check("for as much metal: " + left[0] + " and " + left[1] + " ingots are left", left[0] == left[1] && left[0] < 256);
		check("its lamps know it", until(40, () -> ctx.computeOnClient(mc -> seen(mc) != null && SuitCharge.percent(seen(mc).chest()) == 100)));
		command("fill 59 " + y + " -14 67 " + y + " -13 minecraft:air");
		server(p -> SuitPlace.empty(p.level(), station));
		command("setblock 66 " + y + " -12 minecraft:air");
		command("setblock 65 " + y + " -12 minecraft:air");
		command("setblock 59 " + y + " -11 minecraft:air");
		command("kill @e[type=minecraft:item]");
	}

	private static boolean isAsNew(SuitStationBlockEntity station) {
		for (SuitPiece piece : SuitPiece.values()) if (station.piece(piece).isEmpty() || station.piece(piece).isDamaged()) return false;
		return SuitCharge.get(station.chest()) == StarkPower.SUIT_CAPACITY;
	}

	private static int ingots(ServerLevel level, BlockPos at) {
		int n = 0;
		if (level.getBlockEntity(at) instanceof Container box) for (int i = 0; i < box.getContainerSize(); i++) n += box.getItem(i).getCount();
		return n;
	}

	/** The charging station beside it, by hand as a player does. */
	private static final class SuitPlace {
		static void set(ServerPlayer p, BlockPos at) {
			hold(p, new ItemStack(StarkBlocks.STATION), () -> p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(at), Direction.UP, at.below(), false))));
		}

		static void hang(ServerPlayer p, BlockPos at, ItemStack piece) {
			hold(p, piece, () -> click(p, at));
		}

		static void click(ServerPlayer p, BlockPos at) {
			BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at.above()), Direction.SOUTH, at.above(), false);
			BlockState state = p.level().getBlockState(at.above());
			ItemStack with = p.getMainHandItem();
			if (with.isEmpty() || !state.useItemOn(with, p.level(), p, InteractionHand.MAIN_HAND, hit).consumesAction()) state.useWithoutItem(p.level(), p, hit);
		}

		static void empty(ServerLevel level, BlockPos at) {
			if (level.getBlockEntity(at) instanceof SuitStationBlockEntity station) for (SuitPart part : SuitPart.values()) station.release(part);
		}
	}

	// ------------------------------------------------------------------------------------------------ there and back

	private void trips() {
		ready(SuitPiece.values());
		call();
		reaches(Phase.BRINGS, 10);
		check("not worn while it comes, and still in its ramp", on() == 0 && station(PodStationBlockEntity::isWhole));
		call();
		says("called twice: it is already on its way", "on its way");
		went("called", until(400, this::served), Phase.HOME, Phase.BRINGS, Phase.SERVES, Phase.RETURNS, Phase.HOME);
		check("the bracelets are still empty", test(p -> !SuitCarrierItem.isLoaded(Gear.get(p, GearSlot.WRISTS))));
		click(piece(SuitPiece.CHEST), false, "kept for its own suit");
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		check("no other Mark VII takes its place", station(SuitStationBlockEntity::isEmpty));
		click(ItemStack.EMPTY, false, "its suit is out");
		watch(SUIT);
		call();
		says("the empty pod comes for it", "coming to take the suit back");
		check("they keep it on until then", worn());
		went("sent away", until(400, this::home), Phase.HOME, Phase.FETCHES, Phase.SERVES, Phase.RETURNS, Phase.HOME);
		check("nothing is kept for it any more, and it has no mark", station(s -> !s.isReserved() && !s.chest().has(BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(McuMod.id("pod_station")))));

		// They change their mind while it flies.
		ready(SuitPiece.values());
		call();
		until(400, () -> phase() == Phase.RETURNS);
		ctx.waitTicks(5);
		call();
		went("sent away while the empty pod goes home", until(700, this::home), Phase.HOME, Phase.BRINGS, Phase.SERVES, Phase.RETURNS, Phase.FETCHES, Phase.SERVES, Phase.RETURNS, Phase.HOME);
		call();
		until(400, this::served);
		watch(SUIT);
		call();
		until(400, () -> phase() == Phase.RETURNS);
		ctx.waitTicks(5);
		call();
		went("called while it takes the suit home", until(700, this::served), Phase.HOME, Phase.FETCHES, Phase.SERVES, Phase.RETURNS, Phase.BRINGS, Phase.SERVES, Phase.RETURNS, Phase.HOME);

		// They walk, and look around.
		for (boolean brings : new boolean[]{true, false}) {
			if (brings) ready(SuitPiece.values());
			call();
			reaches(brings ? Phase.BRINGS : Phase.FETCHES, 20);
			ctx.getInput().holdKey(options -> options.keyUp);
			for (int i = 0; i < 30; i++) {
				if (i % 3 == 0) ctx.getInput().moveCursor(80, 0);
				ctx.waitTicks(1);
			}
			ctx.getInput().releaseKey(options -> options.keyUp);
			went((brings ? "called" : "sent away") + " while they walk in circles", until(500, brings ? this::served : this::home));
		}

		// Without the bracelets, by the key alone.
		ready(SuitPiece.values());
		server(p -> Gear.set(p, GearSlot.WRISTS, ItemStack.EMPTY));
		call();
		went("by the key, without bracelets", until(400, this::served), Phase.HOME, Phase.BRINGS, Phase.SERVES, Phase.RETURNS, Phase.HOME);
		call();
		went("and back", until(400, this::home), Phase.HOME, Phase.FETCHES, Phase.SERVES, Phase.RETURNS, Phase.HOME);

		// Left standing there, then sent home.
		ready(SuitPiece.values());
		call();
		until(400, this::served);
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		crouch(key(ActionSlot.SLOT_5));
		check("crouched, it is left standing there, and its ramp still waits for it", until(100, () -> on() == 0 && level(l -> !l.getEntities(Phase2Entities.SUIT_SENTRY, e -> true).isEmpty()) && station(PodStationBlockEntity::isReserved)));
		stand(key(ActionSlot.SLOT_5));
		watch(SUIT);
		check("told to go home once it is shut", until(100, () -> level(l -> Stations.of(l).sendBack(l, l.getEntities(Phase2Entities.SUIT_SENTRY, e -> true).getFirst()))));
		went("nobody in it: the pod takes it home all the same", until(500, this::home), Phase.HOME, Phase.FETCHES, Phase.SERVES, Phase.RETURNS, Phase.HOME);

		// In a fall it comes from the sky, and the ramp still shows it leave.
		ready(SuitPiece.values());
		command("tp @a " + X + " " + (y + 150) + " " + Z + " 180 0");
		ctx.waitFor(mc -> mc.player.getDeltaMovement().y < -0.1, 100);
		falls = true;
		call();
		check("called in a fall: worn before the ground", until(100, this::worn) && playerY() > y + 5 && test(p -> p.getAbilities().flying));
		server(p -> {
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		});
		went("in a fall", until(700, this::served), Phase.HOME, Phase.LEAVES, Phase.AFAR, Phase.DOWN, Phase.HOME);
		falls = false;
		call();
		until(500, this::home);
	}

	// ------------------------------------------------------------------------------------------------ nothing makes it jump

	private void falls() {
		mind();
		for (int height : new int[]{62, 30}) falls(height);
	}

	/** What its ramp says is ahead by two ticks, as for whoever has just come: it goes on from where it is, and so it does as it is around them. */
	private void mind() {
		for (Phase way : new Phase[]{Phase.BRINGS, Phase.FETCHES}) {
			if (way == Phase.BRINGS) ready(SuitPiece.values());
			call();
			reaches(way, 45);
			ctx.runOnClient(mc -> {
				var sortie = seen(mc).sortie();
				sortie.set(sortie.phase(), sortie.ticks() + 2, sortie.crossing());
			});
			went("its ramp two ticks ahead", until(400, way == Phase.BRINGS ? this::served : this::home) && ctx.computeOnClient(mc -> behind > 2), Phase.HOME, way, Phase.SERVES, Phase.RETURNS, Phase.HOME);
		}
	}

	/** On a rock up there, that is taken away from under them while the pod is on its way. */
	private void upThere(int height) {
		ready(SuitPiece.values());
		command("fill 59 " + (y + height - 1) + " 5 61 " + (y + height - 1) + " 7 minecraft:stone");
		command("tp @a 60.5 " + (y + height) + " 6.5 180 0");
		check("up there", until(100, () -> ctx.computeOnClient(mc -> mc.player.onGround() && mc.player.getY() > y + height - 1)));
		ctx.waitTicks(5);
		watch(SUIT);
	}

	private void drop(int height) {
		command("fill 59 " + (y + height - 1) + " 5 61 " + (y + height - 1) + " 7 minecraft:air");
	}

	/** They fall while it comes: it dives after them, or has no time for it; the same pod either way, all along. */
	private void falls(int height) {
		for (int when : height > 40 ? new int[]{5, 26, 55} : new int[]{26, 55}) { // at 5 its ramp still holds it
			upThere(height);
			dives = true;
			call();
			reaches(Phase.BRINGS, when);
			drop(height);
			boolean worn = until(100, this::worn), over = playerY() > y + 3;
			server(p -> {
				p.getAbilities().flying = false;
				p.onUpdateAbilities();
			});
			// So low still, a tick decides whether it has the time to dive: it is the same pod all along either way.
			boolean dive = height > 40 && when > PodLaunch.CLEAR || ctx.computeOnClient(mc -> SEEN.contains(Phase.DIVES));
			Phase[] way = dive ? new Phase[]{Phase.HOME, Phase.BRINGS, Phase.DIVES, Phase.SERVES, Phase.RETURNS, Phase.HOME} : new Phase[]{Phase.HOME, Phase.BRINGS, Phase.SERVES, Phase.RETURNS, Phase.HOME};
			went("they fall from " + height + " blocks after " + when + " ticks: worn before the ground", until(500, this::served) && worn && over, way);
			dives = false;
		}
	}

	// ------------------------------------------------------------------------------------------------ with a base

	private static final BlockPos RELAY_AT = new BlockPos(63, 0, -11);

	private BlockPos server() {
		return new BlockPos(66, y, -12);
	}

	private BlockPos relay() {
		return RELAY_AT.above(y);
	}

	private <T> T base(Function<JarvisServerBlockEntity, T> what) {
		return level(l -> what.apply((JarvisServerBlockEntity) l.getBlockEntity(server())));
	}

	private boolean isRoofOpen() {
		return level(l -> l.getBlockEntity(relay()) instanceof JarvisRelayBlockEntity relay && relay.signal().isOn());
	}

	private void withBase() {
		server(p -> {
			for (int x = 60; x <= 66; x++) p.level().setBlockAndUpdate(new BlockPos(x, y, -13), StarkBlocks.CABLE.defaultBlockState());
			BlockState state = StarkBlocks.JARVIS_SERVER.defaultBlockState().setValue(JarvisServerBlock.FACING, Direction.SOUTH);
			p.level().setBlockAndUpdate(server(), state);
			state.getBlock().setPlacedBy(p.level(), server(), state, p, ItemStack.EMPTY);
		});
		command("setblock 59 " + y + " -13 mcu:arc_generator[facing=south,reactor=3]");
		command("setblock 63 " + y + " -12 minecraft:stone");
		command("setblock 63 " + y + " -11 mcu:jarvis_relay[facing=south]");
		check("a base on the same cables", until(600, () -> base(JarvisServerBlockEntity::state) == ServerState.ON));
		check("it knows the ramp once, by the block that has everything: " + base(JarvisServerBlockEntity::devices), until(100, () -> base(b -> b.devices().stream().filter(d -> d.kind() == DeviceKind.POD_STATION && d.pos().equals(ramp)).count() == 1 && b.devices().size() == 2)));
	}

	private void ask(String sentence, String part) {
		long since = level(ServerLevel::getGameTime);
		until(60, () -> level(ServerLevel::getGameTime) - since >= 10);
		ctx.runOnClient(mc -> {
			AssistantHud.clear();
			AssistantHud.last();
			mc.player.connection.sendCommand("jarvis " + sentence);
		});
		hears("\"" + sentence + "\"", part);
	}

	private void hears(String what, String part) {
		String[] said = {null};
		until(400, () -> {
			String now = ctx.computeOnClient(mc -> AssistantHud.last());
			if (now != null) said[0] = now;
			return now != null && now.contains(part);
		});
		check(what + ": " + said[0], said[0] != null && said[0].contains(part));
	}

	private void routine(String name, Kind kind) {
		server(p -> RoutinePayloads.save(p, base0(p), "", new Routine(name, List.of(Step.relay(kind, relay()), Step.suit(Kind.SUIT_CALL, "")))));
	}

	private JarvisServerBlockEntity base0(ServerPlayer p) {
		return (JarvisServerBlockEntity) p.level().getBlockEntity(server());
	}

	private void jarvis() {
		ready(SuitPiece.CHEST, SuitPiece.LEGS, SuitPiece.BOOTS);
		withBase();
		command("tp @a 63.5 " + y + " -3.5 180 0");
		check("and hears them", until(200, () -> ctx.computeOnClient(mc -> com.mcumod.core.assist.Assistants.available(mc.player))));
		check("it reads what is missing: " + base(b -> b.read(ramp)), base(b -> b.read(ramp).measure(Probes.POD).words().getString().contains("the helmet")));
		ask("prepare the pod", "the helmet missing");
		check("nothing leaves", phase() == Phase.HOME);
		ctx.runOnClient(mc -> ModLanguage.choose("fr_fr"));
		ask("Jarvis, prépare le pod", "il manque le casque");
		ctx.runOnClient(mc -> ModLanguage.choose("en_us"));
		click(piece(SuitPiece.HELMET), false, null);
		ctx.runOnClient(mc -> ModLanguage.choose("fr_fr"));
		ask("Jarvis, où est la Mark 7 ?", "Pod sur sa rampe");
		ctx.runOnClient(mc -> ModLanguage.choose("en_us"));
		server(p -> ((PodStationBlockEntity) p.level().getBlockEntity(ramp)).piece(SuitPiece.BOOTS).setDamageValue(30));
		ask("repair the mark 7", "Gold-Titanium");
		server(p -> ((PodStationBlockEntity) p.level().getBlockEntity(ramp)).piece(SuitPiece.BOOTS).setDamageValue(0));
		ask("where is the mark 7", "Pod on its ramp");
		watch(SUIT);
		ask("prepare the pod", "on its way");
		check("the pod leaves for it", until(20, () -> phase() == Phase.BRINGS));
		went("called by JARVIS", until(400, this::served), Phase.HOME, Phase.BRINGS, Phase.SERVES, Phase.RETURNS, Phase.HOME);
		check("its ramp says that it waits: " + base(b -> b.read(ramp)), base(b -> b.read(ramp).measure(Probes.POD).words().getString().contains("waits")));
		ask("where is the mark 7", "on you");
		ask("send my suit back", "Mark VII");
		went("sent back by JARVIS", until(400, this::home), Phase.HOME, Phase.FETCHES, Phase.SERVES, Phase.RETURNS, Phase.HOME);

		// The roof opens as it leaves, and shuts once it is back.
		check("nothing to choose without a routine", sp.getServer().computeOnServer(s -> base0(s.getPlayerList().getPlayers().getFirst()).setRoutine(s.getPlayerList().getPlayers().getFirst(), ramp, true, true)) == Answer.ALREADY);
		routine("open the roof", Kind.ON);
		routine("shut the roof", Kind.OFF);
		server(p -> {
			base0(p).setRoutine(p, ramp, true, true);
			base0(p).setRoutine(p, ramp, false, false);
		});
		check("one for each way: " + base(b -> b.departures().chosen(ramp)), base(b -> b.departures().chosen(ramp).equals(new Departures.Chosen("open the roof", "shut the roof", true))));
		call();
		check("the roof opens as the pod leaves", until(40, this::isRoofOpen) && station(s -> s.sortie().phase() == Phase.BRINGS && s.sortie().ticks() < 20));
		check("and stays so until it is back", until(400, () -> phase() == Phase.RETURNS) && isRoofOpen());
		went("with a roof", until(400, this::served) && until(20, () -> !isRoofOpen()), Phase.HOME, Phase.BRINGS, Phase.SERVES, Phase.RETURNS, Phase.HOME);
		server(p -> RoutinePayloads.save(p, base0(p), "open the roof", new Routine("grand roof", List.of(Step.relay(Kind.ON, relay())))));
		call();
		check("under its new name, for the empty pod too", until(40, this::isRoofOpen) && base(b -> b.departures().chosen(ramp).leaves().equals("grand roof")));
		until(400, this::home);
		check("shut again", until(20, () -> !isRoofOpen()));
		server(p -> RoutinePayloads.remove(p, base0(p), "shut the roof"));
		check("back to none with its routine", base(b -> b.departures().chosen(ramp).returns().isEmpty()));
		command("setblock 63 " + y + " -11 minecraft:air");
		ctx.runOnClient(mc -> {
			AssistantHud.clear();
			AssistantHud.last();
		});
		watch(SUIT);
		call();
		hears("a relay that is gone is told", "grand roof");
		went("and does not keep the pod", until(400, this::served));
		call();
		until(400, this::home);
		command("setblock 61 " + y + " -13 minecraft:air");
		command("setblock 60 " + y + " -13 minecraft:air");
		check("off the cables: nothing it can be asked", until(200, () -> base(b -> b.devices().stream().noneMatch(d -> d.kind() == DeviceKind.POD_STATION))));
		command("setblock 60 " + y + " -13 mcu:stark_cable");
		command("setblock 61 " + y + " -13 mcu:stark_cable");
		check("on them again, it still knows what it starts", until(200, () -> base(b -> b.devices().stream().anyMatch(d -> d.kind() == DeviceKind.POD_STATION) && b.departures().chosen(ramp).leaves().equals("grand roof"))));
		tidy();
	}

	private void tidy() {
		command("fill 59 " + y + " -13 67 " + (y + 1) + " -13 minecraft:air");
		command("fill 62 " + y + " -12 67 " + (y + 1) + " -11 minecraft:air");
		command("kill @e[type=minecraft:item]");
	}

	// ------------------------------------------------------------------------------------------------ mishaps

	private void mishaps() {
		// Its owner dies: the pod turns back, or has nothing to fetch.
		for (int when : new int[]{46, 64}) {
			ready(SuitPiece.values());
			command("spawnpoint @a 64 " + y + " 30");
			command("tp @a 60.5 " + y + " 45.5 180 0");
			until(100, () -> ctx.computeOnClient(mc -> mc.player.onGround() && mc.player.getZ() > 45));
			ctx.waitTicks(5);
			watch(SUIT);
			call();
			reaches(Phase.BRINGS, when);
			command("kill @a");
			boolean home = until(400, this::home);
			check("back among the living, it is on its way: " + ctx.computeOnClient(mc -> back + ", " + across + " from where it was seen last, " + farther + " from above its ramp"), ctx.computeOnClient(mc -> back.startsWith("RETURNS") && farther > 5 && across < 2 * FAST));
			went("dead while it comes, after " + when + ": it goes home with the suit", home, Phase.HOME, Phase.BRINGS, Phase.RETURNS, Phase.HOME);
		}
		ready(SuitPiece.values());
		call();
		until(400, this::served);
		watch(SUIT);
		call();
		reaches(Phase.FETCHES, 20);
		command("kill @a");
		went("dead while it comes for the suit: it goes home without", until(400, () -> phase() == Phase.HOME) && station(s -> s.isEmpty() && s.isReserved()), Phase.HOME, Phase.FETCHES, Phase.RETURNS, Phase.HOME);
		check("the suit is on the ground", until(20, () -> everywhereNow() == SUIT && onTheGround() == SUIT) && on() == 0);
		List<ItemStack> lying = sp.getServer().computeOnServer(s -> {
			// All of them first: taken away one by one while the world goes through them, one is passed over now and then.
			List<ItemEntity> there = new ArrayList<>();
			for (Entity e : s.overworld().getAllEntities()) if (e instanceof ItemEntity item && one(item.getItem()) > 0) there.add(item);
			return there.stream().map(item -> {
				ItemStack stack = item.getItem().copy();
				item.discard();
				return stack;
			}).toList();
		});
		for (ItemStack piece : lying) click(piece, false, null);
		boolean whole = station(s -> s.isWhole() && !s.isReserved());
		if (!whole) McuMod.LOGGER.info("[check] note: {} lay there; {}", lying, sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			PodStationBlockEntity station = (PodStationBlockEntity) s.overworld().getBlockEntity(ramp);
			return "on the ramp " + java.util.Arrays.stream(SuitPiece.values()).map(station::piece).toList() + ", reserved " + station.isReserved() + ", " + station.sortie().phase()
					+ ", in the hand " + p.getMainHandItem() + ", alive " + p.isAlive() + " at " + p.position() + ", " + everywhere(s) + " in all";
		}));
		check("picked up, it goes back in by hand: it is the one that is waited for", whole);

		// Another land.
		command("execute in minecraft:the_nether run forceload add 180 20 190 30");
		ctx.waitTicks(20);
		command("execute in minecraft:the_nether run fill 180 99 20 190 99 30 minecraft:stone");
		command("execute in minecraft:the_nether run fill 180 100 20 190 104 30 minecraft:air");
		ready(SuitPiece.values());
		call();
		reaches(Phase.BRINGS, 42);
		command("execute in minecraft:the_nether run tp @a 185.5 100 25.5");
		check("into another land while it comes: it goes home with the suit", until(400, this::home));
		check("four pieces at every tick (" + least + " to " + most + ")", least == SUIT && most == SUIT);
		command("execute in minecraft:overworld run tp @a " + X + " " + y + " " + Z);
		check("back", until(200, () -> ctx.computeOnClient(mc -> seen(mc) != null)));
		ready(SuitPiece.values());
		call();
		until(400, this::served);
		command("execute in minecraft:the_nether run tp @a 185.5 100 25.5");
		check("there with it", until(400, () -> test(p -> p.level().dimension() == Level.NETHER) && worn() && ctx.computeOnClient(mc -> mc.gui.screen() == null && mc.level != null && mc.level.dimension() == Level.NETHER && mc.player.onGround())));
		watch(SUIT);
		call();
		check("no ramp in that land: it goes in the bracelets, as without one", until(300, this::isInBracelets));
		check("four pieces at every tick (" + least + " to " + most + ")", least == SUIT && most == SUIT);
		check("its ramp still waits for it", station(PodStationBlockEntity::isReserved));
		command("execute in minecraft:overworld run tp @a " + X + " " + y + " " + Z);
		until(200, () -> ctx.computeOnClient(mc -> seen(mc) != null));
		watch(SUIT);
		call();
		check("and comes out of them again", until(300, this::worn) && phase() == Phase.HOME);
		until(200, () -> carriers() == 0);
		call();
		went("then goes home to its ramp", until(500, this::home), Phase.HOME, Phase.FETCHES, Phase.SERVES, Phase.RETURNS, Phase.HOME);

		// The ramp is broken while its pod is away.
		for (Phase when : new Phase[]{Phase.BRINGS, Phase.SERVES, Phase.RETURNS}) {
			ready(SuitPiece.values());
			call();
			reaches(when, when == Phase.BRINGS ? 42 : 1);
			breakIt();
			check("broken in " + when + ": the suit is worn all the same, four pieces at every tick (" + least + " to " + most + ")", until(300, () -> worn() && carriers() == 0) && least == SUIT && most == SUIT);
			if (when == Phase.BRINGS) check("by the same pod, from where it was: " + ctx.computeOnClient(mc -> SEEN + " " + WRONG + ", " + moves()), ctx.computeOnClient(mc -> WRONG.isEmpty() && gap == 0));
			watch(SUIT);
			call();
			check("then goes in the bracelets, as without a station", until(300, () -> isInBracelets() && carriers() == 0) && least == SUIT && most == SUIT);
		}
		for (Phase when : new Phase[]{Phase.FETCHES, Phase.SERVES, Phase.RETURNS}) {
			ready(SuitPiece.values());
			call();
			until(400, this::served);
			watch(SUIT);
			call();
			reaches(when, when == Phase.FETCHES ? 42 : 1);
			breakIt();
			check("broken in " + when + ", on the way back: in the bracelets, four pieces at every tick (" + least + " to " + most + ")", until(300, () -> isInBracelets() && carriers() == 0) && least == SUIT && most == SUIT);
		}

		// Its owner leaves the game: while it climbs, then once it is on its way.
		for (int when : new int[]{26, 32, 42}) leaves(when, false);
		// Or their land.
		leaves(48, true);
	}

	private void leaves(int when, boolean stays) {
		ready();
		server(p -> {
			ServerPlayer doll = Doll.join(p.level().getServer());
			doll.teleportTo(64.5, y, 0.5);
			HeroPowers.grantPath(doll, IronManAbilities.PATH);
			p.level().removeBlock(ramp, false);
		});
		until(60, () -> level(l -> PodCells.all(corner()).stream().allMatch(pos -> l.getBlockState(pos).isAir())));
		server(p -> Doll.with(p.level().getServer(), doll -> {
			PodStationItem.set(p.level(), corner(), Direction.SOUTH);
			hold(doll, ItemStack.EMPTY, () -> use(doll));
			for (SuitPiece piece : SuitPiece.values()) hold(doll, piece(piece), () -> use(doll));
		}));
		click(ItemStack.EMPTY, true, "belongs to");
		watch(SUIT);
		server(p -> Doll.with(p.level().getServer(), doll -> SuitCarrierItem.toggle(doll, doll.getMainHandItem().isEmpty() ? given(doll) : doll.getMainHandItem())));
		reaches(Phase.BRINGS, when);
		if (stays) sp.getServer().runOnServer(s -> Doll.with(s, doll -> doll.teleportTo(s.getLevel(Level.NETHER), 185.5, 100, 25.5, Set.of(), 0, 0, false)));
		else sp.getServer().runOnServer(s -> Doll.with(s, doll -> s.getPlayerList().remove(doll)));
		went("somebody else, gone from " + (stays ? "their land" : "the game") + " after " + when + " ticks: it goes home with the suit", until(400, () -> phase() == Phase.HOME) && station(PodStationBlockEntity::isWhole), Phase.HOME, Phase.BRINGS, Phase.RETURNS, Phase.HOME);
		if (stays) sp.getServer().runOnServer(s -> Doll.with(s, doll -> s.getPlayerList().remove(doll)));
		server(p -> {
			for (SuitPart part : SuitPart.values()) ((PodStationBlockEntity) p.level().getBlockEntity(ramp)).release(part);
		});
	}

	private static ItemStack given(ServerPlayer p) {
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase2Items.MARK_7_BRACELETS));
		return p.getMainHandItem();
	}

	private int carriers() {
		return sp.getServer().computeOnServer(s -> {
			everywhere(s);
			return CARRIERS.size();
		});
	}

	// ------------------------------------------------------------------------------------------------ out of sight

	private boolean isLoaded() {
		return level(l -> l.getChunkSource().getChunkNow(ramp.getX() >> 4, ramp.getZ() >> 4) != null);
	}

	private void goFar() {
		command("tp @a 460.5 " + y + " 0.5 180 0");
		check("its land is not loaded", until(900, () -> !isLoaded() && ctx.computeOnClient(mc -> mc.player.onGround())));
	}

	private void far() {
		ready(SuitPiece.values());
		goFar();
		server(p -> Gear.set(p, GearSlot.FACE, new ItemStack(Phase1Items.piece(com.mcumod.phases.phase3.item.Phase3Suits.SMART_GLASSES, SuitPiece.HELMET))));
		check("the glasses know where it is", until(100, () -> ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(McuAttachments.SUIT_REPORT, com.mcumod.phases.phase2.gear.SuitReport.NONE).suits()
				.stream().anyMatch(s -> s.at().equals(ramp) && s.pieces() == SUIT))) && !isLoaded());
		server(p -> Gear.set(p, GearSlot.FACE, ItemStack.EMPTY));
		watch(SUIT);
		call();
		check("called from afar: it comes from the sky", until(600, this::worn) && until(200, () -> carriers() == 0));
		check("four pieces at every tick (" + least + " to " + most + ")", least == SUIT && most == SUIT);
		until(900, () -> !isLoaded());
		watch(SUIT);
		call();
		check("sent away from there", until(20, () -> on() == 0) && until(900, () -> test(p -> Stations.of(p.level()).of(p.getUUID()).stream().anyMatch(s -> s.pos().equals(ramp) && s.whole())) && level(l -> Stations.of(l).inTransit().findAny().isEmpty())));
		check("four pieces at every tick (" + least + " to " + most + ")", least == SUIT && most == SUIT);
		command("tp @a " + X + " " + y + " " + Z + " 180 0");
		check("it is on its ramp, whole, and nothing is kept for it any more", until(300, () -> isLoaded() && home() && station(s -> !s.isReserved())));

		// There to see it leave, then too far to be crossed to.
		check("seen again", until(200, () -> ctx.computeOnClient(mc -> seen(mc) != null)));
		command("tp @a " + X + " " + y + " 90.5 180 0");
		until(100, () -> isLoaded() && ctx.computeOnClient(mc -> mc.player.onGround()));
		ctx.waitTicks(20);
		watch(SUIT);
		call();
		check("too far to be seen all the way: it goes up, and comes down on them", until(20, () -> phase() == Phase.LEAVES) && until(600, this::worn));
		went("from too far", until(900, this::served), Phase.HOME, Phase.LEAVES, Phase.AFAR, Phase.DOWN, Phase.HOME);
		call();
		check("and back", until(900, this::home) && least == SUIT && most == SUIT);
	}

	// ------------------------------------------------------------------------------------------------ stopped half way

	private enum Stop {
		/** On its way to its owner; around them; up there; worn, with a pod that comes for it. */
		CROSSING, SHUTTING, AWAY, FETCHING
	}

	private void stops(Stop stop) {
		if (stop != Stop.AWAY) {
			ready(SuitPiece.values());
			if (stop == Stop.CROSSING) withBase();
			if (stop == Stop.CROSSING) {
				command("tp @a 63.5 " + y + " -3.5 180 0"); // where the base hears them
				check("heard", until(200, () -> ctx.computeOnClient(mc -> com.mcumod.core.assist.Assistants.available(mc.player))));
				routine("open the roof", Kind.ON);
				server(p -> base0(p).setRoutine(p, ramp, true, true));
				check("it opens the roof: " + base(b -> b.departures().chosen(ramp)), base(b -> b.departures().chosen(ramp).leaves().equals("open the roof")));
			}
			call();
			if (stop == Stop.FETCHING) {
				until(400, this::served);
				call();
			}
			reaches(stop == Stop.CROSSING ? Phase.BRINGS : stop == Stop.SHUTTING ? Phase.SERVES : Phase.FETCHES, stop == Stop.SHUTTING ? 45 : 42);
			return;
		}
		ready(SuitPiece.values());
		goFar();
		call();
		check("its suit is on its way, and nobody has it", until(300, () -> level(l -> Stations.of(l).inTransit().mapToInt(PodStationScenes::one).sum()) == SUIT));
	}

	private void again(Stop stop) {
		if (stop == Stop.AWAY) {
			check("stopped while it was away: it comes", until(900, this::worn));
			command("tp @a " + X + " " + y + " " + Z + " 180 0");
			check("and what brought it is gone", until(200, () -> carriers() == 0 && ctx.computeOnClient(mc -> PodStep.frame(mc.player, 0f) == null)));
		} else if (stop == Stop.SHUTTING) {
			check("stopped while it shut on them: it is on them", until(300, () -> worn() && carriers() == 0));
		}
		until(300, () -> isLoaded());
		if (stop == Stop.CROSSING) {
			check("stopped while it came: it is home, with the suit", home());
			boolean knows = until(200, () -> base(b -> b.departures().chosen(ramp).equals(new Departures.Chosen("open the roof", "", true))));
			check("its base still knows what to open: " + base(b -> b.departures().chosen(ramp) + " " + b.devices()), knows);
			tidy();
		} else check("the ramp waits for its suit", until(900, this::served));
		check("four pieces: " + everywhereNow(), everywhereNow() == SUIT);
		check("seen", until(300, () -> ctx.computeOnClient(mc -> seen(mc) != null)));
		watch(SUIT);
		call();
		went("and all goes on, " + stop, until(900, stop == Stop.CROSSING ? this::served : this::home));
	}

	// ------------------------------------------------------------------------------------------------ films

	private void film(String only, String name, Runnable what) {
		if (!only.isEmpty() && !List.of(only.split(",")).contains(name)) return;
		what.run();
		if (name.equals("objet")) return; // seen by whoever has it, from no other place
		camera = null;
		FixedCamera.leave(ctx);
	}

	private void films() {
		String only = System.getenv().getOrDefault("MCU_FILM", "");
		server(p -> {
			for (var each : p.level().getServer().getAdvancements().getAllAdvancements()) for (String criterion : p.getAdvancements().getOrStartProgress(each).getRemainingCriteria()) p.getAdvancements().award(each, criterion);
		});
		film(only, "rampe", () -> {
			ready(SuitPiece.values());
			Vec3 at = Vec3.atBottomCenterOf(corner());
			for (int side = 0; side < 4; side++) {
				double angle = Math.toRadians(35 + 90 * side);
				Vec3 from = PodCells.middle(corner()).add(5.2 * Math.sin(angle), 2.6, 5.2 * Math.cos(angle));
				FixedCamera.place(ctx, from, PodCells.middle(corner()).add(0, 1.5, 0), 50);
				shot("rampe_" + side);
			}
		});
		film(only, "objet", () -> {
			ready();
			server(p -> {
				p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StarkBlocks.POD_STATION));
				p.level().addFreshEntity(new ItemEntity(p.level(), X, y + 0.2, Z - 2.5, new ItemStack(StarkBlocks.POD_STATION), 0, 0, 0));
			});
			view(CameraType.FIRST_PERSON, 90, 25);
			ctx.waitTicks(20);
			shot("objet_main");
			view(CameraType.THIRD_PERSON_FRONT, 90, 0);
			ctx.waitTicks(10);
			shot("objet_vu");
		});
		film(only, "aller", () -> {
			ready(SuitPiece.values());
			camera = at -> new Vec3[]{PodCells.middle(corner()).add(19, 7, 8), PodCells.middle(corner()).add(0, 5.5, 6)};
			ctx.waitTicks(10);
			watch(SUIT);
			Film film = Film.start(ctx, "aller").roll(3);
			call();
			film.until(330, () -> worn() && phase() == Phase.HOME).roll(10).stop();
			went("there and home empty", served());
			watch(SUIT);
			film = Film.start(ctx, "retour").roll(3);
			call();
			film.until(330, this::home).roll(10).stop();
			went("fetched and home", home());
		});
		film(only, "chute", () -> {
			upThere(62);
			camera = at -> new Vec3[]{at.add(27, 3, 14), at.add(0, 4, -4)};
			ctx.waitTicks(10);
			dives = true;
			call();
			reaches(Phase.BRINGS, 50);
			Film film = Film.start(ctx, "chute").roll(1);
			drop(62);
			film.until(70, this::worn).roll(14).stop();
			server(p -> {
				p.getAbilities().flying = false;
				p.onUpdateAbilities();
			});
			went("they fall while it crosses", until(500, this::served));
			dives = false;
		});
	}
}
