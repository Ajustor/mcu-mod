package com.mcumod.phases.story;

import com.mcumod.phases.side.Side;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Every mission of every act, in the order they are told. No game class in here: rules only. */
public final class Story {

	public static final Story NONE = new Story(Map.of());

	/** @param id {@code namespace:act/mission}, what saves remember @param side of its act */
	public record Entry(String id, String act, Mission mission, Side side) {

		/** What its texts start with. */
		public String key() {
			return "story." + id.replace(':', '.').replace('/', '.');
		}

		public String goalKey(int goal) {
			return key() + ".goal." + (goal + 1);
		}

		/** Where a goal takes place: its own place, or that of the goal before it. Empty if it could be anywhere. */
		public String place(int goal) {
			Goal one = placed(goal);
			return one == null ? "" : one.place().isEmpty() ? one.target() : one.place();
		}

		public String world(int goal) {
			Goal one = placed(goal);
			return one == null ? "" : one.world();
		}

		private Goal placed(int goal) {
			for (int i = goal; i >= 0; i--) {
				Goal one = mission.goals().get(i);
				if (!one.place().isEmpty() || one.kind() == Goal.Kind.REACH) return one;
			}
			return null;
		}
	}

	private final List<Entry> entries = new ArrayList<>();
	private final Set<String> deeds = new HashSet<>();

	/** @param acts by {@code namespace:name} */
	public Story(Map<String, Act> acts) {
		acts.entrySet().stream().sorted(Comparator.comparingInt((Map.Entry<String, Act> act) -> act.getValue().order()).thenComparing(Map.Entry::getKey)).forEach(act -> {
			for (Mission mission : act.getValue().missions()) {
				entries.add(new Entry(act.getKey() + "/" + mission.id(), act.getKey(), mission, act.getValue().side()));
				for (Goal goal : mission.goals()) deeds.add(goal.deed());
			}
		});
	}

	public List<Entry> entries() {
		return entries;
	}

	public Entry get(String id) {
		return entries.stream().filter(entry -> entry.id().equals(id)).findFirst().orElse(null);
	}

	/** Whether any mission asks for that: nothing else is remembered. */
	public boolean asksFor(String deed) {
		return deeds.contains(deed);
	}

	/** Missions one can work at now, the oldest first. Those told to another side wait until they come back to it. */
	public List<Entry> open(StoryProgress progress) {
		return entries.stream().filter(entry -> isTold(progress, entry) && !progress.isDone(entry.id()) && entry.mission().needs().stream()
				.allMatch(need -> progress.isDone(need.indexOf(':') < 0 ? entry.act() + "/" + need : need))).toList();
	}

	/** Whether that mission is for somebody of their side. */
	public boolean isTold(StoryProgress progress, Entry entry) {
		return Act.isFor(entry.side(), progress.side());
	}

	/** How far a goal is, never more than what is asked. */
	public int count(StoryProgress progress, Entry entry, int goal) {
		Goal one = entry.mission().goals().get(goal);
		if (progress.isDone(entry.id())) return one.count();
		return Math.min(one.count(), progress.deed(one.kind() == Goal.Kind.TALK || one.kind() == Goal.Kind.DELIVER ? said(entry, goal) : one.deed()));
	}

	public boolean isMet(StoryProgress progress, Entry entry, int goal) {
		return count(progress, entry, goal) >= entry.mission().goals().get(goal).count();
	}

	/** The first goal that is not met yet, or -1. */
	public int current(StoryProgress progress, Entry entry) {
		for (int i = 0; i < entry.mission().goals().size(); i++) if (!isMet(progress, entry, i)) return i;
		return -1;
	}

	private static String said(Entry entry, int goal) {
		return entry.id() + "#" + goal;
	}

	/** A word with somebody: counts for the first mission that had nothing else left to do before it. */
	public StoryProgress talk(StoryProgress progress, String who) {
		for (Entry entry : open(progress)) {
			int goal = current(progress, entry);
			if (goal < 0) continue;
			Goal one = entry.mission().goals().get(goal);
			if (one.kind() == Goal.Kind.TALK && one.target().equals(who)) return progress.atLeast(said(entry, goal), 1);
		}
		return progress;
	}

	/** Those for which somebody waits to be handed something, and nothing else before it. */
	public List<Entry> awaited(StoryProgress progress, String who) {
		return open(progress).stream().filter(entry -> {
			int goal = current(progress, entry);
			return goal >= 0 && entry.mission().goals().get(goal).kind() == Goal.Kind.DELIVER && entry.mission().giver().equals(who);
		}).toList();
	}

	/** What the first goal left of that mission asked for has been handed over. */
	public StoryProgress deliver(StoryProgress progress, Entry entry) {
		int goal = current(progress, entry);
		return goal < 0 || entry.mission().goals().get(goal).kind() != Goal.Kind.DELIVER ? progress : progress.atLeast(said(entry, goal), entry.mission().goals().get(goal).count());
	}

	/** Missions with nothing left to do, one after the other: what was done long ago may finish the next one at once. */
	public List<Entry> finished(StoryProgress progress) {
		List<Entry> all = new ArrayList<>();
		for (boolean more = true; more; ) {
			more = false;
			for (Entry entry : open(progress)) {
				if (current(progress, entry) >= 0) continue;
				all.add(entry);
				progress = progress.finish(entry.id());
				more = true;
			}
		}
		return all;
	}
}
