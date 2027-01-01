package com.mcumod.gametest;

import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.symbiote.Carnage;
import com.mcumod.phases.symbiote.Symbiote;
import com.mcumod.phases.symbiote.SymbioteRules;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** What the five keys do while a symbiote is out, what each costs, and whom it spares. */
final class SymbiotePowerScenes extends HydraFights {

	private SymbiotePowerScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		twice(ctx, SymbiotePowerScenes::new, SymbiotePowerScenes::all, null);
	}

	private void all() {
		server(Symbiote::join);
		view(CameraType.FIRST_PERSON, 180, 0);
		soon(SymbioteRules.SHOWS + 60, () -> !test(p -> Symbiote.form(p).isSeen()));
		out();
		claws();
		spikes();
		shield();
		lash();
		devour();
		spares();
		starving();
		dies();
	}

	private double of(ToDoubleFunction<ServerPlayer> what) {
		return sp.getServer().computeOnServer(s -> what.applyAsDouble(s.getPlayerList().getPlayers().getFirst()));
	}

	private void out() {
		if (!test(Symbiote::isOut)) tap(Keys.HELMET, 2);
		check("it is out", soon(20, () -> test(Symbiote::isOut)));
	}

	/** Nothing around, a full belly, every power ready. */
	private void again(float food) {
		command("kill @e[type=!player]");
		command("tp @a 60.5 " + y + " 0.5 180 0");
		server(p -> {
			Symbiote.setFood(p, food, 0);
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
			p.setHealth(p.getMaxHealth());
			p.setDeltaMovement(0, 0, 0);
		});
		ctx.waitTicks(5); // on purpose: both games have to agree
	}

	private void summon(String what, String tag, double x, double z, String more) {
		command("summon minecraft:" + what + " " + x + " " + y + " " + z + " {Tags:[\"" + tag + "\"]" + more + "}");
		soon(20, () -> test(p -> one(p, tag) != null));
	}

	private static LivingEntity one(ServerPlayer p, String tag) {
		return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(p.blockPosition()).inflate(40), e -> e.isAlive() && e.entityTags().contains(tag)).stream().findFirst().orElse(null);
	}

	private double health(String tag) {
		return of(p -> one(p, tag) instanceof LivingEntity e && e.isAlive() ? e.getHealth() : 0);
	}

	private double far(String tag) {
		return of(p -> one(p, tag) instanceof LivingEntity e ? e.distanceTo(p) : 999);
	}

	/** No armour: what strikes them is what they lose. */
	private static final String STILL = ",NoAI:1b,Health:100f,attributes:[{id:\"minecraft:max_health\",base:100},{id:\"minecraft:armor\",base:0}]";

	private void claws() {
		again(80);
		summon("husk", "mark", 60.5, -1.5, STILL);
		double[] left = {health("mark"), 0, 0, 0};
		for (int i = 1; i < 4; i++) {
			double before = left[i - 1];
			tap(key(ActionSlot.PRIMARY), 0);
			soon(10, () -> health("mark") < before);
			left[i] = health("mark");
			command("tp @e[tag=mark] 60.5 " + y + " -1.5");
			ctx.waitTicks(SymbioteRules.CLAWS_REST - 1); // on purpose: the next one of the row
		}
		check("two blows of claws and a blade (" + (left[0] - left[1]) + ", " + (left[1] - left[2]) + ", " + (left[2] - left[3]) + ")",
				Math.abs(left[0] - left[1] - 6) < 0.1 && Math.abs(left[1] - left[2] - 6) < 0.1 && Math.abs(left[2] - left[3] - 10) < 0.1);
		check("they cost nothing", of(Symbiote::food) > 77);
	}

	private void spikes() {
		again(80);
		summon("husk", "near", 64.5, 0.5, STILL);
		summon("husk", "away", 60.5, 8.5, STILL);
		summon("wolf", "pet", 58.5, 0.5, ",NoAI:1b");
		server(p -> ((net.minecraft.world.entity.animal.wolf.Wolf) one(p, "pet")).tame(p));
		double pet = health("pet");
		tap(key(ActionSlot.ULTIMATE), 2);
		check("spikes strike who is near (" + health("near") + ")", soon(10, () -> Math.abs(health("near") - 90) < 0.1));
		check("not who stands away, nor their own dog", health("away") == 100 && health("pet") == pet);
		check("and cost it a good meal (" + of(Symbiote::food) + ")", of(Symbiote::food) < 66 && of(Symbiote::food) > 62);
	}

	private double hit(String by) {
		return of(p -> {
			p.setHealth(p.getMaxHealth());
			p.damageCooldownTime = 0;
			p.hurtServer(p.level(), p.damageSources().mobAttack(one(p, by)), 10);
			double lost = p.getMaxHealth() - p.getHealth();
			p.setHealth(p.getMaxHealth());
			return lost;
		});
	}

	private void shield() {
		again(80);
		summon("husk", "front", 60.5, -3.5, STILL);
		summon("husk", "back", 60.5, 4.5, STILL);
		command("difficulty normal");
		double speed = of(p -> p.getAttributeValue(Attributes.MOVEMENT_SPEED));
		ctx.getInput().holdKey(key(ActionSlot.UTILITY));
		check("the shield is up", soon(20, this::channelling));
		ctx.waitTicks(3);
		double front = hit("front"), back = hit("back");
		check("it takes most of what comes from the front, no more than usual from behind (" + front + ", " + back + ")", Math.abs(front - 3) < 0.1 && Math.abs(back - 8) < 0.1);
		check("one walks slowly behind it", of(p -> p.getAttributeValue(Attributes.MOVEMENT_SPEED)) < speed * 0.7);
		server(p -> {
			var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(p.level(), one(p, "front"), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
			arrow.setPos(p.getX(), p.getEyeY(), p.getZ() - 2);
			arrow.shoot(0, 0, 1, 2, 0);
			p.level().addFreshEntity(arrow);
		});
		ctx.waitTicks(10); // on purpose: it has gone by, or not
		check("no arrow goes through", of(p -> p.getHealth()) == 20);
		server(p -> {
			var ball = new net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball(p.level(), one(p, "front"), new net.minecraft.world.phys.Vec3(0, 0, 1));
			ball.setPos(p.getX(), p.getEyeY(), p.getZ() - 1);
			p.hurtServer(p.level(), p.damageSources().fireball(ball, one(p, "front")), 5);
		});
		ctx.waitTicks(5); // on purpose: it would have gone in by then
		check("nor the fire of a blaze, which does not send it in", of(p -> p.getHealth()) == 20 && channelling() && test(Symbiote::isOut));
		server(p -> {
			BlockPos at = p.blockPosition().offset(3, 0, 0);
			p.level().setBlockAndUpdate(at, Blocks.BELL.defaultBlockState());
			((BellBlock) Blocks.BELL).attemptToRing(p, p.level(), at, Direction.NORTH);
		});
		check("a bell takes the shield as well", soon(10, () -> !channelling() && !test(Symbiote::isOut)));
		check("and its weight", soon(10, () -> of(p -> p.getAttributeValue(Attributes.MOVEMENT_SPEED)) == speed));
		ctx.getInput().releaseKey(key(ActionSlot.UTILITY));
		ctx.waitTicks(SymbioteRules.STUNNED + 5); // on purpose: until it may come out again
		command("setblock 63 " + y + " 0 minecraft:air");
		out();
	}

	private void lash() {
		again(80);
		summon("husk", "mark", 60.5, -9.5, ",Silent:1b,attributes:[{id:\"minecraft:movement_speed\",base:0}]");
		face(new net.minecraft.world.phys.Vec3(60.5, y + 1, -9.5));
		tap(key(ActionSlot.SECONDARY), 0);
		check("the tendril brings back whom it seizes (" + far("mark") + ")", soon(40, () -> far("mark") < 3.5));
		check("for a little food", of(Symbiote::food) < 78);

		again(80);
		summon("husk", "mark", 60.5, -12.5, ",Silent:1b,NoAI:1b");
		face(new net.minecraft.world.phys.Vec3(60.5, y + 1, -12.5));
		tap(key(ActionSlot.SECONDARY), 2);
		command("kill @e[tag=mark]");
		double z = playerZ();
		ctx.waitTicks(30); // on purpose: it would have had the time
		check("somebody who is no more pulls nobody", Math.abs(playerZ() - z) < 0.3 && Math.abs(z - 0.5) < 0.3);

		again(80);
		summon("ravager", "mark", 60.5, -12.5, STILL + ",Silent:1b");
		server(p -> {
			one(p, "mark").getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
			one(p, "mark").setHealth(200);
		});
		face(new net.minecraft.world.phys.Vec3(60.5, y + 1, -12.5));
		tap(key(ActionSlot.SECONDARY), 0);
		check("it is the host who goes to somebody heavy (" + far("mark") + ")", soon(40, () -> far("mark") < 5) && playerZ() < -5);

		again(80);
		command("gamerule fall_damage true");
		command("fill 58 " + y + " -8 63 " + (y + 16) + " -8 minecraft:stone");
		face(new net.minecraft.world.phys.Vec3(60.5, y + 13, -7));
		tap(key(ActionSlot.SECONDARY), 0);
		double[] top = {0};
		soon(40, () -> {
			top[0] = Math.max(top[0], playerY() - y);
			return top[0] > 9;
		});
		check("or to a wall, high up (" + top[0] + ")", top[0] > 9);
		check("and does not fall hard", soon(60, () -> test(Player::onGround)) && of(p -> p.getHealth()) == 20);
		command("fill 58 " + y + " -8 63 " + (y + 16) + " -8 minecraft:air");
		command("gamerule fall_damage false");
		again(80);
		command("tp @a 60.5 " + y + " 0.5 180 -60");
		ctx.waitTicks(4);
		tap(key(ActionSlot.SECONDARY), 4);
		check("with nothing there, nothing is spent", of(Symbiote::food) > 78);
	}

	private void devour() {
		again(50);
		summon("husk", "mark", 60.5, -1.5, ",NoAI:1b,Health:5f");
		server(p -> p.setHealth(10));
		tap(key(ActionSlot.SLOT_5), 0);
		check("somebody weak is eaten whole", soon(10, () -> health("mark") == 0));
		check("that heals the host (" + ownHealth() + ")", Math.abs(ownHealth() - 16) < 0.6);
		check("and feeds it once (" + of(Symbiote::food) + ")", Math.abs(of(Symbiote::food) - 62) < 1.5);

		again(50);
		summon("husk", "mark", 60.5, -1.5, ",NoAI:1b");
		tap(key(ActionSlot.SLOT_5), 5);
		check("not somebody who still stands", health("mark") == 20);

		for (String who : new String[] {"wolf", "villager", "cow"}) {
			again(50);
			summon(who, "mark", 60.5, -1.5, ",NoAI:1b" + (who.equals("cow") ? ",CustomName:\"Rose\"" : ""));
			server(p -> {
				if (one(p, "mark") instanceof net.minecraft.world.entity.animal.wolf.Wolf wolf) wolf.tame(p);
				one(p, "mark").setHealth(1);
			});
			tap(key(ActionSlot.SLOT_5), 5);
			check("never a " + who + " of somebody's", health("mark") == 1);
		}

		again(50);
		server(p -> Symbiote.setFood(p, SymbioteRules.FULL, SymbioteRules.GREEDY - 1));
		summon("husk", "mark", 60.5, -1.5, ",NoAI:1b,Health:5f");
		tap(key(ActionSlot.SLOT_5), 0);
		check("one too many, and Carnage is born of it", soon(20, () -> test(p -> !p.level().getEntitiesOfClass(Carnage.class, new AABB(p.blockPosition()).inflate(30), Entity::isAlive).isEmpty())));
		command("kill @e[type=!player]");
	}

	/** A suit of their own that stands near, and somebody of HYDRA's cells. */
	private void spares() {
		for (boolean suit : new boolean[] {true, false}) {
			again(80);
			String who = suit ? "their own suit" : "a prisoner";
			server(p -> {
				var at = new net.minecraft.world.phys.Vec3(60.5, y, -1.5);
				if (suit) com.mcumod.phases.phase2.entity.SuitSentry.stand(p.level(), p.getUUID(), armour(p), at, 0, com.mcumod.core.suit.SuitTask.guard(at));
				else {
					var one = new com.mcumod.phases.story.entity.Prisoner(com.mcumod.phases.story.entity.StoryEntities.PRISONER, p.level());
					one.snapTo(at, 0, 0);
					one.setNoAi(true);
					p.level().addFreshEntity(one);
				}
			});
			check("there stands " + who, soon(20, () -> test(p -> spared(p) != null)));
			server(p -> spared(p).setHealth(5));
			tap(key(ActionSlot.ULTIMATE), 3);
			tap(key(ActionSlot.SECONDARY), 3);
			tap(key(ActionSlot.SLOT_5), 5);
			double left = of(p -> spared(p) instanceof LivingEntity one ? one.getHealth() : 0);
			check("neither spikes, tendril nor teeth for " + who + " (" + left + ")", left >= 5);
		}
		command("kill @e[type=!player]");
	}

	private static LivingEntity spared(ServerPlayer p) {
		return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(p.blockPosition()).inflate(20), e -> e.isAlive() && (e instanceof com.mcumod.phases.phase2.entity.SuitSentry || e instanceof com.mcumod.phases.story.entity.Prisoner)).stream().findFirst().orElse(null);
	}

	private static java.util.List<net.minecraft.world.item.ItemStack> armour(ServerPlayer p) {
		return java.util.Arrays.stream(com.mcumod.core.suit.SuitPiece.values()).map(piece -> StationScenes.marked(p.level(), com.mcumod.phases.phase1.item.Phase1Suits.MARK_III, piece, 180_000)).toList();
	}

	private void starving() {
		again(8);
		summon("husk", "mark", 60.5, -1.5, STILL);
		tap(key(ActionSlot.ULTIMATE), 3);
		ctx.getInput().holdKey(key(ActionSlot.UTILITY));
		ctx.waitTicks(5); // on purpose: nothing is to happen
		check("starving, neither spikes nor shield", health("mark") == 100 && !channelling());
		ctx.getInput().releaseKey(key(ActionSlot.UTILITY));
		tap(key(ActionSlot.PRIMARY), 0);
		check("it still has its claws", soon(10, () -> health("mark") < 100));
		server(p -> Symbiote.setFood(p, 0, 0));
		check("with nothing left it goes in", soon(10, () -> !test(Symbiote::isOut)));
	}

	private void dies() {
		again(80);
		double speed = of(p -> p.getAttributeValue(Attributes.MOVEMENT_SPEED));
		out();
		ctx.getInput().holdKey(key(ActionSlot.UTILITY));
		check("the shield is up again", soon(30, this::channelling));
		command("kill @a");
		ctx.getInput().releaseKey(key(ActionSlot.UTILITY));
		ctx.waitFor(mc -> mc.player != null && mc.player.isDeadOrDying(), 100);
		ctx.runOnClient(mc -> {
			mc.player.respawn();
			mc.gui.setScreen(null);
		});
		check("back from death", soon(100, () -> test(p -> p.isAlive())));
		ctx.waitTicks(5); // on purpose: nothing of it is to come back
		check("it still lives on them, under the skin, and their keys are theirs", test(Symbiote::lives) && !test(p -> Symbiote.form(p).isSeen())
				&& sp.getServer().computeOnServer(s -> Reserve.now(s.getPlayerList().getPlayers().getFirst(), ActionSlot.PRIMARY)).isEmpty());
		check("nothing weighs on them", of(p -> p.getAttributeValue(Attributes.MOVEMENT_SPEED)) == speed && !channelling());
	}
}
