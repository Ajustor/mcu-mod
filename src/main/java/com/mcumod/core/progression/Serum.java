package com.mcumod.core.progression;

import com.mojang.serialization.Codec;
import java.util.Locale;

/**
 * What made a super-soldier. One path, one level, one body for both; the skills that are marked with one of them
 * ({@link SkillNode#of}) only exist for whoever has that one in their veins.
 */
public enum Serum {
	/** Doctor Erskine's own. What everybody had before there was another. */
	ERSKINE,
	/** The one HYDRA stole before it was ready: the same strength, a red skull, and the Tesseract for a shield. */
	FLAWED,
	/** The one it gave its best weapon: the same strength, an arm of metal, and a rage that builds up. */
	WINTER;

	/** The path they both open. */
	public static final String PATH = "soldier";

	/** One that a later version wrote is taken for the first. */
	public static final Codec<Serum> CODEC = Codec.STRING.xmap(Serum::byId, Serum::id);

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static Serum byId(String id) {
		for (Serum serum : values()) if (serum.id().equals(id)) return serum;
		return ERSKINE;
	}
}
