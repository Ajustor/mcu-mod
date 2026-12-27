package com.mcumod.core.progression;

import java.util.ArrayList;
import java.util.List;

/**
 * The plan a skill tree is drawn on, and the frame one looks at it through: pure geometry, in pixels of the interface.
 * What fits in the frame is centred in it and does not move; the rest slides, never further than its last skill.
 */
public final class SkillMap {

	/** Side of a skill. */
	public static final int NODE = 24;
	/** From a row to the next: room for the ranks under a skill, the links, and the line that calls a skill out. */
	public static final int STEP_Y = 42;
	/** Left free around the tree. */
	static final int MARGIN = 9;
	/** Enough of it for a tree to be left where it is, whole. */
	private static final int TIGHT = 4;
	/** Of the ranks, under a skill. */
	private static final int RANKS = 5;
	/** Of a mark on the edge of the frame: along it, and from it. */
	private static final int ACROSS = 13, DEEP = 9;

	/** Against the edge of the frame, towards a skill out of it: its corner in the frame, its size, and the way it points. */
	public record Arrow(SkillNode node, int x, int y, int width, int height, int dx, int dy) {

		public boolean contains(double frameX, double frameY) {
			return frameX >= x && frameX < x + width && frameY >= y && frameY < y + height;
		}

		private boolean meets(int left, int top, int right, int bottom) {
			return x < right && x + width > left && y < bottom && y + height > top;
		}
	}

	private final List<SkillNode> nodes;
	public final int stepX, width, height;
	private final int minX, minY, maxX, maxY;
	/** Point of the plan in the middle of the frame. */
	private double x, y;

	public SkillMap(List<SkillNode> nodes, int stepX, int width, int height) {
		this.nodes = List.copyOf(nodes);
		this.stepX = stepX;
		this.width = width;
		this.height = height;
		minX = nodes.stream().mapToInt(SkillNode::column).min().orElse(0) * stepX - MARGIN;
		maxX = nodes.stream().mapToInt(SkillNode::column).max().orElse(0) * stepX + NODE + MARGIN;
		minY = nodes.stream().mapToInt(SkillNode::row).min().orElse(0) * STEP_Y - MARGIN;
		maxY = nodes.stream().mapToInt(node -> node.row() * STEP_Y + (node.maxRank() > 1 ? RANKS : 0)).max().orElse(0) + NODE + MARGIN;
		if (!nodes.isEmpty()) look(nodes.getFirst());
	}

	// ------------------------------------------------------------------------------------------------ moving

	public boolean slidesX() {
		return maxX - minX - 2 * (MARGIN - TIGHT) > width;
	}

	public boolean slidesY() {
		return maxY - minY - 2 * (MARGIN - TIGHT) > height;
	}

	private void put(double newX, double newY) {
		x = slidesX() ? Math.clamp(newX, minX + width / 2.0, Math.max(minX + width / 2.0, maxX - width / 2.0)) : (minX + maxX) / 2.0;
		y = slidesY() ? Math.clamp(newY, minY + height / 2.0, Math.max(minY + height / 2.0, maxY - height / 2.0)) : (minY + maxY) / 2.0;
	}

	/** The plan follows the hand: to the right, one sees what is on the left. */
	public void drag(double dx, double dy) {
		put(x - dx, y - dy);
	}

	/** This skill in the middle, or as near to it as the tree allows. */
	public void look(SkillNode node) {
		put(node.column() * stepX + NODE / 2.0, node.row() * STEP_Y + NODE / 2.0);
	}

	/** Moves just enough to have all of this skill in the frame. */
	public void reveal(SkillNode node) {
		double left = node.column() * stepX - MARGIN, top = node.row() * STEP_Y - MARGIN;
		double right = left + NODE + 2 * MARGIN, bottom = top + NODE + RANKS + 2 * MARGIN;
		put(Math.clamp(x, right - width / 2.0, Math.max(right - width / 2.0, left + width / 2.0)),
				Math.clamp(y, bottom - height / 2.0, Math.max(bottom - height / 2.0, top + height / 2.0)));
	}

	/** Where one is looking, in columns and rows: good for a frame of another size. */
	public double[] place() {
		return new double[]{x / stepX, y / STEP_Y};
	}

	public void place(double[] place) {
		put(place[0] * stepX, place[1] * STEP_Y);
	}

	// ------------------------------------------------------------------------------------------------ in the frame

	/** Of the plan, seen from the corner of the frame. */
	public int x(double plan) {
		return (int) (Math.round(plan) - Math.round(x - width / 2.0));
	}

	public int y(double plan) {
		return (int) (Math.round(plan) - Math.round(y - height / 2.0));
	}

	public int x(SkillNode node) {
		return x(node.column() * stepX);
	}

	public int y(SkillNode node) {
		return y(node.row() * STEP_Y);
	}

	public boolean contains(double frameX, double frameY) {
		return frameX >= 0 && frameX < width && frameY >= 0 && frameY < height;
	}

	/** The skill at that point of the frame, or null: nothing is there outside of it. */
	public SkillNode at(double frameX, double frameY) {
		if (!contains(frameX, frameY)) return null;
		for (SkillNode node : nodes) {
			if (frameX >= x(node) && frameX < x(node) + NODE && frameY >= y(node) && frameY < y(node) + NODE) return node;
		}
		return null;
	}

	/** Some of it is in the frame. */
	public boolean shows(SkillNode node) {
		return x(node) + NODE > 0 && x(node) < width && y(node) + NODE > 0 && y(node) < height;
	}

	/**
	 * At the edge, towards those of these skills that are out of the frame. One is enough for those in the same direction. They
	 * step aside, along the edge, from the skills one sees there.
	 */
	public List<Arrow> arrows(List<SkillNode> wanted) {
		List<Arrow> arrows = new ArrayList<>();
		wanted.stream().filter(node -> !contains(x(node) + NODE / 2.0, y(node) + NODE / 2.0))
				.sorted(java.util.Comparator.comparingDouble(node -> Math.hypot(x(node) + NODE / 2.0 - width / 2.0, y(node) + NODE / 2.0 - height / 2.0)))
				.forEach(node -> {
					int cx = x(node) + NODE / 2, cy = y(node) + NODE / 2;
					int beyondX = cx < 0 ? cx : Math.max(0, cx - width + 1), beyondY = cy < 0 ? cy : Math.max(0, cy - height + 1);
					boolean side = Math.abs(beyondX) >= Math.abs(beyondY);
					Arrow best = null;
					int least = Integer.MAX_VALUE;
					for (int i = 0; i <= STEP_Y && least > 0; i++) {
						int aside = i % 2 == 0 ? i / 2 : -(i + 1) / 2; // the nearest first
						Arrow arrow = side ? new Arrow(node, beyondX < 0 ? 0 : width - DEEP, Math.clamp(cy - ACROSS / 2 + aside, 0, height - ACROSS), DEEP, ACROSS, Integer.signum(beyondX), 0)
								: new Arrow(node, Math.clamp(cx - ACROSS / 2 + aside, 0, width - ACROSS), beyondY < 0 ? 0 : height - DEEP, ACROSS, DEEP, 0, Integer.signum(beyondY));
						int covered = covered(arrow);
						if (covered >= least) continue;
						best = arrow;
						least = covered;
					}
					Arrow found = best;
					if (arrows.stream().noneMatch(a -> a.meets(found.x - ACROSS / 2, found.y - ACROSS / 2, found.x + found.width + ACROSS / 2, found.y + found.height + ACROSS / 2))) arrows.add(found);
				});
		return arrows;
	}

	/** How much of the skills a mark hides. */
	private int covered(Arrow arrow) {
		int sum = 0;
		for (SkillNode node : nodes) {
			int w = Math.min(arrow.x + arrow.width, x(node) + NODE) - Math.max(arrow.x, x(node)), h = Math.min(arrow.y + arrow.height, y(node) + NODE) - Math.max(arrow.y, y(node));
			if (w > 0 && h > 0) sum += w * h;
		}
		return sum;
	}

	// ------------------------------------------------------------------------------------------------ links

	/**
	 * The line from a skill to one that needs it, as the points it goes through, on the plan: straight when it can be, with
	 * one bend otherwise, and around by the gaps between the skills when one of them stands in the way.
	 */
	public List<int[]> link(SkillNode parent, SkillNode child) {
		int px = parent.column() * stepX, py = parent.row() * STEP_Y, cx = child.column() * stepX, cy = child.row() * STEP_Y;
		int half = NODE / 2, gap = (stepX - NODE) / 2;
		int below = NODE + (parent.maxRank() > 1 ? RANKS + 1 : 0), under = NODE + (child.maxRank() > 1 ? RANKS + 1 : 0);
		List<List<int[]>> ways = new ArrayList<>();
		if (px == cx) {
			int from = cy > py ? py + below : py, to = cy > py ? cy : cy + under;
			ways.add(way(px + half, from, px + half, to));
			int side = px + NODE + gap;
			ways.add(way(px + NODE, py + half, side, py + half, side, cy + half, cx + NODE, cy + half));
			return clear(ways, parent, child);
		}
		boolean right = cx > px;
		int out = right ? px + NODE : px, in = right ? cx : cx + NODE; // from the side that looks at the other
		int near = right ? out + gap : out - gap - 1, far = right ? in - gap - 1 : in + gap;
		if (py == cy) ways.add(way(out, py + half, in, cy + half));
		else {
			ways.add(way(out, py + half, near, py + half, near, cy + half, in, cy + half));
			ways.add(way(out, py + half, far, py + half, far, cy + half, in, cy + half));
		}
		int between = (cy >= py ? cy : cy + STEP_Y) - (STEP_Y - NODE - RANKS) / 2 - 3; // clear of the line that calls a skill out
		ways.add(way(out, py + half, near, py + half, near, between, far, between, far, cy + half, in, cy + half));
		return clear(ways, parent, child);
	}

	private static List<int[]> way(int... points) {
		List<int[]> way = new ArrayList<>();
		for (int i = 0; i < points.length; i += 2) way.add(new int[]{points[i], points[i + 1]});
		return way;
	}

	private List<int[]> clear(List<List<int[]>> ways, SkillNode parent, SkillNode child) {
		return ways.stream().filter(way -> nodes.stream().noneMatch(node -> node != parent && node != child && crosses(way, node))).findFirst()
				.orElse(ways.getLast());
	}

	/** Whether a line goes through a skill or its ranks. */
	public boolean crosses(List<int[]> way, SkillNode node) {
		int left = node.column() * stepX, top = node.row() * STEP_Y;
		for (int i = 1; i < way.size(); i++) {
			int[] a = way.get(i - 1), b = way.get(i);
			if (Math.max(a[0], b[0]) > left && Math.min(a[0], b[0]) < left + NODE - 1
					&& Math.max(a[1], b[1]) >= top && Math.min(a[1], b[1]) < top + NODE + (node.maxRank() > 1 ? RANKS : 0)) return true;
		}
		return false;
	}
}
