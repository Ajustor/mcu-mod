package com.mcumod.core.attachment;

import com.mcumod.McuMod;
import com.mcumod.core.dimension.OwnBlocks;
import com.mcumod.core.portal.Destinations;
import com.mcumod.core.portal.PortalMark;
import com.mcumod.core.progression.ReactorCells;
import com.mcumod.phases.phase2.gear.SuitReport;
import com.mcumod.phases.stark.ward.Ward;
import com.mojang.serialization.Codec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.Vec3;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.progression.HeroProgress;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

/**
 * Per-entity persistent state, stored by Fabric's Data Attachment API inside the entity NBT
 * (saved with the player file — no custom save files, no migration needed when phases add fields).
 *
 * <p>All values are immutable records: call {@code setAttached} with a new value to persist and sync.
 */
public final class McuAttachments {

	private McuAttachments() {
	}

	/** Gauges. Synced to everyone: other players see the reactor pulse driven by ARC_ENERGY. */
	public static final AttachmentType<ResourcePool> RESOURCES = AttachmentRegistry.create(McuMod.id("resources"),
			b -> b
					.persistent(McuCodecs.RESOURCE_POOL)
					.initializer(ResourcePool::createDefault)
					.copyOnDeath()
					.syncWith(McuCodecs.RESOURCE_POOL_STREAM, AttachmentSyncPredicate.all()));

	/** Cooldowns, absolute game time. Only the owner needs them (HUD). */
	public static final AttachmentType<CooldownTracker> COOLDOWNS = AttachmentRegistry.create(McuMod.id("cooldowns"),
			b -> b
					.persistent(McuCodecs.COOLDOWNS)
					.initializer(() -> CooldownTracker.EMPTY)
					.syncWith(McuCodecs.COOLDOWNS_STREAM, AttachmentSyncPredicate.targetOnly()));

	/** Chosen paths (Iron Man...). Synced to everyone (arc reactor layer). Survives death. */
	public static final AttachmentType<HeroProfile> HERO_PROFILE = AttachmentRegistry.create(McuMod.id("hero_profile"),
			b -> b
					.persistent(HeroProfile.CODEC)
					.initializer(() -> HeroProfile.NONE)
					.copyOnDeath()
					.syncWith(HeroProfile.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** Which {@code ArcReactor} is in the chest of an Iron Man. Synced to everyone. Survives death. */
	public static final AttachmentType<Integer> ARC_REACTOR = AttachmentRegistry.create(McuMod.id("arc_reactor"),
			b -> b.persistent(Codec.INT).copyOnDeath().syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/** There was a reactor in their chest once. For everybody, who must see the same powers in a suit that has its own. Survives death. */
	public static final AttachmentType<Boolean> HAD_REACTOR = AttachmentRegistry.create(McuMod.id("had_reactor"),
			b -> b.persistent(Codec.BOOL).copyOnDeath().syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * They gave the power of Thor up: a hammer still in their inventory does not bring it back, only one they use or lift off the ground. Survives
	 * death, and leaves with the power that comes back.
	 */
	public static final AttachmentType<Boolean> HAMMER_LAID_DOWN = AttachmentRegistry.create(McuMod.id("hammer_laid_down"),
			b -> b.persistent(Codec.BOOL).copyOnDeath());

	/** Levels, learned skills, key loadout and what was learnt in the world. Only the owner needs them. Survives death. */
	public static final AttachmentType<HeroProgress> HERO_PROGRESS = AttachmentRegistry.create(McuMod.id("hero_progress"),
			b -> b
					.persistent(McuCodecs.HERO_PROGRESS)
					.initializer(() -> HeroProgress.NEW)
					.copyOnDeath()
					.syncWith(McuCodecs.HERO_PROGRESS_STREAM, AttachmentSyncPredicate.targetOnly()));

	/** Until when the player counts as fighting. For their own skill screen; never saved. */
	public static final AttachmentType<Long> FIGHTING = AttachmentRegistry.create(McuMod.id("fighting"),
			b -> b.initializer(() -> 0L).syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly()));

	/** Bosses and events won, and when they last counted (see HeroExperience.won). Saved, server-only. */
	public static final AttachmentType<java.util.Map<String, Long>> WINS = AttachmentRegistry.create(McuMod.id("wins"),
			b -> b.persistent(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING, com.mojang.serialization.Codec.LONG)).copyOnDeath());

	/** Held ability in progress, for every client to draw. Never saved. */
	public static final AttachmentType<ChannelState> CHANNEL = AttachmentRegistry.create(McuMod.id("channel"),
			b -> b
					.initializer(() -> ChannelState.NONE)
					.syncWith(ChannelState.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** Entities the weapons of a suit are locked on, in the order they were. Synced to everyone, who must see where they fire. Never saved. */
	public static final AttachmentType<java.util.List<Integer>> LOCKED_ON = AttachmentRegistry.create(McuMod.id("locked_on"),
			b -> b.initializer(java.util.List::of).syncWith(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), AttachmentSyncPredicate.all()));

	/** Which armour slots were sealed by a suit-up platform. Server-only. */
	public static final AttachmentType<SuitLock> SUIT_LOCK = AttachmentRegistry.create(McuMod.id("suit_lock"),
			b -> b
					.persistent(SuitLock.CODEC)
					.initializer(() -> SuitLock.NONE));

	/** Monsters dragged into the Mirror Dimension: they come back with the last player. Saved, server-only. */
	public static final AttachmentType<Boolean> MIRROR_GUEST = AttachmentRegistry.create(McuMod.id("mirror_guest"),
			b -> b.persistent(Codec.BOOL));

	/** On chunks of the Mirror Dimension: what is no longer a reflection. Saved, server-only. */
	public static final AttachmentType<OwnBlocks> OWN_BLOCKS = AttachmentRegistry.create(McuMod.id("own_blocks"),
			b -> b.persistent(OwnBlocks.CODEC));

	/** A sorcerer's portal destinations. Survive death, only they know them. */
	public static final AttachmentType<Destinations> DESTINATIONS = AttachmentRegistry.create(McuMod.id("destinations"),
			b -> b.persistent(Destinations.CODEC).copyOnDeath()
					.syncWith(Destinations.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** The single place remembered by the first versions; read once into {@link #DESTINATIONS}. */
	public static final AttachmentType<PortalMark> PORTAL_MARK = AttachmentRegistry.create(McuMod.id("portal_mark"),
			b -> b.persistent(PortalMark.CODEC).copyOnDeath());

	/** Cloaked right now. Synced to everyone (others must not draw this player). Never saved. */
	public static final AttachmentType<Boolean> STEALTH = AttachmentRegistry.create(McuMod.id("stealth"),
			b -> b.initializer(() -> false).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** Health as it was last seen: the game cuts it on loading, before suits and powers are counted. Saved, server-only. */
	public static final AttachmentType<Float> HEALTH = AttachmentRegistry.create(McuMod.id("health"),
			b -> b.persistent(com.mojang.serialization.Codec.FLOAT));

	/** The helmet is open, though still worn. Synced to everyone, who must see the face. Never saved. */
	public static final AttachmentType<Boolean> HELMET_OPEN = AttachmentRegistry.create(McuMod.id("helmet_open"),
			b -> b.initializer(() -> false).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** The Mark 42 is out walking on its own. For its owner's keys; saved, like the suit itself. */
	public static final AttachmentType<Boolean> REMOTE_SUIT = AttachmentRegistry.create(McuMod.id("remote_suit"),
			b -> b.persistent(com.mojang.serialization.Codec.BOOL).initializer(() -> false).copyOnDeath()
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	/** Flight of a suit, the cloak or a hammer, which the others cannot know otherwise: ask {@link com.mcumod.phases.phase1.ability.HoverFlight}. Never saved. */
	public static final AttachmentType<Integer> HERO_FLIGHT = AttachmentRegistry.create(McuMod.id("hero_flight"),
			b -> b.initializer(() -> 0).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/** Hammers standing somewhere, kept on the overworld for the whole server. Saved, server-only. */
	public static final AttachmentType<HammerPlaces> HAMMERS = AttachmentRegistry.create(McuMod.id("hammers"),
			b -> b.persistent(HammerPlaces.CODEC));

	/** The player's hammer is out of their hands and would come if called. For their own keys; never saved. */
	public static final AttachmentType<Boolean> HAMMER_AWAY = AttachmentRegistry.create(McuMod.id("hammer_away"),
			b -> b.initializer(() -> false).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	/** Wears the Cloak of Levitation on the back. Synced to everyone, who must see it. Never saved. */
	public static final AttachmentType<Boolean> CLOAKED = AttachmentRegistry.create(McuMod.id("cloaked"),
			b -> b.initializer(() -> false).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** The mask of the hero equipment has closed over the face, out in space. Synced to everyone, who must see it. Never saved. */
	public static final AttachmentType<Boolean> MASKED = AttachmentRegistry.create(McuMod.id("masked"),
			b -> b.initializer(() -> false).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** Wears the connected glasses, and nothing over them. Synced to everyone, who must see them. Never saved. */
	public static final AttachmentType<Boolean> SPECTACLED = AttachmentRegistry.create(McuMod.id("spectacled"),
			b -> b.initializer(() -> false).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** Wears Loki's helmet in the hero equipment, and nothing over it. Synced to everyone, who must see it. Never saved. */
	public static final AttachmentType<Boolean> HORNED = AttachmentRegistry.create(McuMod.id("horned"),
			b -> b.initializer(() -> false).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** What was added to the arc reactor in the chest. Survives death, like the reactor itself. */
	public static final AttachmentType<ReactorCells> REACTOR_CELLS = AttachmentRegistry.create(McuMod.id("reactor_cells"),
			b -> b.persistent(ReactorCells.CODEC).copyOnDeath().syncWith(ReactorCells.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** The other suits of a player, for what they have before their eyes. Never saved. */
	public static final AttachmentType<SuitReport> SUIT_REPORT = AttachmentRegistry.create(McuMod.id("suit_report"),
			b -> b.syncWith(SuitReport.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** Hero equipment slots, without the reactor (that one is the Iron Man path). Only their owner needs them. */
	public static final AttachmentType<GearContents> GEAR = AttachmentRegistry.create(McuMod.id("gear"),
			b -> b.persistent(GearContents.CODEC).copyOnDeath()
					.syncWith(GearContents.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** What a suitcase suit, a pod suit or the Hulkbuster was put on over, by piece. It takes no room in the inventory. Saved, server-only. */
	public static final AttachmentType<GearContents> UNDER_SUIT = AttachmentRegistry.create(McuMod.id("under_suit"),
			b -> b.persistent(GearContents.CODEC).copyOnDeath());

	/** Where on Earth they were when they left it for space: they come down again above that place. Saved, server-only. */
	public static final AttachmentType<Vec3> LEFT_EARTH = AttachmentRegistry.create(McuMod.id("left_earth"), b -> b.persistent(Vec3.CODEC));

	/** Which suit they want when they tap the key. Theirs alone. Survives death. */
	public static final AttachmentType<com.mcumod.phases.phase2.ability.SuitChoice> SUIT_CHOICE = AttachmentRegistry.create(McuMod.id("suit_choice"),
			b -> b.persistent(com.mcumod.phases.phase2.ability.SuitChoice.CODEC).copyOnDeath());

	/** Whose suit closed on them, and what they wore before. Saved, server-only: the pieces themselves say it to everybody, see {@code Lent}. */
	public static final AttachmentType<Ward> WARD = AttachmentRegistry.create(McuMod.id("ward"), b -> b.persistent(Ward.CODEC));

	/** How much the vibranium suit is charged, 0 to 10. Synced to everyone, who must see it glow. Never saved. */
	public static final AttachmentType<Integer> KINETIC_GLOW = AttachmentRegistry.create(McuMod.id("kinetic_glow"),
			b -> b.initializer(() -> 0).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/** Weapon the nanites of the Mark 50 make, by ordinal. Synced to everyone, who must see it. Never saved. */
	public static final AttachmentType<Integer> NANO_WEAPON = AttachmentRegistry.create(McuMod.id("nano_weapon"),
			b -> b.initializer(() -> 0).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/** What the gadget key of Spider-Man's suits does, by ordinal. Synced to everyone. Never saved. */
	public static final AttachmentType<Integer> SPIDER_GADGET = AttachmentRegistry.create(McuMod.id("spider_gadget"),
			b -> b.initializer(() -> 0).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/** Parts of a suit of nanites flowing back into their housing, one bit each. Synced to everyone. Never saved. */
	public static final AttachmentType<Integer> NANO_FOLDING = AttachmentRegistry.create(McuMod.id("nano_folding"),
			b -> b.initializer(() -> 0).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/** For the panel of whoever owns a suit that comes apart: its parts in stations, then those on their way, see {@code Stations}. Never saved. */
	public static final AttachmentType<Integer> PARTS_AFAR = AttachmentRegistry.create(McuMod.id("parts_afar"),
			b -> b.initializer(() -> 0).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/** Until when, in game time, the blade of light of the Mark 85 is lit. Synced to everyone, who must see it. Never saved. */
	public static final AttachmentType<Long> ENERGY_BLADE = AttachmentRegistry.create(McuMod.id("energy_blade"),
			b -> b.initializer(() -> 0L).syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

	/** The Mark 85 wears its stones on its right hand. Synced to everyone, who must see them. Never saved. */
	public static final AttachmentType<Boolean> NANO_GAUNTLET = AttachmentRegistry.create(McuMod.id("nano_gauntlet"),
			b -> b.initializer(() -> false).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** The Mark 85 took lightning in, and has not fired it back yet. Synced to everyone, who must see it crackle. Never saved. */
	public static final AttachmentType<Boolean> OVERCHARGED = AttachmentRegistry.create(McuMod.id("overcharged"),
			b -> b.initializer(() -> false).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** The web one swings from. Synced to everyone, who must see it. Never saved. */
	public static final AttachmentType<WebLine> WEB_LINE = AttachmentRegistry.create(McuMod.id("web_line"),
			b -> b.syncWith(WebLine.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** Holds on to a wall (1), a ceiling (2), or a line by the feet (3). Synced to everyone. Never saved. */
	public static final AttachmentType<Integer> WALL_GRIP = AttachmentRegistry.create(McuMod.id("wall_grip"),
			b -> b.initializer(() -> 0).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/** Black Panther: the number of the prey he hunts, and whether he has leapt in the air since he last stood. For the player's own screen. Never saved. */
	public static final AttachmentType<Integer> PREY = AttachmentRegistry.create(McuMod.id("prey"),
			b -> b.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));
	public static final AttachmentType<Boolean> LEAPT = AttachmentRegistry.create(McuMod.id("leapt"),
			b -> b.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	/** Any living thing: wrapped in webs until that time. Synced to everyone. Never saved. */
	public static final AttachmentType<Long> WEBBED = AttachmentRegistry.create(McuMod.id("webbed"),
			b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

	/** Spider sense awake until that time, and the last time it warned. For the player's own screen. Never saved. */
	public static final AttachmentType<Long> SPIDER_SENSE = AttachmentRegistry.create(McuMod.id("spider_sense"),
			b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly()));
	public static final AttachmentType<Long> DANGER = AttachmentRegistry.create(McuMod.id("danger"),
			b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly()));

	/** Size asked of the Pym particles: -1 small, 0 as born, 1 giant. Saved: whoever left small in a hole comes back small. */
	public static final AttachmentType<Integer> PYM_SIZE = AttachmentRegistry.create(McuMod.id("pym_size"),
			b -> b.persistent(com.mojang.serialization.Codec.INT).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/** A newcomer who has not said yet what they begin as. Saved, server-only. */
	public static final AttachmentType<Boolean> CHOOSING_POWER = AttachmentRegistry.create(McuMod.id("choosing_power"),
			b -> b.persistent(Codec.BOOL).copyOnDeath());

	/** An operator lets them choose among all the powers, also those to be found in the world. */
	public static final AttachmentType<Boolean> CHOOSING_ANY = AttachmentRegistry.create(McuMod.id("choosing_any"),
			b -> b.persistent(Codec.BOOL).copyOnDeath());

	/** Follows somebody's will. Synced to everyone, whose own game must not aim at an ally. Saved: a minute is a minute. */
	public static final AttachmentType<Sway> SWAYED = AttachmentRegistry.create(McuMod.id("swayed"),
			b -> b.persistent(Sway.CODEC).syncWith(Sway.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** The body a player's mind is in, see {@code SyntheticBody}. Synced to everyone, who must see it. Gone with that body. */
	public static final AttachmentType<Integer> SYNTHETIC = AttachmentRegistry.create(McuMod.id("synthetic"),
			b -> b.persistent(Codec.INT).initializer(() -> 0).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/** In the body of Vision, a mind that was in Ultron: it may be the Hexarch when it wants. Synced to them alone: it is on their wheel. Gone with that body. */
	public static final AttachmentType<Boolean> ULTRON_WITHIN = AttachmentRegistry.create(McuMod.id("ultron_within"),
			b -> b.persistent(Codec.BOOL).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	/** That the body they are in has no stone on its forehead: unsaid, it has. Synced to everyone. Gone with that body. */
	public static final AttachmentType<Boolean> STONELESS = AttachmentRegistry.create(McuMod.id("stoneless"),
			b -> b.persistent(Codec.BOOL).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));
	/** Which of the colours of Vision that body wears, see {@code SynthBodies}: unsaid, his own. Synced to everyone. Gone with that body. */
	public static final AttachmentType<Integer> BODY_LOOK = AttachmentRegistry.create(McuMod.id("body_look"),
			b -> b.persistent(Codec.INT).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));
	/** The synthetic body they are in was destroyed and their mind looks for another one. Saved: leaving the game saves nobody. */
	public static final AttachmentType<Boolean> BODY_DESTROYED = AttachmentRegistry.create(McuMod.id("body_destroyed"), b -> b.persistent(Codec.BOOL));
	/** What the synthetic body they are in was called, for when they leave it. */
	public static final AttachmentType<String> BODY_NAME = AttachmentRegistry.create(McuMod.id("body_name"), b -> b.persistent(Codec.STRING));
	/** The stones in the body of the Hexarch, or of Vision. Synced to everyone: they are seen. */
	public static final AttachmentType<com.mcumod.phases.phase2.stone.GauntletStones> INFINITE_STONES = AttachmentRegistry.create(McuMod.id("infinite_stones"),
			b -> b.persistent(com.mcumod.phases.phase2.stone.GauntletStones.CODEC).syncWith(com.mcumod.phases.phase2.stone.GauntletStones.STREAM_CODEC, AttachmentSyncPredicate.all()));
	/** Until which time of the game they do not hear him. Synced to everyone: they go out. */
	public static final AttachmentType<Long> STONES_CUT = AttachmentRegistry.create(McuMod.id("stones_cut"),
			b -> b.persistent(Codec.LONG).syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));
	/** His mask: when it was last raised, or minus when it was last lowered. Synced to everyone. */
	public static final AttachmentType<Long> UNMASKED = AttachmentRegistry.create(McuMod.id("unmasked"),
			b -> b.persistent(Codec.LONG).syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));
	/** On a level: when the six were last in him. Synced to everyone there, for their sky. */
	public static final AttachmentType<Long> INFINITE_SKY = AttachmentRegistry.create(McuMod.id("infinite_sky"),
			b -> b.persistent(Codec.LONG).syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));
	/** That Vision keeps his stones out of sight. Synced to everyone, who do not see them. */
	public static final AttachmentType<Boolean> STONES_HIDDEN = AttachmentRegistry.create(McuMod.id("stones_hidden"),
			b -> b.persistent(Codec.BOOL).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));
	/** That what Vision does comes from one of his stones for now, rather than from his body. */
	public static final AttachmentType<Boolean> MIND_IN_USE = AttachmentRegistry.create(McuMod.id("mind_in_use"),
			b -> b.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	/** Whose looks Vision has, see {@code Disguise}. Synced to everyone, who must be fooled. Gone with that body. */
	public static final AttachmentType<ResolvableProfile> DISGUISE = AttachmentRegistry.create(McuMod.id("disguise"),
			b -> b.persistent(ResolvableProfile.CODEC).syncWith(ResolvableProfile.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** The names whose looks they took, the last one first. Theirs alone to read, and kept whatever body they are in. */
	public static final AttachmentType<java.util.List<String>> DISGUISE_NAMES = AttachmentRegistry.create(McuMod.id("disguise_names"),
			b -> b.persistent(Codec.STRING.listOf()).copyOnDeath().syncWith(ByteBufCodecs.stringUtf8(16).apply(ByteBufCodecs.list(8)), AttachmentSyncPredicate.targetOnly()));

	/** Where one's own body sleeps. Server only, kept after death: whoever dies in the machine is given their life back. */
	public static final AttachmentType<com.mcumod.phases.phase2.synth.OwnBody> OWN_BODY = AttachmentRegistry.create(McuMod.id("own_body"),
			b -> b.persistent(com.mcumod.phases.phase2.synth.OwnBody.CODEC).copyOnDeath());

	/** A mind out of its body. Synced to everyone: other spirits see it. Saved, so that coming back to the game brings one home. */
	public static final AttachmentType<com.mcumod.phases.phase2.astral.AstralState> ASTRAL = AttachmentRegistry.create(McuMod.id("astral"),
			b -> b.persistent(com.mcumod.phases.phase2.astral.AstralState.CODEC)
					.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.mcumod.phases.phase2.astral.AstralState.CODEC), AttachmentSyncPredicate.all()));

	/** What a player did for the story, and where it leads them. Only they need it. Survives death. */
	public static final AttachmentType<com.mcumod.phases.story.StoryProgress> STORY = AttachmentRegistry.create(McuMod.id("story"),
			b -> b.persistent(com.mcumod.phases.story.StoryProgress.CODEC).copyOnDeath()
					.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.mcumod.phases.story.StoryProgress.CODEC), AttachmentSyncPredicate.targetOnly()));

	/** Forces class loading from the mod initializer. */
	public static void bootstrap() {
	}
}
