package com.mcumod.core.portal;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;

/** Every {@link Realm}, in the order they are shown. Registered on both sides while the mod loads. */
public final class Realms {

	private static final Map<Identifier, Realm> ALL = new LinkedHashMap<>();

	private Realms() {
	}

	public static Realm register(Realm realm) {
		if (ALL.putIfAbsent(realm.id(), realm) != null) throw new IllegalStateException("Realm registered twice: " + realm.id());
		return realm;
	}

	public static Optional<Realm> get(Identifier id) {
		return Optional.ofNullable(ALL.get(id));
	}

	public static Collection<Realm> all() {
		return Collections.unmodifiableCollection(ALL.values());
	}
}
