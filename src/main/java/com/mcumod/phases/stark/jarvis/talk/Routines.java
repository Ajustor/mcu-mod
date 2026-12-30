package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.phases.stark.jarvis.Answer;
import com.mcumod.phases.stark.jarvis.DeviceNames;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Those of a base, kept in its server. Who may touch them is up to {@link RoutinePayloads}. No world here, unit-tested. */
public final class Routines {

	/** Of a server, at most. */
	public static final int MOST = 16;

	private final List<Routine> all = new ArrayList<>();
	private final Runnable changed;
	/** Told the name one had, and the one it has now: null once it is no more. */
	private BiConsumer<String, String> followed = (was, now) -> {
	};

	/** @param changed called when there is something to save */
	public Routines(Runnable changed) {
		this.changed = changed;
	}

	void follow(BiConsumer<String, String> followed) {
		this.followed = followed;
	}

	/** However they are written. */
	static boolean isSame(String name, String other) {
		return DeviceNames.key(name).equals(DeviceNames.key(other));
	}

	/** In the order they were made. */
	public List<Routine> all() {
		return List.copyOf(all);
	}

	public List<String> names() {
		return all.stream().map(Routine::name).toList();
	}

	/** The one of that name, however it is written; null if none. */
	public Routine named(String name) {
		int at = index(name);
		return at < 0 ? null : all.get(at);
	}

	private int index(String name) {
		String key = DeviceNames.key(name);
		if (!key.isEmpty()) for (int i = 0; i < all.size(); i++) if (all.get(i).key().equals(key)) return i;
		return -1;
	}

	/**
	 * Keeps that one, in the place of another or as a new one.
	 *
	 * @param which name of the one it replaces, empty for a new one
	 * @param taken whether a relay or a sensor has that name: one could not tell which is meant
	 */
	Answer save(String which, Routine routine, Predicate<String> taken) {
		int at = index(which), same = index(routine.name());
		if (at < 0 && !which.isBlank()) return Answer.GONE;
		if (routine.name().isEmpty()) return Answer.NAME_BAD;
		if (same >= 0 && same != at || taken.test(routine.name())) return Answer.NAME_TAKEN;
		if (at < 0 && all.size() >= MOST) return Answer.FULL;
		if (at >= 0 && all.get(at).equals(routine)) return Answer.ALREADY;
		if (at < 0) all.add(routine);
		else followed.accept(all.set(at, routine).name(), routine.name());
		changed.run();
		return Answer.DONE;
	}

	Answer remove(String which) {
		int at = index(which);
		if (at < 0) return Answer.GONE;
		followed.accept(all.remove(at).name(), null);
		changed.run();
		return Answer.DONE;
	}

	public void write(ValueOutput out) {
		out.store("routines", Routine.CODEC.listOf(), all());
	}

	public void read(ValueInput in) {
		load(in.read("routines", Routine.CODEC.listOf()).orElse(List.of()));
	}

	/** What was saved may have been written by hand. */
	void load(List<Routine> saved) {
		all.clear();
		for (Routine routine : saved) if (all.size() < MOST && !routine.name().isEmpty() && index(routine.name()) < 0) all.add(routine);
	}
}
