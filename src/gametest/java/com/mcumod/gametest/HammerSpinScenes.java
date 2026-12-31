package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.anim.HammerSpinView;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.entity.ReturningWeapon;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.HammerSpin;
import com.mcumod.phases.phase1.ability.SpinMotion;
import com.mcumod.phases.phase1.ability.SpunThrow;
import com.mcumod.phases.phase1.entity.ThrownMjolnir;
import com.mcumod.phases.phase1.item.Costumes;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.item.Phase3Items;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Mjolnir spun with the right button held, and what a throw is worth after it: the real mouse, and numbers read on the server. */
final class HammerSpinScenes extends HeroScenes {

	private static final KeyMapping LEFT = Keys.ATTACK, RIGHT = Keys.USE;

	private static final AtomicInteger BLOWS = new AtomicInteger();

	/** The last weapon thrown, followed at every tick of the server. */
	private static final class Flight {
		static ReturningWeapon weapon;
		static Vec3 from;
		static double speed, farthest;
		static float spun;
		static int thrown;
		private static boolean watching;

		static void watch() {
			if (watching) return;
			watching = true;
			AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
				if (!level.isClientSide()) BLOWS.incrementAndGet();
				return InteractionResult.PASS;
			});
			ServerTickEvents.END_SERVER_TICK.register(server -> {
				for (var level : server.getAllLevels()) {
					for (Entity e : level.getAllEntities()) {
						if (!(e instanceof ReturningWeapon flying)) continue;
						if (flying != weapon) {
							weapon = flying;
							thrown++;
							from = flying.getOwner() == null ? flying.position() : flying.getOwner().getEyePosition();
							speed = flying.getDeltaMovement().length();
							farthest = 0;
							spun = flying instanceof ThrownMjolnir hammer ? hammer.spun() : 0f;
						}
						farthest = Math.max(farthest, flying.position().distanceTo(from));
					}
				}
			});
		}
	}

	private HammerSpinScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		Flight.watch();
		String part = Played.part("");
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			int ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			HammerSpinScenes scenes = new HammerSpinScenes(ctx, sp, ground);
			scenes.command("gamerule spawn_mobs false");
			scenes.command("time set noon");
			scenes.command("gamemode survival @a");
			if (part.isEmpty() || part.equals("rules")) scenes.rules();
			if (part.isEmpty() || part.equals("throws")) scenes.throwing();
			if (part.isEmpty() || part.equals("look")) scenes.look();
			if (part.equals("films")) scenes.films();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ---------------------------------------------------------------------------------------------- rules

	private void rules() {
		thor();
		hands(Phase1Items.MJOLNIR, null);
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		float stamina = stamina();
		smooth();
		check("spinning costs nothing, and the hammer stays in hand", stamina() >= stamina && holds(Phase1Items.MJOLNIR) && Flight.weapon == null);
		pace();

		// Whatever ends it.
		hold(RIGHT, 15);
		check("it spins again", spins());
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(3));
		ctx.waitTicks(4);
		check("another slot ends it at once", soon(10, () -> !shown()));
		release(RIGHT);
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		ctx.waitTicks(4);

		hold(RIGHT, 15);
		ctx.getInput().pressKey(options -> options.keyDrop);
		ctx.waitTicks(4);
		soon(10, () -> !shown() && resting() == 1);
		check("so does dropping it (" + resting() + " on the ground)", !shown() && !holds(Phase1Items.MJOLNIR) && resting() == 1);
		check("the empty hand is at rest", !test(p -> p.isUsingItem()));
		release(RIGHT);
		command("kill @e[type=mcu:resting_mjolnir]");

		hands(Phase1Items.MJOLNIR, null);
		hold(RIGHT, 15);
		server(p -> p.setAttached(McuAttachments.WEBBED, p.level().getGameTime() + 40));
		ctx.waitTicks(3);
		check("webs hold it back", soon(20, () -> !spins() && !test(p -> p.isUsingItem())));
		ctx.waitTicks(20); // on purpose: it would spin again by then
		check("the button still held changes nothing to it", !shown());
		release(RIGHT);
		ctx.waitTicks(30);

		hold(RIGHT, 15);
		command("execute in minecraft:the_nether run tp @a 0.5 128 0.5 180 0");
		ctx.waitTicks(2);
		release(RIGHT);
		until(400, () -> test(p -> p.level().dimension() == Level.NETHER));
		ctx.waitTicks(5);
		check("it does not follow into another world", soon(40, () -> !shown() && holds(Phase1Items.MJOLNIR)));
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 5");
		until(400, () -> test(p -> p.level().dimension() == Level.OVERWORLD));
		ctx.waitTicks(20);

		hold(RIGHT, 15);
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(-1000)));
		ctx.waitTicks(15);
		check("a hammer that no longer obeys stops turning", soon(40, () -> !spins() && !test(p -> p.isUsingItem())));
		release(RIGHT);
		command("kill @e[type=mcu:resting_mjolnir]");

		// What right click already did.
		thor();
		hands(Phase1Items.MJOLNIR, Phase1Items.VIBRANIUM_SHIELD);
		hold(RIGHT, 12);
		check("a shield in the other hand guards", test(p -> p.isBlocking()) && !shown());
		release(RIGHT);
		hands(Phase3Items.STORMBREAKER, null);
		hold(RIGHT, 12);
		check("Stormbreaker does not spin", !shown() && !test(p -> p.isUsingItem()));
		release(RIGHT);
		hands(null, Phase1Items.MJOLNIR);
		hold(RIGHT, 12);
		check("the other hand spins it too, when it is alone", spins() && test(p -> p.getAttached(HammerSpin.SPIN).offHand()));
		release(RIGHT);
		ctx.waitTicks(30);

		hands(Phase1Items.MJOLNIR, null);
		lever();
		hold(RIGHT, 3);
		check("a lever is still pulled", pulled() && !shown());
		release(RIGHT);
		command("setblock 60 " + (y + 1) + " -1 minecraft:air");
		ctx.waitTicks(3);

		// The button is still down when the hammer has left: the empty hand must do nothing with it.
		hands(Phase1Items.MJOLNIR, null);
		hold(RIGHT, 20);
		int thrown = Flight.thrown;
		hold(LEFT, 2);
		release(LEFT);
		lever();
		check("left click throws it, standing", Flight.thrown == thrown + 1);
		ctx.waitTicks(10); // on purpose: a hand that uses what is in front of it does so every four ticks
		check("the empty hand pulls no lever", !pulled());
		check("it comes back", until(200, () -> holds(Phase1Items.MJOLNIR)));
		ctx.waitTicks(10); // on purpose: it would spin by then
		check("and waits for the button to be pressed again", !shown());
		release(RIGHT);
		command("setblock 60 " + (y + 1) + " -1 minecraft:air");
		ctx.waitTicks(3);
		hold(RIGHT, 10);
		check("which spins it", spins());
		release(RIGHT);
		ctx.waitTicks(30);

		// The gesture without the button, as the take-off shows it.
		refill();
		server(p -> HammerSpin.show(p, 12));
		check("shown for a moment, it turns", soon(30, () -> shown() && ctx.computeOnClient(mc -> HammerSpinView.frame(mc.player, 0f)) instanceof HammerSpinView.Frame frame && frame.speed() > 0.15f));
		throwHeld(3);
		check("and charges nothing (" + Flight.spun + ")", Flight.spun == 0f);
		until(200, () -> holds(Phase1Items.MJOLNIR));
		server(p -> HammerSpin.show(p, 12));
		ctx.waitTicks(40);
		check("it stops by itself", soon(60, () -> !shown()));

		quick();
		hold(RIGHT, 15);
		command("kill @a");
		ctx.waitTicks(5);
		check("nor does it survive its master", soon(40, () -> !shown()));
		release(RIGHT);
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.waitTicks(20);
		command("kill @e[type=mcu:resting_mjolnir]");
	}

	/** From rest to full speed and back, as drawn: each tick begins where the one before ended, and never goes faster than it can. */
	private void smooth() {
		ctx.getInput().holdKey(RIGHT);
		float ends = 0f, jump = 0f, fastest = 0f, highest = 0f;
		boolean first = true;
		for (int i = 0; i < 90; i++) {
			if (i == 55) ctx.getInput().releaseKey(RIGHT);
			ctx.waitTicks(1);
			float[] seen = ctx.computeOnClient(mc -> {
				HammerSpinView.Frame from = HammerSpinView.frame(mc.player, 0f), to = HammerSpinView.frame(mc.player, 1f);
				return from == null || to == null ? null : new float[]{from.angle(), to.angle(), to.speed()};
			});
			if (seen == null) continue;
			if (!first) jump = Math.max(jump, apart(seen[0], ends));
			first = false;
			ends = seen[1];
			fastest = Math.max(fastest, apart(seen[0], seen[1]));
			highest = Math.max(highest, seen[2]);
			if (i == 50) check("full speed is reached (" + seen[2] + ")", seen[2] == 1f && spins());
		}
		check("no jump on the screen from start to end (" + jump + " degrees)", !first && jump < 0.5f);
		check("never faster than it can (" + fastest + ")", fastest < SpinMotion.FASTEST * 1.1f && highest == 1f);
		check("it stopped hanging down (" + ends + ")", apart(ends, 0f) < 1f && !shown());
	}

	private static float apart(float a, float b) {
		return (float) Math.abs(Math.IEEEremainder(a - b, 360));
	}

	/** The same way walked, and run, spinning or not. */
	private void pace() {
		for (boolean runs : new boolean[]{false, true}) {
			double plain = walked(runs, false), spinning = walked(runs, true);
			check(String.format(Locale.ROOT, "%s at the same speed while it spins (%.2f, %.2f)", runs ? "runs" : "walks", plain, spinning), plain > 3 && Math.abs(spinning / plain - 1) < 0.03);
		}
	}

	private double walked(boolean runs, boolean spinning) {
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		if (spinning) hold(RIGHT, 10);
		if (runs) ctx.getInput().holdKey(options -> options.keySprint);
		ctx.getInput().holdKey(options -> options.keyUp);
		// Their own game counts these ticks: the server may be one behind. At full speed only, which takes as long as it takes the server to know.
		double[] steps = new double[20];
		double at = ownZ();
		for (int i = 0, steady = 0; i < 100 && steady < steps.length; i++) {
			ctx.waitTicks(1);
			double now = ownZ(), step = Math.abs(now - at);
			if (steady > 0 && Math.abs(step - steps[steady - 1]) > 0.002) steady = 0;
			steps[steady++] = step;
			at = now;
		}
		double way = java.util.Arrays.stream(steps).sum();
		if (spinning) check("still spinning on the way", spins());
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.getInput().releaseKey(options -> options.keySprint);
		release(RIGHT);
		ctx.waitTicks(30);
		return way;
	}

	private double ownZ() {
		return ctx.computeOnClient(mc -> mc.player.getZ());
	}

	/** Buttons that go up and down in the same tick: one throw at most, never a blow with it, and the hammer always back in hand. */
	private void quick() {
		command("fill 60 " + (y + 1) + " -2 60 " + (y + 1) + " -1 minecraft:air");
		target(-1.8);
		view(CameraType.FIRST_PERSON, 180, 10);

		hands(Phase1Items.MJOLNIR, null);
		int thrown = Flight.thrown, blows = BLOWS.get();
		hold(RIGHT, 20);
		ctx.getInput().releaseKey(RIGHT);
		ctx.getInput().holdKey(LEFT);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(LEFT);
		once("thrown as the other button goes up", thrown, blows, 1);
		check("with what it had gathered (" + Flight.spun * 40 + ")", Flight.spun * 40 >= 17);

		thrown = Flight.thrown;
		hold(RIGHT, 20);
		for (int i = 0; i < 6; i++) {
			click(LEFT);
			if (i > 2) ctx.waitTicks(1);
		}
		ctx.getInput().releaseKey(RIGHT);
		once("clicked six times in four ticks", thrown, -1, 1);

		thrown = Flight.thrown;
		blows = BLOWS.get();
		hold(RIGHT, 45);
		release(RIGHT);
		ctx.waitTicks(4);
		click(LEFT);
		once("clicked while it slows down", thrown, blows, 1);
		check("with what is left of it (" + Flight.spun * 40 + ")", Flight.spun > 0.4 && Flight.spun < 0.95);

		thrown = Flight.thrown;
		blows = BLOWS.get();
		click(RIGHT);
		once("a very short press throws nothing", thrown, blows, 0);
		check("and leaves nothing turning", !shown() && !test(p -> p.isUsingItem()));

		thrown = Flight.thrown;
		hold(RIGHT, 1);
		ctx.getInput().releaseKey(RIGHT);
		click(LEFT);
		once("a click just after a very short press", thrown, blows, 1);
		check("that is a plain throw (" + Flight.spun * 40 + ")", Flight.spun * 40 <= 3);

		thrown = Flight.thrown;
		click(RIGHT);
		click(LEFT);
		once("both at the same instant", thrown, -1, 0);
		target(-1.8); // all these throws have been the end of the first one
		ctx.waitTicks(5);
		blows = BLOWS.get();
		float whole = health();
		click(LEFT);
		once("a click alone", thrown, -1, 0);
		check("is a blow of the hammer (" + (BLOWS.get() - blows) + ", " + (whole - health()) + ")", BLOWS.get() == blows + 1 && health() < whole);
		clearTargets();
	}

	/** Down and up again before the game looks. */
	private void click(KeyMapping button) {
		ctx.getInput().holdKey(button);
		ctx.getInput().releaseKey(button);
	}

	/** @param blows as many as before, or -1 when the empty hand may strike */
	private void once(String what, int thrown, int blows, int times) {
		ctx.waitTicks(30);
		boolean back = until(200, () -> holds(Phase1Items.MJOLNIR));
		int flew = Flight.thrown - thrown, struck = BLOWS.get() - blows;
		check(what + ": " + flew + " throw(s), " + (blows < 0 ? "" : struck + " blow(s), ") + "one hammer", back && flew == times && (blows < 0 || struck == 0)
				&& test(p -> p.getInventory().countItem(Phase1Items.MJOLNIR) == 1) && resting() == 0);
		refill();
		ctx.waitTicks(30);
	}

	private void lever() {
		command("setblock 60 " + (y + 1) + " -2 minecraft:stone");
		command("setblock 60 " + (y + 1) + " -1 minecraft:lever[face=wall,facing=south]");
		ctx.waitTicks(4);
	}

	private boolean pulled() {
		return test(p -> {
			var state = p.level().getBlockState(new BlockPos(60, y + 1, -1));
			return state.hasProperty(LeverBlock.POWERED) && state.getValue(LeverBlock.POWERED);
		});
	}

	// ---------------------------------------------------------------------------------------------- throws

	/** What a throw did: health lost by a monster, blocks before it turned back, speed as it left. */
	private record Blow(float damage, double distance, double speed, float spun) {
	}

	private void throwing() {
		thor();
		sp.getServer().runOnServer(s -> { // far enough for the longest throw, whatever this computer is set to
			s.getPlayerList().setViewDistance(12);
			s.getPlayerList().setSimulationDistance(10);
		});
		ctx.waitTicks(100);
		Blow plain = blow(-1);
		tell("without spinning", plain, plain);
		check("a plain throw goes as far as before", Math.abs(plain.distance - SpunThrow.after(0).reach()) < 2.5);
		for (int held : new int[]{1, 20, 45}) {
			Blow spun = blow(held);
			SpunThrow worth = SpunThrow.after(spun.spun * SpinMotion.FULL_AFTER);
			tell("spun for " + held + " ticks", spun, plain);
			check("charged by as many ticks as the server counted (" + spun.spun * SpinMotion.FULL_AFTER + ")", Math.abs(spun.spun * SpinMotion.FULL_AFTER - Math.min(40, held)) <= 3);
			check("its blow is worth " + worth.damage(), Math.abs(spun.damage / plain.damage - worth.damage()) < 0.02);
			check("its speed " + worth.speed(), Math.abs(spun.speed / plain.speed - worth.speed()) < 0.03);
			check("its distance " + worth.distance(), Math.abs(spun.distance / plain.distance - worth.distance()) < 0.06);
		}
		check("it always came back", holds(Phase1Items.MJOLNIR));

		// Where the world ends sooner than the throw.
		sp.getServer().runOnServer(s -> {
			s.getPlayerList().setViewDistance(3);
			s.getPlayerList().setSimulationDistance(3);
		});
		ctx.waitTicks(60);
		Flight.weapon = null;
		view(CameraType.THIRD_PERSON_BACK, 180, -20);
		hold(RIGHT, 45);
		hold(LEFT, 2);
		release(LEFT);
		release(RIGHT);
		check("it does not get lost where nothing lives", until(300, () -> holds(Phase1Items.MJOLNIR)));
		McuMod.LOGGER.info("[note] with three chunks around, it turned back after {} blocks", Flight.farthest);
		sp.getServer().runOnServer(s -> {
			s.getPlayerList().setViewDistance(12);
			s.getPlayerList().setSimulationDistance(10);
		});
		ctx.waitTicks(60);

		// The three weapons, by the same gesture, on foot and in the air.
		for (boolean flies : new boolean[]{false, true}) {
			if (flies) command("gamemode creative @a");
			for (Item weapon : new Item[]{Phase1Items.VIBRANIUM_SHIELD, Phase1Items.MJOLNIR, Phase3Items.STORMBREAKER}) {
				hands(weapon, null);
				monster();
				view(CameraType.THIRD_PERSON_BACK, 180, flies ? 15 : 3);
				server(p -> {
					p.getAbilities().flying = flies;
					p.onUpdateAbilities();
				});
				if (flies) command("tp @a 60.5 " + (y + 3) + " 0.5 180 22");
				ctx.waitTicks(5);
				float hp = monsterHealth();
				throwHeld(20);
				float lost = hp - monsterHealth();
				check("thrown " + (flies ? "in flight" : "on foot") + ", " + weapon + " hurts a monster (" + lost + ")", lost > 5);
				check("and comes back", until(200, () -> holds(weapon)));
			}
		}
		hands(Phase1Items.MJOLNIR, null);
		monster();
		command("tp @a 60.5 " + (y + 3) + " 0.5 180 22");
		ctx.waitTicks(5);
		float hp = monsterHealth();
		hold(RIGHT, 45);
		hold(LEFT, 2);
		release(LEFT);
		release(RIGHT);
		ctx.waitTicks(20);
		soon(40, () -> hp - monsterHealth() > 5 && Flight.spun == 1f);
		check("spun in flight too (" + (hp - monsterHealth()) + ", charge " + Flight.spun + ")", hp - monsterHealth() > 5 && Flight.spun == 1f);
		until(200, () -> holds(Phase1Items.MJOLNIR));
		command("gamemode survival @a");
		clearMonster();
	}

	private void tell(String what, Blow blow, Blow plain) {
		McuMod.LOGGER.info("[note] {}: damage {} (x{}), distance {} (x{}), speed {} (x{})", what, blow.damage, blow.damage / plain.damage,
				Math.round(blow.distance * 10) / 10.0, Math.round(100 * blow.distance / plain.distance) / 100.0, Math.round(blow.speed * 100) / 100.0, Math.round(100 * blow.speed / plain.speed) / 100.0);
	}

	/** One throw at a monster, one into the open air. @param held ticks the right button is held before, or -1 for sneak + left click */
	private Blow blow(int held) {
		hands(Phase1Items.MJOLNIR, null);
		monster();
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		float hp = monsterHealth();
		let(held);
		check("the monster is struck", until(60, () -> monsterHealth() < hp));
		float lost = hp - monsterHealth();
		until(300, () -> holds(Phase1Items.MJOLNIR));
		clearMonster();
		hands(Phase1Items.MJOLNIR, null);
		view(CameraType.THIRD_PERSON_BACK, 180, -20);
		Flight.weapon = null;
		let(held);
		check("back in hand", until(300, () -> holds(Phase1Items.MJOLNIR)));
		return new Blow(lost, Flight.farthest, Flight.speed, Flight.spun);
	}

	private void let(int held) {
		if (held < 0) {
			throwHeld(1);
			return;
		}
		hold(RIGHT, held);
		hold(LEFT, 2);
		release(LEFT);
		release(RIGHT);
	}

	/** Health to spare, and it stays there. */
	private void monster() {
		clearMonster();
		command("summon minecraft:ravager 60.5 " + y + " -7 {NoAI:1b,Tags:[spun]}");
		ctx.waitTicks(3);
	}

	private void clearMonster() {
		sp.getServer().runOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, e -> true).forEach(Entity::discard));
	}

	private float monsterHealth() {
		return sp.getServer().computeOnServer(s -> (float) s.overworld().getEntities(EntityTypes.RAVAGER, e -> true).stream().mapToDouble(LivingEntity::getHealth).sum());
	}

	// ---------------------------------------------------------------------------------------------- looks

	private void look() {
		thor();
		hands(Phase1Items.MJOLNIR, null);
		plainScreen();
		view(CameraType.FIRST_PERSON, 180, 0);
		shot("hs_own_held");
		ctx.getInput().holdKey(RIGHT);
		for (int i = 0; i < 5; i++) {
			ctx.waitTicks(i < 4 ? 4 : 35);
			shot("hs_own_" + i);
		}
		release(RIGHT);
		ctx.waitTicks(8);
		shot("hs_own_stops");
		ctx.waitTicks(30);

		Vec3 body = new Vec3(60.5, y + 1.1, 0.5);
		Vec3[] places = {new Vec3(0, 0.3, -4), new Vec3(4, 0.3, 0), new Vec3(0, 0.6, 4), new Vec3(2.8, 0.5, -2.8)};
		String[] names = {"front", "side", "behind", "quarter"};
		for (int i = 0; i < places.length; i++) {
			view(CameraType.THIRD_PERSON_BACK, 180, 0);
			FixedCamera.place(ctx, body.add(places[i]), body, 50);
			straight();
			hold(RIGHT, 14);
			shot("hs_" + names[i] + "_slow");
			ctx.waitTicks(30);
			shot("hs_" + names[i] + "_full");
			release(RIGHT);
			ctx.waitTicks(10);
			shot("hs_" + names[i] + "_stops");
			ctx.waitTicks(20);
			FixedCamera.leave(ctx);
		}
		for (boolean sneaks : new boolean[]{true, false}) {
			mainArm(sneaks ? HumanoidArm.RIGHT : HumanoidArm.LEFT);
			if (sneaks) ctx.getInput().holdKey(options -> options.keyShift);
			FixedCamera.place(ctx, body.add(sneaks ? places[3] : new Vec3(-2.8, 0.5, -2.8)), body, 50);
			straight();
			hold(RIGHT, 45);
			shot(sneaks ? "hs_sneaking" : "hs_left_handed");
			release(RIGHT);
			ctx.getInput().releaseKey(options -> options.keyShift);
			ctx.waitTicks(30);
			FixedCamera.leave(ctx);
		}
		view(CameraType.FIRST_PERSON, 180, 0);
		hold(RIGHT, 45);
		shot("hs_own_left_handed");
		release(RIGHT);
		ctx.waitTicks(30);
		mainArm(HumanoidArm.RIGHT);
		for (String time : new String[]{"noon", "midnight"}) {
			command("time set " + time);
			hands(Phase1Items.MJOLNIR, null);
			if (time.equals("noon")) server(p -> dress(p, Costumes.ASGARDIAN));
			view(CameraType.THIRD_PERSON_BACK, 180, -8);
			FixedCamera.place(ctx, body.add(4.5, 1, 3), body.add(0, 0.6, -3), 60);
			straight();
			hold(RIGHT, 45);
			for (int i = 0; i < 4; i++) {
				shot("hs_" + time + "_" + i);
				ctx.waitTicks(1);
			}
			ctx.getInput().holdKey(LEFT);
			for (int i = 0; i < 5; i++) {
				ctx.waitTicks(1);
				shot("hs_" + time + "_trail_" + i);
			}
			release(LEFT);
			release(RIGHT);
			check("back in hand", until(300, () -> holds(Phase1Items.MJOLNIR)));
			FixedCamera.leave(ctx);
			if (time.equals("midnight")) continue;
			for (int i = 0; i < 3; i++) {
				FixedCamera.place(ctx, body.add(new Vec3[]{places[0], places[2], new Vec3(2.8, 0.5, 2.8)}[i]), body, 50);
				straight();
				hold(RIGHT, 30);
				for (int k = 0; k < 4; k++) {
					shot("hs_costume_" + i + k);
					ctx.waitTicks(1);
				}
				release(RIGHT);
				ctx.waitTicks(30);
				FixedCamera.leave(ctx);
			}
			view(CameraType.FIRST_PERSON, 180, 0);
			hold(RIGHT, 45);
			shot("hs_costume_own");
			release(RIGHT);
			ctx.waitTicks(30);
		}
		command("time set noon");
	}

	private void mainArm(HumanoidArm arm) {
		ctx.runOnClient(mc -> {
			mc.options.mainHand().set(arm);
			mc.options.broadcastOptions();
		});
		ctx.waitTicks(10);
		check("the main arm is the " + arm, soon(40, () -> ctx.computeOnClient(mc -> mc.player.getMainArm() == arm)));
	}

	/** The body faces where the head looks, as after a few steps. */
	private void straight() {
		ctx.runOnClient(mc -> mc.player.setYBodyRot(mc.player.getYRot()));
		ctx.waitTicks(1);
	}

	/** Nothing over the picture but what is always there. */
	private void plainScreen() {
		ctx.waitTicks(40);
		ctx.runOnClient(mc -> {
			mc.gui.toastManager().clear();
			mc.gui.hud.getChat().clearMessages(false);
		});
	}

	// ---------------------------------------------------------------------------------------------- films

	private boolean films(String name) {
		String wanted = System.getenv().getOrDefault("MCU_FILM", "");
		return wanted.isEmpty() || wanted.equals(name);
	}

	private void films() {
		thor();
		hands(Phase1Items.MJOLNIR, null);
		plainScreen();
		Vec3 body = new Vec3(60.5, y + 1.1, 0.5);
		if (films("mjolnir-tourne-3e")) {
			hands(Phase1Items.MJOLNIR, null);
			view(CameraType.THIRD_PERSON_BACK, 180, 0);
			FixedCamera.place(ctx, body.add(-1.2, 0.5, -3.4), body.add(0.35, 0, 0), 45);
			straight();
			spun("mjolnir-tourne-3e");
			FixedCamera.leave(ctx);
		}
		if (films("mjolnir-tourne-1re")) {
			hands(Phase1Items.MJOLNIR, null);
			view(CameraType.FIRST_PERSON, 180, 0);
			spun("mjolnir-tourne-1re");
		}
		thrown("lancer-marteau-charge", Phase1Items.MJOLNIR, 50);
		thrown("lancer-marteau", Phase1Items.MJOLNIR, -1);
		thrown("lancer-bouclier", Phase1Items.VIBRANIUM_SHIELD, -1);
	}

	private void spun(String name) {
		Film film = Film.start(ctx, name).roll(8);
		ctx.getInput().holdKey(RIGHT);
		film.roll(75);
		ctx.getInput().releaseKey(RIGHT);
		film.roll(35).stop();
	}

	/** At a monster, from over the shoulder, until it is caught again. */
	private void thrown(String name, Item weapon, int held) {
		if (!films(name)) return;
		hands(weapon, null);
		monster();
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		FixedCamera.place(ctx, new Vec3(66.8, y + 2.2, -1.2), new Vec3(60.5, y + 1.1, -2.7), 55);
		straight();
		float hp = monsterHealth();
		Film film = Film.start(ctx, name).roll(8);
		if (held < 0) {
			ctx.getInput().holdKey(options -> options.keyShift);
			film.roll(6);
		} else {
			ctx.getInput().holdKey(RIGHT);
			film.roll(held);
		}
		ctx.getInput().holdKey(LEFT);
		film.roll(2);
		ctx.getInput().releaseKey(LEFT);
		ctx.getInput().releaseKey(RIGHT);
		ctx.getInput().releaseKey(options -> options.keyShift);
		film.roll(4).until(100, () -> holds(weapon)).roll(14).stop();
		check(name + ": the monster is struck (" + (hp - monsterHealth()) + ")", monsterHealth() < hp);
		FixedCamera.leave(ctx);
		clearMonster();
	}

	// ---------------------------------------------------------------------------------------------- helpers

	private void thor() {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "thor");
			p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(1000));
		});
	}

	/** Only that, with all their strength, once no weapon is on its way any more. */
	private void hands(Item main, Item off) {
		until(200, () -> test(p -> {
			for (Entity e : p.level().getAllEntities()) if (e instanceof ReturningWeapon) return false;
			return true;
		}));
		server(p -> {
			p.getInventory().clearContent();
			p.setItemInHand(InteractionHand.MAIN_HAND, main == null ? ItemStack.EMPTY : new ItemStack(main));
			p.setItemInHand(InteractionHand.OFF_HAND, off == null ? ItemStack.EMPTY : new ItemStack(off));
		});
		refill();
		ctx.waitTicks(25);
		Flight.weapon = null;
	}

	private void hold(KeyMapping button, int ticks) {
		ctx.getInput().holdKey(button);
		ctx.waitTicks(ticks);
	}

	private void release(KeyMapping button) {
		ctx.getInput().releaseKey(button);
		ctx.waitTicks(2);
	}

	/** By hand, as the server has it. */
	private boolean spins() {
		return test(p -> p.isUsingItem() && p.getAttached(HammerSpin.SPIN) instanceof HammerSpin.Spin spin && spin.motion().rises() == SpinMotion.HELD);
	}

	/** Turning at all, for the server or on the screen. */
	private boolean shown() {
		return test(p -> p.hasAttached(HammerSpin.SPIN)) || ctx.computeOnClient(mc -> mc.player.hasAttached(HammerSpin.SPIN));
	}
}
