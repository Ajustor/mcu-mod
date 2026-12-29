package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.JarvisAlert;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * What a base has to say by itself: each thing once, and only to somebody. What goes wrong while nobody is there waits for them, if it is
 * still wrong by then. Kept in the server of the base: it tells nothing twice, and nothing is lost while its land is not loaded. No world
 * here, unit-tested.
 */
public final class AlertBook {

	/**
	 * What went wrong, without what was read then: it is told as it is when somebody hears it.
	 *
	 * @param source the machine it is about
	 * @param device where the sensor or the station stands that saw it; none for the server itself
	 * @param told   or else it waits for somebody
	 */
	record Entry(Identifier what, BlockPos source, Optional<BlockPos> device, boolean told) {

		static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(Identifier.CODEC.fieldOf("what").forGetter(Entry::what), BlockPos.CODEC.fieldOf("source").forGetter(Entry::source),
				BlockPos.CODEC.optionalFieldOf("device").forGetter(Entry::device), Codec.BOOL.optionalFieldOf("told", false).forGetter(Entry::told)).apply(i, Entry::new));

		Entry {
			source = source.immutable();
			device = device.map(BlockPos::immutable);
		}

		private Key key() {
			return new Key(what, source);
		}
	}

	private record Key(Identifier what, BlockPos source) {
	}

	/** What became of it. */
	enum Now {
		WRONG,
		/** Not so any more, but barely: it would be no news again. */
		BETTER,
		/** The next time is news. */
		OVER,
		/** Nobody knows: its land is not loaded, or there is no current. */
		UNSEEN
	}

	private final Map<Key, Entry> all = new LinkedHashMap<>();
	private final Runnable changed;

	/** @param changed called when there is something to save */
	public AlertBook(Runnable changed) {
		this.changed = changed;
	}

	/** It has just begun. Not for what was told and never got clearly better since. */
	void begins(JarvisAlert alert) {
		Entry entry = new Entry(alert.what(), alert.source(), Optional.ofNullable(alert.device()).map(Device::pos), false), before = all.get(entry.key());
		if (before != null && (before.told || before.equals(entry))) return;
		all.put(entry.key(), entry);
		changed.run();
	}

	boolean isEmpty() {
		return all.isEmpty();
	}

	/** What is to be said now, if somebody is there to hear it. */
	List<Entry> toSay(boolean somebody, Function<Entry, Now> look) {
		List<Entry> said = new ArrayList<>();
		boolean gone = false;
		for (Iterator<Map.Entry<Key, Entry>> each = all.entrySet().iterator(); each.hasNext();) {
			Map.Entry<Key, Entry> next = each.next();
			Entry one = next.getValue();
			Now now = look.apply(one);
			if (now == Now.OVER || now == Now.BETTER && !one.told) {
				each.remove();
				gone = true;
			} else if (now == Now.WRONG && somebody && !one.told) {
				said.add(one);
				next.setValue(new Entry(one.what, one.source, one.device, true));
			}
		}
		if (gone || !said.isEmpty()) changed.run();
		return said;
	}

	public void write(ValueOutput out) {
		out.store("alerts", Entry.CODEC.listOf(), save());
	}

	public void read(ValueInput in) {
		load(in.read("alerts", Entry.CODEC.listOf()).orElse(List.of()));
	}

	List<Entry> save() {
		return List.copyOf(all.values());
	}

	void load(List<Entry> saved) {
		all.clear();
		saved.forEach(one -> all.put(one.key(), one));
	}
}
