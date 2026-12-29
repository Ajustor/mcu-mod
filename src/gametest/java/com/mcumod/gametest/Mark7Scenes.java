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
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The pod of the Mark VII shutting the suit on whoever plays, on their feet and in a fall, and the other way round, wherever they are and
 * whatever happens half way. The pieces are counted at the end of every tick of the server, in every land. Parts of {@code mark7}: rules,
 * mishaps, films.
 */
final class Mark7Scenes extends HeroScenes {

	private static final int SUIT = 4;
	private static final double X = 60.5, Z = 0.5;
	/** Chunks seen, but in the films of a fall. */
	private static final int NEAR = 5;

	/** Looked at every tick of the server: the pieces there were, those that flew by themselves, and the tick each was first worn on. */
	private static volatile int least, most, flown, tick;
	private static final Map<SuitPiece, Integer> WORN = new TreeMap<>();
	private static final Set<SuitCarrier> CARRIERS = new HashSet<>();
	/** Looked at every tick of the client: what one is, one thing after the other, and what went wrong. */
	private static final List<String> SEEN = new ArrayList<>(), WRONG = new ArrayList<>();
	private static final Set<SuitPiece> OVER = new HashSet<>();
	private static float clock, lay;
	/** How far the pod goes in a tick from the body it is around, at its most, once it is there. */
	private static double strays;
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
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			Mark7Scenes scenes = new Mark7Scenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
			scenes.stage();
			String part = System.getenv().getOrDefault("MCU_PART", "");
			if (part.isEmpty() || part.equals("films")) scenes.films();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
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
		PodPose.Frame frame = PodStep.frame(mc.player, 1f);
		int on = on(mc.player);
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
		if (pod != null && frame.t() > PodSequence.THERE && frame.t() < PodSequence.LEAVES + 3f) strays = Math.max(strays, here.distanceTo(pod));
		pod = here;
	}

	private static void wrong(String what) {
		if (WRONG.size() < 12) WRONG.add(what);
	}

	private void watch() {
		server(p -> {
			least = most = SUIT;
			flown = tick = 0;
			WORN.clear();
		});
		ctx.runOnClient(mc -> {
			SEEN.clear();
			WRONG.clear();
			OVER.clear();
			clock = -1f;
			lay = 0f;
			strays = 0;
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
		command("kill @e[type=minecraft:item]");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(new ItemStack(Phase2Items.MARK_7_BRACELETS)));
			Gear.set(p, GearSlot.WRISTS, bracelets(pieces.length == 0 ? SuitPiece.values() : pieces));
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
		});
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.runOnClient(mc -> mc.player.setYBodyRot(180f));
		until(100, () -> carriers() == 0);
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
		ctx.runOnClient(mc -> mc.options.renderDistance().set(height > 100 ? 12 : NEAR));
		command("tp @a " + X + " " + (y + height) + " " + Z + " 180 0");
		ctx.waitFor(mc -> mc.player.position().y > y + height - 6 && mc.player.getDeltaMovement().y < -0.1, 100);
	}

	// ------------------------------------------------------------------------------------------------ films

	private void films() {
		String only = System.getenv().getOrDefault("MCU_FILM", "");
		server(p -> { // nothing is told on the screen meanwhile
			for (var each : p.level().getServer().getAdvancements().getAllAdvancements()) for (String criterion : p.getAdvancements().getOrStartProgress(each).getRemainingCriteria()) p.getAdvancements().award(each, criterion);
		});
		film(only, "chute", () -> {
			ready();
			camera = at -> new Vec3[]{at.add(4.6, 1.9, -3.4), at.add(0, 1.5, 0)};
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
			ctx.runOnClient(mc -> mc.player.setXRot(18f));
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
