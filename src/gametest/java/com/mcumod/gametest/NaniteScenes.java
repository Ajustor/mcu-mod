package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.MatterView;
import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.matter.MovingMatter;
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
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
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
		String part = Played.part("");
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			int ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			NaniteScenes scenes = new NaniteScenes(ctx, sp, ground);
			scenes.command("gamerule spawn_mobs false");
			scenes.command("gamerule keep_inventory true");
			scenes.command("gamerule natural_health_regeneration false");
			scenes.command("gamerule show_advancement_messages false");
			scenes.command("time set noon");
			scenes.command("gamemode survival @a");
			if (part.isEmpty() || part.equals("rules")) scenes.rules();
			if (part.isEmpty() || part.equals("look")) scenes.whole("look", scenes::look);
			if (part.equals("sheet")) scenes.whole("sheet", scenes::sheet);
			if (part.equals("films")) scenes.whole("films", scenes::films);
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	/** What breaks one piece of the scene does not end the others. */
	private void whole(String what, Runnable piece) {
		try {
			piece.run();
		} catch (RuntimeException e) {
			McuMod.LOGGER.error("{} stopped there", what, e);
			check(what + " to the end", false);
		}
	}

	// ---------------------------------------------------------------------------------------------- rules

	private void rules() {
		for (SuitDefinition one : SUITS) {
			suit = one;
			whole(name() + " taps", this::taps);
			whole(name() + " sharing", this::sharing);
			whole(name() + " falls", this::falls);
		}
		suit = Phase3Suits.MARK_50;
		whole("cut short", this::cutShort);
		whole("without them", this::withoutThem);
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
		check(name() + ": then they come out of the reactor", soon(4, () -> spread(SuitPart.TORSO) > 0f) && !formed());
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
		pick(SuitPart.RIGHT_GLOVE);
		check(name() + ": a gauntlet alone comes at once", soon(20, () -> spread(SuitPart.RIGHT_GLOVE) > 0f) && tapping() < 0f);
	}

	/** On the panel of the parts: it comes, or goes. */
	private void pick(SuitPart part) {
		ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.mcumod.core.network.SuitPartPayload(part.ordinal(), true)));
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
		check("another world", soon(400, () -> isIn(Level.NETHER)));
		check("another world: the suit is whole over there", backWithoutTaps());
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 5");
		check("and back here", soon(400, () -> isIn(Level.OVERWORLD)) && backWithoutTaps());

		// None can be started so soon after a call by whoever has just made it: the server tells of one that is held.
		called();
		check("they have just begun", tapping() < 4f);
		server(p -> p.setAttached(McuAttachments.CHANNEL, new ChannelState(NanoSuit.Weapon.SHIELD.id.toString(), p.level().getGameTime(), 0)));
		check("a power that is held has the arms at once", soon(4, () -> tapping() < 0f));
		server(p -> p.setAttached(McuAttachments.CHANNEL, ChannelState.NONE));
		check("and all of the suit comes meanwhile", soon(60, this::formed));

		called();
		rested();
		press(ActionSlot.SLOT_5);
		check("called again in the middle: all of it on, or all of it away", soon(120, () -> tapping() < 0f && (wears() ? formed() : spread(SuitPart.TORSO) == 0f)));
	}

	private boolean isIn(net.minecraft.resources.ResourceKey<Level> world) {
		return ctx.computeOnClient(mc -> mc.level != null && mc.level.dimension() == world);
	}

	/** Whoever comes back with a suit on has called nothing: only what they were doing goes on to its end. */
	private boolean backWithoutTaps() {
		float[] last = {tapping()};
		boolean[] again = new boolean[1];
		boolean formed = soon(200, () -> {
			float now = tapping();
			again[0] |= now >= 0f && (last[0] < 0f || now < last[0]);
			last[0] = now;
			return formed() && now < 0f;
		});
		if (!formed || again[0]) McuMod.LOGGER.info("[check] over there: formed {}, tapped again {}, {}", formed, again[0], ctx.computeOnClient(mc -> mc.player == null ? "nobody"
				: "known for " + mc.player.tickCount + " ticks, wears " + NanoSuit.worn(mc.player) + ", spread " + Arrays.toString(BodyAnim.nano(mc.player, 0f)) + ", alive " + mc.player.isAlive() + ", screen " + mc.gui.screen()));
		return formed && !again[0];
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
		check(name() + ": worn, the same everywhere " + told(rest), Arrays.stream(boxed(rest)).allMatch(c -> Math.abs(c - rest[0]) < 1e-3f) && rest[0] > 0.3f && rest[0] < 0.7f);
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
			moved |= ctx.computeOnClient(mc -> NanoMatter.of(mc.player).needs()) != 0 || !even(); // the store fills up meanwhile, for all of them alike
		}
		ctx.getInput().releaseKey(options -> options.keyJump);
		check(name() + ": jumping on the spot moves nothing", !moved && even());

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
		check(name() + ": the store makes up for some of it", stocked[0] > rest[0]);
		rested();
		press(ActionSlot.SLOT_7);
		check(name() + ": mended, holes close", soon(40, () -> covers()[0] > stocked[0] + 0.05f));
	}

	private void serves(Need need, float[] rest, Set<SuitPart> parts) {
		worn(0.65f, need == Need.FLIGHT || need == Need.FALL || need == Need.SEALED ? 0f : 60f); // a weapon is made of what is in the store
		stand();
		float[] before = covers();
		doing(need, () -> {
			float[] now = covers();
			boolean right = true;
			for (SuitPart part : SuitPart.values()) {
				int i = part.ordinal();
				right &= parts.contains(part) ? now[i] > before[i] + 0.1f : now[i] < before[i] - 0.02f || now[i] <= 0.2501f;
			}
			check(name() + ": " + need + " " + told(now) + ", at rest " + told(before), right);
		});
		check(name() + ": and back where they were after " + need, soon(200, () -> still() && even()));
	}

	/** Of a fall from {@link #HIGH}, as the game counts it: a point for each block but the first three. */
	private static final int HIGH = 14;
	private static final float FALL = HIGH - 3;

	/** What the legs take of it when all the nanites are where they are wanted, with those parts of the suit. */
	private static float taken(Set<SuitPart> parts) {
		int there = SuitPart.mask(parts);
		MovingMatter all = NanoSharing.matter();
		all.tick(1f, NanoSharing.wanted(Need.FALL.bit()), there);
		return NanoSharing.softened(FALL, NanoSharing.FLOW, NanoSharing.cover(all, there), 100f);
	}

	/** The same height three times: with nanites to spend, without, and with a ruined suit. Without its boots: whoever could still fly takes nothing of a fall, as ever. */
	private void falls() {
		worn(0f, 0f);
		check(name() + ": with its thrusters, a fall costs nothing, as it always did", fall(HIGH, 0f) == 0f);
		powerless();
		bootless(0f);
		float bare = fall(HIGH, 0f), soft = fall(HIGH, 100f), left = nanites();
		float wanted = FALL - taken(Set.of(SuitPart.LEGS, SuitPart.TORSO, SuitPart.RIGHT_ARM, SuitPart.LEFT_ARM, SuitPart.RIGHT_GLOVE, SuitPart.LEFT_GLOVE, SuitPart.HELMET));
		// The store is never quite empty: a few come back during the fall, and are spent on it.
		check(String.format(Locale.ROOT, "%s: without them, it hurts as much less as the legs alone can do (%.2f for %.2f, %.2f with an empty store)", name(), soft, wanted, bare),
				Math.abs(soft - wanted) < 0.1f && bare > FALL - 2f && bare <= FALL);
		check(name() + ": and it costs some of them (" + left + ")", left < 97f && left > 60f);
		bootless(0.95f);
		float ruined = fall(HIGH, 100f);
		check(String.format(Locale.ROOT, "%s: hardly less with a ruined suit than with a new one (%.1f)", name(), ruined), ruined >= soft - 0.1f && ruined < bare);
		worn(0f, 0f);
		check(name() + ": legs that have gone everywhere again", soon(80, () -> still() && whole()));
	}

	/** What a worn suit takes from the store each time it mends itself a little, once a second; the nanites come back in between. */
	private static final float MENDED = 0.8f;

	/**
	 * The whole suit, that runs out of power in flight. The thrusters go out and the nanites run to the legs; the little power that the
	 * reactor gives back at once is not enough for them to start again. The boots take the fall, and no nanite has to be spent on it.
	 */
	private void powerless() {
		worn(0.65f, 100f);
		stand();
		rested();
		float before = ownHealth();
		fly();
		command("tp @a ~ " + (y + 45) + " ~");
		// With their own reactor it never does: on the first one, put in its place.
		server(p -> {
			p.setAttached(McuAttachments.ARC_REACTOR, 0);
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, 0.01f));
		});
		check(name() + ": out of power, the thrusters go out", soon(40, () -> test(p -> !p.getAbilities().flying && !p.getAbilities().mayfly && energy(p) == 0f)));
		float store = nanites();
		check(name() + ": the nanites go to the legs", soon(200, () -> told(Need.FALL)) && soon(20, this::still) && test(p -> !p.onGround())
				&& covers()[SuitPart.LEGS.ordinal()] > 0.99f && covers()[SuitPart.BOOTS.ordinal()] > 0.99f);
		boolean[] again = {false};
		check(name() + ": down", soon(200, () -> test(p -> {
			boolean lands = p.onGround() && p.getY() < y + 1;
			again[0] |= !lands && p.getAbilities().mayfly;
			return lands;
		})));
		String state = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			return "energy " + energy(p) + ", could fly on the way down " + again[0];
		});
		soon(5, () -> ownHealth() < before);
		// The suit is worn and goes on mending itself: the store may have been full when it was read, and have just been drawn on now. A fall that is
		// paid for costs more than three.
		check(name() + ": landed without power, " + (before - ownHealth()) + " of damage, " + (store - nanites()) + " nanites, " + state,
				ownHealth() == before && nanites() > store - MENDED - 0.01f && !again[0]);
		server(p -> p.setAttached(McuAttachments.ARC_REACTOR, ArcReactor.NANOTECH.ordinal()));
	}

	private static float energy(ServerPlayer p) {
		return p.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY);
	}

	/** All of it but the boots, which are put away: without thrusters, a fall is one. */
	private void bootless(float wear) {
		worn(wear, 0f);
		stand();
		rested();
		pick(SuitPart.BOOTS);
		check(name() + ": without its boots", soon(80, () -> test(p -> !NanoSuit.worn(p).contains(SuitPart.BOOTS) && !p.getAbilities().mayfly)));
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

	/** What is shown first of the holes: a dozen pictures. */
	private void sheet() {
		for (SuitDefinition one : SUITS) {
			suit = one;
			housed(null);
			on();
			for (int i = 0; i < WEAR.length; i++) {
				if (suit == Phase3Suits.MARK_85 && !WORN[i].equals("worn")) continue;
				worn(WEAR[i], 0f);
				stand();
				for (boolean back : new boolean[]{false, true}) {
					Vec3 body = ahead().add(0, 0.95, 0);
					ctx.runOnClient(mc -> mc.player.setYBodyRot(mc.player.getYRot()));
					FixedCamera.place(ctx, body.add(front().multiply(0.72, 0.72, back ? -0.72 : 0.72)), body, LASTS);
					shot("sh_" + suit.id() + "_" + WORN[i] + (back ? "_back" : ""));
				}
				FixedCamera.leave(ctx);
			}
			worn(0.65f, 0f);
			stand();
			doing(Need.FLIGHT, () -> {
				from(front().scale(0.72), AT_ONCE);
				shot("sh_" + suit.id() + "_flight");
				FixedCamera.leave(ctx);
			});
			worn(0.65f, 0f);
			view(CameraType.FIRST_PERSON, 180, 5);
			uncovered();
			shot("sh_" + suit.id() + "_own");
			motionless();
		}
	}

	/** Where nothing else moves on somebody seen from three blocks away: not the arms, that sway as they always did, nor the reactor, that breathes. In blocks from the middle of the picture. */
	private static final double[] HEAD = {-0.2, 0.5, 0.2, 0.85}, BELLY = {-0.14, -0.27, 0.14, -0.02}, BACK = {-0.14, -0.27, 0.14, 0.35}, SHANKS = {-0.2, -0.9, 0.2, -0.35};

	/** At rest, a picture is the same as the one a second before: nothing of the holes, nor of what is seen in them, moves by itself. */
	private void motionless() {
		for (boolean back : new boolean[]{false, true}) {
			worn(0.65f, 0f); // with some in store it would mend itself all the time
			stand();
			double[][] where = back ? new double[][]{HEAD, BACK, SHANKS} : new double[][]{HEAD, BELLY, SHANKS};
			Vec3 body = ahead().add(0, 1, 0);
			FixedCamera.place(ctx, body.add(0, 0, back ? 3 : -3), body, LASTS);
			ctx.waitTicks(30); // it takes that long to reach its zoom to the last pixel
			String how = name() + (back ? " from behind" : "");
			BufferedImage[] pictures = aSecondApart(how, "st_" + name() + (back ? "_back" : ""));
			double block = pictures[0].getHeight() / (2 * 3 * Math.tan(Math.toRadians(LASTS / 2.0)));
			int changed = 0, seen = 0;
			for (double[] at : where) {
				changed += differences(pictures[0], pictures[1], at, block);
				seen += (int) ((at[2] - at[0]) * block) * (int) ((at[3] - at[1]) * block);
			}
			check(how + ": at rest nothing changes from one picture to the next, " + changed + " of " + seen + " pixels", changed == 0 && seen > 5000);
			if (back) continue;
			worn(0.35f, 0f);
			stand();
			FixedCamera.place(ctx, body.add(0, 0, -3), body, LASTS);
			ctx.waitTicks(30);
			BufferedImage mended = picture("st_" + name() + "_mended");
			check(how + ": and it would be seen if it did", Arrays.stream(where).mapToInt(at -> differences(pictures[0], mended, at, block)).sum() > 500);
			worn(0.95f, 0f);
			settled();
			BufferedImage ruined = picture("st_" + name() + "_ruined");
			worn(0.35f, 0f);
			settled();
			BufferedImage again = picture("st_" + name() + "_again");
			int apart = Arrays.stream(where).mapToInt(at -> differences(mended, again, at, block)).sum(), opened = Arrays.stream(where).mapToInt(at -> differences(mended, ruined, at, block)).sum();
			// A few nanites come back into the store meanwhile: a hole may have moved by a pixel.
			check(how + ": torn and mended, the same holes at the same places, " + apart + " pixels apart when it was " + opened, opened > 1000 && apart * 20 < opened);
		}
		FixedCamera.leave(ctx);
		worn(0.65f, 0f);
		stand();
		view(CameraType.FIRST_PERSON, 180, 5);
		ctx.waitTicks(40);
		uncovered();
		BufferedImage[] own = aSecondApart(name() + ", one's own arm", "st_" + name() + "_own");
		int w = own[0].getWidth(), h = own[0].getHeight();
		int changed = differences(own[0], own[1], (int) (w * 0.75), (int) (h * 0.82), (int) (w * 0.85), (int) (h * 0.97));
		check(name() + ", one's own arm: at rest nothing changes either, " + changed, changed == 0);
	}

	/** With some in store it mends itself, a few stitches a second: the holes close by a hair, and nothing crawls nor flies for that. */
	private void mending() {
		worn(0.65f, 100f);
		stand();
		settled();
		float[] last = covers();
		StringBuilder path = new StringBuilder().append(Math.round(last[0] * 100));
		int steps = 0, stirred = 0, flew = 0;
		float widest = 0f, reopened = 0f;
		for (int ticks = 0; ticks < 600; ticks++) {
			ctx.waitTicks(1);
			float[] now = covers();
			if (!Arrays.equals(now, last)) {
				steps++;
				path.append(' ').append(Math.round(now[0] * 100)).append('@').append(ticks);
			}
			for (int i = 0; i < now.length; i++) {
				widest = Math.max(widest, Math.abs(now[i] - last[i]));
				reopened = Math.max(reopened, last[i] - now[i]);
			}
			last = now;
			if (stirring()) stirred++;
			if (!clear()) flew++;
		}
		check(name() + ": it mends itself, by a hair at a time and never back: " + path, steps > 0 && widest < 0.03f && reopened < 1e-3f);
		check(name() + ": and for that nothing crawls (" + stirred + " ticks) nor flies (" + flew + ")", stirred == 0 && flew == 0);
	}

	/** A suit goes on mending by itself, a hundredth of it from time to time: looked at between two of those. */
	private BufferedImage[] aSecondApart(String how, String name) {
		soon(100, () -> !stirring() && clear());
		for (int again = 0; ; again++) {
			float[] before = covers();
			BufferedImage first = picture(name + "_0");
			boolean stirred = false;
			boolean clear = clear();
			for (int i = 0; i < 20; i++) {
				ctx.waitTicks(1);
				stirred |= stirring();
				clear &= clear();
			}
			BufferedImage second = picture(name + "_20");
			boolean mended = !Arrays.equals(before, covers());
			if (mended && !stirred && again < 5) continue;
			check(how + ": nothing stirs, nothing is in the air" + (mended ? ", but it never stops mending" : ""), !stirred && !mended && clear && before[0] < 1f);
			return new BufferedImage[]{first, second};
		}
	}

	/** Nothing moves on them any more, and what flew around them is gone. */
	private void settled() {
		soon(100, () -> still() && !stirring() && clear());
	}

	/** Not a particle, of any kind: the game counts each of them on its own. */
	private boolean clear() {
		return ctx.computeOnClient(mc -> mc.particleEngine.countParticles()).chars().noneMatch(c -> c >= '1' && c <= '9');
	}

	/** Whether the edge of any hole is seen to move. */
	private boolean stirring() {
		return ctx.computeOnClient(mc -> {
			for (float stirs : MatterView.stirs(mc.player, 1f)) if (stirs != 0f) return true;
			return false;
		});
	}

	private BufferedImage picture(String name) {
		try {
			return ImageIO.read(ctx.takeScreenshot(name).toFile());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static int differences(BufferedImage one, BufferedImage other, double[] at, double block) {
		double x = one.getWidth() / 2.0, y = one.getHeight() / 2.0;
		return differences(one, other, (int) (x + at[0] * block), (int) (y - at[3] * block), (int) (x + at[2] * block), (int) (y - at[1] * block));
	}

	private static int differences(BufferedImage one, BufferedImage other, int x0, int y0, int x1, int y1) {
		int all = 0;
		for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) if (one.getRGB(x, y) != other.getRGB(x, y)) all++;
		return all;
	}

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
				bothSides("na_" + how + "_rest");
				for (Need need : new Need[]{Need.FLIGHT, Need.FALL, Need.RIGHT_ARM, suit == Phase3Suits.MARK_50 ? Need.RIGHT_SHIELD : Need.LEFT_SHIELD, Need.SEALED}) {
					worn(wear, need == Need.RIGHT_ARM || need == Need.RIGHT_SHIELD ? 40f : 0f);
					stand();
					doing(need, () -> bothSides("na_" + how + "_" + need.name().toLowerCase(Locale.ROOT)));
				}
				worn(wear, 40f);
				view(CameraType.FIRST_PERSON, 180, 5);
				uncovered();
				shot("na_" + how + "_own_rest");
				doing(Need.RIGHT_ARM, () -> shot("na_" + how + "_own_armed"));
				doing(Need.FLIGHT, () -> shot("na_" + how + "_own_flight"));
			}
			whole(name() + " at rest", this::motionless);
			whole(name() + " mending", this::mending);
		}
		// Over something: what is as thick as they are stays hidden, as it always was.
		suit = Phase3Suits.MARK_50;
		for (boolean plates : new boolean[]{false, true}) {
			housed(plates ? null : Costumes.CAPTAIN_AMERICA);
			if (plates) server(p -> p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE)));
			on();
			worn(0.65f, 0f);
			stand();
			check(name() + ": just called and torn at once, it settles over " + (plates ? "diamond" : "a costume"), soon(100, () -> !stirring() && clear()));
			from(front(), AT_ONCE);
			shot(plates ? "na_over_diamond" : "na_over_costume");
			FixedCamera.leave(ctx);
			view(CameraType.FIRST_PERSON, 180, 5);
			uncovered();
			shot(plates ? "na_over_diamond_own" : "na_over_costume_own");
		}
	}

	private void tapsSeen() {
		for (HumanoidArm arm : new HumanoidArm[]{HumanoidArm.RIGHT, HumanoidArm.LEFT}) {
			mainArm(arm);
			String how = "na_" + suit.id() + "_tap_" + arm.name().toLowerCase(Locale.ROOT);
			double side = arm == HumanoidArm.RIGHT ? 1 : -1;
			tapped(how + "_front", Items.AIR, new Vec3(0, 0.35, -3.2));
			tapped(how + "_side", Items.AIR, new Vec3(-3.1 * side, 0.4, -0.7));
			tapped(how + "_own", Items.AIR, null);
			tapped(how + "_sword", Items.DIAMOND_SWORD, front().multiply(side, 1, 1));
			tapped(how + "_sword_own", Items.DIAMOND_SWORD, null);
		}
		mainArm(HumanoidArm.RIGHT);
	}

	/** Both taps, what is between them and what comes after. @param from away from them, or null through their own eyes */
	private void tapped(String how, Item held, Vec3 from) {
		housed(null);
		server(p -> p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(held)));
		soon(60, () -> ctx.computeOnClient(mc -> mc.player.getMainHandItem().is(held) && mc.player.getAttackStrengthScale(1f) >= 1f)); // the sword is up
		view(CameraType.FIRST_PERSON, 180, 5);
		soon(80, this::clear); // those of the suit that has just gone
		if (from != null) from(from);
		else uncovered();
		StringBuilder seen = new StringBuilder(state());
		press(ActionSlot.SLOT_5);
		boolean called = soon(20, () -> {
			seen.append(" | ").append(state());
			return tapping() >= 0f;
		});
		if (!called) com.mcumod.McuMod.LOGGER.info("[check] note: each tick since the call: {}", seen);
		check(how + ": called", called);
		for (int age : new int[]{2, ReactorTaps.FIRST, 6, ReactorTaps.SECOND, ReactorTaps.SECOND + 3}) {
			check(how + ": at " + age, soon(20, () -> tapping() >= age));
			shot(how + "_" + age);
		}
		if (from != null) FixedCamera.leave(ctx);
	}

	/** Nothing over the picture but what is always there. */
	private void uncovered() {
		ctx.runOnClient(mc -> {
			mc.gui.toastManager().clear();
			mc.gui.hud.getChat().clearMessages(false);
		});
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

	/** Ticks until a camera has all its zoom: the picture does not move by itself any more. */
	private static final int ZOOMED = 20;

	private void films() {
		if (films("nanites-appel-3e")) {
			housed(null);
			view(CameraType.FIRST_PERSON, 180, 0);
			from(front());
			ctx.waitTicks(ZOOMED);
			filmed("nanites-appel-3e");
			FixedCamera.leave(ctx);
		}
		if (films("nanites-appel-1re")) {
			housed(null);
			view(CameraType.FIRST_PERSON, 180, 5);
			uncovered();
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
			dressed(0.7f, 0f);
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
			ctx.waitTicks(ZOOMED);
			armed("nanites-arme");
			FixedCamera.leave(ctx);
		}
		if (films("nanites-arme-1re")) {
			dressed(0.6f, 60f);
			view(CameraType.FIRST_PERSON, 180, 5);
			uncovered();
			armed("nanites-arme-1re");
		}
		if (films("nanites-degats")) {
			dressed(0f, 0f);
			settled();
			from(front());
			ctx.waitTicks(ZOOMED);
			double tilt = ctx.computeOnClient(mc -> mc.options.damageTiltStrength().get());
			ctx.runOnClient(mc -> mc.options.damageTiltStrength().set(0.0)); // seen by somebody else, the picture does not lean at each blow
			torn("nanites-degats");
			ctx.runOnClient(mc -> mc.options.damageTiltStrength().set(tilt));
			FixedCamera.leave(ctx);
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

	/** Whole, blow after blow until hardly any are left, then mended by the same steps. Far quicker than in a game: each step is a lot of blows, or of repairs. */
	private void torn(String name) {
		float[] steps = {0f, 0.2f, 0.35f, 0.5f, 0.65f, 0.8f, 0.95f};
		float[][] opening = new float[steps.length][], closing = new float[steps.length][];
		opening[0] = covers();
		Film film = Film.start(ctx, name).roll(12);
		for (int i = 1; i < steps.length; i++) {
			server(p -> {
				p.damageCooldownTime = 0;
				p.hurtServer(p.level(), p.damageSources().generic(), 4f);
				p.setHealth(p.getMaxHealth());
			});
			wear(steps[i], 0f);
			film.roll(14);
			opening[i] = covers();
		}
		film.roll(16);
		closing[steps.length - 1] = covers();
		for (int i = steps.length - 2; i >= 0; i--) {
			wear(steps[i], 0f);
			film.roll(14);
			closing[i] = covers();
		}
		film.roll(12).stop();
		boolean same = true;
		for (int i = 0; i < steps.length; i++) for (int part = 0; part < opening[i].length; part++) same &= Math.abs(opening[i][part] - closing[i][part]) < 0.03f;
		check(name + ": filmed, from whole to " + told(opening[steps.length - 1]) + " and back by the same steps", same && opening[0][0] == 1f && opening[steps.length - 1][SuitPart.LEGS.ordinal()] < 0.3f);
	}

	/** Where they will be a tick from now, which is when they are drawn. */
	private Vec3 ahead() {
		return ctx.computeOnClient(mc -> mc.player.onGround() ? mc.player.position() : mc.player.position().add(mc.player.getDeltaMovement()));
	}

	/** From there towards them, wherever they are at that tick. */
	private void watched(java.util.function.UnaryOperator<Vec3> from) {
		Vec3 body = ahead();
		FixedCamera.follow(ctx, from.apply(body), body.add(0, 1, 0), AT_ONCE);
	}

	/** In front of them, a little to the side. */
	private static Vec3 front() {
		return new Vec3(-1.3, 0.35, -3.2);
	}

	private void bothSides(String how) {
		for (boolean back : new boolean[]{false, true}) {
			from(front().multiply(1, 1, back ? -1 : 1), AT_ONCE);
			shot(back ? how + "_back" : how);
		}
		FixedCamera.leave(ctx);
	}

	/** A camera begins with no zoom at all, and is halfway to its own after a tick: twice as much is asked of one that does not last longer. */
	private static final int LASTS = 50, AT_ONCE = 100;

	private void from(Vec3 away) {
		from(away, LASTS);
	}

	/** It knows nothing of the light either before its first tick, all it draws is black: placed for where they will be by then. */
	private void from(Vec3 away, int zoom) {
		Vec3 body = ahead().add(0, 1, 0);
		FixedCamera.follow(ctx, body.add(away), body, zoom);
		ctx.runOnClient(mc -> mc.player.setYBodyRot(mc.player.getYRot()));
		ctx.waitTicks(1);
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
				KeyMapping key = keyOf(slot);
				ctx.getInput().holdKey(key);
				after = () -> {
					ctx.getInput().releaseKey(key);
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
		while (ticks < 30 && !still()) {
			ctx.waitTicks(1);
			ticks++;
		}
		check(what + ": they have flowed in " + ticks + " ticks", ticks <= 12);
		check(what + ": and nothing stirs afterwards", soon(MovingMatter.SETTLES + 2, () -> !stirring()));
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
		soon(60, () -> test(ServerPlayer::onGround) && ctx.computeOnClient(mc -> mc.player.onGround() && Math.abs(mc.player.getX() - 60.5) < 0.1 && Math.abs(mc.player.getY() - y) < 0.1));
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

	private KeyMapping keyOf(ActionSlot slot) {
		return slot.isKey() ? McuKeyMappings.key(slot) : Reserve.key(ctx, slot);
	}

	private void press(ActionSlot slot) {
		KeyMapping key = keyOf(slot);
		ctx.getInput().holdKey(key);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(key);
	}

	private void press(ActionSlot slot, Film film) {
		KeyMapping key = keyOf(slot);
		ctx.getInput().holdKey(key);
		film.roll(1);
		ctx.getInput().releaseKey(key);
	}

	/** Whatever was used before no longer has to be waited for, the housing included: it has a delay of its own. */
	private void rested() {
		refill();
		server(p -> {
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
			for (Item housing : List.of(Phase3Items.NANO_HOUSING, Phase3Items.MARK_85_HOUSING)) p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(new ItemStack(housing)));
		});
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

	private void wear(float share, float nanites) {
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack one = p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
				one.setDamageValue(Math.round(one.getMaxDamage() * share));
			}
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(NanoSuit.NANITES, nanites));
		});
	}

	/** Worn that much, all of its pieces alike, with so many nanites in the store; on already, or put on. Below 25 of them it mends nothing. */
	private void worn(float share, float nanites) {
		if (!wears()) {
			housed(null);
			on();
		}
		wear(share, nanites);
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
	/** What decides about the taps, on both sides. */
	private String state() {
		return ctx.computeOnClient(mc -> mc.level.getGameTime() + " " + NanoSuit.worn(mc.player).size() + " parts, folding " + mc.player.getAttachedOrElse(McuAttachments.NANO_FOLDING, 0)
				+ ", tap " + BodyAnim.taps(mc.player, 0f) + ", channel " + mc.player.getAttachedOrElse(McuAttachments.CHANNEL, com.mcumod.core.attachment.ChannelState.NONE)
				+ ", reactor " + ArcReactor.inChest(mc.player) + ", age " + mc.player.tickCount + ", health " + mc.player.getHealth() + ", in a case " + com.mcumod.client.anim.CaseStep.isPlaying(mc.player))
				+ sp.getServer().computeOnServer(s -> ", there " + s.overworld().getGameTime() + " " + NanoSuit.worn(s.getPlayerList().getPlayers().getFirst()).size() + " parts");
	}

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

	/** Of each part, as it is drawn: 1 for all of them on a suit without a hole. */
	private float[] covers() {
		float[] all = ctx.computeOnClient(mc -> MatterView.covers(mc.player, 1f));
		if (all == null) Arrays.fill(all = new float[SuitPart.values().length], 1f);
		return all;
	}

	/** Not a hole: it is drawn as it always was. */
	private boolean whole() {
		return ctx.computeOnClient(mc -> MatterView.covers(mc.player, 1f)) == null;
	}

	private boolean even() {
		float[] all = covers();
		return Arrays.stream(boxed(all)).allMatch(c -> Math.abs(c - all[0]) < 0.02f);
	}

	private boolean least(SuitPart part) {
		float[] all = covers();
		return all[part.ordinal()] >= 0.2499f;
	}

	/** Everything is where the last thing that was told wants it, and nothing flows any more. */
	private boolean still() {
		return ctx.computeOnClient(mc -> {
			int there = SuitPart.mask(NanoSuit.worn(mc.player));
			if (there == 0) return true;
			NanoMatter.State state = NanoMatter.of(mc.player);
			MovingMatter end = NanoSharing.matter();
			end.tick(NanoSharing.left(state.missing()), NanoSharing.wanted(state.needs()), there);
			for (SuitPart part : SuitPart.values()) {
				float now = MatterView.cover(mc.player, part, 1f);
				if (now != end.cover(part.ordinal(), 1f) || now != MatterView.cover(mc.player, part, 0f)) return false;
			}
			return true;
		});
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
		StringBuilder all = new StringBuilder("(");
		for (SuitPart part : SuitPart.values()) all.append(part.name().toLowerCase(Locale.ROOT)).append(' ').append(Math.round(covers[part.ordinal()] * 100)).append(part.ordinal() < covers.length - 1 ? ", " : ")");
		return all.toString();
	}
}
