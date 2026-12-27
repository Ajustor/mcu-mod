package com.mcumod.core.progression;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.progression.SkillNode.Passive;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SkillMapTest {

	private static final int STEP = 42, W = 190, H = 135;

	private static SkillNode at(int column, int row) {
		return SkillNode.passive("at_" + column + "_" + row, "map_test", column, row, 1, 3, Passive.SPECIAL, 1f);
	}

	private static SkillMap map(SkillNode... nodes) {
		return new SkillMap(List.of(nodes), STEP, W, H);
	}

	private static boolean whole(SkillMap map, SkillNode node) {
		return map.contains(map.x(node), map.y(node)) && map.contains(map.x(node) + SkillMap.NODE - 1, map.y(node) + SkillMap.NODE - 1);
	}

	@Test
	void aTreeThatFitsIsCentredAndStays() {
		SkillNode a = at(0, 0), b = at(3, 2);
		SkillMap map = map(a, b);
		int left = map.x(a), right = W - map.x(b) - SkillMap.NODE, above = map.y(a), below = H - map.y(b) - SkillMap.NODE;
		assertTrue(Math.abs(left - right) <= 1, left + " " + right);
		assertTrue(above > 0 && below >= above && below - above <= 6, above + " " + below);
		map.drag(50, -80);
		assertEquals(left, map.x(a));
		assertEquals(above, map.y(a));
	}

	@Test
	void aTreeThatJustFitsStaysToo() {
		SkillNode a = at(0, 0), b = at(3, 3);
		SkillMap map = new SkillMap(List.of(a, b), STEP, 272, 165); // the mystic arts in a window of 1920 by 1080
		int y = map.y(a);
		assertTrue(!map.slidesY() && y >= 4 && whole(map, b));
		map.drag(0, -20);
		assertEquals(y, map.y(a));
	}

	@Test
	void theTreeCannotBeLost() {
		SkillNode a = at(-3, -4), b = at(9, 5);
		SkillMap map = map(a, b);
		map.drag(1e6, 1e6);
		assertEquals(SkillMap.MARGIN, map.x(a));
		assertEquals(SkillMap.MARGIN, map.y(a));
		map.drag(-1e6, -1e6);
		assertEquals(W - SkillMap.MARGIN, map.x(b) + SkillMap.NODE);
		assertTrue(whole(map, b));
		int before = map.x(b);
		map.drag(5, 0);
		assertEquals(before + 5, map.x(b), "no slack to take up first");
	}

	@Test
	void eachWayByItself() {
		SkillNode a = at(0, 0), b = at(9, 0);
		SkillMap map = map(a, b);
		int y = map.y(a);
		assertTrue(map.slidesX() && !map.slidesY());
		map.drag(-30, -30);
		assertEquals(y, map.y(a));
		assertEquals(SkillMap.MARGIN - 30, map.x(a));
	}

	@Test
	void opensOnTheStartThenGoesNoFurtherThanNeeded() {
		SkillNode start = at(0, 0), far = at(9, 6), near = at(1, 1);
		SkillMap map = map(start, near, far);
		assertTrue(whole(map, start));
		double[] place = map.place();
		map.reveal(near);
		assertArrayEquals(place, map.place(), 1e-9);
		map.reveal(far);
		assertTrue(whole(map, far));
		assertFalse(map.shows(start));
	}

	@Test
	void anotherSizeKeepsThePlace() {
		SkillNode start = at(0, 0), middle = at(5, 5), far = at(10, 10);
		SkillMap map = map(start, middle, far);
		map.look(middle);
		SkillMap small = new SkillMap(List.of(start, middle, far), 33, 140, 135);
		small.place(map.place());
		assertEquals(140 / 2 - SkillMap.NODE / 2, small.x(middle), 5);
		assertTrue(whole(small, middle));
		SkillMap huge = new SkillMap(List.of(start, middle, far), STEP, 900, 900);
		huge.place(map.place());
		assertTrue(whole(huge, start) && whole(huge, far));
	}

	@Test
	void onlyWhatIsInTheFrameIsPointedAt() {
		SkillNode a = at(0, 0), b = at(9, 0);
		SkillMap map = map(a, b);
		assertSame(a, map.at(map.x(a) + 2, map.y(a) + 2));
		assertNull(map.at(map.x(b) + 2, map.y(b) + 2), "out of the frame");
		map.drag(-SkillMap.MARGIN - 10, 0);
		assertSame(a, map.at(0, map.y(a) + 2), "cut, but there");
		assertNull(map.at(-1, map.y(a) + 2));
	}

	@Test
	void arrowsLeadOutOnly() {
		SkillNode a = at(0, 0), right = at(9, 0), further = at(11, 0), below = at(0, 11);
		SkillMap map = map(a, right, further, below);
		List<SkillMap.Arrow> arrows = map.arrows(List.of(a, further, right, below));
		assertEquals(List.of(right, below), arrows.stream().map(SkillMap.Arrow::node).toList(), "the nearest, once a direction");
		assertEquals(1, arrows.getFirst().dx());
		assertEquals(1, arrows.getLast().dy());
		assertTrue(arrows.stream().allMatch(arrow -> map.contains(arrow.x(), arrow.y()) && map.contains(arrow.x() + arrow.width() - 1, arrow.y() + arrow.height() - 1)));
		map.look(right);
		assertTrue(whole(map, right));
	}

	@Test
	void arrowsStepAsideFromTheSkillsInSight() {
		SkillNode a = at(0, 0), edge = at(4, 0), right = at(9, 0);
		SkillMap map = map(a, edge, right);
		map.look(at(2, 0));
		map.drag(-6, 0); // the one in between is against the edge, on the way
		SkillMap.Arrow arrow = map.arrows(List.of(right)).getFirst();
		assertTrue(arrow.y() >= map.y(edge) + SkillMap.NODE || arrow.y() + arrow.height() <= map.y(edge), "beside it");
		assertSame(edge, map.at(map.x(edge) + 2, map.y(edge) + SkillMap.NODE / 2.0));
	}

	/** Every neighbour of a crowded square, in every direction: no line goes through a third skill. */
	@Test
	void linksGoAroundTheOthers() {
		List<SkillNode> crowd = new ArrayList<>();
		for (int column = -2; column <= 2; column++) for (int row = -2; row <= 2; row++) crowd.add(at(column, row));
		for (int step : new int[]{33, 42}) {
			SkillMap map = new SkillMap(crowd, step, W, H);
			for (SkillNode parent : crowd) for (SkillNode child : crowd) {
				if (parent == child) continue;
				List<int[]> way = map.link(parent, child);
				for (SkillNode other : crowd) assertFalse(other != parent && other != child && map.crosses(way, other), parent.id() + " to " + child.id() + " through " + other.id());
				for (int i = 1; i < way.size(); i++) {
					assertTrue(way.get(i)[0] == way.get(i - 1)[0] || way.get(i)[1] == way.get(i - 1)[1], "no slanted line");
				}
				assertTrue(touches(way.getFirst(), parent, step) && touches(way.getLast(), child, step), parent.id() + " to " + child.id());
			}
		}
	}

	private static boolean touches(int[] point, SkillNode node, int step) {
		int x = point[0] - node.column() * step, y = point[1] - node.row() * SkillMap.STEP_Y;
		return x >= 0 && x <= SkillMap.NODE && y >= 0 && y <= SkillMap.NODE + 6;
	}

	@Test
	void neighboursAreJoinedStraight() {
		SkillNode a = at(0, 0), right = at(1, 0), below = at(0, 1), left = at(-1, 0);
		SkillMap map = map(a, right, below, left);
		for (SkillNode child : List.of(right, below, left)) assertEquals(2, map.link(a, child).size(), child.id());
	}
}
