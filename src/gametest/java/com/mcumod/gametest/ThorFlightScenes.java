package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.HammerSpinView;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.phases.phase1.ability.HammerSpin;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.entity.Phase1Entities;
import com.mcumod.phases.phase1.entity.ThrownMjolnir;
import com.mcumod.phases.phase1.item.Costumes;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Flying behind Mjolnir or Stormbreaker, by the real keys and in survival: how it starts, what it costs, every way it ends, and what it looks like. */
final class ThorFlightScenes extends HeroScenes {

	private static final Item MJOLNIR = Phase1Items.MJOLNIR;
	/** High enough for the slow fall to be over long before the ground. */
	private static final int HIGH = 60;

	private ThorFlightScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		String part = Played.part("");
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			int ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			ThorFlightScenes scenes = new ThorFlightScenes(ctx, sp, ground);
			scenes.command("gamerule spawn_mobs false");
			scenes.command("time set noon");
			scenes.command("gamemode survival @a");
			if (part.isEmpty() || part.equals("rules")) scenes.rules();
			if (part.equals("endurance")) scenes.endurance();
			if (part.equals("endings")) scenes.endings();
			if (part.equals("powers")) scenes.powers();
			if (part.equals("thrown")) scenes.thrown();
			if (part.isEmpty() || part.equals("look")) scenes.look();
			if (part.isEmpty() || part.equals("both")) scenes.both();
			if (part.isEmpty() || part.equals("both") || part.equals("both_look")) scenes.bothLook();
			if (part.equals("films")) scenes.films();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ---------------------------------------------------------------------------------------------- rules

	private void rules() {
		takeOffs();
		endurance();
		endings();
		powers();
		thrown();
		suitFirst();
	}

	private void takeOffs() {
		thor(false);
		hands(MJOLNIR, null);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		check("without the skill, no flight", !takeOff() && !flying());
		thor(true);
		hands(null, null);
		check("nor with the skill and empty hands", !takeOff());
		for (Item weapon : List.of(MJOLNIR, Phase3Items.STORMBREAKER)) {
			hands(weapon, null);
			view(CameraType.THIRD_PERSON_BACK, 180, 5);
			double from = playerY();
			boolean up = takeOff();
			ctx.getInput().holdKey(options -> options.keyJump);
			ctx.waitTicks(15);
			ctx.getInput().releaseKey(options -> options.keyJump);
			ctx.waitTicks(8); // on purpose: a press right after that one would count with it
			check(name(weapon) + " takes off, for the game and for the server", up && flying() && pulled() && playerY() > from + 2);
			jumpTwice();
			ctx.waitTicks(3);
			check("jumping twice again stops it", soon(20, () -> !flying()));
			check("down, unhurt", landed(80) && unhurt());
			hands(null, weapon);
			check(name(weapon) + " in the off hand too", takeOff() && pulled());
			land();
		}
		// Whatever the server is doing at that moment: its rules turn every ten ticks, and a take-off must never pass for a landing.
		hands(MJOLNIR, null);
		int stuck = 0;
		for (int i = 0; i < 10; i++) {
			refill();
			ctx.waitTicks(i + 1);
			jumpTwice();
			ctx.waitTicks(12);
			if (flying()) stuck++;
			land();
		}
		check("ten take-offs, all of them kept (" + stuck + ")", stuck == 10);
		refill();
		ctx.waitTicks(20);
		tap(Keys.UTILITY, 3);
		List<String> ticks = new java.util.ArrayList<>();
		jumpTwice();
		for (int i = 0; i < 12; i++) {
			ctx.waitTick();
			ticks.add(ctx.computeOnClient(mc -> (mc.player.getAbilities().mayfly ? "may" : "may not") + (mc.player.getAbilities().flying ? " flies" : "") + (mc.player.onGround() ? " ground " : " ") + "%.2f".formatted(mc.player.getY() - y))
					+ onServer(p -> (p.getAbilities().mayfly ? "/may" : "/may not") + (p.getAbilities().flying ? " flies" : "") + (p.onGround() ? " ground " : " ") + "%.2f".formatted(p.getY() - y)));
		}
		boolean stays = flying();
		if (!stays) McuMod.LOGGER.info("[check] note: the game/the server, tick by tick: {}", ticks);
		check("in the middle of a dash as well", stays);
		land();
		refill();
		drop(60.5, 8, 0.5, 180, 5);
		tap(Keys.JUMP, 1); // too early to count with the two others: from here on nothing is waited for
		boolean low = soon(40, () -> ctx.computeOnClient(mc -> mc.player.getY() - y < 3.4));
		jumpTwice();
		double caught = ctx.computeOnClient(mc -> mc.player.getY() - y);
		ctx.waitTicks(6); // on purpose: he flies at once, and it is the landing that would have cut it by then
		check("falling onto the ground too (" + caught + ")", low && flying() && pulled());
		land();
	}

	private void endurance() {
		thor(true);
		hands(MJOLNIR, null);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		boolean up = takeOff();
		int before = stamina(100);
		ctx.waitTicks(3);
		command("tp @a 60.5 " + (y + HIGH) + " 0.5 180 5");
		int ticks = 3;
		while (flying() && ticks < 700) {
			ctx.waitTicks(1);
			ticks++;
		}
		check("in the air for " + ticks + " ticks from " + before + " (" + ticks / 20f + " s)", up && ticks >= 440 && ticks <= 540);
		check("out of strength: a slow fall", test(p -> p.hasEffect(MobEffects.SLOW_FALLING)));
		ctx.waitTicks(40);
		jumpTwice();
		ctx.waitTicks(4);
		int back = Math.round(stamina() * 100);
		check("nothing to bounce on, with " + back + " back on the way down", back >= 10 && !flying() && playerY() > y + 20);
		check("out of strength: down from " + HIGH + " blocks, unhurt", landed(500) && unhurt());

		// Under ten, not even a hop; from ten, again.
		// It comes back meanwhile, ten in twenty ticks: taken away at every tick, for as long as the keys take to get there.
		drained(true);
		boolean empty = soon(60, () -> !test(p -> p.getAbilities().mayfly) && !ctx.computeOnClient(mc -> mc.player.getAbilities().mayfly));
		jumpTwice();
		ctx.waitTicks(2);
		int left = Math.round(stamina() * 100);
		check("not with " + left, empty && left < 10 && !flying());
		drained(false);
		until(60, () -> test(p -> p.onGround()));
		until(60, () -> stamina() >= 0.12f);
		ctx.waitTicks(10);
		jumpTwice();
		ctx.waitTicks(4);
		soon(20, this::flying);
		check("again from ten (" + Math.round(stamina() * 100) + ")", flying());
		land();
	}

	/** Every way of losing it up there: down slowly, unhurt, and nothing left of it afterwards. */
	private void endings() {
		loses("another place of the bar", () -> tap(Keys.bar(2), 0));
		tap(Keys.bar(1), 0);
		loses("dropped", () -> ctx.getInput().pressKey(options -> options.keyDrop));
		loses("the power gone", () -> server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE)));
		thor(true);

		hands(MJOLNIR, null);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		takeOff();
		command("tp @a 60.5 " + (y + HIGH) + " 0.5 180 5");
		ctx.waitTicks(5);
		tap(Keys.bar(2), 10);
		boolean lost = !flying();
		tap(Keys.bar(1), 12);
		jumpTwice();
		ctx.waitTicks(4);
		soon(20, this::flying);
		check("back in the hand on the way down, one flies again", lost && flying());
		command("tp @a 60.5 " + y + " 0.5 180 5");
		land();

		server(p -> p.getInventory().clearContent());
		ctx.waitTicks(15);
		command("tp @a 60.5 " + (y + 14) + " 0.5 180 5");
		boolean down = landed(120);
		check("no lasting protection: the next fall hurts (" + ownHealth() + " left)", down && !unhurt() && ownHealth() > 0);
		server(p -> p.setHealth(p.getMaxHealth()));
	}

	private void loses(String how, Runnable loss) {
		thor(true);
		command("kill @e[type=mcu:resting_mjolnir]");
		hands(MJOLNIR, null);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		boolean up = takeOff();
		command("tp @a 60.5 " + (y + HIGH) + " 0.5 180 5");
		ctx.waitTicks(5); // on purpose: whoever does not fly would be falling by then
		check(how + ": still up there", up && flying());
		loss.run();
		ctx.waitTicks(4);
		check(how + ": it ends at once", soon(10, () -> !test(p -> p.getAbilities().flying || p.getAbilities().mayfly) && !flying()));
		fallen(how);
		command("kill @e[type=mcu:resting_mjolnir]");
	}

	private void fallen(String how) {
		check(how + ": a slow fall", test(p -> p.hasEffect(MobEffects.SLOW_FALLING)));
		check(how + ": down from " + HIGH + " blocks, unhurt", landed(500) && unhurt());
	}

	private void powers() {
		thor(true);
		Item axe = Phase3Items.STORMBREAKER;
		hands(axe, null);
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		takeOff();
		command("tp @a 60.5 " + (y + 12) + " 0.5 180 0");
		ctx.waitTicks(5);
		double from = playerZ();
		tap(Keys.UTILITY, 12);
		double gone = from - playerZ();
		check("utility dashes on, still flying (" + gone + " blocks)", gone > 8 && flying());
		double without = climbed(false), with = climbed(true);
		check("and upwards, sprinting (" + without + " blocks, " + with + " with it)", with > without + 1.5 && flying());

		target(-2.5);
		refill();
		command("tp @a 60.5 " + (y + 16) + " 0.5 180 89");
		ctx.waitTicks(5);
		boolean up = flying();
		float hp = health();
		tap(Keys.UTILITY, 3);
		check("the dive ends the flight", up && !flying());
		boolean down = landed(60);
		ctx.waitTicks(3);
		soon(20, () -> health() < hp);
		check("and strikes the ground (" + (hp - health()) + ")", down && health() < hp && unhurt());
		clearTargets();
	}

	/** Looking up at 45 degrees, at full speed, in ten ticks. */
	private double climbed(boolean dash) {
		refill();
		command("tp @a 60.5 " + (y + 12) + " 0.5 180 -45");
		ctx.waitTicks(30);
		ctx.getInput().holdKey(options -> options.keySprint);
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.waitTicks(20);
		double from = playerY();
		if (dash) tap(Keys.UTILITY, 9);
		else ctx.waitTicks(10);
		double up = playerY() - from;
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.getInput().releaseKey(options -> options.keySprint);
		return up;
	}

	/** From the ground, then from the air: the same blow, but the flight stops there. */
	private void thrown() {
		thor(true);
		for (Item weapon : List.of(MJOLNIR, Phase3Items.STORMBREAKER)) {
			hands(weapon, null);
			target(-8);
			view(CameraType.THIRD_PERSON_BACK, 180, 3);
			float ground = blow(weapon);
			target(-8);
			view(CameraType.THIRD_PERSON_BACK, 180, 3);
			refill();
			ctx.waitTicks(25);
			boolean up = takeOff();
			command("tp @a 60.5 " + (y + 5) + " 0.5 180 27");
			ctx.waitTicks(5);
			up &= flying();
			float hp = health();
			throwHeld(3);
			check(name(weapon) + " thrown from the air ends the flight", up && !flying() && !holds(weapon));
			boolean slow = test(p -> p.hasEffect(MobEffects.SLOW_FALLING));
			check("a slow fall, unhurt", slow && landed(120) && unhurt());
			boolean back = until(100, () -> holds(weapon));
			float air = hp - health();
			check(name(weapon) + " hurts from the air as from the ground (" + ground + ", " + air + ")", back && ground > 0 && air > 0.8f * ground);
			clearTargets();
			ctx.waitTicks(12); // on purpose: the presses that come next must not count with those before
			check("once back in the hand, one flies again", takeOff());
			land();
		}
	}

	private float blow(Item weapon) {
		float hp = health();
		throwHeld(4);
		until(100, () -> holds(weapon));
		return hp - health();
	}

	private void suitFirst() {
		// Both powers only live together in old saves, or in a suit one was lent.
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with("thor").with("iron_man").withValor(1000));
			maxOut(p, "thor");
		});
		hands(MJOLNIR, null);
		server(p -> dress(p, Phase1Suits.MARK_III));
		refill();
		ctx.waitTicks(25);
		boolean up = takeOff();
		ctx.waitTicks(40); // on purpose: long enough for a flight of his own to have cost something
		check("in a suit, the suit flies", up && !pulled() && stamina() == 1f
				&& test(p -> p.getAttachedOrCreate(McuAttachments.RESOURCES).ratio(ResourceType.ARC_ENERGY) < 1f));
		land();
		thor(true);
	}

	// ---------------------------------------------------------------------------------------------- look

	private void look() {
		for (Item weapon : List.of(MJOLNIR, Phase3Items.STORMBREAKER)) {
			String name = name(weapon);
			thor(true);
			hands(weapon, null);
			view(CameraType.THIRD_PERSON_FRONT, 180, 5);
			takeOff();
			command("tp @a 60.5 " + (y + 4) + " 0.5 180 5");
			until(80, () -> spin() == null); // the turns of the take-off
			ctx.waitTicks(20);
			float[] body = body(HumanoidArm.RIGHT);
			check(name + ": upright while hanging there (lean " + body[2] + ")", body[0] < 0.05f && Math.abs(body[2]) < 3);
			shot("tf_" + name + "_hover");
			passing(name + "_level", 0, false, 90);
			passing(name + "_fast", 0, true, 90);
			passing(name + "_climb", -40, true, 50);
			passing(name + "_dive", 40, true, 130);
			land();
		}
		smooth();

		thor(true);
		hands(null, MJOLNIR);
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		takeOff();
		command("tp @a 60.5 " + (y + 4) + " 0.5 180 5");
		forward(true, 20);
		float[] left = body(HumanoidArm.LEFT), right = body(HumanoidArm.RIGHT);
		check("in the off hand, the left arm is the one pulled (" + left[0] + ", " + right[0] + ")", left[0] > 0.9f && right[0] == 0f && Math.abs(left[1] - 90) < 20);
		shot("tf_off_hand");
		still();
		land();

		// The cape of a skin hangs from the shoulders on its own.
		skinCape(true);
		thor(true);
		hands(MJOLNIR, null);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		takeOff();
		command("tp @a 60.5 " + (y + 4) + " 0.5 180 5");
		until(80, () -> spin() == null); // the turns of the take-off
		ctx.waitTicks(20);
		shot("tf_cape_hover");
		passing("cape_level", 0, false, 90);
		passing("cape_fast", 0, true, 90);
		passing("cape_climb", -40, true, 50);
		land();
		skinCape(false);

		// The cape of the costume goes with the body.
		thor(true);
		hands(MJOLNIR, null);
		server(p -> dress(p, Costumes.ASGARDIAN));
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		takeOff();
		command("tp @a 60.5 " + (y + 4) + " 0.5 180 5");
		until(80, () -> spin() == null); // the turns of the take-off
		ctx.waitTicks(20);
		shot("tf_costume_hover");
		passing("costume_level", 0, false, 90);
		passing("costume_fast", 0, true, 90);
		land();

		for (boolean off : new boolean[]{false, true}) {
			thor(true);
			hands(off ? null : MJOLNIR, off ? MJOLNIR : null);
			view(CameraType.FIRST_PERSON, 180, 5);
			takeOff();
			command("tp @a 60.5 " + (y + 4) + " 0.5 180 5");
			until(80, () -> spin() == null); // the turns of the take-off
			ctx.waitTicks(20);
			String name = off ? "tf_eyes_off_hand" : "tf_eyes";
			shot(name + "_hover");
			forward(false, 20);
			shot(name + "_level");
			still();
			forward(true, 20);
			shot(name + "_fast");
			still();
			land();
		}
	}

	/** Their own skin with a red cape, as those who bought the game long ago have one: the account of a test has none. */
	private void skinCape(boolean on) {
		ctx.runOnClient(mc -> {
			Identifier id = McuMod.id("test_cape");
			if (on) {
				NativeImage red = new NativeImage(64, 32, false);
				for (int x = 0; x < 64; x++) for (int v = 0; v < 32; v++) red.setPixel(x, v, (x + v) % 8 == 0 ? 0xFF7A1010 : 0xFFC02020);
				mc.getTextureManager().register(id, new DynamicTexture(() -> "cape", red));
			}
			PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
			PlayerSkin skin = info.getSkin(), worn = PlayerSkin.insecure(skin.body(), on ? new ClientAsset.ResourceTexture(id, id) : null, null, skin.model());
			try {
				var field = PlayerInfo.class.getDeclaredField("skinLookup");
				field.setAccessible(true);
				field.set(info, (Supplier<PlayerSkin>) () -> worn);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	/** Seen from the side, halfway. {@code way} is where the arm must point, in degrees from straight up. */
	private void passing(String name, float pitch, boolean fast, float way) {
		refill();
		double up = pitch > 0 ? 18 : 4;
		command("tp @a 60.5 " + (y + up) + " 0.5 180 " + pitch);
		ctx.waitTicks(15);
		keys(fast, true);
		ctx.waitTicks(22);
		float[] body = body(HumanoidArm.RIGHT);
		check(name + ": arm at " + body[1] + " degrees, pulled " + body[0] + ", leaning " + body[2], body[0] > 0.9f && Math.abs(body[1] - way) < 20 && body[2] > 25);
		keys(fast, false);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		still();

		// Once more, past a camera.
		command("tp @a 60.5 " + (y + up) + " 0.5 180 " + pitch);
		ctx.waitTicks(15);
		double far = fast ? 14 : 8, high = up + 1 - (pitch == 0 ? 0 : Math.tan(Math.toRadians(pitch)) * far);
		FixedCamera.place(ctx, new Vec3(56.4, y + high + 0.3, 0.5 - far - 1.2), new Vec3(60.5, y + high, 0.5 - far), 70);
		keys(fast, true);
		for (int i = 0; i < 60 && ctx.computeOnClient(mc -> mc.player.getZ()) > 0.5 - far + 0.6; i++) ctx.waitTicks(1);
		shot("tf_" + name);
		keys(fast, false);
		FixedCamera.leave(ctx);
		still();
	}

	/** Never more than a bit at a time, from the ground to full speed, round a corner and back to a stop. */
	private void smooth() {
		thor(true);
		hands(MJOLNIR, null);
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		float[] most = new float[2], last = null;
		for (int t = 0; t < 110; t++) {
			if (t == 0 || t == 2) ctx.getInput().holdKey(options -> options.keyJump);
			if (t == 1 || t == 12) ctx.getInput().releaseKey(options -> options.keyJump);
			if (t == 20) keys(true, true);
			if (t >= 45 && t < 55) ctx.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 9));
			if (t == 80) keys(true, false);
			ctx.waitTicks(1);
			float[] now = ctx.computeOnClient(mc -> new float[]{BodyAnim.standing(mc.player, 1f)[2], BodyAnim.lean(mc.player, 1f)});
			if (last != null) for (int i = 0; i < 2; i++) most[i] = Math.max(most[i], Math.abs(now[i] - last[i]));
			last = now;
		}
		check("no jump of the arm (" + most[0] + " rad) nor of the body (" + most[1] + " degrees) in one tick", most[0] < 0.6f && most[1] < 25f);
		land();
	}

	/** How much the weapon in that arm pulls, where the arm points (degrees from straight up, towards the front) and how far the body leans. */
	private float[] body(HumanoidArm arm) {
		return ctx.computeOnClient(mc -> {
			float lean = BodyAnim.lean(mc.player, 1f), turn = BodyAnim.standing(mc.player, 1f)[arm == HumanoidArm.RIGHT ? 2 : 5];
			return new float[]{BodyAnim.pull(mc.player, arm, 1f), (float) Math.toDegrees(turn) + 180 + lean, lean};
		});
	}

	// ---------------------------------------------------------------------------------------------- spun in flight

	/** Mjolnir turning while it carries its owner: at the take-off on its own, then as long as the button is held. */
	private void both() {
		turnsAtTakeOff();
		for (boolean off : new boolean[]{false, true}) {
			spunInFlight(off);
			thrownSpun(off);
		}
	}

	private void turnsAtTakeOff() {
		for (boolean off : new boolean[]{false, true}) {
			String hand = off ? "off hand" : "main hand";
			thor(true);
			hands(off ? null : MJOLNIR, off ? MJOLNIR : null);
			view(CameraType.THIRD_PERSON_BACK, 180, 5);
			boolean up = takeOff();
			check(hand + ": it turns as he leaves the ground, for the game and for the server", up && gesture()
					&& test(p -> p.getAttached(HammerSpin.SPIN) instanceof HammerSpin.Spin spin && spin.offHand() == off));
			check(hand + ": it charges nothing", !test(p -> HammerSpin.isCharged(p, off ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND)));
			double turned = 0;
			float last = 0;
			int ticks = 0;
			for (; ticks < 80 && spin() != null; ticks++) {
				float now = spin().angle();
				turned += (now - last + 360) % 360;
				last = now;
				ctx.waitTicks(1);
			}
			check(hand + ": a few turns (" + turned / 360 + "), then it hangs (after " + ticks + " ticks)", turned > 700 && turned < 1300 && ticks > 20 && ticks < 60 && flying());
			land();
		}

		// Heading off at once, with the turns and without them: tapped again before a while, it does not turn.
		thor(true);
		hands(MJOLNIR, null);
		int[] waits = new int[2];
		for (int i = 0; i < 2; i++) {
			view(CameraType.THIRD_PERSON_BACK, 180, 5);
			for (int k = 0; i == 1 && k < 4; k++) {
				jumpTwice();
				ctx.waitTicks(8);
			}
			until(60, () -> spin() == null);
			jumpTwice();
			ctx.waitTicks(4);
			boolean turning = i == 0;
			soon(20, () -> flying() && gesture() == turning);
			check(i == 0 ? "heading off with the turns" : "and without them", flying() && gesture() == (i == 0));
			keys(true, true);
			while (waits[i] < 60 && pullLeft(HumanoidArm.RIGHT) < 0.9f) {
				ctx.waitTicks(1);
				waits[i]++;
			}
			keys(true, false);
			land();
			ctx.waitTicks(70);
		}
		check("it pulls him after " + waits[0] + " ticks, " + waits[1] + " without the turns", waits[0] < 24 && waits[0] - waits[1] <= 10);

		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		refill();
		Set<Long> starts = new HashSet<>();
		int flights = 0;
		boolean before = false;
		for (int i = 0; i < 6; i++) {
			jumpTwice();
			for (int t = 0; t < 8; t++) { // a press right after would count with it
				ctx.waitTicks(1);
				HammerSpin.Spin spin = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttached(HammerSpin.SPIN));
				if (spin != null) starts.add(spin.since());
				boolean flies = test(HoverFlight::isUp);
				if (flies && !before) flights++;
				before = flies;
			}
		}
		check("taking off " + flights + " times in a row, it turns " + starts.size() + " time(s)", flights >= 3 && starts.size() == 1);
		land();

		hands(Phase3Items.STORMBREAKER, null);
		ctx.waitTicks(60); // on purpose: long enough after a flight for a hammer to turn again
		check("Stormbreaker does not turn", takeOff() && pulled() && !gesture());
		land();

		// By hand already: it goes on gathering strength, and what it had is not lost.
		hands(MJOLNIR, null);
		ctx.waitTicks(60);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(42);
		boolean up = takeOff();
		float held = throwSpun(false);
		check("spun by hand on the ground, it takes off with its strength (" + held + ")", up && held > 0.95f);
		check("back, unhurt", landed(400) && unhurt() && until(200, () -> holds(MJOLNIR)));
		ctx.waitTicks(60);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		boolean turns = takeOff() && gesture();
		float shown = throwSpun(true);
		check("thrown during the turns of the take-off, it goes as if it did not turn (" + shown + ")", turns && shown == 0f);
		check("back again, unhurt", landed(400) && unhurt() && until(200, () -> holds(MJOLNIR)));

		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with("thor").with("iron_man").withValor(1000));
			maxOut(p, "thor");
		});
		hands(MJOLNIR, null);
		server(p -> dress(p, Phase1Suits.MARK_III));
		refill();
		ctx.waitTicks(60); // on purpose: long enough after a flight for a hammer to turn again
		check("nor does it for a suit", takeOff() && !pulled() && !gesture());
		land();
		thor(true);
	}

	private static boolean drains, watched;

	/** Nothing left to fly with, and nothing that comes back. */
	private void drained(boolean on) {
		drains = on;
		if (watched) return;
		watched = true;
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (drains) for (ServerPlayer p : server.getPlayerList().getPlayers()) p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(com.mcumod.core.abilities.ResourceType.STAMINA, -100000f));
		});
	}

	/** The arm and the hammer are those of the spin, the body is that of the flight; then the pull comes back. */
	private void spunInFlight(boolean off) {
		String hand = off ? "off hand" : "main hand";
		HumanoidArm arm = off ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
		aloft(off, CameraType.THIRD_PERSON_BACK);
		keys(true, true);
		ctx.waitTicks(45);
		double pace = pace();
		float[] pulled = body(arm);
		check(hand + ": pulled to begin with", pullLeft(arm) > 0.9f);
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(25);
		double spunPace = pace();
		float[] spun = body(arm), pose = ctx.computeOnClient(mc -> BodyAnim.standing(mc.player, 1f));
		int first = off ? 5 : 2;
		check(hand + ": spun, its arm stays out to the side (" + pose[first] + ", " + pose[first + 2] + ")", Math.abs(pose[first] + 0.25f) < 0.1f && Math.abs(Math.abs(pose[first + 2]) - 1.15f) < 0.1f);
		check(hand + ": the hammer only turns (" + pullLeft(arm) + ")", spin() != null && spin().raised() == 1f && pullLeft(arm) == 0f);
		check(hand + ": the body flies on, leaning " + spun[2] + " (" + pulled[2] + "), at " + spunPace + " (" + pace + ")",
				flying() && pulled() && spun[0] > 0.9f && Math.abs(spun[2] - pulled[2]) < 5 && Math.abs(spunPace - pace) < 0.05 * pace);
		ctx.getInput().releaseKey(options -> options.keyUse);
		float most = 0, turn = 0, left = 0, from = pose[first];
		int ticks = 0;
		for (int t = 0; t < 50; t++) {
			ctx.waitTicks(1);
			float now = pullLeft(arm), at = ctx.computeOnClient(mc -> BodyAnim.standing(mc.player, 1f))[first];
			most = Math.max(most, Math.abs(now - left));
			turn = Math.max(turn, Math.abs(at - from));
			left = now;
			from = at;
			if (now < 0.9f) ticks++;
		}
		check(hand + ": the pull is back in " + ticks + " ticks, " + most + " and " + turn + " rad in one of them at most", left > 0.9f && ticks > 10 && ticks < 40 && most < 0.4f && turn < 0.6f);
		check(hand + ": still in the air", flying());
		still();
		command("tp @a 60.5 " + y + " 0.5 180 5");
		land();
	}

	private void thrownSpun(boolean off) {
		String hand = off ? "off hand" : "main hand";
		aloft(off, CameraType.THIRD_PERSON_BACK);
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(45);
		boolean up = flying();
		float spun = throwSpun(false);
		check(hand + ": thrown in flight, it leaves with all its strength (" + spun + ")", up && spun > 0.95f);
		check(hand + ": and that ends the flight", !flying() && !test(p -> p.getAbilities().flying) && test(p -> p.hasEffect(MobEffects.SLOW_FALLING)));
		boolean back = until(300, () -> test(p -> p.getInventory().countItem(MJOLNIR) == 1));
		check(hand + ": it comes back, and he comes down unhurt", back && landed(500) && unhurt());
	}

	/** In flight, away from everything, with no turn left of the take-off. */
	private void aloft(boolean off, CameraType camera) {
		thor(true);
		hands(off ? null : MJOLNIR, off ? MJOLNIR : null);
		view(camera, 180, 5);
		takeOff();
		command("tp @a 60.5 " + (y + 30) + " 0.5 180 0");
		until(80, () -> spin() == null);
		ctx.waitTicks(10);
	}

	/** Lets go of both buttons, and says how strongly it left; -1 when it did not. */
	private float throwSpun(boolean sneaks) {
		if (sneaks) ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(sneaks ? 2 : 0);
		ctx.getInput().holdKey(options -> options.keyAttack);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		ctx.getInput().releaseKey(options -> options.keyShift);
		float[] spun = {-1f};
		for (int t = 0; t < 5 && spun[0] < 0; t++) {
			ctx.waitTicks(1);
			spun[0] = sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase1Entities.THROWN_MJOLNIR, e -> true).stream().findFirst().map(ThrownMjolnir::spun).orElse(-1f));
		}
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(2);
		return spun[0];
	}

	private HammerSpinView.Frame spin() {
		return ctx.computeOnClient(mc -> HammerSpinView.frame(mc.player, 1f));
	}

	/** Turning by itself, for both sides. */
	private boolean gesture() {
		return test(p -> p.getAttached(HammerSpin.SPIN) instanceof HammerSpin.Spin spin && spin.isGesture())
				&& ctx.computeOnClient(mc -> mc.player.getAttached(HammerSpin.SPIN) instanceof HammerSpin.Spin spin && spin.isGesture());
	}

	/** How much the weapon in that arm is seen pulling. */
	private float pullLeft(HumanoidArm arm) {
		return ctx.computeOnClient(mc -> HammerSpinView.pullLeft(HammerSpinView.frame(mc.player, 1f), arm, BodyAnim.pull(mc.player, arm, 1f)));
	}

	/** Blocks a tick, over ten of them that are alike: how long it takes to gather speed depends on when the server knows. */
	private double pace() {
		double[] steps = new double[10];
		double at = ctx.computeOnClient(mc -> mc.player.getZ());
		int alike = 0;
		StringBuilder path = new StringBuilder();
		for (int t = 0; t < 120 && alike < steps.length; t++) {
			ctx.waitTicks(1);
			double now = ctx.computeOnClient(mc -> mc.player.getZ()), step = at - now;
			if (alike > 0 && Math.abs(step - steps[alike - 1]) > 0.01) alike = 0;
			steps[alike++] = step;
			at = now;
			path.append(String.format(java.util.Locale.ROOT, " %.2f", step));
		}
		if (alike < steps.length) McuMod.LOGGER.info("[check] note: never at a steady pace:{}", path);
		return java.util.Arrays.stream(steps, 0, alike).average().orElse(0);
	}

	private void bothLook() {
		for (boolean off : new boolean[]{false, true}) {
			String name = off ? "both_off_hand" : "both";
			for (boolean fast : new boolean[]{false, true}) {
				aloft(off, CameraType.THIRD_PERSON_BACK);
				server(p -> dress(p, Costumes.ASGARDIAN));
				String how = name + (fast ? "_fast" : "_hover");
				if (fast) keys(true, true);
				follow(off, 25);
				ctx.getInput().holdKey(options -> options.keyUse);
				for (int i = 0; i < 4; i++) {
					follow(off, i == 0 ? 3 : 12);
					shot(how + "_spun_" + i);
				}
				ctx.getInput().releaseKey(options -> options.keyUse);
				for (int i = 0; i < 6; i++) {
					follow(off, 5);
					shot(how + "_after_" + i);
				}
				FixedCamera.leave(ctx);
				keys(true, false);

				aloft(off, CameraType.FIRST_PERSON);
				if (fast) keys(true, true);
				ctx.waitTicks(25);
				shot(how + "_own_before");
				ctx.getInput().holdKey(options -> options.keyUse);
				for (int i = 0; i < 4; i++) {
					ctx.waitTicks(i == 0 ? 3 : 12);
					shot(how + "_own_" + i);
				}
				ctx.getInput().releaseKey(options -> options.keyUse);
				for (int i = 0; i < 6; i++) {
					ctx.waitTicks(5);
					shot(how + "_own_after_" + i);
				}
				keys(true, false);
				ctx.waitTicks(20);
				command("tp @a 60.5 " + y + " 0.5 180 5");
				land();
			}
		}
		for (CameraType camera : new CameraType[]{CameraType.THIRD_PERSON_BACK, CameraType.FIRST_PERSON}) {
			thor(true);
			hands(MJOLNIR, null);
			ctx.waitTicks(40);
			view(camera, 180, 5);
			String name = camera.isFirstPerson() ? "both_leaves_own_" : "both_leaves_";
			jumpTwice();
			for (int i = 0; i < 12; i++) {
				if (i == 5) keys(true, true);
				if (camera.isFirstPerson()) ctx.waitTicks(3);
				else follow(false, 3);
				shot(name + String.format("%02d", i));
			}
			keys(true, false);
			if (!camera.isFirstPerson()) FixedCamera.leave(ctx);
			land();
		}
	}

	private void follow(boolean off, int ticks) {
		for (int t = 0; t < ticks; t++) {
			alongside(off); // a camera sees nothing before its first tick
			ctx.waitTicks(1);
		}
	}

	/** From the side of the hammer, a little ahead. */
	private void alongside(boolean off) {
		watched(p -> p.add(off ? -3.4 : 3.4, 0.9, -2.6));
	}

	// ---------------------------------------------------------------------------------------------- films

	private static boolean films(String name) {
		String only = System.getenv().getOrDefault("MCU_FILM", "");
		return only.isEmpty() || only.contains(name);
	}

	private void films() {
		if (films("decollage")) {
			thor(true);
			hands(MJOLNIR, null);
			server(p -> dress(p, Costumes.ASGARDIAN));
			view(CameraType.THIRD_PERSON_BACK, 180, 0);
			// Goes up with him, a little below, and lets him draw ahead as he heads off.
			Runnable watch = () -> watched(p -> new Vec3(57.4, Math.max(y + 0.9, p.y - 0.9), -2.6 + 0.75 * Math.min(0, p.z + 2.6)));
			watch.run();
			ctx.waitTicks(10);
			Film film = Film.start(ctx, "vol-thor-decollage");
			for (int t = 0; t < 52; t++) {
				if (t == 10 || t == 12) ctx.getInput().holdKey(options -> options.keyJump);
				if (t == 11 || t == 21) ctx.getInput().releaseKey(options -> options.keyJump);
				if (t == 30) keys(true, true);
				watch.run();
				film.roll(1);
				if (t == 20) check("filmed taking off", flying());
			}
			film.stop();
			cut();
		}
		if (films("croisiere")) {
			thor(true);
			hands(MJOLNIR, null);
			server(p -> dress(p, Costumes.ASGARDIAN));
			view(CameraType.THIRD_PERSON_BACK, 180, 0);
			takeOff();
			command("tp @a 60.5 " + (y + 9) + " 0.5 180 0");
			until(80, () -> spin() == null); // the turns of the take-off
			ctx.waitTicks(15);
			beside();
			Film film = Film.start(ctx, "vol-thor-croisiere");
			for (int t = 0; t < 120; t++) {
				if (t == 8) keys(false, true);
				if (t == 38) keys(true, true);
				if (t >= 62 && t < 74) turn(6);
				if (t >= 80 && t < 98) turn(-6);
				if (t == 104) keys(true, false);
				beside();
				film.roll(1);
			}
			film.stop();
			check("filmed cruising", flying());
			cut();
		}
		if (films("plongee")) {
			thor(true);
			hands(Phase3Items.STORMBREAKER, null);
			server(p -> dress(p, Costumes.ASGARDIAN));
			view(CameraType.THIRD_PERSON_BACK, 180, 0);
			clearTargets();
			golem(63, -8.5);
			golem(64, -4);
			golem(59.5, -11);
			takeOff();
			command("tp @a 60.5 " + (y + 15) + " 0.5 180 0");
			ctx.waitTicks(15);
			float hp = health();
			// Falls with him, and stops above the grass.
			Runnable watch = () -> watched(p -> new Vec3(55.2, Math.max(y + 1.6, p.y + 0.4), -3.2));
			watch.run();
			ctx.waitTicks(10);
			Film film = Film.start(ctx, "vol-thor-plongee");
			for (int t = 0; t < 50; t++) {
				if (t >= 10 && t < 18) ctx.runOnClient(mc -> mc.player.setXRot(mc.player.getXRot() + 8));
				if (t == 18) ctx.getInput().holdKey(Keys.UTILITY);
				if (t == 19) ctx.getInput().releaseKey(Keys.UTILITY);
				watch.run();
				film.roll(1);
			}
			film.stop();
			check("filmed diving (" + (hp - health()) + ")", health() < hp);
			cut();
			clearTargets();
		}
	}

	private void turn(float degrees) {
		ctx.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + degrees));
	}

	/** The camera flies along, a little ahead and to the right, whichever way they turn. */
	private void beside() {
		watched(p -> p.add(4.2, 0.7, -2.4));
	}

	/** Looked at from there, where they will be in the next picture. */
	private void watched(UnaryOperator<Vec3> from) {
		Vec3 next = ctx.computeOnClient(mc -> mc.player.position().scale(2).subtract(mc.player.xo, mc.player.yo, mc.player.zo).add(0, 1, 0));
		FixedCamera.follow(ctx, from.apply(next), next, 70);
	}

	private void cut() {
		keys(true, false);
		FixedCamera.leave(ctx);
		if (flying()) land();
	}

	// ---------------------------------------------------------------------------------------------- helpers

	private static String name(Item weapon) {
		return weapon == MJOLNIR ? "mjolnir" : "stormbreaker";
	}

	private void thor(boolean learnt) {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.grantPath(p, "thor");
			p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(1000));
			if (learnt) maxOut(p, "thor");
		});
		ctx.waitTicks(12); // their health goes up with it
		server(p -> p.setHealth(p.getMaxHealth()));
	}

	/** Only that, on the ground, with all their strength and nothing still on its way. */
	private void hands(Item main, Item off) {
		until(60, () -> sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase1Entities.THROWN_MJOLNIR, e -> true).isEmpty()));
		server(p -> {
			p.getInventory().clearContent();
			p.setItemInHand(InteractionHand.MAIN_HAND, main == null ? ItemStack.EMPTY : new ItemStack(main));
			p.setItemInHand(InteractionHand.OFF_HAND, off == null ? ItemStack.EMPTY : new ItemStack(off));
			p.removeAllEffects();
			p.setHealth(p.getMaxHealth());
		});
		refill();
		ctx.waitTicks(25);
	}

	/** Whatever key it is bound to. */
	@Override
	void jumpTwice() {
		for (int i = 0; i < 2; i++) {
			ctx.getInput().holdKey(options -> options.keyJump);
			ctx.waitTicks(1);
			ctx.getInput().releaseKey(options -> options.keyJump);
			ctx.waitTicks(1);
		}
	}

	/** Full of strength, by the keys. */
	private boolean takeOff() {
		refill();
		ctx.waitTicks(12);
		jumpTwice();
		ctx.waitTicks(4);
		return flying();
	}

	private String onServer(java.util.function.Function<net.minecraft.server.level.ServerPlayer, String> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.getPlayerList().getPlayers().getFirst()));
	}

	private boolean flying() {
		return test(p -> p.getAbilities().flying) && ctx.computeOnClient(mc -> mc.player.getAbilities().flying);
	}

	private boolean pulled() {
		return test(HoverFlight::isPulled) && ctx.computeOnClient(mc -> HoverFlight.isPulled(mc.player));
	}

	private void land() {
		if (flying()) jumpTwice();
		landed(400);
		ctx.waitTicks(2);
	}

	private boolean landed(int ticks) {
		boolean down = until(ticks, () -> test(p -> p.onGround() && p.getY() < y + 2)); // a teleport says so too, high up
		ctx.waitTicks(3); // the harm it does may come a tick later
		return down;
	}

	private boolean unhurt() {
		return test(p -> p.isAlive() && p.getHealth() == p.getMaxHealth());
	}

	private int stamina(float left) {
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.STAMINA, left)));
		return Math.round(left);
	}

	private void keys(boolean fast, boolean down) {
		if (!down) {
			ctx.getInput().releaseKey(options -> options.keyUp);
			ctx.getInput().releaseKey(options -> options.keySprint);
			return;
		}
		if (fast) ctx.getInput().holdKey(options -> options.keySprint);
		ctx.getInput().holdKey(options -> options.keyUp);
	}

	private void forward(boolean fast, int ticks) {
		keys(fast, true);
		ctx.waitTicks(ticks);
	}

	private void still() {
		keys(true, false);
		ctx.waitTicks(25);
	}
}
