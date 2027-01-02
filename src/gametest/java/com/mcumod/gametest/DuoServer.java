package com.mcumod.gametest;

import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.SuitLock;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ItemContainerContents;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.UUID;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Dev-only: lets the two players of {@link DuoScenes} set the stage of a dedicated server, without any rights. */
public final class DuoServer implements DedicatedServerModInitializer {

	static final String AND = " && ";
	private static final UUID OWNER = new UUID(0, 42);
	/** Those who were there for a contract: see "crew". */
	private static final java.util.Set<UUID> CREW = new java.util.HashSet<>();
	/** The charging station of its story, and the fewest and the most parts its suit had at the end of a tick. */
	private static final BlockPos STATION = new BlockPos(60, -60, -4);
	private static int least = 8, most = 8;
	/** What the blows since somebody asked have taken from Tony, and what he had before the last one. His bar would say less: his arms mend him. */
	private static float lost, had;
	/** What to tell once Steve hangs from a claw that can throw him; and whether one has him. */
	private static String hangs;
	private static boolean held;
	/** For how many ticks he has been off the ground there, and how low he was once he was where they hold him. */
	private static int up;
	private static double low;
	private static String holds = "";
	/** The first and the last tick of the server at the end of which Tony held the button that turns Mjolnir, the last time he did. */
	private static int turnedFrom, turnedTo;
	/** How much the last Mjolnir in flight had been spun before it left. */
	private static float spun;
	/** What Tony's blows have done to Steve since they were last counted from none: how many, the first and the last tick, and how much in all. */
	private static int blows, firstBlow, lastBlow;
	private static float bruises;
	/** The first and the last tick of the server in which Tony held the fists of the Hulkbuster, the last time he did. */
	private static int fistsFrom, fistsTo;
	/** Who wants to hear of them, as soon as they are over. */
	private static String askedForBlows;
	/** Who is sent no land for now, as when it is slow to come. */
	private static String landless = "";

	@Override
	public void onInitializeServer() {
		if (System.getenv("MCU_DUO_DIR") == null) return;
		com.mcumod.core.McuConfig.setStartingPower("asgard".equals(System.getenv("MCU_DUO_STORY"))
				? com.mcumod.core.McuConfig.CHOICE : com.mcumod.core.McuConfig.NONE);
		SteadyServer.register();
		DuoPace.server();
		Rough.server();
		Rough.begin("duo:" + System.getenv("MCU_DUO_STORY"));
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(server -> {
			ServerPlayer one = server.getPlayerList().getPlayerByName(landless);
			if (one != null) ShipScenes.quota(one, -1000f);
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(DuoServer::dive);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony");
			if (tony != null && com.mcumod.phases.phase2.ability.Hulkbuster.JACKHAMMER.toString().equals(tony.getAttachedOrElse(com.mcumod.core.attachment.McuAttachments.CHANNEL, com.mcumod.core.attachment.ChannelState.NONE).ability())) {
				if (server.getTickCount() != fistsTo + 1) fistsFrom = server.getTickCount();
				fistsTo = server.getTickCount();
			}
			if (askedForBlows != null && blows > 0 && server.getTickCount() - lastBlow > 2 * com.mcumod.phases.phase2.ability.Hulkbuster.RHYTHM) {
				DuoScenes.signal(askedForBlows, blows + " " + (lastBlow - firstBlow) + " " + bruises + " " + (fistsTo - fistsFrom + 1) + " " + (lastBlow - fistsTo));
				askedForBlows = null;
			}
			for (var one : server.overworld().getAllEntities()) if (one instanceof com.mcumod.phases.phase1.entity.ThrownMjolnir hammer) spun = hammer.spun();
			if (tony == null || !tony.isUsingItem() || !tony.getUseItem().is(Phase1Items.MJOLNIR)) return;
			int now = server.getTickCount();
			if (now != turnedTo + 1) turnedFrom = now;
			turnedTo = now;
		});
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (victim instanceof ServerPlayer p) com.mcumod.McuMod.LOGGER.info("[check] note: {} felt {} of {} ({}, from {}) at {}, tick {}", p.getPlainTextName(), taken, base, source.getMsgId(),
					source.getEntity() == null ? "nobody" : source.getEntity().getPlainTextName() + " at " + source.getEntity().position(), p.position(), p.level().getGameTime());
			if (victim instanceof ServerPlayer p && p.getPlainTextName().equals("Steve") && source.getEntity() instanceof ServerPlayer tony && tony.getPlainTextName().equals("Tony")) {
				lastBlow = p.level().getServer().getTickCount();
				if (blows++ == 0) firstBlow = lastBlow;
				bruises += taken;
			}
		});
		if ("octopus".equals(System.getenv("MCU_DUO_STORY"))) arms();
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
				Commands.literal("mcutest").then(Commands.argument("what", StringArgumentType.greedyString()).executes(context -> {
					for (String what : StringArgumentType.getString(context, "what").split(AND)) act(context.getSource().getServer(), what);
					return 1;
				}))));
	}

	/** What only the server knows at the moment it happens, for the story of the arms. */
	private static void arms() {
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
			if (!isTony(victim)) return true;
			had = victim.getHealth();
			com.mcumod.McuMod.LOGGER.info("[check] note: {} for Tony, who looks to {} and holds {}, tick {}", amount, victim.getYRot(), holds, victim.level().getGameTime());
			return true;
		});
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (isTony(victim)) lost += had - victim.getHealth();
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony"), steve = server.getPlayerList().getPlayerByName("Steve");
			if (tony == null || steve == null) return;
			long now = steve.level().getGameTime();
			if (held != com.mcumod.phases.octopus.ClawGrab.isHeld(steve)) {
				held = !held;
				if (held) up = 0;
				com.mcumod.McuMod.LOGGER.info("[check] note: Steve {} at {}, tick {}, going {}", held ? "is seized" : "is let go", steve.position(), now, steve.getDeltaMovement());
			}
			if (held && (up > 0 || steve.getY() > -59.95) && ++up >= 8) low = Math.min(up == 8 ? 9 : low, steve.getY() + 60);
			String does = tony.getAttachedOrElse(McuAttachments.CHANNEL, com.mcumod.core.attachment.ChannelState.NONE).ability();
			if (!does.equals(holds)) com.mcumod.McuMod.LOGGER.info("[check] note: Tony holds {} after {}, tick {}", does, holds, now);
			holds = does;
			if (hangs == null || !held || steve.getY() < -59.8 || !tony.getAttachedOrCreate(McuAttachments.COOLDOWNS).isReady(com.mcumod.phases.octopus.Octopus.GRAB.toString(), now)) return;
			com.mcumod.McuMod.LOGGER.info("[check] note: Steve hangs at {}, tick {}", steve.position(), now);
			DuoScenes.signal(hangs, "");
			hangs = null;
		});
	}

	private static boolean isTony(net.minecraft.world.entity.Entity one) {
		return one instanceof ServerPlayer p && p.getPlainTextName().equals("Tony");
	}

	/** Pieces in the platform, and on Tony. */
	private static int[] platform(net.minecraft.server.level.ServerLevel home, BlockPos at) {
		int in = 0, on = 0;
		ServerPlayer tony = home.getServer().getPlayerList().getPlayerByName("Tony");
		for (SuitPiece piece : SuitPiece.values()) {
			if (home.getBlockEntity(at) instanceof com.mcumod.phases.stark.platform.DresserBlockEntity machine && !machine.piece(piece).isEmpty()) in++;
			if (tony != null && tony.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).is(Phase1Items.piece(Phase1Suits.MARK_III, piece))) on++;
		}
		return new int[] {in, on};
	}

	private static void heal(ServerPlayer p) {
		if (!p.isAlive()) return; // healed, the dead would never be allowed to respawn
		p.setHealth(p.getMaxHealth());
		p.removeAllEffects();
		p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
		p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES)
				.add(ResourceType.ARC_ENERGY, 100000f).add(ResourceType.STAMINA, 100000f)
				.setEnabled(HulkAbilities.RAGE, HeroPowers.has(p, HulkAbilities.PATH)).add(HulkAbilities.RAGE, 100f)
				.add(ResourceType.OVERHEAT, -100000f).add(ResourceType.MYSTIC_MANA, 100000f));
	}

	/** Turns a player into that hero, at full level and with what they carry. */
	static void kit(ServerPlayer p, String path) {
		p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE);
		p.setAttached(McuAttachments.SUIT_LOCK, SuitLock.NONE);
		p.setAttached(McuAttachments.STEALTH, false);
		for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
		p.getInventory().clearContent();
		Item relic = switch (path) {
			case "power" -> Phase2Items.POWER_ORB;
			case "reality" -> Phase2Items.AETHER_VESSEL;
			case "mark5" -> Phase2Items.MARK_5_CASE;
			case "mark7" -> Phase2Items.MARK_7_BRACELETS;
			case "mark44" -> Phase2Items.VERONICA_BEACON;
			case "mark50" -> com.mcumod.phases.phase3.item.Phase3Items.NANO_HOUSING;
			case "mark85" -> com.mcumod.phases.phase3.item.Phase3Items.MARK_85_HOUSING;
			default -> null;
		};
		if (relic != null) p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(relic));
		if (relic instanceof SuitCarrierItem carrier) {
			HeroPowers.grantPath(p, "iron_man");
			HeroScenes.maxOut(p, "iron_man");
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) pieces.add(new ItemStack(Phase1Items.piece(carrier.suit(), piece)));
			p.getMainHandItem().set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces));
			if (path.equals("mark50") || path.equals("mark85")) p.setAttached(McuAttachments.ARC_REACTOR, com.mcumod.core.progression.ArcReactor.NANOTECH.ordinal());
			if (carrier.suit() == Phase2Suits.HULKBUSTER) {
				for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(Phase2Suits.MARK_43, piece)));
			}
		}
		if (relic != null || path.equals("none")) return;
		SuitDefinition mark = java.util.stream.Stream.of(Phase1Suits.MARK_I, Phase1Suits.MARK_III, Phase1Suits.MARK_IV, Phase1Suits.MARK_VI, Phase1Suits.MARK_X, Phase2Suits.MARK_42, Phase2Suits.MARK_43)
				.filter(s -> s.id().equals(path)).findFirst().orElse(path.equals("worn44") ? Phase2Suits.HULKBUSTER : path.equals("worn42") ? Phase2Suits.MARK_42 : null);
		if (mark != null) {
			HeroPowers.grantPath(p, "iron_man");
			HeroScenes.maxOut(p, "iron_man");
			p.setAttached(McuAttachments.SUIT_LOCK, new SuitLock(0b1111));
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack stack = new ItemStack(Phase1Items.piece(mark, piece));
				if (path.equals("mark42")) p.getInventory().add(stack);
				else p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), stack);
			}
			return;
		}
		SuitDefinition fresh = switch (path) {
			case "mark45" -> com.mcumod.phases.phase3.item.Phase3Suits.MARK_45;
			case "spider_man" -> com.mcumod.phases.phase3.item.Phase3Suits.SPIDER_MAN;
			case "iron_spider" -> com.mcumod.phases.phase3.item.Phase3Suits.IRON_SPIDER;
			case "wasp" -> com.mcumod.phases.phase3.item.Phase3Suits.WASP;
			default -> null;
		};
		if (fresh != null) {
			String hero = path.equals("mark45") ? "iron_man" : path.equals("wasp") ? "ant_man" : "spider";
			HeroPowers.grantPath(p, hero);
			HeroScenes.maxOut(p, hero);
			HeroScenes.dress(p, fresh);
			heal(p);
			return;
		}
		if (path.equals("gauntlet")) {
			p.setItemInHand(InteractionHand.MAIN_HAND, com.mcumod.phases.phase2.stone.InfinityGauntletItem.complete());
			return;
		}
		if (path.equals("vision")) {
			com.mcumod.phases.phase2.synth.SynthMind.enter(p, com.mcumod.phases.phase2.synth.Synthezoid.create(p.level(), 1, p.position().add(1.5, 0, 0), 180f, p));
			return;
		}
		if (path.equals("stormbreaker")) {
			HeroPowers.grantPath(p, "thor");
			HeroScenes.maxOut(p, "thor");
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.mcumod.phases.phase3.item.Phase3Items.STORMBREAKER));
			heal(p);
			return;
		}
		if (path.equals("skull") || path.equals("masked")) { // the flawed serum; or that and the arms, on the path of Loki
			p.setAttached(McuAttachments.HERO_PROGRESS, com.mcumod.core.progression.HeroProgress.NEW);
			if (path.equals("masked")) {
				HeroPowers.grantPath(p, "loki");
				HeroScenes.maxOut(p, "loki");
				com.mcumod.phases.phase2.gear.Gear.set(p, com.mcumod.phases.phase2.gear.GearSlot.BACK, new ItemStack(com.mcumod.phases.octopus.OctopusItems.ARMS));
				HeroPowers.grantPath(p, "octopus");
				HeroScenes.maxOut(p, "octopus");
			}
			HeroPowers.inject(p, com.mcumod.core.progression.Serum.FLAWED);
			HeroPowers.addXp(p, com.mcumod.core.progression.Serum.PATH, 1_000_000);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).buy(com.mcumod.core.progression.SkillTree.get(com.mcumod.phases.skull.SkullPath.COMMANDER)));
			HeroScenes.maxOut(p, com.mcumod.core.progression.Serum.PATH);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(path.equals("skull") ? com.mcumod.phases.story.item.StoryItems.SKULL_PISTOL : com.mcumod.phases.story.item.StoryItems.LOKI_DAGGER));
			heal(p);
			return;
		}
		if (path.equals("symbiote")) {
			p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY);
			com.mcumod.phases.symbiote.Symbiote.join(p);
			com.mcumod.phases.symbiote.Symbiote.setFood(p, 60, 0);
			heal(p);
			return;
		}
		if (path.equals("winter")) {
			p.setAttached(McuAttachments.HERO_PROGRESS, com.mcumod.core.progression.HeroProgress.NEW);
			HeroPowers.inject(p, com.mcumod.core.progression.Serum.WINTER);
			HeroPowers.addXp(p, com.mcumod.core.progression.Serum.PATH, 1_000_000);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).buy(com.mcumod.core.progression.SkillTree.get(com.mcumod.phases.winter.WinterPath.GHOST)));
			HeroScenes.maxOut(p, com.mcumod.core.progression.Serum.PATH);
			heal(p);
			return;
		}
		if (path.equals("falcon")) {
			com.mcumod.phases.phase2.gear.Gear.set(p, com.mcumod.phases.phase2.gear.GearSlot.BACK, new ItemStack(com.mcumod.phases.falcon.FalconItems.WINGS));
			// Straight into the progress: the wings only make a hero of them a moment later, and until then nothing is learnt.
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).addXp("falcon", 1_000_000).buy(com.mcumod.core.progression.SkillTree.get(com.mcumod.phases.falcon.Falcon.WINGER)));
			for (int pass = 0; pass < 4; pass++) for (var node : com.mcumod.core.progression.SkillTree.ofPath("falcon")) // that way first, to its end: there are not points enough for everything
				if (com.mcumod.phases.falcon.Falcon.WINGER.equals(node.branch())) p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).buy(node));
			HeroScenes.maxOut(p, "falcon");
			heal(p);
			return;
		}
		if (path.equals("thor")) p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(1000));
		HeroPowers.grantPath(p, path);
		HeroScenes.maxOut(p, path);
		switch (path) {
			case "soldier" -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.VIBRANIUM_SHIELD));
			case "mystic" -> {
				p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase2Items.EYE_OF_AGAMOTTO));
				p.getInventory().add(new ItemStack(Phase2Items.SLING_RING));
			}
			case "thor" -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.MJOLNIR));
			case "hulk", "spider", "chaos" -> { }
			case "cosmic" -> HeroScenes.dress(p, com.mcumod.phases.phase1.item.Costumes.COSMIC);
			case "octopus" -> com.mcumod.phases.phase2.gear.Gear.set(p, com.mcumod.phases.phase2.gear.GearSlot.BACK, new ItemStack(com.mcumod.phases.octopus.OctopusItems.ARMS));
			case "loki" -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.mcumod.phases.story.item.StoryItems.LOKI_DAGGER));
			case "ant_man" -> {
				for (SuitPiece piece : SuitPiece.values()) {
					p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(com.mcumod.phases.phase3.item.Phase3Suits.ANT_MAN, piece)));
				}
			}
			case "panther" -> HeroScenes.dress(p, com.mcumod.phases.phase3.item.Phase3Suits.BLACK_PANTHER);
			case "agent" -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase2Items.WIDOW_BITE));
			default -> act(p.level().getServer(), "suit " + p.getGameProfile().name());
		}
		heal(p);
	}

	private static int[] station(ServerLevel home) {
		int in = 0;
		if (home.getBlockEntity(STATION) instanceof com.mcumod.phases.stark.station.SuitStationBlockEntity station) for (SuitPiece piece : SuitPiece.values()) in += StationScenes.one(station.piece(piece));
		return new int[]{in, com.mcumod.phases.stark.station.Stations.of(home).inTransit().mapToInt(StationScenes::one).sum(), StationScenes.carried(home)};
	}

	private static void act(MinecraftServer server, String what) {
		ServerLevel home = server.overworld();
		String[] words = what.split(" ", 2);
		switch (words[0]) {
			case "nether" -> SlingPortal.open(OWNER, home, new BlockPos(60, -60, -4), 0f, server.getLevel(Level.NETHER), new BlockPos(200, 80, 40), -90f);
			case "far" -> SlingPortal.open(OWNER, home, new BlockPos(60, -60, -4), 0f, home, new BlockPos(120, -60, 40), -90f);
			case "close" -> SlingPortal.close(OWNER);
			case "landless" -> landless = words.length > 1 ? words[1] : "";
			case "blows" -> {
				if (words.length > 1) askedForBlows = words[1];
				else bruises = blows = 0;
			}
			case "turned" -> DuoScenes.signal(words[1], (turnedTo - turnedFrom) + " " + spun);
			case "beyond" -> {
				// What the server itself has there, for when the players miss it.
				ServerLevel nether = server.getLevel(Level.NETHER);
				BlockPos at = BlockPos.containing(208.5, 80, 37.5);
				StringBuilder all = new StringBuilder();
				for (var e : nether.getEntities(net.minecraft.world.entity.EntityTypes.PIGLIN, x -> true)) all.append(e.position()).append(e.isRemoved() ? " removed; " : "; ");
				StringBuilder shown = new StringBuilder();
				for (ServerPlayer p : server.getPlayerList().getPlayers()) shown.append(p.getScoreboardName()).append(java.util.Arrays.toString(com.mcumod.core.portal.PortalWorlds.shown(p))).append(' ');
				com.mcumod.McuMod.LOGGER.info("[beyond {}] piglins: {} chunk {} entities loaded {} shown {}", words[1], all, nether.hasChunkAt(at),
						nether.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.containing(at).pack()), shown);
			}
			case "kit" -> {
				String[] kit = words[1].split(" ");
				kit(server.getPlayerList().getPlayerByName(kit[0]), kit[1]);
			}
			case "wear" -> {
				// wear <player> <share of every piece> <nanites in the store>
				String[] w = words[1].split(" ");
				ServerPlayer player = server.getPlayerList().getPlayerByName(w[0]);
				for (SuitPiece piece : SuitPiece.values()) {
					ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
					worn.setDamageValue(Math.round(worn.getMaxDamage() * Float.parseFloat(w[1])));
				}
				player.setAttached(McuAttachments.RESOURCES, player.getAttachedOrCreate(McuAttachments.RESOURCES)
						.with(com.mcumod.phases.phase3.ability.NanoSuit.NANITES, Float.parseFloat(w[2])));
			}
			case "branch" -> {
				// branch <player> <hero> <way>: that hero at their last level, gone that way, in their suit
				String[] w = words[1].split(" ");
				ServerPlayer player = server.getPlayerList().getPlayerByName(w[0]);
				kit(player, "none");
				player.setAttached(McuAttachments.HERO_PROGRESS, com.mcumod.core.progression.HeroProgress.NEW);
				HeroPowers.grantPath(player, w[1]);
				HeroPowers.addXp(player, w[1], 1_000_000);
				player.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(player).buy(com.mcumod.core.progression.SkillTree.get(w[2])));
				HeroScenes.maxOut(player, w[1]);
				HeroScenes.dress(player, switch (w[1]) {
					case "panther" -> com.mcumod.phases.phase3.item.Phase3Suits.BLACK_PANTHER;
					case "spider" -> com.mcumod.phases.phase3.item.Phase3Suits.SPIDER_MAN;
					default -> com.mcumod.phases.phase3.item.Phase3Suits.ANT_MAN;
				});
				heal(player);
			}
			case "dive" -> {
				// dive <signal>: what Steve, then a golem, lose to dives of Tony from as high, seen landing 2.7 blocks up and on the ground; then from higher
				ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony"), steve = server.getPlayerList().getPlayerByName("Steve");
				var golem = new net.minecraft.world.entity.animal.golem.IronGolem(net.minecraft.world.entity.EntityTypes.IRON_GOLEM, home);
				StringBuilder lost = new StringBuilder();
				net.minecraft.world.phys.Vec3 where = tony.position();
				for (net.minecraft.world.entity.LivingEntity victim : new net.minecraft.world.entity.LivingEntity[] {steve, golem}) {
					net.minecraft.world.phys.Vec3 stood = victim.position(), moved = victim.getDeltaMovement();
					victim.setPos(60.5, -60, victim == golem ? 40.5 : -5.5); // on the ground: a blow may have thrown him up
					if (victim == golem) home.addFreshEntity(golem);
					for (double[] dive : new double[][] {{2.7, 20}, {0, 20}, {0, 60}}) {
						victim.setHealth(victim.getMaxHealth());
						tony.setPos(victim.getX(), -60 + dive[0], victim.getZ());
						try {
							var land = Class.forName("com.mcumod.phases.phase1.ability.ThunderDive").getDeclaredMethod("land", ServerPlayer.class, ServerLevel.class, double.class);
							land.setAccessible(true);
							land.invoke(null, tony, home, -60 + dive[1]);
						} catch (ReflectiveOperationException e) {
							throw new IllegalStateException(e);
						}
						lost.append(victim.getMaxHealth() - victim.getHealth()).append(' ');
					}
					victim.setDeltaMovement(moved);
					if (victim == steve) {
						steve.setPos(stood);
						steve.setHealth(steve.getMaxHealth());
					}
				}
				golem.discard();
				tony.setPos(where);
				DuoScenes.signal(words[1], lost.toString());
			}
			case "fell" -> {
				// The Red Skull, beaten by Tony alone.
				var boss = new com.mcumod.phases.story.entity.RedSkull(com.mcumod.phases.story.entity.StoryEntities.RED_SKULL, home);
				boss.snapTo(60.5, -60, -6.5, 0, 0);
				home.addFreshEntity(boss);
				boss.die(home.damageSources().playerAttack(server.getPlayerList().getPlayerByName("Tony")));
				boss.discard();
			}
			case "crowned" -> {
				// crowned <signal>: whether Tony, then Steve, has the challenge of the Red Skull
				var challenge = server.getAdvancements().get(com.mcumod.McuMod.id("red_skull"));
				StringBuilder said = new StringBuilder();
				for (String name : new String[]{"Tony", "Steve"}) said.append(said.isEmpty() ? "" : " ").append(server.getPlayerList().getPlayerByName(name).getAdvancements().getOrStartProgress(challenge).isDone());
				DuoScenes.signal(words[1], said.toString());
			}
			case "stab" -> {
				// stab <signal>: what somebody loses to Tony behind their back, by what he holds, then by another power of his meanwhile
				ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony");
				var victim = new net.minecraft.world.entity.animal.golem.IronGolem(net.minecraft.world.entity.EntityTypes.IRON_GOLEM, home);
				victim.snapTo(tony.position().add(tony.getLookAngle().multiply(1, 0, 1).normalize().scale(2)), tony.getYRot(), 0);
				victim.setYHeadRot(tony.getYRot());
				float full = victim.getHealth();
				victim.hurtServer(home, home.damageSources().playerAttack(tony), 10);
				float held = full - victim.getHealth();
				com.mcumod.core.combat.Combat.burn(victim, home, home.damageSources().playerAttack(tony), 10);
				DuoScenes.signal(words[1], held + " " + (full - held - victim.getHealth()));
			}
			case "fresco" -> {
				// fresco <signal>: puts a church of Tønsberg where there is none yet; the eye of its serpent, what opens, and the way one looks at it
				BlockPos middle = new BlockPos(200, -60, 200);
				if (!net.minecraft.world.level.ChunkPos.rangeClosed(net.minecraft.world.level.ChunkPos.containing(middle), 2).allMatch(c -> home.getChunkSource().getChunkNow(c.x(), c.z()) != null)) return;
				var tree = com.mcumod.phases.phase1.block.Phase1Blocks.WORLD_TREE;
				var part = com.mcumod.phases.phase1.block.WorldTreeBlock.PART;
				for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-14, -4, -14), middle.offset(14, 12, 14))) {
					var state = home.getBlockState(pos);
					if (!state.is(tree) || state.getValue(part) != com.mcumod.phases.phase1.block.WorldTreeBlock.EYE) continue;
					BlockPos low = com.mcumod.phases.phase1.block.WorldTreeBlock.partOf(state, pos, com.mcumod.phases.phase1.block.WorldTreeBlock.LOW);
					var out = state.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
					DuoScenes.signal(words[1], pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + low.getX() + " " + low.getY() + " " + low.getZ() + " " + out.getStepX() + " " + out.getStepZ());
					return;
				}
				// Done after this command, not within it: whoever asks again gets the answer.
				server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "place feature mcu:tesseract_shrine 200 -60 200");
			}
			case "vault" -> {
				// vault <signal>: puts the temple of Morag there; its stone, the middle of the light, the stone within and a spot in the hall
				BlockPos middle = new BlockPos(200, -60, 300);
				if (!net.minecraft.world.level.ChunkPos.rangeClosed(net.minecraft.world.level.ChunkPos.containing(middle), 3).allMatch(c -> home.getChunkSource().getChunkNow(c.x(), c.z()) != null)) return;
				for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-14, -4, -14), middle.offset(14, 16, 14))) {
					if (!home.getBlockState(pos).is(com.mcumod.phases.phase2.morag.MoragBlocks.FIELD)) continue;
					var turned = new com.mcumod.core.world.Sketch(new com.mcumod.core.world.Ground(new int[com.mcumod.core.world.Ground.SIDE * com.mcumod.core.world.Ground.SIDE], com.mcumod.core.world.Ground.Cover.GRASS), com.mcumod.core.world.Place.seed(home.getSeed(), middle.getX(), middle.getZ()));
					StringBuilder told = new StringBuilder(pos.getX() + " " + pos.getY() + " " + pos.getZ());
					// The lowest of the light is at the feet: that is how high the floor is.
					for (int[] at : new int[][] {{7, -6}, {0, -10}, {2, -13}, {0, -7}}) told.append(' ').append(middle.getX() + turned.turned(at[0], 0, at[1]).getX()).append(' ').append(pos.getY()).append(' ').append(middle.getZ() + turned.turned(at[0], 0, at[1]).getZ());
					DuoScenes.signal(words[1], told.toString());
					return;
				}
				server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "place feature mcu:morag_vault 200 -60 300");
			}
			case "rescue" -> diving = 200;
			case "heal" -> server.getPlayerList().getPlayers().forEach(DuoServer::heal);
			case "health" -> {
				String[] w = words[1].split(" ");
				server.getPlayerList().getPlayerByName(w[0]).setHealth(Float.parseFloat(w[1]));
			}
			case "sentry" -> {
				// What the sentry is up to, for when the players miss it.
				for (var e : home.getEntities(com.mcumod.phases.phase2.entity.Phase2Entities.SUIT_SENTRY, x -> true)) {
					StringBuilder around = new StringBuilder();
					for (var other : home.getEntities(e, e.getBoundingBox().inflate(28))) around.append(' ').append(other.getType().toShortString()).append('@').append(other.blockPosition().toShortString());
					com.mcumod.McuMod.LOGGER.info("[sentry] {} at {} moving {} target {} near:{}", words.length > 1 ? words[1] : "", e.position(), e.getDeltaMovement(), e.getTarget(), around);
				}
			}
			case "suit" -> {
				ServerPlayer player = server.getPlayerList().getPlayerByName(words[1]);
				player.setAttached(McuAttachments.SUIT_LOCK, new SuitLock(0b1111));
				for (SuitPiece piece : SuitPiece.values()) {
					player.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(Phase1Suits.MARK_VII, piece)));
				}
			}
			case "hydrabase" -> {
				// hydrabase raise: somebody was seen in the yard
				Bunker base = Bunker.near(home, new BlockPos(60, -40, 60));
				((com.mcumod.phases.story.world.TransmitterBlockEntity) home.getBlockEntity(base.radio())).alarm().raise(home, base.block(0, 0, 18));
			}
			case "base" -> {
				// base <signal> <x> <y> <z>: who holds the place whose origin that is, and what is left of it
				String[] w = words[1].split(" ");
				BlockPos origin = new BlockPos(Integer.parseInt(w[1]), Integer.parseInt(w[2]), Integer.parseInt(w[3]));
				var box = new net.minecraft.world.phys.AABB(origin).inflate(40).expandTowards(0, 40, 0);
				int men = home.getEntitiesOfClass(com.mcumod.phases.story.entity.Trooper.class, box,
						t -> (t instanceof com.mcumod.phases.story.entity.HydraAgent || t instanceof com.mcumod.phases.story.entity.Thrall) && t.isAlive() && t.getHomeRadius() < 12).size(); // not those an officer called since, who stray that far
				boolean full = false, silent = false;
				for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-14, -14, -14), origin.offset(14, 52, 14))) {
					var state = home.getBlockState(pos);
					if (state.is(com.mcumod.phases.story.world.StoryBlocks.TRANSMITTER)) silent = state.getValue(com.mcumod.phases.story.world.TransmitterBlock.SILENT);
					if (home.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity chest && chest.getLootTable() != null) full = true;
				}
				var skull = home.getEntitiesOfClass(com.mcumod.phases.story.entity.StoryBoss.class, box, net.minecraft.world.entity.Entity::isAlive);
				DuoScenes.signal(w[0], men + " " + (full ? "full" : "empty") + " " + (silent ? "silent" : "on") + " " + (skull.isEmpty() ? 0 : Math.round(skull.getFirst().getMaxHealth())));
			}
			case "invade" -> {
				// invade <signal> start|slay|close|tell: an invasion above the machine at 0 -30 0
				String[] w = words[1].split(" ");
				BlockPos device = new BlockPos(0, -30, 0);
				ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony");
				switch (w[1]) {
					case "start" -> com.mcumod.phases.invasion.Invasions.start(home, device);
					case "close" -> com.mcumod.phases.invasion.Invasions.close(home, device, tony);
					case "slay" -> {
						for (var e : home.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.Mob.class), com.mcumod.phases.invasion.entity.Invader::isOne)) {
							e.damageCooldownTime = 0;
							e.hurtServer(home, home.damageSources().playerAttack(tony), 5000);
						}
					}
					default -> { }
				}
				var state = home.getAttached(com.mcumod.phases.invasion.InvasionModule.INVASION);
				int there = home.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.LivingEntity.class), com.mcumod.phases.invasion.entity.Invader::isOne).size();
				DuoScenes.signal(w[0], state == null ? "none 0 0 0 " + there : state.stage() + " " + state.wave() + " " + state.toCome().size() + " " + state.alive().size() + " " + there
						+ " " + state.size());
			}
			case "rise" -> {
				// rise <signal> slay|mind|tell: the uprising there is, its drones struck down by Tony, or only the one Ultron is in by Steve
				String[] w = words[1].split(" ");
				boolean mind = w[1].equals("mind");
				ServerPlayer by = server.getPlayerList().getPlayerByName(mind ? "Steve" : "Tony");
				var all = net.minecraft.world.level.entity.EntityTypeTest.<net.minecraft.world.entity.Entity, com.mcumod.phases.ultron.entity.UltronDrone>forClass(com.mcumod.phases.ultron.entity.UltronDrone.class);
				if (!w[1].equals("tell")) for (var e : home.getEntities(all, e -> e.isAlive() && (!mind || e.isHost()))) {
					e.damageCooldownTime = 0;
					e.hurtServer(home, home.damageSources().playerAttack(by), 5000);
				}
				var state = home.getAttached(com.mcumod.phases.ultron.UltronModule.UPRISING);
				DuoScenes.signal(w[0], (state == null ? "none 0" : state.stage() + " " + state.wave()) + " " + home.getEntities(all, net.minecraft.world.entity.Entity::isAlive).size());
			}
			case "loop" -> {
				// loop <signal> enter|tell|at <clock> <weary> <loops>|knot <player>|circle <player>|leave <player>: the one Dormammu is caught in
				String[] w = words[1].split(" ");
				ServerLevel dark = server.getLevel(com.mcumod.phases.dormammu.dark.DarkDimension.KEY);
				ServerPlayer who = w.length == 3 ? server.getPlayerList().getPlayerByName(w[2]) : null;
				switch (w[1]) {
					case "enter" -> java.util.List.copyOf(server.getPlayerList().getPlayers()).forEach(com.mcumod.phases.dormammu.dark.DarkDimension::enter);
					case "at" -> com.mcumod.phases.dormammu.TimeLoop.hasten(Integer.parseInt(w[2]), Integer.parseInt(w[3]), Integer.parseInt(w[4]));
					case "knot" -> {
						var now = com.mcumod.phases.dormammu.TimeLoop.state(dark);
						com.mcumod.phases.dormammu.TimeLoop.hasten(com.mcumod.phases.dormammu.LoopRules.shows(0) + 2, now.weary(), now.loops());
						double[] at = com.mcumod.phases.dormammu.LoopRules.node(now.seed(), 0);
						who.teleportTo(at[0] + 0.5, com.mcumod.phases.dormammu.dark.DarkPlan.FLOOR, at[1] + 0.5);
					}
					case "circle" -> who.teleportTo(0.5, com.mcumod.phases.dormammu.dark.DarkPlan.FLOOR, 0.5);
					case "leave" -> com.mcumod.phases.dormammu.dark.DarkDimension.leave(who);
					default -> { }
				}
				var state = com.mcumod.phases.dormammu.TimeLoop.state(dark);
				StringBuilder said = new StringBuilder(state == null ? "none 0" : state.phase() + " " + state.loops());
				for (var item : new net.minecraft.world.item.Item[]{net.minecraft.world.item.Items.DIAMOND, com.mcumod.phases.dormammu.DormammuItems.BOOK}) for (String name : new String[]{"Tony", "Steve"}) {
					ServerPlayer p = server.getPlayerList().getPlayerByName(name);
					said.append(' ').append(p == null ? -1 : p.getInventory().countItem(item));
				}
				DuoScenes.signal(w[0], said.toString());
			}
			case "ragnarok" -> {
				// ragnarok <signal> talk|horn|slay|throw|half|end|tell: what goes on in Asgard; Tony strikes and speaks, Steve throws his shield
				String[] w = words[1].split(" ");
				ServerLevel asgard = server.getLevel(com.mcumod.phases.phase3.asgard.Asgard.KEY);
				ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony"), steve = server.getPlayerList().getPlayerByName("Steve");
				var blow = home.damageSources().playerAttack(tony);
				var dead = asgard.getEntities(net.minecraft.world.level.entity.EntityTypeTest.<net.minecraft.world.entity.Entity, com.mcumod.phases.hela.entity.DeadOne>forClass(com.mcumod.phases.hela.entity.DeadOne.class), net.minecraft.world.entity.Entity::isAlive);
				var she = asgard.getEntities(com.mcumod.phases.hela.entity.HelaEntities.HELA, net.minecraft.world.entity.Entity::isAlive).stream().findFirst().orElse(null);
				switch (w[1]) {
					case "talk", "horn" -> {
						tony.setShiftKeyDown(w[1].equals("horn"));
						asgard.getEntities(com.mcumod.phases.phase3.entity.Phase3Entities.ASGARDIAN, a -> a.role() == com.mcumod.phases.phase3.entity.Asgardian.Role.HEIMDALL).getFirst()
								.interact(tony, InteractionHand.MAIN_HAND, tony.position());
						tony.setShiftKeyDown(false);
					}
					case "slay" -> {
						dead.forEach(one -> {
							one.damageCooldownTime = 0;
							for (int i = 0; i < 4 && one.isAlive(); i++) one.hurtServer(asgard, blow, 5000);
						});
						asgard.getEntities(com.mcumod.phases.hela.entity.HelaEntities.FENRIS, net.minecraft.world.entity.Entity::isAlive).forEach(one -> {
							one.setHealth(3); // he takes only so much at a time, and nothing as long as he has not risen
							one.damageCooldownTime = 0;
							one.hurtServer(asgard, blow, 10);
						});
					}
					case "throw" -> {
						ItemStack shield = steve.getMainHandItem();
						if (she != null && shield.is(Phase1Items.VIBRANIUM_SHIELD)) {
							var to = she.getBoundingBox().getCenter().subtract(steve.getEyePosition());
							var flying = new com.mcumod.phases.phase1.entity.ThrownShield(asgard, steve, shield.copy());
							flying.configure(4, 1);
							flying.shoot(to.x, to.y, to.z, 1.6f, 0);
							steve.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
							asgard.addFreshEntity(flying);
						}
					}
					case "half", "end" -> {
						she.damageCooldownTime = 0;
						she.setHealth(w[1].equals("end") ? 3 : she.getMaxHealth() * 0.5f + 2);
						she.hurtServer(asgard, blow, 12);
					}
					default -> { }
				}
				int shields = 0;
				for (ServerPlayer p : server.getPlayerList().getPlayers()) {
					shields += p.getInventory().countItem(Phase1Items.VIBRANIUM_SHIELD);
					for (ItemStack kept : com.mcumod.phases.hela.KeptWeapons.of(p)) if (kept.is(Phase1Items.VIBRANIUM_SHIELD)) shields++;
				}
				for (var e : asgard.getAllEntities()) {
					if (e.isRemoved()) continue;
					if (e instanceof net.minecraft.world.entity.item.ItemEntity lying && lying.getItem().is(Phase1Items.VIBRANIUM_SHIELD)) shields++;
					if (e instanceof com.mcumod.phases.phase1.entity.ThrownShield) shields++;
				}
				var state = asgard.getAttached(com.mcumod.phases.hela.HelaModule.RAGNAROK);
				DuoScenes.signal(w[0], (state == null ? "none 0" : state.stage() + " " + state.wave()) + " " + dead.size() + " 0 " + shields);
			}
			case "city" -> {
				// city <signal> build|talk <who> <player>|off <player>|tell: the hidden city whose plaza is at 0 -31 0
				String[] w = words[1].split(" ");
				BlockPos middle = new BlockPos(0, -31, 0);
				if (w[1].equals("build")) com.mcumod.phases.wakanda.WakandaCities.build(home, middle);
				var all = home.getEntitiesOfClass(com.mcumod.phases.wakanda.entity.Wakandan.class, new net.minecraft.world.phys.AABB(middle).inflate(100), one -> one.isAlive());
				if (w[1].equals("talk")) for (var one : all) if (net.minecraft.world.entity.EntityType.getKey(one.getType()).getPath().equals(w[2])) {
					one.interact(server.getPlayerList().getPlayerByName(w[3]), InteractionHand.MAIN_HAND, one.position());
				}
				BlockPos generator = middle.offset(-36, 2, 0);
				if (w[1].equals("off")) {
					com.mcumod.phases.wakanda.block.DomeGeneratorBlock.turn(home, generator, false);
					com.mcumod.phases.wakanda.Grudges.blame(server.getPlayerList().getPlayerByName(w[2]), "generator");
				}
				if (w[1].equals("on")) com.mcumod.phases.wakanda.block.DomeGeneratorBlock.turn(home, generator, true);
				StringBuilder said = new StringBuilder().append(all.size());
				for (String name : new String[]{"Tony", "Steve"}) {
					ServerPlayer p = server.getPlayerList().getPlayerByName(name);
					if (p == null) continue;
					said.append(' ').append(all.stream().filter(one -> one.getTarget() == p).count()).append(' ').append(com.mcumod.phases.wakanda.Ritual.isFighting(p));
				}
				DuoScenes.signal(w[0], said.toString());
			}
			case "siege" -> {
				// siege <signal> build|talk <who>|ask <who>|slay|giant <who>|lance <who>|tell: the Outriders at the hidden city whose plaza is at 0 -31 0, on a plain
				String[] w = words[1].split(" ");
				BlockPos middle = new BlockPos(0, -31, 0);
				ServerPlayer who = w.length > 2 ? server.getPlayerList().getPlayerByName(w[2]) : server.getPlayerList().getPlayers().getFirst();
				if (w[1].equals("build")) {
					com.mcumod.phases.wakanda.WakandaCities.build(home, middle);
					for (int x = -90; x <= 90; x++) for (int z = -40; z <= 124; z++) {
						BlockPos at = new BlockPos(x, -31, z);
						if (Math.hypot(x, z) > 50 && home.isLoaded(at) && home.getBlockState(at).isAir() && home.getBlockState(at.above()).isAir()) home.setBlock(at, net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
					}
				}
				var people = home.getEntitiesOfClass(com.mcumod.phases.wakanda.entity.Wakandan.class, new net.minecraft.world.phys.AABB(middle).inflate(130), one -> one.isAlive());
				if (w[1].equals("talk") || w[1].equals("ask")) for (var one : people) if (one.getType() == com.mcumod.phases.wakanda.entity.WakandaEntities.TCHALLA) {
					who.setShiftKeyDown(w[1].equals("ask"));
					one.interact(who, InteractionHand.MAIN_HAND, one.position());
					who.setShiftKeyDown(false);
				}
				var blow = home.damageSources().playerAttack(who);
				if (w[1].equals("slay")) home.getEntities(com.mcumod.phases.outriders.entity.OutriderEntities.OUTRIDER, net.minecraft.world.entity.Entity::isAlive).stream().limit(8).toList().forEach(one -> {
					one.damageCooldownTime = 0;
					one.hurtServer(home, blow, 500);
				});
				if (w[1].equals("giant") || w[1].equals("lance")) home.getEntities(net.minecraft.world.level.entity.EntityTypeTest.<net.minecraft.world.entity.Entity, com.mcumod.phases.outriders.entity.Lieutenant>forClass(com.mcumod.phases.outriders.entity.Lieutenant.class),
						one -> one.isAlive() && one instanceof com.mcumod.phases.outriders.entity.CullObsidian == w[1].equals("giant")).forEach(one -> {
					one.damageCooldownTime = 0;
					one.setHealth(Math.min(one.getHealth(), 3));
					one.hurtServer(home, blow, 12);
				});
				var state = home.getAttached(com.mcumod.phases.outriders.OutriderModule.ASSAULT);
				var city = com.mcumod.phases.wakanda.WakandaCities.all(home).getFirst();
				var dome = com.mcumod.core.energy.EnergyDomes.of(home, city.generator());
				DuoScenes.signal(w[0], (state == null ? "none 0 0 0" : state.stage() + " " + state.wave() + " " + state.size() + " " + state.toCome()) + " "
						+ home.getEntities(com.mcumod.phases.outriders.entity.OutriderEntities.OUTRIDER, net.minecraft.world.entity.Entity::isAlive).size() + " " + people.size() + " " + com.mcumod.phases.wakanda.WakandaCities.posts(home, city)
						+ " " + (dome == null ? -1 : Math.round(dome.reserve().left(dome.rules(), home.getGameTime()) * 100)));
			}
			case "breach" -> {
				// breach <signal> build|touch <who>|dry|gold|tell: the machine that leads to another universe
				String[] w = words[1].split(" ");
				BlockPos at = new BlockPos(60, -60, -10);
				if (w[1].equals("build")) {
					home.setBlockAndUpdate(at, com.mcumod.phases.multiverse.MultiverseModule.BREACHER.defaultBlockState());
					((com.mcumod.phases.multiverse.BreacherBlockEntity) home.getBlockEntity(at)).power().amount = com.mcumod.phases.multiverse.BreacherRules.CAPACITY;
				}
				if (w[1].equals("touch")) home.getBlockState(at).useWithoutItem(home, server.getPlayerList().getPlayerByName(w[2]), new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.NORTH, at, false));
				var machine = (com.mcumod.phases.multiverse.BreacherBlockEntity) home.getBlockEntity(at);
				if (w[1].equals("dry")) machine.power().amount = 0;
				if (w[1].equals("tell") && machine.isOpen()) machine.power().amount = com.mcumod.phases.multiverse.BreacherRules.CAPACITY; // however long the story takes
				BlockPos gold = new BlockPos(70, -60, -30);
				ServerLevel second = server.getLevel(com.mcumod.phases.multiverse.Universes.in(net.minecraft.world.level.Level.OVERWORLD, 1));
				DuoScenes.signal(w[0], w[1].equals("gold") ? home.getBlockState(gold).is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK) + " " + (second != null && second.getBlockState(gold).is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK)) : "" + machine.isOpen());
			}
			case "square" -> {
				// square <signal> touch <who>|blow <who> <amount>|to <part>|tell: Thanos, on the round square of Titan
				String[] w = words[1].split(" ");
				var titan = server.getLevel(com.mcumod.phases.phase3.titan.Titan.KEY);
				ServerPlayer who = w.length > 2 ? server.getPlayerList().getPlayerByName(w[2]) : null;
				if (w[1].equals("stone")) who.getInventory().setItem(5, new ItemStack(com.mcumod.phases.phase2.item.Phase2Items.SPACE_STONE));
				if (w[1].equals("touch")) com.mcumod.phases.thanos.ThanosModule.touch(who);
				var he = titan.getEntities(com.mcumod.phases.thanos.entity.ThanosEntities.THANOS, net.minecraft.world.entity.Entity::isAlive).stream().findFirst().orElse(null);
				boolean felt = false;
				if (w[1].equals("blow") && he != null) {
					he.damageCooldownTime = 0;
					felt = he.hurtServer(titan, titan.damageSources().playerAttack(who), Float.parseFloat(w[3]));
				}
				DuoScenes.signal(w[0], he == null ? "none 0 0 0" : he.action() + " " + he.phase() + " " + Math.round(he.getHealth()) + " " + Math.round(he.getMaxHealth())
						+ (who == null ? "" : " felt=" + felt + " he=" + he.position() + " who=" + who.position() + "@" + who.level().dimension().identifier() + " health=" + who.getHealth() + " tick=" + titan.getGameTime()));
			}
			case "aether" -> {
				// aether <signal> tell|draw|end <who>: Malekith as the server has him; that one strikes him, down to where he takes the Aether, or to his end
				String[] w = words[1].split(" ");
				ServerLevel dark = server.getLevel(com.mcumod.phases.phase3.svartalfheim.Svartalfheim.KEY);
				ServerPlayer who = server.getPlayerList().getPlayerByName(w[2]);
				var he = dark.getEntities(com.mcumod.phases.phase3.svartalfheim.SvartalfEntities.MALEKITH, net.minecraft.world.entity.Entity::isAlive).stream().findFirst().orElse(null);
				if (he != null && !w[1].equals("tell")) {
					float left = w[1].equals("end") ? 3 : he.getMaxHealth() * (float) com.mcumod.phases.phase3.svartalfheim.MalekithRules.DRAWS + 2;
					if (he.getHealth() > left) he.setHealth(left);
					he.damageCooldownTime = 0;
					he.hurtServer(dark, dark.damageSources().playerAttack(who), 12);
				}
				var challenge = server.getAdvancements().get(com.mcumod.McuMod.id("malekith"));
				var altar = dark.getBlockState(com.mcumod.phases.phase3.svartalfheim.Aether.ALTAR);
				int orbs = who.getInventory().countItem(Phase2Items.CONTAINMENT_ORB), taken = 0;
				for (ItemStack kept : com.mcumod.phases.hela.KeptWeapons.of(who)) if (kept.is(Phase2Items.CONTAINMENT_ORB)) orbs++;
				for (ServerPlayer p : server.getPlayerList().getPlayers()) taken += p.getInventory().countItem(Phase2Items.AETHER_VESSEL) + p.getInventory().countItem(Phase2Items.REALITY_STONE);
				boolean there = he != null && he.isAlive();
				DuoScenes.signal(w[0], com.mcumod.phases.phase3.svartalfheim.AetherWatch.isActive(dark) + " " + (there ? he.action() + " " + Math.round(he.getHealth()) + " " + Math.round(he.getMaxHealth()) + " " + he.hasAether() : "-1 0 0 false")
						+ " " + altar.getValue(com.mcumod.phases.phase3.svartalfheim.AetherAltarBlock.FULL) + " " + com.mcumod.phases.phase2.stone.UniqueStones.isFound(server.overworld(), com.mcumod.phases.phase2.stone.InfinityStone.REALITY)
						+ " " + dark.getEntities(com.mcumod.phases.phase3.svartalfheim.SvartalfEntities.DARK_ELF, net.minecraft.world.entity.Entity::isAlive).size() + " " + who.getAdvancements().getOrStartProgress(challenge).isDone() + " " + orbs + " " + taken);
			}
			case "dome" -> {
				// dome <signal> put|tell: the generator of Tony at 0 -60 0, with a reactor; what the server knows of it
				String[] w = words[1].split(" ");
				BlockPos at = new BlockPos(0, -60, 0);
				ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony");
				if (w[1].equals("put")) {
					var state = com.mcumod.phases.wakanda.dome.BaseDomes.GENERATOR.defaultBlockState();
					home.setBlock(at, state, 3);
					state.getBlock().setPlacedBy(home, at, state, tony, ItemStack.EMPTY);
					ItemStack reactor = new ItemStack(Phase1Items.ARC_REACTOR_NANOTECH);
					tony.setItemInHand(InteractionHand.MAIN_HAND, reactor);
					state.useItemOn(reactor, home, tony, InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false));
				}
				var dome = com.mcumod.core.energy.EnergyDomes.of(home, at);
				boolean there = home.getBlockState(at).is(com.mcumod.phases.wakanda.dome.BaseDomes.GENERATOR);
				String friends = home.getBlockEntity(at) == null ? "" : home.getBlockEntity(at).saveCustomOnly(home.registryAccess()).toString();
				DuoScenes.signal(w[0], there + " " + (dome != null && dome.up(home.getGameTime())) + " " + (dome == null ? 0 : (int) dome.radius()) + " " + friends.contains("Steve"));
			}
			case "jarvis" -> {
				// jarvis <signal> put|tell: the server of Tony at 0 -60 0, with current, a relay, its lamp and a speaker far to the east; what became of them
				String[] w = words[1].split(" ");
				BlockPos at = new BlockPos(0, -60, 0), relay = new BlockPos(3, -60, 1);
				if (w[1].equals("put")) {
					var state = com.mcumod.phases.stark.StarkBlocks.JARVIS_SERVER.defaultBlockState().setValue(com.mcumod.phases.stark.jarvis.JarvisServerBlock.FACING, net.minecraft.core.Direction.SOUTH);
					home.setBlockAndUpdate(at, state);
					state.getBlock().setPlacedBy(home, at, state, server.getPlayerList().getPlayerByName("Tony"), ItemStack.EMPTY);
				}
				String now = "none 0 none false";
				if (home.getBlockEntity(at) instanceof com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity base && home.getBlockEntity(relay) instanceof com.mcumod.phases.stark.jarvis.JarvisRelayBlockEntity one) {
					now = base.state() + " " + one.signal().strength() + " " + (one.name().isEmpty() ? "none" : one.name()) + " " + base.friends().stream().anyMatch(friend -> friend.name().equals("Steve"));
				}
				DuoScenes.signal(w[0], now);
			}
			case "disguise" -> {
				// disguise <player> <name>|none: in the body of Vision, with the looks of somebody who does not play here
				String[] w = words[1].split(" ");
				ServerPlayer one = server.getPlayerList().getPlayerByName(w[0]);
				if (w[1].equals("none")) one.removeAttached(McuAttachments.SYNTHETIC);
				else {
					one.setAttached(McuAttachments.SYNTHETIC, com.mcumod.core.progression.SyntheticBody.VISION);
					com.mcumod.phases.phase2.synth.Disguise.wear(one, new com.mojang.authlib.GameProfile(new java.util.UUID(7, 7), w[1]));
				}
			}
			case "station" -> {
				// station put|<signal>: Tony's, with a Mark 43; then what is in it, on its way, standing somewhere, and the fewest and the most parts since
				if (words[1].equals("put")) {
					ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony");
					kit(tony, "none");
					HeroPowers.grantPath(tony, "iron_man");
					HeroScenes.maxOut(tony, "iron_man");
					var state = com.mcumod.phases.stark.StarkBlocks.STATION.defaultBlockState();
					home.setBlockAndUpdate(STATION, state);
					state.getBlock().setPlacedBy(home, STATION, state, tony, ItemStack.EMPTY);
					List<ItemStack> pieces = new ArrayList<>();
					for (SuitPiece piece : SuitPiece.values()) pieces.add(StationScenes.marked(home, Phase2Suits.MARK_43, piece, 100_000));
					((com.mcumod.phases.stark.station.SuitStationBlockEntity) home.getBlockEntity(STATION)).accept(tony.getUUID(), pieces);
					net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> {
						int[] now = station(home);
						least = Math.min(least, now[0] + now[1] + now[2]);
						most = Math.max(most, now[0] + now[1] + now[2]);
					});
				} else {
					int[] now = station(home);
					DuoScenes.signal(words[1], now[0] + " " + now[1] + " " + now[2] + " " + least + " " + most);
				}
			}
			case "podstation" -> {
				// podstation put|<signal>: Tony's, with a Mark VII; then the fewest and the most pieces since, how many are in it, and what it does
				if (words[1].equals("put")) {
					ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony");
					kit(tony, "none");
					PodStationScenes.give(tony, new BlockPos(60, -60, -12));
				} else DuoScenes.signal(words[1], PodStationScenes.count(server));
			}
			case "boost" -> {
				// boost put|nanites|<signal>: a Mark III for Tony, or a Mark 85; then the energy he has left
				ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony");
				if (words[1].equals("put") || words[1].equals("nanites")) {
					kit(tony, "none");
					HeroPowers.grantPath(tony, "iron_man");
					if (words[1].equals("nanites")) tony.setAttached(com.mcumod.core.attachment.McuAttachments.ARC_REACTOR, com.mcumod.core.progression.ArcReactor.NANOTECH.ordinal());
					HeroScenes.dress(tony, words[1].equals("put") ? Phase1Suits.MARK_III : com.mcumod.phases.phase3.item.Phase3Suits.MARK_85);
				} else DuoScenes.signal(words[1], "" + com.mcumod.core.abilities.PlayerCaster.resources(tony).get(com.mcumod.core.abilities.ResourceType.ARC_ENERGY));
			}
			case "ring" -> {
				// ring put|<signal>: with a Mark III, for Tony; then what is in it, what he wears of it, and the fewest and the most pieces while he was there
				BlockPos at = new BlockPos(60, -61, 0);
				if (words[1].equals("put")) {
					ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony");
					kit(tony, "none");
					HeroPowers.grantPath(tony, "iron_man");
					com.mcumod.phases.stark.platform.FloorItem.set(com.mcumod.phases.stark.platform.FloorPlan.RING, home, at, net.minecraft.core.Direction.SOUTH);
					var ring = (com.mcumod.phases.stark.platform.SuitRingBlockEntity) home.getBlockEntity(at);
					for (SuitPiece piece : SuitPiece.values()) ring.hang(new ItemStack(Phase1Items.piece(Phase1Suits.MARK_III, piece)));
					TestPower.fill(home, at);
					least = most = 4;
					net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> {
						if (s.getPlayerList().getPlayerByName("Tony") == null) return;
						int[] now = platform(home, at);
						least = Math.min(least, now[0] + now[1]);
						most = Math.max(most, now[0] + now[1]);
					});
				} else {
					int[] now = platform(home, at);
					DuoScenes.signal(words[1], now[0] + " " + now[1] + " " + least + " " + most);
				}
			}
			case "platform" -> {
				// platform put|<signal>: with a Mark III, for Tony; then what is in it, what he wears of it, and the fewest and the most pieces while he was there
				BlockPos at = new BlockPos(60, -61, 0);
				if (words[1].equals("put")) {
					ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony");
					kit(tony, "none");
					HeroPowers.grantPath(tony, "iron_man");
					com.mcumod.phases.stark.platform.FloorItem.set(com.mcumod.phases.stark.platform.FloorPlan.PLATFORM, home, at, net.minecraft.core.Direction.NORTH);
					var platform = (com.mcumod.phases.stark.platform.SuitPlatformBlockEntity) home.getBlockEntity(at);
					for (SuitPiece piece : SuitPiece.values()) platform.hang(new ItemStack(Phase1Items.piece(Phase1Suits.MARK_III, piece)));
					TestPower.fill(home, at);
					least = most = 4;
					net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> {
						if (s.getPlayerList().getPlayerByName("Tony") == null) return;
						int[] now = platform(home, at);
						least = Math.min(least, now[0] + now[1]);
						most = Math.max(most, now[0] + now[1]);
					});
				} else {
					int[] now = platform(home, at);
					DuoScenes.signal(words[1], now[0] + " " + now[1] + " " + least + " " + most);
				}
			}
			case "line" -> {
				// line put|hurry|<signal>: Tony's, with a Mark III in its chest and current; the piece it is at is nearly done; then the pieces there are, and the fewest and the most things there were, a piece being worth what it is made of
				BlockPos at = new BlockPos(60, -60, 0);
				var suit = Phase1Suits.MARK_III;
				if (words[1].equals("put")) {
					ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony");
					kit(tony, "none");
					HeroPowers.grantPath(tony, "iron_man");
					com.mcumod.phases.stark.line.ProductionLineItem.set(home, at, net.minecraft.core.Direction.SOUTH, tony);
					TestPower.fill(home, at);
					home.setBlockAndUpdate(at.north(), net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
					for (SuitPiece piece : SuitPiece.values()) LineScenes.fill(home, at.north(), suit, piece);
					least = most = LineScenes.sum(home, at, suit);
					net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> {
						if (home.getBlockEntity(at) instanceof com.mcumod.phases.stark.line.ProductionLineBlockEntity) TestPower.fill(home, at);
						if (s.getPlayerList().getPlayerByName("Tony") == null) return; // what he has taken is with him
						int now = LineScenes.sum(home, at, suit);
						least = Math.min(least, now);
						most = Math.max(most, now);
					});
				} else if (words[1].equals("hurry")) {
					var line = (com.mcumod.phases.stark.line.ProductionLineBlockEntity) home.getBlockEntity(at);
					TestPower.fill(home, at);
					LineScenes.hurry(line);
				} else {
					DuoScenes.signal(words[1], LineScenes.pieces(home, at) + " " + least + " " + most);
				}
			}
			case "guard" -> {
				// guard put|<signal>: Tony's station, with a Mark 46; then as for the station, what Steve wears of it, its charge, and whether he gained anything
				ServerPlayer steve = server.getPlayerList().getPlayerByName("Steve");
				if (words[1].equals("put")) {
					act(server, "station put");
					var station = (com.mcumod.phases.stark.station.SuitStationBlockEntity) home.getBlockEntity(STATION);
					for (com.mcumod.core.suit.SuitPart part : com.mcumod.core.suit.SuitPart.values()) while (!station.release(part).isEmpty()) ;
					List<ItemStack> pieces = new ArrayList<>();
					for (SuitPiece piece : SuitPiece.values()) pieces.add(StationScenes.marked(home, com.mcumod.phases.phase3.item.Phase3Suits.MARK_46, piece, 180_000));
					ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony");
					station.accept(tony.getUUID(), pieces);
					com.mcumod.phases.phase2.gear.Gear.set(tony, com.mcumod.phases.phase2.gear.GearSlot.FACE, new ItemStack(Phase1Items.piece(com.mcumod.phases.phase3.item.Phase3Suits.SMART_GLASSES, SuitPiece.HELMET)));
					kit(steve, "none");
					steve.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE));
				} else {
					int[] now = station(home);
					int worn = 0;
					if (steve != null) for (SuitPiece piece : SuitPiece.values()) worn += StationScenes.one(steve.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)));
					boolean gained = steve != null && (HeroPowers.has(steve, "iron_man") || HeroPowers.progress(steve).xp("iron_man") > 0);
					boolean own = steve != null && steve.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE);
					DuoScenes.signal(words[1], now[0] + " " + now[1] + " " + now[2] + " " + least + " " + most + " " + worn + " "
							+ (steve == null ? 0 : com.mcumod.phases.stark.SuitCharge.get(com.mcumod.phases.stark.ward.Lent.battery(steve))) + " " + (gained ? 1 : 0) + " " + (own ? 1 : 0));
				}
			}
			case "stones" -> {
				// stones wear <stone>: on Tony's hand, nothing on Steve, both well; stones dome on|off: over Steve; stones <signal>: health of Steve in hundredths, where he is, how large Tony is, the most health Steve may have, how long he is still slowed, health of Tony
				ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony"), steve = server.getPlayerList().getPlayerByName("Steve");
				String[] w = words[1].split(" ");
				BlockPos source = new BlockPos(60, -60, -6);
				if (w[0].equals("wear")) {
					for (ServerPlayer one : List.of(tony, steve)) {
						kit(one, "none");
						one.getInventory().clearContent();
						one.removeAllEffects();
						one.setHealth(one.getMaxHealth());
						one.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY);
						one.setAttached(McuAttachments.RESOURCES, one.getAttachedOrCreate(McuAttachments.RESOURCES).add(com.mcumod.phases.phase2.ability.StoneAbilities.OVERLOAD, -100f));
					}
					tony.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, com.mcumod.phases.phase2.stone.InfinityGauntletItem.put(new ItemStack(com.mcumod.phases.phase2.item.Phase2Items.INFINITY_GAUNTLET),
							new com.mcumod.phases.phase2.stone.GauntletStones(com.mcumod.phases.phase2.stone.GauntletStones.ALL, com.mcumod.phases.phase2.stone.InfinityStone.valueOf(w[1]).ordinal())));
				} else if (w[0].equals("dome")) {
					var rules = new com.mcumod.core.energy.EnergyReserve.Rules(1000, 1, 20, 0.5f);
					long now = home.getGameTime();
					if (w[1].equals("off")) com.mcumod.core.energy.EnergyDomes.remove(home, source);
					// Over both: the one who sends him away is a guest there.
					else com.mcumod.core.energy.EnergyDomes.raise(home, new com.mcumod.core.energy.EnergyDome(source, net.minecraft.world.phys.Vec3.atCenterOf(source), 14, 0, -60, com.mcumod.core.energy.EnergyDome.BLUE_VIOLET, rules,
							com.mcumod.core.energy.EnergyReserve.full(rules, now), true, now - 200));
				} else DuoScenes.signal(w[0], Math.round(steve.getHealth() * 100) + " " + Math.round(steve.getX()) + " " + Math.round(steve.getZ()) + " " + Math.round(tony.getScale() * 100) + " " + Math.round(steve.getMaxHealth() * 100)
						+ " " + (steve.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS) ? steve.getEffect(net.minecraft.world.effect.MobEffects.SLOWNESS).getDuration() : 0) + " " + Math.round(tony.getHealth() * 100));
			}
			case "gift" -> {
				// gift put: Tony's station with a Mark 46, and he can call; gift nano: a Mark 85 with a stone, in its housing, on him; gift <signal>: what Steve wears, has and may do, and what Tony has left
				ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony"), steve = server.getPlayerList().getPlayerByName("Steve");
				if (words[1].equals("put") || words[1].equals("nano")) {
					for (ServerPlayer one : List.of(tony, steve)) {
						kit(one, "none");
						one.getInventory().clearContent();
						for (SuitPiece piece : SuitPiece.values()) one.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
					}
					for (var suit : home.getEntities(com.mcumod.phases.phase2.entity.Phase2Entities.SUIT_SENTRY, s -> true)) suit.discard();
					if (words[1].equals("put")) {
						act(server, "guard put");
						com.mcumod.phases.phase2.gear.Gear.set(tony, com.mcumod.phases.phase2.gear.GearSlot.FACE, ItemStack.EMPTY);
						steve.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY);
					} else {
						var suit = com.mcumod.phases.phase3.item.Phase3Suits.MARK_85;
						List<ItemStack> pieces = new ArrayList<>();
						for (SuitPiece piece : SuitPiece.values()) pieces.add(new ItemStack(Phase1Items.piece(suit, piece)));
						for (ItemStack piece : pieces) if (com.mcumod.phases.phase1.item.SuitParts.holds(piece, suit, com.mcumod.core.suit.SuitPart.TORSO))
							com.mcumod.phases.phase2.stone.InfinityGauntletItem.put(piece, com.mcumod.phases.phase2.stone.GauntletStones.EMPTY.with(0));
						ItemStack housing = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.stream().filter(i -> i instanceof com.mcumod.phases.phase2.item.SuitCarrierItem c && c.suit() == suit).findFirst().orElseThrow());
						com.mcumod.phases.phase2.item.SuitCarrierItem.setContents(tony, housing, pieces);
						tony.getInventory().setItem(3, housing);
					}
					HeroPowers.grantPath(tony, "iron_man");
					HeroScenes.maxOut(tony, "iron_man");
				} else {
					int worn = 0, mine = 0, carriers = 0;
					for (SuitPiece piece : SuitPiece.values()) {
						ItemStack on = steve.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
						if (on.getItem() instanceof com.mcumod.phases.phase1.item.MarkSuitPieceItem) worn++;
						if (com.mcumod.phases.stark.ward.Gifts.isFor(on, steve)) mine++;
					}
					for (ServerPlayer one : List.of(tony, steve)) for (int i = 0; i < one.getInventory().getContainerSize(); i++) if (one.getInventory().getItem(i).getItem() instanceof com.mcumod.phases.phase2.item.SuitCarrierItem) carriers += one == tony ? 1 : 100;
					int his = home.getEntities(com.mcumod.phases.phase2.entity.Phase2Entities.SUIT_SENTRY, s -> s.belongsTo(steve)).size(), tonys = home.getEntities(com.mcumod.phases.phase2.entity.Phase2Entities.SUIT_SENTRY, s -> s.belongsTo(tony)).size();
					boolean racked = home.getBlockEntity(STATION) instanceof com.mcumod.phases.stark.station.SuitStationBlockEntity station && station.isWhole();
					int stones = 0;
					for (int i = 0; i < tony.getInventory().getContainerSize(); i++) if (tony.getInventory().getItem(i).is(com.mcumod.phases.phase2.stone.InfinityStone.values()[0].bare())) stones += tony.getInventory().getItem(i).getCount();
					DuoScenes.signal(words[1], worn + " " + mine + " " + his + " " + tonys + " " + (racked ? 1 : 0) + " " + (HeroPowers.has(steve, "iron_man") ? 1 : 0) + " " + HeroPowers.progress(steve).xp("iron_man") + " "
							+ (HeroPowers.profile(steve).ironMan() ? 1 : 0) + " " + carriers + " " + stones + " " + com.mcumod.phases.stark.SuitCharge.get(steve.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)));
				}
			}
			case "reactor" -> {
				// reactor tony|lend <which>: in the suit he wears, with none in his chest any more, or in the one of his station; reactor charge <n>: of the suit lent to Steve
				String[] w = words[1].split(" ");
				ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony"), steve = server.getPlayerList().getPlayerByName("Steve");
				if (w[0].equals("charge")) {
					com.mcumod.phases.stark.SuitCharge.set(com.mcumod.phases.stark.ward.Lent.battery(steve), Long.parseLong(w[1]));
					return;
				}
				var which = w[1].equals("none") ? null : com.mcumod.core.progression.ArcReactor.valueOf(w[1]);
				var chest = net.minecraft.world.entity.EquipmentSlot.CHEST;
				if (w[0].equals("tony")) {
					kit(tony, "none");
					HeroPowers.grantPath(tony, "iron_man");
					com.mcumod.phases.phase1.item.ArcReactorItem.uninstall(tony);
					HeroScenes.dress(tony, Phase2Suits.MARK_43);
					ItemStack worn = tony.getItemBySlot(chest).copy();
					com.mcumod.phases.stark.SuitReactor.set(worn, which);
					tony.setItemSlot(chest, worn);
				} else {
					if (home.getBlockEntity(STATION) == null) act(server, "guard put");
					var station = (com.mcumod.phases.stark.station.SuitStationBlockEntity) home.getBlockEntity(STATION);
					com.mcumod.phases.stark.ward.Wards.detach(steve, com.mcumod.phases.stark.ward.Wards.Why.QUIT);
					for (var suit : home.getEntities(com.mcumod.phases.phase2.entity.Phase2Entities.SUIT_SENTRY, s -> true)) suit.discard();
					for (com.mcumod.core.suit.SuitPart part : com.mcumod.core.suit.SuitPart.values()) while (!station.release(part).isEmpty()) ;
					List<ItemStack> pieces = new ArrayList<>();
					for (SuitPiece piece : SuitPiece.values()) pieces.add(StationScenes.marked(home, com.mcumod.phases.phase3.item.Phase3Suits.MARK_46, piece, 180_000));
					for (ItemStack piece : pieces) com.mcumod.phases.stark.SuitReactor.set(piece, which);
					station.accept(tony.getUUID(), pieces);
				}
			}
			case "later" -> ((net.minecraft.world.level.storage.ServerLevelData) home.getLevelData()).setGameTime(home.getGameTime() + Integer.parseInt(words[1])); // as if that long had gone by
			case "join" -> {
				// join <signal> <player> <side>: by their own choice, not as an operator says
				String[] w = words[1].split(" ");
				DuoScenes.signal(w[0], String.valueOf(com.mcumod.phases.side.Sides.join(server.getPlayerList().getPlayerByName(w[1]), com.mcumod.phases.side.Side.of(w[2]))));
			}
			case "troops" -> {
				// troops <signal>: how many of S.H.I.E.L.D., of HYDRA, how many are after Tony, after Steve, and what contracts brought besides
				ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony"), steve = server.getPlayerList().getPlayerByName("Steve");
				int[] n = new int[5];
				StringBuilder who = new StringBuilder();
				for (var e : home.getAllEntities()) {
					if (!e.isAlive()) continue;
					if (e instanceof com.mcumod.phases.story.entity.Trooper || e instanceof com.mcumod.phases.contract.entity.Crate || e instanceof com.mcumod.phases.contract.entity.FieldBeacon || e instanceof com.mcumod.phases.contract.entity.Captive)
						who.append(' ').append(e.typeHolder().unwrapKey().orElseThrow().identifier().getPath()).append('@').append(e.blockPosition().toShortString().replace(" ", ""));
					if (e instanceof com.mcumod.phases.contract.entity.Crate || e instanceof com.mcumod.phases.contract.entity.FieldBeacon || e instanceof com.mcumod.phases.contract.entity.Captive) n[4]++;
					else if (e instanceof com.mcumod.phases.story.entity.Trooper one) {
						n[one.side() == com.mcumod.phases.side.Side.HYDRA ? 1 : 0]++;
						if (one.getTarget() != null && one.getTarget() == tony) n[2]++;
						if (one.getTarget() != null && one.getTarget() == steve) n[3]++;
					}
				}
				com.mcumod.McuMod.LOGGER.info("[check] note: troops{}", who);
				DuoScenes.signal(words[1], n[0] + " " + n[1] + " " + n[2] + " " + n[3] + " " + n[4]);
			}
			case "crew" -> {
				// crew <signal> remember|left: those who are there for Tony's contract, and how many of them are left once it is over
				String[] w = words[1].split(" ");
				var job = com.mcumod.phases.contract.Contracts.of(server.getPlayerList().getPlayerByName("Tony"));
				if (w[1].equals("remember")) {
					CREW.clear();
					if (job != null) job.roster().people().forEach(one -> CREW.add(one.id()));
					DuoScenes.signal(w[0], String.valueOf(CREW.size()));
				} else DuoScenes.signal(w[0], String.valueOf(CREW.stream().filter(id -> home.getEntity(id) != null).count()));
			}
			case "foes" -> {
				// foes <signal> count|slay: those who are there against Tony's contract, struck down by him
				String[] w = words[1].split(" ");
				ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony");
				var job = com.mcumod.phases.contract.Contracts.of(tony);
				int foes = 0;
				if (job != null) for (var person : java.util.List.copyOf(job.roster().people())) {
					if (!(home.getEntity(person.id()) instanceof com.mcumod.phases.story.entity.Trooper one) || !one.isAlive() || one.side() == job.contract().side() || one.wasExperienceConsumed()) continue; // those who wait for the rivals are not after him
					foes++;
					if (w[1].equals("slay")) one.hurtServer(home, home.damageSources().playerAttack(tony), 1000);
				}
				DuoScenes.signal(w[0], String.valueOf(foes));
			}
			case "rivals" -> {
				// rivals met: each has been to see somebody of their own side who gives work
				com.mcumod.phases.contract.Contracts.met(server.getPlayerList().getPlayerByName("Tony"), "nick_fury");
				com.mcumod.phases.contract.Contracts.met(server.getPlayerList().getPlayerByName("Steve"), "zemo");
			}
			case "legion" -> {
				// legion put|<signal>: Tony goes the way of the legion, with eight suits in their stations; then LegionScenes.report
				if (words[1].equals("put")) {
					ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony");
					kit(tony, "none");
					kit(server.getPlayerList().getPlayerByName("Steve"), "none");
					HeroPowers.grantPath(tony, "iron_man");
					LegionScenes.lay(tony, -60);
					heal(tony);
				} else {
					DuoScenes.signal(words[1], LegionScenes.report(home));
				}
			}
			case "hangs" -> hangs = words[1]; // hangs <signal>: as soon as Steve is off the ground in a claw that can throw him
			case "low" -> DuoScenes.signal(words[1], Double.toString(low)); // low <signal>: how far off the ground Steve was held, at the lowest
			case "lost" -> { // lost <signal>: what blows have taken from Tony since the last time
				DuoScenes.signal(words[1], Float.toString(lost));
				lost = 0;
			}
			case "where" -> {
				StringBuilder all = new StringBuilder();
				for (ServerPlayer p : server.getPlayerList().getPlayers()) {
					all.append(p.getGameProfile().name()).append(' ').append(p.level().dimension().identifier()).append(' ')
							.append(p.getX()).append(' ').append(p.getY()).append(' ').append(p.getZ()).append('\n');
				}
				DuoScenes.signal(words[1], all.toString());
			}
			case "arrived" -> {
				// arrived <signal> <player>: whether the server knows that they are where it sent them
				String[] w = words[1].split(" ");
				ServerPlayer who = server.getPlayerList().getPlayerByName(w[1]);
				try {
					var field = net.minecraft.server.network.ServerGamePacketListenerImpl.class.getDeclaredField("awaitingPositionFromClient");
					field.setAccessible(true);
					DuoScenes.signal(w[0], field.get(who.connection) == null ? "yes" : "no");
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}
			}
			default -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), what);
		}
	}

	/** Ticks left for Tony to be under Steve again and again, as somebody who dives for him would be, until he has him. */
	private static int diving;

	private static void dive(net.minecraft.server.MinecraftServer server) {
		ServerPlayer tony = server.getPlayerList().getPlayerByName("Tony"), steve = server.getPlayerList().getPlayerByName("Steve");
		if (diving <= 0 || tony == null || steve == null) return;
		diving--;
		if (tony.isVehicle()) diving = 0;
		else if (diving % 8 == 0 && steve.getKnownMovement().y < -0.6) tony.teleportTo(steve.getX(), steve.getY() - 2.5 + 4 * steve.getKnownMovement().y, steve.getZ());
	}
}
