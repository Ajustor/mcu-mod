package com.mcumod.core;

import com.mcumod.McuMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** The sounds of the heroes, made by {@code tools/gen_sounds.py}, which also writes {@code sounds.json}. */
public final class McuSounds {

	private static final List<SoundEvent> ALL = new ArrayList<>();

	public static final SoundEvent REPULSOR = add("repulsor");
	public static final SoundEvent UNIBEAM = add("unibeam");
	public static final SoundEvent HELMET = add("helmet");
	/** Goes round without a seam. */
	public static final SoundEvent THRUSTERS = add("thrusters");
	public static final SoundEvent SHIELD_THROW = add("shield_throw");
	public static final SoundEvent SHIELD_BOUNCE = add("shield_bounce");
	public static final SoundEvent PERFECT_PARRY = add("perfect_parry");
	public static final SoundEvent HAMMER_THROW = add("hammer_throw");
	public static final SoundEvent HAMMER_CATCH = add("hammer_catch");
	/** Mjolnir turning by its strap, one whistle a turn at its normal pitch. A loop. */
	public static final SoundEvent HAMMER_SPIN = add("hammer_spin");
	/** On top of the throw, when it was spun first. */
	public static final SoundEvent HAMMER_HURL = add("hammer_hurl");
	public static final SoundEvent LIGHTNING = add("lightning");
	public static final SoundEvent PORTAL = add("portal");
	public static final SoundEvent MANDALA = add("mandala");
	public static final SoundEvent WEB_SHOT = add("web_shot");
	public static final SoundEvent SPIDER_SENSE = add("spider_sense");
	public static final SoundEvent HULK_ROAR = add("hulk_roar");
	/** What one hears near the monolith: words that nobody says, and a heart in the stone. */
	public static final SoundEvent AETHER_WHISPER = add("aether_whisper");
	public static final SoundEvent AETHER_PULSE = add("aether_pulse");
	/** The alarm of a base of HYDRA, one turn of the crank: up, and down again. */
	public static final SoundEvent SIREN = add("siren");

	/** Over the ash of the dark world. A loop, asked for by its biome. */
	public static final SoundEvent SVARTALF_WIND = add("svartalf_wind");
	public static final SoundEvent DARK_SHIP = add("dark_ship"), DARK_MATTER = add("dark_matter");

	/** A ship that comes down behind the temple of Morag, until it stands there. */
	public static final SoundEvent KORATH_SHIP = add("korath_ship");
	/** The rifles of Korath and of his men, theirs higher; and his, while it lights up. */
	public static final SoundEvent KORATH_SHOT = add("korath_shot");
	public static final SoundEvent KORATH_CHARGE = add("korath_charge");

	/** An old song on a tape, {@code Mixtape.LASTS} ticks long and made to go round. */
	public static final SoundEvent MIXTAPE = add("mixtape");

	private McuSounds() {
	}

	public static List<SoundEvent> all() {
		return List.copyOf(ALL);
	}

	/** Loads the class: the registries close once the mods are ready. */
	public static void register() {
	}

	private static SoundEvent add(String name) {
		Identifier id = McuMod.id(name);
		SoundEvent sound = Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
		ALL.add(sound);
		return sound;
	}
}
