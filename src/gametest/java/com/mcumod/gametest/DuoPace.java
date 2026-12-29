package com.mcumod.gametest;

import com.mcumod.McuMod;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/**
 * The server and both games of {@link DuoScenes} go at the same pace, that of the slowest: a tick here is a tick there. Without it, how long
 * something lasts for the others would depend on the computer. They count their ticks in one file they all have in memory.
 */
final class DuoPace {

	/** By how many ticks one may be ahead. */
	private static final int LEAD = 2;
	/** Somebody who starts, leaves or closes a game does not count any more after that. */
	private static final long PATIENCE = 15_000_000_000L;
	private static final VarHandle LONG = MethodHandles.byteBufferViewVarHandle(long[].class, ByteOrder.nativeOrder());

	/** For Tony, then for Steve: the ticks of their game, 0 while they are not in the world; and how far they may go. */
	private final ByteBuffer shared;

	private DuoPace() {
		try (FileChannel file = FileChannel.open(Path.of(System.getenv("MCU_DUO_DIR"), "pace"), StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
			shared = file.map(FileChannel.MapMode.READ_WRITE, 0, 32).order(ByteOrder.nativeOrder());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private long get(int place) {
		return (long) LONG.getVolatile(shared, place * 8);
	}

	private void set(int place, long value) {
		LONG.setVolatile(shared, place * 8, value);
	}

	static void server() {
		DuoPace pace = new DuoPace();
		long[] behind = {Long.MIN_VALUE, Long.MIN_VALUE}, lost = {0, 0};
		ServerTickEvents.START_SERVER_TICK.register(server -> {
			long now = server.getTickCount();
			// Told to hurry ("tick sprint"): nobody could follow. The count starts again after that.
			boolean hurries = server.tickRateManager().isSprinting();
			for (int who = 0; who < 2; who++) {
				if (hurries) {
					behind[who] = Long.MIN_VALUE;
					pace.set(2 + who, 0);
					continue;
				}
				long since = System.nanoTime();
				while (true) {
					long theirs = pace.get(who);
					if (theirs == 0 || theirs == lost[who]) {
						behind[who] = Long.MIN_VALUE;
						pace.set(2 + who, 0);
						break;
					}
					if (behind[who] == Long.MIN_VALUE) behind[who] = now - theirs;
					pace.set(2 + who, now - behind[who] + LEAD);
					if (now - behind[who] - theirs <= LEAD) break;
					if (System.nanoTime() - since > PATIENCE) {
						McuMod.LOGGER.warn("[pace] {} does not follow any more", who == 0 ? "Tony" : "Steve");
						lost[who] = theirs;
						continue;
					}
					LockSupport.parkNanos(200_000);
				}
			}
		});
	}

	static void client(boolean host) {
		DuoPace pace = new DuoPace();
		int who = host ? 0 : 1;
		long[] ticks = {0};
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.player == null || mc.level == null) {
				pace.set(who, 0);
				return;
			}
			pace.set(who, ++ticks[0]);
			long since = System.nanoTime();
			while (pace.get(2 + who) != 0 && ticks[0] > pace.get(2 + who) && System.nanoTime() - since < PATIENCE) LockSupport.parkNanos(200_000);
		});
	}
}
