package com.mcumod.client.gui.jarvis;

import com.mcumod.phases.stark.jarvis.DeviceNames;
import com.mcumod.phases.stark.jarvis.RelaySignal;
import com.mcumod.phases.stark.jarvis.talk.Routine;
import com.mcumod.phases.stark.jarvis.talk.Routine.Kind;
import com.mcumod.phases.stark.jarvis.talk.Routine.Step;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;

/** A routine being written, next to the one the server has. Its name is in the field of the screen. Nothing is drawn here, unit-tested. */
final class RoutineDraft {

	/** A step that can be changed: it remembers its relay, its level and its suit while its kind goes round. */
	static final class Action {
		Kind kind;
		/** Null until there is one. */
		BlockPos relay;
		int level = RelaySignal.FULL;
		String suit = "";

		private Action(Kind kind, BlockPos relay) {
			this.kind = kind;
			this.relay = relay;
		}

		private Action(Step step) {
			this(step.kind(), step.kind().isSuit() ? null : step.relay());
			if (step.kind() == Kind.LEVEL) level = step.level();
			suit = step.suit();
		}

		private Step step() {
			return new Step(kind, relay == null ? BlockPos.ZERO : relay, level, suit);
		}
	}

	private Routine saved;
	private final List<Action> actions = new ArrayList<>();

	/** @param saved as the server has it; null for a new one */
	RoutineDraft(Routine saved) {
		load(saved);
	}

	private void load(Routine routine) {
		saved = routine;
		actions.clear();
		if (routine != null) routine.steps().forEach(step -> actions.add(new Action(step)));
	}

	boolean isNew() {
		return saved == null;
	}

	/** The name the server knows it by; empty for a new one. */
	String which() {
		return saved == null ? "" : saved.name();
	}

	List<Action> actions() {
		return Collections.unmodifiableList(actions);
	}

	boolean isFull() {
		return actions.size() >= Routine.STEPS;
	}

	// ------------------------------------------------------------------------------------------------ changing it

	/** @param relay the first one there is; null if there is none, and it is about a suit then */
	void add(BlockPos relay) {
		if (!isFull()) actions.add(new Action(relay == null ? Kind.SUIT_CALL : Kind.ON, relay));
	}

	/** The next kind; those of a relay are left out if there is none. */
	void cycle(int which, BlockPos relay) {
		Action action = actions.get(which);
		if (action.relay == null) action.relay = relay;
		do action.kind = Kind.values()[(action.kind.ordinal() + 1) % Kind.values().length];
		while (!action.kind.isSuit() && action.relay == null);
	}

	/** @param by 1 or -1. @return where it is then */
	int move(int which, int by) {
		int to = which + by;
		if (to < 0 || to >= actions.size()) return which;
		Collections.swap(actions, which, to);
		return to;
	}

	void remove(int which) {
		actions.remove(which);
	}

	// ------------------------------------------------------------------------------------------------ next to that of the server

	Routine routine(String name) {
		return new Routine(name, actions.stream().map(Action::step).toList());
	}

	boolean changed(String name) {
		return saved == null ? !name.isBlank() || !actions.isEmpty() : !routine(name).equals(saved);
	}

	boolean canSave(String name) {
		return changed(name) && !DeviceNames.clean(name).isEmpty();
	}

	/** The server has it like that now. What was changed since is kept. */
	void kept(Routine now) {
		saved = now;
	}

	/** The server says what it has. One that is gone is a new one from now on, and one nobody was changing follows. @return whether it does */
	boolean told(List<Routine> all, String name) {
		if (saved == null) return false;
		String key = DeviceNames.key(saved.name());
		Routine now = all.stream().filter(one -> DeviceNames.key(one.name()).equals(key)).findFirst().orElse(null);
		if (now == null) saved = null;
		else if (!now.equals(saved)) {
			if (!changed(name)) {
				load(now);
				return true;
			}
			saved = now;
		}
		return false;
	}
}
