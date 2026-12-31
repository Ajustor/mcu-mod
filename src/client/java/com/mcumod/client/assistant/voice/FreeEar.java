package com.mcumod.client.assistant.voice;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

/**
 * A second ear that expects no word in particular, for what is no order. It costs much more than the first one: it only begins once the assistant is spoken to, with
 * what was said so far, and on a thread of its own. Whoever understood an order never waits for it.
 */
final class FreeEar implements AutoCloseable {

	/** Of what was said before the name: half a second. And at the most: half a minute. */
	private static final int BEFORE = 8, MOST = 500;

	interface Opened {
		Ear open() throws java.io.IOException;
	}

	private final ExecutorService worker = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().priority(Thread.MIN_PRIORITY + 1).name("MCU listening freely").factory());
	private final Deque<byte[]> sound = new ArrayDeque<>();
	private final StringBuilder text = new StringBuilder();
	private final Supplier<Ear> opened;
	/** Of the worker alone. */
	private Ear ear;
	private boolean begun;
	private int given;

	FreeEar(Opened opened) {
		this.opened = () -> {
			try {
				return opened.open();
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		};
	}

	/** @param idle nothing is being said yet; spoken: it is to the assistant */
	void hear(byte[] part, int length, boolean idle, boolean spoken) {
		if (given >= MOST) return;
		byte[] copy = java.util.Arrays.copyOf(part, length);
		if (begun) give(copy);
		else {
			sound.add(copy);
			if (idle) while (sound.size() > BEFORE) sound.poll();
			if (sound.size() > MOST) sound.poll();
			if (spoken) begin();
		}
	}

	private void begin() {
		begun = true;
		sound.forEach(this::give);
		sound.clear();
	}

	private void give(byte[] part) {
		given++;
		worker.execute(() -> {
			if (ear == null) ear = opened.get();
			if (ear.hear(part, part.length) instanceof String some) text.append(some).append(' ');
		});
	}

	/** The sentence is over. @return what it was, as soon as that is known; null if nobody wants to know */
	CompletableFuture<String> end(boolean spoken) {
		if (!begun && spoken) begin();
		boolean any = begun;
		begun = false;
		given = 0;
		sound.clear();
		if (!any) return null;
		CompletableFuture<String> whole = new CompletableFuture<>();
		worker.execute(() -> {
			try {
				String said = text + (ear == null ? "" : ear.rest());
				text.setLength(0);
				whole.complete(said.replaceAll("\\s+", " ").strip());
			} finally {
				whole.complete(""); // whatever went wrong
			}
		});
		return whole;
	}

	/** Once it is through with what it was given: nothing may be read out of a model that is gone. */
	@Override
	public void close() {
		worker.execute(() -> {
			if (ear != null) ear.close();
			ear = null;
		});
		worker.close();
	}
}
