package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.MatterView;
import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Costumes;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.ability.NanoMatter;
import com.mcumod.phases.phase3.ability.NanoSharing;
import com.mcumod.phases.phase3.ability.NanoSharing.Need;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.ability.ReactorTaps;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.phase3.space.Vacuum;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The nanites of the Mark 50 and of the Mark 85: two taps on the reactor and they come out, and where they go once there are not
 * enough of them left. Everything is waited for as this player's game sees it, and done with the keys of the actions.
 */
final class NaniteScenes extends HeroScenes {

	private static final List<SuitDefinition> SUITS = List.of(Phase3Suits.MARK_50, Phase3Suits.MARK_85);
	/** Of all the pieces, and how it is called in the pictures. */
	private static final float[] WEAR = {0.35f, 0.65f, 0.95f};
	private static final String[] WORN = {"scratched", "worn", "ruined"};
	private static final Set<SuitPart> LEGS = Set.of(SuitPart.LEGS, SuitPart.BOOTS), RIGHT = Set.of(SuitPart.RIGHT_ARM, SuitPart.RIGHT_GLOVE);

	private SuitDefinition suit = Phase3Suits.MARK_50;

	private NaniteScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		String part = System.getenv().getOrDefault("MCU_PART", "");
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			int ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			NaniteScenes scenes = new NaniteScenes(ctx, sp, ground);
			scenes.command("gamerule spawn_mobs false");
			scenes.command("gamerule keep_inventory true");
			scenes.command("gamerule natural_health_regeneration false");
			scenes.command("time set noon");
			scenes.command("gamemode survival @a");
			if (part.isEmpty() || part.equals("rules")) scenes.rules();
			if (part.isEmpty() || part.equals("look")) scenes.look();
			if (part.equals("films")) scenes.films();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ---------------------------------------------------------------------------------------------- rules

	private void rules() {
		for (SuitDefinition one : SUITS) {
			suit = one;
			taps();
			sharing();
			falls();
		}
		suit = Phase3Suits.MARK_50;
		cutShort();
		withoutThem();
	}

	/** One press, two taps, and nothing comes out before the second one. */
	private void taps() {
		housed(null);
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		check(name() + ": as before, one press", !wears());
		press(ActionSlot.SLOT_5);
		check(name() + ": the hand goes to the reactor", soon(20, () -> tapping() >= 0f));
		check(name() + ": the suit is on already for the server", wears());
		int ticks = 0;
		boolean early = false;
		while (tapping() >= 0f && tapping() < ReactorTaps.SECOND && ticks < 40) {
			early |= spread(SuitPart.TORSO) > 0f;
			ctx.waitTicks(1);
			ticks++;
		}
		check(name() + ": nothing before the second tap", !early && ticks > 0);
		check(name() + ": then they come out of the reactor", soon(4, () -> spread(SuitPart.TORSO) > 0f) && spread(SuitPart.RIGHT_GLOVE) == 0f);
		int more = ticks;
		while (!formed() && more < 100) {
			ctx.waitTicks(1);
			more++;
		}
		check(name() + ": all of it on after " + more + " ticks, no more than half a second later than without them", more <= ReactorTaps.SECOND + NanoSuit.FORM + 3);
		check(name() + ": the hand is back", tapping() < 0f);

		// One part alone comes as it always did.
		rested();
		press(ActionSlot.SLOT_5);
		check(name() + ": put away", soon(80, () -> !wears()));
		housed(null);
		ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
				new com.mcumod.core.network.SuitPartPayload(SuitPart.RIGHT_GLOVE.ordinal(), true)));
		check(name() + ": a gauntlet alone comes at once", soon(20, () -> spread(SuitPart.RIGHT_GLOVE) > 0f) && tapping() < 0f);
	}

	/** Whatever happens meanwhile, the suit is there afterwards as the server has it, and the hand is free. */
	private void cutShort() {
		called();
		command("kill @a");
		check("death: the taps end with it", soon(20, () -> test(p -> !p.isAlive())) && soon(20, () -> tapping() < 0f));
		ctx.runOnClient(mc -> mc.player.respawn());
		check("alive again, with the suit", soon(200, () -> test(ServerPlayer::isAlive) && ctx.computeOnClient(mc -> mc.player.isAlive() && mc.gui.screen() == null)) && backWithoutTaps());

		called();
		command("execute in minecraft:the_nether run tp @a 0.5 128 0.5 180 0");
		check("another world: the suit is whole over there", soon(400, () -> ctx.computeOnClient(mc -> mc.level != null && mc.level.dimension() == Level.NETHER)) && backWithoutTaps());
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 5");
		check("and back here", soon(400, () -> ctx.computeOnClient(mc -> mc.level != null && mc.level.dimension() == Level.OVERWORLD)) && backWithoutTaps());

		called();
		rested();
		press(ActionSlot.SLOT_5);
		check("called again in the middle: all of it on, or all of it away", soon(120, () -> tapping() < 0f && (wears() ? formed() : spread(SuitPart.TORSO) == 0f)));
	}

	/** Whoever comes back with a suit on has called nothing. */
	private boolean backWithoutTaps() {
		boolean[] taps = new boolean[1];
		boolean formed = soon(80, () -> {
			taps[0] |= tapping() >= 0f;
			return formed();
		});
		return formed && !taps[0];
	}

	/** No reactor to tap: it forms as it always did. */
	private void withoutThem() {
		housed(null);
		server(p -> {
			p.setAttached(McuAttachments.ARC_REACTOR, 0);
			dress(p, suit);
		});
		check("without that reactor, they come out at once", soon(20, () -> spread(SuitPart.TORSO) > 0f) && tapping() < 0f);
	}

	/** Each line of the table: more where they serve, less elsewhere, and nothing to see on a suit without wear. */
	private void sharing() {
		worn(0f, 0f);
		check(name() + ": as good as new, not a hole, even with an empty store", whole());
		doing(Need.FLIGHT, () -> check(name() + ": nor in flight", whole()));
		worn(0f, 60f);
		doing(Need.RIGHT_ARM, () -> check(name() + ": nor armed", whole()));

		worn(0.65f, 0f);
		float[] rest = covers();
		check(name() + ": worn, the same everywhere " + told(rest), rest != null && Arrays.stream(boxed(rest)).allMatch(c -> Math.abs(c - rest[0]) < 1e-3f) && rest[0] > 0.3f && rest[0] < 0.7f);
		serves(Need.FLIGHT, rest, Set.of(SuitPart.BOOTS, SuitPart.RIGHT_GLOVE, SuitPart.LEFT_GLOVE));
		serves(Need.FALL, rest, LEGS);
		serves(Need.RIGHT_ARM, rest, RIGHT);
		if (suit == Phase3Suits.MARK_50) serves(Need.RIGHT_SHIELD, rest, Set.of(SuitPart.RIGHT_ARM, SuitPart.RIGHT_GLOVE, SuitPart.TORSO));
		else serves(Need.LEFT_SHIELD, rest, Set.of(SuitPart.LEFT_ARM, SuitPart.LEFT_GLOVE, SuitPart.TORSO));
		serves(Need.SEALED, rest, Set.of(SuitPart.HELMET));

		worn(0.65f, 0f);
		stand();
		rested();
		press(ActionSlot.PRIMARY);
		boolean fired = soon(20, () -> covers()[SuitPart.RIGHT_GLOVE.ordinal()] > rest[0] + 0.1f);
		boolean other = covers()[SuitPart.LEFT_GLOVE.ordinal()] > rest[0] + 0.1f;
		check(name() + ": fired, they go to " + (suit == Phase3Suits.MARK_85 ? "both hands" : "the hand that did"), fired && other == (suit == Phase3Suits.MARK_85));

		// Hops: the ground is never far enough for them to go anywhere.
		stand();
		boolean moved = false;
		ctx.getInput().holdKey(options -> options.keyJump);
		for (int i = 0; i < 60; i++) {
			ctx.waitTicks(1);
			moved |= !still();
		}
		ctx.getInput().releaseKey(options -> options.keyJump);
		check(name() + ": jumping on the spot moves nothing", !moved);

		worn(0.95f, 0f);
		check(name() + ": the helmet and the chest keep a quarter", least(SuitPart.HELMET) && least(SuitPart.TORSO));
		doing(Need.FLIGHT, () -> check(name() + ": in flight too " + told(covers()), least(SuitPart.HELMET) && least(SuitPart.TORSO)));
		check(name() + ": still airtight", test(Vacuum::airtight));
		float ruined = blow();
		worn(0f, 0f);
		float spotless = blow();
		check(String.format(Locale.ROOT, "%s: a hole lets nothing more through (%.2f, %.2f)", name(), spotless, ruined), spotless > 0f && Math.abs(spotless - ruined) < 0.01f);

		worn(0.65f, 100f);
		float[] stocked = covers();
		check(name() + ": the store makes up for some of it", stocked != null && stocked[0] > rest[0]);
		rested();
		press(ActionSlot.SLOT_7);
		check(name() + ": mended, holes close", soon(40, () -> covers() == null || covers()[0] > stocked[0] + 0.05f));
	}

	private void serves(Need need, float[] rest, Set<SuitPart> parts) {
		worn(0.65f, need == Need.FLIGHT || need == Need.FALL || need == Need.SEALED ? 0f : 60f); // a weapon is made of what is in the store
		stand();
		float[] before = covers();
		doing(need, () -> {
			float[] now = covers();
			boolean right = now != null && before != null;
			for (SuitPart part : SuitPart.values()) {
				if (!right) break;
				int i = part.ordinal();
				right = parts.contains(part) ? now[i] > before[i] + 0.1f : now[i] < before[i] - 0.02f || now[i] <= 0.2501f;
			}
			check(name() + ": " + need + " " + told(now), right);
		});
		check(name() + ": and back where they were after " + need, soon(200, () -> still() && even()));
	}

	/** The same height three times: with nanites to spend, without, and too low for them to get there. */
	private void falls() {
		worn(0f, 0f);
		float bare = fall(14, 0f);
		float soft = fall(14, 100f);
		float left = nanites();
		check(String.format(Locale.ROOT, "%s: a fall hurts less with them (%.1f, %.1f without)", name(), soft, bare), bare > 5f && soft < bare * 0.6f && soft > 0f);
		check(name() + ": and it costs some of them (" + left + ")", left < 97f && left > 60f);
		worn(0.95f, 0f);
		float ruined = fall(14, 100f);
		check(String.format(Locale.ROOT, "%s: hardly less with a ruined suit than with a new one (%.1f)", name(), ruined), ruined >= soft - 0.1f && ruined < bare);
		worn(0f, 0f);
		check(name() + ": legs that have gone everywhere again", soon(80, () -> still() && whole()));
	}

	private float fall(int height, float store) {
		stand();
		server(p -> {
			p.setHealth(p.getMaxHealth());
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(NanoSuit.NANITES, store));
		});
		float before = ownHealth();
		command("tp @a 60.5 " + (y + height) + " 0.5 180 5");
		soon(20, () -> !test(ServerPlayer::onGround));
		check(name() + ": down from " + height, soon(100, () -> test(p -> p.onGround() && p.getY() < y + 1)));
		soon(5, () -> ownHealth() < before);
		return before - ownHealth();
	}

	/** Of something that stands in front of them, as the game deals it. */
	private float blow() {
		stand();
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			LivingEntity golem = EntityTypes.IRON_GOLEM.create(p.level(), EntitySpawnReason.COMMAND);
			golem.setPos(60.5, y, -2);
			p.setHealth(p.getMaxHealth());
			float before = p.getHealth();
			p.damageCooldownTime = 0;
			p.hurtServer(p.level(), p.damageSources().mobAttack(golem), 12f);
			return before - p.getHealth();
		});
	}

	// ---------------------------------------------------------------------------------------------- looks

	/** Each line of the table with the three levels of wear, on both suits; then what is seen through the holes, and one's own arms. */
	private void look() {
		for (SuitDefinition one : SUITS) {
			suit = one;
			tapsSeen();
			housed(null);
			on();
			for (int i = 0; i < WEAR.length; i++) {
				String how = suit.id() + "_" + WORN[i];
				float wear = WEAR[i];
				worn(wear, 0f);
				stand();
				from(front());
				shot("na_" + how + "_rest");
				from(front().multiply(1, 1, -1));
				shot("na_" + how + "_rest_back");
				FixedCamera.leave(ctx);
				for (Need need : new Need[]{Need.FLIGHT, Need.FALL, Need.RIGHT_ARM, suit == Phase3Suits.MARK_50 ? Need.RIGHT_SHIELD : Need.LEFT_SHIELD, Need.SEALED}) {
					worn(wear, need == Need.RIGHT_ARM || need == Need.RIGHT_SHIELD ? 40f : 0f);
					stand();
					doing(need, () -> {
						from(need == Need.SEALED ? front().scale(0.7) : front());
						shot("na_" + how + "_" + need.name().toLowerCase(Locale.ROOT));
					});
					FixedCamera.leave(ctx);
				}
				worn(wear, 40f);
				view(CameraType.FIRST_PERSON, 180, 5);
				shot("na_" + how + "_own_rest");
				doing(Need.RIGHT_ARM, () -> shot("na_" + how + "_own_armed"));
				doing(Need.FLIGHT, () -> shot("na_" + how + "_own_flight"));
			}
		}
		// Over something: a costume is seen through them, plates stay hidden as they always were.
		suit = Phase3Suits.MARK_50;
		for (boolean plates : new boolean[]{false, true}) {
			housed(plates ? null : Costumes.CAPTAIN_AMERICA);
			if (plates) server(p -> p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE)));
			on();
			worn(0.65f, 0f);
			stand();
			from(front());
			shot(plates ? "na_over_diamond" : "na_over_costume");
			FixedCamera.leave(ctx);
			view(CameraType.FIRST_PERSON, 180, 5);
			shot(plates ? "na_over_diamond_own" : "na_over_costume_own");
		}
	}

	private void tapsSeen() {
		for (HumanoidArm arm : new HumanoidArm[]{HumanoidArm.RIGHT, HumanoidArm.LEFT}) {
			mainArm(arm);
			for (Item held : new Item[]{Items.AIR, Items.DIAMOND_SWORD}) {
				if (arm == HumanoidArm.LEFT && held != Items.AIR) continue;
				for (boolean own : new boolean[]{false, true}) {
					String how = "na_" + suit.id() + "_tap_" + arm.name().toLowerCase(Locale.ROOT) + (held == Items.AIR ? "" : "_sword") + (own ? "_own" : "");
					housed(null);
					server(p -> p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(held)));
					soon(60, () -> ctx.computeOnClient(mc -> mc.player.getMainHandItem().is(held) && mc.player.getAttackStrengthScale(1f) >= 1f)); // the sword is up
					view(CameraType.FIRST_PERSON, 180, 5);
					if (!own) from(front());
					press(ActionSlot.SLOT_5);
					soon(20, () -> tapping() >= 0f);
					for (int age : new int[]{ReactorTaps.FIRST, 5, ReactorTaps.SECOND, ReactorTaps.OVER - 2}) {
						soon(20, () -> tapping() >= age || tapping() < 0f);
						shot(how + "_" + age);
					}
					if (!own) FixedCamera.leave(ctx);
				}
			}
		}
		mainArm(HumanoidArm.RIGHT);
	}

	private void mainArm(HumanoidArm arm) {
		ctx.runOnClient(mc -> {
			mc.options.mainHand().set(arm);
			mc.options.broadcastOptions();
		});
		check("the main arm is the " + arm, soon(40, () -> ctx.computeOnClient(mc -> mc.player.getMainArm() == arm) && test(p -> p.getMainArm() == arm)));
	}

	// ---------------------------------------------------------------------------------------------- films

	private boolean films(String name) {
		String wanted = System.getenv().getOrDefault("MCU_FILM", "");
		return wanted.isEmpty() || wanted.equals(name);
	}

	private void films() {
		if (films("nanites-appel-3e")) {
			housed(null);
			view(CameraType.FIRST_PERSON, 180, 0);
			from(front());
			filmed("nanites-appel-3e");
			FixedCamera.leave(ctx);
		}
		if (films("nanites-appel-1re")) {
			housed(null);
			view(CameraType.FIRST_PERSON, 180, 5);
			filmed("nanites-appel-1re");
		}
		suit = Phase3Suits.MARK_85;
		if (films("nanites-decollage")) {
			dressed(0.7f, 0f);
			Runnable watch = () -> watched(p -> new Vec3(57.9, Math.max(y + 1, p.y + 0.3), -2.4));
			watch.run();
			Film film = Film.start(ctx, "nanites-decollage");
			for (int t = 0; t < 70; t++) {
				if (t == 14 || t == 16) ctx.getInput().holdKey(options -> options.keyJump);
				if (t == 15 || t == 24) ctx.getInput().releaseKey(options -> options.keyJump);
				watch.run();
				film.roll(1);
			}
			film.stop();
			check("filmed taking off", told(Need.FLIGHT));
			FixedCamera.leave(ctx);
			grounded();
		}
		if (films("nanites-chute")) {
			dressed(0.6f, 100f);
			Runnable watch = () -> watched(p -> new Vec3(57.6, Math.max(y + 0.8, p.y + 0.5), -2.6));
			command("tp @a 60.5 " + (y + 30) + " 0.5 180 5");
			soon(20, () -> !test(ServerPlayer::onGround));
			watch.run();
			Film film = Film.start(ctx, "nanites-chute");
			for (int t = 0; t < 100 && !test(p -> p.onGround() && p.getY() < y + 1); t++) {
				watch.run();
				film.roll(1);
			}
			for (int t = 0; t < 35; t++) {
				watch.run();
				film.roll(1);
			}
			film.stop();
			FixedCamera.leave(ctx);
		}
		suit = Phase3Suits.MARK_50;
		if (films("nanites-arme")) {
			dressed(0.6f, 60f);
			from(front());
			armed("nanites-arme");
			FixedCamera.leave(ctx);
		}
		if (films("nanites-arme-1re")) {
			dressed(0.6f, 60f);
			view(CameraType.FIRST_PERSON, 180, 5);
			armed("nanites-arme-1re");
		}
	}

	private void filmed(String name) {
		Film film = Film.start(ctx, name).roll(12);
		press(ActionSlot.SLOT_5, film);
		film.until(20, () -> tapping() >= 0f).until(100, this::formed).roll(20).stop();
		check(name + ": filmed coming on", formed());
	}

	private void armed(String name) {
		Film film = Film.start(ctx, name).roll(12);
		press(ActionSlot.SECONDARY, film);
		film.until(20, () -> told(Need.RIGHT_ARM)).roll(50).until(200, () -> !told(Need.RIGHT_ARM) && still()).roll(15).stop();
		check(name + ": filmed, out and back", even());
	}

	/** From there towards them, wherever they are at that tick. */
	private void watched(java.util.function.UnaryOperator<Vec3> from) {
		Vec3 body = ctx.computeOnClient(mc -> mc.player.position());
		FixedCamera.follow(ctx, from.apply(body), body.add(0, 1, 0), 55);
	}

	/** In front of them, a little to the side. */
	private static Vec3 front() {
		return new Vec3(-1.3, 0.35, -3.2);
	}

	private void from(Vec3 away) {
		Vec3 body = ctx.computeOnClient(mc -> mc.player.position()).add(0, 1, 0);
		FixedCamera.follow(ctx, body.add(away), body, 50);
		ctx.runOnClient(mc -> mc.player.setYBodyRot(mc.player.getYRot()));
	}

	// ---------------------------------------------------------------------------------------------- situations

	/** Does that until everybody's nanites have settled for it, then goes back to where nothing happens. */
	private void doing(Need need, Runnable then) {
		rested();
		String what = name() + ": " + need;
		Runnable after = this::grounded;
		switch (need) {
			case FLIGHT -> fly();
			case FALL -> command("tp @a 60.5 " + (y + 60) + " 0.5 180 5");
			case RIGHT_ARM -> {
				chosen(NanoSuit.Weapon.BLADE);
				press(ActionSlot.SECONDARY);
				after = () -> soon(NanoMatter.STAYS + 60, () -> !told(Need.RIGHT_ARM));
			}
			case RIGHT_SHIELD, LEFT_SHIELD -> {
				ActionSlot slot = need == Need.RIGHT_SHIELD ? ActionSlot.SECONDARY : ActionSlot.SLOT_6;
				chosen(NanoSuit.Weapon.SHIELD);
				ctx.getInput().holdKey(McuKeyMappings.key(slot));
				after = () -> {
					ctx.getInput().releaseKey(McuKeyMappings.key(slot));
					soon(NanoMatter.STAYS + 60, () -> !told(need) && !told(Need.RIGHT_ARM));
				};
			}
			case SEALED -> {
				tank(true);
				after = () -> tank(false);
			}
			default -> throw new IllegalArgumentException(need.name());
		}
		check(what + " is told", soon(60, () -> told(need)));
		int ticks = 0;
		while (ticks < 30 && !(still() && ticks > 1)) {
			ctx.waitTicks(1);
			ticks++;
		}
		check(what + ": they have flowed in " + ticks + " ticks", ticks <= 12);
		then.run();
		after.run();
		check(what + " is over", soon(120, () -> !told(need)));
	}

	private void chosen(NanoSuit.Weapon weapon) {
		server(p -> p.setAttached(McuAttachments.NANO_WEAPON, weapon.ordinal()));
		soon(20, () -> ctx.computeOnClient(mc -> NanoSuit.Weapon.of(mc.player) == weapon));
	}

	private void fly() {
		for (int i = 0; i < 2; i++) {
			ctx.getInput().holdKey(options -> options.keyJump);
			ctx.waitTicks(1);
			ctx.getInput().releaseKey(options -> options.keyJump);
			ctx.waitTicks(1);
		}
		ctx.getInput().holdKey(options -> options.keyJump);
		check(name() + ": in the air", soon(40, () -> playerY() > y + 2));
		ctx.getInput().releaseKey(options -> options.keyJump);
	}

	/** Down again, however that is, and unhurt. */
	private void grounded() {
		server(p -> {
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
			p.resetFallDistance();
		});
		command("tp @a 60.5 " + y + " 0.5 180 5");
		soon(60, () -> test(ServerPlayer::onGround) && ctx.computeOnClient(mc -> mc.player.onGround()));
		server(p -> p.setHealth(p.getMaxHealth()));
	}

	/** Water over the head, between panes. */
	private void tank(boolean there) {
		if (there) {
			command("fill 55 " + y + " -5 66 " + (y + 4) + " 5 minecraft:glass hollow");
			command("fill 56 " + (y + 1) + " -4 65 " + (y + 3) + " 4 minecraft:water");
		} else {
			command("fill 55 " + y + " -5 66 " + (y + 4) + " 5 minecraft:air");
		}
		command("tp @a 60.5 " + (y + (there ? 1 : 0)) + " 0.5 180 5");
	}

	private void stand() {
		grounded();
		soon(NanoMatter.STAYS + 60, () -> ctx.computeOnClient(mc -> NanoMatter.of(mc.player).needs()) == 0 && still());
	}

	// ---------------------------------------------------------------------------------------------- helpers

	private String name() {
		return suit.id();
	}

	private void press(ActionSlot slot) {
		ctx.getInput().holdKey(McuKeyMappings.key(slot));
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(McuKeyMappings.key(slot));
	}

	private void press(ActionSlot slot, Film film) {
		ctx.getInput().holdKey(McuKeyMappings.key(slot));
		film.roll(1);
		ctx.getInput().releaseKey(McuKeyMappings.key(slot));
	}

	/** Looked at every tick, unlike {@link #until}. */
	private boolean soon(int ticks, BooleanSupplier done) {
		for (int i = 0; i < ticks; i++) {
			if (done.getAsBoolean()) return true;
			ctx.waitTicks(1);
		}
		return done.getAsBoolean();
	}

	/** Whatever was used before no longer has to be waited for. */
	private void rested() {
		refill();
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		ctx.waitTicks(1);
	}

	/** Ready to be called, over that suit or over nothing. */
	private void housed(SuitDefinition under) {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.NANO_FOLDING, 0);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) {
				pieces.add(new ItemStack(Phase1Items.piece(suit, piece)));
				if (under != null) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(under, piece)));
			}
			ItemStack housing = new ItemStack(suit == Phase3Suits.MARK_50 ? Phase3Items.NANO_HOUSING : Phase3Items.MARK_85_HOUSING);
			housing.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces));
			p.getInventory().setItem(5, housing);
			p.setAttached(McuAttachments.ARC_REACTOR, ArcReactor.NANOTECH.ordinal());
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(NanoSuit.NANITES, 100));
		});
		rested();
		// Whoever has just come into a world taps nothing for a second.
		soon(60, () -> ctx.computeOnClient(mc -> mc.player.tickCount > 25 && NanoSuit.worn(mc.player).isEmpty() && ArcReactor.inChest(mc.player) == ArcReactor.NANOTECH && NanoSuit.called(mc.player) == suit) && tapping() < 0f);
	}

	/** In the middle of the taps. */
	private void called() {
		housed(null);
		press(ActionSlot.SLOT_5);
		check("called, the hand on its way", soon(20, () -> tapping() >= 1f));
	}

	private void on() {
		press(ActionSlot.SLOT_5);
		check(name() + " is on", soon(120, () -> wears() && formed() && tapping() < 0f));
	}

	private void dressed(float wear, float nanites) {
		housed(null);
		on();
		worn(wear, nanites);
		stand();
	}

	/** Worn that much, all of its pieces alike, with so many nanites in the store; on already, or put on. Below 25 of them it mends nothing. */
	private void worn(float share, float nanites) {
		if (!wears()) {
			housed(null);
			on();
		}
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack one = p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
				one.setDamageValue(Math.round(one.getMaxDamage() * share));
			}
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(NanoSuit.NANITES, nanites));
		});
		int missing = NanoSharing.missing(share, nanites / NanoSuit.NANITES.max());
		check(name() + ": everybody is told how many are missing (" + missing + ")", soon(40, () -> ctx.computeOnClient(mc -> Math.abs(NanoMatter.of(mc.player).missing() - missing) <= 1)));
		soon(30, this::still);
	}

	private boolean wears() {
		return test(p -> NanoSuit.suit(p) == suit && NanoSuit.worn(p).size() == SuitPart.values().length);
	}

	private float nanites() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(NanoSuit.NANITES));
	}

	/** Ticks since the hand left for the reactor, less than 0 when it did not. */
	private float tapping() {
		return ctx.computeOnClient(mc -> mc.player == null ? -1f : BodyAnim.taps(mc.player, 0f));
	}

	private float spread(SuitPart part) {
		return ctx.computeOnClient(mc -> NanoSuit.worn(mc.player).contains(part) ? BodyAnim.nano(mc.player, part, 0f) : 0f);
	}

	private boolean formed() {
		return ctx.computeOnClient(mc -> {
			if (mc.player == null || NanoSuit.worn(mc.player).size() < SuitPart.values().length) return false;
			for (SuitPart part : SuitPart.values()) if (BodyAnim.nano(mc.player, part, 0f) < 1f) return false;
			return true;
		});
	}

	/** Null for a suit without a hole. */
	private float[] covers() {
		return ctx.computeOnClient(mc -> MatterView.covers(mc.player, 1f));
	}

	private boolean whole() {
		return covers() == null;
	}

	private boolean even() {
		float[] all = covers();
		return all == null || Arrays.stream(boxed(all)).allMatch(c -> Math.abs(c - all[0]) < 0.02f);
	}

	private boolean least(SuitPart part) {
		float[] all = covers();
		return all != null && all[part.ordinal()] >= 0.2499f;
	}

	/** Nothing flows any more. */
	private boolean still() {
		return ctx.computeOnClient(mc -> Arrays.equals(MatterView.covers(mc.player, 0f), MatterView.covers(mc.player, 1f)));
	}

	private boolean told(Need need) {
		return ctx.computeOnClient(mc -> (NanoMatter.of(mc.player).needs() & need.bit()) != 0);
	}

	private static Float[] boxed(float[] all) {
		Float[] boxed = new Float[all.length];
		for (int i = 0; i < all.length; i++) boxed[i] = all[i];
		return boxed;
	}

	private static String told(float[] covers) {
		if (covers == null) return "(whole)";
		StringBuilder all = new StringBuilder("(");
		for (SuitPart part : SuitPart.values()) all.append(part.name().toLowerCase(Locale.ROOT)).append(' ').append(Math.round(covers[part.ordinal()] * 100)).append(part.ordinal() < covers.length - 1 ? ", " : ")");
		return all.toString();
	}
}
