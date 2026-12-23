package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.client.render.portal.PortalCrossing;
import com.mcumod.phases.phase2.entity.SlingPortal;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Two players, each in a game of their own, on a real dedicated server: Tony goes through portals, Steve watches and
 * follows. They wait for each other through small files in {@code MCU_DUO_DIR}.
 */
final class DuoScenes {

	private static final String TONY = "Tony", STEVE = "Steve";

	private final ClientGameTestContext ctx;
	private final boolean host;
	private long nextTick;
	private boolean loading;
	private int held;
	private int reports;

	DuoScenes(ClientGameTestContext ctx, boolean host) {
		this.ctx = ctx;
		this.host = host;
	}

	// ------------------------------------------------------------------ the two stories

	void run() {
		connect();
		if (host) tony();
		else steve();
		if (host) leave();
		ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
	}

	private void tony() {
		String there = "execute in minecraft:the_nether run ";
		server("gamerule spawn_mobs false");
		server("time set noon");
		server(there + "forceload add 184 16 232 64");
		pause(80);
		server(there + "fill 198 80 32 214 88 48 minecraft:air");
		server(there + "fill 198 79 32 214 79 48 minecraft:crimson_nylium");
		server(there + "fill 212 80 34 212 85 46 minecraft:blackstone");
		server(there + "setblock 211 82 40 minecraft:glowstone");
		server(there + "summon minecraft:piglin 208.5 80 37.5 {NoAI:1b,IsImmuneToZombification:1b,Rotation:[90f,0f],PersistenceRequired:1b}");
		server(there + "forceload remove all");
		await("steve_in");
		server("gamemode creative @a");
		server("suit Tony");
		place(TONY, "minecraft:overworld", "60.5 -60 3 180 0");
		place(STEVE, "minecraft:overworld", "63.5 -60 3.5 155 3");
		pause(30);
		check("both players see each other", players(here()) == 2);
		signal("stage", "");
		await("steve_saw_suit");

		server("nether");
		check("live view of the Nether", until(100, () -> live() && beyond(Level.NETHER, EntityTypes.PIGLIN) == 1));
		shot("a_nether");
		await("steve_sees_nether");
		walkTo(Level.NETHER);
		pause(15);
		check("crossed without a loading screen, " + held + " ticks on the threshold", in(Level.NETHER) && !loading);
		check("the server agrees", agrees(TONY));
		turn(90);
		check("Steve is seen back home", until(60, () -> beyond(Level.OVERWORLD, EntityTypes.PLAYER) == 1));
		pause(5);
		shot("b_steve_through_portal");
		signal("tony_there", "");
		await("steve_saw_tony");
		place(TONY, "minecraft:the_nether", "206.5 80 42.5 90 5");
		pause(5);
		signal("tony_aside", "");
		await("steve_there");
		check("both are in the Nether, once each", until(40, () -> players(here()) == 2) && beyond(Level.OVERWORLD, EntityTypes.PLAYER) == 0);
		shot("c_together");
		signal("tony_ready", "");
		await("steve_teleported");
		check("Steve left, and is seen back home", until(80, () -> players(here()) == 1 && beyond(Level.OVERWORLD, EntityTypes.PLAYER) == 1));
		server("nether");
		place(TONY, "minecraft:the_nether", "203.5 80 40.5 90 0");
		until(100, this::live);
		pause(10);
		walkTo(Level.OVERWORLD);
		pause(15);
		check("walked back without a loading screen, " + held + " ticks on the threshold", in(Level.OVERWORLD) && !loading);
		check("the server agrees again", agrees(TONY));
		check("both are home, once each", players(here()) == 2);
		signal("tony_back", "");
		await("steve_saw_back");

		server("far");
		place(TONY, "minecraft:overworld", "60.5 -60 3 180 0");
		until(100, this::live);
		pause(10);
		walkUntil(p -> p.x > 100);
		pause(20);
		check("walked 70 blocks away", me().x > 100 && agrees(TONY));
		signal("tony_far", "");
		await("steve_saw_far");

		// Steve quits while the server is showing them the Nether.
		server("nether");
		await("steve_gone");
		pause(20);
		check("Steve is gone", players(here()) == 1 && ctx.computeOnClient(mc -> mc.getConnection().getOnlinePlayers().size()) == 1);
		server("close");
		check("nothing left of the other world", until(60, () -> !known(Level.NETHER)));
		pause(10);
	}

	private void steve() {
		signal("steve_in", "");
		await("stage");
		pause(10);
		check("both players see each other", players(here()) == 2);
		shot("a_tony_in_armour");
		signal("steve_saw_suit", "");

		check("live view of a portal opened by someone else", until(140, () -> live() && beyond(Level.NETHER, EntityTypes.PIGLIN) == 1));
		shot("b_nether");
		signal("steve_sees_nether", "");
		await("tony_there");
		check("Tony is beyond, and only there", until(40, () -> beyond(Level.NETHER, EntityTypes.PLAYER) == 1 && players(here()) == 1));
		shot("c_tony_beyond");
		signal("steve_saw_tony", "");
		await("tony_aside");
		check("Tony is seen moving there", until(40, () -> {
			Vec3 at = where(Level.NETHER, TONY);
			return at != null && at.distanceTo(new Vec3(206.5, 80, 42.5)) < 0.1;
		}));
		place(STEVE, "minecraft:overworld", "60.5 -60 2 180 0");
		pause(15);
		walkTo(Level.NETHER);
		pause(20);
		check("followed without a loading screen, " + held + " ticks on the threshold", in(Level.NETHER) && !loading);
		check("the server agrees", agrees(STEVE));
		signal("steve_there", "");
		check("both are in the Nether, once each", until(40, () -> players(here()) == 2) && beyond(Level.OVERWORLD, EntityTypes.PLAYER) == 0);
		shot("d_together");
		await("tony_ready");

		// Not every way home is on foot: the usual teleport, into a world already known.
		place(STEVE, "minecraft:overworld", "63.5 -60 3.5 155 3");
		check("teleported home", until(100, () -> in(Level.OVERWORLD) && screenless()));
		pause(10);
		check("the server agrees again", agrees(STEVE));
		signal("steve_teleported", "");
		await("tony_back");
		check("Tony came back, once", until(40, () -> players(here()) == 2) && beyond(Level.NETHER, EntityTypes.PLAYER) == 0);
		shot("e_tony_back");
		signal("steve_saw_back", "");

		await("tony_far");
		check("Tony is seen 70 blocks away", until(40, () -> {
			Vec3 at = where(Level.OVERWORLD, TONY);
			return at != null && at.x > 100 && players(here()) == 2;
		}));
		shot("f_tony_far");
		signal("steve_saw_far", "");
		check("the Nether is shown again", until(140, () -> live() && known(Level.NETHER)));
		leave();
		signal("steve_gone", "");
	}

	// ------------------------------------------------------------------ connection

	private void connect() {
		String address = System.getenv("MCU_DUO_ADDRESS");
		ctx.runOnClient(mc -> ConnectScreen.startConnecting(mc.gui.screen(), mc, ServerAddress.parseString(address),
				new ServerData("duo", address, ServerData.Type.OTHER), false, null));
		check("joined the dedicated server", until(600, () -> ctx.computeOnClient(mc -> mc.player != null) && screenless()));
		pause(20);
	}

	private void leave() {
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.network.chat.Component.literal("bye")));
		check("left cleanly", until(100, () -> ctx.computeOnClient(mc -> mc.level == null)) && !known(Level.NETHER));
	}

	private void server(String what) {
		ctx.runOnClient(mc -> mc.getConnection().sendCommand("mcutest " + what));
	}

	private void place(String player, String dimension, String where) {
		server("execute in " + dimension + " run tp " + player + " " + where);
	}

	/** Compares where the server has this player with where their own game has them. */
	private boolean agrees(String name) {
		String report = (host ? "tony" : "steve") + "_where_" + reports++;
		server("where " + report);
		await(report);
		Vec3 me = me();
		String mine = ctx.computeOnClient(mc -> mc.level.dimension().identifier().toString());
		for (String line : read(report).split("\n")) {
			String[] w = line.trim().split(" ");
			if (!w[0].equals(name)) continue;
			double off = me.distanceTo(new Vec3(Double.parseDouble(w[2]), Double.parseDouble(w[3]), Double.parseDouble(w[4])));
			McuMod.LOGGER.info("[duo] server: {}, client: {} {}", line.trim(), mine, me);
			return w[1].equals(mine) && off < 0.05;
		}
		return false;
	}

	// ------------------------------------------------------------------ time and steps

	/** The test client runs as fast as it can; the server does not. */
	private void tick() {
		long now = System.nanoTime();
		if (now < nextTick) {
			try {
				Thread.sleep((nextTick - now) / 1_000_000);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
		nextTick = Math.max(nextTick, System.nanoTime() - 50_000_000) + 50_000_000;
		ctx.waitTicks(1);
	}

	private void pause(int ticks) {
		for (int i = 0; i < ticks; i++) tick();
	}

	private boolean until(int ticks, BooleanSupplier condition) {
		for (int i = 0; i < ticks; i++) {
			if (condition.getAsBoolean()) return true;
			tick();
		}
		return condition.getAsBoolean();
	}

	private void walkTo(ResourceKey<Level> dimension) {
		walk(() -> in(dimension));
	}

	private void walkUntil(Predicate<Vec3> there) {
		walk(() -> there.test(me()));
	}

	private void walk(BooleanSupplier arrived) {
		loading = false;
		held = 0;
		ctx.getInput().holdKey(options -> options.keyUp);
		for (int i = 0; i < 80 && !arrived.getAsBoolean(); i++) {
			tick();
			loading |= !screenless();
			if (ctx.computeOnClient(mc -> PortalCrossing.threshold() != null)) held++;
		}
		pause(3);
		ctx.getInput().releaseKey(options -> options.keyUp);
		loading |= !screenless();
	}

	private void turn(float yaw) {
		ctx.runOnClient(mc -> mc.player.setYRot(yaw));
		pause(2);
	}

	// ------------------------------------------------------------------ what this player's game knows

	private boolean screenless() {
		return ctx.computeOnClient(mc -> mc.gui.screen() == null);
	}

	private Vec3 me() {
		return ctx.computeOnClient(mc -> mc.player.position());
	}

	private boolean in(ResourceKey<Level> dimension) {
		return ctx.computeOnClient(mc -> mc.level != null && mc.level.dimension() == dimension);
	}

	private ResourceKey<Level> here() {
		return ctx.computeOnClient(mc -> mc.level.dimension());
	}

	private static ClientLevel level(Minecraft mc, ResourceKey<Level> dimension) {
		return mc.level != null && mc.level.dimension() == dimension ? mc.level : ForeignWorlds.find(dimension.identifier());
	}

	private int players(ResourceKey<Level> dimension) {
		return beyond(dimension, EntityTypes.PLAYER);
	}

	private int beyond(ResourceKey<Level> dimension, EntityType<?> type) {
		return ctx.computeOnClient(mc -> {
			ClientLevel level = level(mc, dimension);
			int n = 0;
			if (level != null) for (Entity e : level.entitiesForRendering()) if (e.getType() == type) n++;
			return n;
		});
	}

	private Vec3 where(ResourceKey<Level> dimension, String name) {
		return ctx.computeOnClient(mc -> {
			ClientLevel level = level(mc, dimension);
			if (level != null) {
				for (Entity e : level.entitiesForRendering()) {
					if (e instanceof Player player && player.getGameProfile().name().equals(name)) return e.position();
				}
			}
			return null;
		});
	}

	private boolean known(ResourceKey<Level> dimension) {
		return ctx.computeOnClient(mc -> ForeignWorlds.find(dimension.identifier()) != null);
	}

	private boolean live() {
		return ctx.computeOnClient(mc -> {
			if (mc.level == null) return false;
			for (Entity e : mc.level.entitiesForRendering()) if (e instanceof SlingPortal portal && LivePortals.isLive(portal)) return true;
			return false;
		});
	}

	private void check(String what, boolean ok) {
		McuMod.LOGGER.info("[check] {} {}", ok ? "ok" : "FAIL", what);
	}

	private void shot(String name) {
		ctx.takeScreenshot("70" + name);
	}

	// ------------------------------------------------------------------ signals between the games

	private static Path file(String name) {
		return Path.of(System.getenv("MCU_DUO_DIR"), name + ".signal");
	}

	static void signal(String name, String text) {
		try {
			Path draft = Files.writeString(file(name + "_draft"), text);
			Files.move(draft, file(name), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static String read(String name) {
		try {
			return Files.readString(file(name));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private void await(String name) {
		if (!until(700, () -> Files.exists(file(name)))) throw new AssertionError("The other player never got to: " + name);
	}
}
