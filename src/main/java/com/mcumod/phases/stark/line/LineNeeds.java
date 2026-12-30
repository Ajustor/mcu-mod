package com.mcumod.phases.stark.line;

import com.mcumod.core.suit.LineMatch;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.stark.line.LineRecipes.Way;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * What some pieces of a suit take, next to what the chests have for them.
 *
 * @param rows   the most of it first
 * @param closed at least one of the pieces cannot be made: its recipe is not known, or not loaded any more
 */
public record LineNeeds(List<Row> rows, boolean closed) {

	/** @param has of those that may be used, for this and not for another row */
	public record Row(ItemStack example, int needs, int has) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Row> CODEC = StreamCodec.composite(ItemStack.OPTIONAL_STREAM_CODEC, Row::example, ByteBufCodecs.VAR_INT, Row::needs, ByteBufCodecs.VAR_INT, Row::has, Row::new);

		public int lacks() {
			return Math.max(0, needs - has);
		}
	}

	/** @param open the recipes that may be used: a piece that has none of them is still counted, for one to see what it takes */
	static LineNeeds of(ServerLevel level, LineStock stock, SuitDefinition suit, Collection<SuitPiece> pieces, Predicate<Way> open) {
		List<Ingredient> all = new ArrayList<>();
		boolean closed = false;
		for (SuitPiece piece : pieces) {
			List<Way> ways = LineRecipes.ways(level, suit, piece);
			Way way = best(stock, ways.stream().filter(open).toList());
			closed |= way == null;
			if (way == null) way = best(stock, ways);
			if (way != null) all.addAll(way.ingredients());
		}
		int[] given = stock.assign(all);
		Map<Ingredient, int[]> counts = new LinkedHashMap<>(); // needed, then found
		for (int i = 0; i < given.length; i++) {
			int[] count = counts.computeIfAbsent(all.get(i), key -> new int[2]);
			count[0]++;
			if (given[i] != LineMatch.NONE) count[1]++;
		}
		List<Row> rows = new ArrayList<>();
		counts.forEach((what, count) -> rows.add(new Row(stock.example(what), count[0], count[1] < count[0] ? count[1] : (int) Math.min(999, Math.max(count[0], stock.count(what))))));
		rows.sort((a, b) -> b.needs - a.needs);
		return new LineNeeds(rows, closed);
	}

	/** The one there is most for in the chests; null without any. */
	static Way best(LineStock stock, List<Way> ways) {
		Way best = null;
		long least = Long.MAX_VALUE;
		for (Way way : ways) {
			long lacks = java.util.Arrays.stream(stock.assign(way.ingredients())).filter(one -> one == LineMatch.NONE).count();
			if (lacks >= least) continue;
			least = lacks;
			best = way;
		}
		return best;
	}

	boolean isLacking() {
		return rows.stream().anyMatch(row -> row.lacks() > 0);
	}

	/** "3 × Diamond, 1 × Piston". */
	Component lacking() {
		net.minecraft.network.chat.MutableComponent all = Component.empty();
		boolean first = true;
		for (Row row : rows) {
			if (row.lacks() == 0) continue;
			if (!first) all.append(", ");
			all.append(row.lacks() + " × ").append(row.example.getItemName());
			first = false;
		}
		return all;
	}
}
