package com.mcumod.gametest;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.McuMod;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.HammerSpinView;
import com.mcumod.client.anim.MatterView;
import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.phases.phase3.asgard.Asgard;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.client.render.portal.PortalCrossing;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.zone.FrozenZones;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.combo.ComboEffect.Shown;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.entity.Phase1Entities;
import com.mcumod.phases.phase1.entity.ThrownMjolnir;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.world.AetherLightBlockEntity;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.phase3.ability.NanoMatter;
import com.mcumod.phases.phase3.ability.NanoSharing;
import com.mcumod.phases.phase3.svartalfheim.Aether;
import com.mcumod.phases.phase3.svartalfheim.AetherAltarBlock;
import com.mcumod.phases.phase3.svartalfheim.DarkCruiser;
import com.mcumod.phases.phase3.svartalfheim.DarkElf;
import com.mcumod.phases.phase3.svartalfheim.DarkSphere;
import com.mcumod.phases.phase3.svartalfheim.Malekith;
import com.mcumod.phases.phase3.svartalfheim.MalekithRules;
import com.mcumod.phases.phase3.svartalfheim.RedWave;
import com.mcumod.phases.phase3.svartalfheim.SvartalfPlan;
import com.mcumod.phases.phase3.svartalfheim.Svartalfheim;
import com.mcumod.phases.stark.jarvis.Answer;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.Act;
import com.mcumod.phases.stark.jarvis.Right;
import com.mcumod.phases.story.entity.Trooper;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Two players, each in a game of their own, on a real dedicated server: Tony goes through portals, Steve watches and
 * follows. They wait for each other through small files in {@code MCU_DUO_DIR}.
 */
final class DuoScenes {

	private static final String TONY = "Tony", STEVE = "Steve";

	private final ClientGameTestContext ctx;
	private final boolean host;
	private long nextTick;
	private boolean loading;
	private int held;
	private int reports;
	private final List<String> orders = new ArrayList<>();

	DuoScenes(ClientGameTestContext ctx, boolean host) {
		this.ctx = ctx;
		this.host = host;
	}

	// ------------------------------------------------------------------ the two stories

	/** The other game is told when this one cannot go on, or it would wait for it to the end. */
	void run() {
		try {
			play();
		} catch (Throwable fault) {
			signal("crashed", "");
			throw fault;
		}
	}

	private void play() {
		DuoPace.client(host);
		connect();
		if ("fight".equals(System.getenv("MCU_DUO_STORY"))) fight();
		else if ("motion".equals(System.getenv("MCU_DUO_STORY"))) motion();
		else if ("suitup".equals(System.getenv("MCU_DUO_STORY"))) suitUp();
		else if ("mark7".equals(System.getenv("MCU_DUO_STORY"))) mark7();
		else if ("health".equals(System.getenv("MCU_DUO_STORY"))) lifeBars();
		else if ("arsenal".equals(System.getenv("MCU_DUO_STORY"))) arsenal();
		else if ("nano".equals(System.getenv("MCU_DUO_STORY"))) nano();
		else if ("nanites".equals(System.getenv("MCU_DUO_STORY"))) nanites();
		else if ("suits".equals(System.getenv("MCU_DUO_STORY"))) newSuits();
		else if ("mark85".equals(System.getenv("MCU_DUO_STORY"))) {
			if (host) prepare();
			energySuit();
			meet("end");
			if (!host) leave();
		}
		else if ("bifrost".equals(System.getenv("MCU_DUO_STORY"))) bifrost();
		else if ("asgard".equals(System.getenv("MCU_DUO_STORY"))) asgard();
		else if ("snap".equals(System.getenv("MCU_DUO_STORY"))) snap();
		else if ("ship".equals(System.getenv("MCU_DUO_STORY"))) ship();
		else if ("crew".equals(System.getenv("MCU_DUO_STORY"))) crew();
		else if ("universes".equals(System.getenv("MCU_DUO_STORY"))) universes();
		else if ("space".equals(System.getenv("MCU_DUO_STORY"))) space();
		else if ("void".equals(System.getenv("MCU_DUO_STORY"))) outside();
		else if ("phase3".equals(System.getenv("MCU_DUO_STORY"))) phase3();
		else if ("heroes".equals(System.getenv("MCU_DUO_STORY"))) heroes();
		else if ("combos".equals(System.getenv("MCU_DUO_STORY"))) combos();
		else if ("story".equals(System.getenv("MCU_DUO_STORY"))) mission();
		else if ("invasion".equals(System.getenv("MCU_DUO_STORY"))) invasion();
		else if ("loki".equals(System.getenv("MCU_DUO_STORY"))) loki();
		else if ("lokipath".equals(System.getenv("MCU_DUO_STORY"))) lokiPath();
		else if ("chaos".equals(System.getenv("MCU_DUO_STORY"))) chaos();
		else if ("cosmic".equals(System.getenv("MCU_DUO_STORY"))) cosmic();
		else if ("symbiote".equals(System.getenv("MCU_DUO_STORY"))) symbiote();
		else if ("skull".equals(System.getenv("MCU_DUO_STORY"))) skull();
		else if ("rivalry".equals(System.getenv("MCU_DUO_STORY"))) rivalry();
		else if ("winter".equals(System.getenv("MCU_DUO_STORY"))) winter();
		else if ("astral".equals(System.getenv("MCU_DUO_STORY"))) astral();
		else if ("ultron".equals(System.getenv("MCU_DUO_STORY"))) ultron();
		else if ("hela".equals(System.getenv("MCU_DUO_STORY"))) hela();
		else if ("outriders".equals(System.getenv("MCU_DUO_STORY"))) outriders();
		else if ("thanos".equals(System.getenv("MCU_DUO_STORY"))) thanos();
		else if ("malekith".equals(System.getenv("MCU_DUO_STORY"))) malekith();
		else if ("wakanda".equals(System.getenv("MCU_DUO_STORY"))) wakanda();
		else if ("dormammu".equals(System.getenv("MCU_DUO_STORY"))) dormammu();
		else if ("basedome".equals(System.getenv("MCU_DUO_STORY"))) baseDome();
		else if ("jarvisbase".equals(System.getenv("MCU_DUO_STORY"))) jarvisBase();
		else if ("machines".equals(System.getenv("MCU_DUO_STORY"))) machines();
		else if ("basevoice".equals(System.getenv("MCU_DUO_STORY"))) baseVoice();
		else if ("station".equals(System.getenv("MCU_DUO_STORY"))) station();
		else if ("podstation".equals(System.getenv("MCU_DUO_STORY"))) podStation();
		else if ("platform".equals(System.getenv("MCU_DUO_STORY"))) platform();
		else if ("ring".equals(System.getenv("MCU_DUO_STORY"))) ring();
		else if ("boost".equals(System.getenv("MCU_DUO_STORY"))) boost();
		else if ("places".equals(System.getenv("MCU_DUO_STORY"))) places();
		else if ("line".equals(System.getenv("MCU_DUO_STORY"))) line();
		else if ("rocks".equals(System.getenv("MCU_DUO_STORY"))) rocks();
		else if ("hydrabase".equals(System.getenv("MCU_DUO_STORY"))) hydraBase();
		else if ("guard".equals(System.getenv("MCU_DUO_STORY"))) guard();
		else if ("legion".equals(System.getenv("MCU_DUO_STORY"))) legion();
		else if ("gift".equals(System.getenv("MCU_DUO_STORY"))) gift();
		else if ("stones".equals(System.getenv("MCU_DUO_STORY"))) stones();
		else if ("branches".equals(System.getenv("MCU_DUO_STORY"))) branches();
		else if ("reactor".equals(System.getenv("MCU_DUO_STORY"))) reactor();
		else if ("rivals".equals(System.getenv("MCU_DUO_STORY"))) rivals();
		else if ("sides".equals(System.getenv("MCU_DUO_STORY"))) sides();
		else if ("contracts".equals(System.getenv("MCU_DUO_STORY"))) together();
		else if ("restart".equals(System.getenv("MCU_DUO_STORY"))) restart();
		else if ("octopus".equals(System.getenv("MCU_DUO_STORY"))) octopus();
		else if (host) tony();
		else steve();
		if (host) leave();
		ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
	}

	private void tony() {
		prepare();
		await("steve_in");
		server("gamemode creative @a");
		server("suit Tony");
		place(TONY, "minecraft:overworld", "60.5 -60 3 180 0");
		place(STEVE, "minecraft:overworld", "63.5 -60 3.5 155 3");
		pause(30);
		check("both players see each other", players(here()) == 2);
		signal("stage", "");
		await("steve_saw_suit");

		server("nether");
		timed("live view of the Nether", 100, () -> live() && piglin());
		McuMod.LOGGER.info("[check] piglins seen in the Nether: {}", beyond(Level.NETHER, EntityTypes.PIGLIN));
		shot("a_nether");
		await("steve_sees_nether");
		walkTo(Level.NETHER);
		pause(15);
		check("crossed without a loading screen, " + held + " ticks on the threshold", in(Level.NETHER) && !loading);
		check("the server agrees", agrees(TONY));
		turn(90);
		check("Steve is seen back home", until(60, () -> beyond(Level.OVERWORLD, EntityTypes.PLAYER) == 1));
		pause(5);
		shot("b_steve_through_portal");
		signal("tony_there", "");
		await("steve_saw_tony");
		place(TONY, "minecraft:the_nether", "206.5 80 42.5 90 5");
		pause(5);
		signal("tony_aside", "");
		await("steve_there");
		check("both are in the Nether, once each", until(40, () -> players(here()) == 2) && beyond(Level.OVERWORLD, EntityTypes.PLAYER) == 0);
		shot("c_together");
		signal("tony_ready", "");
		await("steve_teleported");
		check("Steve left, and is seen back home", until(80, () -> players(here()) == 1 && beyond(Level.OVERWORLD, EntityTypes.PLAYER) == 1));
		server("nether");
		place(TONY, "minecraft:the_nether", "203.5 80 40.5 90 0");
		until(100, this::live);
		pause(10);
		walkTo(Level.OVERWORLD);
		pause(15);
		check("walked back without a loading screen, " + held + " ticks on the threshold", in(Level.OVERWORLD) && !loading);
		check("the server agrees again", agrees(TONY));
		check("both are home, once each", players(here()) == 2);
		signal("tony_back", "");
		await("steve_saw_back");

		server("far");
		place(TONY, "minecraft:overworld", "60.5 -60 3 180 0");
		until(100, this::live);
		pause(10);
		walkUntil(p -> p.x > 100);
		pause(20);
		check("walked 70 blocks away", me().x > 100 && agrees(TONY));
		signal("tony_far", "");
		await("steve_saw_far");

		// Steve quits while the server is showing them the Nether.
		server("nether");
		await("steve_gone");
		pause(20);
		check("Steve is gone", until(100, () -> players(here()) == 1 && ctx.computeOnClient(mc -> mc.getConnection().getOnlinePlayers().size()) == 1));
		server("close");
		check("nothing left of the other world", until(60, () -> !known(Level.NETHER)));
		pause(10);
	}

	/** Daylight, no monsters, and a room in the Nether. */
	private void prepare() {
		String there = "execute in minecraft:the_nether run ";
		server("gamerule spawn_mobs false");
		server("kill @e[type=minecraft:slime]");
		server("time set noon");
		server(there + "forceload add 184 16 232 64");
		pause(80);
		server(there + "fill 198 80 32 214 88 48 minecraft:air");
		server(there + "fill 198 79 32 214 79 48 minecraft:crimson_nylium");
		server(there + "fill 212 80 34 212 85 46 minecraft:blackstone");
		server(there + "setblock 211 82 40 minecraft:glowstone");
		server(there + "summon minecraft:piglin 208.5 80 37.5 {NoAI:1b,IsImmuneToZombification:1b,Rotation:[90f,0f],PersistenceRequired:1b}");
		server(there + "forceload remove all");
	}

	private void steve() {
		signal("steve_in", "");
		await("stage");
		pause(10);
		check("both players see each other", players(here()) == 2);
		shot("a_tony_in_armour");
		signal("steve_saw_suit", "");

		timed("live view of a portal opened by someone else", 140, () -> live() && piglin());
		shot("b_nether");
		signal("steve_sees_nether", "");
		await("tony_there");
		check("Tony is beyond, and only there", until(40, () -> beyond(Level.NETHER, EntityTypes.PLAYER) == 1 && players(here()) == 1));
		shot("c_tony_beyond");
		signal("steve_saw_tony", "");
		await("tony_aside");
		check("Tony is seen moving there", until(40, () -> {
			Vec3 at = where(Level.NETHER, TONY);
			return at != null && at.distanceTo(new Vec3(206.5, 80, 42.5)) < 0.1;
		}));
		server("nether"); // the first lasts thirty seconds: too short for two slow games on one computer
		place(STEVE, "minecraft:overworld", "60.5 -60 2 180 0");
		pause(15);
		until(140, this::live);
		walkTo(Level.NETHER);
		pause(20);
		check("followed without a loading screen, " + held + " ticks on the threshold", in(Level.NETHER) && !loading);
		check("the server agrees", agrees(STEVE));
		signal("steve_there", "");
		check("both are in the Nether, once each", until(40, () -> players(here()) == 2) && beyond(Level.OVERWORLD, EntityTypes.PLAYER) == 0);
		shot("d_together");
		await("tony_ready");

		// Not every way home is on foot: the usual teleport, into a world already known.
		place(STEVE, "minecraft:overworld", "63.5 -60 3.5 155 3");
		check("teleported home", until(100, () -> in(Level.OVERWORLD) && screenless()));
		pause(10);
		check("the server agrees again", agreeSoon(STEVE));
		signal("steve_teleported", "");
		await("tony_back");
		check("Tony came back, once", until(40, () -> players(here()) == 2) && beyond(Level.NETHER, EntityTypes.PLAYER) == 0);
		shot("e_tony_back");
		signal("steve_saw_back", "");

		await("tony_far");
		check("Tony is seen 70 blocks away", until(40, () -> {
			Vec3 at = where(Level.OVERWORLD, TONY);
			return at != null && at.x > 100 && players(here()) == 2;
		}));
		shot("f_tony_far");
		signal("steve_saw_far", "");
		check("the Nether is shown again", until(140, () -> live() && known(Level.NETHER)));
		// Right after another change of world: the server has not told them yet who is there.
		place(STEVE, "minecraft:the_nether", "203.5 80 44.5 90 0");
		check("there once more", until(60, () -> in(Level.NETHER)));
		leave();
		signal("steve_gone", "");
	}

	// ------------------------------------------------------------------ powers of one against the other

	/** Both play the same rounds side by side; whoever is hit says so from what their own game shows them. */
	private void fight() {
		if (host) {
			prepare();
		}
		round("start", null, null);
		check("both players see each other", players(here()) == 2);

		round("repulsor", "iron_man", "none");
		if (host) tap(Keys.PRIMARY);
		else hurt("a repulsor hurts another player", true);
		shot("a_repulsor");

		round("guard", "iron_man", "soldier");
		if (host) {
			await("steve_guards");
			tap(Keys.PRIMARY);
			pause(20);
			signal("tony_shot", "");
		} else {
			ctx.getInput().holdKey(options -> options.keyUse);
			pause(12);
			float before = health();
			signal("steve_guards", "");
			await("tony_shot");
			check("the shield stops a repulsor (" + before + " -> " + health() + ")", health() >= before);
			ctx.getInput().releaseKey(options -> options.keyUse);
		}

		round("throw", "none", "soldier");
		if (host) {
			check("the shield is seen flying", until(60, () -> beyond(here(), Phase1Entities.THROWN_SHIELD) == 1));
			hurt("a thrown shield hurts another player", true);
			shot("b_shield");
		} else {
			throwHeld();
			check("the shield leaves the hand", until(20, () -> !holdsShield()));
			check("the shield comes back", until(100, this::holdsShield));
		}

		round("mandala", "mystic", "mystic");
		if (host) {
			await("steve_shielded");
			tap(Keys.PRIMARY);
			pause(20);
			signal("tony_cast", "");
			await("steve_open");
			tap(Keys.PRIMARY);
		} else {
			ctx.getInput().holdKey(Keys.SECONDARY);
			pause(12);
			float before = health();
			signal("steve_shielded", "");
			await("tony_cast");
			check("a mandala stops a bolt (" + before + " -> " + health() + ")", health() >= before);
			ctx.getInput().releaseKey(Keys.SECONDARY);
			pause(12);
			signal("steve_open", "");
			hurt("without it, the bolt hurts", true);
		}

		round("time", "mystic", "none");
		if (host) {
			tap(Keys.ULTIMATE);
			pause(10);
			server("summon minecraft:arrow 58.5 -58 -2.5 {Motion:[0.0,0.2,-1.0],pickup:0b}");
		}
		check("both games know of the frozen time", until(40, () -> ctx.computeOnClient(mc -> !FrozenZones.client().isEmpty())));
		check("the arrow is there for both", until(60, () -> beyond(here(), EntityTypes.ARROW) == 1));
		pause(5);
		Vec3 arrow = first(EntityTypes.ARROW);
		pause(15);
		check("it hangs in the air for both", arrow != null && first(EntityTypes.ARROW) != null && arrow.distanceTo(first(EntityTypes.ARROW)) < 0.01);
		shot("c_frozen_time");
		check("time flows again for both", until(160, () -> ctx.computeOnClient(mc -> FrozenZones.client().isEmpty())));

		round("stealth", "none", "agent");
		if (host) server("kill @e[type=arrow]");
		if (host) {
			check("Steve is in sight", !hidden(STEVE));
			signal("tony_looks", "");
			check("Steve vanishes", until(60, () -> hidden(STEVE)));
			pause(5);
			shot("d_nobody");
			server("nether");
			place(STEVE, "minecraft:overworld", "61.5 -60 1.5 180 0");
			place(TONY, "minecraft:the_nether", "203.5 80 40.5 90 0");
			check("Tony is on the other side", until(200, () -> in(Level.NETHER) && live()));
			pause(20);
			check("a hidden player is not seen from another dimension", beyond(Level.OVERWORLD, EntityTypes.PLAYER) == 0);
			shot("e_nobody_through_portal");
			signal("tony_checked", "");
			check("seen again once in the open", until(80, () -> beyond(Level.OVERWORLD, EntityTypes.PLAYER) == 1));
			shot("f_steve_through_portal");
			signal("tony_saw", "");
		} else {
			await("tony_looks");
			tap(Reserve.key(ctx, ActionSlot.SLOT_6));
			await("tony_checked");
			pause(20);
			tap(Reserve.key(ctx, ActionSlot.SLOT_6));
			await("tony_saw");
		}

		round("ambush", "none", "agent");
		if (host) server("close");
		place(STEVE, "minecraft:overworld", "60.5 -60 -1.5 0 0");
		pause(10);
		if (host) {
			signal("tony_waits", "");
			check("Steve vanishes again", until(80, () -> hidden(STEVE)));
			signal("tony_blind", "");
			hurt("a blow from the shadows hurts", true);
			check("and gives Steve away", until(40, () -> !hidden(STEVE)));
		} else {
			await("tony_waits");
			tap(Reserve.key(ctx, ActionSlot.SLOT_6));
			await("tony_blind");
			pause(5);
			ctx.getInput().pressKey(options -> options.keyAttack);
		}

		round("peace", "none", "agent");
		if (host) server("gamerule pvp false");
		place(STEVE, "minecraft:overworld", "60.5 -60 -1.5 0 0");
		pause(15);
		if (host) {
			Vec3 before = me();
			signal("tony_calm", "");
			await("steve_bit");
			hurt("no harm where players may not fight", false);
			check("not even slowed or pushed", ctx.computeOnClient(mc -> mc.player.getActiveEffects().isEmpty()) && me().distanceTo(before) < 0.05);
		} else {
			await("tony_calm");
			tap(Keys.PRIMARY);
			pause(15);
			signal("steve_bit", "");
		}
		round("war", "none", "agent");
		if (host) server("gamerule pvp true");
		place(STEVE, "minecraft:overworld", "60.5 -60 -1.5 0 0");
		pause(15);
		if (host) {
			signal("tony_ready_to_fight", "");
			hurt("the same bite hurts where they may", true);
			check("and slows down", until(20, () -> !ctx.computeOnClient(mc -> mc.player.getActiveEffects().isEmpty())));
		} else {
			await("tony_ready_to_fight");
			tap(Keys.PRIMARY);
		}

		round("mirror", "mystic", "none");
		place(STEVE, "minecraft:overworld", "60.5 -60 -1.5 0 0");
		if (host) server("item replace entity Tony weapon.mainhand with mcu:sling_ring");
		pause(10);
		if (host) {
			await("steve_crouches");
			ctx.getInput().holdKey(Keys.ULTIMATE);
			until(80, () -> in(MirrorDimension.KEY));
			ctx.getInput().releaseKey(Keys.ULTIMATE);
		} else {
			ctx.getInput().holdKey(options -> options.keyShift);
			pause(5);
			signal("steve_crouches", "");
		}
		check("into the mirror together", until(160, () -> in(MirrorDimension.KEY) && screenless() && players(here()) == 2));
		if (!host) ctx.getInput().releaseKey(options -> options.keyShift);
		pause(10);
		shot("g_mirror");
		if (host) {
			await("steve_waits_for_a_blow");
			pause(60); // on purpose: nobody is hurt just after they came
			server("damage Steve 4 minecraft:player_attack by Tony");
		} else {
			pendingHealth = health();
			signal("steve_waits_for_a_blow", "");
			check("players may hurt each other in the mirror (" + pendingHealth + ")", until(160, () -> health() < pendingHealth));
		}
		meet("mirrored");
		if (host) {
			check("still seen from the mirror once back in the real world", until(100, () -> players(here()) == 2 && ghosts() == 1));
			await("steve_is_real");
			pause(10);
			shot("g2_seen_from_the_mirror");
			server("item replace entity Steve armor.chest with minecraft:diamond_chestplate");
			check("with what they wear", until(100, () -> ctx.computeOnClient(mc -> mc.level.players().stream().anyMatch(p -> p != mc.player
					&& p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE)))));
			server("item replace entity Steve armor.chest with minecraft:air");
			place(STEVE, "minecraft:overworld", "58.5 -60 -3.5 -20 0");
			pause(5);
			server("suit Steve");
			ctx.runOnClient(mc -> mc.gui.hud.toggle());
			pause(60);
			shot("g3_suit_from_the_mirror");
			ctx.runOnClient(mc -> mc.gui.hud.toggle());
			server("clear Steve");
			signal("tony_has_seen", "");
		} else {
			ctx.runOnClient(mc -> mc.getConnection().sendCommand("mcu return"));
			check("home alone", until(160, () -> in(Level.OVERWORLD) && screenless()));
			pause(20);
			check("and nobody is seen from there", players(here()) == 1);
			signal("steve_is_real", "");
			await("tony_has_seen");
		}
		meet("seen");
		if (host) ctx.runOnClient(mc -> mc.getConnection().sendCommand("mcu return"));
		check("and home together", until(160, () -> in(Level.OVERWORLD) && screenless() && players(here()) == 2));
		pause(10);
		check("the server agrees", agrees(host ? TONY : STEVE));

		round("death", "iron_man", "soldier");
		if (host) {
			server("health Steve 1");
			await("steve_weak");
			tap(Keys.PRIMARY);
			await("steve_back");
			check("Steve came back once", until(100, () -> players(here()) == 2));
		} else {
			until(40, () -> health() <= 1);
			signal("steve_weak", "");
			check("a repulsor can kill", until(60, () -> ctx.computeOnClient(mc -> mc.player.isDeadOrDying())));
			pause(25);
			shot("h_dead");
			ctx.runOnClient(mc -> mc.player.respawn());
			check("back to life", until(100, () -> ctx.computeOnClient(mc -> mc.player != null && mc.player.isAlive() && mc.player.getHealth() > 1)));
			ctx.runOnClient(mc -> mc.gui.setScreen(null));
			pause(20);
			check("still a soldier", ctx.computeOnClient(mc -> HeroPowers.has(mc.player, "soldier")));
			signal("steve_back", "");
		}
		meet("end");
		if (!host) leave();
	}

	// Steve films Tony from the side: gestures, flight and suits closing, as the others see them.

	private void onStage(String name, String kit) {
		round(name, kit, "none");
		if (host) {
			place(TONY, "minecraft:overworld", "61.5 -60 -3.5 90 0");
			place(STEVE, "minecraft:overworld", "60.5 -60 0.5 180 0");
		}
		pause(12);
		meet(name + "_action");
	}

	/** Ticks the other one goes on looking: on a slow line what Tony has done is only seen after he is done. */
	private static final int LATE = 40;

	/** Strength of the arms' gesture and lean of Tony's body, on this screen. */
	private float[] body() {
		return ctx.computeOnClient(mc -> {
			Player tony = host ? mc.player : other(mc);
			float[] p = com.mcumod.client.anim.BodyAnim.frame(tony, 1f).pose();
			return new float[]{Math.max(p[6], p[7]), p[9], p[10]};
		});
	}

	private void gesture(String name, String kit, KeyMapping key, int hold) {
		onStage(name, kit);
		moves(name, key, hold);
	}

	/** What the suit offers there, on whatever key it is. */
	private void gesture(String name, String kit, ActionSlot place, int hold) {
		onStage(name, kit);
		moves(name, host ? Reserve.key(ctx, place) : null, hold);
	}

	private void moves(String name, KeyMapping key, int hold) {
		if (host) ctx.getInput().holdKey(key);
		float arms = 0;
		int film = Math.max(10, hold);
		for (int i = 0; i < film; i++) {
			pause(1);
			if (host && i == hold - 1) ctx.getInput().releaseKey(key);
			arms = Math.max(arms, body()[0]);
			if (host && i == 4) shot("f_" + name);
			if (!host && name.equals("repulsor") && (i == 3 || i == 7)) shot("m_" + name + "_" + i);
			if (!host && (i == 5 || i == film - 1)) shot("m_" + name + (i == 5 ? "_a" : "_b"));
		}
		check(name + ": the arms move (" + arms + ")", arms > 0.6f);
		// Tony lets go of the key in his own time, and the other one hears of it later still.
		boolean down = until(80, () -> body()[0] < 0.05f);
		check(name + ": and come back down (" + body()[0] + ")", down);
	}

	private void quiet() {
		if (!host) return;
		prepare();
		server("gamerule spawn_mobs false");
		for (int i = 0; i < 2; i++) {
			server("kill @e[type=minecraft:slime]");
			pause(22);
		}
	}

	private void motion() {
		quiet();
		round("start", null, null);
		gesture("repulsor", "mark3", Keys.PRIMARY, 1);
		gesture("unibeam", "mark3", Keys.ULTIMATE, 34);
		gesture("lasers", "mark6", ActionSlot.SLOT_7, 1);
		gesture("grenades", "mark6", ActionSlot.SLOT_6, 1);
		gesture("flank", "mark10", ActionSlot.SLOT_6, 1);
		gesture("lightning", "thor", Keys.PRIMARY, 1);
		gesture("portal", "mystic", Keys.UTILITY, 12);
		gesture("bolt", "mystic", Keys.PRIMARY, 1);
		gesture("smash", "soldier", Keys.SECONDARY, 1);
		pulled("thor");
		pulled("stormbreaker");
		for (String suit : new String[]{"mark3", "mark10"}) {
			onStage("fly_" + suit, suit);
			if (host) {
				sent("61.5 -60 -4.5 90 0");
				for (int i = 0; i < 4 && !ctx.computeOnClient(mc -> mc.player.getAbilities().flying); i++) {
					pause(12);
					tap(Keys.JUMP);
					pause(2);
					tap(Keys.JUMP);
				}
			}
			meet("hover_" + suit);
			check(suit + ": flying, for both", until(40, () -> ctx.computeOnClient(mc -> com.mcumod.client.anim.BodyAnim.flies(host ? mc.player : other(mc)))));
			pause(12);
			if (!host) shot("m_hover_" + suit);
			meet("shot_" + suit);
			if (host) {
				sent("67.5 -59 -4.5 90 0");
				pause(6);
			}
			meet("go_" + suit);
			if (host) ctx.getInput().holdKey(Keys.FORWARD);
			float lean = 0;
			for (int i = 0; i < 16; i++) {
				pause(1);
				lean = Math.max(lean, body()[1]);
				if (!host && i % 3 == 2) shot("m_fly_" + suit + "_" + i);
			}
			for (int i = 0; i < LATE && !host && lean <= 20f; i++) {
				pause(1);
				lean = Math.max(lean, body()[1]);
			}
			if (host) ctx.getInput().releaseKey(Keys.FORWARD);
			check(suit + ": leans into the flight (" + lean + ")", lean > 20f);
			for (String way : new String[]{"level", "climb", "dive", "turn"}) {
				meet("fast_" + suit + way);
				if (host) {
					sent((way.equals("turn") ? "66.5" : "72.5") + (way.equals("climb") ? " -59 -4.5 90 -35" : way.equals("dive") ? " 0 -4.5 90 35" : " -58 -4.5 90 0"));
					ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
					pause(6);
				}
				meet("faster_" + suit + way);
				double y = 0;
				if (host) {
					y = ctx.computeOnClient(mc -> mc.player.getY());
					ctx.getInput().holdKey(Keys.SPRINT);
					ctx.getInput().holdKey(Keys.FORWARD);
				}
				lean = 0;
				float roll = 0;
				for (int i = 0; i < 18; i++) {
					pause(1);
					if (host && way.equals("turn") && i > 6) ctx.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 9));
					float[] now = body();
					lean = Math.max(lean, now[1]);
					roll = Math.max(roll, now[2]);
					if (i > 5 && i % 2 == 0) shot((host ? "h_" : "m_") + "fast_" + suit + "_" + way + "_" + i);
				}
				if (host) {
					double up = ctx.computeOnClient(mc -> mc.player.getY()) - y;
					Path seen = file("seen_" + suit + way);
					until(12, () -> Files.exists(seen)); // the other one sees less of it on a slow line: he flies on a little for them
					ctx.getInput().releaseKey(Keys.FORWARD);
					ctx.getInput().releaseKey(Keys.SPRINT);
					check(suit + " " + way + ": goes where one looks (" + up + " blocks up)", way.equals("climb") ? up > 3 : way.equals("dive") ? up < -3 : Math.abs(up) < 0.5);
					ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
				}
				float enough = way.equals("climb") ? 40 : way.equals("dive") ? 100 : 75;
				for (int i = 0; i < LATE && !host && (lean <= enough || way.equals("turn") && roll <= 12f); i++) {
					pause(1);
					float[] now = body();
					lean = Math.max(lean, now[1]);
					roll = Math.max(roll, now[2]);
				}
				if (!host) signal("seen_" + suit + way, "");
				check(suit + " " + way + ": stretched out (" + lean + ")", lean > enough);
				if (way.equals("turn")) check(suit + ": banks into a right turn (" + roll + ")", roll > 12f);
			}
		}
		meet("end");
		if (!host) leave();
	}

	/** Behind the hammer: the arm that holds it, one then the other, as the one who flies and the one who looks see it. */
	private void pulled(String kit) {
		onStage("pull_" + kit, kit);
		for (int i = 0; host && i < 4 && !ctx.computeOnClient(mc -> mc.player.getAbilities().flying); i++) {
			pause(12);
			tap(Keys.JUMP);
			pause(2);
			tap(Keys.JUMP);
		}
		meet("pull_hover_" + kit);
		check(kit + ": flying behind it, for both", until(40, () -> ctx.computeOnClient(mc -> {
			Player tony = host ? mc.player : other(mc);
			return com.mcumod.client.anim.BodyAnim.flies(tony) && com.mcumod.phases.phase1.ability.HoverFlight.isPulled(tony);
		})));
		pause(12);
		// The other one sees him stop a little later, and he comes upright with the weight of what he holds.
		check(kit + ": upright while hanging there", until(60, () -> pull(HumanoidArm.RIGHT)[0] < 0.05f));
		if (!host) shot("m_pull_" + kit + "_hover");
		for (HumanoidArm arm : new HumanoidArm[]{HumanoidArm.RIGHT, HumanoidArm.LEFT}) {
			meet("pull_" + kit + arm);
			if (host) {
				if (arm == HumanoidArm.LEFT) ctx.getInput().pressKey(options -> options.keySwapOffhand);
				sent("69.5 -59 -4.5 90 0");
				pause(8);
			}
			meet("pull_go_" + kit + arm);
			if (host) ctx.getInput().holdKey(Keys.FORWARD);
			float[] most = new float[2];
			for (int i = 0; i < 60 && (i < 20 || most[0] <= 0.8f || Math.abs(most[1] - 90) >= 25); i++) { // the arm comes down as he gathers speed
				pause(1);
				most = pull(arm);
				if (!host && i < 20 && i % 5 == 4) shot("m_pull_" + kit + "_" + arm.getSerializedName() + "_" + i);
			}
			float other = pull(arm.getOpposite())[0];
			meet("pull_seen_" + kit + arm); // each game sees it in its own time
			if (host) ctx.getInput().releaseKey(Keys.FORWARD);
			check(kit + ": the " + arm.getSerializedName() + " arm is pulled (" + most[0] + ", at " + most[1] + " degrees), not the other (" + other + ")",
					most[0] > 0.8f && Math.abs(most[1] - 90) < 25 && other == 0f);
			if (kit.equals("thor")) spunInFlight(arm);
		}
	}

	/** Turned while it pulls him: on both screens it only turns, then pulls again. */
	private void spunInFlight(HumanoidArm arm) {
		String hand = arm.getSerializedName();
		meet("spin_" + hand);
		if (host) {
			sent("75.5 -59 -4.5 90 0");
			pause(8);
		}
		meet("spin_go_" + hand);
		if (host) {
			ctx.getInput().holdKey(options -> options.keyUp);
			ctx.getInput().holdKey(options -> options.keyUse);
		}
		boolean turns = until(60, () -> pull(arm)[0] > 0.9f && pullLeft(arm) == 0f);
		if (!host) for (int i = 0; i < 3; i++) shot("m_spin_" + hand + "_" + i);
		check("the " + hand + " arm turns the hammer while he flies on (" + pull(arm)[0] + ", pulled by " + pullLeft(arm) + ")", turns);
		meet("spin_end_" + hand);
		if (host) ctx.getInput().releaseKey(options -> options.keyUse);
		boolean pulls = until(80, () -> pullLeft(arm) > 0.9f);
		if (!host) shot("m_spin_" + hand + "_after");
		check("then the " + hand + " arm is pulled again", pulls);
		meet("spin_over_" + hand);
		if (host) ctx.getInput().releaseKey(options -> options.keyUp);
	}

	/** The same as {@link #pull}, as the hammer is seen. */
	private float pullLeft(HumanoidArm arm) {
		return ctx.computeOnClient(mc -> {
			Player tony = host ? mc.player : other(mc);
			return com.mcumod.client.anim.HammerSpinView.pullLeft(com.mcumod.client.anim.HammerSpinView.frame(tony, 1f), arm, com.mcumod.client.anim.BodyAnim.pull(tony, arm, 1f));
		});
	}

	/** How much the weapon in that arm pulls Tony, and where the arm points in degrees from straight up, on this screen. */
	private float[] pull(HumanoidArm arm) {
		return ctx.computeOnClient(mc -> {
			Player tony = host ? mc.player : other(mc);
			float turn = com.mcumod.client.anim.BodyAnim.standing(tony, 1f)[arm == HumanoidArm.RIGHT ? 2 : 5];
			return new float[]{com.mcumod.client.anim.BodyAnim.pull(tony, arm, 1f), (float) Math.toDegrees(turn) + 180 + com.mcumod.client.anim.BodyAnim.lean(tony, 1f)};
		});
	}

	private void suitUp() {
		quiet();
		if (host) server("time set midnight");
		round("start", null, null);
		for (String id : new String[]{"mark42", "mark7", "mark5", "mark44"}) {
			onStage("up_" + id, id);
			SuitDefinition suit = id.equals("mark42") ? Phase2Suits.MARK_42 : id.equals("mark7") ? com.mcumod.phases.phase1.item.Phase1Suits.MARK_VII
					: id.equals("mark5") ? com.mcumod.phases.phase1.item.Phase1Suits.MARK_V : Phase2Suits.HULKBUSTER;
			if (host) tap(Keys.SLOT_5);
			// The pods take a while to come down.
			boolean suitcase = id.equals("mark5"), pod = id.equals("mark7"); // nothing flies then, it unfolds on him, or shuts on him
			until(120, () -> beyond(here(), suitcase || pod ? Phase2Entities.SUIT_CARRIER : Phase2Entities.FLYING_SUIT_PIECE) > 0);
			float arms = 0;
			for (int i = 0; i < 70; i++) {
				pause(1);
				arms = Math.max(arms, pod ? mark7(0)[1] : suitcase ? ctx.computeOnClient(mc -> {
					var frame = com.mcumod.client.anim.CaseStep.frame(host ? mc.player : other(mc), 1f);
					return frame == null ? 0f : com.mcumod.core.suit.CaseSequence.spread(frame.t);
				}) : body()[0]);
				if (i % 5 == 0) shot("u_" + id + "_" + (i / 5));
				if (i > 10 && wears(suit) == 4) break;
			}
			check(id + ": opens the arms for the pieces (" + arms + ")", arms > 0.6f);
			check(id + ": worn, for both", until(80, () -> wears(suit) == 4));
			pause(3);
			shot("u_" + id + "_on");
			pause(9);
			shot("u_" + id + "_ready");
			pause(40);
			check(id + ": at ease afterwards (" + body()[0] + ")", body()[0] < 0.05f);
		}
		meet("end");
		if (!host) leave();
	}

	/** Of the pod of the Mark VII around Tony, on this screen: its clock (-1 without one), how far it holds him, how flat he lies, how far it is from him. */
	private float[] mark7(int partial) {
		return ctx.computeOnClient(mc -> {
			Player tony = host ? mc.player : other(mc);
			var frame = tony == null ? null : com.mcumod.client.anim.PodStep.frame(tony, partial);
			if (frame == null) return new float[]{-1, 0, 0, 0};
			var base = new com.mcumod.client.anim.PodPose.Base(tony.position(), tony.yBodyRot, com.mcumod.client.anim.PodPose.lean(com.mcumod.client.anim.BodyAnim.lean(tony, partial), frame.prone()), 1f);
			var at = (frame.base() == null ? base : frame.base()).matrix().mul(com.mcumod.core.suit.PodRig.place(com.mcumod.core.suit.PodRig.Shell.HULL, frame.t(),
					com.mcumod.client.anim.PodPose.rest(com.mcumod.core.suit.CaseRig.Limb.BODY, frame.t()), frame.load(base.lean()))).transformPosition(new org.joml.Vector3f(0f, 12f, 0f));
			return new float[]{frame.t(), com.mcumod.core.suit.PodSequence.held(frame.t()), frame.prone(), at.length()};
		});
	}

	/** The Mark VII shuts on Tony, in front of Steve, who sees the same as he does: on the ground, taken away, in a fall, and by whoever comes late. */
	private void mark7() {
		quiet();
		round("start", null, null);
		for (String way : new String[]{"ground", "away", "fall", "late"}) {
			boolean away = way.equals("away"), fall = way.equals("fall"), late = way.equals("late");
			if (!away) onStage("m7_" + way, "mark7");
			else meet("m7_away");
			if (fall && host) {
				place(TONY, "minecraft:overworld", "61.5 90 -3.5 90 0");
				place(STEVE, "minecraft:overworld", "61.5 -60 4.5 180 -60");
			}
			if (late && host) place(STEVE, "minecraft:overworld", "560.5 -60 0.5 180 0");
			if (fall) until(100, () -> ctx.computeOnClient(mc -> (host ? mc.player : other(mc)) instanceof Player tony && tony.getY() > 60 && tony.getY() < 88));
			if (late) {
				if (!host) until(100, () -> ctx.computeOnClient(mc -> other(mc) == null));
				meet("m7_gone");
			}
			if (host) {
				pause(late ? 5 : 1);
				ctx.getInput().pressKey(com.mcumod.client.input.McuKeyMappings.key(ActionSlot.SLOT_5));
			}
			if (late && host) {
				until(60, () -> mark7(1)[0] > 14f);
				place(STEVE, "minecraft:overworld", "60.5 -60 0.5 180 0");
			}
			check(way + ": the pod is there, for both", until(120, () -> mark7(1)[0] >= 0f));
			float before = mark7(1)[0], first = before, back = 0, laid = 0, far = 0;
			int missing = 0;
			for (int i = 0; i < 130; i++) {
				if (i % 6 == 0) shot("m7_" + way + "_" + i / 6);
				pause(1);
				float[] now = mark7(1);
				if (now[0] < 0f) break;
				back = Math.max(back, away ? now[0] - before : before - now[0]);
				before = now[0];
				laid = Math.max(laid, now[2]);
				if (now[0] > 14f && now[0] < 59f) far = Math.max(far, now[3]);
				if (!away && now[0] >= 38f && wears(com.mcumod.phases.phase1.item.Phase1Suits.MARK_VII) < SuitPiece.values().length
						&& ctx.computeOnClient(mc -> com.mcumod.client.anim.PodStep.frame(host ? mc.player : other(mc), 1f) instanceof com.mcumod.client.anim.PodPose.Frame frame && frame.drawn().isEmpty())) missing++;
			}
			check(way + ": its clock never goes back (" + back + ", from " + first + ")", back < 1.5f);
			check(way + ": it stays with him (" + far + " blocks at most)", far < 5f);
			check(way + ": the armour never goes missing (" + missing + ")", missing == 0);
			check(way + ": he lies in the air in a fall only (" + laid + ")", fall ? laid > 0.95f : laid == 0f);
			if (late && !host) check("late: seen from there on, not from the start (" + first + ")", first > 14f);
			check(way + (away ? ": taken off, for both" : ": worn, for both"), until(80, () -> wears(com.mcumod.phases.phase1.item.Phase1Suits.MARK_VII) == (away ? 0 : SuitPiece.values().length)));
			check(way + ": nothing is left of the pod, for both", until(80, () -> mark7(1)[0] < 0f && beyond(here(), Phase2Entities.SUIT_CARRIER) == 0));
			if (fall) check("fall: the suit holds him up, for both", ctx.computeOnClient(mc -> (host ? mc.player : other(mc)).getY() > -55));
			shot("m7_" + way + "_end");
			pause(30);
		}
		meet("end");
		if (!host) leave();
	}

	/** What each suit does to somebody without armour, with every skill bought: it must hurt, and leave them standing. */
	private void arsenal() {
		if (host) {
			prepare();
			server("gamerule spawn_mobs false"); // slimes would stand in the line of fire
			server("kill @e[type=minecraft:slime]");
			pause(25);
			server("kill @e[type=minecraft:slime]"); // the smaller ones they leave
			pause(25);
			server("kill @e[type=minecraft:slime]");
		}
		round("start", null, null);
		weapon("scrap_rocket", "mark1", ActionSlot.SECONDARY, 1);
		weapon("shoulder_guns", "mark3", ActionSlot.SECONDARY, 64);
		weapon("wrist_missile", "mark3", ActionSlot.SLOT_7, 1);
		weapon("grenades", "mark6", ActionSlot.SLOT_6, 1);
		weapon("wrist_lasers", "mark6", ActionSlot.SLOT_7, 1);
		weapon("hand_lasers", "iron_man", ActionSlot.SLOT_7, 1);
		weapon("flank_repulsors", "mark10", ActionSlot.SLOT_6, 1);
		weapon("shoulder_munitions", "mark43", ActionSlot.SECONDARY, 1);
		weapon("bunker_buster", "mark43", ActionSlot.SLOT_7, 1);

		round("gas", "worn44", "none");
		if (host) tap(Reserve.key(ctx, ActionSlot.SLOT_7));
		else {
			check("the gas slows another player, without harm", until(40, () -> ctx.computeOnClient(mc -> mc.player.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS)))
					&& health() == pendingHealth);
			shot("w_gas");
			check("and wears off", until(100, () -> ctx.computeOnClient(mc -> !mc.player.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS))));
		}

		round("remote", "worn42", "none");
		if (host) {
			ctx.getInput().pressKey(Reserve.key(ctx, ActionSlot.SLOT_8));
			// It lets them out and shuts first, and hears nothing meanwhile.
			until(200, () -> ctx.computeOnClient(mc -> java.util.stream.StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false)
					.anyMatch(e -> e instanceof com.mcumod.phases.phase2.entity.SuitSentry suit && suit.isRemote() && !suit.isBusy())));
			ctx.getInput().pressKey(Reserve.key(ctx, ActionSlot.SLOT_8));
			pause(10);
			shot("w_remote");
			pause(100);
		} else {
			check("the remote suit shoots another player (" + health() + ")", until(300, () -> health() < pendingHealth));
			pause(160);
			check("one order leaves them standing (" + health() + ")", health() > 8);
		}

		round("helmet", "mark4", "none");
		meet("helmet_on");
		if (host) tap(Reserve.key(ctx, ActionSlot.SLOT_8));
		check("the helmet comes off, for both", until(40, () -> ctx.computeOnClient(mc -> (host ? mc.player : other(mc)).getAttachedOrElse(com.mcumod.core.attachment.McuAttachments.HELMET_OPEN, false))));
		pause(5);
		shot("w_helmet");
		meet("end");
		if (!host) leave();
	}

	private void weapon(String name, String suit, ActionSlot place, int ticks) {
		round(name, suit, "none");
		if (host) {
			KeyMapping key = place.isKey() ? Keys.of(place) : Reserve.key(ctx, place);
			ctx.getInput().holdKey(key);
			pause(ticks);
			ctx.getInput().releaseKey(key);
			pause(3);
			shot("w_" + name);
		} else {
			hurt(name + " hurts another player", true);
			shot("w_" + name);
			pause(70);
			check(name + ": still standing (" + health() + ")", health() > 6);
		}
	}

	/** Where the nanites of the one are, both games work it out on their own: the same, part by part, whatever he does. */
	private void nanites() {
		if (host) prepare();
		round("taps", "mark50", "none");
		meet("ready"); // they last less than half a second: the other one is looking already
		if (host) act(ActionSlot.SLOT_5, 2);
		check("two taps on the reactor first, for both", until(60, () -> tapping() >= 1f && covered() == 0f));
		if (!host) shot("m_taps");
		check("then all of it on, for both", until(80, () -> wears(com.mcumod.phases.phase3.item.Phase3Suits.MARK_50) == SuitPiece.values().length && covered() >= 1f && tapping() < 0f));
		meet("on");
		check("as good as new: not a hole, for both", covers() == null);
		meet("whole");
		if (host) server("wear Tony 0.65 60");
		check("worn: holes, for both", until(60, () -> covers() != null));
		alike("rest", null);
		if (host) act(ActionSlot.SECONDARY, 2);
		alike("armed", NanoSharing.Need.RIGHT_ARM);
		check("the weapon is put away, for both", until(200, () -> ctx.computeOnClient(mc -> NanoMatter.of(wearer(mc)).needs() == 0)));
		meet("put_away");
		if (host) {
			ctx.getInput().holdKey(options -> options.keyJump);
			pause(1);
			ctx.getInput().releaseKey(options -> options.keyJump);
			pause(2);
			ctx.getInput().holdKey(options -> options.keyJump);
			pause(10);
			ctx.getInput().releaseKey(options -> options.keyJump);
		}
		alike("flight", NanoSharing.Need.FLIGHT);
		if (host) server("wear Tony 0 60");
		check("mended: not a hole, for both", until(60, () -> covers() == null));
		meet("end");
		if (!host) leave();
	}

	/** Once nothing flows any more. @param need what the server must have told, null for nothing at all */
	private void alike(String what, NanoSharing.Need need) {
		check(what + ": told and settled", until(200, () -> ctx.computeOnClient(mc -> {
			Player wearer = wearer(mc);
			int needs = NanoMatter.of(wearer).needs();
			return (need == null ? needs == 0 : (needs & need.bit()) != 0) && java.util.Arrays.equals(MatterView.covers(wearer, 0f), MatterView.covers(wearer, 1f));
		})));
		pause(12);
		String mine = ctx.computeOnClient(mc -> {
			StringBuilder all = new StringBuilder().append(NanoMatter.of(wearer(mc)).needs());
			float[] covers = MatterView.covers(wearer(mc), 1f);
			if (covers != null) for (float cover : covers) all.append(' ').append(Math.round(cover * 100));
			return all.toString();
		});
		if (!host) shot("m_" + what);
		signal((host ? "tony_" : "steve_") + what + "_covers", mine);
		await((host ? "steve_" : "tony_") + what + "_covers");
		String theirs = read((host ? "steve_" : "tony_") + what + "_covers");
		check(what + ": the same on both screens (" + mine + " and " + theirs + ")", same(mine.split(" "), theirs.split(" ")));
		meet(what + "_compared");
	}

	/** The first number is what he does. The others are hundredths: the suit mends itself a little between the two looks. */
	private static boolean same(String[] a, String[] b) {
		if (a.length < 2 || a.length != b.length || !a[0].equals(b[0])) return false;
		for (int i = 1; i < a.length; i++) if (Math.abs(Integer.parseInt(a[i]) - Integer.parseInt(b[i])) > 3) return false;
		return true;
	}

	private Player wearer(Minecraft mc) {
		return host ? mc.player : other(mc);
	}

	private float[] covers() {
		return ctx.computeOnClient(mc -> MatterView.covers(wearer(mc), 1f));
	}

	private float tapping() {
		return ctx.computeOnClient(mc -> wearer(mc) == null ? -1f : BodyAnim.taps(wearer(mc), 0f));
	}

	/** By the key of that action, whichever it is. */
	private void act(ActionSlot slot, int ticks) {
		ctx.getInput().holdKey(McuKeyMappings.key(slot));
		pause(ticks);
		ctx.getInput().releaseKey(McuKeyMappings.key(slot));
	}

	/** The Mark 50 as the other player sees it and feels it. */
	private void nano() {
		if (host) prepare();
		round("start", null, null);
		round("form", "mark50", "none");
		if (host) tap(Keys.SLOT_5);
		else {
			check("the other one is seen being covered", until(60, () -> covered() > 0.2f && covered() < 0.8f));
			shot("n_forming");
		}
		check("all of it on, for both", until(80, () -> wears(com.mcumod.phases.phase3.item.Phase3Suits.MARK_50) == SuitPiece.values().length && covered() >= 1f));
		if (host) server("gamerule pvp true");
		String[] weapons = {"blade", "shield", "cannon", "hammer"};
		for (int i = 0; i < weapons.length; i++) {
			String name = weapons[i];
			int wanted = i;
			round(name, null, null);
			place(STEVE, "minecraft:overworld", "60.5 -60 -2.5 0 0");
			if (host && i > 0) tap(Reserve.key(ctx, ActionSlot.SLOT_6));
			check(name + ": chosen, for both", until(60, () -> ctx.computeOnClient(mc -> mc.level.players().stream()
					.anyMatch(p -> p.getAttachedOrElse(McuAttachments.NANO_WEAPON, 0) == wanted && com.mcumod.phases.phase3.ability.NanoSuit.wears(p, SuitPiece.CHEST)))));
			pause(15);
			pendingHealth = health();
			meet(name + "_aimed");
			if (i == 1) {
				if (host) {
					ctx.getInput().holdKey(Keys.SECONDARY);
					pause(12);
					signal("tony_guards", "");
					await("steve_struck");
					pause(10);
					check("the shield stops the other one's blow (" + pendingHealth + " -> " + health() + ")", health() >= pendingHealth);
					ctx.getInput().releaseKey(Keys.SECONDARY);
				} else {
					await("tony_guards");
					pause(10);
					check("the shield is seen", tool() == 1);
					shot("n_shield");
					ctx.getInput().pressKey(Keys.ATTACK);
					pause(10);
					signal("steve_struck", "");
				}
			} else if (host) {
				tap(Keys.SECONDARY);
			} else {
				hurt("nano " + name + " hurts another player", true);
				pause(4);
				check(name + " is seen", tool() == wanted);
				shot("n_" + name);
				check(name + ": still standing (" + health() + ")", health() > 6);
			}
			meet(name + "_done");
		}
		round("fold", null, null);
		if (host) tap(Keys.SLOT_5);
		else {
			check("the other one is seen losing it", until(60, () -> covered() > 0.2f && covered() < 0.8f));
			shot("n_folding");
		}
		check("all of it gone, for both", until(80, () -> wears(com.mcumod.phases.phase3.item.Phase3Suits.MARK_50) == 0));
		round("one part", null, null);
		if (host) glove();
		else {
			check("a gauntlet alone is seen coming", until(60, () -> gauntlet() > 0.1f && gauntlet() < 0.9f));
			shot("n_glove");
		}
		check("the gauntlet and nothing else, for both", until(80, () -> gauntlet() >= 1f && covered() == 0f));
		round("one part off", null, null);
		if (host) glove();
		else check("and is seen leaving", until(60, () -> gauntlet() > 0.1f && gauntlet() < 0.9f));
		check("no gauntlet, for both", until(80, () -> gauntlet() == 0f));
		meet("end");
		if (!host) leave();
	}

	/** The Mark 45, the Iron Spider, the gadgets and the Wasp between two players: seen, felt, and never deadly at once. */
	private void newSuits() {
		if (host) {
			prepare();
			server("gamerule pvp true");
		}
		energySuit();
		round("mark45", "mark45", "none");
		if (host) {
			tap(Keys.SECONDARY);
			await("darts_felt");
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 0"); // the blows pushed them about
			place(STEVE, "minecraft:overworld", "60.5 -60 -5.5 0 0");
			pause(10);
			ctx.getInput().holdKey(Reserve.key(ctx, ActionSlot.SLOT_7));
			await("beam_felt");
			ctx.getInput().releaseKey(Reserve.last(ActionSlot.SLOT_7));
		} else {
			hurt("darts hurt another player", true);
			pause(30);
			check("the whole volley leaves them standing (" + health() + ")", health() > 10);
			pendingHealth = health();
			signal("darts_felt", "");
			hurt("the beam too", true);
			pause(10);
			shot("s_beam");
			pause(80);
			check("held to the end, they are still standing (" + health() + ")", health() > 1);
			signal("beam_felt", "");
		}
		round("legs", "iron_spider", "none");
		place(STEVE, "minecraft:overworld", "60.5 -60 -2.2 0 0");
		meet("legs_near");
		if (host) {
			tap(Reserve.key(ctx, ActionSlot.SLOT_8));
			await("legs_felt");
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 0"); // the blows pushed them about
			place(STEVE, "minecraft:overworld", "60.5 -60 -2 0 0");
			pause(10);
			ctx.getInput().holdKey(Reserve.key(ctx, ActionSlot.SLOT_8));
			pause(12);
			place(STEVE, "minecraft:overworld", "60.5 -60 -2 0 0"); // the legs struck before they crossed
			pause(5);
			pendingHealth = health();
			signal("tony_parries", "");
			await("steve_hit");
			pause(10);
			check("parries another player (" + pendingHealth + " -> " + health() + ")", health() >= pendingHealth);
			ctx.getInput().releaseKey(Reserve.last(ActionSlot.SLOT_8));
			pause(10);
			signal("tony_lowers", "");
			check("the same blow lands once they are lowered", until(60, () -> health() < pendingHealth));
			signal("tony_hit", "");
		} else {
			hurt("the legs strike another player", true);
			check("the legs are seen", until(20, () -> limbs() != null && limbs().out() > 0f));
			shot("s_legs");
			pause(20);
			check("still standing (" + health() + ")", health() > 8);
			signal("legs_felt", "");
			await("tony_parries");
			pause(10);
			shot("s_guard");
			ctx.getInput().pressKey(Keys.ATTACK);
			pause(8);
			signal("steve_hit", "");
			await("tony_lowers");
			ctx.getInput().pressKey(Keys.ATTACK);
			await("tony_hit");
		}
		round("current", "spider_man", "none");
		if (host) {
			tap(Reserve.key(ctx, ActionSlot.SLOT_6));
			await("current_felt");
			// Over the other one's head, on the web wings.
			place(STEVE, "minecraft:overworld", "60.5 -60 -14 0 -30");
			place(TONY, "minecraft:overworld", "60.5 -44 6 180 5");
			pause(8);
			tap(Keys.JUMP);
			signal("wings_open", "");
			await("wings_seen");
		} else {
			hurt("the current runs through another player", true);
			long until = ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(McuAttachments.WEBBED, 0L) - mc.level.getGameTime());
			check("held, but not for long (" + until + ")", until > 0 && until <= 31);
			check("still standing (" + health() + ")", health() > 12);
			signal("current_felt", "");
			await("wings_open");
			check("the web wings are seen", until(40, () -> ctx.computeOnClient(mc -> com.mcumod.phases.phase3.ability.WebWings.glides(other(mc)))));
			for (int i = 0; i < 14; i++) {
				ctx.runOnClient(mc -> {
					var other = other(mc);
					mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, other.getBoundingBox().getCenter().add(other.getDeltaMovement()));
				});
				pause(1);
				shot("s_wings_" + i);
				pause(3);
			}
			signal("wings_seen", "");
		}
		round("wasp", "wasp", "none");
		if (host) {
			tap(Keys.PRIMARY);
			await("wasp_small");
			tap(Keys.JUMP);
			tap(Keys.JUMP);
			ctx.getInput().holdKey(Keys.JUMP);
			pause(8);
			ctx.getInput().releaseKey(Keys.JUMP);
			signal("wasp_flies", "");
			await("wasp_seen");
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 -10");
			pause(10);
			tap(Keys.UTILITY);
			await("wasp_felt");
		} else {
			place(STEVE, "minecraft:overworld", "60.5 -60 -2 0 0");
			check("the other one is seen small", until(60, () -> otherScale() == 0.125f));
			signal("wasp_small", "");
			await("wasp_flies");
			check("and on wings", until(40, () -> limbs() != null && limbs().wings() >= 1f && ctx.computeOnClient(mc -> com.mcumod.client.anim.BodyAnim.flies(other(mc)))));
			shot("s_wasp");
			pendingHealth = health();
			signal("wasp_seen", "");
			hurt("stung by it", true);
			check("a sting, no more (" + health() + ")", health() > 10);
			signal("wasp_felt", "");
		}
		meet("end");
		if (!host) leave();
	}

	/** The Mark 85: its shield, its blade and its collector as the other one sees and feels them, then the lightning of a friend. */
	private void energySuit() {
		if (host) server("gamerule pvp true");
		round("energy", "mark85", "none");
		if (host) tap(Keys.SLOT_5);
		check("the Mark 85 is on, for both", until(80, () -> wears(com.mcumod.phases.phase3.item.Phase3Suits.MARK_85) == SuitPiece.values().length && covered() >= 1f));
		if (!host) check("its segments are seen, folded", limbs() != null && limbs().fins() >= 1f && limbs().fan() == 0f);

		round("light shield", null, null);
		place(STEVE, "minecraft:overworld", "60.5 -60 -2 0 0");
		meet("light_near");
		if (host) {
			pendingHealth = health();
			ctx.getInput().holdKey(Reserve.key(ctx, ActionSlot.SLOT_6));
			pause(10);
			signal("tony_glows", "");
			await("steve_punched");
			pause(10);
			check("the light stops the other one's blow (" + pendingHealth + " -> " + health() + ")", health() >= pendingHealth);
			ctx.getInput().releaseKey(Reserve.last(ActionSlot.SLOT_6));
			pause(12);
			signal("tony_dark", "");
			check("the same blow lands once it is lowered", until(60, () -> health() < pendingHealth));
			signal("tony_punched", "");
		} else {
			await("tony_glows");
			check("the shield is seen", until(20, () -> ctx.computeOnClient(mc -> com.mcumod.core.energy.EnergyShields.up(other(mc)))));
			shot("e_shield");
			ctx.getInput().pressKey(Keys.ATTACK);
			pause(8);
			signal("steve_punched", "");
			await("tony_dark");
			check("and seen gone", until(20, () -> !ctx.computeOnClient(mc -> com.mcumod.core.energy.EnergyShields.up(other(mc)))));
			ctx.getInput().pressKey(Keys.ATTACK);
			await("tony_punched");
		}

		round("light blade", null, null);
		place(STEVE, "minecraft:overworld", "60.5 -60 -2.4 0 0");
		meet("blade_near");
		if (host) {
			tap(Keys.SECONDARY);
			await("blade_felt");
		} else {
			hurt("the blade of light cuts another player", true);
			check("the blade is seen", until(10, () -> limbs() != null && limbs().blade() > 0f));
			shot("e_blade");
			pause(10);
			check("still standing (" + health() + ")", health() > 8);
			signal("blade_felt", "");
		}

		round("collector", null, null);
		if (host) {
			ctx.getInput().holdKey(Reserve.key(ctx, ActionSlot.SLOT_8));
			await("collector_felt");
			ctx.getInput().releaseKey(Reserve.last(ActionSlot.SLOT_8));
		} else {
			check("the segments are seen opening", until(40, () -> limbs() != null && limbs().fan() >= 1f));
			shot("e_collector_gathers");
			hurt("the beam burns another player", true);
			shot("e_collector_beam");
			pause(30);
			check("and leaves them standing (" + health() + ")", health() > 4);
			signal("collector_felt", "");
		}

		// Friends: Thor cannot hurt anybody, yet his lightning is of use.
		if (host) server("gamerule pvp false");
		round("thunder", "mark85", "stormbreaker");
		if (host) tap(Keys.SLOT_5);
		check("on again, for both", until(80, () -> wears(com.mcumod.phases.phase3.item.Phase3Suits.MARK_85) == SuitPiece.values().length && covered() >= 1f));
		meet("thunder_ready");
		if (host) {
			pendingHealth = health();
			check("the lightning of a friend charges the suit", until(80, this::crackles));
			pause(20);
			check("and does not hurt (" + pendingHealth + " -> " + health() + ")", health() >= pendingHealth);
			signal("tony_struck", "");
			await("thunder_seen");
			server("gamerule pvp true");
			server("kit Steve none");
			place(STEVE, "minecraft:overworld", "60.5 -60 -5.5 0 0");
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 0");
			pause(20);
			signal("tony_answers", "");
			ctx.getInput().holdKey(Reserve.key(ctx, ActionSlot.SLOT_8));
			await("answer_felt");
			ctx.getInput().releaseKey(Reserve.last(ActionSlot.SLOT_8));
			check("spent", until(20, () -> !crackles()));
		} else {
			tap(Keys.PRIMARY);
			check("he sees them full of it", until(80, this::crackles));
			await("tony_struck");
			shot("e_struck");
			signal("thunder_seen", "");
			await("tony_answers");
			pendingHealth = health();
			hurt("it comes back as a beam", true);
			shot("e_answer");
			pause(30);
			check("which one survives (" + health() + ")", health() > 0);
			signal("answer_felt", "");
		}
	}

	/** Whoever wears the Mark 85 has lightning in it. */
	private boolean crackles() {
		return ctx.computeOnClient(mc -> mc.level.players().stream().anyMatch(com.mcumod.phases.phase3.ability.Mark85Weapons::isOvercharged));
	}

	/** What the suit of the other one adds to a body. */
	private com.mcumod.client.anim.SuitLimbs.Frame limbs() {
		return ctx.computeOnClient(mc -> other(mc) == null ? null : com.mcumod.client.anim.SuitLimbs.extract(other(mc), 0f));
	}

	private void glove() {
		ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
				new com.mcumod.core.network.SuitPartPayload(com.mcumod.core.suit.SuitPart.RIGHT_GLOVE.ordinal(), true)));
	}

	private float gauntlet() {
		var part = com.mcumod.core.suit.SuitPart.RIGHT_GLOVE;
		return ctx.computeOnClient(mc -> mc.level.players().stream().filter(p -> com.mcumod.phases.phase3.ability.NanoSuit.worn(p).contains(part))
				.map(p -> com.mcumod.client.anim.BodyAnim.nano(p, part, 0f)).findFirst().orElse(0f));
	}

	/** How much of whoever wears the Mark 50 is covered. */
	private float covered() {
		return ctx.computeOnClient(mc -> mc.level.players().stream().filter(p -> com.mcumod.phases.phase3.ability.NanoSuit.worn(p).contains(com.mcumod.core.suit.SuitPart.TORSO))
				.map(p -> com.mcumod.client.anim.BodyAnim.nano(p, com.mcumod.core.suit.SuitPart.TORSO, 0f)).findFirst().orElse(0f));
	}

	/** The weapon their arm has become, -1 for none. */
	private int tool() {
		return ctx.computeOnClient(mc -> mc.level.players().stream().filter(p -> com.mcumod.phases.phase3.ability.NanoSuit.wears(p, SuitPiece.CHEST))
				.map(p -> com.mcumod.client.anim.BodyAnim.tool(p, 0f)).filter(java.util.Objects::nonNull).map(t -> t.weapon().ordinal()).findFirst().orElse(-1));
	}

	/** The other heroes, all played by Tony against an ordinary Steve. */
	/** The rainbow bridge seen from outside, taken together, and in one's way; then the axe against another player. */
	private void bifrost() {
		if (host) prepare();
		round("start", "stormbreaker", "none");
		if (host) {
			server("gamerule pvp true");
			place(TONY, "minecraft:overworld", "400.5 -60 0.5 180 0");
			pause(60);
			ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(com.mcumod.core.network.DestinationPayload.save("There")));
			pause(20);
		}
		// Standing by: seen from outside, and left behind.
		round("alone", null, null);
		place(STEVE, "minecraft:overworld", "60.5 -60 11.5 180 -8");
		pause(20);
		meet("watching");
		if (host) {
			keep(Reserve.key(ctx, ActionSlot.SLOT_6), 60);
			release(Reserve.last(ActionSlot.SLOT_6));
			check("carried away", until(80, () -> me().x > 390));
		} else {
			check("the axe is seen raised", until(60, () -> ctx.computeOnClient(mc -> mc.level.players().stream().anyMatch(p ->
					p != mc.player && p.getAttachedOrElse(McuAttachments.CHANNEL, com.mcumod.core.attachment.ChannelState.NONE).isActive()))));
			pause(20);
			shot("r_raised");
			check("the column is seen from outside", until(80, this::column));
			pause(4);
			shot("r_column");
			check("the other one is gone", until(60, () -> players(here()) == 1));
			pause(20);
			shot("r_runes_left");
			check("whoever does not crouch stays", me().x < 100);
		}
		meet("gone");
		// Crouching beside them: taken along.
		round("together", null, null);
		place(STEVE, "minecraft:overworld", "62.5 -60 1.5 90 0");
		pause(20);
		if (!host) ctx.getInput().holdKey(options -> options.keyShift);
		pause(10);
		meet("side_by_side");
		if (host) {
			keep(Reserve.key(ctx, ActionSlot.SLOT_6), 60);
			release(Reserve.last(ActionSlot.SLOT_6));
		}
		check("both carried", until(140, () -> me().x > 390 && players(here()) == 2));
		if (!host) ctx.getInput().releaseKey(options -> options.keyShift);
		pause(15);
		shot("r_together");
		meet("arrived");
		// In the way of the arrival.
		round("thrown", null, null);
		place(STEVE, "minecraft:overworld", "402.5 -60 0.5 90 0");
		pause(40);
		meet("in_the_way");
		if (host) {
			keep(Reserve.key(ctx, ActionSlot.SLOT_6), 60);
			release(Reserve.last(ActionSlot.SLOT_6));
			until(80, () -> me().x > 390);
		} else {
			Vec3 stood = me();
			check("thrown out of the circle", until(160, () -> me().distanceTo(stood) > 2));
			shot("r_thrown_back");
		}
		meet("landed");
		// And what the axe does to another player.
		round("axe", null, null);
		if (host) throwHeld();
		else {
			hurt("Stormbreaker hurts another player", true);
			pause(20);
			check("still standing (" + health() + ")", health() > 6);
		}
		meet("struck");
		round("dive", null, null);
		if (host) {
			place(TONY, "minecraft:overworld", "60.5 -36 -1.5 180 75");
			until(60, () -> me().y > -45);
			pause(2);
			McuMod.LOGGER.info("[check] note: the dive begins at {}", me());
			tap(Keys.UTILITY);
			until(60, () -> ctx.computeOnClient(mc -> mc.player.onGround()));
			McuMod.LOGGER.info("[check] note: it ends at {}", me());
		} else {
			hurt("so does the dive", true);
			pause(20);
			check("still standing after it (" + health() + ")", health() > 6);
		}
		meet("dived");
		if (host) {
			server("dive dives");
			await("dives");
			String[] lost = read("dives").trim().split(" ");
			McuMod.LOGGER.info("[check] note: lost to dives: {}", String.join(", ", lost));
			float[] felt = new float[lost.length];
			for (int i = 0; i < felt.length; i++) felt[i] = Float.parseFloat(lost[i]);
			check("a dive is worth the same whenever the server sees it land", felt[0] > 8 && Math.abs(felt[0] - felt[1]) < 0.01 && felt[3] > 16 && Math.abs(felt[3] - felt[4]) < 0.01);
			check("from higher it is worth more, never over 11 for a player", felt[2] > felt[1] && felt[2] <= 11.001f && felt[5] > felt[4]);
		}
		meet("measured");
		if (!host) leave();
	}

	/** What each begins as, then to Asgard together; the one without powers comes home thanks to Heimdall. */
	private void asgard() {
		check("asked what to begin as", until(100, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.StartScreen)));
		if (host) choose("thor"); // to be found in the world: not heard, and the next answer still is
		choose(host ? "mystic" : "");
		check("the answer is heard", until(60, () -> ctx.computeOnClient(mc -> com.mcumod.core.progression.HeroPowers.has(mc.player, "mystic")) == host));
		check("Thor is refused at the start", !ctx.computeOnClient(mc -> com.mcumod.core.progression.HeroPowers.has(mc.player, "thor")));
		ctx.setScreen(() -> null);
		if (host) prepare();
		round("start", "stormbreaker", null);
		place(STEVE, "minecraft:overworld", "62.5 -60 1.5 90 0");
		if (host) realm("asgard");
		else ctx.getInput().holdKey(options -> options.keyShift);
		pause(20);
		meet("side_by_side");
		if (host) {
			ctx.getInput().holdKey(Reserve.key(ctx, ActionSlot.SLOT_6));
			until(300, () -> in(Asgard.KEY));
			ctx.getInput().releaseKey(Reserve.last(ActionSlot.SLOT_6));
		}
		check("both carried to Asgard", until(300, () -> in(Asgard.KEY) && players(here()) == 2));
		if (!host) ctx.getInput().releaseKey(options -> options.keyShift);
		pause(120);
		shot("s_together_in_asgard");
		check("the server agrees", agrees(host ? TONY : STEVE));
		meet("arrived");
		place(STEVE, "mcu:asgard", "0.5 71 213.4 0 -10");
		pause(20);
		meet("before_him");
		if (!host) {
			ctx.getInput().pressKey(options -> options.keyUse);
			check("Heimdall listens", until(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.DestinationScreen)));
			shot("s_heimdall_asks");
			realm("midgard");
			check("sent home alone", until(300, () -> in(Level.OVERWORLD)));
			// Theirs is up for as long as the land is slow to come; any other one is in the way.
			check("the loading screen is gone", until(200, () -> ctx.computeOnClient(mc -> !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.LevelLoadingScreen))));
			pause(20);
			check("no screen in the way", ctx.computeOnClient(mc -> mc.gui.screen() == null));
		} else {
			check("the other one leaves", until(300, () -> players(here()) == 1));
			check("I stay", in(Asgard.KEY));
		}
		meet("home");
		if (!host) leave();
	}

	private Vec3 shipAt() {
		return ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e instanceof com.mcumod.phases.phase3.space.Benatar) return e.position();
			return null;
		});
	}

	private boolean seated() {
		return ctx.computeOnClient(mc -> com.mcumod.phases.phase3.space.Benatar.carries(mc.player));
	}

	/** Uses the ship, a few blocks to its side. */
	private void climbAboard() {
		ctx.getInput().holdKey(options -> options.keyUse);
		pause(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
	}

	/** One flies the Benatar on a real server, the other is aboard; then the controls change hands. */
	private void ship() {
		if (host) prepare();
		round("start", "none", "none");
		if (host) server("summon mcu:benatar 60.5 -60 -10.5");
		place(TONY, "minecraft:overworld", "64.5 -60 -10.5 90 5");
		pause(20);
		if (host) climbAboard();
		check("Tony aboard", until(60, () -> host ? seated() : ctx.computeOnClient(mc -> com.mcumod.phases.phase3.space.Benatar.carries(other(mc)))));
		meet("tony_in");
		if (!host) {
			place(STEVE, "minecraft:overworld", "56.5 -60 -10.5 -90 5");
			pause(15);
			climbAboard();
			check("Steve aboard", until(60, this::seated));
			check("facing the bow", ctx.computeOnClient(mc -> Math.abs(net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot() - mc.player.getVehicle().getYRot())) < 5));
		}
		meet("both_in");
		pause(10);
		shot("u_together");
		Vec3 from = me();
		if (host) {
			ctx.runOnClient(mc -> mc.player.setXRot(-15f));
			ctx.getInput().holdKey(options -> options.keyUp);
			pause(100); // longer than the four seconds a server gives to whoever hovers
			ctx.getInput().releaseKey(options -> options.keyUp);
			pause(100);
		} else {
			// Seen from the other seat: no step back while it flies.
			double back = 0;
			Vec3 last = me();
			for (int i = 0; i < 90; i++) {
				tick();
				Vec3 now = me();
				if (i > 25) back = Math.max(back, last.x - now.x > 0 == from.x - now.x > 0 ? 0 : last.distanceTo(now));
				last = now;
				if (i == 60) shot("u_flying");
			}
			check("no jolt for the passenger (" + back + ")", back < 0.3);
			pause(110);
		}
		check("far together (" + from.distanceTo(me()) + ")", seated() && from.distanceTo(me()) > 60 && players(here()) == 2);
		check("the server agrees", agrees(host ? TONY : STEVE));
		meet("flown");
		// The pilot leaves: the other one takes over.
		if (host) {
			check("the pilot is out", getsOut());
			check("and alive on the ground", until(400, () -> ctx.computeOnClient(mc -> mc.player.onGround() && mc.player.isAlive())));
			meet("handed");
		} else {
			until(100, () -> ctx.computeOnClient(mc -> mc.player.getVehicle() != null && mc.player.getVehicle().getControllingPassenger() == mc.player));
			Vec3 mine = me();
			ctx.getInput().holdKey(options -> options.keyUp);
			pause(50);
			ctx.getInput().releaseKey(options -> options.keyUp);
			pause(40);
			check("the passenger takes the controls (" + mine.distanceTo(me()) + ")", seated() && mine.distanceTo(me()) > 25);
			check("the server agrees again", agreeSoon(STEVE));
			meet("handed");
			// Gone with it, back with it.
			Vec3 parked = me();
			leave();
			connect();
			check("back in the seat (" + parked.distanceTo(me()) + ")", until(60, this::seated) && parked.distanceTo(me()) < 3);
		}
		meet("end");
		if (!host) leave();
	}

	/** How many of the crew are aboard, as this game sees it. */
	private int crewAboard() {
		return ctx.computeOnClient(mc -> {
			int count = 0;
			for (Entity e : mc.level.entitiesForRendering()) if (e instanceof com.mcumod.phases.phase3.crew.CrewMate mate && mate.getVehicle() instanceof com.mcumod.phases.phase3.space.Benatar) count++;
			return count;
		});
	}

	/** Tony has a crew; Steve comes aboard, and one of them stands up for him. */
	private static final ResourceKey<Level> SECOND = com.mcumod.phases.multiverse.Universes.in(Level.OVERWORLD, 1);

	private String[] breach(String what) {
		String report = "breach_" + (host ? "tony_" : "steve_") + reports++;
		server("breach " + report + " " + what);
		await(report);
		return read(report).trim().split(" ");
	}

	/** Asked now and then: a server throws out whoever sends too many commands. */
	private boolean breached(String what, int at, String answer) {
		for (int i = 0; i < 45; i++) {
			if (breach(what)[at].equals(answer)) return true;
			pause(20);
		}
		return false;
	}

	/** Steve goes to the second universe and Tony stays in ours: each in his own world, on the same server. */
	private void universes() {
		meet("joined");
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "kill @e[type=minecraft:slime]", "gamemode survival @a", "time set noon"}) server(rule);
			place(TONY, "minecraft:overworld", "63.5 -60 -16.5 30 0");
			place(STEVE, "minecraft:overworld", "60.5 -60 -16.5 0 0");
			pause(40);
			breach("build");
			breach("touch Tony");
			check("its screen opens", until(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.BreacherScreen)));
			ctx.runOnClient(mc -> {
				net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.mcumod.phases.multiverse.BreacherPayload.Wish(new net.minecraft.core.BlockPos(60, -60, -10), com.mcumod.phases.multiverse.BreacherPayload.Wish.SWITCH));
				if (mc.gui.screen() != null) mc.gui.screen().onClose();
			});
			check("it opens", breached("tell", 0, "true"));
		}
		meet("open");
		check("both see the way", until(200, () -> ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e instanceof com.mcumod.phases.phase2.entity.SlingPortal) return true;
			return false;
		})));
		pause(40);
		shot("a_way");
		meet("seen");
		if (!host) {
			check("where the server has him", arrived());
			ctx.getInput().holdKey(options -> options.keyUp);
			until(80, () -> here().equals(SECOND));
			ctx.getInput().releaseKey(options -> options.keyUp);
			check("Steve is in the second universe", here().equals(SECOND));
			pause(40);
			shot("b_beyond");
		}
		meet("apart");
		check("each alone in his own", until(60, () -> players(here()) == 1) && here().equals(host ? Level.OVERWORLD : SECOND));
		check("the server agrees", until(60, () -> agrees(host ? TONY : STEVE)));
		if (!host) {
			server("execute in " + SECOND.identifier() + " run setblock 70 -60 -30 minecraft:gold_block");
			check("what is built there is there", breached("gold", 1, "true"));
			check("and not in ours", breach("gold")[0].equals("false"));
		}
		meet("built");
		if (!host) {
			leave();
			pause(20);
			connect();
			check("gone and come back: still in the second", until(200, () -> here().equals(SECOND)));
			server("damage Steve 1000");
			check("dead there", until(100, () -> ctx.computeOnClient(mc -> mc.player.isDeadOrDying())));
			ctx.runOnClient(mc -> mc.player.respawn());
			check("alive again in ours, where the world begins", until(300, () -> ctx.computeOnClient(mc -> mc.player.isAlive() && mc.level.dimension().equals(Level.OVERWORLD))));
		}
		meet("home");
		if (host) {
			place(TONY, "minecraft:overworld", "63.5 -60 -16.5 30 0");
			place(STEVE, "minecraft:overworld", "60.5 -60 -16.5 0 0");
			pause(40);
		}
		meet("together");
		check("both see each other again", until(200, () -> players(here()) == 2));
		if (host) {
			breach("dry");
			check("without current it closes", breached("tell", 0, "false"));
		}
		meet("end");
		if (!host) leave();
	}

	private void crew() {
		if (host) prepare();
		round("start", "none", "none");
		if (host) {
			server("summon mcu:benatar 60.5 -60 -10.5");
			server("execute as Tony run mcu crew");
		}
		place(TONY, "minecraft:overworld", "64.5 -60 -10.5 90 5");
		pause(40);
		if (host) climbAboard();
		check("the four aboard with Tony, for everybody to see", until(100, () -> crewAboard() == 4));
		meet("tony_in");
		if (!host) {
			place(STEVE, "minecraft:overworld", "56.5 -60 -10.5 -90 5");
			pause(15);
			climbAboard();
			check("Steve aboard", until(60, this::seated));
		}
		meet("both_in");
		check("one of them gave up their seat", until(60, () -> crewAboard() == 3));
		pause(30); // on purpose: long enough for them to try and come back
		check("and does not take it back", crewAboard() == 3 && seated());
		shot("crew_together");
		meet("seen");
		if (!host) {
			check("out", getsOut());
			place(STEVE, "minecraft:overworld", "50.5 -60 -10.5 -90 5");
		}
		meet("out");
		check("the seat is theirs again", until(100, () -> crewAboard() == 4));
		if (host) {
			ctx.getInput().holdKey(options -> options.keyUp);
			pause(60);
			ctx.getInput().releaseKey(options -> options.keyUp);
			check("they fly with their captain", crewAboard() == 4);
		}
		meet("end");
		if (!host) leave();
	}

	/** The key is held until one is out, as anybody would: a server that hangs sees nothing of a key pressed and let go in between two of its ticks. */
	private boolean getsOut() {
		ctx.getInput().holdKey(options -> options.keyShift);
		boolean out = until(40, () -> !seated());
		ctx.getInput().releaseKey(options -> options.keyShift);
		return out;
	}

	private boolean out() {
		return ctx.computeOnClient(mc -> com.mcumod.phases.phase3.space.Space.isSpace(mc.level));
	}

	private void trace(String when) {
		ctx.runOnClient(mc -> com.mcumod.McuMod.LOGGER.info("[trace] {}: {} {} looks {} {}, moves {}", when, mc.level.dimension().identifier(), mc.player.position(), mc.player.getYRot(), mc.player.getXRot(),
				mc.player.getVehicle() == null ? null : mc.player.getVehicle().getDeltaMovement()));
	}

	private void seam(String way) {
		check(way + ": " + ShipScenes.Watch.crossings + " world change, " + ShipScenes.Watch.screens + " frames with a screen", ShipScenes.Watch.crossings == 1 && ShipScenes.Watch.screens == 0);
		check(way + ": " + ShipScenes.Watch.alone + " frames out of the seat, " + ShipScenes.Watch.loose + " beside it", ShipScenes.Watch.alone + ShipScenes.Watch.loose == 0);
		check(way + ": nothing jumps (" + ShipScenes.Watch.worst + "), " + com.mcumod.client.render.ShipCrossing.waited() + " ticks in the stand-in, " + ShipScenes.Watch.atCrossing / 1000000 + " ms", ShipScenes.Watch.jump <= 0);
		check(way + ": the ship goes on, without a stop or a step back (" + ShipScenes.Watch.still + " slow in a row, " + ShipScenes.Watch.back + " backwards;" + ShipScenes.Watch.moves + ")", ShipScenes.Watch.wentOn());
		check(way + ": the view goes on through it (" + ShipScenes.Watch.carrying() + ")", ShipScenes.Watch.carried());
		check(way + ": together, once each", until(60, () -> players(here()) == 2));
		check(way + ": the server agrees", agreeSoon(host ? TONY : STEVE));
	}

	/** Tony takes Steve to space and back. */
	private void space() {
		ShipScenes.Watch.register();
		if (host) prepare();
		round("start", "none", "none");
		if (host) server("summon mcu:benatar 60.5 -60 -10.5");
		place(TONY, "minecraft:overworld", "64.5 -60 -10.5 90 5");
		pause(20);
		if (host) climbAboard();
		check("Tony aboard", until(60, () -> host ? seated() : ctx.computeOnClient(mc -> com.mcumod.phases.phase3.space.Benatar.carries(other(mc)))));
		meet("tony_in");
		if (!host) {
			place(STEVE, "minecraft:overworld", "56.5 -60 -10.5 -90 5");
			pause(15);
			climbAboard();
			check("Steve aboard", until(60, this::seated));
		}
		meet("both_in");
		if (host) {
			ctx.runOnClient(mc -> mc.player.setXRot(-60f));
			ctx.getInput().holdKey(options -> options.keyUp);
			ctx.getInput().holdKey(options -> options.keyJump);
		}
		pause(60);
		ShipScenes.Watch.start();
		check("in space", until(900, this::out));
		pause(host ? 10 : 25);
		if (host) {
			ctx.getInput().releaseKey(options -> options.keyJump);
			ctx.getInput().releaseKey(options -> options.keyUp);
		}
		pause(60);
		shot("w_space");
		ShipScenes.Watch.on = false;
		seam("up");
		meet("up");
		ShipScenes.Watch.start();
		if (host) {
			ctx.runOnClient(mc -> mc.player.setXRot(75f));
			ctx.getInput().holdKey(options -> options.keyUp);
		}
		trace("diving");
		check("home", until(400, () -> !out()));
		trace("back");
		for (int i = 0; i < 6; i++) {
			pause(20);
			trace("down " + i);
		}
		double low = ctx.computeOnClient(mc -> mc.player.getY());
		check("on the way down, looking at the Earth (" + low + ")", low < 600);
		ShipScenes.Watch.on = false;
		shot("w_home");
		if (host) ctx.getInput().releaseKey(options -> options.keyUp);
		pause(60);
		seam("down");
		meet("whole");
		if (!host) {
			// Nothing of the crossing may hold anyone in their seat.
			check("gets out like before", getsOut());
		}
		meet("end");
		if (!host) leave();
	}

	/** Both in space: Steve goes out in a suit, comes back aboard, and they jump to Vormir together. */
	private void outside() {
		ShipScenes.Watch.register();
		if (host) prepare();
		round("start", "none", "none");
		if (host) {
			for (String who : new String[]{TONY, STEVE}) {
				server("item replace entity " + who + " armor.head with mcu:space_suit_helmet");
				server("item replace entity " + who + " armor.chest with mcu:space_suit_chestplate[mcu:oxygen_tanks=[5000,6000]]");
				server("item replace entity " + who + " armor.legs with mcu:space_suit_leggings");
				server("item replace entity " + who + " armor.feet with mcu:space_suit_boots");
			}
			server("gamemode survival @a");
		}
		place(TONY, "mcu:space", "-146 90 -480 90 5");
		if (!host) place(STEVE, "mcu:space", "-154 90 -480 -90 5");
		check("both in space", until(200, () -> out() && players(here()) == 2));
		pause(30);
		if (host) server("execute in mcu:space run summon mcu:benatar -150 90 -480 {Rotation:[180f,0f]}");
		pause(20);
		meet("afloat");
		place(host ? TONY : STEVE, "mcu:space", host ? "-146 90 -480 90 5" : "-154 90 -480 -90 5");
		pause(15);
		if (host) climbAboard();
		check("Tony aboard", until(60, () -> host ? seated() : ctx.computeOnClient(mc -> com.mcumod.phases.phase3.space.Benatar.carries(other(mc)))));
		meet("tony_in");
		// Afloat, longer than a server lets anybody hover.
		Vec3 before = me();
		pause(110);
		if (!host) check("Steve floats (" + before.distanceTo(me()) + ")", before.distanceTo(me()) < 1.5 && !seated());
		check("he breathes", ctx.computeOnClient(mc -> mc.player.getHealth() >= mc.player.getMaxHealth()));
		if (host) check("seen in the suit from the ship", ctx.computeOnClient(mc -> com.mcumod.phases.phase3.space.Oxygen.suited(other(mc))));
		shot("x_suit");
		if (!host) {
			check("the server agrees outside", agreeSoon(STEVE));
			climbAboard();
			check("Steve aboard", until(60, this::seated));
		}
		meet("both_in");
		if (host) ctx.runOnClient(mc -> {
			mc.player.setYRot((float) Math.toDegrees(Math.atan2(150, -2220)));
			mc.player.setXRot(0);
		});
		pause(30);
		if (!host) server("landless Steve");
		meet("landless");
		ShipScenes.Watch.start();
		Vec3 from = me();
		if (host) ctx.getInput().holdKey(options -> options.keySprint);
		pause(70);
		if (host) ctx.getInput().releaseKey(options -> options.keySprint);
		pause(30);
		ShipScenes.Watch.on = false;
		check("they jump together (" + from.distanceTo(me()) + ")", from.distanceTo(me()) > 1200 && seated() && players(here()) == 2);
		check("frames out of the seat: " + ShipScenes.Watch.alone + ", beside it: " + ShipScenes.Watch.loose, ShipScenes.Watch.alone + ShipScenes.Watch.loose <= 4);
		check("the server agrees after it", agreeSoon(host ? TONY : STEVE));
		shot("x_jumped");
		meet("jumped");
		passenger();
		meet("end");
		if (!host) leave();
	}

	/**
	 * Out of the jump, the land is there for Tony, who flies on, and not for Steve yet: he goes along all the same, looking around, and nothing leaps once
	 * it is there for him too.
	 */
	private void passenger() {
		if (host) {
			ctx.getInput().holdKey(options -> options.keyUp);
			await("steve_landed");
			ctx.getInput().releaseKey(options -> options.keyUp);
			return;
		}
		ShipScenes.trace();
		Vec3 out = me();
		check("no land for Steve yet", !landed());
		ctx.runOnClient(mc -> ShipScenes.TRACE.clear());
		for (int i = 0; i < 300 && out.distanceTo(me()) < 40; i++) {
			float turned = i / 40 % 2 == 0 ? ShipScenes.TURNS : -ShipScenes.TURNS;
			ctx.runOnClient(mc -> mc.player.setXRot(mc.player.getXRot() + turned));
			tick();
		}
		check("without it he goes along with Tony (" + out.distanceTo(me()) + ")", out.distanceTo(me()) >= 40 && !landed());
		server("landless");
		check("the land comes", until(200, this::landed));
		pause(20);
		var steps = ctx.computeOnClient(mc -> java.util.List.copyOf(ShipScenes.TRACE));
		signal("steve_landed", "");
		int stuck = 0;
		double behind = 0, back = 0, most = 0;
		Vec3 way = me().subtract(out).normalize();
		for (int i = 0; i < steps.size(); i++) {
			if (!steps.get(i).ticked()) stuck++;
			behind = Math.max(behind, steps.get(i).behind());
			if (i == 0) continue;
			Vec3 moved = steps.get(i).at().subtract(steps.get(i - 1).at());
			back = Math.max(back, -moved.dot(way));
			most = Math.max(most, moved.length());
		}
		check(String.format(java.util.Locale.ROOT, "he is not stuck in his seat (%d ticks of %d), nor in the look he had (%.1f behind)", stuck, steps.size(), behind), stuck == 0 && behind < ShipScenes.TURNS * 1.5);
		// Word of the ship may come late, and is made up for over three ticks: a third of that way at once, never all of it.
		check(String.format(java.util.Locale.ROOT, "no step back and no leap for the passenger (%.2f back, %.2f at once)", back, most), back < 0.3 && most < com.mcumod.phases.phase3.space.ShipFlight.SPACE_CRUISE * 3);
		check("the server agrees with the passenger", agreeSoon(STEVE));
	}

	private boolean landed() {
		return ctx.computeOnClient(mc -> mc.player.getVehicle() != null && ShipScenes.hasLand(mc.player.getVehicle().getBoundingBox()));
	}

	/** One of them in the body of Vision, seen by the other; then a snap, again and again until the other one is gone. */
	/** A mind out of its body: nothing of it reaches those who do not know the mystic arts. */
	private void astral() {
		if (host) prepare();
		round("spirit", "mystic", "none");
		check("each sees the other", until(60, () -> ctx.computeOnClient(mc -> other(mc) != null)));
		meet("together");
		if (host) tap(Reserve.key(ctx, ActionSlot.SLOT_7));
		check("the body stays there, for both", until(60, () -> beyond(here(), EntityTypes.MANNEQUIN) == 1));
		if (host) check("out", until(40, () -> ctx.computeOnClient(mc -> com.mcumod.phases.phase2.astral.Astral.is(mc.player))));
		else check("Steve's game is not even told of the spirit", until(40, () -> ctx.computeOnClient(mc -> other(mc) == null)));
		pause(30);
		if (!host) check("nor later", ctx.computeOnClient(mc -> other(mc) == null));
		shot("a_unseen");
		meet("unseen");
		if (host) server("kit Steve mystic");
		if (!host) {
			check("once he has learnt, he sees it", until(80, () -> ctx.computeOnClient(mc -> other(mc) != null && com.mcumod.phases.phase2.astral.Astral.is(other(mc)))));
			pause(10);
			shot("b_seen");
		}
		meet("seen");
		if (host) server("kit Steve none");
		if (!host) check("and no more without the arts", until(80, () -> ctx.computeOnClient(mc -> other(mc) == null)));
		meet("forgotten");
		if (host) tap(Reserve.key(ctx, ActionSlot.SLOT_7));
		check("back, for both", until(80, () -> beyond(here(), EntityTypes.MANNEQUIN) == 0
				&& ctx.computeOnClient(mc -> other(mc) != null && !com.mcumod.phases.phase2.astral.Astral.is(host ? mc.player : other(mc)))));
		meet("back");
		if (!host) leave();
	}

	private static Entity mannequin(Minecraft mc) {
		for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.MANNEQUIN) return e;
		return null;
	}

	private Vec3 standing(boolean itself) {
		return ctx.computeOnClient(mc -> {
			Entity e = itself ? (host ? mc.player : other(mc)) : mannequin(mc);
			return e == null ? Vec3.ZERO : e.position();
		});
	}

	/** The tricks of Tony, for the one who watches. */
	/** What Wanda does to another player: half of the harm, held for a moment only, and a sight that blurs. */
	private void chaos() {
		if (host) {
			server("gamerule spawn_mobs false");
			server("kill @e[type=minecraft:slime]");
		}
		round("chaos_bolt", "chaos", "none");
		if (host) tap(Keys.PRIMARY);
		if (!host) {
			check("a bolt hurts another player (" + pendingHealth + ", " + health() + ")", until(60, () -> health() < pendingHealth));
			check("half as much as anybody else", pendingHealth - health() < 6.5f && pendingHealth - health() > 2);
		}
		meet("bolted");

		round("chaos_dread", "chaos", "none");
		if (host) tap(Keys.ULTIMATE);
		if (!host) {
			check("afraid, one sees red", until(60, () -> ctx.computeOnClient(mc -> com.mcumod.client.render.chaos.ChaosClient.fear()) > 0.5f));
			pause(12);
			shot("a_dread");
			check("and badly", ctx.computeOnClient(mc -> mc.player.hasEffect(net.minecraft.world.effect.MobEffects.NAUSEA)));
			check("without harm", health() == pendingHealth);
			Vec3 from = ctx.computeOnClient(mc -> mc.player.position());
			ctx.getInput().holdKey(options -> options.keyRight);
			pause(15);
			ctx.getInput().releaseKey(options -> options.keyRight);
			check("but one goes where one likes", ctx.computeOnClient(mc -> mc.player.position()).distanceTo(from) > 1);
			check("it passes", until(160, () -> ctx.computeOnClient(mc -> com.mcumod.client.render.chaos.ChaosClient.fear()) == 0));
		}
		meet("afraid");

		round("chaos_grasp", "chaos", "none");
		double ground = ctx.computeOnClient(mc -> other(mc).getY());
		if (host) {
			ctx.getInput().holdKey(Keys.SECONDARY);
			pause(8);
			aim(-25);
		}
		check("lifted, for both", until(40, () -> ctx.computeOnClient(mc -> (host ? other(mc) : mc.player).getY()) > ground + 0.8));
		shot("b_lifted");
		if (host) {
			check("put down by itself before long", until(60, () -> ctx.computeOnClient(mc -> other(mc).getY()) < ground + 0.3));
			ctx.getInput().releaseKey(Keys.SECONDARY);
		}
		meet("lifted");

		round("chaos_shield", "chaos", "chaos");
		if (host) ctx.getInput().holdKey(Keys.UTILITY);
		pause(10);
		if (!host) {
			check("the other one sees the shield", ctx.computeOnClient(mc -> com.mcumod.phases.chaos.Ward.holds(other(mc))));
			shot("c_shield");
			tap(Keys.PRIMARY);
		}
		pause(15);
		if (host) {
			check("and their bolt stops on it", health() == pendingHealth);
			ctx.getInput().releaseKey(Keys.UTILITY);
		}
		meet("done");
		if (!host) leave();
	}

	private float starlight() {
		return ctx.computeOnClient(mc -> mc.player.getAttachedOrCreate(McuAttachments.RESOURCES).get(com.mcumod.phases.cosmic.CosmicPath.ENERGY));
	}

	/** Tony has a star in the body: what it does to Steve, what he takes from him, and what Steve sees. */
	private void cosmic() {
		if (host) {
			server("gamerule spawn_mobs false");
			server("kill @e[type=minecraft:slime]");
		}
		round("photon_blast", "cosmic", "none");
		if (host) tap(Keys.PRIMARY);
		else {
			check("a ray hurts another player (" + pendingHealth + ", " + health() + ")", until(60, () -> health() < pendingHealth));
			check("half as much as anybody else (" + (pendingHealth - health()) + ")", Math.abs(pendingHealth - health() - 7.5f * 1.595f / 2) < 0.3f); // 1.595: the last level, and all of the tree
		}
		meet("struck");

		round("cosmic_absorb", "cosmic", "chaos");
		float before = 0;
		if (host) {
			aim(-80); // at nobody: only to have room for more
			for (int i = 0; i < 5; i++) {
				tap(Keys.PRIMARY);
				pause(12);
			}
			aim(0);
			pause(3);
			before = starlight();
			ctx.getInput().holdKey(Keys.SECONDARY);
		}
		meet("absorbing");
		if (!host) {
			check("the other one sees it", until(40, () -> ctx.computeOnClient(mc -> com.mcumod.phases.cosmic.CosmicPath.absorbs(other(mc)))));
			shot("a_absorbs");
			float mana = ctx.computeOnClient(mc -> mc.player.getAttachedOrCreate(McuAttachments.RESOURCES).get(com.mcumod.core.abilities.ResourceType.MYSTIC_MANA));
			tap(Keys.PRIMARY);
			check("their magic goes with it (" + mana + ")", until(60, () -> ctx.computeOnClient(mc -> mc.player.getAttachedOrCreate(McuAttachments.RESOURCES).get(com.mcumod.core.abilities.ResourceType.MYSTIC_MANA)) < mana - 3));
			pause(20);
		}
		meet("fired");
		if (host) {
			float had = before;
			check("a bolt of chaos does not hurt (" + pendingHealth + ", " + health() + ")", health() >= pendingHealth);
			check("it is energy (" + had + ", " + starlight() + ")", until(40, () -> starlight() > had + 15));
			ctx.getInput().releaseKey(Keys.SECONDARY);
		}
		meet("absorbed");

		round("inner_star", "cosmic", "none");
		if (host) tap(Keys.ULTIMATE);
		check("both see the star", until(60, () -> ctx.computeOnClient(mc -> com.mcumod.phases.cosmic.CosmicPath.burns(host ? mc.player : other(mc)))));
		pause(15);
		shot("b_star");
		meet("done");
		if (!host) leave();
	}

	/** Tony has a symbiote: what Steve sees of it, and what it does to him. */
	private void symbiote() {
		if (host) {
			server("gamerule spawn_mobs false");
			server("kill @e[type=minecraft:slime]");
		}
		bitten("symbiote_out");
		near("out");
		if (host) tap(Keys.HELMET);
		check("both see it come out", until(40, () -> ctx.computeOnClient(mc -> com.mcumod.phases.symbiote.Symbiote.isOut(host ? mc.player : other(mc)))));
		pause(24);
		shot("a_out");
		if (host) tap(Keys.PRIMARY);
		else {
			check("its claws hurt another player (" + pendingHealth + ", " + health() + ")", until(60, () -> health() < pendingHealth));
			check("half as much as anybody else", Math.abs(pendingHealth - health() - 3) < 0.3);
		}
		meet("clawed");

		bitten("symbiote_lash");
		double far = ctx.computeOnClient(mc -> mc.player.distanceTo(other(mc)));
		if (host) tap(Keys.SECONDARY);
		else shot("b_lash");
		check("the tendril brings them close, for both (" + far + ")", until(50, () -> ctx.computeOnClient(mc -> mc.player.distanceTo(other(mc))) < far - 1 || ctx.computeOnClient(mc -> mc.player.distanceTo(other(mc))) < 3));
		meet("lashed");

		bitten("symbiote_shield");
		if (host) ctx.getInput().holdKey(Keys.UTILITY);
		check("both know of the shield", until(40, () -> ctx.computeOnClient(mc -> com.mcumod.phases.symbiote.SymbiotePowers.shields(host ? mc.player : other(mc)))));
		pause(8);
		shot("c_shield");
		meet("shielded");
		if (host) ctx.getInput().releaseKey(Keys.UTILITY);

		bitten("symbiote_devour");
		near("devour");
		if (host) {
			server("damage Steve 10 minecraft:generic");
			pause(15);
			float food = ctx.computeOnClient(mc -> com.mcumod.phases.symbiote.Symbiote.food(mc.player));
			meet("weak");
			tap(Keys.SLOT_5);
			pause(15);
			float now = ctx.computeOnClient(mc -> com.mcumod.phases.symbiote.Symbiote.food(mc.player));
			check("another player is no meal (" + food + ", " + now + ")", now <= food);
		} else {
			pause(15);
			float before = health();
			meet("weak");
			check("bitten, not eaten (" + before + ", " + health() + ")", until(40, () -> health() < before) && Math.abs(before - health() - 3) < 0.6);
		}
		meet("bitten");

		bitten("symbiote_friends");
		if (host) {
			server("team add pals");
			server("team modify pals friendlyFire false");
			server("team join pals @a");
			pause(10);
			tap(Keys.SECONDARY);
			pause(30);
			tap(Keys.PRIMARY);
		}
		pause(host ? 10 : 60);
		if (!host) check("a friend is neither pulled nor hurt", health() == pendingHealth);
		meet("spared");
		if (host) {
			server("team remove pals");
			pause(20); // what is still to be said to the server is said
			leave();
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(20);
			connect();
			check("back, it is under the skin", until(100, () -> ctx.computeOnClient(mc -> mc.player != null && !com.mcumod.phases.symbiote.Symbiote.form(mc.player).isSeen() && com.mcumod.phases.symbiote.Symbiote.food(mc.player) > 0)));
		}
		meet("end");
		if (!host) leave();
	}

	/** Steve within reach of its claws. */
	private void near(String when) {
		if (host) place(STEVE, "minecraft:overworld", "60.5 -60 -1.9 0 0");
		check("they stand close", until(60, () -> ctx.computeOnClient(mc -> mc.player.distanceTo(other(mc))) < 3));
		pause(5);
		meet("near_" + when);
	}

	/** Each at their place, and its symbiote out. */
	private void bitten(String name) {
		round(name, "symbiote", "none");
		if (host && !ctx.computeOnClient(mc -> com.mcumod.phases.symbiote.Symbiote.isOut(mc.player)) && !name.equals("symbiote_out")) {
			tap(Keys.HELMET);
			pause(24);
		}
		meet(name + "_ready");
	}

	/** Looks up or down, without turning. */
	private void aim(float pitch) {
		ctx.runOnClient(mc -> mc.player.setXRot(pitch));
		pause(2);
	}

	private void lokiPath() {
		if (host) {
			server("gamerule spawn_mobs false");
			server("kill @e[type=minecraft:slime]");
			server("time set 12500");
		}
		round("tricks", "loki", "none");
		if (host) place(STEVE, "minecraft:overworld", "66.5 -60 -5.5 60 0");
		pause(20);
		check("each sees the other", until(60, () -> ctx.computeOnClient(mc -> other(mc) != null)));
		meet("together");
		if (host) tap(Keys.SECONDARY);
		check("the double is there, for both", until(60, () -> beyond(here(), EntityTypes.MANNEQUIN) == 1));
		pause(12);
		if (!host) check("with his name, his skin and what he holds", ctx.computeOnClient(mc -> {
			var one = (net.minecraft.client.entity.ClientMannequin) mannequin(mc);
			var he = (net.minecraft.client.player.AbstractClientPlayer) other(mc);
			return one != null && he != null && one.getDisplayName().getString().equals(he.getDisplayName().getString()) && one.getMainHandItem().is(he.getMainHandItem().getItem()) && he.getSkin().body().equals(mc.getConnection().getPlayerInfo(one.getProfile().partialProfile().id()).getSkin().body())
					&& net.minecraft.world.item.ItemStack.isSameItem(one.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD), he.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD))
					&& he.getMainHandItem().is(com.mcumod.phases.story.item.StoryItems.LOKI_DAGGER);
		}));
		pause(20);
		shot("a_double");
		meet("double_seen");

		// They change places, for both: once it has walked as far as it goes.
		for (int still = 0; still < 10; ) {
			Vec3 was = standing(false);
			tick();
			still = standing(false).distanceTo(was) < 0.01 ? still + 1 : 0;
		}
		Vec3 he = standing(true), its = standing(false);
		meet("places_known");
		if (host) tap(Keys.ULTIMATE);
		check("each where the other was, for both", until(60, () -> standing(true).distanceTo(its) < 1.5 && standing(false).distanceTo(he) < 1.5));
		shot("b_exchange");
		meet("exchanged");

		if (host) tap(Keys.UTILITY);
		check("he vanishes, for both", until(40, () -> ctx.computeOnClient(mc -> com.mcumod.phases.loki.Vanish.is(host ? mc.player : other(mc)))));
		if (!host) {
			check("and nothing of him is drawn", ctx.computeOnClient(mc -> !mc.getEntityRenderDispatcher().shouldRender(other(mc), mc.gameRenderer.mainCamera().getCullFrustum(), 0, 0, 0, 1f)));
			pause(5);
			shot("c_vanished");
		}
		meet("vanished");
		check("seen again, for both", until(140, () -> ctx.computeOnClient(mc -> !com.mcumod.phases.loki.Vanish.is(host ? mc.player : other(mc)))));
		meet("seen_again");

		// A rival strikes a double.
		until(600, () -> beyond(here(), EntityTypes.MANNEQUIN) == 0); // the one they changed places with
		round("struck", "loki", "none");
		if (host) {
			server("fill 60 -60 -3 60 -58 -3 minecraft:glass");
			place(STEVE, "minecraft:overworld", "62.7 -60 -1.7 90 5");
			pause(20);
			tap(Keys.SECONDARY);
			pause(40);
		}
		meet("in_front");
		if (!host) {
			check("the double stops at the glass, at " + standing(false), standing(false).z < -1 && standing(false).z > -3);
			ctx.getInput().holdKey(options -> options.keyAttack);
			pause(2);
			ctx.getInput().releaseKey(options -> options.keyAttack);
			check("whoever strikes it is blinded", until(40, () -> ctx.computeOnClient(mc -> mc.player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS))));
			check("without harm (" + health() + ")", health() == pendingHealth);
		}
		check("and it is gone, for both", until(60, () -> beyond(here(), EntityTypes.MANNEQUIN) == 0));
		meet("burst");

		// Dead, he leaves none.
		if (host) {
			pause(130);
			tap(Keys.SECONDARY);
		}
		check("another, for both", until(200, () -> beyond(here(), EntityTypes.MANNEQUIN) == 1));
		meet("another");
		if (host) server("kill Tony");
		check("dead, he leaves none, for both", until(60, () -> beyond(here(), EntityTypes.MANNEQUIN) == 0));
		meet("none_left");
		if (host) {
			pause(25);
			ctx.runOnClient(mc -> mc.player.respawn());
			until(100, () -> ctx.computeOnClient(mc -> mc.player != null && mc.player.isAlive()));
		}
		meet("done");
		disguised();
		if (!host) leave();
	}

	/** With four arms and a red face besides: a double has both, somebody else's face hides both, and a claw that closes on anybody gives him away. */
	private void disguised() {
		round("disguised", "masked", "none");
		if (host) {
			place(STEVE, "minecraft:overworld", "64.1 -60 -3.1 45 3");
			server("fill 60 -60 -3 60 -58 -3 minecraft:air");
			server("kill @e[type=minecraft:item]");
			server("time set noon");
			server("summon minecraft:husk 60.5 -60 -5.5 {PersistenceRequired:1b,IsBaby:0b,attributes:[{id:\"minecraft:movement_speed\",base:0}]}"); // one that a claw can move
		}
		pause(20);
		check("his arms and his red face, for both", until(60, () -> ctx.computeOnClient(mc -> dressed(host ? mc.player : other(mc)))));
		if (host) {
			server("stab behind");
			await("behind");
			String[] lost = read("behind").split(" ");
			check("the dagger is worse from behind, a claw is not (" + String.join(", ", lost) + ")", Math.abs(Float.parseFloat(lost[0]) - 15) < 0.1 && Math.abs(Float.parseFloat(lost[1]) - 10) < 0.1);
			tap(Keys.SECONDARY);
		}
		check("a double has them too, for both", until(60, () -> ctx.computeOnClient(mc -> dressed(mannequin(mc)))));
		pause(25);
		shot("d_double_dressed");
		meet("double_dressed");
		if (host) {
			ctx.getInput().holdKey(options -> options.keyShift);
			pause(4);
			tap(Keys.UTILITY);
			ctx.getInput().releaseKey(options -> options.keyShift);
		}
		check("he has the face of the husk, for both", until(60, () -> ctx.computeOnClient(mc -> borrowed(host ? mc.player : other(mc)))));
		if (!host) {
			check("and nothing of him is left to see", ctx.computeOnClient(mc -> {
				Entity shown = com.mcumod.client.render.loki.FaceView.of(other(mc), 1f);
				return shown.getType() == EntityTypes.HUSK && !(mc.getEntityRenderDispatcher().getRenderer(shown).createRenderState(shown, 1f) instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState);
			}));
			pause(30); // the smoke of it
			shot("d_borrowed_face");
		}
		meet("face_seen");
		if (host) {
			server("item replace entity Tony weapon.mainhand with minecraft:air");
			pause(15);
			tap(Keys.SECONDARY);
		}
		check("a claw closes on somebody: he is himself again, for both", until(60, () -> ctx.computeOnClient(mc -> !borrowed(host ? mc.player : other(mc)))));
		check("and holds them", until(60, () -> ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.HUSK && e.getY() > -59.8) return true;
			return false;
		})));
		shot("d_given_away");
		meet("given_away");
	}

	private static boolean borrowed(Player one) {
		return one != null && com.mcumod.phases.loki.BorrowedFace.of(one) != null;
	}

	/** Seen with mechanical arms and the face of the Red Skull. */
	private static boolean dressed(Entity one) {
		return one != null && com.mcumod.client.render.octopus.ArmsView.isWorn(one) && com.mcumod.client.render.octopus.ArmsView.reach(one) > 0 && red(one);
	}

	private static boolean red(Entity one) {
		return com.mcumod.phases.skull.RedFace.shows(one) && Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(one).createRenderState(one, 1f)
				instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState state && state.getDataOrDefault(com.mcumod.client.render.skull.RedFaceLayer.SHOWN, false);
	}

	/** Tony has the face, the pistol and the voice of the Red Skull: what Steve sees of him, what he takes, who has beaten him, and two who command. */
	private void skull() {
		quiet();
		round("face", "skull", "none");
		if (host) {
			server("gamerule natural_health_regeneration false");
			server("gamerule pvp true");
			place(STEVE, "minecraft:overworld", "60.9 -60 -1.6 0 2");
		}
		pause(20);
		BooleanSupplier red = () -> ctx.computeOnClient(mc -> (host ? mc.player : other(mc)) instanceof Player he && red(he));
		check("a red face, for both", until(60, red));
		if (!host) shot("a_face");
		meet("face_seen");
		if (host) tap(Keys.HELMET);
		check("the mask is on, for both", until(60, () -> !red.getAsBoolean()));
		if (!host) shot("a_masked");
		meet("mask_seen");
		if (host) tap(Keys.HELMET);
		check("and off, for both", until(60, red));
		meet("bare_again");

		// The ray, then the charge, from the side.
		if (host) {
			place(STEVE, "minecraft:overworld", "67.5 -60 -4 90 4");
			server("summon minecraft:husk 60.5 -60 -9.5 {NoAI:1b,PersistenceRequired:1b,Health:500f,attributes:[{id:\"minecraft:max_health\",base:500},{id:\"minecraft:armor\",base:0}]}");
			pause(20);
		}
		meet("aside");
		BooleanSupplier ray = () -> ctx.computeOnClient(mc -> (host ? mc.player : other(mc)) instanceof Player he && he.getAttached(com.mcumod.phases.skull.SkullAttachments.RAY) != null);
		if (host) keep(Keys.ULTIMATE, 5);
		check("a ray, for both", until(60, ray));
		if (!host) {
			check("which stops where somebody stands", until(20, () -> ctx.computeOnClient(mc -> other(mc).getAttached(com.mcumod.phases.skull.SkullAttachments.RAY) instanceof com.mcumod.phases.skull.SkullAttachments.Ray it && Math.abs(it.length() - 10) < 1.2)));
			pause(5);
			shot("b_ray");
		}
		meet("ray_seen");
		if (host) release(Keys.ULTIMATE);
		check("let go, it is over, for both", until(60, () -> !ray.getAsBoolean()));
		meet("ray_over");
		if (host) {
			server("kill @e[type=minecraft:husk]");
			server("heal");
			place(TONY, "minecraft:overworld", "60.5 -60 6.5 180 0");
			pause(20);
		}
		meet("ready_to_charge");
		if (host) {
			ctx.getInput().holdKey(Keys.UTILITY);
			until(100, () -> me().z < -12); // not a number of ticks: the server may count fewer of them
			release(Keys.UTILITY);
		} else {
			check("the charge leaves a trail", until(60, () -> ctx.computeOnClient(mc -> other(mc) != null && com.mcumod.client.render.skull.SkullClient.surges(other(mc)) && other(mc).getZ() < 0)));
			shot("c_trail");
		}
		meet("charged");

		// Half as much for another player as for anybody else, thrown or not.
		round("struck", "skull", "none");
		KeyMapping[] keys = {Keys.PRIMARY, Keys.SECONDARY};
		for (int i = 0; i < keys.length; i++) {
			String name = i == 0 ? "volley" : "marks";
			if (host) {
				server("heal");
				place(STEVE, "minecraft:overworld", "68.5 -60 4.5 120 0");
				place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 " + (i == 0 ? 6 : 15));
				server("summon minecraft:husk 60.5 -60 -5.5 {NoAI:1b,PersistenceRequired:1b,Health:500f,attributes:[{id:\"minecraft:max_health\",base:500},{id:\"minecraft:armor\",base:0}]}");
				until(60, () -> husk() == 500);
				pause(10);
				tap(keys[i]);
				pause(45);
				signal(name + "_other", "" + (500 - husk()));
				server("kill @e[type=minecraft:husk]");
				server("heal");
				place(STEVE, "minecraft:overworld", "60.5 -60 -5.5 0 0");
				pause(20);
			}
			meet(name + "_aimed");
			if (host) tap(keys[i]);
			else {
				until(60, () -> bar()[0] < bar()[1]);
				pause(25);
				float other = Float.parseFloat(read(name + "_other")), own = bar()[1] - bar()[0];
				check("the " + name + ": half of what another takes (" + own + " of " + other + ")", other > 5 && Math.abs(own - other / 2) < 0.3);
			}
			meet(name + "_felt");
		}

		// His pistol is not his head.
		if (host) {
			server("crowned armed");
			await("armed");
			check("the pistol alone proves nothing (" + read("armed") + ")", read("armed").equals("false false"));
			server("fell");
			pause(45);
			server("crowned beaten");
			await("beaten");
			check("beaten, for whoever was there (" + read("beaten") + ")", read("beaten").equals("true true"));
		}
		meet("crowned");

		// Friends of both, and one creature of their team.
		round("commanders", "skull", "none");
		if (host) {
			server("summon minecraft:husk 60.5 -60 -9.5 {NoAI:1b,PersistenceRequired:1b,Health:500f,attributes:[{id:\"minecraft:max_health\",base:500},{id:\"minecraft:armor\",base:0}]}");
			server("summon minecraft:wolf 62.5 -60 -2.5 {NoAI:1b,PersistenceRequired:1b}");
			place(STEVE, "minecraft:overworld", "58.5 -60 0.5 190 0");
			float stray = bitten();
			for (String order : new String[]{"team add ours", "team join ours Tony", "team join ours Steve", "team join ours @e[type=minecraft:wolf]"}) server(order);
			float one = bitten();
			server("kit Steve skull");
			float two = bitten();
			check("one commander gives a tenth, two no more (" + stray + ", " + one + ", " + two + ")", Math.abs(stray - 10) < 0.1 && Math.abs(one - 11) < 0.1 && Math.abs(two - 11) < 0.1);
		}
		meet("both_command");
		if (host) tap(Reserve.key(ctx, ActionSlot.SLOT_6));
		if (host) {
			float ordered = bitten();
			check("the better of the two counts (" + ordered + ")", Math.abs(ordered - 12) < 0.1);
		}
		meet("one_orders");
		if (!host) {
			check("whom he points at is seen by a friend", until(40, () -> ctx.computeOnClient(mc -> {
				for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.HUSK) return e.isCurrentlyGlowing();
				return false;
			})));
			tap(Reserve.key(ctx, ActionSlot.SLOT_6));
			pause(10);
			shot("e_orders");
		}
		meet("both_order");
		if (host) {
			float ordered = bitten();
			check("and two orders are worth one (" + ordered + ")", Math.abs(ordered - 12) < 0.1);
			server("team remove ours");
		}
		meet("done");
		if (!host) leave();
	}

	/** Health of the husk that is there. */
	private float husk() {
		return ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.HUSK && e instanceof net.minecraft.world.entity.LivingEntity one) return one.getHealth();
			return 0f;
		});
	}

	/** What it loses to ten points of the teeth of the wolf that is there. */
	private float bitten() {
		pause(25);
		float before = husk();
		server("damage @e[type=minecraft:husk,limit=1] 10 minecraft:mob_attack by @e[type=minecraft:wolf,limit=1]");
		until(40, () -> husk() < before);
		return before - husk();
	}

	private void snap() {
		if (host) prepare();
		round("vision", "vision", "none");
		check("Tony in the body of Vision, for both", until(60, () -> ctx.computeOnClient(mc -> com.mcumod.core.progression.SyntheticBody.is(host ? mc.player : other(mc)))));
		check("his own body asleep, for both", until(60, () -> beyond(here(), EntityTypes.MANNEQUIN) == 1));
		shot("t_vision");
		meet("vision_seen");
		if (host) ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.mcumod.phases.phase2.synth.Disguise.Wish("jeb_")));
		check("he takes the name and the skin of a real player, for both", until(300, () -> ctx.computeOnClient(mc -> {
			var one = (net.minecraft.client.player.AbstractClientPlayer) (host ? mc.player : other(mc));
			return one != null && one.getDisplayName().getString().equals("jeb_") && one.getSkin().body().texturePath().getPath().startsWith("skins/");
		})));
		pause(20);
		if (host) ctx.runOnClient(mc -> mc.getConnection().sendChat("it is really me"));
		check("the player list has their name and their face, for both", until(100, () -> ctx.computeOnClient(mc -> {
			var info = mc.getConnection().getPlayerInfo((host ? mc.player : other(mc)).getUUID());
			return info.getTabListDisplayName() != null && info.getTabListDisplayName().getString().equals("jeb_") && info.getSkin().body().texturePath().getPath().startsWith("skins/");
		})));
		pause(20);
		ctx.getInput().holdKey(options -> options.keyPlayerList);
		pause(3);
		shot("t_disguised");
		ctx.getInput().releaseKey(options -> options.keyPlayerList);
		meet("disguise_seen");
		if (host) keep(Keys.ULTIMATE, 40);
		check("back in his own body, for both", until(200, () -> beyond(here(), EntityTypes.MANNEQUIN) == 0
				&& !ctx.computeOnClient(mc -> com.mcumod.core.progression.SyntheticBody.is(host ? mc.player : other(mc)))));
		if (host) release(Keys.ULTIMATE);
		check("and his own name in the player list, for both", until(100, () -> ctx.computeOnClient(mc ->
				mc.getConnection().getPlayerInfo((host ? mc.player : other(mc)).getUUID()).getTabListDisplayName() == null)));
		boolean gone = false, spared = false;
		for (int i = 0; i < 9 && !(gone && spared); i++) {
			round("snap" + i, "gauntlet", "none");
			if (host) {
				server("summon minecraft:cow 64 -60 -8");
				pause(5);
				ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.mcumod.core.network.StonePickPayload(com.mcumod.core.network.StonePickPayload.SNAP))); // what a click on the wheel says
				pause(75);
				check("the bearer lives, barely (" + health() + ")", until(20, () -> health() > 0 && health() <= 4));
			}
			meet("snapped" + i);
			if (!host) {
				boolean dust = until(130, () -> ctx.computeOnClient(mc -> mc.player.isDeadOrDying()));
				if (dust) shot("t_dust");
				signal("fate" + i, dust ? "dust" : "alive");
			}
			await("fate" + i);
			if (read("fate" + i).equals("dust")) gone = true;
			else spared = true;
		}
		check("another player may turn to dust", gone);
		McuMod.LOGGER.info("[duo] spared at least once: {}", spared);
		if (!host) leave();
	}

	private void choose(String path) {
		ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.mcumod.core.network.ChooseStartPayload(path)));
	}

	private void realm(String name) {
		ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(com.mcumod.core.network.DestinationPayload.realm(McuMod.id(name))));
	}

	private boolean column() {
		return ctx.computeOnClient(mc -> java.util.stream.StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false)
				.anyMatch(e -> e instanceof com.mcumod.phases.phase3.bifrost.BifrostColumn));
	}

	/** The heroes of Phase 3 against another player, whom Tony is. */
	private void phase3() {
		if (host) prepare();
		round("start", null, null);
		round("panther", "none", "panther");
		if (host) {
			String[][] suit = {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}};
			for (String[] s : suit) server("item replace entity Steve armor." + s[0] + " with mcu:black_panther_" + s[1]);
			server("gamerule pvp true");
		}
		place(STEVE, "minecraft:overworld", "60.5 -60 -1.5 0 0");
		pause(20);
		if (host) {
			server("damage Steve 25 minecraft:mob_attack");
			check("the other one's suit is seen glowing", until(40, () -> ctx.computeOnClient(mc -> mc.level.players().stream()
					.anyMatch(p -> p != mc.player && p.getAttachedOrElse(com.mcumod.core.attachment.McuAttachments.KINETIC_GLOW, 0) >= 6))));
			shot("p_glow");
			signal("tony_ready", "");
			hurt("the kinetic burst hurts another player", true);
			shot("p_burst");
			check("and the glow is gone", until(40, () -> ctx.computeOnClient(mc -> mc.level.players().stream()
					.allMatch(p -> p.getAttachedOrElse(com.mcumod.core.attachment.McuAttachments.KINETIC_GLOW, 0) == 0))));
			pause(20);
			pendingHealth = health();
			signal("tony_burst", "");
			hurt("the claws hurt another player", true);
		} else {
			await("tony_ready");
			tap(Keys.SECONDARY);
			await("tony_burst");
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 0"); // the burst threw them away
			place(STEVE, "minecraft:overworld", "60.5 -60 -1.5 0 0");
			pause(15);
			tap(Keys.PRIMARY);
		}
		// Spider-Man, on a server that shows out whoever floats for more than four seconds.
		if (host) {
			server("gamerule pvp true");
			server("fill 56 -36 -14 65 -34 -10 minecraft:stone_bricks");
			server("fill 56 -60 14 65 -50 14 minecraft:stone_bricks");
		}
		round("spider", "none", "spider");
		if (host) server("give Steve mcu:web_shooters");
		place(STEVE, "minecraft:overworld", "60.5 -60 -7 180 -60");
		place(TONY, "minecraft:overworld", "60.5 -60 3 180 -20");
		pause(20);
		if (host) {
			signal("spider_ready", "");
			await("hanging");
			check("the other one's web is seen", until(40, () -> ctx.computeOnClient(mc -> mc.level.players().stream()
					.anyMatch(p -> p != mc.player && p.hasAttached(com.mcumod.core.attachment.McuAttachments.WEB_LINE)))));
			shot("s_hanging");
			signal("seen_hanging", "");
			await("head_down");
			check("the other one is seen head down", until(40, () -> ctx.computeOnClient(mc -> mc.level.players().stream()
					.anyMatch(p -> p != mc.player && com.mcumod.phases.phase3.ability.WallCrawl.isHeadDown(p) && p.getEyeHeight() < 0.3f))));
			pause(10);
			shot("s_head_down");
			signal("seen_head_down", "");
			await("swinging");
			pause(14);
			shot("s_swinging");
			await("on_the_wall");
			check("the other one's grip is seen", until(40, () -> ctx.computeOnClient(mc -> mc.level.players().stream()
					.anyMatch(p -> p != mc.player && p.getAttachedOrElse(com.mcumod.core.attachment.McuAttachments.WALL_GRIP, 0) == 1))));
			place(TONY, "minecraft:overworld", "60.5 -60 5 0 -20");
			pause(8);
			shot("s_on_the_wall");
			signal("seen_wall", "");
			await("web_ready");
			place(TONY, "minecraft:overworld", "60.5 -60 3 180 0");
			pause(10);
			signal("web_go", "");
			check("wrapped in webs by another player", until(60, () -> ctx.computeOnClient(mc ->
					mc.player.getAttachedOrElse(com.mcumod.core.attachment.McuAttachments.WEBBED, 0L) > mc.level.getGameTime())));
			pause(12);
			ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
			pause(3);
			shot("s_wrapped");
			ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
			double z = ctx.computeOnClient(mc -> mc.player.getZ());
			keep(Keys.FORWARD, 20);
			release(Keys.FORWARD);
			double walked = Math.abs(ctx.computeOnClient(mc -> mc.player.getZ()) - z);
			check("cannot walk out of them (" + walked + ")", walked < 0.6);
			signal("web_done", "");
		} else {
			await("spider_ready");
			keep(Keys.UTILITY, 5);
			keep(Keys.JUMP, 30);
			release(Keys.JUMP);
			signal("hanging", "");
			pause(130);
			check("still hanging, still connected", ctx.computeOnClient(mc -> mc.player != null && mc.player.hasAttached(com.mcumod.core.attachment.McuAttachments.WEB_LINE) && mc.player.getY() > -57));
			await("seen_hanging");
			keep(Keys.SNEAK, 10);
			release(Keys.SNEAK);
			signal("head_down", "");
			await("seen_head_down");
			release(Keys.UTILITY);
			pause(30);
			// A wide, fast swing, as the server judges it.
			float before = health();
			place(STEVE, "minecraft:overworld", "60.5 -46 7.5 180 0");
			keep(Keys.UTILITY, 1);
			signal("swinging", "");
			double furthest = 99, fastest = 0;
			for (int i = 0; i < 70; i++) {
				pause(1);
				furthest = Math.min(furthest, ctx.computeOnClient(mc -> mc.player.getZ()));
				fastest = Math.max(fastest, ctx.computeOnClient(mc -> mc.player.getDeltaMovement().length()));
			}
			release(Keys.UTILITY);
			pause(50);
			check("a wide swing on a server (to " + furthest + ", " + fastest + " a tick)", furthest < -20);
			check("and landed unhurt", health() >= before);
			pause(20);
			place(STEVE, "minecraft:overworld", "60.5 -60 13.2 0 0");
			pause(10);
			keep(Keys.FORWARD, 2);
			keep(Keys.JUMP, 2);
			release(Keys.JUMP);
			pause(20);
			release(Keys.FORWARD);
			signal("on_the_wall", "");
			pause(130);
			check("still on the wall, still connected", ctx.computeOnClient(mc -> mc.player != null && com.mcumod.phases.phase3.ability.WallCrawl.own == 1 && mc.player.getY() > -58));
			await("seen_wall");
			place(STEVE, "minecraft:overworld", "60.5 -60 -4 0 0");
			pause(10);
			signal("web_ready", "");
			await("web_go");
			tap(Keys.PRIMARY);
			await("web_done");
		}
		// Ant-Man: seen, struck, and striking at every size.
		if (host) server("fill 56 -60 14 65 -50 14 minecraft:air");
		round("ant", "none", "ant_man");
		place(STEVE, "minecraft:overworld", "60.5 -60 0.8 0 0");
		place(TONY, "minecraft:overworld", "60.5 -60 2.9 180 35"); // a whole number is the middle of its block: 3.5, out of reach
		pause(20);
		if (host) {
			signal("ant_ready", "");
			await("small");
			check("the other one is seen small", until(40, () -> otherScale() == 0.125f));
			pause(4);
			shot("a_small");
			float before = health();
			ctx.runOnClient(mc -> {
				var other = mc.level.players().stream().filter(p -> p != mc.player).findFirst().orElseThrow();
				mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, other.getBoundingBox().getCenter());
			});
			pause(3);
			check("and can be aimed at", ctx.computeOnClient(mc -> mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult));
			ctx.getInput().pressKey(options -> options.keyAttack);
			signal("struck", "");
			await("giant");
			place(TONY, "minecraft:overworld", "60.5 -60 14 180 -10");
			check("the other one is seen as a giant", until(60, () -> otherScale() == 5f));
			pause(5);
			shot("a_giant");
			signal("seen_giant", "");
			await("disc_ready");
			place(TONY, "minecraft:overworld", "60.5 -60 5.5 180 0"); // at 6.5 one throw in seven goes through him: the game misses whoever a projectile ends its step a hair away from
			pause(12);
			signal("disc_go", "");
			check("a disc shrinks another player", until(60, () -> ctx.computeOnClient(mc -> mc.player.getScale() < 0.3f)));
			signal("disc_done", "");
			check("and it wears off", until(260, () -> ctx.computeOnClient(mc -> mc.player.getScale() == 1f)));
			signal("over", "");
		} else {
			await("ant_ready");
			tap(Keys.PRIMARY);
			pause(14);
			float before = health();
			signal("small", "");
			await("struck");
			check("a small one can still be hurt", until(40, () -> health() < before));
			pause(25);
			place(STEVE, "minecraft:overworld", "60.5 -60 0.8 0 0");
			pause(10);
			tap(Keys.UTILITY);
			pause(25);
			signal("giant", "");
			await("seen_giant");
			double z = ctx.computeOnClient(mc -> mc.player.getZ());
			ctx.runOnClient(mc -> mc.player.setYRot(180f));
			keep(Keys.FORWARD, 40);
			release(Keys.FORWARD);
			check("a giant walks far on a server", ctx.computeOnClient(mc -> mc.player.getZ()) < z - 8);
			pause(45);
			tap(Keys.UTILITY);
			pause(30);
			check("and comes back to size", ctx.computeOnClient(mc -> mc.player.getScale() == 1f));
			place(STEVE, "minecraft:overworld", "60.5 -60 0.5 0 0");
			pause(10);
			signal("disc_ready", "");
			await("disc_go");
			tap(Keys.SECONDARY);
			await("disc_done");
			await("over");
		}
		meet("end");
		if (!host) leave();
	}

	// ------------------------------------------------------------------ the team combos

	/** All of them, each prepared by one and set off by the other, with their keys. */
	private void combos() {
		if (host) prepare();
		round("start", null, null);
		if (host) {
			server("gamerule fall_damage true");
			server("gamerule mob_drops false");
			server("execute as Tony run mcu side hydra");
			server("execute as Steve run mcu side shield");
		}

		ready("opposed", "iron_man", "thor", "65.5 -60 0.5 148 4", "a 60.5 -7.5");
		blows();
		pause(15); // on purpose: what must not be said has had the time to
		check("two of opposed sides make nothing together (" + told() + ")", !told().startsWith("Coordinated"));
		check("and are shown nothing", !shows(Shown.TARGET));
		meet("no_combo");
		if (host) {
			server("execute as Tony run mcu side free");
			server("execute as Steve run mcu side free");
		}

		ready("assault", "iron_man", "thor", "65.5 -60 0.5 148 4", "a 60.5 -7.5");
		blows();
		says("Coordinated assault");

		ready("overcharge", "iron_man", "thor", "67.5 -60 0.5 90 17.6", "a 60.5 -7.5", "b 61.7 -9.5");
		if (host) {
			float before = life("b");
			heed("struck");
			hurt("Iron Man is not hurt by the lightning of a friend", false);
			check("he is seen to be charged", until(20, () -> shows(Shown.TARGET)));
			shot("combo_overcharged");
			tell("charged");
			tap(Keys.PRIMARY);
			shot("combo_overcharge");
			check("the repulsor is wider (" + before + " -> " + life("b") + ")", until(20, () -> life("b") < before - 8));
		} else {
			tap(Keys.PRIMARY);
			tell("struck");
			check("Thor sees it too", until(30, () -> shows(Shown.TARGET)));
			heed("charged");
			pause(4);
			shot("combo_overcharge");
		}
		says("Overcharge");

		ready("gong", "thor", "soldier", null, "a 63.5 -5.5", "b 57.5 -3.5");
		if (host) {
			float a = life("a"), b = life("b");
			heed("guards");
			check("the shield shows that it is ready", until(30, () -> shows(Shown.SHIELD)));
			shot("combo_shield_ready");
			tell("sees");
			throwHeld();
			pause(3);
			shot("combo_gong");
			check("the shield rings all around (" + a + " -> " + life("a") + ", " + b + " -> " + life("b") + ")", until(30, () -> life("a") < a - 4 && life("b") < b - 4));
			check("Mjolnir comes back", until(100, () -> ctx.computeOnClient(mc -> mc.player.getMainHandItem().is(Phase1Items.MJOLNIR))));
			tell("rang");
		} else {
			guards("sees");
			until(40, () -> told().startsWith("Gong"));
			shot("combo_gong");
			heed("rang");
			hurt("whoever holds the shield feels nothing", false);
			release(Keys.USE);
		}
		says("Gong");

		// Where players may not fight: the beam would go through a friend.
		if (host) server("gamerule pvp false");
		ready("fan", "iron_man", "soldier", null, "a 63.5 -1.5", "b 57.5 -0.5", "behind 60.5 -9.5");
		if (host) {
			float a = life("a"), b = life("b"), behind = life("behind");
			heed("guards");
			tell("sees");
			pause(4);
			tap(Keys.PRIMARY);
			shot("combo_fan");
			check("the beam leaves the shield for both (" + a + " -> " + life("a") + ", " + b + " -> " + life("b") + ")", until(30, () -> life("a") < a - 6 && life("b") < b - 6));
			check("and not for who is behind it", life("behind") == behind);
			server("gamerule pvp true");
			tell("shot");
		} else {
			guards("sees");
			until(40, () -> told().startsWith("Fan"));
			shot("combo_fan");
			heed("shot");
			hurt("whoever holds the shield feels nothing", false);
			release(Keys.USE);
		}
		says("Fan");

		ready("springboard", "none", "soldier", null);
		if (host) {
			heed("guards");
			tell("sees");
			ctx.getInput().holdKey(Keys.FORWARD);
			until(80, () -> me().z < -3.3);
			ctx.getInput().holdKey(Keys.JUMP);
			pause(2);
			ctx.getInput().releaseKey(Keys.JUMP);
			ctx.getInput().releaseKey(Keys.FORWARD);
			double top = 0;
			for (int i = 0; i < 140 && !(i > 30 && ctx.computeOnClient(mc -> mc.player.onGround())); i++) {
				top = Math.max(top, me().y + 60);
				if (i == 12) shot("combo_springboard");
				if (i == 12) says("Springboard");
				pause(1);
			}
			check("thrown up high (" + top + ")", top > 8);
			hurt("without a fall to pay for", false);
			tell("landed");
		} else {
			guards("sees");
			check("Steve sees him go up", until(100, () -> ctx.computeOnClient(mc -> other(mc) != null && other(mc).getY() > -54)));
			shot("combo_springboard");
			heed("landed");
			release(Keys.USE);
		}

		ready("thunder", "hulk", "thor", "68.5 -60 1.5 108.4 7.3", "a 60.5 -6.5", "b 64.5 -11", "c 67.5 -16");
		if (host) {
			float c = life("c");
			transform();
			heed("struck");
			check("it shows where the lightning came down", until(20, () -> shows(Shown.GROUND)));
			tell("claps");
			tap(Keys.PRIMARY);
			shot("combo_thunder");
			check("the lightning goes out of reach of the clap (" + c + " -> " + life("c") + ")", until(20, () -> life("c") < c - 5));
		} else {
			heed("changed");
			tap(Keys.PRIMARY);
			tell("struck");
			heed("claps");
			pause(3);
			shot("combo_thunder");
		}
		says("Thunder");

		ready("vice", "hulk", "mystic", "64.5 -60 -1.5 126.9 7", "a 60.5 -4.5", "b 57.5 -0.5");
		if (host) {
			transform();
			heed("bound");
			check("whoever is bound shows it", until(20, () -> shows(Shown.TARGET)));
			float a = life("a"), b = life("b");
			tell("smashes");
			tap(Keys.SECONDARY);
			shot("combo_vice");
			check("they take far more than the one next to them (" + a + " -> " + life("a") + ", " + b + " -> " + life("b") + ")", until(20, () -> a - life("a") > 1.4f * (b - life("b")) && life("b") < b));
		} else {
			heed("changed");
			tap(Keys.SLOT_5);
			tell("bound");
			heed("smashes");
			pause(4);
			shot("combo_vice");
		}
		says("Vice");

		ready("double", "soldier", "agent", "63.5 -60 -4.5 143 7", "a 60.5 -8.5");
		if (host) {
			place(TONY, "minecraft:overworld", "60.5 -60 4.5 145 0");
			pause(10);
			tell("aside");
			heed("bit");
			check("whoever is stunned shows it", until(20, () -> shows(Shown.TARGET)));
			float a = life("a");
			throwHeld();
			pause(3);
			shot("combo_double_hit");
			tell("threw");
			check("the shield finds them (" + a + " -> " + life("a") + ")", until(40, () -> life("a") < a - 10));
			check("and comes back", until(100, this::holdsShield));
		} else {
			heed("aside");
			tap(Keys.PRIMARY);
			tell("bit");
			heed("threw");
			shot("combo_double_hit");
		}
		says("Double hit");

		ready("web", "thor", "spider_man", "65.5 -60 -2.5 135 7", "a 60.5 -7.5", "b 64.5 -12.5");
		if (host) {
			float b = life("b");
			heed("webbed");
			check("whoever is in a web shows it", until(20, () -> shows(Shown.TARGET)));
			tap(Keys.PRIMARY);
			tell("struck");
			check("the threads are lit", until(20, () -> threads() > 0));
			shot("combo_charged_web");
			check("the lightning runs along them (" + b + " -> " + life("b") + ")", until(20, () -> life("b") < b - 3));
		} else {
			for (String name : new String[]{"b", "a"}) {
				look(name);
				tap(Keys.PRIMARY);
				check(name + " is in a web", until(30, () -> webbed(name)));
				pause(10);
			}
			tell("webbed");
			heed("struck");
			check("Steve sees the threads too", until(20, () -> threads() > 0));
			shot("combo_charged_web");
		}
		says("Charged web");

		ready("given", "iron_man", "panther", null, "a 63.5 -9.5", "b 56.5 -11");
		if (host) {
			float a = life("a"), b = life("b");
			tap(Keys.PRIMARY);
			shot("combo_suit_fed");
			check("light runs over his suit", until(20, () -> fedSuits() > 0));
			tell("shot");
			heed("bursts");
			until(40, () -> told().startsWith("Energy"));
			shot("combo_given_back");
			check("it goes back to those around (" + a + " -> " + life("a") + ", " + b + " -> " + life("b") + ")", until(20, () -> life("a") < a - 6 && life("b") < b - 6));
			hurt("whoever gave it feels nothing", false);
		} else {
			check("his suit has kept it", until(200, () -> fedSuits() > 0));
			heed("shot");
			hurt("the repulsor of a friend does not hurt him", false);
			tell("bursts");
			tap(Keys.SECONDARY);
			shot("combo_given_back");
		}
		says("Energy given back");
		shoulder();
		meet("combos_done");
		if (!host) leave();
	}

	private int threads() {
		return ctx.computeOnClient(mc -> com.mcumod.client.fx.ComboFx.threads());
	}

	private int fedSuits() {
		return ctx.computeOnClient(mc -> com.mcumod.client.fx.ComboFx.fedSuits());
	}

	private LivingEntity husk(Minecraft mc, String name) {
		for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.HUSK && e.getCustomName() != null && e.getCustomName().getString().equals(name)) return (LivingEntity) e;
		return null;
	}

	private void look(String husk) {
		ctx.runOnClient(mc -> mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, husk(mc, husk).getBoundingBox().getCenter()));
		pause(3);
	}

	private boolean webbed(String husk) {
		return ctx.computeOnClient(mc -> husk(mc, husk) != null && com.mcumod.phases.phase3.ability.SpiderTactics.webbed(husk(mc, husk)));
	}

	/** Husks all along the way of the flight. */
	private static final int ROW = 12;

	/** Steve, small, on the shoulder of Tony, who really flies: what both games make of it, then all that puts an end to it. */
	private void shoulder() {
		String[] row = new String[ROW];
		for (int i = 0; i < ROW; i++) row[i] = "r" + i + " " + (i % 2 == 0 ? 63.5 : 57.5) + " " + (-9.5 - 6 * i);
		ready("passenger", "iron_man", "ant_man", null, row);
		climbs("first");
		shot("passenger_sits");
		if (host) {
			for (int i = 0; i < 4 && !ctx.computeOnClient(mc -> mc.player.getAbilities().flying); i++) {
				pause(12);
				tap(Keys.JUMP);
				pause(2);
				tap(Keys.JUMP);
			}
			check("he does not weigh on him: Tony flies", ctx.computeOnClient(mc -> mc.player.getAbilities().flying));
			ctx.getInput().holdKey(Keys.JUMP);
			until(100, () -> me().y > -46);
			ctx.getInput().releaseKey(Keys.JUMP);
		}
		meet("passenger_up");
		check("still seated up there", until(40, () -> onShoulder() && (host || me().y > -47)));
		if (host) {
			ctx.getInput().holdKey(Keys.SPRINT);
			ctx.getInput().holdKey(Keys.FORWARD);
		}
		double off = 0, jolt = 0, turned = 0;
		Vec3 last = null, before = null, lastSeat = null, beforeSeat = null;
		float yaw = ctx.computeOnClient(mc -> mc.player.getYRot());
		for (int i = 0; i < 34; i++) {
			int at = i;
			if (host) ctx.runOnClient(mc -> mc.player.setYRot(180 + 24 * (float) Math.sin(at / 5.0)));
			pause(1);
			double[] now = ctx.computeOnClient(mc -> {
				Player carrier = host ? mc.player : other(mc), rider = host ? other(mc) : mc.player;
				return new double[]{rider.position().distanceTo(com.mcumod.phases.combo.ShoulderRide.seat(carrier, rider)), rider.getX(), rider.getY(), rider.getZ(), mc.player.getYRot(), carrier.getX(), carrier.getY(), carrier.getZ()};
			});
			Vec3 place = new Vec3(now[1], now[2], now[3]), seat = new Vec3(now[5], now[6], now[7]);
			off = Math.max(off, now[0]);
			turned = Math.max(turned, Math.abs(net.minecraft.util.Mth.wrapDegrees(now[4] - yaw)));
			// Whoever carries him is seen through the network, by fits and starts: he may have those, and none of his own.
			if (before != null && i > 12) jolt = Math.max(jolt, place.subtract(last).subtract(last.subtract(before)).subtract(seat.subtract(lastSeat).subtract(lastSeat.subtract(beforeSeat))).length());
			before = last;
			last = place;
			beforeSeat = lastSeat;
			lastSeat = seat;
		}
		check("on the shoulder as it is drawn, all the way (" + off + ")", off < 0.02);
		check("without a jolt that whoever carries him does not have (" + jolt + " more)", jolt < 0.45);
		if (!host) check("his view turns with it (" + turned + ")", turned > 8);
		// Not among what is measured: the game goes on while a picture is taken.
		shot(host ? "passenger_seen_by_carrier" : "passenger_ahead");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		pause(1);
		shot(host ? "passenger_carrier_behind" : "passenger_rider_behind");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		float mine = health();
		if (host) {
			tell("high");
			heed("left");
			release(Keys.FORWARD);
			release(Keys.SPRINT);
			check("Tony is alone again", until(20, () -> !onShoulder() && ctx.computeOnClient(mc -> !mc.player.isVehicle())));
		} else {
			heed("high");
			tap(Keys.SNEAK);
			check("he lets go up there", until(20, () -> !onShoulder() && me().y > -54));
			tap(Keys.PRIMARY);
			tell("left");
			pause(4);
			shot("passenger_falls");
			check("he comes down", until(140, () -> ctx.computeOnClient(mc -> mc.player.onGround())));
			check("large again, and without a fall to pay for (" + mine + " -> " + health() + ")", ctx.computeOnClient(mc -> mc.player.getBbHeight() > 1.7) && health() >= mine);
		}
		boolean said = until(160, () -> told().startsWith("Passenger:"));
		check("both are told its name (" + told() + ")", said);
		shot("combo_passenger");
		check("the ground feels it", until(30, () -> {
			double lost = 0;
			for (String one : row) lost += life(one.split(" ")[0]) == 0 ? 0 : 100 - life(one.split(" ")[0]);
			return lost > 8;
		}));
		meet("passenger_done");

		// The one who sits there leaves the game, then the one who carries him: the other one goes on.
		climbs("goes");
		goes(false);
		climbs("carried");
		goes(true);
		climbs("dies");
		if (host) server("kill Tony");
		if (host) check("Tony is dead", until(60, () -> ctx.computeOnClient(mc -> mc.player.isDeadOrDying())));
		gone("Tony is dead");
		if (host) {
			pause(25);
			ctx.runOnClient(mc -> mc.player.respawn());
			check("and back", until(100, () -> ctx.computeOnClient(mc -> mc.player != null && mc.player.isAlive())));
			server("kit Tony iron_man");
			server("kill @e[type=minecraft:item]");
			server("kit Steve ant_man"); // he may have picked up what Tony left behind
		}
		meet("passenger_back");
		pause(20);
		climbs("travels");
		if (host) place(TONY, "minecraft:the_nether", "0.5 129 0.5");
		if (host) check("Tony is elsewhere, alone", until(200, () -> in(Level.NETHER) && screenless() && ctx.computeOnClient(mc -> !mc.player.isVehicle())));
		gone("Tony is in another world");
		meet("passenger_elsewhere");
		if (host) place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 0");
		if (host) check("Tony is home", until(200, () -> in(Level.OVERWORLD) && screenless()));
		meet("passenger_home");
	}

	/** Steve is small and sits down on the shoulder of Tony. */
	private void climbs(String when) {
		if (host) {
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 0");
			place(STEVE, "minecraft:overworld", "60.5 -60 -1.3 0 -16");
		}
		meet("placed_" + when);
		pause(15);
		if (!host) {
			if (!small()) tap(Keys.PRIMARY);
			check("Steve is small (" + when + "), and holds nothing", until(60, () -> small() && ctx.computeOnClient(mc -> mc.player.getMainHandItem().isEmpty())));
			pause(6);
			ctx.getInput().holdKey(Keys.USE);
			pause(2);
			ctx.getInput().releaseKey(Keys.USE);
		}
		check("he sits on the shoulder (" + when + ")", until(80, this::onShoulder));
		meet("seated_" + when);
	}

	private boolean small() {
		return ctx.computeOnClient(mc -> mc.player.getBbHeight() < 0.3);
	}

	/** Steve on Tony, as this game knows it. */
	private boolean onShoulder() {
		return ctx.computeOnClient(mc -> other(mc) != null && (host ? other(mc).getVehicle() == mc.player : mc.player.getVehicle() == other(mc)));
	}

	/** Steve is off, and well. */
	private void gone(String why) {
		if (!host) check(why + ": Steve is off, and well", until(80, () -> ctx.computeOnClient(mc -> !mc.player.isPassenger() && mc.player.isAlive())) && in(Level.OVERWORLD) && health() > 0);
	}

	/** One of the two leaves the game while they are one on the other, and comes back. */
	private void goes(boolean carrier) {
		String who = carrier ? "Tony" : "Steve", stays = carrier ? "Steve" : "Tony";
		if (carrier == host) {
			leave();
			signal(who + "_out", "");
			await(stays + "_alone");
			connect();
			check(who + " comes back, alone and well", ctx.computeOnClient(mc -> !mc.player.isPassenger() && !mc.player.isVehicle() && mc.player.isAlive()));
		} else {
			await(who + "_out");
			check(who + " has left the game, " + stays + " has not", until(100, () -> ctx.computeOnClient(mc -> mc.level != null && other(mc) == null && !mc.player.isPassenger() && !mc.player.isVehicle() && mc.player.isAlive())));
			pause(10);
			Vec3 from = me();
			keep(Keys.FORWARD, 12);
			release(Keys.FORWARD);
			pause(12);
			check(stays + " walks on (" + from.distanceTo(me()) + "), and the server knows where", from.distanceTo(me()) > 0.4 && until(60, () -> agrees(stays)));
			signal(stays + "_alone", "");
		}
		meet(who + "_is_back");
		pause(10);
	}

	/** A round with whoever is to be hit. @param steve where he stands, null for where he always does; @param husks name, x and z of each */
	private void ready(String name, String tony, String steves, String steve, String... husks) {
		if (host) server("kill @e[type=minecraft:husk]");
		step = name;
		round(name, tony, steves);
		if (host) {
			if (steve != null) place(STEVE, "minecraft:overworld", steve);
			for (String husk : husks) {
				String[] w = husk.split(" ");
				server("summon minecraft:husk " + w[1] + " -60 " + w[2] + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,CustomName:\"" + w[0] + "\",attributes:[{id:\"minecraft:max_health\",base:100}],Health:100f}");
			}
		}
		check("they are there", until(60, () -> java.util.Arrays.stream(husks).allMatch(husk -> life(husk.split(" ")[0]) == 100)));
		pause(10);
		meet(name + "_stands");
	}

	/** Health of the one of that name, as this game knows it. */
	private float life(String name) {
		return ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e instanceof LivingEntity living && e.getType() == EntityTypes.HUSK && e.getCustomName() != null && e.getCustomName().getString().equals(name)) return living.getHealth();
			return 0f;
		});
	}

	private boolean shows(Shown shown) {
		return ctx.computeOnClient(mc -> com.mcumod.client.fx.ComboFx.glowing(shown, null) > 0);
	}

	private void says(String name) {
		check("both are told its name (" + told() + ")", until(30, () -> told().startsWith(name + ":")));
	}

	/** Steve strikes, then Tony twice. */
	private void blows() {
		if (host) {
			heed("struck");
			tap(Keys.PRIMARY);
			pause(10);
			tap(Keys.PRIMARY);
			shot("combo_blows_" + step);
		} else {
			tap(Keys.PRIMARY);
			tell("struck");
			pause(16);
			shot("combo_blows_" + step);
		}
	}

	/** The combo being played: what they tell each other is said once for each. */
	private String step = "";

	private void tell(String what) {
		signal((host ? "tony_" : "steve_") + step + "_" + what, "");
	}

	/** The other one has said so. */
	private void heed(String what) {
		await((host ? "steve_" : "tony_") + step + "_" + what);
	}

	/** Steve holds his shield up until Tony has seen it. */
	private void guards(String seen) {
		ctx.getInput().holdKey(Keys.USE);
		pause(12);
		tell("guards");
		heed(seen);
	}

	private void transform() {
		tap(Keys.ULTIMATE);
		pause(60);
		server("heal");
		pause(5);
		pendingHealth = health();
		tell("changed");
	}

	private void heroes() {
		if (host) prepare();
		round("start", null, null);

		round("missiles", "iron_man", "none");
		if (host) tap(Keys.SECONDARY);
		else {
			hurt("missiles hurt another player", true);
			pause(60);
			check("a full salvo at full strength leaves them standing (" + health() + ")", health() > 4);
		}

		round("unibeam", "iron_man", "none");
		if (host) {
			ctx.getInput().holdKey(Keys.ULTIMATE);
			pause(45);
			shot("a_unibeam");
			ctx.getInput().releaseKey(Keys.ULTIMATE);
		} else {
			hurt("the unibeam hurts another player", true);
			shot("a_unibeam");
		}

		round("lightning", "thor", "none");
		if (host) tap(Keys.PRIMARY);
		else hurt("lightning hurts another player", true);

		round("storm", "thor", "none");
		if (host) {
			signal("tony_storm", "");
			ctx.getInput().holdKey(Keys.ULTIMATE);
			pause(60);
			shot("a_storm");
			ctx.getInput().releaseKey(Keys.ULTIMATE);
			signal("tony_calm", "");
		} else {
			await("tony_calm");
			hurt("the storm only strikes monsters", false);
		}

		round("hammer", "thor", "none");
		if (host) {
			check("Mjolnir is held", ctx.computeOnClient(mc -> mc.player.getMainHandItem().is(Phase1Items.MJOLNIR)));
			throwHeld();
			check("Mjolnir leaves the hand", until(20, () -> !ctx.computeOnClient(mc -> mc.player.getMainHandItem().is(Phase1Items.MJOLNIR))));
			check("Mjolnir comes back", until(100, () -> ctx.computeOnClient(mc -> mc.player.getMainHandItem().is(Phase1Items.MJOLNIR))));
		} else {
			hurt("the hammer hurts another player", true);
		}
		thrownWeapons();

		round("hammer_air", "thor", "none");
		if (host) {
			for (int i = 0; i < 4 && !ctx.computeOnClient(mc -> mc.player.getAbilities().flying); i++) {
				pause(12);
				tap(Keys.JUMP);
				pause(2);
				tap(Keys.JUMP);
			}
			place(TONY, "minecraft:overworld", "60.5 -56 0.5 180 29");
			pause(8);
			check("Tony flies", ctx.computeOnClient(mc -> mc.player.getAbilities().flying));
			throwHeld();
			check("throwing it ends his flight", until(20, () -> ctx.computeOnClient(mc -> !mc.player.getAbilities().flying && !mc.player.getMainHandItem().is(Phase1Items.MJOLNIR))));
			check("and it comes back to him", until(100, () -> ctx.computeOnClient(mc -> mc.player.getMainHandItem().is(Phase1Items.MJOLNIR))));
		} else {
			until(100, () -> health() < pendingHealth); // he has to take off first
			hurt("thrown from the air, it hurts another player", true);
		}

		round("hulk", "hulk", "none");
		if (host) {
			tap(Keys.ULTIMATE);
			await("steve_saw_hulk");
			tap(Keys.PRIMARY);
		} else {
			check("Steve sees the Hulk", until(60, () -> ctx.computeOnClient(mc -> other(mc) != null && HulkAbilities.isHulk(other(mc)))));
			// He grows in surges, at the pace of the server.
			check("much bigger than a man", until(2 * HulkAbilities.GROW, () -> ctx.computeOnClient(mc -> other(mc).getBbHeight() > mc.player.getBbHeight() * (0.95f + HulkAbilities.SIZE))));
			shot("b_hulk");
			Vec3 before = me();
			signal("steve_saw_hulk", "");
			hurt("the thunderclap hurts another player", true);
			check("and throws them back", until(40, () -> me().distanceTo(before) > 2));
		}

		round("power", "power", "none");
		if (host) {
			server("effect give Steve minecraft:health_boost 60 4");
			pause(10); // the effect first: health cannot go beyond the maximum of the moment
			server("health Steve 40");
			pause(10);
			signal("tony_power", "");
			await("steve_stands");
			tap(Keys.SECONDARY);
		} else {
			await("tony_power");
			check("Steve is tougher", until(40, () -> health() == 40));
			pendingHealth = 40;
			signal("steve_stands", "");
			hurt("the Power Stone hurts another player", true);
		}

		round("reality", "reality", "none");
		if (host) tap(Keys.SECONDARY);
		else check("the Reality Stone lifts another player", until(60, () -> me().y > -59));

		round("truce", "power", "none");
		if (host) {
			server("gamerule pvp false");
			pause(10);
			signal("tony_truce", "");
			await("steve_still");
			tap(Keys.SECONDARY);
			pause(15);
			signal("tony_blasted", "");
		} else {
			await("tony_truce");
			Vec3 before = me();
			signal("steve_still", "");
			await("tony_blasted");
			hurt("no harm from a stone where players may not fight", false);
			check("not pushed either", me().distanceTo(before) < 0.05);
		}

		round("mark42", "mark42", "none");
		if (host) {
			server("gamerule pvp true");
			tap(Keys.SLOT_5);
		} else {
			check("Steve sees pieces of armour fly", until(60, () -> beyond(here(), Phase2Entities.FLYING_SUIT_PIECE) > 0));
			shot("c_mark42_pieces");
		}
		check("Tony ends up in the Mark 42, for both", until(200, () -> wears(Phase2Suits.MARK_42) == SuitPiece.values().length));
		shot("d_mark42");

		for (SuitDefinition suit : new SuitDefinition[]{Phase1Suits.MARK_V, Phase1Suits.MARK_VII, Phase2Suits.HULKBUSTER}) {
			round(suit.id(), suit.id(), "none");
			if (host) ctx.getInput().pressKey(options -> options.keyUse);
			else check("Steve sees it brought (" + suit.id() + ")", until(60, () -> beyond(here(), Phase2Entities.SUIT_CARRIER) == 1));
			check("Tony ends up in the " + suit.id() + ", for both", until(260, () -> wears(suit) == SuitPiece.values().length));
			if (suit == Phase2Suits.HULKBUSTER) {
				check("the Hulkbuster towers, for both", until(40, () -> ctx.computeOnClient(mc -> (host ? mc.player : other(mc)).getBbHeight() > 2.8f)));
			}
			shot("d_" + suit.id());
			if (suit == Phase2Suits.HULKBUSTER) {
				if (host) {
					// Back to a wall: every blow lands.
					server("fill 58 -60 -4 62 -57 -4 minecraft:stone");
					place(STEVE, "minecraft:overworld", "60.5 -60 -2.5 0 0");
				}
				if (host) server("blows");
				pause(15);
				pendingHealth = health();
				float unhurt = pendingHealth;
				meet("fists");
				if (host) {
					ctx.getInput().holdKey(Keys.SECONDARY);
					pause(30);
					shot("d_jackhammer");
					pause(30);
					ctx.getInput().releaseKey(Keys.SECONDARY);
				} else {
					hurt("the Hulkbuster's fists hurt another player", true);
					pause(12);
					shot("d_jackhammer");
				}
				meet("fists_done");
				if (!host) {
					// Sixty ticks of Tony's game: the server counts its own, and may have seen a few more or less of the key.
					server("blows steve_asks_blows");
					await("steve_asks_blows");
					String[] told = read("steve_asks_blows").trim().split(" ");
					int blows = Integer.parseInt(told[0]), over = Integer.parseInt(told[1]), rhythm = com.mcumod.phases.phase2.ability.Hulkbuster.RHYTHM;
					float all = Float.parseFloat(told[2]), left = unhurt - all / blows * (60 / rhythm + 1);
					int held = Integer.parseInt(told[3]), late = Integer.parseInt(told[4]);
					check("one blow after another for as long as he holds it, and none after (" + blows + " over " + over + " ticks, held for " + held + ", the last " + late + " after)",
							blows > 6 && over == (blows - 1) * rhythm && Math.abs(held - over) <= rhythm + 1 && late <= 1);
					check("he feels each of them (" + all + ")", until(40, () -> Math.abs(unhurt - all - health()) < 0.1f));
					check("held for three seconds, they leave them standing (" + left + ")", left > 5 && left < 13);
				}
				if (host) server("fill 58 -60 -4 62 -57 -4 minecraft:air");
			}
		}

		round("mark43", "mark43", "none");
		meet("sentry");
		if (host) tap(Keys.SLOT_5);
		check("the suit stands guard, for both", until(60, () -> beyond(here(), Phase2Entities.SUIT_SENTRY) == 1 && wears(Phase2Suits.MARK_43) == 0));
		shot("e_sentry");
		if (host) {
			// It chases monsters: without them it stays where it is while the players aim at it.
			server("kill @e[type=minecraft:slime]");
			pause(20);
			server("sentry before Steve");
			server("execute at @e[type=mcu:suit_sentry,limit=1] run tp Steve ~ ~ ~2 180 0");
			server("sentry after Steve");
		}
		meet("guarded");
		pause(15);
		if (!host) {
			check("Steve aims at the suit", aimsAtSuit());
			ctx.getInput().pressKey(options -> options.keyUse);
			pause(15);
			check("nobody steals someone else's suit", ctx.computeOnClient(mc -> mc.player.getItemBySlot(EquipmentSlot.CHEST).isEmpty())
					&& beyond(here(), Phase2Entities.SUIT_SENTRY) == 1);
		}
		meet("not_stolen");
		if (host) {
			server("kill @e[type=minecraft:slime]");
			pause(20);
			server("sentry before Tony");
			server("execute at @e[type=mcu:suit_sentry,limit=1] run tp Tony ~-2 ~ ~ -90 0");
			server("sentry after Tony");
			pause(15);
			check("Tony aims at his suit", aimsAtSuit());
			ctx.getInput().pressKey(options -> options.keyUse);
		}
		meet("boarded"); // Steve would count from the last meeting, long before Tony has turned to his suit
		check("its owner gets back in, for both", until(80, () -> wears(Phase2Suits.MARK_43) == SuitPiece.values().length
				&& beyond(here(), Phase2Entities.SUIT_SENTRY) == 0));
		meet("end");
		if (!host) leave();
	}

	// ------------------------------------------------------------------ the story, for two

	private int deed(String deed) {
		return ctx.computeOnClient(mc -> com.mcumod.phases.story.Stories.progress(mc.player).deed(deed));
	}

	private boolean done(String mission) {
		return ctx.computeOnClient(mc -> com.mcumod.phases.story.Stories.progress(mc.player).isDone("mcu:hydra/" + mission));
	}

	/** Men, chest, transmitter, and the health of whoever sits below. */
	private String[] base(String name, int x, int y) {
		server("base " + name + " " + x + " " + y + " 0");
		await(name);
		return read(name).trim().split(" ");
	}

	// ------------------------------------------------------------------ one contract for two sides

	private static final String SAMPLES = "mcu:shield_samples", RELAY = "mcu:shield_relay";

	private com.mcumod.phases.contract.ContractView contracts() {
		return ctx.computeOnClient(mc -> com.mcumod.phases.contract.Contracts.view(mc.player));
	}

	private String errand() {
		return contracts().current().map(now -> now.task().replace("contract.mcu.task.", "")).orElse("none");
	}

	private boolean errandIs(String task) {
		return until(100, () -> errand().equals(task));
	}

	private void choose(com.mcumod.phases.contract.ContractPayload.Choice choice, String contract) {
		ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.mcumod.phases.contract.ContractPayload(choice, contract)));
	}

	/** Whether there is a crate on that one's back, as this game sees it. */
	private boolean carries(boolean tony) {
		return ctx.computeOnClient(mc -> {
			Player who = tony == host ? mc.player : other(mc);
			return who != null && com.mcumod.phases.contract.entity.Crate.onBack(who) != null;
		});
	}

	private boolean hasButton(String name) {
		String text = net.minecraft.network.chat.Component.translatable("screen.mcu.contracts." + name).getString();
		return ctx.computeOnClient(mc -> mc.gui.screen() != null && mc.gui.screen().children().stream().anyMatch(one -> one instanceof net.minecraft.client.gui.components.AbstractWidget w && w.getMessage().getString().equals(text)));
	}

	/** Experience of the game, and what one's side thinks of one. */
	private int[] purse() {
		return ctx.computeOnClient(mc -> new int[] {mc.player.totalExperience, com.mcumod.phases.side.Sides.of(mc.player).trust()});
	}

	private boolean gains(int[] before, int points, int trust) {
		return until(60, () -> purse()[0] - before[0] == points && purse()[1] - before[1] == trust);
	}

	private String gained(int[] before) {
		return purse()[0] - before[0] + " " + (purse()[1] - before[1]);
	}

	private boolean alerted(String key) {
		return until(300, () -> ctx.computeOnClient(mc -> com.mcumod.client.hud.AlertBanner.shown() != null
				&& com.mcumod.client.hud.AlertBanner.shown().title().getString().equals(net.minecraft.network.chat.Component.translatable(key).getString())));
	}

	/** With the mouse, from two steps to the south of it. */
	private void takeCrate(String who) {
		Vec3 at = first(com.mcumod.phases.contract.ContractEntities.CRATE);
		if (at == null) {
			check("a crate to take", false);
			return;
		}
		// Nobody in between: neither those who shoot, nor the one who has just put it down at their own feet.
		foes(true);
		String other = who.equals(TONY) ? STEVE : TONY;
		Vec3 stands = where(Level.OVERWORLD, other);
		if (stands != null && stands.distanceTo(at) < 5) place(other, "minecraft:overworld", at.x + 6 + " " + at.y + " " + at.z + " 90 0");
		place(who, "minecraft:overworld", at.x + " " + at.y + " " + (at.z + 2) + " 180 33");
		pause(25); // whoever has just put it down waits a second
		tap(Keys.USE);
	}

	/** Tony takes a contract, and Steve is on the other side. */
	private void contract(String id) {
		if (host) {
			server("kill @e[type=!minecraft:player]");
			place(TONY, "minecraft:overworld", "1000.5 -60 0.5 180 0");
			place(STEVE, "minecraft:overworld", "1006.5 -60 0.5 180 0");
			pause(40);
			server("execute as Tony at @s run mcu contract start " + id + " 220");
			check("Tony is on it", until(100, () -> contracts().current().filter(now -> now.contract().equals(id) && !now.rival()).isPresent()));
		}
	}

	private void rivals() {
		var join = com.mcumod.phases.contract.ContractPayload.Choice.JOIN;
		meet("in"); // what one says to somebody who is not there yet is lost, and all that was said with it
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "weather clear", "difficulty normal", "gamerule immediate_respawn true",
					"gamerule pvp false", "gamemode survival @a", "effect give @a minecraft:resistance infinite 4 true", "execute as Tony run mcu side shield", "execute as Steve run mcu side hydra", "rivals met"}) server(rule);
		}
		check("on opposed sides", until(100, () -> ctx.computeOnClient(mc -> other(mc) != null && com.mcumod.phases.side.Sides.areFoes(mc.player, other(mc)))));
		meet("sides");
		contract(SAMPLES);
		meet("not_called");
		if (!host) {
			check("nobody is called where players may not fight", !until(60, () -> contracts().invitation().isPresent()));
		}
		meet("quiet");
		if (host) {
			server("execute as Tony at @s run mcu contract stop");
			server("gamerule pvp true");
			pause(20);
		}
		contract(SAMPLES);
		if (!host) {
			check("Steve is called to stop it", until(200, () -> contracts().invitation().filter(one -> one.rival() && one.from().equals(TONY)).isPresent()));
			pause(10);
			shot("a_called");
			tap(Keys.JOURNAL);
			check("the button says to stop them, not to join", until(100, () -> hasButton("stop")) && !hasButton("join"));
			shot("b_journal_called");
			tap(Keys.JOURNAL);
			choose(join, SAMPLES);
			check("against it", until(100, () -> contracts().current().filter(com.mcumod.phases.contract.ContractView.Current::rival).isPresent()) && errand().equals("retrieve.rival.go"));
		}
		meet("both");
		check("each sees only their own on it", contracts().current().filter(now -> now.members().equals(java.util.List.of(host ? TONY : STEVE))).isPresent());
		if (host) check("Tony has the other thing to do", errand().equals("retrieve.go"));

		// The crate: Steve is there first.
		check("the crate is there, for both", comes(com.mcumod.phases.contract.ContractEntities.CRATE, host ? 76.5 : -75.5));
		meet("crate");
		if (!host) {
			pause(40); // its guards too
			takeCrate(STEVE);
			check("Steve takes it", until(60, () -> carries(false)) && errandIs("retrieve.rival.bring"));
			shot("c_steve_has_it");
		}
		if (host) check("Tony is told that somebody came to stop him", until(600, () -> ctx.computeOnClient(mc -> com.mcumod.client.hud.AlertBanner.shown() != null
				&& com.mcumod.client.hud.AlertBanner.shown().text().getString().equals(net.minecraft.network.chat.Component.translatable("alert.mcu.contract.disputed").getString()))));
		meet("taken");
		check("seen on Steve's back by both", until(60, () -> carries(false)) && !carries(true));
		if (host) {
			Vec3 at = where(Level.OVERWORLD, STEVE);
			if (at != null) place(TONY, "minecraft:overworld", at.x + " " + at.y + " " + (at.z + 6) + " 180 0");
			check("Tony is told that it is gone", errandIs("retrieve.taken"));
			shot("d_taken");
		}
		meet("chase");

		// Tony strikes Steve down.
		int[] before = purse();
		if (host) {
			server("item replace entity Tony weapon.mainhand with minecraft:netherite_sword");
			server("effect clear Steve");
			pause(10);
			for (int k = 0; k < 14 && carries(false); k++) {
				Vec3 at = where(Level.OVERWORLD, STEVE);
				if (at == null) break;
				place(TONY, "minecraft:overworld", at.x + " " + at.y + " " + (at.z + 2) + " 180 15");
				pause(14);
				tap(Keys.ATTACK);
			}
			check("beaten, Steve drops it", until(60, () -> !carries(false)) && errandIs("retrieve.again"));
			check("which is worth something: " + gained(before), until(60, () -> purse()[1] - before[1] == 1 && purse()[0] - before[0] >= 240));
			check("and is said, with his name (" + told() + ")", told().equals(net.minecraft.network.chat.Component.translatable("message.mcu.side.beaten", STEVE).getString()));
			server("item replace entity Tony weapon.mainhand with minecraft:air");
			signal("steve_beaten", "");
		} else {
			await("steve_beaten");
			check("Steve is back, still on it", until(100, () -> ctx.computeOnClient(mc -> mc.player.isAlive())) && until(100, () -> contracts().current().filter(com.mcumod.phases.contract.ContractView.Current::rival).isPresent()));
			check("and lost nothing for it: " + gained(before), purse()[1] == before[1]);
			server("effect give @a minecraft:resistance infinite 4 true");
		}
		meet("beaten");

		// To Tony, then to Steve again.
		if (host) {
			takeCrate(TONY);
			check("Tony takes it back", until(60, () -> carries(true)) && errandIs("retrieve.bring"));
			pause(10);
			signal("tony_has_it", "");
			await("steve_saw_it");
			server("clear Tony");
			pause(10);
			ctx.getInput().holdKey(Keys.SNEAK);
			pause(5);
			tap(Keys.USE);
			ctx.getInput().releaseKey(Keys.SNEAK);
			check("and puts it down", until(60, () -> !carries(true)));
		} else {
			await("tony_has_it");
			check("Steve knows (" + errand() + ")", errandIs("retrieve.rival.taken"));
			signal("steve_saw_it", "");
		}
		meet("down");
		if (!host) {
			// Loaded for him first: he comes from where the world begins.
			var at = contracts().current().orElseThrow().goal();
			place(STEVE, "minecraft:overworld", at.getX() + ".5 -60 " + (at.getZ() + 6) + ".5 180 10");
			check("Steve finds it", appears(com.mcumod.phases.contract.ContractEntities.CRATE, 200));
			takeCrate(STEVE);
			check("Steve has it again", until(60, () -> carries(false)) && errandIs("retrieve.rival.bring"));
		}
		meet("steve_has_it");

		// He leaves the game with it on his back: it falls, and Tony may have it.
		if (host) {
			check("Steve has it, Tony knows", errandIs("retrieve.taken"));
			signal("tony_knows", "");
			check("gone, he does not have it any more (" + errand() + ")", until(200, () -> ctx.computeOnClient(mc -> other(mc) == null)) && errandIs("retrieve.again"));
			check("it lies there", appears(com.mcumod.phases.contract.ContractEntities.CRATE, 60));
			takeCrate(TONY);
			check("Tony may have it", until(60, () -> carries(true)) && errandIs("retrieve.bring"));
			signal("tony_took_it", "");
		} else {
			await("tony_knows");
			leave();
			await("tony_took_it");
			connect();
			check("back, still on it, with nothing on his back", until(100, () -> contracts().current().filter(com.mcumod.phases.contract.ContractView.Current::rival).isPresent()) && !carries(false) && errandIs("retrieve.rival.taken"));
			check("nor slowed by it", ctx.computeOnClient(mc -> Math.abs(mc.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) - 0.1) < 0.001));
			check("he sees it on Tony's", until(100, () -> carries(true)));
			shot("d2_back_in_the_game");
		}
		meet("back");
		if (host) {
			server("clear Tony");
			pause(10);
			ctx.getInput().holdKey(Keys.SNEAK);
			pause(5);
			tap(Keys.USE);
			ctx.getInput().releaseKey(Keys.SNEAK);
			check("put down once more", until(60, () -> !carries(true)));
		}
		meet("down_again");
		if (!host) {
			takeCrate(STEVE);
			check("Steve has it for good", until(60, () -> carries(false)) && errandIs("retrieve.rival.bring"));
			var end = contracts().current().orElseThrow().goal();
			place(STEVE, "minecraft:overworld", end.getX() + 40 + " -60 " + end.getZ() + ".5 90 0");
			check("two of his wait for it", until(600, () -> beyond(here(), com.mcumod.phases.story.entity.StoryEntities.HYDRA_RIFLEMAN) >= 2));
			pause(60);
		}
		meet("waiting");
		if (host) server("kill @e[type=minecraft:experience_orb]");
		pause(10);
		meet("counted");
		int[] last = purse();
		meet("purses");
		if (!host) {
			var end = contracts().current().orElseThrow().goal();
			place(STEVE, "minecraft:overworld", end.getX() + 3 + ".5 -60 " + end.getZ() + ".5 90 0");
		}
		check("over for both", until(300, () -> contracts().current().isEmpty()));
		check((host ? "a quarter for Tony: " : "half as much again for Steve: ") + gained(last), gains(last, host ? 120 : 720, host ? 0 : 2));
		check("and each is told", alerted(host ? "alert.mcu.contract.failed" : "alert.mcu.contract.stopped"));
		shot("e_over");
		check("nothing on anybody's back", !carries(true) && !carries(false));
		meet("crate_over");

		// The transmitter: one bar for both, and Steve breaks it.
		contract(RELAY);
		if (!host) {
			check("Steve is called again", until(200, () -> contracts().invitation().filter(com.mcumod.phases.contract.ContractView.Invitation::rival).isPresent()));
			choose(join, RELAY);
			check("against it again", until(100, () -> errand().equals("defence.rival.go")));
		}
		meet("relay");
		check("it is there, for both", comes(com.mcumod.phases.contract.ContractEntities.BEACON, host ? 76.5 : -75.5));
		meet("beacon");
		Vec3 stands = first(com.mcumod.phases.contract.ContractEntities.BEACON);
		place(host ? TONY : STEVE, "minecraft:overworld", stands.x + (host ? 8 : 0) + " " + stands.y + " " + (stands.z + (host ? 0 : 2)) + (host ? " 90 0" : " 180 15"));
		check("one protects it, the other is there to break it", errandIs(host ? "defence.there" : "defence.rival.there"));
		check("both see how it is: " + bossBar(), until(60, () -> bossBar().equals("Field Transmitter 100")));
		shot("f_transmitter");
		meet("at_it");
		int[] then = purse();
		meet("again");
		if (host) {
			server("data merge entity @e[type=mcu:field_beacon,limit=1] {Health:2f}");
			signal("tony_weakened", "");
		} else {
			await("tony_weakened");
			pause(15);
			server("item replace entity Steve weapon.mainhand with minecraft:netherite_sword");
			pause(20);
			tap(Keys.ATTACK);
		}
		check("broken by the other side: over for both", until(200, () -> contracts().current().isEmpty()));
		check((host ? "a quarter for Tony: " : "half as much again for Steve: ") + gained(then), gains(then, host ? 240 : 1440, host ? 0 : 2));
		check("its bar goes", until(60, () -> bossBar().equals("0 bars")));
		shot("g_broken");
		meet("end");
		if (!host) leave();
	}

	// ------------------------------------------------------------------ two sides in the same world

	/** The same for both games, unlike what one of them alone asks the server. */
	private int turns;

	/** What the server has: soldiers of S.H.I.E.L.D., of HYDRA, those after Tony, after Steve, and things and captives of contracts. */
	private int[] troops() {
		String name = "troops_" + (host ? "tony" : "steve") + cityAsked++;
		server("troops " + name);
		await(name);
		return java.util.Arrays.stream(read(name).trim().split(" ")).mapToInt(Integer::parseInt).toArray();
	}

	private boolean troopsAre(int ticks, Predicate<int[]> what) {
		for (int i = 0; i < ticks; i += 25) { // more often, and the server throws one out
			if (what.test(troops())) return true;
			pause(25);
		}
		return what.test(troops());
	}

	/** Enemies of Tony's contract; struck down by him if asked. */
	private int foes(boolean slay) {
		String name = "foes_" + (host ? "tony" : "steve") + cityAsked++;
		server("foes " + name + (slay ? " slay" : " count"));
		await(name);
		return Integer.parseInt(read(name).trim());
	}

	/** All those who are there for Tony's contract. @param what "remember" them, or how many of them are "left" */
	private int crew(String what) {
		String name = "crew" + cityAsked++;
		server("crew " + name + " " + what);
		await(name);
		return Integer.parseInt(read(name).trim());
	}

	/** Until there are none left to come for now. */
	private boolean foesAre(int ticks, int count) {
		for (int i = 0; i < ticks; i += 25) {
			if (foes(false) >= count) return true;
			pause(25);
		}
		return false;
	}

	/** Of their own will. @return why not, or "null" */
	private String join(String who, String side) {
		String name = "join_" + cityAsked++;
		server("join " + name + " " + who + " " + side);
		await(name);
		return read(name).trim();
	}

	private boolean sideIs(com.mcumod.phases.side.Side tony, com.mcumod.phases.side.Side steve) {
		return until(100, () -> ctx.computeOnClient(mc -> other(mc) != null && com.mcumod.phases.side.Sides.side(host ? mc.player : other(mc)) == tony && com.mcumod.phases.side.Sides.side(host ? other(mc) : mc.player) == steve));
	}

	private float healthOf(EntityType<?> type) {
		return ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == type && e instanceof net.minecraft.world.entity.LivingEntity one) return one.getHealth();
			return -1f;
		});
	}

	/** Both of them in a base; its people are after one of them only. */
	private void base(String structure, int x, boolean tony) {
		meet(structure);
		if (host) {
			place(TONY, "minecraft:overworld", x + ".5 -40 60.5 180 30");
			place(STEVE, "minecraft:overworld", x + 4 + ".5 -40 60.5 180 30");
			server("gamemode spectator @a");
			pause(80);
			server("place feature mcu:" + structure + " " + x + " -60 0");
			pause(40);
			// Noticed from afar, as when one walks there: nobody appears in front of whoever looks.
			place(TONY, "minecraft:overworld", x + ".5 -60 36.5 180 0");
			place(STEVE, "minecraft:overworld", x + 2 + ".5 -60 36.5 180 0");
			server("gamemode survival @a");
			server("effect give @a minecraft:resistance infinite 4 true");
			check(structure + " is manned", troopsAre(300, n -> n[tony ? 1 : 0] >= 4));
			place(TONY, "minecraft:overworld", x + ".5 -60 14.5 180 0");
			place(STEVE, "minecraft:overworld", x + 2 + ".5 -60 14.5 180 0");
			int after = tony ? 2 : 3, spared = tony ? 3 : 2;
			check(structure + ": they are after " + (tony ? TONY : STEVE), troopsAre(300, n -> n[after] >= 2));
			boolean wrong = false;
			for (int i = 0; i < 6; i++) {
				wrong |= troops()[spared] > 0;
				pause(25);
			}
			check("never after " + (tony ? STEVE : TONY), !wrong);
			server("heal"); // takes what protects them away too
		}
		meet(structure + "_shot");
		boolean me = host == tony;
		check(me ? "and hurt him" : "and he is not hurt", until(me ? 300 : 100, () -> health() < 20) == me);
		if (host) shot("a_" + structure);
		else shot("b_" + structure);
		meet(structure + "_over");
		if (host) {
			server("effect give @a minecraft:resistance infinite 4 true");
			server("effect give @a minecraft:instant_health 1 5 true");
			server("kill @e[type=!minecraft:player]");
			server("setblock " + x + " -60 " + (structure.equals("hydra_outpost") ? -4 : -3) + " minecraft:air"); // without its radio nobody comes back there
		}
		meet(structure + "_left");
	}

	/** Tony strikes Steve with a sword, in earnest. */
	private void blow(String what, boolean lands) {
		String name = "blow" + turns++;
		meet(name);
		if (host) {
			server("heal");
			server("item replace entity Tony weapon.mainhand with minecraft:iron_sword");
			place(TONY, "minecraft:overworld", "1600.5 -60 2.5 180 10");
			place(STEVE, "minecraft:overworld", "1600.5 -60 0.5 0 0");
		}
		pause(30);
		pendingHealth = health();
		meet(name + "_ready");
		if (host) tap(Keys.ATTACK);
		else hurt(what, lands);
		meet(name + "_done");
	}

	/** Tony shoots at Steve, with a soldier in between. */
	private void beam(String soldier, EntityType<?> type, boolean through) {
		String name = "beam_" + soldier;
		meet(name);
		if (host) {
			server("kit Tony iron_man");
			server("heal");
			server("kill @e[type=!minecraft:player]");
			place(TONY, "minecraft:overworld", "1600.5 -60 6.5 180 0");
			place(STEVE, "minecraft:overworld", "1600.5 -60 -1.5 0 0");
			server("summon mcu:" + soldier + " 1600.5 -60 2.5 {NoAI:1b}");
		}
		check("a soldier between them", until(100, () -> beyond(here(), type) == 1));
		pause(30);
		pendingHealth = health();
		float full = healthOf(type);
		meet(name + "_ready");
		if (host) tap(Keys.PRIMARY);
		else if (through) hurt("the beam goes through a comrade of Tony, to Steve", true);
		if (host) {
			pause(20); // on purpose: the time a beam takes to burn, or not to
			check(through ? "who feels nothing" : "one of the others is burnt (" + full + " -> " + healthOf(type) + ")", healthOf(type) < full != through);
			shot("e_" + name);
		}
		meet(name + "_done");
	}

	private void sides() {
		var shield = com.mcumod.phases.side.Side.SHIELD;
		var hydra = com.mcumod.phases.side.Side.HYDRA;
		meet("in"); // what one says to somebody who is not there yet is lost, and all that was said with it
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "weather clear", "difficulty normal", "gamerule immediate_respawn true", "gamerule natural_health_regeneration false",
					"gamerule pvp true", "execute as Tony run mcu side shield", "execute as Steve run mcu side hydra"}) server(rule);
		}
		check("each game knows both sides", sideIs(shield, hydra));
		meet("sides");
		base("hydra_outpost", 1200, true);
		base("shield_outpost", 1400, false);

		// The server says who may fight.
		blow("one may strike the other where players may fight", true);
		meet("forbid");
		if (host) server("gamerule pvp false");
		blow("not where the server forbids it", false);
		if (host) {
			server("gamerule pvp true");
			server("team add both");
			server("team modify both friendlyFire false");
			server("team join both @a");
		}
		blow("nor in the same team, whatever their sides", false);
		if (host) server("team remove both");
		blow("and again once they are not", true);
		beam("shield_agent", com.mcumod.phases.story.entity.StoryEntities.SHIELD_AGENT, true);
		beam("hydra_rifleman", com.mcumod.phases.story.entity.StoryEntities.HYDRA_RIFLEMAN, false);

		// A player who creates is not worth anything, nor wins anything.
		meet("creative");
		if (host) server("kill @e[type=!minecraft:player]");
		int[] before = counted("creative"); // without what that soldier leaves behind
		if (host) {
			server("kit Tony none");
			server("gamemode creative Tony");
			pause(10);
			server("damage Steve 1000 minecraft:player_attack by Tony");
			signal("tony_struck", "");
		} else await("tony_struck");
		pause(80); // on purpose: the time a reward would take
		check("nothing for beating somebody in creative: " + gained(before), gains(before, 0, 0));
		meet("creative_over");

		// Tony goes over to HYDRA. A squad comes after him, but only once he plays.
		if (host) {
			place(TONY, "minecraft:overworld", "1600.5 -60 0.5 180 0");
			place(STEVE, "minecraft:overworld", "1606.5 -60 0.5 180 0");
			server("effect give @a minecraft:resistance infinite 4 true");
			check("he changes sides", join(TONY, "hydra").equals("null"));
			signal("tony_changed", "");
		} else await("tony_changed");
		check("both games know it", sideIs(hydra, hydra));
		meet("changed");
		if (host) {
			server("later 3700");
			check("nobody after whoever builds", !troopsAre(200, n -> n[0] + n[1] > 0));
			server("gamemode spectator Tony");
			check("nor after whoever only looks", !troopsAre(200, n -> n[0] + n[1] > 0));
			server("difficulty peaceful");
			server("gamemode survival Tony");
			server("effect give @a minecraft:resistance infinite 4 true");
			check("nor in a peaceful world", !troopsAre(200, n -> n[0] + n[1] > 0));
			server("difficulty normal");
			check("four agents once he plays", troopsAre(800, n -> n[0] == 4));
			check("after him", troopsAre(400, n -> n[2] >= 1));
			signal("squad", "");
			check("and he is told", alerted("alert.mcu.squad.shield"));
			shot("f_squad");
		} else {
			await("squad");
			check("Steve sees them too", until(400, () -> beyond(here(), com.mcumod.phases.story.entity.StoryEntities.SHIELD_AGENT) >= 1));
			shot("g_squad_seen_by_steve");
		}
		meet("squad_seen");
		if (host) {
			server("difficulty peaceful");
			check("called back in a peaceful world, nobody is left behind", troopsAre(600, n -> n[0] + n[1] + n[4] == 0));
			server("difficulty normal");
			check("and nobody comes again", !troopsAre(200, n -> n[0] + n[1] > 0));
			shot("h_nobody_left");
		}
		meet("end");
		if (!host) leave();
	}

	// ------------------------------------------------------------------ one contract for two

	private static final String AGENT = "mcu:shield_missing_agent";

	/** Both on the side of S.H.I.E.L.D., Tony takes it and Steve comes along. */
	private void taken(String id) {
		contract(id);
		if (!host) {
			check("Steve is asked along", until(200, () -> contracts().invitation().filter(one -> !one.rival() && !one.joins() && one.from().equals(TONY) && one.contract().equals(id)).isPresent()));
			choose(com.mcumod.phases.contract.ContractPayload.Choice.JOIN, id);
		}
		check("both are on it", until(200, () -> contracts().current().filter(now -> now.contract().equals(id) && !now.rival() && java.util.Set.copyOf(now.members()).equals(java.util.Set.of(TONY, STEVE))).isPresent()));
		meet("on_" + id.substring(4));
	}

	private void allies() {
		meet("in"); // what one says to somebody who is not there yet is lost, and all that was said with it
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "weather clear", "difficulty normal", "gamerule immediate_respawn true",
					"gamemode survival @a", "effect give @a minecraft:resistance infinite 4 true", "execute as Tony run mcu side shield", "execute as Steve run mcu side shield"}) server(rule);
		}
		check("on the same side", sideIs(com.mcumod.phases.side.Side.SHIELD, com.mcumod.phases.side.Side.SHIELD));
		meet("sides");
	}

	/** What they were paid with lies nowhere, and nobody of it is left. */
	private void nothingLeft(String when) {
		if (host) check("nothing is left " + when, troopsAre(600, n -> n[0] + n[1] + n[4] == 0));
		meet("nothing" + turns++);
	}

	/** Experience of others does not count: what soldiers leave behind is swept away first. */
	private int[] counted(String when) {
		meet("sweep_" + when);
		if (host) server("kill @e[type=minecraft:experience_orb]");
		pause(10);
		meet("swept_" + when);
		int[] now = purse();
		meet("counted_" + when);
		return now;
	}

	private void together() {
		allies();
		// The crate.
		contract(SAMPLES);
		if (!host) {
			check("Steve is asked along", until(200, () -> contracts().invitation().filter(one -> !one.rival() && one.from().equals(TONY)).isPresent()));
			pause(10);
			shot("a_asked");
			tap(Keys.JOURNAL);
			check("the button says to join, not to stop them", until(100, () -> hasButton("join")) && !hasButton("stop"));
			shot("b_journal_asked");
			tap(Keys.JOURNAL);
			choose(com.mcumod.phases.contract.ContractPayload.Choice.JOIN, SAMPLES);
		}
		check("both are on it", until(200, () -> contracts().current().filter(now -> !now.rival() && java.util.Set.copyOf(now.members()).equals(java.util.Set.of(TONY, STEVE))).isPresent()));
		meet("on_it");
		check("the crate is there, for both", comes(com.mcumod.phases.contract.ContractEntities.CRATE, host ? 76.5 : 78.5));
		meet("crate");
		if (host) check("four who hold it, three for one player", foesAre(400, 4) && foes(false) == 4);
		meet("guards");
		Vec3 lies = first(com.mcumod.phases.contract.ContractEntities.CRATE); // not where it was said to be, if that was in sight
		place(host ? TONY : STEVE, "minecraft:overworld", lies.x + (host ? 12 : 14) + " -60 " + lies.z + " 90 0");
		check("both are told what to do", errandIs("retrieve.there"));
		meet("there");
		if (host) foes(true);
		meet("struck");
		if (!host) takeCrate(STEVE);
		check("on Steve's back, for both", until(100, () -> carries(false)) && !carries(true) && errandIs("retrieve.bring"));
		if (host) {
			Vec3 at = where(Level.OVERWORLD, STEVE);
			place(TONY, "minecraft:overworld", at.x + " " + at.y + " " + (at.z + 4) + " 180 5");
			pause(10);
			shot("c_on_his_back");
		}
		meet("seen_on_his_back");

		// Steve leaves in the middle, with the crate.
		if (!host) {
			leave();
			await("tony_has_it");
			connect();
			check("back, still on it", until(100, () -> contracts().current().filter(now -> now.members().size() == 2).isPresent()) && until(60, () -> carries(true)));
		} else {
			check("Steve gone, it lies there", until(200, () -> ctx.computeOnClient(mc -> other(mc) == null)) && errandIs("retrieve.again") && appears(com.mcumod.phases.contract.ContractEntities.CRATE, 60));
			takeCrate(TONY);
			check("Tony goes on with it", until(100, () -> carries(true)) && errandIs("retrieve.bring"));
			signal("tony_has_it", "");
		}
		meet("back");
		if (host) {
			var end = contracts().current().orElseThrow().goal();
			place(TONY, "minecraft:overworld", end.getX() + 40 + " -60 " + end.getZ() + ".5 90 0");
			check("two of theirs wait", troopsAre(800, n -> n[0] >= 2));
			pause(60);
			foes(true);
		}
		int[] before = counted("crate");
		if (host) {
			var end = contracts().current().orElseThrow().goal();
			place(TONY, "minecraft:overworld", end.getX() + 3 + ".5 -60 " + end.getZ() + ".5 90 0");
		}
		check("over for both", until(300, () -> contracts().current().isEmpty()));
		check("each is paid once, wherever they are: " + gained(before), gains(before, 480, 1));
		check("and told", alerted("alert.mcu.contract.done"));
		shot("d_done");
		pause(60); // on purpose: the time a second payment would take
		check("not twice: " + gained(before), gains(before, 480, 1));
		nothingLeft("of the crate");

		// Somebody to bring back from a laboratory. Steve gives up on the way.
		int x = 1500, high = -40;
		if (host) {
			server("gamemode spectator @a");
			place(TONY, "minecraft:overworld", x + ".5 -20 40.5 180 40");
			place(STEVE, "minecraft:overworld", x + ".5 -20 44.5 180 40");
			server("forceload add " + (x - 40) + " -40 " + (x + 40) + " 40");
			pause(100);
			server("fill " + (x - 32) + " -41 -32 " + (x + 32) + " -41 32 minecraft:grass_block");
			server("place feature mcu:hydra_laboratory " + x + " " + high + " 0");
			pause(60);
			server("gamemode survival @a");
			server("gamerule fall_damage false");
		}
		meet("laboratory");
		taken(AGENT);
		if (host) {
			place(TONY, "minecraft:overworld", x + 28 + ".5 -40 0.5 90 0");
			place(STEVE, "minecraft:overworld", x + 28 + ".5 -40 2.5 90 0");
		}
		check("somebody is held there, for both", appears(com.mcumod.phases.contract.ContractEntities.CAPTIVE_AGENT, 800));
		meet("captive");
		if (host) {
			check("three more than usual, two for one player", foesAre(400, 3) && foes(false) == 3);
			place(TONY, "minecraft:overworld", x + 14 + ".5 -40 0.5 90 0");
			check("there", errandIs("extraction.there"));
			server("kill @e[type=mcu:hydra_rifleman]");
			server("kill @e[type=mcu:hydra_heavy]");
			server("kill @e[type=mcu:hydra_officer]");
			Vec3 at = first(com.mcumod.phases.contract.ContractEntities.CAPTIVE_AGENT);
			place(TONY, "minecraft:overworld", at.x + " " + at.y + " " + (at.z + 1.8) + " 180 25");
			place(STEVE, "minecraft:overworld", at.x + 1.5 + " " + at.y + " " + (at.z + 2.5) + " 150 20");
			pause(20);
			signal("tony_unties", "");
			ctx.getInput().holdKey(options -> options.keyUse);
			pause(80);
			ctx.getInput().releaseKey(options -> options.keyUse);
		} else await("tony_unties");
		check("untied, for both", until(200, this::isFree) && errandIs("extraction.bring"));
		meet("untied");
		if (host) {
			server("effect give @e[type=mcu:captive_agent] minecraft:resistance infinite 4 true");
			place(TONY, "minecraft:overworld", x - 0.5 + " -52 4.5 0 0");
		}
		check((host ? "he follows Tony" : "Steve sees him follow Tony"), until(500, () -> ctx.computeOnClient(mc -> {
			Player tony = host ? mc.player : other(mc);
			for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == com.mcumod.phases.contract.ContractEntities.CAPTIVE_AGENT) return tony != null && e.distanceTo(tony) < 7;
			return false;
		})));
		shot("e_he_follows");
		meet("follows");
		if (!host) {
			choose(com.mcumod.phases.contract.ContractPayload.Choice.ABANDON, AGENT);
			check("Steve gives up", until(100, () -> contracts().current().isEmpty()));
		} else check("Tony goes on alone", until(200, () -> contracts().current().filter(now -> now.members().equals(java.util.List.of(TONY))).isPresent()));
		int[] then = counted("captive");
		if (host) {
			place(STEVE, "minecraft:overworld", "1006.5 -60 0.5 180 0"); // nobody comes up from behind while somebody else looks at them
			place(TONY, "minecraft:overworld", x + 24 + ".5 -40 8.5 90 0");
			pause(20);
			check("he comes up with him", until(1400, this::isWithTony));
			var end = contracts().current().orElseThrow().goal();
			// On the ground of this world from there on: it is flat but for where the laboratory stands.
			for (double part = 0.3; part < 0.75; part += 0.13) {
				place(TONY, "minecraft:overworld", x + (end.getX() - x) * part + " -60 " + end.getZ() * part + " 90 0");
				pause(20);
				check("and all along", until(1400, this::isWithTony));
				foes(true);
			}
			check("two of theirs wait there", troopsAre(800, n -> n[0] >= 2));
			int came = crew("remember");
			check("the captive, those who wait and those who were after them (" + came + ")", came >= 3);
			server("kill @e[type=minecraft:experience_orb]");
			pause(10);
			then = purse();
			end = contracts().current().orElseThrow().goal();
			place(TONY, "minecraft:overworld", end.getX() + ".5 -60 " + end.getZ() + ".5 90 0");
			check("brought back", until(900, () -> contracts().current().isEmpty()));
			check("Tony is paid: " + gained(then), gains(then, 480, 1));
			signal("brought", "");
		} else await("brought");
		if (!host) check("and Steve is not: " + gained(then), gains(then, 0, 0));
		meet("extracted");
		if (host) {
			// Of those of the contract: the laboratory has people of its own. They leave by themselves.
			int left = crew("left");
			for (int i = 0; i < 24 && left > 0; i++) {
				pause(25);
				left = crew("left");
			}
			check("nothing is left of the captive (" + left + ")", left == 0);
			server("forceload remove all");
		}
		meet("nothing" + turns++);

		// A look at the bar both have of the transmitter; then those who do not play.
		taken(RELAY);
		check("it is there, for both", comes(com.mcumod.phases.contract.ContractEntities.BEACON, host ? 76.5 : 78.5));
		Vec3 stands = first(com.mcumod.phases.contract.ContractEntities.BEACON);
		place(host ? TONY : STEVE, "minecraft:overworld", stands.x + (host ? 5 : 4) + " " + stands.y + " " + (stands.z + (host ? 0 : 4)) + " 90 5");
		check("both see how it is: " + bossBar(), until(100, () -> bossBar().equals("Field Transmitter 100")));
		meet("bar");
		if (host) server("data merge entity @e[type=mcu:field_beacon,limit=1] {Health:100f}");
		check("and that it suffers: " + bossBar(), until(100, () -> !bossBar().equals("Field Transmitter 100") && bossBar().startsWith("Field Transmitter")));
		shot("f_bar");
		meet("suffers");
		if (host) server("gamemode spectator Steve");
		pause(20);
		int[] last = counted("watched");
		if (host) server("execute as Tony run mcu contract finish");
		check(host ? "Tony is paid" : "whoever only looks is not", until(100, () -> contracts().current().isEmpty()) && gains(last, host ? 960 : 0, host ? 1 : 0));
		check("no bar left", until(60, () -> bossBar().equals("0 bars")));
		meet("watched");
		if (host) server("gamemode survival Steve");
		nothingLeft("of the transmitter");

		// Peace in the middle of it.
		taken(SAMPLES);
		check("another crate", comes(com.mcumod.phases.contract.ContractEntities.CRATE, host ? 76.5 : 78.5));
		int[] peace = counted("peace");
		if (host) server("difficulty peaceful");
		check("over in a peaceful world, and nobody is paid: " + gained(peace), until(200, () -> contracts().current().isEmpty()) && gains(peace, 0, 0));
		meet("peace");
		nothingLeft("in peace");
		if (host) server("difficulty normal");
		meet("end");
		if (!host) leave();
	}

	private boolean isFree() {
		return ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e instanceof com.mcumod.phases.contract.entity.Captive one) return !one.isBound();
			return false;
		});
	}

	private boolean isWithTony() {
		return ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == com.mcumod.phases.contract.ContractEntities.CAPTIVE_AGENT && e.distanceTo(mc.player) < 8) return true;
			return false;
		});
	}

	// ------------------------------------------------------------------ the server is stopped in the middle of it

	/** Both leave, the server saves, stops, and starts again with the same world: tools/duo/run.sh does that when asked. */
	private void stopped(String name) {
		meet(name + "_leaving");
		leave();
		signal((host ? "tony_" : "steve_") + name + "_left", "");
		if (host) {
			await("steve_" + name + "_left");
			signal("restart", "");
		}
		// Its own clock, with nobody in a world to count ticks for: up to two minutes.
		if (!until(4000, () -> Files.exists(file("restarted")))) throw new AssertionError("The server was not stopped and started again"); // nothing of what follows would mean anything
		check("the server was stopped, and is back", true);
		pause(200); // whoever came the very second it said so was turned away
		connect();
		check("the other one too", until(1200, () -> ctx.computeOnClient(mc -> other(mc) != null)));
		meet(name + "_back");
	}

	private void restart() {
		allies();
		taken(RELAY);
		check("the transmitter is there", comes(com.mcumod.phases.contract.ContractEntities.BEACON, host ? 76.5 : 78.5));
		Vec3 stands = first(com.mcumod.phases.contract.ContractEntities.BEACON);
		place(host ? TONY : STEVE, "minecraft:overworld", stands.x + (host ? 5 : 4) + " " + stands.y + " " + (stands.z + (host ? 0 : 4)) + " 90 5");
		check("the first wave", errandIsSoon("defence.wave"));
		meet("wave");
		if (host) check("five of them, three for one player", foesAre(600, 5) && foes(false) == 5);
		int[] before = purse();
		String task = errand();
		int wave = contracts().current().orElseThrow().count();
		stopped("wave");
		check("the contract goes on where it was, for both (" + errand() + ")", until(200, () -> errand().equals(task) && contracts().current().orElseThrow().count() == wave && contracts().current().orElseThrow().members().size() == 2));
		check("one transmitter, and its bar: " + bossBar(), until(200, () -> beyond(here(), com.mcumod.phases.contract.ContractEntities.BEACON) == 1 && bossBar().startsWith("Field Transmitter")));
		check("nobody was paid for that: " + gained(before), gains(before, 0, 0));
		if (host) {
			int[] there = troops();
			check("the same people, once (" + there[1] + " of HYDRA, " + there[4] + " transmitter)", foes(false) == 5 && there[1] == 5 && there[4] == 1);
			server("effect give @a minecraft:resistance infinite 4 true");
			foes(true);
			for (int next = 2; next <= 3; next++) {
				check("then wave " + next, errandIsSoon("defence.wave") && foesAre(900, 6));
				pause(20);
				if (next == 3) break;
				foes(true);
				check("a rest", errandIsSoon("defence.rest"));
			}
			shot("a_last_wave");
		}
		int[] last = counted("end");
		if (host) foes(true);
		check("held, over for both", until(400, () -> contracts().current().isEmpty()));
		pause(20);
		// What the last of them leave behind may be picked up as well: never less than that, and trust says how many times.
		check("each paid once: " + gained(last), until(60, () -> purse()[1] - last[1] == 1 && purse()[0] - last[0] >= 960 && purse()[0] - last[0] < 1500));
		nothingLeft("after a restart");

		// And with a crate on somebody's back.
		taken(SAMPLES);
		check("a crate", comes(com.mcumod.phases.contract.ContractEntities.CRATE, host ? 76.5 : 78.5));
		meet("crate");
		if (host) {
			foesAre(400, 4);
			Vec3 lies = first(com.mcumod.phases.contract.ContractEntities.CRATE);
			place(TONY, "minecraft:overworld", lies.x + 10 + " -60 " + lies.z + " 90 0");
			check("there", errandIs("retrieve.there"));
			foes(true);
			takeCrate(TONY);
			check("on Tony's back", until(100, () -> carries(true)));
		}
		meet("on_his_back");
		if (host) forget("restart", "restarted");
		stopped("crate");
		check("it lies there, on nobody's back (" + errand() + ")", errandIs("retrieve.again") && !carries(true) && !carries(false));
		if (host) {
			check("only one", troops()[4] == 1);
			server("effect give @a minecraft:resistance infinite 4 true");
			takeCrate(TONY);
			check("and is taken up again", until(100, () -> carries(true)) && errandIs("retrieve.bring"));
			server("execute as Tony run mcu contract stop");
		}
		check("over", until(200, () -> contracts().current().isEmpty()));
		nothingLeft("after another");
		meet("end");
		if (!host) leave();
	}

	/** Waves take their time. */
	private boolean errandIsSoon(String task) {
		return until(900, () -> errand().equals(task));
	}

	private static void forget(String... names) {
		for (String name : names) try {
			Files.deleteIfExists(file(name));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Name and share of health of the only bar on this screen, as the game draws it. */
	private String bossBar() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = net.minecraft.client.gui.components.BossHealthOverlay.class.getDeclaredField("events");
				field.setAccessible(true);
				var events = (java.util.Map<?, ?>) field.get(mc.gui.hud.getBossOverlay());
				if (events.size() != 1) return events.size() + " bars";
				var event = (net.minecraft.world.BossEvent) events.values().iterator().next();
				return event.getName().getString() + " " + Math.round(event.getProgress() * 100);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	/** One soldier on the lawn, which Tony cuts down with the sword; Steve stands that far from it. */
	private void shared(String name, double steve, int tonyHas, int steveHas) {
		meet(name);
		if (host) {
			place(TONY, "minecraft:overworld", "-199.5 -40 0.5 180 10");
			place(STEVE, "minecraft:overworld", (-199.5 + steve) + " -40 -1.7 90 0");
			pause(10);
			server("summon mcu:hydra_rifleman -199.5 -40 -1.7 {NoAI:1b,Health:1f}");
			check("a soldier in front of Tony", until(60, () -> beyond(here(), com.mcumod.phases.story.entity.StoryEntities.HYDRA_RIFLEMAN) == 1));
			pause(15);
			shot("0_" + name);
			ctx.getInput().pressKey(options -> options.keyAttack);
			until(60, () -> deed("defeat:#mcu:hydra") == tonyHas);
			pause(20);
		}
		meet(name + "_struck");
		pause(20);
		int has = deed("defeat:#mcu:hydra"), should = host ? tonyHas : steveHas;
		check("a fall " + steve + " blocks from Steve: " + has + " to their name, " + should + " expected", has == should);
	}

	/** Stage, wave, still to come, there, bodies in the world, size of the wave: as the server has them. */
	private String[] invade(String what) {
		String name = "invade" + asked++;
		server("invade " + name + " " + what);
		await(name);
		return read(name).trim().split(" ");
	}

	private boolean invaded(int ticks, java.util.function.Predicate<String[]> what) {
		for (int i = 0; i < ticks; i += 30) { // more often, and the server throws one out
			if (what.test(invade("tell"))) return true;
			pause(30);
		}
		return false;
	}

	private void barSays(String what, String text) {
		boolean says = until(100, () -> bossBar().contains(text));
		check(what + ": " + bossBar(), says);
	}

	private int asked;

	private boolean hole() {
		return ctx.computeOnClient(mc -> mc.level.hasAttached(com.mcumod.phases.invasion.InvasionModule.SKY_HOLE));
	}

	private boolean alerted() {
		return ctx.computeOnClient(mc -> com.mcumod.client.hud.AlertBanner.shown() != null);
	}

	/** The invasion of New York on a dedicated server. tools/duo/run.sh gives it an act that asks for the end of it. */
	private void invasion() {
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "difficulty normal", "gamemode creative @a", "kill @e[type=!minecraft:player]"}) server(rule);
			server("fill -4 -31 -4 4 -31 4 minecraft:light_gray_concrete");
			server("setblock 0 -30 0 mcu:portal_device");
			place(TONY, "minecraft:overworld", "3.5 -30 3.5 135 -30");
			place(STEVE, "minecraft:overworld", "50.5 -40 50.5 135 -35");
			server("fill 44 -41 44 56 -41 56 minecraft:grass_block");
			pause(60);
		}
		meet("placed");
		if (host) check("it starts", invade("start")[0].equals("NOTICE"));
		meet("started");
		check("the alert is on this screen", until(60, this::alerted));
		barSays("and the bar", "portal is opening");
		check("the hole is known here before it opens", until(60, this::hole));
		meet("warned");
		if (host) check("the first wave", invaded(900, s -> s[0].equals("WAVES")));
		meet("open");
		pause(30);
		barSays("the bar counts the waves", "wave 1 of 4");
		check("Chitauri on this screen", until(200, () -> ctx.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e instanceof com.mcumod.phases.invasion.entity.Chitauri) return true;
			return false;
		})));
		if (host) place(TONY, "minecraft:overworld", "40.5 -30 40.5 135 -52");
		pause(10);
		shot("a_portal");
		meet("seen");
		if (host) {
			place(TONY, "minecraft:overworld", "3.5 -30 3.5 135 0");
			server("effect give @a minecraft:resistance infinite 4 true");
			for (int wave = 2; wave <= 4; wave++) {
				int number = wave;
				check("then wave " + wave, invaded(2400, s -> {
					if (Integer.parseInt(s[1]) < number && s[2].equals("0")) invade("slay");
					return Integer.parseInt(s[1]) >= number;
				}));
			}
			check("the scepter waits for the last of them", invade("close")[0].equals("WAVES"));
			check("all through", invaded(1200, s -> s[2].equals("0")));
		}
		meet("last");
		barSays("the bar says it can be closed", "can be closed");
		if (!host) {
			// Gone and back in the middle of it.
			leave();
			connect();
			check("back, the hole is still there", until(100, this::hole));
			barSays("and the bar", "can be closed");
			shot("b_back");
		}
		meet("ready");
		int before = deed("use:mcu:portal_device");
		meet("counted");
		if (host) check("closed by Tony", invade("close")[0].equals("CLOSING"));
		meet("closed");
		check("the end counts here (" + before + " then " + deed("use:mcu:portal_device") + ")", until(60, () -> deed("use:mcu:portal_device") == before + 1));
		check("no bar left", until(60, () -> bossBar().equals("0 bars")));
		check("no hole left", until(200, () -> !hole()));
		pause(200);
		check("no Chitauri left on this screen", ctx.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (com.mcumod.phases.invasion.entity.Invader.isOne(e)) return false;
			return true;
		}));
		if (host) check("nor on the server", invade("tell")[4].equals("0"));
		meet("over");

		// Both leave, on their two feet: it ends without them.
		if (host) {
			check("again", invade("start")[0].equals("NOTICE") && invaded(900, s -> s[0].equals("WAVES") && Integer.parseInt(s[3]) > 2));
			place(TONY, "minecraft:overworld", "900.5 -30 3.5 135 0");
			place(STEVE, "minecraft:overworld", "900.5 -30 9.5 135 0");
			pause(40);
			server("tick sprint 2600t");
			check("over with nobody there", invaded(1200, s -> s[0].equals("none")));
			place(TONY, "minecraft:overworld", "3.5 -30 3.5 135 0");
			pause(100);
			String[] left = invade("tell");
			check("and nobody left behind: " + String.join(" ", left), left[4].equals("0"));
		}
		meet("end");
		if (!host) leave();
	}

	private void mission() {
		String fall = "defeat:mcu:red_skull";
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "difficulty normal", "gamemode survival @a", "kill @e[type=minecraft:slime]",
					"item replace entity @a weapon.mainhand with minecraft:netherite_sword", "effect give @a minecraft:resistance infinite 4 true"}) server(rule);
		}
		if (host) {
			// Ground of their own, above whatever village the world has there.
			server("gamemode spectator @a");
			place(TONY, "minecraft:overworld", "-199.5 -30 0.5 180 10");
			place(STEVE, "minecraft:overworld", "-180.5 -30 0.5 180 10");
			pause(80);
			server("fill -205 -41 -5 -140 -41 5 minecraft:grass_block");
			server("gamemode survival @a");
		}
		shared("near", 45, 1, 1);
		shared("far", 52, 2, 1);

		// What one was told is theirs alone.
		meet("alone");
		if (host) server("execute as Tony run mcu story skip mcu:hydra/contact");
		pause(40);
		meet("told");
		check("only Tony is through with the first mission", done("contact") == host);

		// Tony empties an outpost. Steve comes a while later.
		int x = 200, y = -60;
		meet("outpost");
		if (host) {
			place(STEVE, "minecraft:overworld", "60.5 -60 0.5 180 0");
			server("gamemode spectator Tony"); // nobody the place would count as a visitor
			place(TONY, "minecraft:overworld", x + ".5 -40 40.5 180 30");
			pause(80);
			server("place feature mcu:hydra_outpost " + x + " " + y + " 0");
			pause(40);
			check("empty until somebody comes", base("base_new", x, y)[0].equals("0"));
			place(TONY, "minecraft:overworld", x + ".5 -60 22.5 180 0");
			server("gamemode survival Tony");
			pause(60);
			String[] manned = base("base_tony", x, y);
			check("five men for Tony, a full chest: " + String.join(" ", manned), manned[0].equals("5") && manned[1].equals("full"));
			check("Tony has found it", deed("reach:mcu:hydra_outpost") == 1);
			shot("a_outpost_tony");
			server("kill @e[type=!minecraft:player]");
			server("data remove block " + (x - 7) + " -60 -7 LootTable");
			server("setblock " + x + " -60 -4 mcu:transmitter[post=hydra_outpost,silent=true]");
			pause(60);
			String[] left = base("base_left", x, y);
			check("nobody comes back for Tony: " + String.join(" ", left), String.join(" ", left).startsWith("0 empty silent"));
			signal("tony_emptied", "");
		} else {
			await("tony_emptied");
			check("Steve has not found it", deed("reach:mcu:hydra_outpost") == 0);
			place(STEVE, "minecraft:overworld", x + ".5 -60 20.5 180 0");
			pause(80);
			String[] manned = base("base_steve", x, y);
			check("manned and stocked again for Steve: " + String.join(" ", manned), String.join(" ", manned).startsWith("5 full on"));
			check("and Steve has found it", deed("reach:mcu:hydra_outpost") == 1);
			shot("b_outpost_steve");
		}
		meet("outposts");
		if (host) server("kill @e[type=!minecraft:player]");

		// The Red Skull, for one, then for both.
		int f = 400, high = -40, hall = high + com.mcumod.phases.story.world.Post.HALL_FLOOR + 1;
		meet("fortress");
		if (host) {
			server("gamemode spectator @a");
			place(TONY, "minecraft:overworld", f + ".5 -20 40.5 180 40");
			place(STEVE, "minecraft:overworld", f + ".5 -20 44.5 180 40");
			pause(100);
			server("fill " + (f - 30) + " -41 -30 " + (f + 30) + " -41 30 minecraft:grass_block");
			server("place feature mcu:hydra_fortress " + f + " " + high + " 0");
			pause(60);
			place(TONY, "minecraft:overworld", (f + 2) + ".5 " + hall + " 6.5 180 0");
			server("gamemode survival Tony");
			check("he rises for Tony", until(100, () -> beyond(here(), com.mcumod.phases.story.entity.StoryEntities.RED_SKULL) == 1));
			pause(30);
			server("kill @e[type=mcu:hydra_rifleman]");
			server("kill @e[type=mcu:hydra_heavy]");
			server("kill @e[type=mcu:hydra_officer]");
			String[] one = base("boss_one", f, high);
			check("220 points against one: " + one[3], one[3].equals("220"));
			signal("tony_fights", "");
		} else await("tony_fights");
		meet("joined");
		if (!host) {
			place(STEVE, "minecraft:overworld", (f - 2) + ".5 " + hall + " 6.5 180 0");
			server("gamemode survival Steve");
			pause(40);
			String[] two = base("boss_two", f, high);
			check("352 against two: " + two[3], two[3].equals("352"));
		}
		meet("both");
		check("his bar is on this screen: " + bossBar(), until(40, () -> bossBar().equals("Red Skull 100")));
		shot("c_boss");
		meet("seen");
		if (host) server("data merge entity @e[type=mcu:red_skull,limit=1] {Health:264f}");
		check("and goes down for both: " + bossBar(), until(60, () -> bossBar().equals("Red Skull 75")));
		meet("wounded");
		if (host) {
			server("data merge entity @e[type=mcu:red_skull,limit=1] {Health:180f}");
			pause(5);
			server("damage @e[type=mcu:red_skull,limit=1] 12 minecraft:player_attack by Tony");
		}
		check("the second phase is announced to both", until(140, () -> ctx.computeOnClient(mc -> com.mcumod.client.hud.AlertBanner.shown() != null
				&& com.mcumod.client.hud.AlertBanner.shown().title().getString().equals(net.minecraft.network.chat.Component.translatable("alert.mcu.red_skull_2").getString()))));
		shot("d_second_phase");
		meet("second");
		pause(60);
		if (host) {
			server("data merge entity @e[type=mcu:red_skull,limit=1] {Health:3f}");
			pause(5);
			server("damage @e[type=mcu:red_skull,limit=1] 10 minecraft:player_attack by Tony");
		}
		check("he falls for both", until(100, () -> deed(fall) == 1));
		check("his bar goes: " + bossBar(), until(60, () -> bossBar().equals("0 bars")));
		check("Steve's story is where it was", done("contact") == host);
		meet("fallen");
		pause(80);
		if (host) check("and he stays down while his victors are there", base("boss_none", f, high)[3].equals("0"));
		shot("e_victors");
		meet("end");
		if (!host) leave();
	}

	/** The second act, for one who is there and one who has not begun the first. */
	/** The invasion that goes on, up to when the scepter can end it. */
	/** Tony puts the scepter to the machine on the roof. Those who are left would throw him about, and his click would miss it. */
	private void scepter(int t, int top) {
		invade("slay");
		server("item replace entity Tony weapon.mainhand with mcu:loki_scepter");
		place(TONY, "minecraft:overworld", t + ".5 " + top + " -6.6 180 0");
		pause(5);
		until(60, () -> ctx.computeOnClient(mc -> mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
				&& mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof com.mcumod.phases.invasion.PortalDeviceBlock));
		arrived();
		ctx.getInput().pressKey(options -> options.keyUse);
	}

	private void throughTheWaves() {
		check("the machine starts", invaded(200, s -> !s[0].equals("none")));
		String[] coming = {""};
		check("all the waves are through", invaded(6000, s -> {
			// All of a wave have come, or no more can: there are only so many at once.
			if (Integer.parseInt(s[1]) < 4 && (s[2].equals("0") || s[2].equals(coming[0]))) invade("slay");
			coming[0] = s[2];
			return s[0].equals("HOLD") || s[1].equals("4") && s[2].equals("0");
		}));
	}

	private int cityAsked;

	/** Asks the server something about the city. @return people, then for Tony and for Steve: how many are after them, whether they fight in the circle */
	private String[] city(String what) {
		String name = "city_" + (host ? "tony" : "steve") + cityAsked++;
		server("city " + name + " " + what);
		await(name);
		return read(name).split(" ");
	}

	private boolean domed(boolean up) {
		return ctx.computeOnClient(mc -> {
			var domes = com.mcumod.core.energy.EnergyDomes.all(mc.level);
			return domes.size() == 1 && domes.getFirst().up(mc.level.getGameTime()) == up;
		});
	}

	/** @return the generator is there, its dome is up, how wide it is, Steve is allowed */
	private String[] base(String what) {
		return base("dome", what);
	}

	/** The same of the server of the base: how it is, what its relay gives, the name of that one, Steve is allowed. */
	private String[] base(String order, String what) {
		String name = order + "_" + (host ? "tony" : "steve") + cityAsked++;
		server(order + " " + name + " " + what);
		await(name);
		return read(name).split(" ");
	}

	private boolean dialled() {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.BaseDomeScreen);
	}

	/** What no screen would ask. */
	private void wish(com.mcumod.phases.wakanda.dome.BaseDomePayloads.Act act, int value, String name) {
		ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.mcumod.phases.wakanda.dome.BaseDomePayloads.Wish(new net.minecraft.core.BlockPos(0, -60, 0), act, value, name)));
		pause(15);
	}

	private void useIt() {
		ctx.getInput().pressKey(Keys.USE);
		pause(12);
	}

	/** Every height and every block of the ground shown instead of the base, as this game has it. */
	private int mirage() {
		return ctx.computeOnClient(mc -> {
			var ground = com.mcumod.client.render.energy.ClearLand.ground(mc.level, new net.minecraft.core.BlockPos(0, -60, 0));
			if (ground == null) return 0;
			int sum = 1;
			for (int i = 0; i < ground.size() * ground.size(); i++) if (ground.changes(i)) for (int y = ground.lowest(i); y <= ground.highest(i); y++) sum = sum * 31 + net.minecraft.world.level.block.Block.getId(ground.seen(i, y, false));
			return sum;
		});
	}

	/** Tony's server: it hears Tony only, then Steve too, who commands the base but neither manages it nor has the suits of Tony; then Tony only again. */
	private void jarvisBase() {
		jarvisServer();

		check(host ? "it listens to Tony" : "it does not listen to a stranger", host ? until(100, () -> heard(true)) : !until(60, () -> heard(true)));
		if (host) check("Tony manages it", wish(Act.NAME, 0, "Hangar") == Answer.DONE && last().right() == Right.MANAGE);
		meet("listened");
		if (host) {
			await("steve_tried");
			String[] now = base("jarvis", "tell");
			check("a stranger changed nothing: " + String.join(" ", now), now[1].equals("0") && now[2].equals("Hangar") && now[3].equals("false"));
		} else {
			useIt();
			check("a stranger is told nothing by the screen", last() == null);
			check("nor by any wish", wish(Act.LOOK, 0, "") == null && wish(Act.ON, 0, "") == null && wish(Act.NAME, 0, "Steve") == null && wish(Act.INVITE, 0, "Steve") == null);
			check("nor by voice", ask("status report") == null);
			signal("steve_tried", "");
		}
		meet("stranger");

		if (host) check("Tony allows Steve", wish(Act.INVITE, 0, "Steve") == Answer.DONE);
		meet("allowed");
		check("now both are heard", until(100, () -> heard(true)));
		check(host ? "Tony has the suits" : "Steve does not have the suits", ctx.computeOnClient(mc -> com.mcumod.core.assist.Assistants.commandsSuits(mc.player)) == host);
		meet("both");
		if (host) await("steve_did");
		else {
			check("someone allowed gets an answer", ask("status report") != null);
			check("and commands the base", wish(Act.ON, 0, "") == Answer.DONE && last().right() == Right.COMMAND);
			check("but does not manage it", wish(Act.NAME, 0, "Steve") == Answer.NOT_ALLOWED && wish(Act.MODE, 1, "") == Answer.NOT_ALLOWED && wish(Act.INVITE, 0, "Steve") == Answer.NOT_ALLOWED
					&& wish(Act.DISMISS, 0, "Steve") == Answer.NOT_ALLOWED && wish(Act.ASSISTANT, 0, "friday") == Answer.NOT_ALLOWED);
			signal("steve_did", "");
		}
		check("both see the lamp", until(60, () -> ctx.computeOnClient(mc -> mc.level.getBlockState(new net.minecraft.core.BlockPos(4, -60, 1)).getValueOrElse(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, false))));
		shot(host ? "a_tony" : "b_steve");
		if (host) {
			String[] now = base("jarvis", "tell");
			check("only the relay moved: " + String.join(" ", now), now[1].equals("15") && now[2].equals("Hangar") && now[3].equals("true"));
		}
		meet("done");

		// By the speaker, and by none; each for themselves.
		if (host) {
			place(STEVE, "minecraft:overworld", "15.5 -60 6.5 180 0");
			pause(20);
			signal("steve_between", "");
			await("steve_unheard");
			place(STEVE, "minecraft:overworld", "30.5 -60 5.5 180 0");
			pause(20);
			signal("steve_far", "");
			await("steve_heard");
			check("Tony is still heard", heard(true));
		} else {
			await("steve_between");
			check("between the two, nobody hears Steve", until(60, () -> heard(false)));
			signal("steve_unheard", "");
			await("steve_far");
			check("the speaker hears Steve", until(60, () -> heard(true)));
			check("but the screen is too far", wish(Act.OFF, 0, "") == null);
			signal("steve_heard", "");
		}
		meet("apart");
		if (host) {
			check("Tony changes his mind", wish(Act.DISMISS, 0, "Steve") == Answer.DONE);
			check("the relay is as Steve left it", base("jarvis", "tell")[1].equals("15"));
		}
		meet("dismissed");
		check(host ? "it still listens to Tony" : "it does not listen to Steve any more", until(60, () -> heard(host)));
		leave();
	}

	/** Two hands in the same machine, and a workshop whose server nobody is near. */
	private void machines() {
		net.minecraft.core.BlockPos generator = new net.minecraft.core.BlockPos(0, -60, 0), shop = new net.minecraft.core.BlockPos(0, -60, 5);
		meet("in");
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "time set noon", "kill @e[type=!minecraft:player]", "gamemode survival @a", "clear @a"}) server(rule);
			place(TONY, "minecraft:overworld", "-0.5 -60 2.5 180 20");
			place(STEVE, "minecraft:overworld", "1.5 -60 2.5 160 20");
			pause(40);
			server("setblock 0 -60 0 mcu:arc_generator[facing=south,reactor=1]");
			int[] tony = net.minecraft.core.UUIDUtil.uuidToIntArray(ctx.computeOnClient(mc -> mc.player.getUUID()));
			server("setblock 0 -60 5 mcu:jarvis_workshop{home:[I;100000,-60,100000],keeper:[I;" + tony[0] + "," + tony[1] + "," + tony[2] + "," + tony[3] + "]}");
			pause(10);
		}
		meet("ready");
		press(generator);
		check("both have it open", until(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.machine.ReactorScreen)));
		for (int i = 0; i < 5; i++) {
			check("both see the reactor in it", until(60, () -> ctx.computeOnClient(mc -> mc.player.containerMenu.getSlot(0).hasItem())));
			meet("grab" + i);
			fast(0);
			pause(20); // on purpose: what the server has to say about it
			int mine = reactors();
			signal((host ? "tony_has" : "steve_has") + i, "" + mine);
			String other = (host ? "steve_has" : "tony_has") + i;
			await(other);
			check("one of them has it, and only one (" + mine + ")", mine + Integer.parseInt(read(other).trim()) == 1 && ctx.computeOnClient(mc -> !mc.player.containerMenu.getSlot(0).hasItem()));
			meet("counted" + i);
			if (mine == 1) fast(ctx.computeOnClient(mc -> mc.player.containerMenu.slots.stream().filter(s -> s.index > 1 && s.hasItem()).mapToInt(s -> s.index).findFirst().orElse(0)));
			pause(10);
		}
		shot(host ? "machines_tony" : "machines_steve");
		ctx.runOnClient(mc -> mc.player.closeContainer());
		meet("closed");
		press(shop);
		boolean open = until(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.jarvis.WorkshopScreen));
		check(host ? "his workshop opens for Tony, far from its server" : "it does not for Steve", open == host);
		meet("done");
		leave();
	}

	private void press(net.minecraft.core.BlockPos at) {
		ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false)));
	}

	private void fast(int slot) {
		ctx.runOnClient(mc -> mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, slot, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, mc.player));
	}

	private int reactors() {
		return ctx.computeOnClient(mc -> mc.player.getInventory().countItem(com.mcumod.phases.phase1.item.Phase1Items.ARC_REACTOR));
	}

	/** That of Tony, with current, a relay with a lamp and a speaker far away; both players next to it. */
	private void jarvisServer() {
		meet("in"); // the orders below are for both
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "kill @e[type=!minecraft:player]", "gamemode survival @a", "effect give @a minecraft:resistance infinite 4 true"}) server(rule);
			place(TONY, "minecraft:overworld", "-0.5 -60 3.5 180 20");
			place(STEVE, "minecraft:overworld", "1.5 -60 3.5 160 20");
			pause(40);
			server("fill -3 -60 -1 30 -60 -1 mcu:stark_cable");
			server("setblock -4 -60 -1 mcu:arc_generator[facing=west,reactor=3]");
			server("setblock 3 -60 0 minecraft:stone");
			server("setblock 3 -60 1 mcu:jarvis_relay[facing=south]");
			server("setblock 4 -60 1 minecraft:redstone_lamp");
			server("setblock 30 -60 0 minecraft:stone");
			server("setblock 30 -60 1 mcu:jarvis_speaker[facing=south]");
			pause(10);
			base("jarvis", "put");
			boolean on = false;
			for (int i = 0; i < 60 && !on; i++) {
				pause(10);
				on = base("jarvis", "tell")[0].equals("ON");
			}
			check("the server of Tony has started", on);
			signal("put", "");
		} else await("put");
	}

	/** Said by the assistant in the server of Tony: to him, to Steve while he is a stranger, then once he is allowed, then no more. */
	private void baseVoice() {
		jarvisServer();
		if (host) {
			check("it listens to Tony", until(100, () -> heard(true)));
			check("the relay has a name", wish(Act.NAME, 0, "Hangar") == Answer.DONE);
			check("its game knows it", until(60, () -> ctx.computeOnClient(mc -> com.mcumod.client.assistant.JarvisBase.hearing().names().contains("Hangar"))));
		}
		meet("named");

		if (host) {
			await("steve_tried");
			check("a stranger opened nothing", base("jarvis", "tell")[1].equals("0"));
		} else {
			check("nobody answers a stranger", ask("open the hangar") == null);
			signal("steve_tried", "");
		}
		silence("stranger");
		both("Tony is answered", "whoever is there hears it", true, "open the hangar", "Hangar");
		if (host) check("and it is done", base("jarvis", "tell")[1].equals("15"));
		meet("tony_opened");

		if (host) check("Tony allows Steve", wish(Act.INVITE, 0, "Steve") == Answer.DONE);
		meet("allowed");
		check("now both are heard", until(100, () -> heard(true)));
		silence("guest");
		both("a guest is answered", "Tony hears it too", false, "close the hangar", "Hangar");
		if (host) check("and it is done", base("jarvis", "tell")[1].equals("0"));
		silence("suits");
		both("the suits are not for a guest", "Tony hears it too", false, "call the mark 43", "The suits answer to Tony alone");
		silence("private");
		if (host) {
			String where = ask("where am i");
			check("Tony learns where he is: " + where, where != null && where.contains("-60"));
			signal("tony_asked", "");
			await("steve_listened");
		} else {
			await("tony_asked");
			check("that is not said to Steve", !until(60, () -> ctx.computeOnClient(mc -> com.mcumod.client.assistant.AssistantHud.last()) != null));
			signal("steve_listened", "");
		}

		net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(0, -60, 0), relay = new net.minecraft.core.BlockPos(3, -60, 1);
		var night = new com.mcumod.phases.stark.jarvis.talk.Routine("Night mode", List.of(com.mcumod.phases.stark.jarvis.talk.Routine.Step.relay(com.mcumod.phases.stark.jarvis.talk.Routine.Kind.ON, relay),
				com.mcumod.phases.stark.jarvis.talk.Routine.Step.suit(com.mcumod.phases.stark.jarvis.talk.Routine.Kind.SUIT_HOME, "")));
		if (host) await("steve_saved");
		else {
			check("a guest makes no routine", routine(() -> com.mcumod.client.assistant.BaseRoutines.save(at, "", night)) == Answer.NOT_ALLOWED);
			signal("steve_saved", "");
		}
		if (host) check("Tony does", routine(() -> com.mcumod.client.assistant.BaseRoutines.save(at, "", night)) == Answer.DONE);
		meet("routine");
		check("both know its name", until(60, () -> ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(com.mcumod.phases.stark.jarvis.talk.BaseTalk.ROUTINES, List.of()).contains("Night mode"))));
		silence("night");
		both("a guest has it done, but for the suits", "Tony hears it too", false, "night mode", "1 of 2. The suits answer to Tony alone");
		if (host) check("the relay is on", base("jarvis", "tell")[1].equals("15"));
		shot(host ? "voice_tony" : "voice_steve");
		meet("done");
		named();

		if (host) check("Tony changes his mind", wish(Act.DISMISS, 0, "Steve") == Answer.DONE);
		meet("dismissed");
		if (host) await("steve_again");
		else {
			check("it does not listen to Steve any more", until(60, () -> heard(false)));
			check("nor answers him", ask("close the hangar") == null);
			signal("steve_again", "");
		}
		if (host) check("the relay is as it was", base("jarvis", "tell")[1].equals("15"));
		meet("over");
		if (!host) leave(); // Tony does right after
	}

	/** Tony talks about Steve, as the microphone writes it: a suit of his goes where he says, and nowhere as long as nobody can tell who was meant. */
	private void named() {
		var steve = ctx.computeOnClient(mc -> mc.getConnection().getOnlinePlayers().stream().map(info -> info.getProfile()).filter(one -> one.name().equals("Steve")).findFirst().orElseThrow());
		var others = com.mcumod.client.assistant.PlayerNames.others;
		if (host) {
			server("gamerule pvp true");
			server("station put");
			check("a suit of Tony is at home", until(100, () -> parked() == 4));
			String said = hear("jarvis protect [unk]");
			check("nobody knows who that is: " + said, said != null && said.contains("I do not know who that is"));
			said = hear("jarvis attack bob");
			check("nor who this is: " + said, said != null && said.contains("I do not know who that is"));
			check("no suit goes after whoever is there", suit("unknown")[0] == 8);

			ctx.runOnClient(mc -> com.mcumod.client.assistant.PlayerNames.others = () -> List.of(new com.mcumod.client.assistant.PlayerNames.Online(steve.id(), "Steve"),
					new com.mcumod.client.assistant.PlayerNames.Online(new java.util.UUID(1, 1), "Stevie")));
			said = hear("jarvis attack steve");
			check("two names alike: " + said, said != null && said.contains("Whom do you mean, sir: Steve, Stevie?"));
			check("and no suit goes meanwhile", suit("doubt")[0] == 8);
			said = hear("the second one");
			check("the other one is not there: " + said, said != null && said.contains("Stevie is nowhere to be found"));
			check("so that none goes", suit("other")[0] == 8);
			ctx.runOnClient(mc -> com.mcumod.client.assistant.PlayerNames.others = others);
		}
		meet("nobody");
		check(host ? "Steve is as he was" : "nothing comes at Steve", bar()[0] == bar()[1] && suits() == 0);
		meet("untouched");

		if (host) {
			String said = hear("jarvis attack steve");
			check("Steve attacked by his name: " + said, said != null && said.contains("Steve") && said.contains("Mark 43"));
			ctx.runOnClient(mc -> com.mcumod.client.config.ClientSettings.get().nicknames().put(steve.id(), "Steve", "Captain", 0));
			check("the suit has left", until(200, () -> parked() == 0));
			said = hear("jarvis protect captain");
			check("then protected by his nickname: " + said, said != null && said.contains("Steve") && said.contains("Mark 43"));
			ctx.runOnClient(mc -> com.mcumod.client.config.ClientSettings.get().nicknames().put(steve.id(), "Steve", "", 0));
		}
		meet("sent");
		check(host ? "the suit is seen next to Steve" : "a suit comes to Steve", until(700, () -> suits() == 1));
		shot(host ? "voice_named_tony" : "voice_named_steve");
		meet("escort");
		if (host) {
			String said = hear("jarvis send the mark 43 back to its station");
			check("and home: " + said, said != null && said.contains("going home"));
			check("it is there", until(700, () -> parked() == 4));
		}
		meet("at_home");
		disguised(steve.id());
	}

	/** Steve looks like Banner, who does not play here: nothing that Tony can say or read tells that it is him. */
	private void disguised(java.util.UUID steve) {
		if (host) {
			server("disguise Steve Banner");
			ctx.runOnClient(mc -> com.mcumod.client.config.ClientSettings.get().nicknames().put(steve, "Steve", "Captain", 0));
			check("Tony can name Banner, and nobody else", until(100, () -> ctx.computeOnClient(mc -> com.mcumod.client.assistant.PlayerNames.others.get().stream().map(one -> one.name()).toList()).equals(List.of("Banner"))));
			for (String sentence : List.of("jarvis protect steve", "jarvis attack steve", "jarvis protect captain", "jarvis attack captain")) {
				String said = hear(sentence);
				check("\"" + sentence + "\" means nobody: " + said, said != null && said.contains("I do not know who that is"));
			}
			for (String sentence : List.of("protect Steve", "attack Steve", "put Steve in the mark 43")) {
				String said = ask(sentence);
				check("\"" + sentence + "\", in writing, finds nobody: " + said, said != null && said.toLowerCase(java.util.Locale.ROOT).contains("steve is nowhere to be found") && !said.contains("Banner"));
			}
			check("no suit shows who it is", suit("disguised")[0] == 8);
			ctx.runOnClient(mc -> mc.setScreenAndShow(new com.mcumod.client.gui.jarvis.PlayerNamesScreen(null)));
			pause(10);
			shot("voice_disguised_names");
			ctx.runOnClient(mc -> mc.setScreenAndShow(null));
			String said = hear("jarvis protect banner");
			check("whoever is seen as Banner is Banner: " + said, said != null && said.contains("Mark 43") && said.contains("Banner") && !said.contains("Steve"));
			check("a suit leaves", until(200, () -> parked() == 0));
			said = hear("jarvis send the mark 43 back to its station");
			check("and comes home: " + said, said != null && said.contains("going home") && until(700, () -> parked() == 4));
			ctx.runOnClient(mc -> com.mcumod.client.config.ClientSettings.get().nicknames().put(steve, "Steve", "", 0));
		}
		meet("fooled");
		if (!host) ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.mcumod.phases.phase2.synth.Disguise.Wish("")));
		if (host) check("Steve again", until(100, () -> ctx.computeOnClient(mc -> com.mcumod.client.assistant.PlayerNames.others.get().stream().map(one -> one.name()).toList()).equals(List.of("Steve"))));
		meet("himself");
		if (host) server("disguise Steve none");
	}

	/** Neither game has anything left to say from before. */
	private void silence(String name) {
		ctx.runOnClient(mc -> {
			com.mcumod.client.assistant.AssistantHud.clear();
			com.mcumod.client.assistant.AssistantHud.last();
		});
		meet("silence_" + name);
	}

	/** One of them says it, both hear the answer. */
	private void both(String theirs, String others, boolean tony, String sentence, String part) {
		boolean mine = host == tony;
		String said;
		if (mine) said = ask(sentence);
		else {
			String[] heard = {null};
			until(300, () -> (heard[0] = ctx.computeOnClient(mc -> com.mcumod.client.assistant.AssistantHud.last())) != null);
			said = heard[0];
		}
		check((mine ? theirs : others) + ": " + said, said != null && said.contains(part));
		meet("both_" + sentence.replace(' ', '_'));
	}

	/** What the server of the base answers to something about its routines; null for nothing. */
	private Answer routine(Runnable what) {
		var before = ctx.computeOnClient(mc -> com.mcumod.client.assistant.BaseRoutines.last());
		ctx.runOnClient(mc -> what.run());
		return until(60, () -> ctx.computeOnClient(mc -> com.mcumod.client.assistant.BaseRoutines.last()) != before) ? ctx.computeOnClient(mc -> com.mcumod.client.assistant.BaseRoutines.last()).answer().orElse(null) : null;
	}

	private boolean heard(boolean yes) {
		return ctx.computeOnClient(mc -> com.mcumod.core.assist.Assistants.available(mc.player) && com.mcumod.client.assistant.JarvisBase.hearing() != null) == yes;
	}

	/** What the server of the base said last to this game. */
	private com.mcumod.phases.stark.jarvis.JarvisPayloads.View last() {
		return ctx.computeOnClient(mc -> com.mcumod.client.assistant.JarvisBase.last());
	}

	/** Asks that of the server of Tony, about its relay. @return null for no answer at all */
	private Answer wish(Act act, int value, String text) {
		var before = last();
		ctx.runOnClient(mc -> com.mcumod.client.assistant.JarvisBase.ask(new net.minecraft.core.BlockPos(0, -60, 0), act, new net.minecraft.core.BlockPos(3, -60, 1), value, text));
		return until(30, () -> last() != before) ? last().answer().orElse(null) : null;
	}

	/** Tony's dome: Steve sees what Tony sees from outside, can do nothing to it, then is allowed to. */
	private void baseDome() {
		var acts = com.mcumod.phases.wakanda.dome.BaseDomePayloads.Act.values();
		meet("in"); // the orders below are for both
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "difficulty normal", "kill @e[type=!minecraft:player]", "gamemode survival @a", "effect give @a minecraft:resistance infinite 4 true"}) server(rule);
			place(TONY, "minecraft:overworld", "2.5 -60 0.5 90 35");
			place(STEVE, "minecraft:overworld", "45.5 -60 20.5 115 0");
			pause(60);
			// A land that is not flat: a hill on one side, a pond on the other; the base in the middle.
			server("fill -40 -60 -40 -10 -57 40 minecraft:grass_block");
			server("fill -40 -56 -40 -20 -54 40 minecraft:grass_block");
			server("fill 8 -61 14 30 -61 40 minecraft:water");
			server("fill -6 -60 -14 8 -50 -4 minecraft:bricks hollow");
			pause(10);
			String[] first = base("put");
			check("Tony's dome is up", first[0].equals("true") && first[1].equals("true"));
			signal("put", "");
		} else await("put");
		check("both have the dome", until(80, () -> domed(true)));
		meet("up");
		// The same land for both, from the same place.
		if (host) place(TONY, "minecraft:overworld", "47.5 -60 18.5 115 0");
		check("the base is hidden from outside", until(200, () -> ctx.computeOnClient(mc -> com.mcumod.client.render.energy.DomeVeil.hides(0.5, -55, -9.5))));
		pause(60);
		int mine = mirage();
		signal((host ? "tony" : "steve") + "_mirage", String.valueOf(mine));
		await((host ? "steve" : "tony") + "_mirage");
		check("both see the same land there (" + mine + ")", mine != 0 && read((host ? "steve" : "tony") + "_mirage").equals(String.valueOf(mine)));
		shot(host ? "a_tony_outside" : "a_steve_outside");
		meet("outside");
		if (host) {
			place(STEVE, "minecraft:overworld", "2.5 -60 0.5 90 35");
			server("item replace entity Steve weapon.mainhand with minecraft:netherite_pickaxe");
			server("effect give Steve minecraft:haste infinite 4 true");
			pause(20);
			signal("steve_near", "");
			await("steve_tried");
			String[] now = base("tell");
			check("a stranger changed nothing: " + String.join(" ", now), now[0].equals("true") && now[1].equals("true") && now[2].equals("24") && now[3].equals("false"));
			server("gamemode creative Steve");
			pause(10);
			signal("steve_creative", "");
			await("steve_tried_creative");
			check("not even with creative hands", base("tell")[0].equals("true"));
			server("gamemode survival Steve");
		} else {
			await("steve_near");
			pause(20);
			useIt();
			pause(30);
			check("a stranger cannot open it", !dialled());
			shot("b_steve_refused");
			ctx.getInput().holdKey(Keys.ATTACK);
			pause(80);
			ctx.getInput().releaseKey(Keys.ATTACK);
			for (var act : acts) wish(act, act == com.mcumod.phases.wakanda.dome.BaseDomePayloads.Act.RADIUS ? 16 : 0, "Steve");
			pause(30);
			check("nor by any other way", !dialled());
			signal("steve_tried", "");
			await("steve_creative");
			pause(10);
			ctx.getInput().pressKey(Keys.ATTACK);
			pause(20);
			check("it is still there for Steve", ctx.computeOnClient(mc -> mc.level.getBlockState(new net.minecraft.core.BlockPos(0, -60, 0)).is(com.mcumod.phases.wakanda.dome.BaseDomes.GENERATOR)));
			signal("steve_tried_creative", "");
		}
		meet("strangers");
		if (host) {
			// Tony lets Steve in, by the first letters of the name.
			place(STEVE, "minecraft:overworld", "0.5 -60 3.5 180 25");
			place(TONY, "minecraft:overworld", "2.5 -60 0.5 90 35");
			pause(30);
			useIt();
			check("Tony opens it", until(60, this::dialled));
			double[] box = ctx.computeOnClient(mc -> {
				if (mc.gui.screen() != null) for (var child : mc.gui.screen().children()) if (child instanceof net.minecraft.client.gui.components.EditBox field) {
					double scale = mc.getWindow().getGuiScale();
					return new double[] {(field.getX() + 20) * scale, (field.getY() + 4) * scale};
				}
				return new double[] {0, 0};
			});
			ctx.getInput().setCursorPos(box[0], box[1]);
			pause(2);
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			pause(2);
			ctx.getInput().typeChars("st");
			pause(4);
			shot("c_tony_types");
			ctx.getInput().pressKey(InputConstants.KEY_RETURN);
			pause(20);
			shot("c_tony_allowed_steve");
			check("Steve is on the list", base("tell")[3].equals("true"));
			ctx.runOnClient(mc -> mc.gui.screen().onClose());
			signal("allowed", "");
			await("steve_switched");
			check("Tony sees it go out", until(40, () -> !base("tell")[1].equals("true")));
			signal("tony_saw", "");
			await("steve_on");
			check("a friend does not change the list: " + String.join(" ", base("tell")), base("tell")[3].equals("true"));
			signal("tony_leaves", "");
		} else {
			await("allowed");
			pause(20);
			useIt();
			check("a friend opens it", until(60, this::dialled));
			shot("d_steve_opens");
			check("a friend is not shown how to change the list", ctx.computeOnClient(mc -> mc.gui.screen().children().stream().noneMatch(child -> child instanceof net.minecraft.client.gui.components.EditBox)));
			ctx.clickScreenButton("screen.mcu.dome_switch_off");
			check("a friend switches it off", until(60, () -> domed(false)));
			signal("steve_switched", "");
			await("tony_saw");
			wish(com.mcumod.phases.wakanda.dome.BaseDomePayloads.Act.DISMISS, 0, "Steve");
			ctx.clickScreenButton("screen.mcu.dome_switch_on");
			check("and on", until(60, () -> domed(true)));
			ctx.runOnClient(mc -> mc.gui.screen().onClose());
			signal("steve_on", "");
			await("tony_leaves");
			check("Tony is gone", until(400, () -> players(here()) == 1));
			pause(60);
			String[] now = base("tell");
			check("the dome stands without its owner", now[0].equals("true") && now[1].equals("true") && domed(true));
			ctx.getInput().holdKey(Keys.ATTACK);
			check("a friend can take it away", until(500, () -> ctx.computeOnClient(mc -> mc.level.getBlockState(new net.minecraft.core.BlockPos(0, -60, 0)).isAir())));
			ctx.getInput().releaseKey(Keys.ATTACK);
			check("and its dome with it", until(60, () -> ctx.computeOnClient(mc -> com.mcumod.core.energy.EnergyDomes.all(mc.level).isEmpty())));
			leave();
		}
	}

	/** The hidden city, one of them within and the other without; a grudge against one only; a challenge the other cannot join. */
	private void wakanda() {
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "difficulty normal", "kill @e[type=minecraft:slime]", "gamemode spectator @a"}) server(rule);
			place(TONY, "minecraft:overworld", "0.5 -20 20.5 180 10");
			place(STEVE, "minecraft:overworld", "4.5 -20 20.5 180 10");
			pause(100);
			city("build");
			pause(100);
			signal("built", "");
		} else await("built");
		check("both have the dome", until(60, () -> domed(true)));
		String[] all = city("tell");
		check("the city is full: " + all[0], Integer.parseInt(all[0]) == com.mcumod.phases.wakanda.WakandaPlan.POSTS.stream().filter(post -> post.who() != com.mcumod.phases.wakanda.WakandaPlan.Who.TRADER).count());
		meet("full");
		// Steve outside sees savanna, and not Tony who is within.
		if (host) {
			server("gamemode survival @a");
			server("effect give @a minecraft:resistance infinite 4 true");
			place(TONY, "minecraft:overworld", "0.5 -30 44.5 180 0");
			place(STEVE, "minecraft:overworld", "0.5 -20 92.5 180 10");
			server("gamemode spectator Steve");
		}
		pause(60);
		check(host ? "nothing is hidden from who is within" : "Tony and the city are hidden from who is without", ctx.computeOnClient(mc -> {
			boolean friend = com.mcumod.client.render.energy.DomeVeil.hides(0.5, -30, 44.5), palace = com.mcumod.client.render.energy.DomeVeil.hides(0.5, -20, -34.5);
			return friend != host && palace != host;
		}));
		shot(host ? "a_within" : "a_without");
		meet("seen");
		// Both talk to the king: each has heard him for themselves.
		if (host) city("talk tchalla Tony");
		pause(20);
		boolean wanted = ctx.computeOnClient(mc -> com.mcumod.phases.story.Stories.of(mc.level.registryAccess()).asksFor("use:mcu:tchalla"));
		check("the king spoke to Tony only: " + deed("use:mcu:tchalla") + (wanted ? "" : ", no mission asks for it"), until(40, () -> deed("use:mcu:tchalla") == (host && wanted ? 1 : 0)));
		meet("king");
		if (host) server("gamemode survival Steve");
		// Tony cuts the generator: the guards are after Tony, not after Steve.
		if (host) {
			place(TONY, "minecraft:overworld", "-20.5 -30 0.5 90 0");
			place(STEVE, "minecraft:overworld", "-18.5 -30 3.5 90 0");
			pause(20);
			city("off Tony");
		}
		meet("cut");
		check("both see it go out", until(60, () -> domed(false)));
		pause(80);
		String[] after = city("tell");
		check("guards are after Tony: " + after[1] + ", and not after Steve: " + after[3], Integer.parseInt(after[1]) > 0 && after[3].equals("0"));
		shot("b_guards");
		meet("chased");
		if (host) {
			city("on");
			server("kill Tony");
			check("Tony dies", until(60, () -> ctx.computeOnClient(mc -> mc.player.isDeadOrDying())));
			ctx.runOnClient(mc -> mc.player.respawn());
			pause(40);
			check("forgiven after that", city("tell")[1].equals("0"));
			signal("respawned", "");
		} else await("respawned");
		check("the dome is back for both", until(60, () -> domed(true)));
		// Steve in the circle, Tony beside it.
		if (host) {
			server("effect clear @a");
			server("item replace entity @a weapon.mainhand with minecraft:iron_sword");
			place(STEVE, "minecraft:overworld", "28.5 -30 -21.5 -145 5");
			place(TONY, "minecraft:overworld", "27.5 -30 -17.5 -160 5");
			pause(20);
			city("talk mbaku Steve");
			city("talk mbaku Steve");
			check("Steve fights", city("tell")[4].equals("true"));
			city("talk mbaku Tony");
			city("talk mbaku Tony");
			check("the circle is taken for Tony", city("tell")[2].equals("false"));
			signal("fight", "");
		} else await("fight");
		pause(90);
		shot("c_challenge");
		meet("fought");
		// Whoever leaves gives up; the other goes on.
		if (host) {
			signal("tony_watches", "");
			check("Steve is gone", until(400, () -> players(here()) == 1));
			pause(100); // the master of the circle goes back to his place
			place(TONY, "minecraft:overworld", "28.5 -30 -21.5 -145 5");
			pause(20);
			city("talk mbaku Tony");
			city("talk mbaku Tony");
			check("whoever leaves gives up: the circle is free again", city("tell")[2].equals("true"));
			place(TONY, "minecraft:overworld", "20.5 -30 -10.5 -135 0");
			pause(10);
			check("and Tony gives up by walking out", city("tell")[2].equals("false"));
		} else {
			await("tony_watches");
			ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.network.chat.Component.literal("bye")));
			pause(20);
		}
	}

	private void loki() {
		int x = 200, high = -40, t = 400, top = high + com.mcumod.phases.story.world.Post.TERRACE;
		String freed = "use:mcu:freed_agent", fall = "defeat:mcu:loki";
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "difficulty normal", "kill @e[type=minecraft:slime]",
					"item replace entity @a weapon.mainhand with minecraft:netherite_sword", "effect give @a minecraft:resistance infinite 4 true"}) server(rule);
			for (String mission : new String[]{"contact", "signal", "scepter", "laboratory", "fortress"}) server("execute as Tony run mcu story skip mcu:hydra/" + mission);
			place(STEVE, "minecraft:overworld", "60.5 -60 0.5 180 0");
			server("gamemode spectator Tony");
			place(TONY, "minecraft:overworld", x + ".5 -20 40.5 180 30");
			pause(100);
			server("fill " + (x - 20) + " -41 -20 " + (x + 20) + " -41 30 minecraft:grass_block");
			server("place feature mcu:pegasus " + x + " " + high + " 0");
			pause(40);
			place(TONY, "minecraft:overworld", x + ".5 " + high + " 22.5 180 0");
			server("gamemode survival Tony");
			pause(60);
			String[] manned = base("pegasus_tony", x, high);
			check("five agents for Tony, full chests: " + String.join(" ", manned), manned[0].equals("5") && manned[1].equals("full"));
			for (int i = 0; i < 5; i++) {
				server("damage @e[type=mcu:enthralled_agent,limit=1,sort=random,nbt={dazed:0}] 90 minecraft:player_attack by Tony");
				pause(8);
			}
			check("Tony brought them round: " + deed(freed), until(40, () -> deed(freed) == 5));
			pause(70);
			server("kill @e[type=!minecraft:player]");
			for (int side = -10; side <= 10; side += 20) server("data remove block " + (x + side) + " " + (high - 13) + " -12 LootTable");
			pause(60);
			String[] left = base("pegasus_left", x, high);
			check("nobody comes back for Tony: " + String.join(" ", left), left[0].equals("0") && left[1].equals("empty"));
			signal("tony_emptied", "");
		} else {
			await("tony_emptied");
			check("nothing of it is Steve's: " + deed(freed), deed(freed) == 0);
			place(STEVE, "minecraft:overworld", x + ".5 " + high + " 21.5 180 0");
			server("gamemode survival Steve");
			pause(80);
			String[] manned = base("pegasus_steve", x, high);
			check("manned and stocked again for Steve: " + String.join(" ", manned), manned[0].equals("5") && manned[1].equals("full"));
			shot("a_pegasus_steve");
		}
		meet("pegasus_shared");
		if (host) {
			server("damage @e[type=mcu:enthralled_agent,limit=1,sort=nearest,nbt={dazed:0}] 90 minecraft:player_attack by Tony");
		}
		check("one freed by Tony counts for both: " + deed(freed), until(60, () -> deed(freed) == (host ? 6 : 1)));
		meet("freed");

		// The tower: Loki for one, then for both.
		if (host) {
			server("execute as Tony run mcu story skip mcu:loki/pegasus");
			server("gamemode spectator @a");
			server("kill @e[type=!minecraft:player]");
			place(TONY, "minecraft:overworld", t + ".5 " + (top + 10) + " 30.5 180 30");
			place(STEVE, "minecraft:overworld", t + ".5 " + (top + 10) + " 33.5 180 30");
			pause(120);
			server("fill " + (t - 20) + " -41 -20 " + (t + 20) + " -41 30 minecraft:grass_block");
			server("place feature mcu:glass_tower " + t + " " + high + " 0");
			pause(60);
			place(TONY, "minecraft:overworld", (t + 2) + ".5 " + top + " 5.5 180 0");
			server("gamemode survival Tony");
			check("he comes for Tony", until(100, () -> beyond(here(), com.mcumod.phases.story.entity.StoryEntities.LOKI) == 1));
			pause(20);
			String[] one = base("loki_one", t, high);
			check("240 points against one: " + one[3], one[3].equals("240"));
			// Tony wins alone, closes the portal and leaves nothing behind.
			pause(70); // nothing touches him while he rises
			server("data merge entity @e[type=mcu:loki,limit=1] {Health:3f}");
			pause(5);
			server("damage @e[type=mcu:loki,limit=1] 10 minecraft:player_attack by Tony");
			check("Tony beats him alone", until(100, () -> deed(fall) == 1));
			throughTheWaves();
			scepter(t, top);
			check("and closes the portal", until(100, () -> deed("use:mcu:portal_device") == 1));
			server("item replace entity Tony weapon.mainhand with minecraft:netherite_sword");
			check("the hole shuts", invaded(400, s -> s[0].equals("none")));
			server("kill @e[type=!minecraft:player]");
			for (int side = 0; side <= 6; side += 6) server("data remove block " + (t + side) + " " + (high + 42) + " -8 LootTable");
			place(TONY, "minecraft:overworld", (t + 2) + ".5 " + top + " 5.5 180 0");
			pause(60);
			String[] left = base("tower_left", t, high);
			check("he does not come back for Tony, the tower is empty: " + String.join(" ", left), left[0].equals("0") && left[1].equals("empty") && left[3].equals("0"));
			signal("tony_fights", "");
		} else await("tony_fights");
		meet("joined");
		if (!host) {
			check("Tony's victory is not Steve's: " + deed(fall), deed(fall) == 0);
			place(STEVE, "minecraft:overworld", (t + 3) + ".5 " + high + " 24.5 180 0");
			server("effect give Steve minecraft:resistance infinite 4 true"); // he was not there yet when Tony got his
			server("gamemode survival Steve");
			pause(60);
			String[] manned = base("tower_steve", t, high);
			check("the tower is manned and stocked for Steve: " + String.join(" ", manned), manned[0].equals("6") && manned[1].equals("full"));
			place(STEVE, "minecraft:overworld", (t - 1) + ".5 " + top + " 9.5 180 0");
			check("Loki rises for Steve, though a friend beat him", until(100, () -> beyond(here(), com.mcumod.phases.story.entity.StoryEntities.LOKI) == 1));
			server("gamemode survival Steve");
			pause(40);
			String[] two = base("loki_two", t, high);
			check("384 against two: " + two[3], two[3].equals("384"));
		}
		meet("both");
		check("his bar is on this screen: " + bossBar(), until(60, () -> bossBar().startsWith("Loki ")));
		check("among three doubles, on both screens", until(900, () -> beyond(here(), com.mcumod.phases.story.entity.StoryEntities.LOKI_DOUBLE) == 3));
		shot("b_who_is_who");
		check("only the doubles are left-handed here", ctx.computeOnClient(mc -> java.util.stream.StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false)
				.filter(e -> e.getType() == com.mcumod.phases.story.entity.StoryEntities.LOKI || e.getType() == com.mcumod.phases.story.entity.StoryEntities.LOKI_DOUBLE)
				.allMatch(e -> ((net.minecraft.world.entity.Mob) e).isLeftHanded() == (e.getType() == com.mcumod.phases.story.entity.StoryEntities.LOKI_DOUBLE))));
		meet("seen");
		if (host) server("damage @e[type=mcu:loki,limit=1] 8 minecraft:player_attack by Steve");
		check("the true one struck, they are gone for both", until(60, () -> beyond(here(), com.mcumod.phases.story.entity.StoryEntities.LOKI_DOUBLE) == 0));
		meet("found");
		if (host) {
			server("data merge entity @e[type=mcu:loki,limit=1] {Health:196f}"); // half is 192
			pause(5);
			server("damage @e[type=mcu:loki,limit=1] 20 minecraft:player_attack by Tony");
		}
		check("the second phase is announced to both", until(160, () -> ctx.computeOnClient(mc -> com.mcumod.client.hud.AlertBanner.shown() != null
				&& com.mcumod.client.hud.AlertBanner.shown().title().getString().equals(net.minecraft.network.chat.Component.translatable("alert.mcu.loki_2").getString()))));
		meet("second");
		pause(70);
		if (host) {
			server("data merge entity @e[type=mcu:loki,limit=1] {Health:3f}");
			pause(5);
			server("damage @e[type=mcu:loki,limit=1] 10 minecraft:player_attack by Tony");
		}
		check("he falls for both", until(100, () -> deed(fall) == (host ? 2 : 1)));
		check("only Tony was asked to", ctx.computeOnClient(mc -> com.mcumod.phases.story.Stories.progress(mc.player).isDone("mcu:loki/tower")) == host);
		check("and has the helmet", until(40, () -> ctx.computeOnClient(mc -> mc.player.getInventory().countItem(com.mcumod.phases.story.item.Illusion.helmet())) == (host ? 1 : 0)));
		meet("fallen");
		pause(80);
		shot("c_the_machine");
		// The scepter closes the portal for everybody around.
		if (host) throughTheWaves();
		meet("through");
		if (host) {
			scepter(t, top);
		}
		check("closed for both: " + deed("use:mcu:portal_device"), until(100, () -> deed("use:mcu:portal_device") == (host ? 2 : 1)));
		meet("end");
		if (!host) leave();
	}

	private String[] rise(String what) {
		String name = (host ? "rise_t" : "rise_s") + asked++; // each their own, or one reads what the other was told
		server("rise " + name + " " + what);
		await(name);
		return read(name).trim().split(" ");
	}

	/** Until the town is at that stage, its drones struck down as they come. */
	private boolean rises(String stage) {
		for (int i = 0; i < 90; i++) {
			String[] now = rise("tell");
			if (now[0].equals(stage)) return true;
			pause(30); // more often, and the server throws one out
			if (now[0].equals("WAVES")) rise("slay");
			pause(30);
		}
		return false;
	}

	/** In front of the core, touched as many times as it has answers: the first touch only asks whether they mean it. */
	private void touchTheCore(String who, int x, int high, String... answers) {
		place(who, "minecraft:overworld", x + ".5 " + high + " -4.9 180 0");
		pause(20);
		// They come from far: before the land is there, their hand would only meet the air.
		check("the core is within reach of " + who, until(400, () -> ctx.computeOnClient(mc -> mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
				&& mc.level.getBlockState(hit.getBlockPos()).is(com.mcumod.phases.ultron.block.UltronBlocks.CORE))) && arrived());
		for (String answer : answers) {
			ctx.getInput().pressKey(options -> options.keyUse);
			boolean heard = until(100, () -> told().equals(net.minecraft.network.chat.Component.translatable("message.mcu.core_" + answer).getString()));
			check(who + " hears of it, " + answer + ": " + told(), heard);
		}
	}

	private boolean seesUltron(java.util.function.Predicate<com.mcumod.phases.ultron.entity.Ultron> how) {
		return ctx.computeOnClient(mc -> java.util.stream.StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false)
				.anyMatch(e -> e instanceof com.mcumod.phases.ultron.entity.Ultron one && one.isAlive() && how.test(one)));
	}

	/** What the server knows of the end of Asgard, after doing that: stage, wave, how many of the dead, copies of the hammer and of the shield. */
	private String[] ragnarok(String what) {
		String name = (host ? "ragnarok_t" : "ragnarok_s") + asked++;
		server("ragnarok " + name + " " + what);
		await(name);
		return read(name).trim().split(" ");
	}

	private boolean sees(java.util.function.Predicate<net.minecraft.world.entity.Entity> which) {
		return ctx.computeOnClient(mc -> java.util.stream.StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false).anyMatch(which));
	}

	private boolean seesHela(java.util.function.Predicate<com.mcumod.phases.hela.entity.Hela> how) {
		return sees(e -> e instanceof com.mcumod.phases.hela.entity.Hela one && one.isAlive() && how.test(one));
	}

	private int carries(net.minecraft.world.item.Item item) {
		return ctx.computeOnClient(mc -> mc.player.getInventory().countItem(item));
	}

	/** Both hold the bridge, Hela catches what Steve throws, and what she leaves is for both. */
	private void hela() {
		String held = "use:mcu:ragnarok", heard = "use:mcu:heimdall";
		meet("both_there");
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "difficulty normal", "gamemode survival @a", "effect give @a minecraft:resistance infinite 4 true",
					"clear @a", "give Steve mcu:vibranium_shield", "give Tony minecraft:netherite_sword"}) server(rule);
			place(TONY, "mcu:asgard", "-1.5 71 206.5 0 0");
			place(STEVE, "mcu:asgard", "1.5 71 206.5 0 0");
		}
		check("both in Asgard", until(400, () -> in(Asgard.KEY)));
		pause(80);
		meet("in_asgard");
		if (host) ragnarok("talk");
		check("Heimdall speaks to both", until(100, () -> deed(heard) == 1));
		meet("heard");
		if (host) {
			ragnarok("horn");
			check("Tony has the horn sounded", !ragnarok("horn")[0].equals("none"));
			place(TONY, "mcu:asgard", "-1.5 71 168.5 180 0");
			place(STEVE, "mcu:asgard", "1.5 71 172.5 180 0");
		}
		check("green embers over both", until(200, () -> ctx.computeOnClient(mc -> mc.level.getAttached(com.mcumod.phases.hela.HelaModule.EMBERS) != null)));
		if (host) check("the dead come", ragnaroks("WAVES", 1));
		check("they rise in front of both", until(300, () -> sees(e -> e instanceof com.mcumod.phases.hela.entity.DeadOne)));
		pause(40);
		shot("a_the_dead");
		check("both bars are there: " + bossBar(), until(60, () -> bossBar().equals("2 bars")));
		meet("waves");
		if (host) check("up to Fenris", ragnaroks("WAVES", 3));
		meet("last_wave");
		check("he is there for both", until(400, () -> sees(e -> e instanceof com.mcumod.phases.hela.entity.Fenris)));
		check("tougher against two", until(60, () -> sees(e -> e instanceof com.mcumod.phases.hela.entity.Fenris wolf
				&& Math.abs(wolf.getMaxHealth() - com.mcumod.phases.hela.entity.HelaRules.health(com.mcumod.phases.hela.entity.HelaRules.FENRIS, 2)) < 1)));
		pause(30);
		shot("b_fenris");
		meet("wolf");
		if (host) check("the bridge holds", ragnaroks("THRONE", 0));
		meet("bridge_held");
		check("that counts for both", until(100, () -> deed(held) == 1));
		check("and the wolf too", until(60, () -> deed("defeat:#mcu:fenris") == 1));
		meet("held");
		if (host) {
			place(TONY, "mcu:asgard", "-3.5 71 -66.5 180 0");
			place(STEVE, "mcu:asgard", "3.5 71 -64.5 180 0");
		}
		check("Hela comes for both", until(500, () -> seesHela(h -> true)));
		check("tougher as well", until(60, () -> seesHela(h -> Math.abs(h.getMaxHealth() - com.mcumod.phases.hela.entity.HelaRules.health(com.mcumod.phases.hela.entity.HelaRules.HEALTH, 2)) < 1)));
		until(300, () -> seesHela(h -> h.action() != com.mcumod.phases.story.entity.Trooper.AWAKEN));
		meet("she_is_there");
		boolean caught = false;
		for (int i = 0; i < 8 && !caught; i++) {
			if (!host) ragnarok("throw");
			caught = until(30, () -> seesHela(h -> !h.caught().isEmpty()));
		}
		check("she catches the shield, on this screen too", caught);
		shot("c_caught");
		if (!host) {
			check("there is one of it, and it is still Steve's", ragnarok("tell")[4].equals("1"));
			check("it comes back to him", until(200, () -> carries(com.mcumod.phases.phase1.item.Phase1Items.VIBRANIUM_SHIELD) == 1));
			check("one of it", ragnarok("tell")[4].equals("1"));
		} else check("not to Tony", carries(com.mcumod.phases.phase1.item.Phase1Items.VIBRANIUM_SHIELD) == 0);
		meet("given_back");
		if (host) ragnarok("half");
		check("her antlers come out for both", until(200, () -> seesHela(com.mcumod.phases.hela.entity.Hela::isCrowned)));
		until(300, () -> seesHela(h -> h.action() != com.mcumod.phases.story.entity.Trooper.AWAKEN));
		shot("d_antlers");
		meet("antlers");
		if (host) {
			// Steve is dead when she falls.
			server("effect clear Steve");
			server("execute as Steve in mcu:asgard run damage @s 10000 minecraft:generic_kill");
		} else until(100, () -> ctx.computeOnClient(mc -> mc.player.isDeadOrDying()));
		pause(20);
		meet("one_is_dead");
		if (host) ragnarok("end");
		meet("she_fell");
		if (!host) {
			ctx.runOnClient(mc -> mc.player.respawn());
			until(200, () -> ctx.computeOnClient(mc -> mc.player.isAlive()));
			ctx.setScreen(() -> null);
		}
		check("her sword and her antlers are for both, even for whoever lay dead", until(200, () -> carries(com.mcumod.phases.hela.HelaItems.NECROSWORD) == 1 && carries(com.mcumod.phases.hela.HelaItems.headdress()) == 1));
		if (host) check("the sky clears", until(500, () -> ctx.computeOnClient(mc -> mc.level.getAttached(com.mcumod.phases.hela.HelaModule.EMBERS) == null)));
		meet("end");
		if (!host) leave();
	}

	private String[] siege(String what) {
		String name = (host ? "siege_t" : "siege_s") + asked++;
		server("siege " + name + " " + what);
		await(name);
		return read(name).trim().split(" ");
	}

	private String[] square(String what) {
		String name = (host ? "square_t" : "square_s") + asked++;
		server("square " + name + " " + what);
		await(name);
		return read(name).trim().split(" ");
	}

	/** Until it is there, the Outriders struck down as they come. */
	private boolean sieges(String stage, int wave) {
		for (int i = 0; i < 90; i++) {
			String[] now = siege("slay");
			if (now[0].equals(stage) && Integer.parseInt(now[1]) >= wave) return true;
			pause(30);
		}
		return false;
	}

	private boolean seesChief(Class<? extends com.mcumod.phases.outriders.entity.Lieutenant> who, double alone) {
		return sees(e -> who.isInstance(e) && e.isAlive() && Math.abs(who.cast(e).getMaxHealth() - com.mcumod.phases.outriders.entity.OutriderNumbers.health(alone, 2)) < 1);
	}

	private boolean dusk() {
		return ctx.computeOnClient(mc -> mc.level.getAttached(com.mcumod.phases.outriders.OutriderModule.DUSK) != null);
	}

	private boolean seesThanos(java.util.function.Predicate<com.mcumod.phases.thanos.entity.Thanos> how) {
		return sees(e -> e instanceof com.mcumod.phases.thanos.entity.Thanos he && he.isAlive() && how.test(he));
	}

	/** Blows from that one, as long as it takes. */
	private void beat(String who, int amount, int most, java.util.function.Predicate<String[]> until) {
		for (int i = 0; i < most && !until.test(square("tell")); i++) {
			square("blow " + who + " " + amount);
			pause(20); // the server sends away whoever talks faster
		}
	}

	/** Waits in the arena, around 0 0: he throws people out of it, and leaves for good once nobody is there. Anybody would walk back. */
	private boolean held(int ticks, BooleanSupplier condition) {
		int[] since = {0};
		return until(ticks, () -> {
			if (++since[0] > 40 && me().horizontalDistance() > 20) {
				since[0] = 0;
				place(host ? TONY : STEVE, "mcu:titan", (host ? "-3.5" : "3.5") + " 64 8.5 180 0");
			}
			return condition.getAsBoolean();
		});
	}

	/** Thanos against two: seen by both the same way, tougher, and both have their share though one lies dead at the end. */
	private void thanos() {
		String beaten = "use:mcu:thanos", landed = "use:mcu:titan";
		meet("joined");
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "difficulty normal", "clear @a", "gamemode survival @a", "effect give @a minecraft:resistance infinite 4 true", "execute in mcu:titan run forceload add -40 -40 40 40"}) server(rule);
			place(TONY, "mcu:titan", "-3.5 64 8.5 180 0");
			place(STEVE, "mcu:titan", "3.5 64 8.5 180 0");
			pause(100);
			signal("landed", "");
		} else await("landed");
		check("both have landed, for the story", until(200, () -> deed(landed) == 1));
		meet("there");
		if (host) {
			square("touch Tony");
			check("he comes for somebody without a stone", until(60, () -> !square("tell")[0].equals("none")));
			square("stone Tony");
		}
		check("both see him come", until(200, () -> seesThanos(he -> he.action() == com.mcumod.phases.thanos.entity.Thanos.ARRIVE)));
		pause(12);
		shot("a_comes");
		check("then both see him fight", until(300, () -> seesThanos(he -> he.action() != com.mcumod.phases.thanos.entity.Thanos.ARRIVE)));
		check("tougher against two, for both", until(100, () -> seesThanos(he -> Math.abs(he.getMaxHealth() - com.mcumod.phases.thanos.entity.ThanosRules.health(2)) < 1)));
		check("one bar each: " + bossBar(), until(60, () -> bossBar().startsWith("Thanos")));
		check("his blade flies on both screens", held(1500, () -> sees(e -> e instanceof com.mcumod.phases.thanos.entity.HurledBlade) && seesThanos(he -> !he.isArmed())));
		meet("first");
		if (!host) beat("Steve", 40, 60, now -> now[1].equals("2"));
		check("the gauntlet, for both", held(600, () -> seesThanos(he -> he.phase() == 2)));
		pause(70);
		shot("b_gauntlet");
		check("doubles on both screens", held(3000, () -> sees(e -> e instanceof com.mcumod.phases.thanos.entity.SoulDouble)));
		meet("second");
		if (host) beat("Tony", 40, 60, now -> now[1].equals("3"));
		check("the last part, for both", held(600, () -> seesThanos(he -> he.phase() == 3)));
		meet("third");
		check("he raises his fingers, on both screens", held(1500, () -> seesThanos(he -> he.action() == com.mcumod.phases.thanos.entity.ThanosRules.SNAP)));
		if (host) shot("c_fingers");
		else {
			// Wherever the fight threw him, back in the arena: a blow from further away is worth nothing.
			place(STEVE, "mcu:titan", "3.5 64 8.5 180 0");
			until(60, () -> me().distanceTo(new Vec3(3.5, 64, 8.5)) < 2);
			for (int i = 0; i < 3; i++) McuMod.LOGGER.info("[check] note: a blow, {}", String.join(" ", square("blow Steve 1")));
		}
		check("Steve stops him, both see it", until(60, () -> seesThanos(he -> he.action() == com.mcumod.phases.story.entity.Trooper.DAZED)));
		meet("stopped");
		if (host) {
			server("effect clear Steve");
			server("execute as Steve run damage @s 10000 minecraft:generic_kill");
		} else until(100, () -> ctx.computeOnClient(mc -> mc.player.isDeadOrDying()));
		pause(20);
		meet("one_is_dead");
		if (host) beat("Tony", 200, 200, now -> now[0].equals("none"));
		if (!host) {
			await("fallen");
			ctx.runOnClient(mc -> mc.player.respawn());
			until(200, () -> ctx.computeOnClient(mc -> mc.player.isAlive()));
			ctx.setScreen(() -> null);
		} else {
			check("he falls", square("tell")[0].equals("none"));
			signal("fallen", "");
		}
		check("his blade for both, even for whoever lay dead", until(300, () -> carries(com.mcumod.phases.thanos.ThanosItems.BLADE) == 1));
		check("his armour for both", until(100, () -> java.util.Arrays.stream(com.mcumod.core.suit.SuitPiece.values()).allMatch(piece -> carries(com.mcumod.phases.phase1.item.Phase1Items.piece(com.mcumod.phases.phase3.item.Phase3Suits.THANOS, piece)) == 1)));
		check("counted for both", until(100, () -> deed(beaten) == 1));
		if (host) check("Tony still has his stone", carries(com.mcumod.phases.phase2.item.Phase2Items.SPACE_STONE) == 1);
		else check("Steve has none", carries(com.mcumod.phases.phase2.item.Phase2Items.SPACE_STONE) == 0);
		meet("end");
		if (!host) leave();
	}

	// ------------------------------------------------------------------------------------------------ Malekith

	/** 0 whether it goes on, 1 his action, 2 and 3 his health, 4 whether the Aether is in him, 5 whether it is on the altar, 6 whose it is, 7 his soldiers; then of whoever asks: 8 it is written down, 9 orbs; 10 vessels and stones of both. */
	private String[] aether(String what) {
		String name = (host ? "aether_t" : "aether_s") + asked++;
		server("aether " + name + " " + what + " " + (host ? TONY : STEVE));
		await(name);
		return read(name).trim().split(" ");
	}

	private <T> T his(java.util.function.Function<Malekith, T> what, T none) {
		return ctx.computeOnClient(mc -> {
			for (Entity one : mc.level.entitiesForRendering()) if (one instanceof Malekith he && he.isAlive()) return what.apply(he);
			return none;
		});
	}

	private boolean altar(boolean full) {
		return ctx.computeOnClient(mc -> mc.level.getBlockState(Aether.ALTAR).is(Svartalfheim.ALTAR) && mc.level.getBlockState(Aether.ALTAR).getValue(AetherAltarBlock.FULL) == full);
	}

	/** Their place on the field: far enough from the other one for the dark sphere to be for one of them only. */
	private Vec3 post() {
		return new Vec3(host ? -7.5 : 7.5, SvartalfPlan.GROUND, SvartalfPlan.FIELD_Z + 8.5);
	}

	private void go(Vec3 to, float yaw) {
		place(host ? TONY : STEVE, "mcu:svartalfheim", to.x + " " + to.y + " " + to.z + " " + yaw + " 0");
	}

	private boolean stands() {
		go(post(), 180);
		return until(100, () -> in(Svartalfheim.KEY) && me().distanceTo(post()) < 1.5);
	}

	private boolean exists(String name) {
		return Files.exists(file(name));
	}

	/** Both wait on the field until he begins that: Tony's game says when, for both. What had begun already does not count. */
	private boolean begins(String name, BooleanSupplier now) {
		meet(name);
		int[] ticks = {0};
		boolean[] was = {true};
		boolean came = until(1500, () -> {
			if (ticks[0]++ % 40 == 0 && me().distanceTo(post()) > 1 && his(Trooper::action, 0) == Trooper.NONE) go(post(), 180);
			if (!host) return exists(name + "_now");
			boolean is = now.getAsBoolean(), fresh = is && !was[0];
			was[0] = is;
			return fresh;
		});
		if (host && came) signal(name + "_now", "");
		return came;
	}

	/** Both have a word on it: nothing when all went well in both games. */
	private String both(String name, String fault) {
		signal((host ? "tony_" : "steve_") + name, fault);
		String other = (host ? "steve_" : "tony_") + name;
		await(other);
		return (fault + " " + read(other)).trim();
	}

	/** The one that pulls, where it is. */
	private Vec3 sphere() {
		return ctx.computeOnClient(mc -> {
			for (Entity one : mc.level.entitiesForRendering()) if (one instanceof DarkSphere it && it.pulls()) return it.position();
			return null;
		});
	}

	/** Ticks since it opened. */
	private float opened() {
		return ctx.computeOnClient(mc -> {
			for (Entity one : mc.level.entitiesForRendering()) if (one instanceof DarkSphere it && it.pulls()) return it.open(it.tickCount);
			return -99f;
		});
	}

	private Vec3 others() {
		return ctx.computeOnClient(mc -> other(mc) == null ? null : other(mc).position());
	}

	private static double flat(Vec3 a, Vec3 b) {
		return a == null || b == null ? 99 : a.subtract(b).horizontalDistance();
	}

	private void resist(boolean on) {
		if (host) server(on ? "effect give @a minecraft:resistance infinite 4 true" : "heal"); // that takes every effect away too
	}

	private static final String IN_THE_WAY = "he stood in the way; ";

	/** One dark sphere, for one of them: they are put near its edge and do not move, or walk out of it from its middle as soon as it is open. The other one stays where he is. */
	private String drawnIn(String name, boolean walks) {
		if (!begins(name, () -> sphere() != null)) return both(name + "_said", "it never came");
		resist(false);
		until(20, () -> sphere() != null);
		Vec3 at = sphere();
		if (at == null) return both(name + "_said", "not seen here");
		boolean mine = flat(me(), at) < flat(others(), at);
		double away = host ? -1 : 1;
		if (mine && walks) {
			go(new Vec3(at.x, SvartalfPlan.GROUND, at.z), host ? 90 : -90);
		} else if (mine) go(new Vec3(at.x + away * 3.5, SvartalfPlan.GROUND, at.z), 180);
		until(40, () -> opened() >= 0);
		Vec3 stood = me();
		double from = flat(mine ? stood : others(), at), nearest = from, last = from, moved = 0;
		float whole = health(), least = whole, before = whole;
		if (mine && walks) ctx.getInput().holdKey(options -> options.keyUp);
		boolean blocked = false;
		for (int i = 0; i < 90 && sphere() != null; i++) {
			tick();
			boolean aside = !mine; // the other one is within reach of his own blows long before he stands in anybody's way
			blocked |= his(he -> he.position().distanceTo(Minecraft.getInstance().player.position()) < (aside ? 5 : 1.6), false);
			double now = flat(mine ? me() : others(), at);
			if (opened() < 49) {
				last = now;
				before = Math.min(before, health());
			}
			nearest = Math.min(nearest, now);
			moved = Math.max(moved, flat(me(), stood));
			least = Math.min(least, health());
		}
		if (mine && walks) ctx.getInput().releaseKey(options -> options.keyUp);
		pause(3);
		least = Math.min(least, health());
		resist(true);
		McuMod.LOGGER.info("[check] note: {}, {} for {}: from {} to {} blocks at the nearest, {} at its end; health {} then {}, {} before it closed; moved {}", name, walks ? "walked out of" : "stood in", mine ? "me" : "the other",
				from, nearest, last, whole, least, before, moved);
		String fault = "";
		if (whole < 20) fault += "wounded before; ";
		if (walks && last < MalekithRules.COLLAPSES + 0.6) fault += "still at " + last + "; ";
		if (!walks && (from < 2.5 || nearest > 1.6)) fault += "from " + from + " to " + nearest + "; ";
		if (mine && !walks && least >= whole) fault += "not hurt; ";
		if (mine && walks && least < before) fault += "caught when it closed; ";
		if (blocked) fault += fault.isEmpty() ? "" : IN_THE_WAY;
		if (!mine && (least < whole || moved > 0.2)) fault += "hurt or pulled from outside, " + (whole - least) + " and " + moved + "; ";
		return both(name + "_said", fault);
	}

	/** Two red waves: whoever jumps does so by what his own game shows him, the other stands. Eight steps from him, each on their side. */
	private String wave(String name, boolean jumps) {
		if (!begins(name, () -> his(Trooper::action, 0) == MalekithRules.WAVES)) return both(name + "_said", "they never came");
		resist(false);
		Vec3 he = his(Entity::position, null);
		if (he == null) return both(name + "_said", "not seen here");
		Vec3 way = new Vec3(0.5, he.y, SvartalfPlan.FIELD_Z + 0.5).subtract(he).multiply(1, 0, 1);
		way = (way.length() < 0.5 ? new Vec3(0, 0, 1) : way.normalize()).yRot((float) Math.toRadians(host ? 35 : -35)).scale(8);
		go(new Vec3(he.x + way.x, SvartalfPlan.GROUND, he.z + way.z), 180);
		// What is seen is late for Steve, and what he does is late for the server: three to six ticks between the two. Ten ticks before it is on him, he is high enough for all of that.
		double lead = host ? 3.6 : 10 * MalekithRules.WAVE_SPEED;
		until(24, () -> ctx.computeOnClient(mc -> waveLeft(mc) < 99));
		float whole = health(), least = whole;
		for (int i = 0; i < 90 && his(Trooper::action, 0) == MalekithRules.WAVES; i++) {
			if (jumps) ctx.runOnClient(mc -> mc.options.keyJump.setDown(waveLeft(mc) < lead));
			tick();
			least = Math.min(least, health());
		}
		ctx.runOnClient(mc -> mc.options.keyJump.setDown(false));
		pause(3);
		least = Math.min(least, health());
		resist(true);
		McuMod.LOGGER.info("[check] note: {}, {}: health {} then {}", name, jumps ? "jumped" : "stood", whole, least);
		return both(name + "_said", whole < 20 ? "wounded before; " : jumps ? least < whole ? "touched in a jump; " : "" : least < whole ? "" : "not hurt; ");
	}

	/** Blocks before the nearest wave that is still to come. */
	private static double waveLeft(Minecraft mc) {
		double least = 99;
		for (Entity one : mc.level.entitiesForRendering()) if (one instanceof RedWave wave && wave.far(mc.level.getGameTime()) > 0) {
			double left = mc.player.position().subtract(wave.position()).horizontalDistance() - wave.far(mc.level.getGameTime());
			if (left > 0) least = Math.min(least, left);
		}
		return least;
	}

	/** Something else he does than walk, that many times. */
	private boolean goesOn(int times) {
		int[] seen = {0, his(Trooper::action, 0)};
		return until(800, () -> {
			int now = his(Trooper::action, 0);
			if (now != seen[1] && now >= MalekithRules.CUTS) seen[0]++;
			seen[1] = now;
			return seen[0] >= times;
		});
	}

	/** Where they are when all is quiet, for the server and in the other game: both have to agree. */
	private boolean seenWhereHeIs() {
		String name = host ? STEVE : TONY;
		for (int i = 0; i < 6; i++) {
			String report = (host ? "tony" : "steve") + "_other_" + reports++;
			server("where " + report);
			await(report);
			Vec3 shown = others();
			for (String line : read(report).split("\n")) {
				String[] w = line.trim().split(" ");
				if (shown != null && w[0].equals(name) && shown.distanceTo(new Vec3(Double.parseDouble(w[2]), Double.parseDouble(w[3]), Double.parseDouble(w[4]))) < 0.1) return true;
			}
			pause(20);
		}
		return false;
	}

	/** On the altar with an open hand, side by side. */
	private void touches(String name) {
		Vec3 feet = new Vec3(host ? 0 : 1, Aether.ALTAR.getY(), -1.6);
		server("execute in mcu:svartalfheim run tp " + (host ? TONY : STEVE) + " " + feet.x + " " + feet.y + " " + feet.z + " " + PlaceRulesScenes.turned(feet, Vec3.atCenterOf(Aether.ALTAR)));
		until(100, () -> me().distanceTo(feet) < 0.5);
		pause(20);
		meet(name);
		ctx.getInput().holdKey(options -> options.keyUse);
		pause(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
	}

	/** What his ship and those it brings do on this screen, a tick after the other. @return the longest step of the ship for one tick of the clock, of the others, how high they were first seen, and how many of them */
	private double[] comeDown() {
		java.util.Map<Integer, Vec3> was = new java.util.HashMap<>();
		Set<Integer> seen = new java.util.HashSet<>();
		double[] most = {0, 0, 0, 0};
		long[] clock = {0};
		until(700, () -> ctx.computeOnClient(mc -> {
			int down = 0;
			// The server puts the clock of this game right now and then, and its picture with it: a few ticks at once on a bad line.
			long now = mc.level.getGameTime(), gone = Math.max(1, Math.abs(now - clock[0]));
			clock[0] = now;
			for (Entity one : mc.level.entitiesForRendering()) {
				boolean ship = one instanceof DarkCruiser;
				if (!ship && !(one instanceof Malekith) && !(one instanceof DarkElf)) continue;
				boolean falls = !ship && ((net.minecraft.world.entity.Mob) one).isNoAi();
				if (!ship && seen.contains(one.getId()) && !falls) down++;
				if (!ship && !falls) continue;
				Vec3 at = one.position();
				if (one instanceof DarkCruiser it) {
					double[] way = it.way(mc.level.getGameTime());
					at = at.add(way[0], way[1], way[2]);
				} else if (seen.add(one.getId())) most[2] = Math.max(most[2], at.y - SvartalfPlan.GROUND);
				Vec3 before = was.put(one.getId(), at);
				if (ship && before != null && at.distanceTo(before) > 3.6) McuMod.LOGGER.info("[check] note: the ship is {} blocks further, {} ticks at once, {} blocks from here", at.distanceTo(before), gone, at.distanceTo(mc.player.position()));
				if (ship && before != null) most[0] = Math.max(most[0], at.distanceTo(before) / gone);
				else if (before != null) most[1] = Math.max(most[1], at.distanceTo(before));
			}
			most[3] = seen.size();
			return down == 1 + MalekithRules.escort(2);
		}));
		return most;
	}

	/** Malekith against two: he comes the same way for both, what he throws is for whoever is in it, and whatever happens to one of them the other goes on. */
	private void malekith() {
		meet("joined");
		if (host) for (String rule : new String[]{"gamerule spawn_mobs false", "gamerule natural_health_regeneration false", "difficulty normal", "clear @a", "gamemode survival @a", "effect give @a minecraft:resistance infinite 4 true"}) server(rule);
		pause(5);
		go(new Vec3(host ? -1.5 : 2.5, SvartalfPlan.GROUND, 100.5), 180);
		check("both are on his world, with the stone on its altar", until(600, () -> in(Svartalfheim.KEY) && altar(true)) && until(200, () -> others() != null));
		meet("there");
		if (host) {
			pause(40);
			server("execute in mcu:svartalfheim run mcu malekith start");
		}
		boolean ship = until(3200, () -> sees(e -> e instanceof DarkCruiser)); // it is fifteen seconds on its way
		stands();
		check("both see his ship", ship);
		double[] steps = comeDown();
		check("it slides on this screen (" + steps[0] + " blocks at most for a tick of the game's clock)", steps[0] > 1 && steps[0] < 3.6);
		check("he and five of his are seen from high up (" + steps[2] + ", " + steps[3] + ")", steps[2] > 14 && steps[3] == 1 + MalekithRules.escort(2));
		check("they come down without a jump (" + steps[1] + " blocks in a tick)", steps[1] > 0.1 && steps[1] < 1);
		shot("a_landed");
		check("tougher against two (" + his(Malekith::getMaxHealth, 0f) + ")", until(100, () -> his(he -> Math.abs(he.getMaxHealth() - MalekithRules.health(2)) < 1 && he.getHealth() == he.getMaxHealth(), false)));
		check("one bar: " + bossBar(), until(60, () -> bossBar().startsWith("Malekith")));
		meet("landed");
		if (host) server("kill @e[type=mcu:dark_elf]");

		String fault = "never";
		for (int i = 0; i < 3 && !fault.isEmpty(); i++) fault = drawnIn("stood" + i, false);
		check("the dark sphere pulls and hurts whoever is in it, on both screens, and not the other one " + fault, fault.isEmpty());
		check("the server has the other one where he is seen", seenWhereHeIs());
		fault = "never";
		for (int i = 0; i < 3 && (i == 0 || fault.contains(IN_THE_WAY)); i++) fault = drawnIn("walked" + i, true);
		check("whoever walks gets out of it, from its very middle " + fault, fault.isEmpty());
		check("and the server agrees about both", agreeSoon(host ? TONY : STEVE) && seenWhereHeIs());

		meet("half");
		stands();
		if (host) for (int i = 0; i < 40 && !aether("draw")[4].equals("true"); i++) pause(20);
		check("the Aether is in him, for both", until(400, () -> his(Malekith::hasAether, false)));
		check("the altar is dark, for both", until(100, () -> altar(false)));
		pause(10);
		shot("b_with_it");
		meet("drawn");
		if (host) server("give @a mcu:containment_orb");
		check("both have an orb", until(100, () -> carries(Phase2Items.CONTAINMENT_ORB) == 1));
		touches("hand_refusal");
		String guarded = net.minecraft.network.chat.Component.translatable("message.mcu.aether_guarded").getString();
		check("the altar gives nothing to this one", until(40, () -> told().equals(guarded)) && carries(Phase2Items.CONTAINMENT_ORB) == 1 && carries(Phase2Items.AETHER_VESSEL) == 0);
		meet("refused");
		if (host) server("clear @a");
		stands();

		for (boolean steve : new boolean[]{true, false}) {
			fault = "never";
			for (int i = 0; i < 3 && !fault.isEmpty(); i++) fault = wave((steve ? "steve" : "tony") + "_jumps" + i, steve != host);
			check((steve ? STEVE : TONY) + " jumps over the red waves unhurt, the other one stands and is hurt " + fault, fault.isEmpty());
		}

		// One of them leaves the game, and comes back to the same fight.
		meet("waves");
		if (!host) {
			leave();
			signal("steve_out", "");
			await("tony_alone");
			connect();
			stands();
			check("back, he finds him with the Aether, as tough", until(200, () -> his(he -> he.hasAether() && Math.abs(he.getMaxHealth() - MalekithRules.health(2)) < 1, false)));
			check("the altar dark, and one bar: " + bossBar(), until(100, () -> altar(false) && bossBar().startsWith("Malekith")));
		} else {
			await("steve_out");
			check("Steve has left the game", until(100, () -> others() == null));
			check("he goes on with Tony", goesOn(2) && his(Malekith::hasAether, false));
			signal("tony_alone", "");
			check("Steve is back in it", until(1200, () -> others() != null));
		}
		meet("back");
		// The other one is dead when he falls.
		if (host) {
			server("effect clear Tony");
			server("execute as Tony in mcu:svartalfheim run damage @s 10000 minecraft:generic_kill");
			check("Tony lies there", until(100, () -> ctx.computeOnClient(mc -> mc.player.isDeadOrDying())));
		} else check("he goes on with Steve", until(100, () -> ctx.computeOnClient(mc -> other(mc) == null || other(mc).isDeadOrDying())) && goesOn(2) && his(Malekith::hasAether, false));
		meet("one_is_dead");
		if (!host) {
			String[] now = aether("tell");
			for (int i = 0; i < 40 && !now[1].equals("-1"); i++) {
				if (i % 5 == 0) stands();
				now = aether("end");
				pause(20);
			}
			check("he falls, and the Aether is nobody's", now[1].equals("-1") && now[6].equals("false"));
			shot("c_fallen");
		}
		meet("fallen");
		if (host) {
			ctx.runOnClient(mc -> mc.player.respawn());
			until(200, () -> ctx.computeOnClient(mc -> mc.player.isAlive()));
			ctx.setScreen(() -> null);
		}
		check("it is written down, even for whoever lay dead", until(100, () -> carries(Phase2Items.CONTAINMENT_ORB) == 1) && aether("tell")[8].equals("true"));
		meet("rewarded");
		stands();
		check("the Aether is back on its altar, for both", until(300, () -> altar(true)));
		check("no bar left", until(60, () -> bossBar().equals("0 bars")));
		pause(60); // on purpose: they have both walked up to it again by now
		String[] over = aether("tell");
		check("he does not come back, and there is one orb for each: " + String.join(" ", over), over[0].equals("false") && over[1].equals("-1") && over[9].equals("1"));
		meet("over");
		touches("hand_reach");
		until(60, () -> altar(false));
		pause(10);
		int mine = carries(Phase2Items.AETHER_VESSEL);
		int theirs = Integer.parseInt(both("has", "" + mine).split(" ")[1]);
		check("both reach for it at once, and one of them has it (" + mine + " here, " + theirs + " there)", mine + theirs == 1);
		check("the altar is dark for both", altar(false));
		touches("hand_again");
		pause(20);
		String[] end = aether("tell");
		check("there is one in the world, and whoever has none still has his orb: " + String.join(" ", end), end[6].equals("true") && end[10].equals("1") && carries(Phase2Items.AETHER_VESSEL) == mine && carries(Phase2Items.CONTAINMENT_ORB) == 1 - mine);
		shot("d_altar");
		meet("end");
		if (!host) leave();
	}

	/** Both hold the city; one of them goes away for a while, one of them lies dead when it is won. */
	private void outriders() {
		String heard = "use:mcu:tchalla_calls", held = "use:mcu:dome_held";
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "difficulty normal", "kill @e[type=minecraft:slime]", "gamemode spectator @a", "clear @a"}) server(rule);
			place(TONY, "minecraft:overworld", "-3.5 -20 60.5 0 10");
			place(STEVE, "minecraft:overworld", "3.5 -20 60.5 0 10");
			pause(120);
			siege("build");
			pause(100);
			for (String rule : new String[]{"gamemode survival @a", "effect give @a minecraft:resistance infinite 4 true"}) server(rule);
			place(TONY, "minecraft:overworld", "-1.5 -26 -35.5 180 0");
			place(STEVE, "minecraft:overworld", "1.5 -26 -35.5 180 0");
			pause(40);
			signal("built", "");
		} else await("built");
		check("both have the dome", until(100, () -> domed(true)));
		meet("built_too");
		String[] before = siege("tell");
		meet("told");
		if (host) siege("talk Tony");
		check("the king is heard by both", until(100, () -> deed(heard) == 1));
		meet("heard");
		if (host) {
			siege("ask Tony");
			pause(10);
			check("Tony alone has not sounded it", siege("tell")[0].equals("none"));
		}
		meet("asked");
		if (!host) {
			siege("ask Steve");
			pause(10);
			check("nor has Steve, asked for the first time", siege("ask Steve")[0].equals("NOTICE"));
		}
		meet("alarm");
		check("it grows dark for both", until(100, this::dusk));
		if (host) {
			place(TONY, "minecraft:overworld", "-4.5 -30 58.5 0 -12");
			place(STEVE, "minecraft:overworld", "4.5 -30 58.5 0 -12");
		}
		check("both see the needles fall", until(300, () -> sees(e -> e instanceof com.mcumod.phases.outriders.entity.NeedleShip)));
		pause(40);
		shot("a_ships");
		check("both see the Outriders", until(600, () -> sees(e -> e instanceof com.mcumod.phases.outriders.entity.Outrider)));
		String[] wave = siege("tell");
		check("half as many again against two: " + String.join(" ", wave), wave[2].equals(String.valueOf(com.mcumod.phases.outriders.OutriderRules.wave(1, 2))));
		check("they throw themselves at the dome, on both screens", until(400, () -> sees(e -> e instanceof com.mcumod.phases.outriders.entity.Outrider one && one.action() == com.mcumod.phases.outriders.entity.Outrider.CLING)));
		shot("b_at_the_dome");
		check("both bars are there: " + bossBar(), until(60, () -> bossBar().equals("2 bars")));
		meet("waves");
		// Steve goes away; Tony holds on.
		if (host) {
			place(STEVE, "minecraft:overworld", "900.5 -30 0.5 0 0");
			pause(60);
			signal("steve_away", "");
		} else await("steve_away");
		if (!host) check("far away, no bar is left: " + bossBar(), until(100, () -> bossBar().equals("0 bars")));
		if (host) check("it goes on for Tony", sieges("WAVES", 2));
		meet("second_wave");
		if (host) place(STEVE, "minecraft:overworld", "4.5 -30 58.5 0 0");
		check("back, he sees them again", until(200, () -> bossBar().equals("2 bars")) && dusk());
		meet("back");
		if (host) check("up to the section that gives way", sieges("LAST", 1));
		meet("open");
		check("it is open on both screens", until(100, () -> ctx.computeOnClient(mc -> mc.level.getAttached(com.mcumod.core.energy.DomeGaps.GAP) != null)));
		if (host) {
			place(TONY, "minecraft:overworld", "-3.5 -30 80.5 180 -8");
			place(STEVE, "minecraft:overworld", "3.5 -30 80.5 180 -8");
		}
		pause(40);
		shot("c_open");
		if (host) {
			place(TONY, "minecraft:overworld", "-3.5 -30 57.5 0 0");
			place(STEVE, "minecraft:overworld", "3.5 -30 57.5 0 0");
		}
		check("both lieutenants, tougher against two, for both", until(500, () -> seesChief(com.mcumod.phases.outriders.entity.CullObsidian.class, com.mcumod.phases.outriders.entity.OutriderNumbers.GIANT)
				&& seesChief(com.mcumod.phases.outriders.entity.Proxima.class, com.mcumod.phases.outriders.entity.OutriderNumbers.LANCE)));
		pause(60);
		shot("d_lieutenants");
		meet("chiefs");
		if (!host) for (int i = 0; i < 40 && sees(e -> e instanceof com.mcumod.phases.outriders.entity.Proxima && e.isAlive()); i++) {
			siege("lance Steve");
			pause(20);
		}
		check("she falls", until(400, () -> !sees(e -> e instanceof com.mcumod.phases.outriders.entity.Proxima && e.isAlive())));
		meet("she_fell");
		check("nothing is won yet", deed(held) == 0 && carries(com.mcumod.phases.outriders.OutriderItems.SPEAR) == 0);
		meet("not_yet");
		// Steve is dead when it is won.
		if (host) {
			server("effect clear Steve");
			server("execute as Steve run damage @s 10000 minecraft:generic_kill");
		} else until(100, () -> ctx.computeOnClient(mc -> mc.player.isDeadOrDying()));
		pause(20);
		meet("one_is_dead");
		if (host) {
			String[] now = siege("tell");
			for (int i = 0; i < 40 && now[0].equals("LAST"); i++) {
				now = siege("giant Tony");
				pause(20);
			}
			check("it is won: " + now[0], now[0].equals("SETTLING"));
		}
		meet("won");
		if (!host) {
			pause(260); // until all of it is over: whoever lies dead hears nothing of that
			ctx.runOnClient(mc -> mc.player.respawn());
			until(200, () -> ctx.computeOnClient(mc -> mc.player.isAlive()));
			ctx.setScreen(() -> null);
			server("effect give @a minecraft:resistance infinite 4 true");
			place(STEVE, "minecraft:overworld", "4.5 -30 58.5 90 0");
		}
		check("the spear and the amplifier are for both, even for whoever lay dead", until(200, () -> carries(com.mcumod.phases.outriders.OutriderItems.SPEAR) == 1 && carries(com.mcumod.phases.outriders.OutriderItems.AMPLIFIER) == 1));
		check("the city that held counts for both", until(60, () -> deed(held) == 1));
		meet("spoils");
		check("the light comes back", until(400, () -> !dusk()));
		boolean whole = until(60, () -> domed(true) && ctx.computeOnClient(mc -> mc.level.getAttached(com.mcumod.core.energy.DomeGaps.GAP) == null
				&& com.mcumod.core.energy.EnergyDomes.all(mc.level).stream().allMatch(d -> d.powered() && !d.reserve().broken() && d.reserve().left(d.rules(), mc.level.getGameTime()) == 1)));
		check("the dome is whole on both screens: " + ctx.computeOnClient(mc -> com.mcumod.core.energy.EnergyDomes.all(mc.level).size() + " dome, gap " + mc.level.getAttached(com.mcumod.core.energy.DomeGaps.GAP) + ", time " + mc.level.getGameTime()
				+ com.mcumod.core.energy.EnergyDomes.all(mc.level).stream().map(d -> ", up " + d.up(mc.level.getGameTime()) + " " + d.reserve() + " powered " + d.powered()).toList()), whole);
		shot("e_over");
		pause(120);
		String[] after = siege("tell");
		check("the city is as before: " + String.join(" ", before) + " / " + String.join(" ", after), after[0].equals("none") && after[4].equals("0") && after[5].equals(before[5]) && after[6].equals(before[6]) && Integer.parseInt(after[7]) >= Integer.parseInt(before[7]));
		meet("end");
		if (!host) leave();
	}

	/** Until it is there, the dead struck down as they come. */
	private boolean ragnaroks(String stage, int wave) {
		for (int i = 0; i < 90; i++) {
			String[] now = ragnarok("tell");
			if (now[0].equals(stage) && Integer.parseInt(now[1]) >= wave) return true;
			pause(30);
			if (now[0].equals("WAVES")) ragnarok("slay");
			pause(30);
		}
		return false;
	}

	/** Once for Tony alone; then for Steve, whose friend has already won. */
	private void ultron() {
		int x = 200, high = -40;
		String fall = "defeat:mcu:ultron", held = "use:mcu:sokovia_core", boss = "@e[type=mcu:ultron,limit=1]";
		meet("both_there");
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "difficulty normal", "kill @e[type=minecraft:slime]", "effect give @a minecraft:resistance infinite 4 true"}) server(rule);
			for (String mission : new String[]{"hydra/contact", "hydra/signal", "hydra/scepter", "hydra/laboratory", "hydra/fortress", "loki/pegasus", "loki/tower", "loki/invasion", "ultron/wakanda", "ultron/factory"}) {
				server("execute as @a run mcu story skip mcu:" + mission);
			}
			place(STEVE, "minecraft:overworld", "-60.5 -60 0.5 180 0");
			server("gamemode spectator Tony");
			place(TONY, "minecraft:overworld", x + ".5 -20 40.5 180 30");
			pause(100);
			server("fill " + (x - 28) + " -41 -28 " + (x + 28) + " -41 28 minecraft:grass_block");
			server("place feature mcu:sokovia " + x + " " + high + " 0");
			pause(40);
			server("gamemode survival Tony");
			touchTheCore(TONY, x, high, "sure", "starts");
			check("Tony wakes the core", !rise("tell")[0].equals("none"));
			check("and holds it", rises("MASTER") && until(40, () -> deed(held) == 1));
			place(TONY, "minecraft:overworld", x + ".5 " + high + " 13.5 180 0");
			check("Ultron comes for Tony", until(300, () -> seesUltron(u -> true)));
			until(300, () -> seesUltron(u -> u.action() != com.mcumod.phases.story.entity.Trooper.AWAKEN));
			pause(10);
			server("data merge entity " + boss + " {vibranium:1b,Health:3f}");
			pause(5);
			server("damage " + boss + " 10 minecraft:player_attack by Tony");
			check("and falls to him alone", until(100, () -> deed(fall) == 1));
			check("the town comes down", rises("none"));
			touchTheCore(TONY, x, high, "over");
			check("it has nothing more for Tony", rise("tell")[0].equals("none"));
			place(TONY, "minecraft:overworld", (x - 3) + ".5 " + high + " 13.5 180 0"); // not between Steve and the core
			signal("tony_won", "");
		} else {
			await("tony_won");
			check("none of it is Steve's", deed(fall) == 0 && deed(held) == 0);
		}
		meet("tony_done");
		if (!host) {
			server("gamemode survival Steve");
			touchTheCore(STEVE, x, high, "sure", "starts");
			check("the core answers Steve, though a friend has won", !rise("tell")[0].equals("none"));
		}
		meet("again");
		check("the town rises on this screen", until(400, () -> ctx.computeOnClient(mc -> {
			var rising = mc.level.getAttached(com.mcumod.phases.ultron.UltronModule.RISING);
			return rising != null && rising.phase() == com.mcumod.phases.ultron.Rising.Phase.ALOFT;
		})));
		shot("a_aloft");
		check("both bars are there: " + bossBar(), until(60, () -> bossBar().equals("2 bars")));
		meet("aloft");
		if (host) check("held again", rises("MASTER"));
		meet("held");
		check("it counts for both", until(60, () -> deed(held) == (host ? 2 : 1)));
		if (host) place(TONY, "minecraft:overworld", (x - 2) + ".5 " + high + " 14.5 180 0");
		else place(STEVE, "minecraft:overworld", (x + 2) + ".5 " + high + " 14.5 180 0");
		check("he comes for both", until(300, () -> seesUltron(u -> true)));
		shot("b_he_comes");
		check("tougher against two", until(60, () -> seesUltron(u -> Math.abs(u.getMaxHealth() - com.mcumod.phases.ultron.entity.UltronRules.health(2)) < 1)));
		check("he lands", until(300, () -> seesUltron(u -> u.action() != com.mcumod.phases.story.entity.Trooper.AWAKEN)));
		meet("landed");
		if (host) {
			server("data merge entity " + boss + " {Health:226f}"); // half is 224
			pause(5);
			server("damage " + boss + " 20 minecraft:player_attack by Tony");
		}
		check("his body is empty on this screen", until(200, () -> seesUltron(com.mcumod.phases.ultron.entity.Ultron::isEmpty)));
		check("and his mind shines in a drone", until(60, () -> ctx.computeOnClient(mc -> java.util.stream.StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false)
				.anyMatch(e -> e instanceof com.mcumod.phases.ultron.entity.UltronDrone one && one.isHost()))));
		shot("c_empty");
		meet("empty");
		if (!host) rise("mind");
		check("shot down by Steve, he comes back in vibranium for both", until(100, () -> seesUltron(com.mcumod.phases.ultron.entity.Ultron::isVibranium)));
		until(300, () -> seesUltron(u -> u.action() != com.mcumod.phases.story.entity.Trooper.AWAKEN));
		meet("vibranium");
		if (host) {
			server("data merge entity " + boss + " {Health:3f}");
			pause(5);
			server("damage " + boss + " 10 minecraft:player_attack by Tony");
		}
		check("he falls for both", until(100, () -> deed(fall) == (host ? 2 : 1)));
		check("the town comes down for both", until(400, () -> ctx.computeOnClient(mc -> mc.level.getAttached(com.mcumod.phases.ultron.UltronModule.RISING) == null)));
		meet("end");
		if (!host) leave();
	}

	private com.mcumod.phases.dormammu.LoopView loopView() {
		return ctx.computeOnClient(mc -> mc.level == null ? null : mc.level.getAttached(com.mcumod.phases.dormammu.DormammuModule.LOOP_VIEW));
	}

	private boolean inPhase(com.mcumod.phases.dormammu.LoopRules.Phase phase, int ticks) {
		return until(ticks, () -> loopView() != null && loopView().phase() == phase);
	}

	private boolean inTheDark() {
		return ctx.computeOnClient(mc -> mc.level != null && com.mcumod.phases.dormammu.dark.DarkDimension.isDark(mc.level));
	}

	private boolean atTheStart() {
		return ctx.computeOnClient(mc -> mc.player != null && mc.player.isAlive() && mc.player.getHealth() == mc.player.getMaxHealth()
				&& Math.abs(mc.player.getZ() - com.mcumod.phases.dormammu.dark.DarkPlan.ARRIVAL_Z - 0.5) < 3);
	}

	/** loop <how>: what the server says of it, see DuoServer */
	private String[] loop(String how) {
		String name = (host ? "loop_t" : "loop_s") + asked++;
		server("loop " + name + " " + how);
		await(name);
		return read(name).trim().split(" ");
	}

	/** The death of one takes both back; one who leaves, or whose line is cut, holds nobody and loses nothing. */
	private void dormammu() {
		var fight = com.mcumod.phases.dormammu.LoopRules.Phase.LOOP;
		meet("both_there");
		if (host) {
			for (String rule : new String[]{"gamerule spawn_mobs false", "difficulty normal", "gamemode survival @a", "clear @a", "give @a minecraft:diamond 5"}) server(rule);
			place(TONY, "minecraft:overworld", "4.5 -60 0.5 180 0");
			place(STEVE, "minecraft:overworld", "-4.5 -60 0.5 180 0");
			pause(20);
			loop("enter");
		}
		check("both are in the dark", until(200, this::inTheDark));
		check("the loop begins for both", inPhase(fight, 400));
		meet("begun");
		shot("a_begun");
		if (host) loop("at 200 0 0");
		meet("set");
		if (host) server("damage Tony 1000 minecraft:magic");
		check("the death of one takes both back", until(100, () -> loopView() != null && loopView().loops() == 1) && until(60, this::atTheStart));
		meet("back");
		inPhase(fight, 120);
		if (host) check("nobody has lost anything: " + String.join(" ", loop("tell")), loop("tell")[2].equals("5") && loop("tell")[3].equals("5"));
		meet("counted");
		// A knot cut by one counts for both.
		if (host) loop("knot Steve");
		check("a knot cut by Steve is seen by both", until(100, () -> loopView() != null && loopView().touched() != 0));
		meet("cut");
		// Steve's line is cut in the middle of it, and he comes back.
		if (host) loop("at 300 20 2");
		meet("again");
		if (!host) {
			leave();
			signal("steve_out", "");
			await("tony_alone");
			connect();
			check("back in the dark, alive", until(300, this::inTheDark) && ctx.computeOnClient(mc -> mc.player.isAlive()));
			signal("steve_rejoined", "");
		} else {
			await("steve_out");
			pause(40);
			check("Tony goes on alone", inTheDark() && loopView() != null);
			signal("tony_alone", "");
			await("steve_rejoined");
			check("Steve still has everything: " + String.join(" ", loop("tell")), loop("tell")[3].equals("5"));
		}
		meet("whole");
		inPhase(fight, 200);
		if (host) {
			loop("at 200 94 7");
			pause(5);
			server("damage Tony 1000 minecraft:magic");
		}
		check("he has had enough", inPhase(com.mcumod.phases.dormammu.LoopRules.Phase.BARGAIN, 200));
		check("and whoever died of it is whole again", until(40, () -> ctx.computeOnClient(mc -> mc.player.getHealth() >= mc.player.getMaxHealth())));
		shot("b_circle");
		meet("terms");
		if (host) loop("circle Tony");
		check("one of them settles it for both", inPhase(com.mcumod.phases.dormammu.LoopRules.Phase.GONE, 200));
		meet("settled");
		if (host) check("a book for each: " + String.join(" ", loop("tell")), loop("tell")[4].equals("1") && loop("tell")[5].equals("1"));
		meet("books");
		if (host) loop("leave Tony");
		check(host ? "Tony goes home" : "Steve may stay", host ? until(100, () -> !inTheDark()) : inTheDark());
		meet("one_home");
		if (host) loop("leave Steve");
		check("both are home", until(200, () -> !inTheDark()));
		meet("end");
		if (!host) leave();
	}

	private boolean aimsAtSuit() {
		String view = ctx.computeOnClient(mc -> "eye " + mc.player.getEyePosition() + " yaw " + mc.player.getYRot() + " pitch " + mc.player.getXRot() + " sees "
				+ (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit ? hit.getEntity() : mc.hitResult == null ? null : mc.hitResult.getType() + " " + mc.hitResult.getLocation()));
		McuMod.LOGGER.info("[sentry] {}", view);
		return ctx.computeOnClient(mc -> mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit && hit.getEntity().getType() == Phase2Entities.SUIT_SENTRY);
	}

	private static Player other(Minecraft mc) {
		for (Player player : mc.level.players()) if (player != mc.player) return player;
		return null;
	}

	/** What each thrown weapon takes from another player, and what spinning Mjolnir first adds to it. */
	private void thrownWeapons() {
		round("plain_hammer", "thor", "none");
		toughen("plain_hammer");
		if (host) throwHeld();
		float plain = host ? 0 : lost("Mjolnir");

		round("half_spun_hammer", "thor", "none");
		toughen("half_spun_hammer");
		if (host) {
			ctx.getInput().holdKey(Keys.USE);
			pause(20);
			click(Keys.ATTACK);
			pause(2);
			ctx.getInput().releaseKey(Keys.USE);
		} else {
			float[] seen = new float[1]; // nothing, when it comes to him only along with the blow
			until(120, () -> {
				ctx.runOnClient(mc -> mc.level.entitiesForRendering().forEach(e -> {
					if (e instanceof ThrownMjolnir hammer) seen[0] = Math.max(seen[0], hammer.spun());
				}));
				return health() < pendingHealth;
			});
			float half = lost("Mjolnir, spun for a second");
			// Twenty ticks of Tony's game. The server counts its own: it may be ahead of him or behind (DuoPace), and is told late of the button when a
			// computer hangs, at the start as at the end. What it has seen of the button is what the throw is worth, and that is not all of it.
			server("turned steve_asks_turned");
			await("steve_asks_turned");
			String[] told = read("steve_asks_turned").trim().split(" ");
			int held = Integer.parseInt(told[0]);
			float spun = Float.parseFloat(told[1]), worth = spun * com.mcumod.phases.phase1.ability.SpinMotion.FULL_AFTER;
			check("half of its strength, or as much as the server saw it turn (" + worth + " ticks for " + held + ", he saw " + seen[0] + ")",
					Math.abs(worth - held) <= 1 && held > 0 && held < com.mcumod.phases.phase1.ability.SpinMotion.FULL_AFTER && (seen[0] == 0 || Math.abs(seen[0] - spun) < 1e-3f));
			check("worth as much against a player (" + half / plain + ")", Math.abs(half / plain - 1 - 0.3f * spun) < 0.02f);
		}

		round("spun_hammer", "thor", "none");
		toughen("spun_hammer");
		if (host) {
			ctx.getInput().holdKey(Keys.USE);
			await("steve_saw_spin");
			shot("a_spin");
			ctx.getInput().holdKey(Keys.ATTACK);
			pause(2);
			ctx.getInput().releaseKey(Keys.ATTACK);
			ctx.getInput().releaseKey(Keys.USE);
			check("spun, Mjolnir comes back", until(120, () -> ctx.computeOnClient(mc -> mc.player.getMainHandItem().is(Phase1Items.MJOLNIR))));
		} else {
			check("Steve sees it turn, up to full speed", until(120, () -> ctx.computeOnClient(mc -> other(mc) != null
					&& HammerSpinView.frame(other(mc), 0f) instanceof HammerSpinView.Frame spin && spin.speed() == 1f && spin.raised() == 1f)));
			shot("a_spin");
			signal("steve_saw_spin", "");
			float spun = lost("Mjolnir, spun");
			check("that is 1.3 times more against a player (" + spun / plain + ")", Math.abs(spun / plain - 1.3f) < 0.05f);
			check("and he sees no hammer turn any more", until(40, () -> ctx.computeOnClient(mc -> HammerSpinView.frame(other(mc), 0f) == null)));
		}

		laggyHammer();
		for (String hero : new String[]{"soldier", "stormbreaker"}) {
			round("thrown_" + hero, hero, "none");
			toughen("thrown_" + hero);
			if (host) throwHeld();
			else lost(hero.equals("soldier") ? "the shield" : "Stormbreaker");
		}
	}

	/** Steve, whose clicks take their time to reach the server, at arm's length from Tony: one hammer, thrown once, and never his fist. */
	private void laggyHammer() {
		round("laggy_hammer", "none", "thor");
		if (host) {
			server("effect give Tony minecraft:resistance 90 4");
			server("attribute Tony minecraft:knockback_resistance base set 1"); // within reach of a fist after the blow too
			for (int i = 0; i <= 4; i++) {
				place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 0");
				place(STEVE, "minecraft:overworld", "60.5 -60 -2 0 5");
				signal("tony_laggy_" + i, "");
				await("steve_laggy_" + i);
			}
			server("attribute Tony minecraft:knockback_resistance base reset");
			server("effect clear Tony minecraft:resistance");
			return;
		}
		Set<Integer> flown = ConcurrentHashMap.newKeySet();
		AtomicInteger fists = new AtomicInteger();
		ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> { // so close, it may be back before the end of a tick
			if (entity instanceof ThrownMjolnir) flown.add(entity.getId());
		});
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide()) fists.incrementAndGet();
			return InteractionResult.PASS;
		});
		int n = 0;
		for (String what : new String[]{"thrown as the other button goes up", "clicked four times in two ticks", "clicked while it slows down", "clicked right after a very short press"}) {
			inReach(n);
			flown.clear();
			fists.set(0);
			ctx.getInput().holdKey(Keys.USE);
			pause(what.contains("short") ? 1 : 45);
			if (what.contains("four")) {
				for (int i = 0; i < 4; i++) {
					click(Keys.ATTACK);
					if (i % 2 == 1) pause(1);
				}
			}
			ctx.getInput().releaseKey(Keys.USE);
			if (what.contains("slows")) pause(5);
			if (!what.contains("four")) click(Keys.ATTACK);
			pause(20);
			boolean back = until(160, () -> ctx.computeOnClient(mc -> mc.player.getMainHandItem().is(Phase1Items.MJOLNIR)));
			pause(40);
			check("late, " + what + ": " + flown.size() + " throw(s), " + fists.get() + " blow(s), one hammer", back && flown.size() == 1 && fists.get() == 0
					&& ctx.computeOnClient(mc -> mc.player.getInventory().countItem(Phase1Items.MJOLNIR) == 1));
			signal("steve_laggy_" + n++, "");
		}
		inReach(n);
		click(Keys.ATTACK);
		pause(5);
		check("and a click alone is a blow (" + fists.get() + ")", fists.get() == 1);
		signal("steve_laggy_" + n, "");
	}

	private void inReach(int n) {
		await("tony_laggy_" + n);
		check("Steve has Tony within reach", until(60, () -> ctx.computeOnClient(mc -> mc.hitResult instanceof EntityHitResult hit && hit.getEntity() == other(mc))));
		pause(10);
	}

	private void click(KeyMapping button) {
		ctx.getInput().holdKey(button);
		ctx.getInput().releaseKey(button);
	}

	/** Steve with health to spare: what takes it can be measured. */
	private void toughen(String name) {
		if (host) {
			server("effect give Steve minecraft:health_boost 60 4");
			pause(10); // the effect first: health cannot go beyond the maximum of the moment
			server("health Steve 40");
			signal("tony_tough_" + name, "");
			await("steve_tough_" + name);
		} else {
			await("tony_tough_" + name);
			check("Steve is tougher", until(40, () -> health() == 40));
			pendingHealth = 40;
			signal("steve_tough_" + name, "");
		}
	}

	/** By its first blow. */
	private float lost(String weapon) {
		until(120, () -> health() < pendingHealth);
		float lost = pendingHealth - health();
		check(weapon + " takes " + lost + " from another player", lost > 0);
		return lost;
	}

	/** Pieces of that suit Tony wears, as far as this game knows. */
	private int wears(SuitDefinition suit) {
		return ctx.computeOnClient(mc -> {
			Player tony = host ? mc.player : other(mc);
			int n = 0;
			for (SuitPiece piece : SuitPiece.values()) {
				if (tony != null && tony.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).is(Phase1Items.piece(suit, piece))) n++;
			}
			return n;
		});
	}

	/** Everyone back in place, face to face and in good health, as these heroes. */
	private void round(String name, String tony, String steve) {
		pause(30); // whatever is still flying lands before the next round, not during it
		if (ctx.computeOnClient(mc -> mc.player.isDeadOrDying())) {
			pause(25);
			ctx.runOnClient(mc -> mc.player.respawn());
			until(100, () -> ctx.computeOnClient(mc -> mc.player != null && mc.player.isAlive()));
		}
		meet(name + "_begins");
		if (host) {
			for (int i = 0; i < 4; i++) server("kill @e[type=minecraft:slime]"); // those left out of reach at the start, and what they split into
			server("gamemode survival @a");
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 0");
			place(STEVE, "minecraft:overworld", "60.5 -60 -5.5 0 0");
			if (tony != null) server("kit Tony " + tony);
			if (steve != null) server("kit Steve " + steve);
			server("heal");
			signal(name + "_set", "");
		} else {
			await(name + "_set");
		}
		if (!until(100, () -> in(Level.OVERWORLD) && screenless() && ctx.computeOnClient(mc -> mc.player.isAlive()))) check("ready for round " + name, false);
		pause(25);
		pendingHealth = health(); // before the signal: the other one strikes as soon as they get it
		meet(name + "_ready");
		McuMod.LOGGER.info("[duo] round {}", name);
	}

	private float pendingHealth;

	/** What this player's own game says since the round began. */
	private void hurt(String what, boolean expected) {
		boolean hurt = until(expected ? 60 : 10, () -> health() < pendingHealth);
		check(what + " (" + pendingHealth + " -> " + health() + ")", hurt == expected);
	}

	private void meet(String name) {
		signal((host ? "tony_" : "steve_") + name, "");
		await((host ? "steve_" : "tony_") + name);
	}

	private void tap(KeyMapping key) {
		ctx.getInput().holdKey(key);
		pause(2);
		ctx.getInput().releaseKey(key);
		pause(2);
	}

	/** Sneak + left click. */
	private void throwHeld() {
		ctx.getInput().holdKey(options -> options.keyShift);
		pause(4);
		ctx.getInput().holdKey(options -> options.keyAttack);
		pause(2);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		ctx.getInput().releaseKey(options -> options.keyShift);
	}

	private void keep(KeyMapping key, int ticks) {
		ctx.getInput().holdKey(key);
		pause(ticks);
	}

	private void release(KeyMapping key) {
		ctx.getInput().releaseKey(key);
		pause(1);
	}

	private float otherScale() {
		return ctx.computeOnClient(mc -> mc.level.players().stream().filter(p -> p != mc.player).map(p -> p.getScale()).findFirst().orElse(-1f));
	}

	private float health() {
		return ctx.computeOnClient(mc -> mc.player.getHealth());
	}

	private boolean holdsShield() {
		return ctx.computeOnClient(mc -> mc.player.getMainHandItem().is(Phase1Items.VIBRANIUM_SHIELD));
	}

	private boolean hidden(String name) {
		return ctx.computeOnClient(mc -> {
			for (Player player : mc.level.players()) if (player.getGameProfile().name().equals(name)) return AgentAbilities.isHidden(player);
			return false;
		});
	}

	/** What does not move is only shown to somebody who does, when it was there before their land was sent: a step now and then. */
	/** What a contract is about, from that far to the east of where it is: the marker is followed, for it may be put down somewhere else once somebody is near enough to see the first place. */
	private boolean comes(EntityType<?> type, double east) {
		net.minecraft.core.BlockPos last = null;
		for (int i = 0; i < 16; i++) {
			var goal = contracts().current().map(now -> now.goal()).orElse(last);
			if (goal != null && !goal.equals(last)) {
				last = goal;
				place(host ? TONY : STEVE, "minecraft:overworld", goal.getX() + east + " -60 " + goal.getZ() + ".5 " + (east > 0 ? 90 : -90) + " 0");
			}
			if (appears(type, 50)) return true;
		}
		return false;
	}

	private boolean appears(EntityType<?> type, int ticks) {
		for (int left = ticks; left > 0; left -= 50) {
			if (until(Math.min(left, 40), () -> first(type) != null)) return true;
			ctx.getInput().holdKeyFor(options -> options.keyUp, 10);
		}
		return first(type) != null;
	}

	private Vec3 first(EntityType<?> type) {
		return ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == type) return e.position();
			return null;
		});
	}

	// ------------------------------------------------------------------ connection

	private void connect() {
		String address = System.getenv("MCU_DUO_ADDRESS");
		ctx.runOnClient(mc -> ConnectScreen.startConnecting(mc.gui.screen(), mc, ServerAddress.parseString(address),
				new ServerData("duo", address, ServerData.Type.OTHER), false, null));
		check("joined the dedicated server", until(600, () -> ctx.computeOnClient(mc -> mc.player != null)
				&& (screenless() || "asgard".equals(System.getenv("MCU_DUO_STORY"))))); // that story begins with a question
		if (ctx.computeOnClient(mc -> mc.level == null)) throw new AssertionError("Not let in: " + ctx.computeOnClient(mc -> mc.gui.screen() == null ? "nothing on the screen" : mc.gui.screen().getClass().getSimpleName() + ", " + mc.gui.screen().getNarrationMessage().getString()));
		pause(20);
	}

	private float[] bar() {
		return ctx.computeOnClient(mc -> new float[]{mc.player.getHealth(), mc.player.getMaxHealth()});
	}

	// ------------------------------------------------------------------------------------------------ the first places

	private net.minecraft.core.BlockPos leaf;

	/** How far the wall of the crypt is open in this game: -1 when it does not know. */
	private float wall() {
		return ctx.computeOnClient(mc -> mc.level.getBlockEntity(leaf) instanceof com.mcumod.phases.phase1.block.WorldTreeBlockEntity half ? half.out(0) : -1f);
	}

	private boolean passes() {
		return ctx.computeOnClient(mc -> {
			var state = mc.level.getBlockState(leaf);
			return state.is(com.mcumod.phases.phase1.block.Phase1Blocks.WORLD_TREE) && state.getValue(com.mcumod.phases.phase1.block.WorldTreeBlock.OPEN);
		});
	}

	private void facing(String player, Vec3 feet, Vec3 at) {
		server("execute in minecraft:overworld run tp " + player + " " + feet.x + " " + feet.y + " " + feet.z + " " + PlaceRulesScenes.turned(feet, at));
	}

	/** The church of Tønsberg, then Morag: what one of them opens, the other sees, whoever touches it, when, and wherever they come from. */
	private void places() {
		quiet();
		if (host) {
			server("gamemode creative @a");
			place(TONY, "minecraft:overworld", "200.5 -30 200.5 0 0");
			place(STEVE, "minecraft:overworld", "202.5 -30 200.5 0 0");
			server("forceload add 160 160 240 240");
			// Answers once there is all the land it takes.
			for (int i = 0; i < 120 && !Files.exists(file("fresco")); i++) {
				server("mcutest fresco fresco");
				pause(20);
			}
			signal("built", "");
		} else until(3000, () -> Files.exists(file("built")));
		await("fresco");
		int[] at = java.util.Arrays.stream(read("fresco").trim().split(" ")).mapToInt(Integer::parseInt).toArray();
		var eye = new net.minecraft.core.BlockPos(at[0], at[1], at[2]);
		leaf = new net.minecraft.core.BlockPos(at[3], at[4], at[5]);
		Vec3 before = Vec3.atBottomCenterOf(leaf).add(at[6] * 2.4, -1, at[7] * 2.4), aside = new Vec3(-at[7], 0, at[6]).scale(0.8);
		Vec3 mine = before.add(aside.scale(host ? 1 : -1));
		meet("church");
		facing(host ? TONY : STEVE, mine, Vec3.atCenterOf(eye));
		java.util.function.BooleanSupplier aimed = () -> ctx.computeOnClient(mc -> mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getBlockPos().equals(eye));
		check("both stand before the wall, and it is shut", until(200, aimed) && wall() == 0 && !passes());

		meet("shut");
		if (!host) tap(Keys.USE);
		check("Steve touches the eye, both see it slide", until(60, () -> wall() > 0.05f && wall() < 0.95f));
		check("and open", until(100, () -> wall() == 1) && passes());
		shot("pl_open");

		meet("open");
		pause(10);
		if (host) tap(Keys.USE);
		check("Tony touches it, both see it come back", until(60, () -> wall() > 0.05f && wall() < 0.95f));
		check("and shut", until(100, () -> wall() == 0 && !passes()));

		meet("together");
		tap(Keys.USE);
		check("both touch it at once: it opens, and stays open", until(120, () -> wall() == 1) && passes());
		pause(50); // on purpose: it must still be open once their second touch has gone by
		check("half a second later as well", wall() == 1 && passes());

		// One of them stands in it.
		meet("within");
		Vec3 inside = Vec3.atBottomCenterOf(leaf);
		if (host) facing(TONY, inside, inside.add(at[6] * 3, 1.6, at[7] * 3));
		else until(100, () -> ctx.computeOnClient(mc -> other(mc) != null && other(mc).position().distanceTo(inside) < 0.3));
		meet("inside");
		if (!host) tap(Keys.USE);
		check("it begins to shut", until(60, () -> wall() < 0.9f));
		check("and opens again on whoever stands there, for both", until(200, () -> wall() == 1) && passes());
		if (host) check("who is well", ctx.computeOnClient(mc -> mc.player.isAlive() && mc.player.position().distanceTo(inside) < 1.2));

		// One of them comes back from afar.
		meet("far");
		if (host) facing(TONY, mine, Vec3.atCenterOf(eye));
		else {
			place(STEVE, "minecraft:overworld", "900.5 -40 200.5 0 0");
			until(400, () -> wall() == -1);
		}
		meet("gone_far");
		if (host) {
			until(100, aimed);
			tap(Keys.USE);
			until(200, () -> wall() == 0 && !passes());
			pause(5);
			tap(Keys.USE);
			check("opened while he is away", until(200, () -> wall() == 1));
		}
		meet("opened");
		if (!host) {
			facing(STEVE, mine, Vec3.atCenterOf(eye));
			until(400, () -> wall() >= 0);
			check("whoever comes back finds it open, without seeing it open again", wall() == 1 && passes());
		}
		meet("mined");
		// The eye is gone; the wall is not stuck.
		if (host) server("setblock " + eye.getX() + " " + eye.getY() + " " + eye.getZ() + " minecraft:air destroy");
		check("the eye broken, it stays as it was, for both", until(100, () -> ctx.computeOnClient(mc -> mc.level.getBlockState(eye).isAir())) && wall() == 1 && passes());
		meet("vault");
		light();
		meet("end");
		if (!host) leave();
	}

	/** The temple of Morag: the light one of them puts out lets the other go through, and never comes back on either. */
	private void light() {
		if (host) {
			place(TONY, "minecraft:overworld", "200.5 -20 330.5 0 0");
			place(STEVE, "minecraft:overworld", "202.5 -20 330.5 0 0");
			server("forceload remove all");
			server("forceload add 150 250 250 350");
			for (int i = 0; i < 120 && !Files.exists(file("morag")); i++) {
				server("mcutest vault morag");
				pause(20);
			}
		} else until(3000, () -> Files.exists(file("morag")));
		await("morag");
		int[] at = java.util.Arrays.stream(read("morag").trim().split(" ")).mapToInt(Integer::parseInt).toArray();
		var light = new net.minecraft.core.BlockPos(at[0], at[1], at[2]);
		Vec3[] spots = new Vec3[4]; // the stone, the door, the stone within, the hall
		for (int i = 0; i < 4; i++) spots[i] = new Vec3(at[3 + i * 3] + 0.5, at[4 + i * 3], at[5 + i * 3] + 0.5);
		java.util.function.Function<Boolean, Boolean> open = wanted -> ctx.computeOnClient(mc -> {
			var state = mc.level.getBlockState(light);
			return state.is(com.mcumod.phases.phase2.morag.MoragBlocks.FIELD) && state.getValue(com.mcumod.phases.phase2.morag.LightFieldBlock.OPEN).equals(wanted);
		});
		meet("temple");
		facing(host ? TONY : STEVE, spots[3].add(host ? 0.6 : -0.6, 0, 0), spots[1].add(0, 2, 0));
		check("a field of light, for both", until(400, () -> open.apply(false)));

		meet("lit");
		if (!host) facing(STEVE, spots[0], spots[1].add(0, 2, 0));
		check("Steve on the stone, both see it go out", until(200, () -> open.apply(true)));
		meet("dark");
		if (host) facing(TONY, spots[1], spots[2].add(0, 2, 0));
		else until(100, () -> ctx.computeOnClient(mc -> other(mc) != null && other(mc).position().distanceTo(spots[1]) < 0.3));
		meet("door");
		if (!host) facing(STEVE, spots[3], spots[1].add(0, 2, 0));
		pause(com.mcumod.phases.phase2.morag.LightFieldBlock.HOLD * 2);
		check("it does not come back on Tony, for either", open.apply(true));
		if (host) check("who is well", ctx.computeOnClient(mc -> mc.player.isAlive() && mc.player.position().distanceTo(spots[1]) < 0.5));

		meet("through");
		// Beyond the light, next to the stone within.
		Vec3 in = spots[2].add(spots[1].subtract(spots[3]).normalize().scale(1.6));
		if (host) facing(TONY, in, spots[1].add(0, 2, 0));
		check("behind him it does, for both", until(400, () -> open.apply(false)));
		meet("shut_in");
		if (host) facing(TONY, spots[2], spots[1].add(0, 2, 0));
		check("he is not locked in: the stone within puts it out, for both", until(200, () -> open.apply(true)));
	}

	/** A suit whose owner leaves the game while it comes to them, and somebody else in front of their station. */
	/** The ramp of the Mark VII, its suit and what it does, as both see it. */
	private void podStation() {
		var suit = com.mcumod.phases.phase1.item.Phase1Suits.MARK_VII;
		net.minecraft.core.BlockPos corner = new net.minecraft.core.BlockPos(60, -60, -12);
		quiet();
		round("podstation", null, null);
		ctx.runOnClient(mc -> PodStationScenes.follow(corner));
		if (host) {
			server("podstation put");
			place(TONY, "minecraft:overworld", "68.5 -60 -1.5 120 0");
			place(STEVE, "minecraft:overworld", "61 -60 -8 180 0");
		}
		check("the ramp and its pod are there for both", until(80, () -> ramped() == 4));
		pause(20);
		if (!host) {
			shot("ps_ramp_of_another");
			ctx.getInput().pressKey(Keys.USE);
			pause(20);
			check("nothing for another: " + told(), told().contains(TONY) && ramped() == 4);
		}
		meet("away");
		if (host) place(STEVE, "minecraft:overworld", "54.5 -60 -1.5 220 -10");
		pause(20);

		saw();
		meet("called");
		if (host) tap(Keys.SLOT_5);
		for (int i = 0; i < 6; i++) {
			pause(15);
			shot("ps_comes_" + i);
		}
		check("worn, for both", until(200, () -> wears(suit) == 4));
		way("there, and home empty, for both", "[HOME, BRINGS, SERVES, RETURNS, HOME]");
		check("the ramp waits for its suit, for both", ramped() == 0 && ctx.computeOnClient(mc -> mc.level.getBlockEntity(ramp(corner)) instanceof com.mcumod.phases.stark.station.PodStationBlockEntity station && station.isReserved()));

		// Somebody who comes near half way sees it from there on.
		if (host) place(STEVE, "minecraft:overworld", "560.5 -60 0.5 180 0");
		else until(200, () -> ctx.computeOnClient(mc -> other(mc) == null));
		meet("gone");
		pause(20);
		saw();
		if (host) {
			tap(Keys.SLOT_5);
			until(60, () -> phase(corner).equals("FETCHES"));
			pause(20);
			place(STEVE, "minecraft:overworld", "54.5 -60 -1.5 220 -10");
		}
		check("taken off, for both", until(300, () -> wears(suit) == 0 && ctx.computeOnClient(mc -> (host ? mc.player : other(mc)) != null)));
		if (host) way("fetched and home", "[HOME, FETCHES, SERVES, RETURNS, HOME]");
		else {
			check("home", until(300, () -> ramped() == 4 && phase(corner).equals("HOME")));
			String saw = saw();
			// The land there may only come once the pod is around them.
			check("seen from there on: " + saw, saw.equals("[FETCHES, SERVES, RETURNS, HOME]") || saw.equals("[SERVES, RETURNS, HOME]"));
		}
		check("whole in it, for both", until(60, () -> ramped() == 4));

		// Its owner leaves the game while it comes.
		meet("again");
		pause(20);
		saw();
		meet("leaves");
		if (host) {
			tap(Keys.SLOT_5);
			until(60, () -> phase(corner).equals("BRINGS"));
			pause(25);
			leave();
			await("ps_back");
			connect();
			check("the suit is in its ramp", until(100, () -> ramped() == 4 && wears(suit) == 0));
			pause(40);
			server("heal");
			ctx.runOnClient(mc -> PodStationScenes.follow(corner));
			tap(Keys.SLOT_5);
			check("it comes again", until(300, () -> wears(suit) == 4));
			pause(5);
			String report = "ps_" + reports++;
			server("podstation " + report);
			await(report);
			check("four pieces at every tick: " + read(report), read(report).startsWith("4 4 0 "));
		} else {
			check("nobody to come to: it goes home with the suit", until(400, () -> ramped() == 4 && ctx.computeOnClient(mc -> other(mc) == null) && phase(corner).equals("HOME")));
			String saw = saw();
			check("by the way it came: " + saw, saw.equals("[HOME, BRINGS, RETURNS, HOME]"));
			shot("ps_home_without_owner");
			signal("ps_back", "");
			check("then for its owner, who is back", until(900, () -> ctx.computeOnClient(mc -> other(mc) != null) && wears(suit) == 4));
		}
		meet("end");
		if (!host) leave();
	}

	private static net.minecraft.core.BlockPos ramp(net.minecraft.core.BlockPos corner) {
		return com.mcumod.phases.stark.station.PodCells.main(corner, 0, 0, 0, net.minecraft.core.Direction.SOUTH);
	}

	/** The pieces in the ramp, as this game knows it. */
	private int ramped() {
		return ctx.computeOnClient(mc -> mc.level != null && mc.level.getBlockEntity(ramp(new net.minecraft.core.BlockPos(60, -60, -12))) instanceof com.mcumod.phases.stark.station.PodStationBlockEntity station
				? 4 - station.missing().size() : -1);
	}

	private String phase(net.minecraft.core.BlockPos corner) {
		return ctx.computeOnClient(mc -> mc.level != null && mc.level.getBlockEntity(ramp(corner)) instanceof com.mcumod.phases.stark.station.PodStationBlockEntity station ? station.sortie().phase().name() : "none");
	}

	/** What the ramp did since this was last asked, and what was wrong with it. */
	private String saw() {
		pause(3);
		return ctx.computeOnClient(mc -> PodStationScenes.told().toString());
	}

	private void way(String what, String way) {
		int[] still = {0};
		until(400, () -> (still[0] = phase(new net.minecraft.core.BlockPos(60, -60, -12)).equals("HOME") ? still[0] + 1 : 0) > 10);
		String saw = saw();
		check(what + ": " + saw, saw.equals(way));
	}

	private void station() {
		quiet();
		round("station", null, "none"); // an empty hand: a slime may have left something in it
		if (host) {
			server("station put");
			place(TONY, "minecraft:overworld", "80.5 -60 -3.5 90 0");
			place(STEVE, "minecraft:overworld", "61.6 -60 -0.9 152 12");
		}
		check("the station and its suit are there for both", until(80, () -> parked() == 4));
		pause(20);
		if (!host) {
			shot("s_station_of_another");
			ctx.getInput().pressKey(Keys.USE);
			pause(20);
			check("it does not open for another: " + told(), told().contains(TONY) && parked() == 4);
			shot("s_refused");
		}
		meet("called");
		if (host) {
			tap(Keys.SLOT_5);
			check("it leaves", suit("left")[1] == 8);
			signal("on_its_way", "");
			leave();
			await("back_home");
			connect();
			int[] now = suit("again");
			check("its owner gone, it went back to its station: " + java.util.Arrays.toString(now), now[0] == 8 && now[1] == 0 && now[2] == 0);
			server("heal");
			pause(10);
			tap(Keys.SLOT_5);
			check("it leaves again", suit("left_again")[1] == 8);
			leave();
			connect();
			check("its owner back at once: it comes, or is back", until(20, () -> suit("settled")[1] == 0));
			now = suit("end");
			McuMod.LOGGER.info("[check] in the station, on its way, standing, least, most: {}", java.util.Arrays.toString(now));
			check("never two, never none, at any tick", now[0] + now[2] == 8 && now[3] == 8 && now[4] == 8);
		} else {
			await("on_its_way");
			check("the station is empty", until(60, () -> parked() == 0));
			check("nobody to come to: it is back", until(600, () -> parked() == 4));
			pause(5);
			shot("s_back_without_owner");
			signal("back_home", "");
		}
		meet("end");
		if (!host) leave();
	}

	/** Tony flies with the sprint key held, on a real server, past Steve: nothing pulls him back, and Steve sees him go. */
	private void boost() {
		quiet();
		round("boost", null, null);
		if (host) {
			server("boost put");
			place(TONY, "minecraft:overworld", "60.5 -30 40.5 180 0");
			place(STEVE, "minecraft:overworld", "66.5 -60 10.5 90 -30");
		}
		pause(30);
		meet("shown");
		if (host) {
			for (int i = 0; i < 4 && !ctx.computeOnClient(mc -> mc.player.getAbilities().flying); i++) {
				pause(12);
				tap(Keys.JUMP);
				pause(2);
				tap(Keys.JUMP);
				pause(3);
			}
			check("in the air", ctx.computeOnClient(mc -> mc.player.getAbilities().flying));
			ctx.getInput().holdKey(options -> options.keyUp);
			ctx.getInput().holdKey(options -> options.keySprint);
			double[] last = {ctx.computeOnClient(mc -> mc.player.getZ())}, back = {0}, best = {0};
			for (int i = 0; i < 160; i++) {
				ctx.waitTick();
				double now = ctx.computeOnClient(mc -> mc.player.getZ()), went = last[0] - now;
				back[0] = Math.max(back[0], -went);
				best[0] = Math.max(best[0], went);
				last[0] = now;
			}
			double full = com.mcumod.phases.phase1.ability.HoverFlight.full(0.05f);
			check("two and a half times as fast (" + best[0] + ")", best[0] > full * 2.3 && best[0] < full * 2.7);
			check("the server never pulls him back (" + back[0] + ")", back[0] < 0.5);
			signal("boosted", "" + last[0]);
			await("boost_seen");
			ctx.getInput().releaseKey(options -> options.keySprint);
			ctx.getInput().releaseKey(options -> options.keyUp);
			server("boost boosted_server");
			await("boosted_server");
			float left = Float.parseFloat(read("boosted_server"));
			check("he paid for it (" + left + ")", left > 100 && left < 960);
			check("still up there", ctx.computeOnClient(mc -> mc.player.getAbilities().flying));
		} else {
			double[] seen = {40};
			check("he is seen going by", until(200, () -> {
				seen[0] = Math.min(seen[0], ctx.computeOnClient(mc -> other(mc) == null ? 40. : other(mc).getZ()));
				return seen[0] < -20;
			}));
			await("boosted");
			signal("boost_seen", "");
		}
		boostNanites();
		meet("end");
		if (!host) leave();
	}

	/** The same with the Mark 85, whose boots and back change: whoever looks on has to see it too. */
	private void boostNanites() {
		meet("nanites");
		if (host) {
			server("boost nanites");
			place(TONY, "minecraft:overworld", "60.5 -45 40.5 180 0");
			pause(30);
			signal("nanites_ready", "");
			for (int i = 0; i < 4 && !ctx.computeOnClient(mc -> mc.player.getAbilities().flying); i++) {
				pause(12);
				tap(Keys.JUMP);
				pause(2);
				tap(Keys.JUMP);
				pause(3);
			}
			ctx.getInput().holdKey(options -> options.keyUp);
			ctx.getInput().holdKey(options -> options.keySprint);
			check("his boots are one thruster", until(100, () -> ctx.computeOnClient(mc -> com.mcumod.client.anim.BodyAnim.jets(mc.player, 1f)) == 1f));
			await("nanites_seen");
			ctx.getInput().releaseKey(options -> options.keySprint);
			ctx.getInput().releaseKey(options -> options.keyUp);
		} else {
			await("nanites_ready");
			float[] seen = {0, 0};
			check("Steve sees the boots of the Mark 85 become one thruster, and its back too", until(400, () -> {
				ctx.runOnClient(mc -> {
					Player tony = other(mc);
					if (tony == null) return;
					seen[0] = Math.max(seen[0], com.mcumod.client.anim.BodyAnim.jets(tony, 1f));
					seen[1] = Math.max(seen[1], com.mcumod.client.anim.BodyAnim.thrusters(tony, 1f));
				});
				return seen[0] == 1 && seen[1] == 1;
			}));
			signal("nanites_seen", "");
		}
	}

	/** Tony walks through the ring, seen by Steve who is in his way: it stops with him, for both. Then he leaves the game in the middle of it, and comes back. */
	private void ring() {
		quiet();
		round("ring", null, null);
		if (host) {
			server("ring put");
			place(TONY, "minecraft:overworld", "60.5 -60 6.5 180 10");
			place(STEVE, "minecraft:overworld", "64.5 -60 -2.5 52 10");
		}
		check("the ring and its suit are there for both", until(80, () -> racked() == 4));
		pause(20);
		meet("shown");
		int[] seen = {0, 0, 0, 0};
		double[] apart = {0};
		if (host) ctx.getInput().holdKey(options -> options.keyUp);
		check("it goes with him, for both", until(100, () -> ringed(seen, apart) > 0));
		check("two pieces are on, for both", watched(seen, apart, () -> wears(com.mcumod.phases.phase1.item.Phase1Suits.MARK_III) == 2));
		if (host) ctx.getInput().releaseKey(options -> options.keyUp);
		pause(15);
		float so = ctx.computeOnClient(mc -> beatOf(mc));
		shot("r_stopped");
		pause(20); // on purpose: nothing may happen
		check("he stops, it stops, for both (" + so + ")", so > 2.5f && so < 4.5f && Math.abs(ctx.computeOnClient(mc -> beatOf(mc)) - so) < 0.02f && racked() == 2);
		signal((host ? "tony" : "steve") + "_ring_at", "" + so);
		await((host ? "steve" : "tony") + "_ring_at");
		float theirs = Float.parseFloat(read((host ? "steve" : "tony") + "_ring_at"));
		check("both see it at the same place (" + theirs + ")", Math.abs(theirs - so) < 0.15f);
		meet("stopped");
		if (host) ctx.getInput().holdKey(options -> options.keyUp);
		check("all of it is on, for both", watched(seen, apart, () -> wears(com.mcumod.phases.phase1.item.Phase1Suits.MARK_III) == 4 && racked() == 0));
		shot("r_on");
		if (host) {
			until(100, () -> ctx.computeOnClient(mc -> mc.player.getZ()) < -5);
			ctx.getInput().releaseKey(options -> options.keyUp);
		}
		check("no piece vanishes nor is seen twice (" + seen[0] + ", " + seen[1] + " in " + seen[2] + " ticks)", seen[2] > 30 && seen[0] == 0 && seen[1] == 0);
		check("the ring was around him all along, " + apart[0] + " blocks away at most", apart[0] < 0.6);
		meet("dressed");

		if (host) {
			place(TONY, "minecraft:overworld", "60.5 -60 -5.5 0 10");
			pause(10);
			ctx.getInput().holdKey(options -> options.keyUp);
			check("a piece has come off", until(200, () -> racked() > 0));
			ctx.getInput().releaseKey(options -> options.keyUp);
			leave();
			signal("gone", "");
			await("seen_without_him");
			connect();
			until(200, () -> racked() >= 0);
			pause(20);
			server("ring back");
			await("back");
			int[] now = java.util.Arrays.stream(read("back").split(" ")).mapToInt(Integer::parseInt).toArray();
			check("back with what he still wore: " + java.util.Arrays.toString(now), now[0] > 0 && now[1] > 0 && now[0] + now[1] == 4);
			check("never two of a piece, never none, at any tick", now[2] == 4 && now[3] == 4);
			check("he walks as fast as ever", ctx.computeOnClient(mc -> mc.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)) >= 0.099);
		} else {
			await("gone");
			check("without him, it stops", until(200, () -> ctx.computeOnClient(mc -> !((com.mcumod.phases.stark.platform.SuitRingBlockEntity) mc.level.getBlockEntity(PLATFORM)).isBusy()) && racked() > 0));
			shot("r_without_him");
			signal("seen_without_him", "");
		}
		meet("end");
		if (!host) leave();
	}

	private static float beatOf(net.minecraft.client.Minecraft mc) {
		return ((com.mcumod.phases.stark.platform.SuitRingBlockEntity) mc.level.getBlockEntity(PLATFORM)).beat(1f);
	}

	/** Looks at the ring once. @param seen pieces nobody had, pieces seen twice, ticks @return 1 while it is at work */
	private int ringed(int[] seen, double[] apart) {
		return ctx.computeOnClient(mc -> {
			var ring = (com.mcumod.phases.stark.platform.SuitRingBlockEntity) mc.level.getBlockEntity(PLATFORM);
			Player tony = host ? mc.player : other(mc);
			if (ring == null || tony == null || !ring.isBusy()) return 0;
			seen[2]++;
			for (SuitPiece piece : SuitPiece.values()) {
				boolean drawn = !ring.shown(piece).isEmpty(), worn = !tony.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).isEmpty();
				if (!drawn && !worn) seen[0]++;
				if (drawn && worn) seen[1]++;
			}
			double z = tony.getZ() - PLATFORM.getZ() - 0.5;
			if (ring.walk().walked() > 2 && Math.abs(z) < 4) apart[0] = Math.max(apart[0], Math.abs(z + ring.at(1f)));
			return 1;
		});
	}

	private boolean watched(int[] seen, double[] apart, java.util.function.BooleanSupplier until) {
		for (int i = 0; i < 300; i++) {
			if (until.getAsBoolean()) return true;
			ringed(seen, apart);
			pause(1);
		}
		return until.getAsBoolean();
	}

	/** Tony on the suit-up platform, seen by Steve: the same thing at the same time. Then he leaves the game in the middle of it, and comes back. */
	private void platform() {
		quiet();
		round("platform", null, null);
		if (host) {
			server("platform put");
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 90");
			place(STEVE, "minecraft:overworld", "61.5 -60 -5.5 10 5");
		}
		check("the platform and its suit are there for both", until(80, () -> racked() == 4));
		pause(20);
		meet("shown");
		if (host) tap(Keys.USE);
		clocks("on");
		check("worn, for both", until(20, () -> wears(com.mcumod.phases.phase1.item.Phase1Suits.MARK_III) == 4) && racked() == 0);
		shot("t_on");
		meet("dressed");

		if (host) {
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 90");
			pause(10);
			tap(Keys.USE);
			check("it begins to take it off", until(40, () -> beat() > 0));
			check("a piece has come off", until(200, () -> racked() > 0 && racked() < 4));
			leave();
			signal("gone", "");
			await("seen_without_him");
			connect();
			until(200, () -> racked() >= 0);
			int[] now = rack("again");
			check("back with what he still wore: " + java.util.Arrays.toString(now), now[0] > 0 && now[1] > 0 && now[0] + now[1] == 4);
		} else {
			await("gone");
			check("without him, its arms go away and it stops", until(200, () -> beat() == 0 && racked() > 0));
			shot("t_without_him");
			signal("seen_without_him", "");
		}
		meet("back");
		if (host) {
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 90");
			pause(10);
			tap(Keys.USE);
		}
		check("the rest of it goes on again", until(400, () -> wears(com.mcumod.phases.phase1.item.Phase1Suits.MARK_III) == 4 && racked() == 0));
		if (host) {
			int[] now = rack("end");
			check("never two of a piece, never none, at any tick: " + java.util.Arrays.toString(now), now[1] == 4 && now[2] == 4 && now[3] == 4);
		}
		meet("end");
		if (!host) leave();
	}

	/** Looks at it from the first tick to the last: each piece is always there once, and both games are at the same moment of it. */
	private void clocks(String name) {
		check("it starts, for both", until(60, () -> beat() > 0));
		int missing = 0, twice = 0, i = 0;
		Began clock = new Began();
		while (beat() > 0 && i < 400) {
			int[] seen = ctx.computeOnClient(mc -> {
				var platform = (com.mcumod.phases.stark.platform.SuitPlatformBlockEntity) mc.level.getBlockEntity(PLATFORM);
				Player tony = host ? mc.player : other(mc);
				int none = 0, two = 0;
				for (SuitPiece piece : SuitPiece.values()) {
					boolean drawn = !platform.shown(piece).isEmpty(), worn = !tony.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).isEmpty();
					if (!drawn && !worn) none++;
					if (drawn && worn) two++;
				}
				return new int[] {none, two};
			});
			missing += seen[0];
			twice += seen[1];
			if (beat() > 0) ctx.runOnClient(mc -> clock.look(mc.level.getGameTime(), ((com.mcumod.phases.stark.platform.SuitPlatformBlockEntity) mc.level.getBlockEntity(PLATFORM)).sequence().ticks()));
			if (i++ % 20 == 0) shot("t_" + name + "_" + (100 + i));
			pause(1);
		}
		check("no piece vanishes nor is seen twice (" + missing + ", " + twice + " in " + i + " ticks)", i > 100 && missing == 0 && twice == 0);
		signal((host ? "tony" : "steve") + "_clock_" + name, clock.least + " " + clock.most);
		await((host ? "steve" : "tony") + "_clock_" + name);
		String[] theirs = read((host ? "steve" : "tony") + "_clock_" + name).split(" ");
		double apart = Math.max(Math.abs(clock.most - Double.parseDouble(theirs[0])), Math.abs(Double.parseDouble(theirs[1]) - clock.least));
		check("both see it at the same moment, " + apart + " ticks apart at most, " + clock.count + " times out of " + i, clock.count >= i / 5 && apart <= 8 + Rough.leap()); // no clock is better than its line
	}

	private static final net.minecraft.core.BlockPos PLATFORM = new net.minecraft.core.BlockPos(60, -61, 0);

	/** Pieces that are in the platform, as far as this game knows; -1 without any platform. */
	private int racked() {
		return ctx.computeOnClient(mc -> {
			if (mc.level == null || !(mc.level.getBlockEntity(PLATFORM) instanceof com.mcumod.phases.stark.platform.DresserBlockEntity platform)) return -1;
			int n = 0;
			for (SuitPiece piece : SuitPiece.values()) if (!platform.piece(piece).isEmpty()) n++;
			return n;
		});
	}

	/** Where its clock is, 0 at rest. */
	private int beat() {
		return ctx.computeOnClient(mc -> mc.level != null && mc.level.getBlockEntity(PLATFORM) instanceof com.mcumod.phases.stark.platform.SuitPlatformBlockEntity platform && platform.sequence().isRunning() ? Math.max(1, platform.sequence().ticks()) : 0);
	}

	/** On the server: in the platform, on Tony, and the fewest and the most pieces since the beginning. */
	private int[] rack(String name) {
		pause(20);
		String report = name + "_" + reports++;
		server("platform " + report);
		await(report);
		return java.util.Arrays.stream(read(report).split(" ")).mapToInt(Integer::parseInt).toArray();
	}

	/** The stones of the monolith: the same ones at the same height for both, and they come down for both once somebody puts the light out. */
	private void rocks() {
		quiet();
		round("rocks", null, null);
		if (host) {
			server("execute in minecraft:overworld run place feature mcu:dark_monolith 60 -60 60");
			server("gamemode spectator @a");
			place(TONY, "minecraft:overworld", "60.5 -30 38.5 0 10");
			place(STEVE, "minecraft:overworld", "84.5 -30 60.5 90 10");
		}
		check("the stones are there for both", until(200, () -> adrift() != null));
		if (adrift() == null) throw new AssertionError("no stone around the monolith");
		meet("stones");
		String who = host ? "tony" : "steve", other = host ? "steve" : "tony";
		net.minecraft.core.BlockPos heart = adrift();
		String mine = ctx.computeOnClient(mc -> heart.toShortString() + " " + ((AetherLightBlockEntity) mc.level.getBlockEntity(heart)).stones().toString().hashCode());
		signal(who + "_held", mine);
		await(other + "_held");
		check("the same stones in both games: " + mine, mine.equals(read(other + "_held")));
		// The time of the world in each game, read over the same two seconds: compared where both looked at the same moment.
		List<long[]> times = new java.util.ArrayList<>();
		for (int i = 0; i < 40; i++) {
			times.add(ctx.computeOnClient(mc -> new long[] {System.currentTimeMillis(), mc.level.getGameTime()}));
			ctx.waitTicks(1);
		}
		signal(who + "_when", times.stream().map(one -> one[0] + ":" + one[1]).collect(java.util.stream.Collectors.joining(" ")));
		await(other + "_when");
		List<long[]> theirs = java.util.Arrays.stream(read(other + "_when").split(" ")).map(one -> new long[] {Long.parseLong(one.split(":")[0]), Long.parseLong(one.split(":")[1])}).toList();
		long[] gaps = times.stream().flatMapToLong(one -> theirs.stream().filter(it -> Math.abs(it[0] - one[0]) <= 50).mapToLong(it -> Math.abs(it[1] - one[1]))).sorted().toArray();
		long apart = gaps.length == 0 ? 999 : gaps[gaps.length / 2];
		check("at the same height, " + apart + " ticks apart", apart <= 8);
		shot("r_stones");
		meet("seen");
		if (host) server("setblock " + heart.getX() + " " + heart.getY() + " " + heart.getZ() + " minecraft:air destroy");
		check("they fall in both games", until(100, () -> falling() > 0));
		shot("r_fall");
		check("and are on the ground at the end", until(400, () -> falling() == 0) && adrift() == null);
		meet("end");
		if (!host) leave();
	}

	/** The base of HYDRA: one alarm for both, that either of them ends; one man to free, and what he gives is given once, even to two who come at the same time. */
	private void hydraBase() {
		quiet();
		round("hydrabase", null, null);
		if (host) {
			server("difficulty normal");
			server("execute in minecraft:overworld run fill 26 -41 26 94 -41 94 minecraft:grass_block");
			server("execute in minecraft:overworld run place feature mcu:hydra_base 60 -40 60");
			server("gamemode spectator @a");
			place(TONY, "minecraft:overworld", "60.5 -30 60.5 0 10");
			place(STEVE, "minecraft:overworld", "62.5 -30 60.5 90 10");
		}
		check("the base is there for both", until(300, () -> bunker() != null));
		Bunker base = bunker();
		if (base == null) throw new AssertionError("no base of HYDRA");
		check("and the man in his cell", until(200, () -> captives() == 1));
		meet("base");
		String who = host ? "tony" : "steve", other = host ? "steve" : "tony";
		// Where the lamp of the tower points at a given moment of the world: the same for both, since nobody is told.
		String aims = ctx.computeOnClient(mc -> {
			var lamp = (com.mcumod.phases.story.world.SearchlightBlockEntity) mc.level.getBlockEntity(base.light());
			return java.util.stream.IntStream.range(0, 8).mapToObj(i -> lamp.aim(i * 80L, 0).toString()).collect(java.util.stream.Collectors.joining(" "));
		});
		signal(who + "_aims", aims);
		await(other + "_aims");
		check("the lamp of the tower looks at the same place in both games", aims.equals(read(other + "_aims")) && aims.length() > 20);
		if (host) {
			// Nobody to shoot at them: this is about the two of them.
			server("kill @e[type=mcu:hydra_rifleman]");
			server("kill @e[type=mcu:hydra_heavy]");
			server("kill @e[type=mcu:hydra_officer]");
			// They have cells on them, like the one who is to be freed.
			server("kill @e[type=item]");
			server("gamemode creative @a");
			server("hydrabase raise");
		}
		check("the alarm turns for both", until(200, () -> red(base) > 5));
		shot("y_alarm");
		meet("rings");
		if (host) stand(TONY, base, -8, -2, 5, -10, -0.5, 7);
		if (host) stand(STEVE, base, -8, -2, 7, -10, -0.5, 7);
		pause(20);
		meet("at_the_box");
		if (!host) tap(Keys.USE);
		check("Steve ends it for both", until(200, () -> red(base) == 0));
		meet("silence");

		int cell = ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e instanceof com.mcumod.phases.story.entity.Prisoner) for (int z : new int[] {-3, 1, 5}) if (base.at(-9, -10, z).distanceTo(e.position()) < 1.6) return z;
			return 99;
		});
		check("the same cell in both games, " + cell, cell != 99);
		if (host) {
			// The door stands open, and neither of them is in it.
			net.minecraft.core.BlockPos lever = base.block(-6, -9, cell + 1);
			server("setblock " + base.block(-7, -10, cell).getX() + " " + base.block(-7, -10, cell).getY() + " " + base.block(-7, -10, cell).getZ() + " minecraft:air");
			server("setblock " + lever.getX() + " " + lever.getY() + " " + lever.getZ() + " minecraft:air");
			stand(TONY, base, -10, -10, cell, -9, -8.9, cell);
			stand(STEVE, base, -9, -10, cell + 1, -9, -8.9, cell);
		}
		pause(20);
		shot("y_prisoner");
		meet("to_the_cell");
		tap(Keys.USE);
		check("he is free for both", until(200, () -> ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e instanceof com.mcumod.phases.story.entity.Prisoner) return e.position().distanceTo(base.at(-9, -10, cell)) > 1.5;
			return true;
		})));
		meet("freed");
		tap(Keys.USE);
		pause(20);
		int mine = ctx.computeOnClient(mc -> mc.player.getInventory().countItem(com.mcumod.phases.story.item.StoryItems.TESSERACT_CELL));
		signal(who + "_got", mine + "");
		await(other + "_got");
		int lying = ctx.computeOnClient(mc -> {
			int seen = 0;
			for (Entity e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.item.ItemEntity item && item.getItem().is(com.mcumod.phases.story.item.StoryItems.TESSERACT_CELL)) seen += item.getItem().getCount();
			return seen;
		});
		int got = mine + Integer.parseInt(read(other + "_got"));
		check("two cells for the two of them, not four: " + got + " and " + lying + " on the ground", got + lying == 2);
		meet("end");
		if (!host) leave();
	}

	private void stand(String who, Bunker base, double x, double y, double z, double atX, double atY, double atZ) {
		Vec3 from = base.at(x, y, z), to = base.at(atX, atY, atZ);
		facing(who, from, to);
	}

	private Bunker bunker() {
		return ctx.computeOnClient(mc -> mc.level == null ? null : Bunker.near(mc.level, new net.minecraft.core.BlockPos(60, -40, 60)));
	}

	private int captives() {
		return ctx.computeOnClient(mc -> {
			int seen = 0;
			for (Entity e : mc.level.entitiesForRendering()) if (e instanceof com.mcumod.phases.story.entity.Prisoner) seen++;
			return seen;
		});
	}

	/** Lamps of the alarm that turn, as this game sees them. */
	private int red(Bunker base) {
		return ctx.computeOnClient(mc -> (int) net.minecraft.core.BlockPos.betweenClosedStream(base.radio().offset(-32, 0, -32), base.radio().offset(32, 22, 32))
				.filter(pos -> mc.level.getBlockState(pos).is(com.mcumod.phases.story.world.HydraBlocks.ALARM_LAMP) && mc.level.getBlockState(pos).getValue(com.mcumod.phases.story.world.AlarmBlock.LIT)).count());
	}

	/** The light that holds the stones, as this game knows it, once it knows which; null without any. */
	private net.minecraft.core.BlockPos adrift() {
		return ctx.computeOnClient(mc -> {
			if (mc.level == null) return null;
			for (int cx = 2; cx <= 5; cx++) for (int cz = 2; cz <= 5; cz++) {
				if (!(mc.level.getChunk(cx, cz, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false) instanceof net.minecraft.world.level.chunk.LevelChunk chunk)) continue;
				for (var one : chunk.getBlockEntities().values()) if (one instanceof AetherLightBlockEntity heart && !heart.stones().isEmpty()) return heart.getBlockPos();
			}
			return null;
		});
	}

	private int falling() {
		return ctx.computeOnClient(mc -> {
			int seen = 0;
			for (Entity e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.item.FallingBlockEntity) seen++;
			return seen;
		});
	}

	/** Tony has a suit made and Steve looks on: the same pieces, the same moment. The line is not his, and it goes on without him or Tony. */
	private void line() {
		quiet();
		round("line", null, null);
		if (host) {
			server("line put");
			place(TONY, "minecraft:overworld", "59.5 -60 4.0 180 25");
			place(STEVE, "minecraft:overworld", "61.4 -60 4.0 180 25");
		}
		check("the line is there for both", until(80, () -> makes() != null));
		pause(20);
		meet("shown");
		if (!host) {
			tap(Keys.USE);
			check("Steve is told whose it is: " + told(), until(40, () -> told().contains("Tony")) && ctx.computeOnClient(mc -> mc.gui.screen() == null));
		}
		meet("refused");
		if (host) {
			tap(Keys.USE);
			check("Tony's opens", until(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.jarvis.LineScreen)));
			String name = ctx.computeOnClient(mc -> com.mcumod.assistant.Suits.name("mark3").getString());
			press(name);
			pause(15);
			shot("l_screen");
			press("Make");
		}
		check("it starts, for both", until(100, () -> makes().sequence().isRunning() && makes().suit().equals("mark3")));
		if (host) ctx.runOnClient(mc -> mc.setScreenAndShow(null));
		together("boots", 300);
		check("the boots stand there, for both", until(200, () -> standing() == 1));
		meet("boots");

		if (!host) {
			leave();
			signal("line_gone", "");
			await("line_two");
			connect();
			check("back, Steve sees what was made without him", until(100, () -> makes() != null && standing() == 2 && makes().sequence().isRunning()));
		} else {
			await("line_gone");
			server("line hurry");
			check("a piece more without him", until(500, () -> standing() == 2));
			signal("line_two", "");
		}
		meet("again");
		together("torso", 100);
		if (host) {
			// Nobody of the house is there any more: it goes on.
			leave();
			signal("line_alone", "");
			await("line_seen");
			connect();
		} else {
			await("line_alone");
			server("line hurry");
			check("it goes on without Tony", until(500, () -> standing() == 3));
			signal("line_seen", "");
		}
		meet("back");
		if (host) server("line hurry");
		check("the helmet begins", until(200, () -> makes() != null && standing() >= 3));
		if (host) {
			pause(20);
			server("line hurry");
		}
		check("the suit is whole and the line at rest, for both", until(500, () -> makes().hasAll() && !makes().sequence().isRunning()));
		shot("l_done");
		meet("done");
		if (host) {
			place(TONY, "minecraft:overworld", "62.4 -60 4.0 180 25");
			pause(15);
			tap(Keys.USE);
		}
		check("he takes it: the stand is empty for both", until(60, () -> standing() == 0));
		if (host) {
			pause(10);
			server("line line_end");
			await("line_end");
			String[] now = read("line_end").split(" ");
			check("once, whatever happened: " + String.join(" ", now), now[0].equals("4") && now[1].equals(now[2]));
		}
		meet("end");
		if (!host) leave();
	}

	private com.mcumod.phases.stark.line.ProductionLineBlockEntity makes() {
		return ctx.computeOnClient(mc -> mc.level != null && mc.level.getBlockEntity(new net.minecraft.core.BlockPos(60, -60, 0)) instanceof com.mcumod.phases.stark.line.ProductionLineBlockEntity line ? line : null);
	}

	private int standing() {
		return ctx.computeOnClient(mc -> {
			int n = 0;
			if (mc.level != null && mc.level.getBlockEntity(new net.minecraft.core.BlockPos(60, -60, 0)) instanceof com.mcumod.phases.stark.line.ProductionLineBlockEntity line) for (SuitPiece piece : SuitPiece.values()) if (!line.piece(piece).isEmpty()) n++;
			return n;
		});
	}

	/**
	 * When something began, told by the clock of the world and by its own. After the server has stood still, a game hears of the one and of the other a
	 * second apart at most: until both have been set right, what they tell together is about the server and not about what is looked at.
	 */
	private static final class Began {
		private double least = Double.MAX_VALUE, most = -Double.MAX_VALUE, world = Double.NaN, own = Double.NaN;
		private int count, leapt;

		void look(double worldNow, double ownNow) {
			if (Math.abs(worldNow - world - (ownNow - own)) > 1 + Rough.leap()) leapt = 40;
			world = worldNow;
			own = ownNow;
			if (leapt > 0) {
				leapt--;
				return;
			}
			count++;
			least = Math.min(least, worldNow - ownNow);
			most = Math.max(most, worldNow - ownNow);
		}
	}

	/** Both games are at the same moment of the same piece, all along. */
	private void together(String name, int ticks) {
		Began began = new Began();
		for (int i = 0; i < ticks; i++) {
			ctx.runOnClient(mc -> {
				var line = (com.mcumod.phases.stark.line.ProductionLineBlockEntity) mc.level.getBlockEntity(new net.minecraft.core.BlockPos(60, -60, 0));
				began.look(mc.level.getGameTime(), line.sequence().ticks() + (double) line.sequence().piece().ordinal() * com.mcumod.core.suit.LineSequence.TICKS);
			});
			if (i % 60 == 30) shot("l_" + name + "_" + (100 + i));
			pause(1);
		}
		signal((host ? "tony" : "steve") + "_line_" + name, began.least + " " + began.most);
		await((host ? "steve" : "tony") + "_line_" + name);
		String[] theirs = read((host ? "steve" : "tony") + "_line_" + name).split(" ");
		double apart = Math.max(Math.abs(began.most - Double.parseDouble(theirs[0])), Math.abs(Double.parseDouble(theirs[1]) - began.least));
		check("the " + name + ": both see it at the same moment, " + apart + " ticks apart at most, " + began.count + " times out of " + ticks, began.count >= ticks / 5 && apart <= 8 + Rough.leap());
	}

	/** A button of the screen that is open, with the real cursor. */
	private void press(String text) {
		double[] spot = ctx.computeOnClient(mc -> mc.gui.screen() == null ? null : mc.gui.screen().children().stream().filter(one -> one instanceof net.minecraft.client.gui.components.AbstractWidget widget && widget.getMessage().getString().equals(text))
				.map(one -> (net.minecraft.client.gui.components.AbstractWidget) one).map(one -> new double[] {(one.getX() + one.getWidth() / 2.0) * mc.getWindow().getGuiScale(), (one.getY() + one.getHeight() / 2.0) * mc.getWindow().getGuiScale()}).findFirst().orElse(null));
		check("there is \"" + text + "\"", spot != null);
		if (spot == null) return;
		ctx.getInput().setCursorPos(spot[0], spot[1]);
		pause(1);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		pause(1);
	}

	/** Tony sends a suit that closes on Steve, who uses it, leaves it, and cannot keep it. */
	/** What the server says of a suit that is given: worn, given to him, standing his, standing Tony's, in the station, path, experience, path for good, housings, stones, charge. */
	private int[] given(String name) {
		name = (host ? "tony_" : "steve_") + "gift_" + name;
		server("gift " + name);
		await(name);
		return java.util.Arrays.stream(read(name).trim().split(" ")).mapToInt(Integer::parseInt).toArray();
	}

	/** Tony, looking at Steve, holds the key and clicks on that suit. */
	private void offers(String suit) {
		ctx.getInput().holdKey(Keys.SLOT_5);
		java.util.function.IntSupplier at = () -> ctx.computeOnClient(mc -> {
			var view = com.mcumod.client.hud.SuitWheel.view();
			if (view != null) for (int i = 0; i < view.suits().size(); i++) if (view.suits().get(i).suit().equals(suit)) return i;
			return -1;
		});
		check("the wheel shows the " + suit, until(60, () -> at.getAsInt() >= 0 && ctx.computeOnClient(mc -> com.mcumod.client.hud.Wheel.isOpen())));
		int count = ctx.computeOnClient(mc -> com.mcumod.client.hud.SuitWheel.view() == null ? 1 : com.mcumod.client.hud.SuitWheel.view().suits().size());
		double turn = at.getAsInt() * 2 * Math.PI / count, far = 50 * ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		for (int i = 0; i < 3 && ctx.computeOnClient(mc -> com.mcumod.client.hud.Wheel.pointed()) != at.getAsInt(); i++) { // the first move of a game is not heard
			ctx.getInput().moveCursor(Math.sin(turn) * far, -Math.cos(turn) * far);
			pause(3);
		}
		check("it points at the " + suit, ctx.computeOnClient(mc -> com.mcumod.client.hud.Wheel.pointed()) == at.getAsInt());
		shot("gift_wheel_" + suit);
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		pause(2);
		release(Keys.SLOT_5);
		pause(10);
	}

	private void answers(boolean yes) {
		ctx.runOnClient(mc -> mc.getConnection().sendCommand("mcu gift " + (yes ? "accept" : "refuse")));
		pause(15);
	}

	private void faceToFace() {
		if (!host) return;
		place(TONY, "minecraft:overworld", "63.5 -60 2.5 180 8"); // beside the station, not in front of it
		place(STEVE, "minecraft:overworld", "63.5 -60 -1 0 8");
	}

	/** What the server says: health of Steve in hundredths, his x and z, the size of Tony in hundredths, and the health Steve may have. */
	private int[] stones(String what) {
		String name = (host ? "tony_" : "steve_") + "stones_" + what;
		server("stones " + name);
		await(name);
		meet(what + "_read"); // nothing changes before both know
		return java.util.Arrays.stream(read(name).trim().split(" ")).mapToInt(Integer::parseInt).toArray();
	}

	/** Tony with that stone, Steve before him; then that key. */
	private void stoneRound(String name, String stone, KeyMapping key, int after) {
		if (host) server("stones wear " + stone);
		place(TONY, "minecraft:overworld", "60.5 -60 -2.5 180 0");
		place(STEVE, "minecraft:overworld", "60.5 -60 -6.5 0 0");
		pause(20);
		meet(name + "_ready");
		if (host) tap(key);
		pause(after);
		meet(name + "_done");
	}

	/** What the stones do to another player: nothing where players may not fight, half of it where they may, and nobody is sent out of a base. */
	private void stones() {
		quiet();
		round("stones", "none", "none");
		if (host) server("gamerule pvp false");
		stoneRound("calm", "POWER", Keys.SLOT_5, 15);
		int[] now = stones("calm");
		check("where players may not fight, the impact does nothing to him: " + java.util.Arrays.toString(now), now[0] == now[4] && now[2] >= -7);
		stoneRound("calm_exile", "SPACE", Keys.ULTIMATE, 15);
		now = stones("calm_exile");
		check("nor can he be sent away: " + java.util.Arrays.toString(now), now[1] >= 60 && now[1] <= 61 && now[2] >= -7);

		stoneRound("calm_shards", "REALITY", Keys.PRIMARY, 50);
		now = stones("calm_shards");
		check("no shard goes after him: " + java.util.Arrays.toString(now), now[0] == now[4]);
		stoneRound("calm_slow", "TIME", Keys.PRIMARY, 10);
		now = stones("calm_slow");
		check("nor is he slowed: " + java.util.Arrays.toString(now), now[5] == 0);
		stoneRound("calm_bond", "SOUL", Keys.SLOT_5, 10);
		if (host) server("damage Tony 10 minecraft:magic");
		pause(5);
		now = stones("calm_bond");
		check("nor bound to anybody: " + java.util.Arrays.toString(now), now[0] == now[4] && now[6] <= 1100);

		if (host) server("gamerule pvp true");
		stoneRound("shards", "REALITY", Keys.PRIMARY, 50);
		now = stones("shards");
		check("where they may, five shards at half strength: " + java.util.Arrays.toString(now), now[4] - now[0] > 900 && now[4] - now[0] <= 1250);
		stoneRound("slow", "TIME", Keys.PRIMARY, 10);
		now = stones("slow");
		check("slowed, half as long as a monster: " + java.util.Arrays.toString(now), now[5] > 40 && now[5] <= 80);
		stoneRound("bond", "SOUL", Keys.SLOT_5, 10);
		if (host) server("damage Tony 10 minecraft:magic");
		pause(5);
		now = stones("bond");
		check("bound, a quarter of the blow reaches him and half stays: " + java.util.Arrays.toString(now), Math.abs(now[4] - now[0] - 250) < 80 && Math.abs(now[6] - 1500) < 80);
		stoneRound("impact", "POWER", Keys.SLOT_5, 15);
		now = stones("impact");
		check("where they may, he takes half of it: " + java.util.Arrays.toString(now), now[4] - now[0] > 200 && now[4] - now[0] <= 800);
		check("and is thrown back", now[2] < -8);
		stoneRound("giant", "POWER", Keys.ULTIMATE, 30);
		check("both see Tony three times larger", ctx.computeOnClient(mc -> mc.level.players().stream().filter(p -> p.getGameProfile().name().equals("Tony")).anyMatch(p -> Math.abs(p.getScale() - 3) < 0.01 && p.getBbHeight() > 5)));
		shot("stones_giant");
		meet("giant_seen");
		if (host) server("item replace entity Tony weapon.mainhand with air");
		check("without the gauntlet he is himself again", until(60, () -> ctx.computeOnClient(mc -> mc.level.players().stream().filter(p -> p.getGameProfile().name().equals("Tony")).allMatch(p -> p.getScale() == 1))));
		meet("giant_gone");

		if (host) server("stones dome on");
		stoneRound("base", "SPACE", Keys.ULTIMATE, 15);
		now = stones("base");
		check("nobody is sent out of a base: " + java.util.Arrays.toString(now), now[1] >= 60 && now[1] <= 61 && now[2] >= -7 && now[3] == 100);
		if (host) server("stones dome off");
		stoneRound("exile", "SPACE", Keys.ULTIMATE, 25);
		now = stones("exile");
		double far = Math.hypot(now[1] - 60.5, now[2] + 6.5);
		check("outside of it, a hundred blocks away (" + far + "), unhurt", far > 97 && far < 103 && now[0] == now[4]);
		meet("end");
		if (!host) leave();
	}

	/** Tony gives a suit to Steve, who has no path at all. */
	private void gift() {
		quiet();
		round("gift", null, null);
		if (host) server("gift put");
		faceToFace();
		pause(30);
		meet("put");
		int[] now = given("before");
		check("to begin with he has nothing, and the suit is in the station: " + java.util.Arrays.toString(now), now[0] == 0 && now[5] == 0 && now[4] == 1);
		if (host) offers("mark46");
		meet("asked_once");
		if (!host) {
			pause(10);
			shot("gift_asked");
			answers(false);
		}
		meet("refused");
		now = given("refused");
		check("refused, nothing has moved: " + java.util.Arrays.toString(now), now[4] == 1 && now[2] + now[3] == 0);
		if (host) offers("mark46");
		meet("asked_twice");
		if (!host) answers(true);
		meet("accepted");
		now = given("accepted");
		check("accepted, it is his and no longer Tony's: " + java.util.Arrays.toString(now), now[4] == 0 && now[2] == 1 && now[3] == 0);
		check("without a path, for now", now[5] == 0);
		pause(100); // it comes up to him
		if (host) server("execute as Steve at @s anchored eyes facing entity @e[type=mcu:suit_sentry,limit=1,sort=nearest] eyes run tp @s ~ ~ ~ ~ ~");
		pause(15);
		meet("faces_it");
		if (!host) tap(Keys.USE);
		pause(80);
		meet("in_it");
		now = given("in");
		check("he is in it, and it is given to him: " + java.util.Arrays.toString(now), now[0] == 4 && now[1] == 4 && now[2] == 0);
		check("it works without the path being his", now[5] == 1 && now[7] == 0);
		shot("gift_in_it");
		if (!host) {
			float full = ctx.computeOnClient(mc -> com.mcumod.core.abilities.PlayerCaster.resources(mc.player).get(com.mcumod.core.abilities.ResourceType.ARC_ENERGY));
			tap(Keys.PRIMARY);
			check("it fires (" + full + ")", until(20, () -> ctx.computeOnClient(mc -> com.mcumod.core.abilities.PlayerCaster.resources(mc.player).get(com.mcumod.core.abilities.ResourceType.ARC_ENERGY)) < full));
			check("he may fly", until(40, () -> ctx.computeOnClient(mc -> mc.player.getAbilities().mayfly)));
			check("there is no tree for it", ctx.computeOnClient(mc -> com.mcumod.core.progression.HeroPowers.isGiven(mc.player)));
			pause(60);
			tap(Keys.SLOT_5);
			pause(80);
		}
		meet("out_of_it");
		now = given("out");
		check("out of it, it stands there, still his: " + java.util.Arrays.toString(now), now[0] == 0 && now[2] == 1 && now[3] == 0);
		check("and he has neither path nor experience", now[5] == 0 && now[6] == 0);

		// One of nanites, with a stone in it, that goes in its housing.
		if (host) server("gift nano");
		faceToFace();
		pause(30);
		meet("nano");
		if (host) offers("mark85");
		meet("nano_asked");
		if (!host) answers(true);
		meet("nano_accepted");
		now = given("nano");
		check("the housing is his, the stone is not: " + java.util.Arrays.toString(now), now[8] == 100 && now[9] == 1);
		if (!host) {
			int slot = ctx.computeOnClient(mc -> {
				for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).getItem() instanceof com.mcumod.phases.phase2.item.SuitCarrierItem) return i;
				return -1;
			});
			check("in his bar", slot >= 0);
			if (slot >= 0) tap(Keys.bar(slot + 1));
			if (host) return;
			server("execute as Steve at @s run tp @s ~ ~ ~ 90 -40"); // at nobody
			pause(10);
			tap(Keys.USE);
			pause(80);
		}
		meet("nano_on");
		now = given("nano_on");
		check("it forms on him, without a reactor in his chest: " + java.util.Arrays.toString(now), now[0] == 4 && now[5] == 1 && now[7] == 0);
		shot("gift_nano");
		meet("end");
		if (!host) leave();
	}

	private void guard() {
		quiet();
		round("guard", null, "none");
		if (host) {
			server("guard put");
			place(TONY, "minecraft:overworld", "66.5 -60 5.5 130 5");
			place(STEVE, "minecraft:overworld", "61.5 -60 1.5 180 0");
			server("summon minecraft:husk 61.5 -60 -12.5 {NoAI:1b,PersistenceRequired:1b}");
		}
		check("the station and its suit are there for both", until(80, () -> parked() == 4));
		pause(20);
		meet("put");

		if (host) {
			String said = ask("put steve in the mark 46");
			check("told so: " + said, said != null && said.contains("close"));
			check("Steve is seen in it", until(300, this::steveIn));
			signal("he_is_in", "");
			shot("g_steve_in_it");
		} else {
			check("it closes on Steve", until(300, () -> lentTo() == 4));
			pause(10);
			shot("g_inside");
			await("he_is_in");
		}
		meet("in");
		if (!host) {
			int[] before = lent("before");
			tap(Keys.PRIMARY);
			pause(20);
			int[] after = lent("after");
			check("it fires on its own battery, " + (before[6] - after[6]) + " FE", after[6] < before[6] - 400);
			check("he may fly", until(20, () -> ctx.computeOnClient(mc -> mc.player.getAbilities().mayfly)));
			tap(Keys.JUMP);
			tap(Keys.JUMP);
			keep(Keys.JUMP, 40);
			release(Keys.JUMP);
			pause(30); // still going up for a while
			check("in the air, " + (int) (me().y + 60) + " blocks up", me().y > -56 && agrees(STEVE));
			signal("steve_flies", "");
			shot("g_flies");
			await("tony_saw_him_fly");
			// By hand, out of the armour slots, then to the ground.
			ctx.runOnClient(mc -> {
				for (int slot = 5; slot <= 8; slot++) {
					mc.gameMode.handleContainerInput(mc.player.inventoryMenu.containerId, slot, 1, net.minecraft.world.inventory.ContainerInput.THROW, mc.player);
					mc.gameMode.handleContainerInput(mc.player.inventoryMenu.containerId, slot, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, mc.player);
				}
			});
			pause(20);
			check("he cannot take it off by hand: " + java.util.Arrays.toString(after = lent("kept")), after[5] == 8 && lentTo() == 4);
			String said = ask("send the mark 46 back to its station");
			check("nor send it anywhere: " + said, lent("still")[5] == 8);
			place(STEVE, "minecraft:overworld", "61.5 -50 1.5 180 0"); // high enough to be hurt, and live
			pause(10);
			tap(Keys.SLOT_5);
			check("out of it", until(40, () -> lentTo() == 0));
			shot("g_out");
			signal("steve_left_it", "");
		} else {
			await("steve_flies");
			check("Steve is seen up there", until(40, () -> where(Level.OVERWORLD, STEVE) instanceof Vec3 at && at.y > -56));
			shot("g_steve_flies");
			signal("tony_saw_him_fly", "");
			await("steve_left_it");
			check("the suit is seen next to him", until(40, () -> suits() == 1));
			check("Steve is not in it any more", until(20, () -> !steveIn()));
			shot("g_it_goes");
			check("then it is home", until(400, () -> parked() == 4 && suits() == 0));
			shot("g_home");
		}
		meet("left");
		if (!host) {
			boolean down = until(200, () -> ctx.computeOnClient(mc -> mc.player.onGround()));
			check("down again, and with nothing to protect him the ground hurt, " + bar()[0], down && until(20, () -> bar()[0] < bar()[1]) && bar()[0] > 0);
			server("heal");
		}
		int[] now = lent("end1" + (host ? "t" : "s"));
		check("in its station, nothing on Steve but his own: " + java.util.Arrays.toString(now), now[0] == 8 && now[2] == 0 && now[5] == 0 && now[7] == 0 && now[8] == 1);

		// Gone from the game with it on.
		meet("again");
		if (host) {
			ask("put steve in the mark 46");
			check("again", until(300, this::steveIn));
			signal("quit", "");
			await("steve_quit");
			check("Steve gone, it goes home alone", until(500, () -> parked() == 4));
			signal("it_is_home", "");
		} else {
			await("quit");
			until(100, () -> lentTo() == 4);
			leave();
			signal("steve_quit", "");
			await("it_is_home");
			connect();
			check("back without it", lentTo() == 0);
			now = lent("back");
			check("and in his own armour: " + java.util.Arrays.toString(now), now[0] == 8 && now[5] == 0 && now[8] == 1);
		}
		meet("back");

		// Dead in it.
		if (host) {
			server("gamerule immediate_respawn true");
			ask("put steve in the mark 46");
			check("once more", until(300, this::steveIn));
			server("kill Steve");
			check("dead, it goes home", until(500, () -> parked() == 4));
		}
		meet("dead");
		now = lent("end2" + (host ? "t" : "s"));
		check("never two, never none, at any tick: " + java.util.Arrays.toString(now), now[0] == 8 && now[1] == 0 && now[2] == 0 && now[3] == 8 && now[4] == 8 && now[7] == 0);

		// Against a player: only on an order, two shots, and never at its own master.
		if (!host) until(100, () -> ctx.computeOnClient(mc -> mc.player.isAlive()));
		if (host) {
			server("gamerule pvp true");
			place(TONY, "minecraft:overworld", "66.5 -60 5.5 130 5");
			place(STEVE, "minecraft:overworld", "61.5 -60 1.5 180 0");
			server("heal");
			server("effect give Steve minecraft:resistance 60 3 true");
			pause(30);
			String said = ask("protect steve");
			check("it is to escort him: " + said, said != null && said.contains("watch over"));
			check("it is there", until(300, () -> suits() == 1));
			pause(60);
			server("damage Steve 1 minecraft:player_attack by Tony");
			pause(100);
			check("struck by its master, it does not strike back: " + bar()[0], bar()[0] == bar()[1] && suits() == 1);
		}
		meet("escorted");
		if (host) {
			server("heal");
			server("effect give Steve minecraft:resistance 60 3 true");
			pause(10);
			signal("sent_after_steve", "");
			ask("attack steve");
			check("then it goes home by itself", until(700, () -> parked() == 4));
		} else {
			await("sent_after_steve");
			int hits = 0;
			float life = bar()[0];
			for (int i = 0; i < 300; i++) {
				tick();
				float left = bar()[0];
				if (left < life - 0.01f) hits++;
				life = left;
			}
			check("two shots at him at most: " + hits, hits == 1 || hits == 2);
		}
		meet("end");
		if (!host) leave();
	}

	/** The reactor in the suit of Tony as Steve sees it, then two suits lent to Steve: one runs out, the other has a reactor. */
	private void reactor() {
		quiet();
		round("reactor", null, null);
		if (host) {
			place(TONY, "minecraft:overworld", "61.5 -60 1.5 180 0");
			place(STEVE, "minecraft:overworld", "61.9 -60 -1.2 9 2");
		}
		pause(30);
		for (String which : new String[]{"NEW_ELEMENT", "PALLADIUM", "none"}) {
			if (host) server("reactor tony " + which);
			check(which + " is what " + (host ? "Tony has on" : "Steve sees on Tony"), until(80, () -> which.equals(onTony())));
			check("both agree on the path of Tony", until(40, () -> ctx.computeOnClient(mc -> mc.level.players().stream().filter(p -> p.getGameProfile().name().equals(TONY)).allMatch(p -> com.mcumod.core.progression.HeroPowers.has(p, "iron_man") == !which.equals("none")))));
			pause(60); // the suit closes first
			if (!host) shot("r_seen_by_steve_" + which.toLowerCase(java.util.Locale.ROOT));
			meet("seen_" + which);
		}

		int[] lasted = new int[2];
		for (int i = 0; i < 2; i++) {
			if (host) {
				place(TONY, "minecraft:overworld", "66.5 -60 5.5 130 5");
				place(STEVE, "minecraft:overworld", "61.5 -60 1.5 180 0");
				server("reactor lend " + (i == 0 ? "none" : "NEW_ELEMENT"));
				pause(40);
				ask("put steve in the mark 46");
				check("Steve is seen in it", until(300, this::steveIn));
				signal("in_" + i, "");
			} else {
				await("in_" + i);
				check("it closes on Steve", until(100, () -> lentTo() == 4));
				check("without giving him the path", ctx.computeOnClient(mc -> !com.mcumod.core.progression.HeroPowers.has(mc.player, "iron_man")));
				server("reactor charge 400");
				while (lasted[i] < (i == 0 ? 600 : lasted[0] + 200) && lentTo() == 4) {
					tick();
					lasted[i]++;
				}
				shot("r_lent_" + i);
			}
			meet("lasted_" + i);
			if (host && i == 0) check("out of power, he is out of it", until(40, () -> !steveIn()));
			if (host && i == 1) check("with a reactor he is still in it", steveIn());
			meet("looked_" + i);
		}
		if (!host) check("two FE a tick: " + lasted[0] + " ticks for 400 without a reactor; with one still going after " + lasted[1], lasted[0] > 100 && lasted[0] < 400 && lasted[1] == lasted[0] + 200);
		meet("end");
		if (!host) leave();
	}

	/** Whiplash comes for Tony, and Steve is there: both see him and both can hurt him, but what he tears off is for Tony alone. */
	private void rivalry() {
		quiet();
		round("rival", "iron_man", "soldier");
		if (host) {
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 0");
			place(STEVE, "minecraft:overworld", "60.5 -60 18.5 180 0");
			server("effect give @a minecraft:resistance infinite 3 true");
			check("whole to begin with", until(60, () -> bare() == 0));
			server("kill @e[type=minecraft:item]"); // the only thing on the ground will be what he tears off
			server("execute as Tony at Tony run mcu rivals call whiplash");
		}
		check("he comes, for both", until(400, () -> whiplash() > 0));
		pause(10);
		shot("a_he_comes");
		meet("come");
		float whole = whiplash();
		if (host) check("what Steve does to him, Tony sees", until(300, () -> whiplash() < whole));
		else {
			for (int i = 0; i < 8 && whiplash() >= whole; i++) { // nothing gets to him while he makes his entrance
				server("damage @e[type=mcu:whiplash,limit=1] 30 minecraft:player_attack by Steve");
				until(25, () -> whiplash() < whole);
			}
			check("Steve can hurt him too", whiplash() < whole);
		}
		meet("struck");
		if (host) check("he goes for Tony, whoever strikes him, and tears a piece off", until(900, () -> bare() == 1));
		meet("torn");
		if (host) server("kill @e[type=mcu:whiplash]");
		check("gone, for both", until(100, () -> whiplash() == 0));
		check("it lies there, for both", until(60, () -> pieces() == 1));
		if (host) {
			place(TONY, "minecraft:overworld", "90.5 -60 0.5 180 0");
			server("execute at @e[type=minecraft:item,limit=1] run tp Steve ~ ~ ~");
		}
		pause(60); // on purpose: long enough to pick anything up
		if (!host) {
			check("Steve stands on it", ctx.computeOnClient(mc -> {
				for (var e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.item.ItemEntity lies && lies.distanceTo(mc.player) < 1) return true;
				return false;
			}));
			check("and does not get it", pieces() == 1);
			shot("b_not_for_him");
		}
		meet("not_his");
		if (host) {
			server("execute at @e[type=minecraft:item,limit=1] run tp Tony ~ ~ ~");
			check("Tony does", until(100, () -> ctx.computeOnClient(mc -> mc.player.getInventory().getNonEquipmentItems().stream().anyMatch(s -> s.getItem() instanceof com.mcumod.phases.phase1.item.MarkSuitPieceItem))));
		}
		meet("end");
		if (!host) leave();
	}

	/** Life of Whiplash as this player's game has it, none when he is not there. */
	private float whiplash() {
		return ctx.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e instanceof com.mcumod.phases.rival.Whiplash him && him.isAlive()) return him.getHealth();
			return 0f;
		});
	}

	/** Places of a suit where this player wears nothing. */
	private int bare() {
		return ctx.computeOnClient(mc -> (int) java.util.stream.Stream.of(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET)
				.filter(slot -> mc.player.getItemBySlot(slot).isEmpty()).count());
	}

	/** Those of suits on the ground around. */
	private int pieces() {
		return ctx.computeOnClient(mc -> {
			int n = 0;
			for (var e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.item.ItemEntity lies && lies.getItem().getItem() instanceof com.mcumod.phases.phase1.item.MarkSuitPieceItem) n++;
			return n;
		});
	}

	/** Tony with an arm of metal, then with wings: what Steve sees of them, what a guard is worth, and somebody who falls. */
	private void winter() {
		quiet();
		round("arm", "winter", "soldier");
		if (host) {
			server("gamerule natural_health_regeneration false");
			server("gamerule pvp true");
			place(STEVE, "minecraft:overworld", "61.4 -60 -1.7 20 4");
		}
		BooleanSupplier arm = () -> ctx.computeOnClient(mc -> com.mcumod.phases.winter.MetalArm.shows(host ? mc.player : other(mc)));
		check("an arm of metal, for both", until(60, arm));
		check("and only on him", ctx.computeOnClient(mc -> !com.mcumod.phases.winter.MetalArm.shows(host ? other(mc) : mc.player)));
		pause(15);
		if (!host) shot("a_arm");
		meet("arm_seen");

		if (host) {
			server("heal");
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 0");
			place(STEVE, "minecraft:overworld", "60.5 -60 -1.9 0 0");
			pause(20);
		}
		meet("face_to_face");
		if (!host) {
			ctx.getInput().holdKey(Keys.USE);
			check("a shield is up", until(60, () -> ctx.computeOnClient(mc -> mc.player.isBlocking())));
			pause(10);
		}
		meet("guarded");
		if (host) tap(Keys.PRIMARY);
		else {
			check("the fist breaks the guard", until(60, () -> ctx.computeOnClient(mc -> !mc.player.isBlocking() && mc.player.getCooldowns().isOnCooldown(mc.player.getMainHandItem()))));
			ctx.getInput().releaseKey(Keys.USE);
			pause(5); // on purpose: the whole of the blow
			check("half as hard as for a creature (" + bar()[0] + " of " + bar()[1] + ")", bar()[1] - bar()[0] > 4 && bar()[1] - bar()[0] < 9);
		}
		meet("broken");

		if (host) tap(com.mcumod.gametest.Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6));
		check("gone in the smoke, for both", until(60, () -> ctx.computeOnClient(mc -> com.mcumod.phases.phase2.ability.AgentAbilities.isHidden(host ? mc.player : other(mc)))));
		if (!host) {
			ctx.waitTicks(4);
			shot("b_smoke");
		}
		check("and back", until(260, () -> ctx.computeOnClient(mc -> !com.mcumod.phases.phase2.ability.AgentAbilities.isHidden(host ? mc.player : other(mc)))));
		meet("smoked");

		// Wings.
		round("wings", "falcon", "none");
		if (host) server("gamerule pvp false");
		BooleanSupplier open = () -> ctx.computeOnClient(mc -> com.mcumod.phases.falcon.FalconFlight.glides(host ? mc.player : other(mc)));
		check("wings on his back, for both", until(60, () -> ctx.computeOnClient(mc -> com.mcumod.phases.falcon.FalconFlight.wears(host ? mc.player : other(mc)))));
		if (!host) shot("c_folded");
		meet("folded");
		if (host) {
			place(TONY, "minecraft:overworld", "60.5 -20 9.5 180 -5");
			spread(open);
		}
		check("open, for both", until(80, open));
		if (!host) shot("d_open");
		meet("opened");

		// A friend falls from very high.
		if (host) {
			place(TONY, "minecraft:overworld", "60.5 180 40.5 180 0");
			spread(open);
			check("up there", open.getAsBoolean());
			place(STEVE, "minecraft:overworld", "60.5 210 -5.5 0 30");
			server("gamerule fall_damage true");
			server("rescue");
			check("caught", until(200, () -> ctx.computeOnClient(mc -> mc.player != null && mc.player.isVehicle())));
			pause(5);
			shot("e_caught");
			seenFrom(net.minecraft.client.CameraType.THIRD_PERSON_BACK, "f_caught_seen");
		} else {
			check("somebody has him", until(200, () -> ctx.computeOnClient(mc -> mc.player.isPassenger() && mc.player.getVehicle() == other(mc))));
			pause(5);
			shot("e_caught");
			seenFrom(net.minecraft.client.CameraType.THIRD_PERSON_BACK, "f_caught_seen");
		}
		meet("carried");
		if (host) ctx.runOnClient(mc -> mc.player.setXRot(35));
		check("down on the ground, both", until(900, () -> ctx.computeOnClient(mc -> mc.player.onGround() && !mc.player.isPassenger() && !mc.player.isVehicle())));
		pause(20); // on purpose: a fall would show by then
		check("without a scratch (" + bar()[0] + ")", bar()[0] == bar()[1]);
		meet("end");
		if (!host) leave();
	}

	private void seenFrom(net.minecraft.client.CameraType camera, String name) {
		ctx.runOnClient(mc -> mc.options.setCameraType(camera));
		ctx.waitTicks(3);
		shot(name);
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
	}

	/** Already in the air: one jump opens the wings, once the server has let go of whoever it has just moved. */
	private void spread(BooleanSupplier open) {
		for (int i = 0; i < 8 && !until(8, open); i++) ctx.getInput().holdKeyFor(Keys.JUMP, 2);
	}

	/** The reactor in the chestplate of Tony, as this player's game has it. */
	private String onTony() {
		return ctx.computeOnClient(mc -> mc.level.players().stream().filter(p -> p.getGameProfile().name().equals(TONY)).findFirst()
				.map(com.mcumod.core.progression.ArcReactor::inSuit).map(Enum::name).orElse("none"));
	}

	/** Tony has four arms more than Steve: whom they seize and throw, how high they carry him, what they stop, and how he leaves from up there. */
	private void octopus() {
		quiet();
		round("arms", "octopus", "none");
		if (host) {
			server("gamerule natural_health_regeneration false");
			server("gamerule pvp true");
		}
		check(host ? "his path is open" : "the arms of the other one are seen", until(40, () -> ctx.computeOnClient(mc -> com.mcumod.phases.octopus.OctopusArms.isPowered(host ? mc.player : other(mc)))));
		if (!host) shot("a_arms");
		meet("arms_seen");

		// Nobody's enemy is nobody to seize.
		if (host) {
			tap(Keys.SECONDARY);
			pause(20);
			signal("spared", "");
		} else {
			double highest = -60;
			for (int i = 0; i < 25; i++) {
				tick();
				highest = Math.max(highest, me().y);
			}
			await("spared");
			check("a friend is not seized", highest < -59.9 && bar()[0] == bar()[1]);
		}
		meet("then_foes");
		if (host) {
			for (String order : new String[]{"team add one", "team add two", "team join one Tony", "team join two Steve"}) server(order);
			pause(20);
		}
		meet("foes");

		// Seized for a second and a half, unhurt.
		if (host) {
			tap(Keys.SECONDARY);
			check("the other one is seen in the air", until(40, () -> otherY() > -59.6));
			pause(8);
			shot("b_seized");
			check("and down again", until(80, () -> otherY() < -59.9));
			server("low low");
			await("low");
			double low = Double.parseDouble(read("low"));
			check("held half a block off the ground, " + low + " at the lowest", low > 0.4 && low < 0.7);
		} else {
			check("seized", until(60, () -> me().y > -59.6));
			int held = 0;
			for (; held < 90 && me().y > -59.8; held++) {
				tick();
				if (held == 12) shot("b_seized");
			}
			check("let go after " + held + " ticks, unhurt", held > 15 && held < 60 && bar()[0] == bar()[1]);
		}
		meet("let_go");

		// Seized again, and thrown.
		if (host) {
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 0");
			place(STEVE, "minecraft:overworld", "60.5 -60 -4.5 0 0");
			pause(25);
			server("hangs hanging");
			tap(Keys.SECONDARY);
			// A claw only holds him for a second and a half: a slow game would see him up there when he is already down again.
			check("he hangs from a claw", until(60, () -> Files.exists(file("hanging"))));
			tap(Keys.SECONDARY);
			check("he is seen flying away", until(60, () -> ctx.computeOnClient(mc -> other(mc) != null && other(mc).getZ() < -8)));
			shot("c_thrown");
		} else {
			check("thrown far", until(200, () -> me().z < -8));
			check("and that hurts (" + bar()[0] + ")", until(60, () -> bar()[0] < bar()[1]) && bar()[0] > 10);
		}
		meet("thrown");

		// Up, for longer than a server lets anybody float.
		if (host) {
			server("heal");
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 0");
			place(STEVE, "minecraft:overworld", "64.5 -60 -9.5 25 -12");
			pause(20);
			for (int i = 0; i < 2; i++) tap(Keys.JUMP);
			keep(Keys.JUMP, 90);
			release(Keys.JUMP);
			check("carried 16 blocks up, at " + me().y, me().y > -44.5);
			signal("up", "");
			await("seen_up");
			ctx.getInput().holdKey(Keys.FORWARD);
			pause(50);
			ctx.getInput().releaseKey(Keys.FORWARD);
			pause(170); // on purpose: a fall out of the world would show by then
			check("still there, still connected, at " + me().y, ctx.computeOnClient(mc -> mc.player != null) && me().y > -45);
			check("the server agrees", agrees(TONY));
			signal("walked", "");
		} else {
			await("up");
			check("he is seen up there, at " + otherY(), until(40, () -> otherY() > -44.6));
			check("on four claws", until(60, () -> claws() == 4));
			shot("d_carried");
			signal("seen_up", "");
			int fewest = 4;
			double jolt = 0, last = otherY();
			for (int i = 0; i < 60; i++) {
				tick();
				fewest = Math.min(fewest, claws());
				jolt = Math.max(jolt, Math.abs(otherY() - last));
				last = otherY();
				if (i == 30) shot("d_carried_walking");
			}
			check("he walks up there without a jolt (" + jolt + "), " + fewest + " claws at least on the ground", jolt < 0.3 && fewest >= 1);
			await("walked");
		}
		meet("up_there");

		// A blow a claw takes a third of, then the guard.
		if (host) {
			for (int i = 0; i < 2; i++) tap(Keys.JUMP);
			check("down again unhurt", until(200, () -> ctx.computeOnClient(mc -> mc.player.onGround())) && bar()[0] == bar()[1]);
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 0");
			place(STEVE, "minecraft:overworld", "60.5 -60 -1.8 0 5");
			pause(20);
			lost(); // whatever it was before
			signal("strike", "");
			server("damage Tony 6 minecraft:player_attack by Steve");
			boolean felt = until(40, () -> bar()[0] < bar()[1]);
			float blow = lost();
			check("a third off a blow: " + blow, felt && Math.abs(blow - 4) < 0.1);
			await("seen_parry");
			server("heal");
			pause(20);
			server("damage Tony 6 minecraft:player_explosion by Steve");
			felt = until(40, () -> bar()[0] < bar()[1]);
			blow = lost();
			check("nothing off a blast, which is no blow: " + blow, felt && blow > 3.9);
			pause(15);
			server("heal");
			ctx.getInput().holdKey(Reserve.key(ctx, ActionSlot.SLOT_6));
			pause(15);
			check("his guard is up", until(40, () -> ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(McuAttachments.CHANNEL, com.mcumod.core.attachment.ChannelState.NONE).ability().equals(com.mcumod.phases.octopus.Octopus.GUARD.toString()))));
			signal("guards", "");
			server("damage Tony 6 minecraft:player_attack by Steve");
			pause(20); // on purpose: a blow that got through would show by then
			blow = lost();
			check("nothing through the guard: " + bar()[0] + ", " + blow + " lost", bar()[0] == bar()[1] && blow == 0);
			await("seen_guard");
			ctx.getInput().releaseKey(Reserve.last(ActionSlot.SLOT_6));
		} else {
			await("strike");
			check("a claw is seen in the way", until(40, () -> arms(com.mcumod.phases.octopus.ArmMode.REACH) == 1));
			shot("e_parry");
			signal("seen_parry", "");
			await("guards");
			check("two arms are seen crossed", until(40, () -> arms(com.mcumod.phases.octopus.ArmMode.CROSS) == 2));
			shot("e_guard");
			pause(25);
			signal("seen_guard", "");
		}
		meet("stopped");

		// Folded away and brought out again, before the eyes of the other one.
		if (host) {
			pause(10);
			tap(Keys.UTILITY);
			await("seen_in");
			tap(Keys.PRIMARY);
			check("a blow brings his arms out", until(60, () -> armsOut(true) == 1f));
		} else {
			check("his arms are seen going in", until(60, () -> armsOut(false) < 1f));
			shot("f_going_in");
			check("nothing of them shows any more", until(60, () -> armsOut(false) == 0f));
			shot("f_stowed");
			signal("seen_in", "");
			check("until he strikes", until(60, () -> armsOut(false) == 1f));
		}
		meet("folded");

		// Gone from up there, and back.
		if (host) {
			pause(10);
			for (int i = 0; i < 2; i++) tap(Keys.JUMP);
			keep(Keys.JUMP, 90);
			release(Keys.JUMP);
			check("up again, at " + me().y, me().y > -44.5);
			leave();
			signal("tony_quit", "");
			await("seen_gone");
			connect();
			check("back, it does not hurt (" + bar()[0] + ")", until(300, () -> ctx.computeOnClient(mc -> mc.player.onGround())) && bar()[0] == bar()[1]);
		} else {
			await("tony_quit");
			check("he is gone", until(200, () -> players(here()) == 1));
			signal("seen_gone", "");
		}
		meet("over");
		if (!host) leave();
	}

	/** What blows have taken from Tony since the last time, as the server has it: his arms mend him, a heart every four seconds, and his bar alone would say less. */
	private float lost() {
		String report = "lost_" + reports++;
		server("lost " + report);
		await(report);
		return Float.parseFloat(read(report));
	}

	/** How much of the arms is out of the harness, as it is drawn here: mine, or those of the other one. */
	private float armsOut(boolean mine) {
		return ctx.computeOnClient(mc -> com.mcumod.client.render.octopus.ArmsView.out(mine ? mc.player : other(mc)));
	}

	private double otherY() {
		return ctx.computeOnClient(mc -> other(mc) == null ? Double.NaN : other(mc).getY());
	}

	/** Claws of the other one that hold the ground, as they are drawn. */
	private int claws() {
		return ctx.computeOnClient(mc -> {
			int n = 0;
			for (int i = 0; i < com.mcumod.phases.octopus.ArmChain.ARMS; i++) if (other(mc) != null && com.mcumod.client.render.octopus.ArmsView.isPlanted(other(mc), i)) n++;
			return n;
		});
	}

	/** Arms of the other one that do that. */
	private int arms(com.mcumod.phases.octopus.ArmMode mode) {
		return ctx.computeOnClient(mc -> {
			var state = other(mc) == null ? null : other(mc).getAttached(com.mcumod.phases.octopus.OctopusArms.STATE);
			int n = 0;
			for (int i = 0; state != null && i < com.mcumod.phases.octopus.ArmChain.ARMS; i++) if (state.arm(i).mode() == mode) n++;
			return n;
		});
	}

	/** The suits of Tony come next to Steve: friend, then foe; and Tony leaves the game with eight of them out. */
	private void legion() {
		quiet();
		round("legion", null, null);
		if (host) {
			server("legion put");
			server("gamerule natural_health_regeneration false");
			server("gamerule pvp true");
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 5");
			place(STEVE, "minecraft:overworld", "62.5 -60 -5.5 180 5");
			for (int i = 0; i < 3; i++) server("summon minecraft:husk " + (57.5 + 3 * i) + " -60 -13.5 {NoAI:1b,PersistenceRequired:1b}");
		}
		pause(40);
		meet("put");

		// Steve is in the middle of it.
		if (host) tap(Reserve.key(ctx, ActionSlot.SLOT_8));
		check("four suits are seen", until(300, () -> suits() == 4));
		pause(20);
		shot("l_four");
		check("the husks die", until(400, () -> beyond(Level.OVERWORLD, EntityTypes.HUSK) == 0));
		check("nothing for Steve: " + bar()[0], bar()[0] == bar()[1]);
		meet("fought");

		// Of one team, a blow is not answered.
		if (host) {
			for (String order : new String[]{"team add ours", "team join ours Tony", "team join ours Steve"}) server(order);
			pause(5);
			float life = health();
			server("damage Tony 1 minecraft:player_attack by Steve");
			check("he is struck by a friend", until(40, () -> health() < life));
		}
		pause(80);
		if (!host) check("an ally is spared: " + bar()[0], bar()[0] == bar()[1]);
		meet("spared");
		if (host) {
			server("team remove ours");
			pause(110); // that blow is forgotten
		}
		meet("no_team");

		// Then it is: by one of them, twice, at half strength.
		if (host) {
			server("damage Tony 1 minecraft:player_attack by Steve");
			signal("struck", "");
			pause(200);
		} else {
			await("struck");
			int hits = 0;
			float life = bar()[0], worst = 0;
			for (int i = 0; i < 200; i++) {
				tick();
				float left = bar()[0];
				if (left < life - 0.01f) {
					hits++;
					worst = Math.max(worst, life - left);
				}
				life = left;
			}
			check("whoever strikes their owner is shot at, twice at most (" + hits + "), " + worst + " each", hits >= 1 && hits <= 2 && worst <= 3.51f);
		}
		meet("answered");

		if (host) {
			server("heal");
			pause(5);
			ctx.getInput().holdKey(Keys.SNEAK);
			pause(3);
			tap(Keys.ULTIMATE);
			release(Keys.SNEAK);
		}
		check("eight suits are seen", until(400, () -> suits() == 8));
		pause(30);
		shot("l_eight");
		meet("eight");

		// Tony is gone: the server goes on without him.
		if (host) {
			leave();
			signal("tony_quit", "");
			await("all_home");
			connect();
			pause(40);
			check("back, nobody is out", suits() == 0);
		} else {
			await("tony_quit");
			check("Tony gone, all of them leave", until(700, () -> suits() == 0));
			shot("l_gone");
			until(400, () -> legionNow()[3] == 8);
			int[] now = legionNow();
			check("all in their stations: " + java.util.Arrays.toString(now), now[3] == 8);
			signal("all_home", "");
		}
		meet("back");
		int[] now = legionNow();
		check("never two, never none, at any tick: " + java.util.Arrays.toString(now), now[0] == 64 && now[1] == 64 && now[2] == 64);
		meet("end");
		if (!host) leave();
	}

	/** The last branches between two players: the hunted one is told, guards and webs know a friend, and nothing is left of whoever goes. */
	private void branches() {
		quiet();
		round("hunters", null, null);
		if (host) {
			server("gamerule pvp true");
			server("gamerule natural_health_regeneration false");
			server("branch Tony panther panther_hunter");
			server("branch Steve panther protector_king");
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 5");
			place(STEVE, "minecraft:overworld", "60.5 -60 -9.5 0 5");
		}
		pause(50);
		meet("panthers");
		if (host) {
			tap(Reserve.key(ctx, ActionSlot.SLOT_6));
			check("the hunter has them for prey", until(60, () -> prey() != 0));
			shot("b_prey");
		} else {
			check("the hunted one is told: " + told(), until(60, () -> !told().isEmpty() && told().equals(net.minecraft.network.chat.Component.translatable("message.mcu.hunted").getString())));
			check("but sees no prey of his own, nor that of the other one", prey() == 0 && ctx.computeOnClient(mc -> mc.level.players().stream().noneMatch(p -> p != mc.player && p.hasAttached(com.mcumod.core.attachment.McuAttachments.PREY))));
			shot("b_hunted");
		}
		meet("hunted");
		float life = health();
		if (!host) tap(Keys.SLOT_5);
		check("two guards are seen", until(60, () -> guards() == 2));
		if (host) server("damage Steve 1 minecraft:player_attack by Tony");
		pause(80);
		shot("b_guards");
		if (host) check("guards strike no player", health() >= life);
		meet("guarded");
		if (host) {
			await("steve_quit");
			check("their king gone, so are they", until(100, () -> guards() == 0));
			check("and the hunt is over", until(100, () -> prey() == 0));
			signal("nobody_left", "");
		} else {
			leave();
			signal("steve_quit", "");
			await("nobody_left");
			connect();
		}
		meet("steve_is_back");
		pause(20); // on purpose: the time they would take to come
		check("and nobody waits for him", guards() == 0);

		// Two of them on the same way, each with a web.
		round("weavers", null, null);
		if (host) {
			server("branch Tony spider spider_weaver");
			server("branch Steve spider spider_weaver");
			server("fill 57 -60 -20 57 -56 -4 minecraft:stone_bricks");
			server("fill 64 -60 -20 64 -56 -4 minecraft:stone_bricks");
			server("team add ours");
			server("team join ours Tony");
			server("team join ours Steve");
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 11");
			place(STEVE, "minecraft:overworld", "60.5 -60 -19 0 12");
		}
		pause(50);
		meet("walls");
		tap(Keys.SLOT_5);
		check("both webs are seen", until(60, () -> webs() == 2));
		pause(16);
		shot("b_webs");
		meet("webs");
		if (!host) {
			ctx.getInput().holdKey(Keys.FORWARD);
			boolean held = false;
			for (int i = 0; i < 160 && z() < -6; i++) {
				tick();
				held |= wrapped();
			}
			release(Keys.FORWARD);
			check("an ally walks through (" + z() + ")", !held && z() >= -6);
		}
		meet("ally");
		if (host) {
			server("team remove ours");
			place(STEVE, "minecraft:overworld", "60.5 -60 -19 0 12");
		}
		pause(30);
		meet("no_team_any_more");
		if (!host) {
			ctx.getInput().holdKey(Keys.FORWARD);
			check("an enemy does not", until(160, this::wrapped));
			release(Keys.FORWARD);
			check("but for his own (" + z() + ")", z() < -4 && webs() == 2);
			shot("b_caught");
			signal("caught", "");
		} else {
			await("caught");
			shot("b_caught");
			server("branch Tony ant_man infinitesimal");
		}
		check("the web of whoever changes hero is gone, the other one is not", until(100, () -> webs() == 1));
		meet("one_web");

		// Feet first at the other one, off a web.
		if (host) {
			server("branch Steve spider spider_acrobat");
			server("fill 57 -60 -20 57 -56 -4 minecraft:air");
			server("fill 64 -60 -20 64 -56 -4 minecraft:air");
			server("fill 58 -36 -20 63 -34 -20 minecraft:stone_bricks");
			place(TONY, "minecraft:overworld", "60.5 -60 -23.5 0 0");
			place(STEVE, "minecraft:overworld", "60.5 -60 0.5 180 -35");
		}
		pause(60);
		pendingHealth = health();
		meet("web_and_kick");
		if (host) {
			// He is lifted up there, falls, swings and lets go first, each of them in his own time.
			boolean[] kicked = {false};
			until(6000, () -> (kicked[0] |= health() < pendingHealth) || Files.exists(file("steve_let_go")));
			check("the kick finds another player (" + pendingHealth + " -> " + health() + ")", kicked[0] || until(60, () -> health() < pendingHealth));
			shot("b_kicked");
			signal("kicked", "");
		} else {
			place(STEVE, "minecraft:overworld", "60.5 -54 0.5 180 -35");
			until(40, () -> ctx.computeOnClient(mc -> mc.player.getY()) > -57);
			ctx.getInput().holdKey(Keys.FORWARD);
			ctx.getInput().holdKey(Keys.UTILITY);
			for (int i = 0; i < 60 && z() > -11.5; i++) tick();
			double pace = ctx.computeOnClient(mc -> mc.player.getDeltaMovement().length());
			release(Keys.UTILITY);
			release(Keys.FORWARD);
			McuMod.LOGGER.info("[check] note: lets go at {}, {} blocks a tick", me(), pace);
			signal("steve_let_go", "");
			await("kicked");
			pause(40);
			check("he lands on this side of them, where the server has him (" + z() + ")", z() > -23.5 && agreeSoon(STEVE));
		}
		meet("kick_done");
		if (host) server("fill 58 -36 -20 63 -34 -20 minecraft:air");

		// Through the other one.
		if (host) {
			server("branch Steve ant_man colossus");
			// A slime between them would be the one he goes through, and a big one leaves smaller ones.
			for (int i = 0; i < 3; i++) {
				server("kill @e[type=!minecraft:player]");
				pause(25);
			}
			place(TONY, "minecraft:overworld", "60.5 -60 0.5 180 5");
			place(STEVE, "minecraft:overworld", "60.5 -60 -4.5 0 0");
		}
		pause(60);
		pendingHealth = health();
		meet("through");
		if (host) {
			tap(Reserve.key(ctx, ActionSlot.SLOT_6));
			check("he goes through another player (" + z() + ")", until(60, () -> z() < -5));
			// The other one still pushes him a little: asked again until he rests. Two games that did not agree never would.
			boolean agreed = false;
			for (int i = 0; i < 5 && !agreed; i++) {
				pause(15);
				agreed = agrees(TONY);
			}
			check("where the server has him", agreed);
			check("back to his size", ctx.computeOnClient(mc -> Math.abs(mc.player.getScale() - 1) < 0.01));
		} else {
			hurt("and it hurts", true);
			check("the other one is seen behind", until(60, () -> ctx.computeOnClient(mc -> mc.level.players().stream().anyMatch(p -> p != mc.player && p.getZ() < -5))));
			shot("b_behind");
		}
		meet("end");
		if (!host) leave();
	}

	private int prey() {
		return ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(com.mcumod.core.attachment.McuAttachments.PREY, 0));
	}

	private boolean wrapped() {
		return ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(com.mcumod.core.attachment.McuAttachments.WEBBED, 0L) > mc.level.getGameTime());
	}

	private double z() {
		return ctx.computeOnClient(mc -> mc.player.getZ());
	}

	private int guards() {
		return beyond(Level.OVERWORLD, com.mcumod.phases.wakanda.entity.WakandaEntities.SPEAR_GUARD) + beyond(Level.OVERWORLD, com.mcumod.phases.wakanda.entity.WakandaEntities.SHIELD_GUARD);
	}

	private int webs() {
		return beyond(Level.OVERWORLD, com.mcumod.phases.phase3.entity.Phase3Entities.WEB_TRAP);
	}

	private int[] legionNow() {
		pause(20);
		String report = "legion_" + (host ? "t" : "s") + reports++;
		server("legion " + report);
		await(report);
		return java.util.Arrays.stream(read(report).split(" ")).mapToInt(Integer::parseInt).toArray();
	}

	/** What the assistant answers to that. */
	private String ask(String sentence) {
		return answer(sentence, mc -> mc.getConnection().sendCommand("jarvis " + sentence));
	}

	/** The same, out of the microphone. */
	private String hear(String sentence) {
		return answer(sentence, mc -> com.mcumod.client.assistant.AssistantClient.heard(sentence, null));
	}

	private String answer(String sentence, java.util.function.Consumer<net.minecraft.client.Minecraft> say) {
		ctx.runOnClient(mc -> {
			com.mcumod.client.assistant.AssistantHud.clear();
			com.mcumod.client.assistant.AssistantHud.last();
			say.accept(mc);
		});
		String[] said = {null};
		until(60, () -> (said[0] = ctx.computeOnClient(mc -> com.mcumod.client.assistant.AssistantHud.last())) != null);
		McuMod.LOGGER.info("[jarvis] \"{}\" -> {}", sentence, said[0]);
		return said[0];
	}

	/** Pieces of somebody else's suit on this player. */
	private int lentTo() {
		return ctx.computeOnClient(mc -> mc.player == null ? 0 : worn(mc.player));
	}

	private static int worn(Player player) {
		int n = 0;
		for (com.mcumod.core.suit.SuitPiece piece : com.mcumod.core.suit.SuitPiece.values())
			if (player.getItemBySlot(com.mcumod.phases.phase1.block.ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof com.mcumod.phases.phase1.item.MarkSuitPieceItem) n++;
		return n;
	}

	private boolean steveIn() {
		return ctx.computeOnClient(mc -> mc.level.players().stream().anyMatch(p -> p.getGameProfile().name().equals(STEVE) && worn(p) == 4));
	}

	private int suits() {
		return beyond(Level.OVERWORLD, com.mcumod.phases.phase2.entity.Phase2Entities.SUIT_SENTRY);
	}

	/** As for the suit in its station; then what Steve wears of it, its charge, what he gained, and his own armour. */
	private int[] lent(String name) {
		pause(20);
		String report = "guard_" + name + "_" + reports++;
		server("guard " + report);
		await(report);
		return java.util.Arrays.stream(read(report).split(" ")).mapToInt(Integer::parseInt).toArray();
	}

	/** Pieces in the station, as this player sees them. */
	private int parked() {
		return ctx.computeOnClient(mc -> {
			int n = 0;
			if (mc.level != null && mc.level.getBlockEntity(new net.minecraft.core.BlockPos(60, -60, -4)) instanceof com.mcumod.phases.stark.station.SuitStationBlockEntity station)
				for (com.mcumod.core.suit.SuitPiece piece : com.mcumod.core.suit.SuitPiece.values()) if (!station.piece(piece).isEmpty()) n++;
			return n;
		});
	}

	/** What the server has of it, a second from now: see its order. More often would be spam. */
	private int[] suit(String name) {
		pause(20);
		String report = name + "_" + reports++;
		server("station " + report);
		await(report);
		return java.util.Arrays.stream(read(report).split(" ")).mapToInt(Integer::parseInt).toArray();
	}

	private String told() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = net.minecraft.client.gui.Hud.class.getDeclaredField("overlayMessageString");
				field.setAccessible(true);
				return field.get(mc.gui.hud) instanceof net.minecraft.network.chat.Component text ? text.getString() : "";
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	/** Leaving wounded in a suit, and coming back just as wounded. */
	private void lifeBars() {
		quiet();
		if (host) server("gamerule natural_health_regeneration false");
		for (int left : new int[]{23, 9}) {
			round("health" + left, "mark10", "mark10");
			check("both have what the Mark X lends", until(60, () -> bar()[1] == 29));
			meet("wound" + left);
			if (host) server("mcutest health Steve " + left);
			if (!host) {
				check("Steve has " + left + " left", until(60, () -> bar()[0] == left));
				pause(15);
				leave();
				connect();
				check("back with as much (" + left + ")", until(60, () -> bar()[1] == 29 && bar()[0] == left));
				pause(15);
				check("and it stays so: " + bar()[0], bar()[0] == left);
			}
			meet("told" + left);
		}
		if (!host) leave();
	}

	private int ghosts() {
		return ctx.computeOnClient(mc -> (int) mc.level.players().stream().filter(com.mcumod.core.dimension.Ghosts::isGhost).count());
	}

	private void leave() {
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.network.chat.Component.literal("bye")));
		check("left cleanly", until(100, () -> ctx.computeOnClient(mc -> mc.level == null) && !known(Level.NETHER)));
	}

	/** Sent together at the next tick: a server throws out whoever sends too many commands. */
	private void server(String what) {
		orders.add(what);
	}

	/**
	 * Once this player stands where the server sent them, and the server has their word for it: until then it does not listen to their hand. As long as
	 * the land is not there they sink into it, and it puts them back again and again; so it is asked until it has nothing more to put right.
	 */
	private boolean arrived() {
		int[] times = {0};
		return until(100, () -> {
			String report = (host ? "tony" : "steve") + "_arrived_" + reports++;
			server("arrived " + report + " " + (host ? "Tony" : "Steve"));
			await(report);
			times[0] = read(report).trim().equals("yes") && ctx.computeOnClient(mc -> mc.player.onGround()) ? times[0] + 1 : 0;
			return times[0] == 5;
		});
	}

	/** Tony is put there by the server, and his own game has heard of it. */
	private void sent(String where) {
		place(TONY, "minecraft:overworld", where);
		String[] to = where.split(" ");
		check("Tony is where he is sent, " + where, until(100, () -> me().distanceTo(new Vec3(Double.parseDouble(to[0]), Double.parseDouble(to[1]), Double.parseDouble(to[2]))) < 0.5));
	}

	private void place(String player, String dimension, String where) {
		server("execute in " + dimension + " run tp " + player + " " + where);
	}

	/** Compares where the server has this player with where their own game has them. */
	private boolean agrees(String name) {
		String report = (host ? "tony" : "steve") + "_where_" + reports++;
		server("where " + report);
		await(report);
		Vec3 me = me();
		String mine = ctx.computeOnClient(mc -> mc.level.dimension().identifier().toString());
		for (String line : read(report).split("\n")) {
			String[] w = line.trim().split(" ");
			if (!w[0].equals(name)) continue;
			double off = me.distanceTo(new Vec3(Double.parseDouble(w[2]), Double.parseDouble(w[3]), Double.parseDouble(w[4])));
			McuMod.LOGGER.info("[duo] server: {}, client: {} {}", line.trim(), mine, me);
			return w[1].equals(mine) && off < 0.05;
		}
		return false;
	}

	/** Asked again until they do. An order counts for twenty ticks, and the server throws out whoever has ten of them on their account: no faster than that. */
	private boolean agreeSoon(String name) {
		for (int i = 0; i < 9; i++) {
			if (agrees(name)) return true;
			pause(20);
		}
		return agrees(name);
	}

	// ------------------------------------------------------------------ time and steps

	/** The test client runs as fast as it can; the server does not. */
	private void tick() {
		if (!orders.isEmpty()) {
			String all = "mcutest " + String.join(DuoServer.AND, orders);
			orders.clear();
			ctx.runOnClient(mc -> mc.getConnection().sendCommand(all));
		}
		long now = System.nanoTime();
		if (now < nextTick) {
			try {
				Thread.sleep((nextTick - now) / 1_000_000);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
		nextTick = Math.max(nextTick, System.nanoTime() - 50_000_000) + 50_000_000;
		ctx.waitTicks(1);
	}

	private void pause(int ticks) {
		for (int i = 0; i < ticks; i++) tick();
	}

	private boolean until(int ticks, BooleanSupplier condition) {
		for (int i = 0; i < ticks; i++) {
			if (condition.getAsBoolean()) return true;
			tick();
		}
		return condition.getAsBoolean();
	}

	private void walkTo(ResourceKey<Level> dimension) {
		walk(() -> in(dimension));
	}

	private void walkUntil(Predicate<Vec3> there) {
		walk(() -> there.test(me()));
	}

	private void walk(BooleanSupplier arrived) {
		loading = false;
		held = 0;
		ctx.getInput().holdKey(options -> options.keyUp);
		for (int i = 0; i < 80 && !arrived.getAsBoolean(); i++) {
			tick();
			loading |= !screenless();
			if (ctx.computeOnClient(mc -> PortalCrossing.threshold() != null)) held++;
		}
		pause(3);
		ctx.getInput().releaseKey(options -> options.keyUp);
		loading |= !screenless();
	}

	private void turn(float yaw) {
		ctx.runOnClient(mc -> mc.player.setYRot(yaw));
		pause(2);
	}

	// ------------------------------------------------------------------ what this player's game knows

	private boolean screenless() {
		return ctx.computeOnClient(mc -> mc.gui.screen() == null);
	}

	private Vec3 me() {
		return ctx.computeOnClient(mc -> mc.player.position());
	}

	private boolean in(ResourceKey<Level> dimension) {
		return ctx.computeOnClient(mc -> mc.level != null && mc.level.dimension() == dimension);
	}

	private ResourceKey<Level> here() {
		return ctx.computeOnClient(mc -> mc.level.dimension());
	}

	private static ClientLevel level(Minecraft mc, ResourceKey<Level> dimension) {
		return mc.level != null && mc.level.dimension() == dimension ? mc.level : ForeignWorlds.find(dimension.identifier());
	}

	private int players(ResourceKey<Level> dimension) {
		return beyond(dimension, EntityTypes.PLAYER);
	}

	private int beyond(ResourceKey<Level> dimension, EntityType<?> type) {
		return ctx.computeOnClient(mc -> {
			ClientLevel level = level(mc, dimension);
			int n = 0;
			if (level != null) for (Entity e : level.entitiesForRendering()) if (e.getType() == type) n++;
			return n;
		});
	}

	/** The one put there: the land is another one each time, and a bastion nearby has its own. */
	private boolean piglin() {
		return ctx.computeOnClient(mc -> {
			ClientLevel level = level(mc, Level.NETHER);
			if (level != null) for (Entity e : level.entitiesForRendering()) {
				if (e.getType() == EntityTypes.PIGLIN && e.position().distanceTo(new Vec3(208.5, 80, 37.5)) < 0.1) return true;
			}
			return false;
		});
	}

	private Vec3 where(ResourceKey<Level> dimension, String name) {
		return ctx.computeOnClient(mc -> {
			ClientLevel level = level(mc, dimension);
			if (level != null) {
				for (Entity e : level.entitiesForRendering()) {
					if (e instanceof Player player && player.getGameProfile().name().equals(name)) return e.position();
				}
			}
			return null;
		});
	}

	private boolean known(ResourceKey<Level> dimension) {
		return ctx.computeOnClient(mc -> ForeignWorlds.find(dimension.identifier()) != null);
	}

	private boolean live() {
		return ctx.computeOnClient(mc -> {
			if (mc.level == null) return false;
			for (Entity e : mc.level.entitiesForRendering()) if (e instanceof SlingPortal portal && LivePortals.isLive(portal)) return true;
			return false;
		});
	}

	/** The same, but too late is not the same as never: a computer that has just started the game is slow at first. */
	private void timed(String what, int ticks, java.util.function.BooleanSupplier done) {
		boolean ok = until(ticks, done);
		long start = System.nanoTime();
		boolean late = !ok && until(300, done);
		if (late) McuMod.LOGGER.info("[check] late by {} ms: {} (live {})", (System.nanoTime() - start) / 1_000_000, what, live());
		if (!ok && !late) server("beyond never");
		if (!ok && !late) McuMod.LOGGER.info("[check] never: {} (live {}, piglins seen {})", what, live(), beyond(Level.NETHER, EntityTypes.PIGLIN));
		check(what, ok || late);
	}

	private void check(String what, boolean ok) {
		McuMod.LOGGER.info("[check] {} {}", ok ? "ok" : "FAIL", what);
	}

	private void shot(String name) {
		ctx.takeScreenshot("70" + name);
	}

	// ------------------------------------------------------------------ signals between the games

	private static Path file(String name) {
		return Path.of(System.getenv("MCU_DUO_DIR"), name + ".signal");
	}

	static void signal(String name, String text) {
		try {
			Path draft = Files.writeString(file(name + "_draft"), text);
			Files.move(draft, file(name), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static String read(String name) {
		try {
			return Files.readString(file(name));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private void await(String name) {
		if (!until(6000, () -> Files.exists(file(name)) || Files.exists(file("crashed"))) || !Files.exists(file(name))) throw new AssertionError("The other player never got to: " + name);
	}
}
