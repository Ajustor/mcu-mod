package com.mcumod.phases.stark.jarvis;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;

/** The kinds of {@link RelayOutput} there are, for whoever adds one. Nothing here knows which. */
public final class RelayOutputs {

	private static final Map<Identifier, Supplier<RelayOutput>> KINDS = new LinkedHashMap<>();

	private RelayOutputs() {
	}

	/** While the mod starts, before there is any relay. The id is what it is saved under. */
	public static void register(Identifier id, Supplier<RelayOutput> one) {
		if (KINDS.putIfAbsent(id, one) != null) throw new IllegalStateException("Two relay outputs called " + id);
	}

	/** For a new relay. */
	static Map<Identifier, RelayOutput> make() {
		Map<Identifier, RelayOutput> all = new LinkedHashMap<>();
		KINDS.forEach((id, one) -> all.put(id, one.get()));
		return all;
	}
}
