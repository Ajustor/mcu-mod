package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.assistant.Line;
import com.mcumod.assistant.Suits;
import com.mcumod.core.suit.LineSequence.Phase;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.line.ProductionLineBlock;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity.Held;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity.Outcome;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity.Reply;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** The production lines of a base, by its voice: whoever it listens to may have suits made, and it says when one is done, or what is missing. */
final class BaseLines {

	private BaseLines() {
	}

	private static List<ProductionLineBlockEntity> all(JarvisServerBlockEntity base) {
		return base.devices().stream().filter(device -> device.kind() == DeviceKind.LINE && device.here()).map(device -> ProductionLineBlock.of(base.getLevel(), device.pos())).filter(Objects::nonNull).toList();
	}

	private static Component name(ProductionLineBlockEntity line) {
		return Suits.name(line.suit());
	}

	/** @param suit empty when none was named */
	static List<Line.Said> make(ServerPlayer player, JarvisServerBlockEntity base, String suit) {
		List<ProductionLineBlockEntity> all = all(base);
		if (all.isEmpty()) return List.of(Line.LINE_NONE.with());
		if (suit.isEmpty()) return List.of(Line.LINE_WHICH.with());
		if (Suits.byId(suit) == null) return List.of(Line.SUIT_UNKNOWN.with(Suits.name(suit)));
		// One that is free first, then the nearest: what it answers is what is said when none can.
		Reply first = null;
		for (ProductionLineBlockEntity line : all.stream().sorted(Comparator.comparing((ProductionLineBlockEntity line) -> line.sequence().isRunning() || !line.isEmpty())
				.thenComparingDouble(line -> line.middle().distanceToSqr(player.position()))).toList()) {
			Reply reply = line.order(player, suit);
			if (first == null) first = reply;
			if (!reply.isDone()) continue;
			List<Line.Said> said = new ArrayList<>(List.of(Line.LINE_STARTS.with(name(line), line.seconds())));
			if (!StarkPower.lineRuns(false, line.power().getAmount())) said.add(Line.LINE_HELD.with(name(line)));
			return said;
		}
		return List.of(first.outcome() == Outcome.LACKS ? Line.LINE_LACKS.with(Suits.name(suit), first.words()) : Line.BASE_FAILED.with(Suits.name(suit), first.words()));
	}

	static List<Line.Said> making(JarvisServerBlockEntity base) {
		List<ProductionLineBlockEntity> all = all(base);
		if (all.isEmpty()) return List.of(Line.LINE_NONE.with());
		List<Line.Said> said = all.stream().filter(line -> line.sequence().isRunning() || !line.isEmpty()).limit(3).map(BaseLines::tells).toList();
		return said.isEmpty() ? List.of(Line.LINE_IDLE.with()) : said;
	}

	private static Line.Said tells(ProductionLineBlockEntity line) {
		if (line.sequence().phase() != Phase.MAKING) return line.hasAll() ? Line.LINE_DONE.with(name(line)) : Line.LINE_STOPPED.with(name(line));
		return line.held() == Held.PARTS ? Line.LINE_LACKS.with(name(line), line.lacking()) : line.held() == Held.CURRENT ? Line.LINE_HELD.with(name(line))
				: Line.LINE_GOES.with(name(line), Math.round(100 * line.sequence().progress()), line.seconds());
	}

	static List<Line.Said> stop(ServerPlayer player, JarvisServerBlockEntity base) {
		List<ProductionLineBlockEntity> all = all(base), running = all.stream().filter(line -> line.sequence().phase() == Phase.MAKING).toList();
		if (all.isEmpty()) return List.of(Line.LINE_NONE.with());
		if (running.isEmpty()) return List.of(Line.LINE_IDLE.with());
		return running.stream().limit(3).map(line -> {
			Reply reply = line.stop(player);
			return reply.isDone() ? Line.LINE_STOPPED.with(name(line)) : Line.BASE_FAILED.with(name(line), reply.words());
		}).toList();
	}

	// ------------------------------------------------------------------------------------------------ by itself

	/** Whether the suit it has made is still there. */
	static boolean isDone(JarvisServerBlockEntity base, BlockPos pos) {
		return ProductionLineBlock.of(base.getLevel(), pos) instanceof ProductionLineBlockEntity line && !line.sequence().isRunning() && line.hasAll();
	}

	static List<Line.Said> tells(JarvisServerBlockEntity base, Device device) {
		return ProductionLineBlock.of(base.getLevel(), device.pos()) instanceof ProductionLineBlockEntity line ? List.of(tells(line)) : List.of();
	}
}
