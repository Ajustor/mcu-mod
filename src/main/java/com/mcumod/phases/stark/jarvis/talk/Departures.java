package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.phases.stark.jarvis.Answer;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The routine of a base that each of its pod stations starts as its pod leaves, and the one as it is back: a roof opens, and shuts again. They
 * follow the routines when these are renamed or deleted. No world here, unit-tested.
 */
public final class Departures {

	/** By name, empty for none. @param any whether the base has a routine to choose */
	public record Chosen(String leaves, String returns, boolean any) {
		public static final StreamCodec<ByteBuf, Chosen> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Chosen::leaves, ByteBufCodecs.STRING_UTF8, Chosen::returns, ByteBufCodecs.BOOL, Chosen::any, Chosen::new);
	}

	private record Ramp(BlockPos pos, String leaves, String returns) {
		static final Codec<Ramp> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("pos").forGetter(Ramp::pos), Codec.STRING.optionalFieldOf("leaves", "").forGetter(Ramp::leaves),
				Codec.STRING.optionalFieldOf("returns", "").forGetter(Ramp::returns)).apply(i, Ramp::new));

		String name(boolean leaving) {
			return leaving ? leaves : returns;
		}

		Ramp with(boolean leaving, String name) {
			return leaving ? new Ramp(pos, name, returns) : new Ramp(pos, leaves, name);
		}

		boolean isEmpty() {
			return leaves.isEmpty() && returns.isEmpty();
		}
	}

	private final Map<BlockPos, Ramp> ramps = new LinkedHashMap<>();
	private final Routines routines;
	private final Runnable changed;

	/** @param changed called when there is something to save */
	public Departures(Routines routines, Runnable changed) {
		this.routines = routines;
		this.changed = changed;
		routines.follow(this::renamed);
	}

	private Ramp at(BlockPos pos) {
		return ramps.getOrDefault(pos, new Ramp(pos.immutable(), "", ""));
	}

	private void set(Ramp ramp) {
		if (ramp.isEmpty()) ramps.remove(ramp.pos);
		else ramps.put(ramp.pos, ramp);
	}

	/** What that station starts; null for nothing. */
	public Routine of(BlockPos ramp, boolean leaving) {
		return routines.named(at(ramp).name(leaving));
	}

	public Chosen chosen(BlockPos ramp) {
		return new Chosen(name(of(ramp, true)), name(of(ramp, false)), !routines.all().isEmpty());
	}

	private static String name(Routine routine) {
		return routine == null ? "" : routine.name();
	}

	/** The next routine of the base, or the one before; none comes between the last and the first. */
	public Answer step(BlockPos ramp, boolean leaving, boolean next) {
		List<String> all = new ArrayList<>(List.of(""));
		all.addAll(routines.names());
		if (all.size() == 1) return Answer.ALREADY;
		int now = all.indexOf(name(of(ramp, leaving)));
		set(at(ramp).with(leaving, all.get(Math.floorMod(now + (next ? 1 : -1), all.size()))));
		changed.run();
		return Answer.DONE;
	}

	/** @param now null for one that is no more */
	private void renamed(String was, String now) {
		for (Ramp ramp : List.copyOf(ramps.values())) for (boolean leaving : new boolean[]{true, false}) {
			if (Routines.isSame(ramp.name(leaving), was)) set(at(ramp.pos).with(leaving, now == null ? "" : now));
		}
	}

	/** Of the stations that are still on the network. */
	public void keep(Predicate<BlockPos> there) {
		ramps.keySet().removeIf(there.negate());
	}

	public void write(ValueOutput out) {
		out.store("departures", Ramp.CODEC.listOf(), List.copyOf(ramps.values()));
	}

	/** After the routines. */
	public void read(ValueInput in) {
		ramps.clear();
		in.read("departures", Ramp.CODEC.listOf()).orElse(List.of()).forEach(this::set);
	}
}
