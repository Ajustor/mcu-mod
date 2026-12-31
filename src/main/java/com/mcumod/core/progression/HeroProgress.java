package com.mcumod.core.progression;

import com.mcumod.core.abilities.ActionSlot;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A player's progression: experience per path, ranks bought in the skill trees, which ability sits on which key, and what was
 * learnt in the world.
 * Immutable. Unknown ids (written by a newer phase) are kept untouched.
 *
 * @param xp      total experience by path id
 * @param ranks   bought ranks by skill id
 * @param loadout ability id per {@link ActionSlot} ordinal, "" = follow the worn equipment
 * @param known   ids of what was learnt, which some skills depend on (see {@link SkillNode#taught}). Never forgotten.
 * @param serum   which one runs in a super-soldier. The skills of the other are not there for them: never shown, bought nor counted.
 */
public record HeroProgress(Map<String, Integer> xp, Map<String, Integer> ranks, List<String> loadout, Set<String> known, Serum serum) {

	/** Of a path that says nothing else: see {@link #maxLevel}. */
	public static final int MAX_LEVEL = 30;
	public static final HeroProgress NEW = new HeroProgress(Map.of(), Map.of(), List.of());

	public HeroProgress {
		xp = Collections.unmodifiableMap(new LinkedHashMap<>(xp));
		ranks = Collections.unmodifiableMap(new LinkedHashMap<>(ranks));
		List<String> slots = new ArrayList<>(loadout);
		while (slots.size() < ActionSlot.values().length) slots.add("");
		loadout = Collections.unmodifiableList(slots);
		known = Collections.unmodifiableSet(new LinkedHashSet<>(known));
	}

	public HeroProgress(Map<String, Integer> xp, Map<String, Integer> ranks, List<String> loadout) {
		this(xp, ranks, loadout, Set.of());
	}

	public HeroProgress(Map<String, Integer> xp, Map<String, Integer> ranks, List<String> loadout, Set<String> known) {
		this(xp, ranks, loadout, known, Serum.ERSKINE);
	}

	/** The skills of that path that exist for this player. */
	public List<SkillNode> tree(String path) {
		return SkillTree.ofPath(path).stream().filter(node -> node.isFor(serum)).toList();
	}

	/** Total experience needed to reach {@code level}: 0, 40, 120, 240, 400... */
	public static int xpForLevel(int level) {
		return 20 * level * (level - 1);
	}

	/** The last level of that path. */
	public static int maxLevel(String path) {
		HeroPath known = HeroPath.byId(path);
		return known == null ? MAX_LEVEL : known.maxLevel();
	}

	public int xp(String path) {
		return xp.getOrDefault(path, 0);
	}

	public int level(String path) {
		int total = xp(path), last = maxLevel(path);
		int level = 1;
		while (level < last && total >= xpForLevel(level + 1)) level++;
		return level;
	}

	/** 0..1 towards the next level (1 at max level). */
	public float levelProgress(String path) {
		int level = level(path);
		if (level >= maxLevel(path)) return 1f;
		int from = xpForLevel(level);
		return (xp(path) - from) / (float) (xpForLevel(level + 1) - from);
	}

	private static final String WON = "points/";

	/** One point per level and those won otherwise, minus what was spent in this path's tree. */
	public int points(String path) {
		int spent = 0;
		for (SkillNode node : tree(path)) spent += node.cost() * ranks.getOrDefault(node.id(), 0);
		return level(path) + won(path) - spent;
	}

	/** Points of that path that came from something else than a level: each is remembered under what it was won for, once. */
	public int won(String path) {
		String start = WON + path + "/";
		int sum = 0;
		for (String one : known) if (one.startsWith(start)) sum += Integer.parseInt(one.substring(start.length(), one.indexOf('/', start.length())));
		return sum;
	}

	static String won(String path, int points, String what) {
		return WON + path + "/" + points + "/" + what;
	}

	public int rank(String skillId) {
		SkillNode node = SkillTree.get(skillId);
		if (node == null || !node.isFor(serum)) return 0;
		if (node.isInnate()) return node.maxRank();
		if (node.isTaught()) return knows(node.knowledge()) ? Math.clamp(level(node.path()) - node.requiredLevel() + 1, 0, node.maxRank()) : 0;
		return Math.min(ranks.getOrDefault(skillId, 0), node.maxRank());
	}

	/** Sum of the ranks of every passive of this kind in the path (0.3 = 30 %). */
	public float bonus(String path, SkillNode.Passive kind) {
		float sum = 0f;
		for (SkillNode node : tree(path)) {
			if (node.passive() == kind) sum += rank(node.id()) * node.perRank();
		}
		return sum;
	}

	/** Level needed for the next rank of {@code node}. */
	public int nextRankLevel(SkillNode node) {
		return node.requiredLevel() + rank(node.id());
	}

	/** The branch taken in this path, by the first skill bought on it. Null as long as one can still choose. */
	public String branch(String path) {
		for (SkillNode node : tree(path)) if (node.branch() != null && ranks.getOrDefault(node.id(), 0) > 0) return node.branch();
		return null;
	}

	/** On the branch this player did not take: out of reach until the points are given back. */
	public boolean isClosed(SkillNode node) {
		if (node.branch() == null) return false;
		String taken = branch(node.path());
		return taken != null && !taken.equals(node.branch());
	}

	/** Everything except owning the path, which the caller checks. */
	public boolean canBuy(SkillNode node) {
		if (!node.isFor(serum) || isClosed(node)) return false;
		if (node.isInnate() || node.isTaught() || rank(node.id()) >= node.maxRank()) return false;
		if (level(node.path()) < nextRankLevel(node) || points(node.path()) < node.cost()) return false;
		return node.requires().stream().allMatch(id -> rank(id) > 0);
	}

	public HeroProgress buy(SkillNode node) {
		if (!canBuy(node)) return this;
		Map<String, Integer> next = new LinkedHashMap<>(ranks);
		next.merge(node.id(), 1, Integer::sum);
		return new HeroProgress(xp, next, loadout, known, serum);
	}

	public boolean knows(String knowledge) {
		return known.contains(knowledge);
	}

	public HeroProgress learn(String knowledge) {
		if (knows(knowledge)) return this;
		Set<String> next = new LinkedHashSet<>(known);
		next.add(knowledge);
		return new HeroProgress(xp, ranks, loadout, next, serum);
	}

	/** Gives back every point of a path, but takes away nothing that was learnt; keys holding a now-locked ability are freed. */
	public HeroProgress respec(String path) {
		Map<String, Integer> next = new LinkedHashMap<>(ranks);
		List<String> slots = new ArrayList<>(loadout);
		for (SkillNode node : SkillTree.ofPath(path)) {
			next.remove(node.id());
			if (node.ability() != null && !node.isInnate() && !node.isTaught()) slots.replaceAll(s -> s.equals(node.ability().toString()) ? "" : s);
		}
		return new HeroProgress(xp, next, slots, known, serum);
	}

	/** Another serum in the same veins: level and experience stay, every point of that path is given back, and the keys lose what is no longer there. */
	public HeroProgress inject(Serum other) {
		if (other == serum) return this;
		HeroProgress back = respec(Serum.PATH);
		List<String> slots = new ArrayList<>(back.loadout);
		for (SkillNode node : SkillTree.ofPath(Serum.PATH)) if (node.ability() != null && !node.isFor(other)) slots.replaceAll(s -> s.equals(node.ability().toString()) ? "" : s);
		return new HeroProgress(xp, back.ranks, slots, known, other);
	}

	public HeroProgress addXp(String path, int amount) {
		Map<String, Integer> next = new LinkedHashMap<>(xp);
		next.put(path, Math.clamp((long) xp(path) + amount, 0, xpForLevel(maxLevel(path))));
		return new HeroProgress(next, ranks, loadout, known, serum);
	}

	public String assigned(ActionSlot slot) {
		return loadout.get(slot.ordinal());
	}

	/** An ability sits on one key only: assigning it elsewhere moves it. Empty id clears the key. */
	public HeroProgress assign(ActionSlot slot, String abilityId) {
		List<String> slots = new ArrayList<>(loadout);
		if (!abilityId.isEmpty()) slots.replaceAll(s -> s.equals(abilityId) ? "" : s);
		slots.set(slot.ordinal(), abilityId);
		return new HeroProgress(xp, ranks, slots, known, serum);
	}
}
