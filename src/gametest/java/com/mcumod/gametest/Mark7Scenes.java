package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.PodPose;
import com.mcumod.client.anim.PodStep;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.PodRig;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.space.Benatar;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.station.SuitStationBlock;
import com.mcumod.phases.story.QuietPayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The pod of the Mark VII shutting the suit on whoever plays, on their feet and in a fall, and the other way round, wherever they are and
 * whatever happens half way. The pieces are counted at the end of every tick of the server, in every land. Parts of {@code mark7}: rules,
 * mishaps, save, films.
 */
final class Mark7Scenes extends HeroScenes {

	private static final int SUIT = 4;
	private static final double X = 60.5, Z = 0.5;
	/** Chunks seen, but in the films of a fall. */
	private static final int NEAR = 5;

	/** Looked at every tick of the server: the pieces there were, those that flew by themselves, and the tick each was first worn on. */
	private static volatile int least, most, flown, tick;
	private static final Map<SuitPiece, Integer> WORN = new TreeMap<>();
	/** Where they were when the last of them was, for the server; far below if that was on the ground. */
	private static volatile double shut = Double.NaN;
	private static final Set<SuitCarrier> CARRIERS = new HashSet<>();
	/** Looked at every tick of the client: what one is, one thing after the other, and what went wrong. */
	private static final List<String> SEEN = new ArrayList<>(), WRONG = new ArrayList<>();
	private static final Set<SuitPiece> OVER = new HashSet<>();
	private static float clock, lay;
	/** How far the pod goes in a tick from the body it is around, at its most, once it is there. */
	private static double strays;
	/** Ticks its land had not come yet, for whoever was sent elsewhere. */
	private static int groundless;
	/** Tick by tick, for the log when it is not what it should be. */
	private static final List<String> TICKS = new ArrayList<>();
	private static Vec3 pod;
	private static Function<Vec3, Vec3[]> camera;
	private static boolean watching;

	private Mark7Scenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		if (!watching) {
			ServerTickEvents.END_SERVER_TICK.register(Mark7Scenes::look);
			ClientTickEvents.END_CLIENT_TICK.register(Mark7Scenes::look);
		}
		watching = true;
		String part = Played.part("");
		boolean stops = part.equals("save");
		int ground, failures;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			Mark7Scenes scenes = new Mark7Scenes(ctx, sp, ground);
			scenes.stage();
			if (part.isEmpty() || part.equals("rules")) {
				scenes.ground();
				scenes.falls();
				scenes.places();
			}
			if (part.isEmpty() || part.equals("mishaps")) scenes.mishaps();
			if (part.equals("films")) scenes.films();
			if (stops) scenes.half(false);
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		if (stops) {
			try (TestSingleplayerContext sp = save.open()) {
				Mark7Scenes scenes = new Mark7Scenes(ctx, sp, ground);
				scenes.failures = failures;
				scenes.afterStopping(false);
				scenes.half(true);
				failures = scenes.failures;
				save = sp.getWorldSave();
			}
			try (TestSingleplayerContext sp = save.open()) {
				Mark7Scenes scenes = new Mark7Scenes(ctx, sp, ground);
				scenes.failures = failures;
				scenes.afterStopping(true);
				failures = scenes.failures;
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
		for (ServerLevel level : server.getAllLevels()) for (Entity e : level.getAllEntities()) {
			if (e instanceof SuitCarrier carrier) CARRIERS.add(carrier);
			if (e instanceof FlyingSuitPiece piece) n += one(piece.getItem());
			if (e instanceof ItemEntity item) n += one(item.getItem());
		}
		CARRIERS.removeIf(carrier -> carrier.isRemoved() || carrier.level().getServer() != server);
		for (SuitCarrier carrier : CARRIERS) for (ItemStack held : carrier.held()) n += one(held);
		return n;
	}

	private static void look(MinecraftServer server) {
		int n = everywhere(server);
		least = Math.min(least, n);
		most = Math.max(most, n);
		tick++;
		for (Entity e : server.overworld().getAllEntities()) if (e instanceof FlyingSuitPiece) flown++;
		if (server.getPlayerList().getPlayers().isEmpty()) return;
		ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
		for (SuitPiece piece : SuitPiece.values()) if (has(p, piece)) WORN.putIfAbsent(piece, tick);
		if (WORN.size() == SUIT && Double.isNaN(shut)) shut = p.onGround() ? Double.NEGATIVE_INFINITY : p.getY();
	}

	private static boolean has(Player p, SuitPiece piece) {
		return p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).is(Phase1Items.piece(Phase1Suits.MARK_VII, piece));
	}

	private static int on(Player p) {
		int n = 0;
		for (SuitPiece piece : SuitPiece.values()) if (has(p, piece)) n++;
		return n;
	}

	private static void look(Minecraft mc) {
		if (mc.player == null) return;
		if (camera != null) {
			Vec3[] at = camera.apply(mc.player.position());
			FixedCamera.put(mc, at[0], at[1], 50);
		}
		if (!mc.level.getChunkSource().hasChunk(mc.player.chunkPosition().x(), mc.player.chunkPosition().z())) groundless++;
		PodPose.Frame frame = PodStep.frame(mc.player, 1f);
		int on = on(mc.player);
		StringBuilder there = new StringBuilder();
		float pace = 1f;
		for (Entity e : mc.level.entitiesForRendering()) if (e instanceof SuitCarrier carrier) {
			if (carrier.podWearerId() == mc.player.getId()) pace = carrier.pace();
			there.append(' ').append(carrier.getId()).append(" on ").append(carrier.podWearerId()).append(" at ").append(carrier.played(0f)).append(carrier.isRemoved() ? " removed" : "");
		}
		TICKS.add(mc.level.getGameTime() + (frame == null ? "" : " t " + frame.t()) + " x " + mc.player.getBlockX() + (mc.level.getChunkSource().hasChunk(mc.player.chunkPosition().x(), mc.player.chunkPosition().z()) ? "" : " no ground") + " [" + there + "]");
		String now = PodStep.isPlaying(mc.player) ? "held" : on == SUIT ? "worn" : on == 0 ? "bare" : "in pieces";
		if (SEEN.isEmpty() || !SEEN.getLast().equals(now)) SEEN.add(now);
		// What was over the body stays there, whoever draws it.
		for (SuitPiece piece : SuitPiece.values()) {
			boolean over = has(mc.player, piece) || frame != null && frame.drawn().contains(piece) && frame.t() >= PodSequence.covers(piece);
			if (over) OVER.add(piece);
			else if (OVER.remove(piece) && (frame == null || !frame.storing())) wrong(piece + " vanishes at " + (frame == null ? "the end" : frame.t()));
		}
		if (frame == null) {
			clock = -1f;
			pod = null;
			return;
		}
		if (clock >= 0f && (frame.storing() ? frame.t() > clock : frame.t() < clock)) wrong("the clock goes from " + clock + " to " + frame.t());
		clock = frame.t();
		lay = Math.max(lay, frame.prone());
		if (frame.t() >= PodSequence.GONE) return;
		PodPose.Base base = frame.base() != null ? frame.base() : new PodPose.Base(mc.player.position(), mc.player.yBodyRot, PodPose.lean(BodyAnim.lean(mc.player, 1f), frame.prone()), 1f);
		Matrix4f hull = base.matrix().mul(PodRig.place(PodRig.Shell.HULL, frame.t(), PodPose.rest(Limb.BODY, frame.t()), frame.load(base.lean())));
		Vector3f at = hull.transformPosition(new Vector3f(0f, 12f, 0f));
		Vec3 here = base.at().add(at.x, at.y, at.z).subtract(mc.player.position());
		if (pod != null && frame.t() > PodSequence.THERE && frame.t() < PodSequence.LEAVES + 3f) {
			strays = Math.max(strays, here.distanceTo(pod) / Math.max(1f, pace)); // in a short fall all of it goes faster, and so does the way back to their feet
			TICKS.add(String.format(java.util.Locale.ROOT, "lies %.2f, the pod by %.2f", frame.prone(), here.distanceTo(pod)));
		}
		pod = here;
	}

	private static void wrong(String what) {
		if (WRONG.size() < 12) WRONG.add(what);
	}

	private void watch(int pieces) {
		server(p -> {
			least = most = pieces;
			flown = tick = 0;
			WORN.clear();
			shut = Double.NaN;
		});
		ctx.runOnClient(mc -> {
			SEEN.clear();
			WRONG.clear();
			OVER.clear();
			clock = -1f;
			lay = 0f;
			strays = 0;
			groundless = 0;
			TICKS.clear();
			pod = null;
		});
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private void stage() {
		for (String rule : List.of("spawn_mobs false", "advance_time false", "show_advancement_messages false", "send_command_feedback false", "immediate_respawn true", "natural_health_regeneration false")) command("gamerule " + rule);
		command("time set 4000");
		command("gamemode survival @a");
		command("fill 40 " + (y - 1) + " -20 80 " + (y - 1) + " 20 minecraft:light_gray_concrete");
	}

	/** The bracelets in one's hand, with that much of the suit in the pod. */
	private void ready(SuitPiece... pieces) {
		ctx.runOnClient(mc -> mc.options.renderDistance().set(NEAR));
		until(100, () -> carriers() == 0);
		command("kill @e[type=minecraft:item]");
		server(p -> {
			reset(p);
			for (GearSlot slot : GearSlot.values()) Gear.set(p, slot, ItemStack.EMPTY);
			p.stopRiding();
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(new ItemStack(Phase2Items.MARK_7_BRACELETS)));
			Gear.set(p, GearSlot.WRISTS, bracelets(pieces.length == 0 ? SuitPiece.values() : pieces));
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
		});
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.runOnClient(mc -> mc.player.setYBodyRot(180f));
		check("on their feet to begin with" + state(0), until(100, () -> !test(p -> p.getAbilities().mayfly) && ctx.computeOnClient(mc -> !mc.player.getAbilities().flying && mc.player.onGround())));
		server(p -> p.setHealth(p.getMaxHealth())); // that suit gave them more
		if (!until(200, () -> ctx.computeOnClient(mc -> PodStep.frame(mc.player, 0f) == null && BodyAnim.leaving(mc.player, 0f).isEmpty()))) check("nothing is left of the last one " + ctx.computeOnClient(mc -> PodStep.frame(mc.player, 0f) + " " + BodyAnim.leaving(mc.player, 0f)), false);
	}

	private static ItemStack bracelets(SuitPiece... pieces) {
		ItemStack bracelets = new ItemStack(Phase2Items.MARK_7_BRACELETS);
		List<ItemStack> suit = new ArrayList<>();
		for (SuitPiece piece : pieces) suit.add(new ItemStack(Phase1Items.piece(Phase1Suits.MARK_VII, piece)));
		if (!suit.isEmpty()) bracelets.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(suit));
		return bracelets;
	}

	/** Told to come, or to take the suit away. */
	private void call() {
		press(key(ActionSlot.SLOT_5), 0);
	}

	private boolean worn() {
		return test(p -> on(p) == SUIT);
	}

	private int carriers() {
		return sp.getServer().computeOnServer(s -> {
			everywhere(s);
			return CARRIERS.size();
		});
	}

	/** Let go that high above the ground. */
	private void drop(double height) {
		command("tp @a " + X + " " + (y + height) + " " + Z + " 180 0");
		ctx.waitFor(mc -> mc.player.position().y > y + height - 6 && mc.player.getDeltaMovement().y < -0.1, 100);
	}

	// ------------------------------------------------------------------------------------------------ rules

	private static final List<String> UP = List.of("bare", "held", "worn"), DOWN = List.of("worn", "held", "bare");

	/** The pod is told to come; then the suit is on, whole, wherever that is. @param shows whether the pod opens there, or the suit is simply put on */
	private void arrives(String what, boolean shows) {
		watch(SUIT);
		call();
		if (shows) {
			check(what + ": the pod is there", until(20, () -> test(SuitCarrier::isPlaying)));
			ends(what);
		} else {
			check(what + ": simply put on", until(20, this::worn) && carriers() == 0);
			ctx.waitTicks(20);
		}
		whole(what, SUIT, shows ? UP : null);
	}

	private void ends(String what) {
		check(what + ": worn, and nothing is left there", until(160, () -> worn() && carriers() == 0));
		until(40, () -> ctx.computeOnClient(mc -> PodStep.frame(mc.player, 0f) == null));
	}

	/** @param seen what one was in turn, or null when it does not matter */
	private void whole(String what, int pieces, List<String> seen) {
		int now = sp.getServer().computeOnServer(Mark7Scenes::everywhere);
		check(what + ": " + pieces + " pieces at every tick (" + least + " to " + most + "), none on its own in the air", least == pieces && most == pieces && now == pieces && flown == 0);
		List<String> was = ctx.computeOnClient(mc -> List.copyOf(SEEN)), wrong = ctx.computeOnClient(mc -> List.copyOf(WRONG));
		if (seen != null && (!was.equals(seen) || !wrong.isEmpty() || strays >= 1)) McuMod.LOGGER.info("[check] note: tick by tick {}", (Object) ctx.computeOnClient(mc -> String.join(", ", TICKS)));
		if (seen != null) check(what + ": nothing else is seen on the way " + was + " " + wrong + ", the pod goes by " + strays + " at most in a tick of its own", was.equals(seen) && wrong.isEmpty() && strays < 1);
	}

	private boolean stored() {
		return test(p -> on(p) == 0 && SuitCarrierItem.contents(Gear.get(p, GearSlot.WRISTS)).size() == SUIT);
	}

	private void readyWorn() {
		ready();
		server(p -> {
			dress(p, Phase1Suits.MARK_VII);
			Gear.set(p, GearSlot.WRISTS, new ItemStack(Phase2Items.MARK_7_BRACELETS));
		});
		ctx.waitFor(mc -> on(mc.player) == SUIT && BodyAnim.plates(mc.player, 0f) == null, 200);
	}

	private float life() {
		return ctx.computeOnClient(mc -> mc.player.getHealth());
	}

	private static float share(Player player) {
		return player.getHealth() / player.getMaxHealth();
	}

	private String state(float hp) {
		return " (life " + life() + " of " + hp + ", flies " + flies() + ", " + (playerY() - y) + " above the ground)";
	}

	private boolean flies() {
		return test(p -> p.getAbilities().flying);
	}

	private void lands() {
		server(p -> {
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		});
	}

	private float laid() {
		return ctx.computeOnClient(mc -> lay);
	}

	private void ground() {
		ready();
		watch(SUIT);
		float before = ctx.computeOnClient(mc -> mc.player.getYRot());
		Vec3 from = ctx.computeOnClient(mc -> mc.player.position());
		call();
		check("one is not worn before it is shut", until(20, () -> test(SuitCarrier::isPlaying)) && test(p -> on(p) == 0));
		ctx.getInput().holdKey(options -> options.keyUp);
		for (int i = 0; i < 40; i++) {
			if (i % 5 == 0) ctx.getInput().moveCursor(90, i < 20 ? 20 : -20);
			ctx.waitTicks(1);
		}
		ctx.getInput().releaseKey(options -> options.keyUp);
		check("one looks around and walks meanwhile", Math.abs(ctx.computeOnClient(mc -> mc.player.getYRot()) - before) > 60f && ctx.computeOnClient(mc -> mc.player.position()).distanceTo(from) > 3);
		press(key(ActionSlot.SLOT_5), 2);
		check("the key does nothing meanwhile", test(p -> !SuitCarrierItem.isLoaded(Gear.get(p, GearSlot.WRISTS))));
		ends("on the ground");
		whole("on the ground", SUIT, UP);
		Map<SuitPiece, Integer> when = sp.getServer().computeOnServer(s -> new TreeMap<>(WORN));
		check("the chest, the legs, the boots, then the helmet are worn once they are shut " + when, when.size() == SUIT && when.get(SuitPiece.CHEST) < when.get(SuitPiece.LEGS) && when.get(SuitPiece.LEGS) < when.get(SuitPiece.BOOTS) && when.get(SuitPiece.BOOTS) < when.get(SuitPiece.HELMET));
		check("on their feet all along (" + laid() + "), and still there", laid() == 0f && !flies());

		readyWorn();
		watch(SUIT);
		call();
		check("taken away: in the pod at once", until(5, this::stored) && test(SuitCarrier::isPlaying));
		check("taken away: nothing is left there", until(160, () -> carriers() == 0) && stored());
		until(40, () -> ctx.computeOnClient(mc -> PodStep.frame(mc.player, 0f) == null));
		whole("taken away", SUIT, DOWN);
	}

	private void falls() {
		ready();
		drop(180); // on a slow line they fall some thirty blocks more before the pod is there
		float hp = life();
		watch(SUIT);
		call();
		ends("a long fall");
		check("a long fall: flat in the air (" + laid() + "), then the suit holds them up, unhurt: " + state(hp), laid() == 1f && flies() && life() >= hp && playerY() > y + 10);
		whole("a long fall", SUIT, UP);
		lands();

		ready();
		drop(60);
		hp = life();
		watch(SUIT);
		call();
		check("a shorter fall: it hurries", until(20, () -> pace() > 1f));
		ends("a shorter fall");
		// The suit is shut eight ticks before the ground, and holds them from when their game hears of it: on a line slower than that they are down by then.
		check("a shorter fall: done before the ground, at " + (shut - y) + state(hp), laid() == 1f && shut > y + 2 && (flies() || Rough.ON) && life() >= hp);
		whole("a shorter fall", SUIT, UP);
		lands();

		ready();
		command("tp @a " + X + " " + (y + 12) + " " + Z + " 180 0");
		ctx.waitFor(mc -> mc.player.getDeltaMovement().y < -0.1, 100);
		watch(SUIT);
		call();
		check("too low: it hurts as usual", until(60, () -> life() < ctx.computeOnClient(mc -> mc.player.getMaxHealth())));
		ends("too low");
		check("too low: on their feet (" + laid() + ")", laid() == 0f && !flies());
		whole("too low", SUIT, UP);

		// Something is in the way that was not there.
		ready();
		drop(90);
		// How far they have fallen when the floor comes hangs on how soon it is seen here that they fall: it has to hurt, not to kill.
		server(p -> {
			p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.HEALTH_BOOST, 2000, 14));
			p.setHealth(p.getMaxHealth());
		});
		soon(40, () -> ctx.computeOnClient(mc -> mc.player.getHealth() == mc.player.getMaxHealth() && mc.player.getMaxHealth() > 70));
		float full = life();
		watch(SUIT);
		call();
		check("the ground comes first: in a fall", until(40, () -> ctx.computeOnClient(mc -> clock > 15f)) && laid() > 0.9f);
		server(p -> {
			int floor = p.blockPosition().getY() - 7;
			for (int x = 56; x <= 65; x++) for (int z = -4; z <= 5; z++) p.level().setBlockAndUpdate(new BlockPos(x, floor, z), Blocks.GLASS.defaultBlockState());
		});
		check("the ground comes first: it hurts as usual", until(40, () -> life() < full) && test(ServerPlayer::isAlive));
		ends("the ground comes first");
		check("the ground comes first: on their feet there", !flies() && ctx.computeOnClient(mc -> mc.player.onGround()));
		whole("the ground comes first", SUIT, UP);
		server(p -> p.removeEffect(net.minecraft.world.effect.MobEffects.HEALTH_BOOST));
		command("fill 56 " + y + " -4 65 " + (y + 90) + " 5 minecraft:air");
	}

	private float pace() {
		return sp.getServer().computeOnServer(s -> {
			everywhere(s);
			return CARRIERS.stream().map(SuitCarrier::pace).findFirst().orElse(0f);
		});
	}

	/** Wherever one may be: the pod opens there, or the suit is simply put on; never stuck, never lost. */
	private void places() {
		ready();
		ctx.getInput().holdKey(options -> options.keyShift);
		until(20, () -> test(Player::isShiftKeyDown));
		arrives("crouching", true);
		ctx.getInput().releaseKey(options -> options.keyShift);

		ready();
		command("fill 57 " + (y + 2) + " -3 64 " + (y + 2) + " 4 minecraft:stone");
		arrives("under a low ceiling", false);
		command("fill 57 " + (y + 2) + " -3 64 " + (y + 2) + " 4 minecraft:air");

		ready();
		command("fill 59 " + y + " -5 59 " + (y + 2) + " 6 minecraft:stone");
		command("fill 61 " + y + " -5 61 " + (y + 2) + " 6 minecraft:stone");
		arrives("in a corridor", false);
		command("fill 59 " + y + " -5 61 " + (y + 2) + " 6 minecraft:air");

		ready();
		server(p -> { // both halves at once: either goes without the other
			BlockState station = StarkBlocks.STATION.defaultBlockState();
			p.level().setBlock(new BlockPos(60, y, 1), station, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			p.level().setBlock(new BlockPos(60, y + 1, 1), station.setValue(SuitStationBlock.HALF, SuitStationBlock.Half.UPPER), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		});
		arrives("with their back against a charging station", false);
		command("fill 60 " + y + " 1 60 " + (y + 1) + " 1 minecraft:air");

		ready();
		command("fill 60 " + y + " -1 60 " + (y + 7) + " -1 minecraft:stone");
		command("fill 60 " + y + " 0 60 " + (y + 7) + " 0 minecraft:ladder[facing=south]");
		command("tp @a 60.5 " + (y + 4) + " 0.4 180 0");
		ctx.getInput().holdKey(options -> options.keyShift); // stays there
		ctx.waitFor(mc -> mc.player.onClimbable(), 40);
		arrives("on a ladder", true);
		ctx.getInput().releaseKey(options -> options.keyShift);
		command("fill 60 " + y + " -1 60 " + (y + 7) + " 0 minecraft:air");

		command("fill 56 " + y + " -4 65 " + (y + 4) + " 5 minecraft:water");
		ready();
		until(40, () -> test(ServerPlayer::isInWater));
		arrives("in water", true);
		command("fill 56 " + y + " -4 65 " + (y + 4) + " 5 minecraft:air");
		ctx.waitTicks(5);

		ready();
		command("summon minecraft:oak_boat 60.5 " + y + " 0.5");
		command("ride @p mount @e[type=minecraft:oak_boat,limit=1]");
		until(20, () -> test(ServerPlayer::isPassenger));
		arrives("seated in a boat", false);
		check("still seated", test(ServerPlayer::isPassenger));
		command("kill @e[type=minecraft:oak_boat]");

		ready();
		server(p -> {
			Benatar ship = new Benatar(Phase3Entities.BENATAR, p.level());
			ship.snapTo(60.5, y + 2, 0.5, 180, 0);
			p.level().addFreshEntity(ship);
			p.startRiding(ship);
		});
		until(20, () -> test(ServerPlayer::isPassenger));
		watch(SUIT);
		// At the controls that key may be one of the ship.
		server(p -> SuitCarrierItem.toggle(p, Gear.get(p, GearSlot.WRISTS)));
		check("seated in a ship: simply put on", until(20, this::worn) && carriers() == 0);
		whole("seated in a ship", SUIT, null);
		command("kill @e[type=mcu:benatar]");
		ctx.waitTicks(10);

		ready();
		command("summon minecraft:oak_boat 60.5 " + y + " 2.5");
		watch(SUIT);
		call();
		until(60, () -> ctx.computeOnClient(mc -> clock > 25f));
		command("ride @p mount @e[type=minecraft:oak_boat,limit=1]");
		check("sits down half way: the rest is put on at once", until(10, this::worn));
		ends("sits down half way");
		whole("sits down half way", SUIT, null);
		command("kill @e[type=minecraft:oak_boat]");

		for (SuitPiece[] some : new SuitPiece[][]{{SuitPiece.HELMET}, {SuitPiece.CHEST}, {SuitPiece.LEGS, SuitPiece.BOOTS}, {SuitPiece.HELMET, SuitPiece.LEGS, SuitPiece.BOOTS}}) {
			String what = "only " + List.of(some);
			ready(some);
			watch(some.length);
			call();
			check(what + ": worn", until(160, () -> test(p -> on(p) == some.length)) && until(60, () -> carriers() == 0));
			whole(what, some.length, null);
			check(what + ": nothing vanishes " + ctx.computeOnClient(mc -> List.copyOf(WRONG)), ctx.computeOnClient(mc -> WRONG.isEmpty()));
		}

		ready();
		server(p -> {
			for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).isEmpty()) p.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
			p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
		});
		arrives("over armour, the inventory full", true);
		check("what was worn waits underneath", test(p -> UnderSuit.get(p, SuitPiece.CHEST).is(Items.IRON_CHESTPLATE) && UnderSuit.get(p, SuitPiece.BOOTS).is(Items.IRON_BOOTS)));
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		ctx.waitTicks(3);
		call();
		check("and is worn again", until(20, this::stored) && test(p -> p.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE) && p.getItemBySlot(EquipmentSlot.FEET).is(Items.IRON_BOOTS)));
		until(160, () -> carriers() == 0);
	}

	// ------------------------------------------------------------------------------------------------ mishaps

	/** Putting it on or taking it off, half way. */
	private void half(boolean storing) {
		if (storing) readyWorn();
		else ready();
		watch(SUIT);
		call();
		ctx.waitFor(mc -> clock >= 0f && (storing ? clock < 46f : clock > 40f), 100);
	}

	private void mishaps() {
		for (boolean storing : new boolean[]{false, true}) {
			String way = storing ? "taken away" : "arriving";
			half(storing);
			// Of the whole bar: each piece that closes or opens makes it longer or shorter, and what is left in it as well.
			float[] left = sp.getServer().computeOnServer(s -> {
				ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
				float before = share(p);
				p.hurtServer(p.level(), p.damageSources().generic(), 4f);
				return new float[]{before, share(p)};
			});
			check("one can be hurt, " + way + " (" + left[0] + " of the bar, then " + left[1] + ")",
					left[1] < left[0] && until(60, () -> Math.abs(ctx.computeOnClient(mc -> share(mc.player)) - left[1]) < 0.01f));
			command("kill @a");
			ctx.waitTicks(30);
			whole("killed, " + way, SUIT, null);
			check("killed, " + way + ": all of it is on the ground", sp.getServer().computeOnServer(s -> {
				int n = 0;
				for (Entity e : s.overworld().getAllEntities()) if (e instanceof ItemEntity item) n += one(item.getItem());
				return n;
			}) == SUIT && carriers() == 0);

			command("execute in minecraft:the_nether run forceload add 180 20 190 30");
			ctx.waitTicks(20);
			half(storing);
			command("execute in minecraft:the_nether run fill 180 99 20 190 99 30 minecraft:stone");
			command("execute in minecraft:the_nether run fill 180 100 20 190 104 30 minecraft:air");
			command("execute in minecraft:the_nether run tp @a 185.5 100 25.5");
			check("into another land, " + way, until(160, () -> (storing ? stored() : worn()) && carriers() == 0));
			whole("into another land, " + way, SUIT, null);
			command("execute in minecraft:overworld run tp @a " + X + " " + y + " " + Z);
			ctx.waitTicks(20);

			half(storing);
			server(p -> {
				late(p);
				p.teleportTo(460.5, y + 1, 0.5);
			});
			// Late from when the game knows that they are there: on a slow line it hears of both at almost the same time.
			soon(40, () -> ctx.computeOnClient(mc -> mc.player.getX() > 400));
			server(Mark7Scenes::late);
			check("sent far away, " + way, until(160, () -> (storing ? stored() : worn()) && carriers() == 0));
			ctx.waitTicks(10);
			whole("sent far away, " + way, SUIT, storing ? List.of("worn", "held", "bare") : List.of("bare", "held", "worn"));
			McuMod.LOGGER.info("[check] note: {}, {} looks without the ground under them", way, ctx.computeOnClient(mc -> groundless));
			check("their land was late to come", ctx.computeOnClient(mc -> groundless > 8));
			command("tp @a " + X + " " + y + " " + Z);
			check("back from there", until(200, () -> ctx.computeOnClient(mc -> mc.player.onGround() && mc.player.getX() < 100)));

			half(storing);
			command("kill @e[type=mcu:suit_carrier]");
			ctx.waitTicks(2);
			check("its entity destroyed, " + way, soon(20, () -> storing ? stored() : worn()));
			ctx.waitTicks(10);
			whole("its entity destroyed, " + way, SUIT, null);
		}
		away();
	}

	/** The next land they are sent to takes some twelve ticks to come, as it does from a server that is far or slow. */
	private static void late(ServerPlayer p) {
		try {
			for (String name : List.of("desiredChunksPerTick", "batchQuota")) {
				var field = p.connection.chunkSender.getClass().getDeclaredField(name);
				field.setAccessible(true);
				field.setFloat(p.connection.chunkSender, name.equals("batchQuota") ? -0.2f : 0.1f);
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Somebody else leaves the game half way, then comes back. */
	private void away() {
		command("clear @a");
		server(this::reset);
		sp.getServer().runOnServer(s -> {
			ServerPlayer doll = Doll.join(s);
			doll.teleportTo(64.5, y, 0.5);
			HeroPowers.grantPath(doll, IronManAbilities.PATH);
			doll.setItemInHand(InteractionHand.MAIN_HAND, bracelets(SuitPiece.values()));
		});
		ctx.waitTicks(20);
		sp.getServer().runOnServer(s -> Doll.with(s, p -> SuitCarrierItem.toggle(p, p.getMainHandItem())));
		check("somebody else: some of it is worn", until(100, () -> dolls() > 0));
		int[] worn = {0};
		sp.getServer().runOnServer(s -> Doll.with(s, p -> {
			worn[0] = on(p);
			s.getPlayerList().remove(p);
		}));
		ctx.waitTicks(100);
		int waits = sp.getServer().computeOnServer(s -> {
			for (Entity e : s.overworld().getAllEntities()) if (e instanceof SuitCarrier carrier) return carrier.held().size();
			return -1;
		});
		shot("gone");
		check("gone from the game half way, the pod waits there with the rest (" + worn[0] + " worn, " + waits + " in it)", worn[0] > 0 && worn[0] + waits == SUIT);
		sp.getServer().runOnServer(s -> {
			ServerPlayer doll = Doll.join(s);
			// Whoever really logs in is read from their file first.
			doll.load(TagValueInput.create(ProblemReporter.DISCARDING, s.registryAccess(), s.getPlayerList().loadPlayerData(doll.nameAndId()).orElseThrow()));
			doll.teleportTo(66.5, y, 0.5);
		});
		check("back in the game, the rest closes on them", until(100, () -> dolls() == SUIT) && until(60, () -> carriers() == 0));
	}

	private int dolls() {
		return sp.getServer().computeOnServer(s -> on(s.getPlayerList().getPlayerByName(Doll.NAME)));
	}

	private void afterStopping(boolean storing) {
		sp.getConnection().waitForChunksRender();
		check("after the restart: " + (storing ? "in the pod" : "worn"), until(160, () -> (storing ? stored() : worn()) && carriers() == 0));
		int now = sp.getServer().computeOnServer(Mark7Scenes::everywhere);
		check("after the restart: four pieces (" + now + ")", now == SUIT);
		check("after the restart: nothing holds one any more", until(40, () -> ctx.computeOnClient(mc -> PodStep.frame(mc.player, 0f) == null)));
	}

	// ------------------------------------------------------------------------------------------------ films

	private void films() {
		String only = System.getenv().getOrDefault("MCU_FILM", "");
		quiet();
		server(p -> { // nothing is told on the screen meanwhile
			for (var each : p.level().getServer().getAdvancements().getAllAdvancements()) for (String criterion : p.getAdvancements().getOrStartProgress(each).getRemainingCriteria()) p.getAdvancements().award(each, criterion);
		});
		film(only, "chute", () -> {
			ready();
			camera = at -> new Vec3[]{at.add(4.6, 1.9, -3.4), at.add(0, 1.5, 0)};
			ctx.runOnClient(mc -> mc.options.renderDistance().set(12));
			drop(150);
			Film film = Film.start(ctx, "chute").roll(3);
			call();
			film.roll(92).stop();
			check("the fall", worn());
		});
		film(only, "sol", () -> {
			ready();
			camera = at -> new Vec3[]{at.add(-3.9, 1.9, -3.9), at.add(0.3, 1.25, 0.6)};
			ctx.waitTicks(10);
			Film film = Film.start(ctx, "sol").roll(3);
			call();
			film.roll(92).stop();
			check("the ground", worn());
		});
		film(only, "depart", () -> {
			ready();
			server(p -> {
				dress(p, Phase1Suits.MARK_VII);
				Gear.set(p, GearSlot.WRISTS, new ItemStack(Phase2Items.MARK_7_BRACELETS));
			});
			camera = at -> new Vec3[]{at.add(-3.9, 1.9, -3.9), at.add(0.3, 1.25, 0.6)};
			ctx.waitTicks(60);
			Film film = Film.start(ctx, "depart").roll(3);
			call();
			film.roll(92).stop();
			check("the leaving", test(p -> on(p) == 0));
		});
		film(only, "premiere", () -> {
			ready();
			ctx.runOnClient(mc -> mc.options.renderDistance().set(12));
			drop(150);
			quiet();
			Film film = Film.start(ctx, "premiere").roll(3);
			call();
			for (int i = 0; i < 92; i++) {
				float down = 52f * Math.clamp(i / 10f, 0f, 1f) - 40f * Math.clamp((i - 48) / 10f, 0f, 1f);
				ctx.runOnClient(mc -> mc.player.setXRot(down));
				film.roll(1);
			}
			film.stop();
			check("through one's own eyes", worn());
		});
		film(only, "premiere_sol", () -> {
			ready();
			ctx.runOnClient(mc -> mc.player.setXRot(32f));
			quiet();
			Film film = Film.start(ctx, "premiere_sol").roll(3);
			call();
			film.roll(92).stop();
			check("through one's own eyes, on the ground", worn());
		});
	}

	private void quiet() {
		ctx.runOnClient(mc -> {
			mc.gui.toastManager().clear();
			mc.gui.hud.getChat().clearMessages(true);
			ClientPlayNetworking.send(new QuietPayload(true));
		});
	}

	private void film(String only, String name, Runnable what) {
		if (!only.isEmpty() && !List.of(only.split(",")).contains(name)) return;
		what.run();
		ctx.runOnClient(mc -> mc.options.renderDistance().set(NEAR));
		if (camera != null) {
			camera = null;
			FixedCamera.leave(ctx);
		}
		server(p -> p.getAbilities().flying = false);
		command("tp @a " + X + " " + y + " " + Z + " 180 0");
		ctx.waitTicks(20);
	}
}
