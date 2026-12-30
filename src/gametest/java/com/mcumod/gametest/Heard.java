package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.gametest.mixin.PlayerChunkSenderAccessor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldBuilder;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.world.level.ChunkPos;

/**
 * What a scene is given to play with. The server and the game of the player are not the same place: what one says is known to the other a tick
 * later, or two, or eight when the line is slow. A scene that has said something to the server, or that has let some time go by, only looks at
 * the game or presses a key once the game has heard all of what the server had to say by then, and a key once there is land around the player;
 * and the server has heard the last key before it is asked about it. A scene that looks at every tick, or presses one key after the other, is left alone: nothing comes between its ticks.
 * Nor between two keys when the first is still held: what it does goes on meanwhile, and whoever crouches in flight would sink before he throws.
 * Nor when a key goes down as another one goes up, nor between the two taps of one that is tapped twice.
 */
final class Heard {

	/** Ticks the land is waited for, at most. */
	private static final int LAND = 200;

	private final ClientGameTestContext game;
	private TestServerConnection line;
	/** Ticks between the two taps of a key tapped twice, at most: a little less than the game allows. */
	private static final int TWICE = 4;

	/** Ticks the scene has let go by. */
	private long now;
	/** When the scene last spoke to the server, when it last pressed a key, when the game last said something by itself; -1 once it was heard. */
	private long said = -1, pressed = -1, sent = -1;
	/** Several ticks went by at once since the game was last known to have heard everything. */
	private boolean rested;
	/** The player may have been sent elsewhere since a key was last pressed. */
	private boolean moved;
	/** Keys and buttons that are down. */
	private final Set<Object> held = new HashSet<>();
	/** The last one that went up, and when; null once the scene has done anything else than wait. */
	private Object left;
	private long leftAt;

	private Heard(ClientGameTestContext game) {
		this.game = game;
	}

	static ClientGameTestContext by(ClientGameTestContext game) {
		return new Heard(game).context();
	}

	private ClientGameTestContext context() {
		TestInput keys = as(TestInput.class, (what, call) -> {
			boolean let = what.startsWith("release");
			if (!let) {
				if (held.isEmpty() && !goesOn(key(what, call.with()))) {
					if (said >= 0 || rested) hears();
					if (moved) stands();
				}
				pressed = now;
			}
			if (let || !what.startsWith("hold")) {
				left = key(what, call.with());
				leftAt = now;
			}
			if (let) held.remove(left);
			else if (what.startsWith("hold") && !what.endsWith("For")) held.add(key(what, call.with()));
			return call.go(game.getInput());
		});
		return as(ClientGameTestContext.class, (what, call) -> switch (what) {
			case "getInput" -> keys;
			case "worldBuilder" -> builder(game.worldBuilder());
			case "waitTick" -> {
				now++;
				yield call.go(game);
			}
			case "waitTicks" -> {
				int ticks = (int) call.with()[0];
				now += ticks;
				rested |= ticks > 1;
				moved |= ticks > 1;
				yield call.go(game);
			}
			case "waitFor", "waitForScreen" -> {
				Object ticks = call.go(game);
				now += (int) ticks;
				yield ticks;
			}
			case "restoreDefaultGameOptions" -> call.go(game);
			default -> {
				left = null;
				if (rested || said == now) hears();
				if (what.equals("runOnClient")) sent = now;
				yield call.go(game);
			}
		});
	}

	/** Part of the same gesture as the key that has just gone up. */
	private boolean goesOn(Object key) {
		return left != null && said < 0 && (now == leftAt || now - leftAt <= TWICE && key.equals(left));
	}

	/** The same for whoever holds it and whoever lets go of it, however they name it. */
	@SuppressWarnings("unchecked")
	private Object key(String what, Object[] with) {
		String kind = what.replaceFirst("hold|release|press", "").replaceFirst("For$", "");
		if (with == null || with.length == 0) return kind;
		if (with[0] instanceof Function<?, ?> named) return List.of(kind, game.computeOnClient(mc -> ((Function<Options, KeyMapping>) named).apply(mc.options)));
		return List.of(kind, with[0]);
	}

	private TestWorldBuilder builder(TestWorldBuilder builder) {
		TestWorldBuilder[] self = {null};
		return self[0] = as(TestWorldBuilder.class, (what, call) -> {
			Object made = call.go(builder);
			return made instanceof TestSingleplayerContext world ? world(world) : made instanceof TestWorldBuilder ? self[0] : made;
		});
	}

	private TestSingleplayerContext world(TestSingleplayerContext world) {
		TestServerConnection there = world.getConnection();
		TestServerContext server = world.getServer();
		line = there;
		said = pressed = sent = -1;
		rested = false;
		left = null;
		TestServerContext asked = as(TestServerContext.class, (what, call) -> {
			// A key is seen by the game at its next tick, and what it says then may come one tick later.
			if (pressed >= 0 && now == pressed + 1 || sent >= 0 && now <= sent + 1) isHeard();
			left = null;
			Object answer = call.go(server);
			if (what.startsWith("run")) {
				said = now;
				moved = true;
			}
			return answer;
		});
		TestServerConnection looked = as(TestServerConnection.class, (what, call) -> {
			if (what.startsWith("waitForChunks") && (rested || said >= 0)) {
				// Whoever was sent elsewhere is only told at the next tick which land is around them now: until then, all of the old one is there.
				hears();
				game.waitTicks(2);
				hears();
			}
			try {
				return call.go(there);
			} catch (AssertionError e) {
				if (what.startsWith("waitForChunks")) missing(server);
				throw e;
			}
		});
		return as(TestSingleplayerContext.class, (what, call) -> switch (what) {
			case "getServer" -> asked;
			case "getConnection" -> looked;
			case "getWorldSave" -> {
				TestWorldSave save = world.getWorldSave();
				yield as(TestWorldSave.class, (which, again) -> which.equals("open") ? world(save.open()) : again.go(save));
			}
			case "close" -> {
				line = null;
				yield call.go(world);
			}
			default -> call.go(world);
		});
	}

	/** The land never came: which, and who still has to do something about it. */
	private void missing(TestServerContext server) {
		McuMod.LOGGER.info("[check] note: the game: {}", (String) game.computeOnClient(mc -> {
			if (mc.level == null || mc.player == null) return "no world";
			int far = mc.options.getEffectiveRenderDistance(), away = 0;
			ChunkPos here = mc.player.chunkPosition();
			for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++) if (!mc.level.getChunkSource().hasChunk(here.x() + x, here.z() + z)) away++;
			return "at " + mc.player.position() + ", " + away + " chunks missing as far as " + far + ", all drawn " + mc.levelRenderer.hasRenderedAllSections() + ", " + mc.gui.screen();
		}));
		McuMod.LOGGER.info("[check] note: the server: {}", (String) server.computeOnServer(s -> s.getPlayerList().getPlayers().stream().map(p -> {
			var sender = (PlayerChunkSenderAccessor) p.connection.chunkSender;
			return p.getPlainTextName() + " at " + p.position() + ", " + sender.getPendingChunks().size() + " chunks to send, their own " + sender.getPendingChunks().contains(p.chunkPosition().pack())
					+ ", " + sender.getUnacknowledgedBatches() + " not answered, as far as " + s.getPlayerList().getViewDistance() + "; " + Rough.told(p.getUUID());
		}).toList().toString()));
	}

	/** The game: all that the server has said so far. */
	private void hears() {
		said = -1;
		rested = false;
		waits(true);
	}

	/** Whoever was sent elsewhere has nothing to act upon until the land around them is there; and the server lets them do nothing until they have said that they are there. */
	private void stands() {
		moved = false;
		int i = 0;
		for (; i < LAND && line != null && game.computeOnClient(mc -> mc.player != null && mc.level != null
				&& !mc.level.getChunkSource().hasChunk(mc.player.chunkPosition().x(), mc.player.chunkPosition().z())); i++) game.waitTick();
		isHeard();
		if (i == 0) return;
		hears();
		isHeard();
	}

	/** The server: all that the game has said so far. */
	private void isHeard() {
		pressed = sent = -1;
		waits(false);
	}

	private void waits(boolean game) {
		if (line == null || !this.game.computeOnClient(mc -> mc.player != null && mc.getConnection() != null)) return;
		try {
			if (game) line.waitForClientboundPackets();
			else line.waitForServerboundPackets();
		} catch (AssertionError e) {
			McuMod.LOGGER.warn("[check] note: the {} has not heard everything after a long while: {}", game ? "game" : "server", e.getMessage());
		}
	}

	// ------------------------------------------------------------------------------------------------ in between

	private interface Between {
		Object asked(String what, Call call) throws Throwable;
	}

	private record Call(Method method, Object[] with) {
		private Object go(Object target) throws Throwable {
			try {
				return method.invoke(target, with);
			} catch (InvocationTargetException e) {
				throw e.getCause();
			}
		}
	}

	private static <T> T as(Class<T> type, Between between) {
		InvocationHandler handler = (self, method, with) -> method.getDeclaringClass() == Object.class
				? new Call(method, with).go(between) : between.asked(method.getName(), new Call(method, with));
		return type.cast(Proxy.newProxyInstance(Heard.class.getClassLoader(), new Class<?>[]{type}, handler));
	}
}
