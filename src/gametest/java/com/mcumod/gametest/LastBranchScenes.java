package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.fx.InfraredScan;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.ability.AntTactics;
import com.mcumod.phases.phase3.ability.PantherTactics;
import com.mcumod.phases.phase3.ability.PymSize;
import com.mcumod.phases.phase3.ability.SpiderTactics;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.entity.WebTrap;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.wakanda.entity.Wakandan;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** The branches of Black Panther, of Spider-Man, of Ant-Man and of the Wasp, one part for each. */
class LastBranchScenes extends BranchScenes {

	private static final List<String> PARTS = List.of("panther_king", "panther_hunter", "spider_acrobat", "spider_weaver", "ant_colossus", "ant_tiny", "boss_attack", "last_films");

	LastBranchScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	/** Whether that part is one of these. */
	boolean plays(String part) {
		if (!PARTS.contains(part)) return false;
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		command("time set noon");
		switch (part) {
			case "panther_king" -> king();
			case "panther_hunter" -> hunter();
			case "spider_acrobat" -> acrobat();
			case "spider_weaver" -> weaver();
			case "ant_colossus" -> colossus();
			case "ant_tiny" -> tiny();
			case "boss_attack" -> bossAttack();
			default -> films(System.getenv().getOrDefault("MCU_FILM", ""));
		}
		clear();
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
		return true;
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private <T> T of(java.util.function.Function<ServerPlayer, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.getPlayerList().getPlayers().getFirst()));
	}

	/** What the first of them has left. */
	private float left(net.minecraft.world.entity.EntityType<? extends LivingEntity> type) {
		return of(p -> p.level().getEntities(type, LivingEntity::isAlive).stream().map(LivingEntity::getHealth).findFirst().orElse(0f));
	}

	/** A friend: a tame wolf that does not move. */
	private void friend(double x, double z) {
		command("kill @e[type=minecraft:wolf]");
		command("summon minecraft:wolf " + x + " " + y + " " + z + " {NoAI:1b,PersistenceRequired:1b}");
		server(p -> p.level().getEntities(EntityTypes.WOLF, e -> true).forEach(w -> {
			w.tame(p);
			w.setHealth(w.getMaxHealth());
		}));
		ctx.waitTicks(2);
	}

	/** One blow for each friend, given by the first enemy. */
	private void hurtFriends(float damage) {
		server(p -> p.level().getEntities(EntityTypes.WOLF, e -> true).forEach(w -> {
			w.damageCooldownTime = 0;
			w.setHealth(w.getMaxHealth());
			w.hurtServer(p.level(), p.damageSources().mobAttack(husks(p).getFirst()), damage);
		}));
	}

	/** Two ways, no more, and each fits in the points of the last level. */
	private void ways(String path, String... ways) {
		check(path + " has two ways", com.mcumod.core.progression.SkillTree.ofPath(path).stream().map(com.mcumod.core.progression.SkillNode::branch).filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toSet()).equals(java.util.Set.of(ways)));
		fits(path, ways);
	}

	/** The trunk alone, neither way chosen. */
	private void maxOutTrunk(ServerPlayer p, String path) {
		var progress = HeroPowers.progress(p);
		for (int pass = 0; pass < 4; pass++) for (var node : com.mcumod.core.progression.SkillTree.ofPath(path)) if (node.branch() == null || node.branch().isEmpty()) progress = progress.buy(node);
		p.setAttached(McuAttachments.HERO_PROGRESS, progress);
	}

	private void at(double z) {
		command("tp @a 60.5 " + y + " " + z + " 180 5");
		ctx.waitTicks(5);
	}

	/** To another world, where nothing of the sort may be left behind him nor come along, and back. */
	private boolean goneInAnotherWorld(java.util.function.BooleanSupplier gone) {
		command("execute in minecraft:the_nether run tp @a 60.5 128 0.5 180 2");
		boolean away = until(100, () -> test(p -> p.level().dimension() == net.minecraft.world.level.Level.NETHER)) && until(40, gone);
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 2");
		until(100, () -> test(p -> p.level().dimension() == net.minecraft.world.level.Level.OVERWORLD));
		sp.getConnection().waitForChunksRender();
		// Arriving still covers the screen, and takes the keys.
		until(100, () -> ctx.computeOnClient(mc -> mc.gui.screen() == null && mc.player.onGround()));
		return away && until(40, gone);
	}

	// ------------------------------------------------------------------------------------------------ Black Panther

	private float kinetic() {
		return of(p -> p.getAttachedOrCreate(McuAttachments.RESOURCES).get(PantherAbilities.KINETIC));
	}

	private void kinetic(float amount) {
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(PantherAbilities.KINETIC, amount)));
		ctx.waitTicks(2);
	}

	/** What the suit keeps of a blow of four. */
	private float kept() {
		kinetic(0);
		server(p -> {
			p.setHealth(p.getMaxHealth());
			p.damageCooldownTime = 0;
			p.hurtServer(p.level(), p.damageSources().mobAttack(husks(p).getFirst()), 4);
		});
		return kinetic();
	}

	private List<? extends Wakandan> guards(ServerPlayer p) {
		return p.level().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Wakandan.class), g -> g.isAlive() && g.getOwner() == p);
	}

	private int guards() {
		return of(p -> guards(p).size());
	}

	private void king() {
		page("panther", "79_panther_tree");
		ways("panther", PantherTactics.KING, PantherTactics.HUNTER);
		become("panther", PantherTactics.KING);
		wear(Phase3Suits.BLACK_PANTHER);
		check("a king walks slower", test(p -> p.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(McuMod.id("protector_king"))));

		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		husk(-3, 500);
		friend(62.5, 1.5);
		float own = kept();
		kinetic(0);
		hurtFriends(4);
		check("a blow taken by a friend is kept like his own (" + kinetic() + " for " + own + ")", kinetic() > 5 && Math.abs(kinetic() - own) < 1);
		kinetic(0);
		server(p -> p.level().getEntities(EntityTypes.WOLF, e -> true).forEach(w -> {
			w.damageCooldownTime = 0;
			w.hurtServer(p.level(), p.damageSources().playerAttack(p), 1);
		}));
		check("not one he gives them", kinetic() == 0);
		friend(60.5, 1.5 + PantherTactics.NEAR + 3);
		hurtFriends(4);
		check("nor one taken too far", kinetic() == 0);

		// The burst
		friend(62.5, 1.5);
		kinetic(100);
		float hp = zombies();
		tap(Keys.SECONDARY, 3);
		shot("79_sheltering_burst");
		check("the burst hurts enemies", until(20, () -> zombies() < hp));
		String friends = of(p -> p.level().getEntities(EntityTypes.WOLF, LivingEntity::isAlive).stream().map(w -> w.getHealth() + "/" + w.getMaxHealth() + " " + w.getActiveEffects()).toList().toString());
		check("and shelters friends (" + friends + ")", friends.contains("resistance x 2") && test(p -> p.level().getEntities(EntityTypes.WOLF, LivingEntity::isAlive).stream().allMatch(w -> w.getHealth() == w.getMaxHealth())) && !hasEffect(MobEffects.RESISTANCE));
		command("kill @e[type=minecraft:wolf]");

		// The guard
		husk(-7, 500);
		rest();
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		float before = zombies();
		tap(Keys.SLOT_5, 6);
		shot("79_royal_guard");
		check("two guards at his sides", guards() == 2);
		view(CameraType.THIRD_PERSON_BACK, 180, 8);
		check("they fight his enemies", until(200, () -> zombies() < before));
		shot("79_guards_fighting");
		check("the key does nothing more for a while", cooldown(PantherTactics.ROYAL_GUARD) > 0);
		server(p -> guards(p).forEach(g -> g.teleportTo(p.getX(), p.getY(), p.getZ() - 2)));
		ctx.waitTicks(2);
		kinetic(100);
		tap(Keys.PRIMARY, 4);
		tap(Keys.SECONDARY, 4);
		check("his claws and his burst spare them", test(p -> guards(p).stream().allMatch(g -> g.getHealth() == g.getMaxHealth())) && guards() == 2);
		check("nobody has a grudge against him", test(p -> !com.mcumod.phases.wakanda.Grudges.against(p)));
		check("they are not kept with the world", test(p -> guards(p).stream().noneMatch(Entity::shouldBeSaved)));
		command("kill @e[type=minecraft:item]");
		command("kill @e[type=minecraft:experience_orb]");
		server(p -> guards(p).getFirst().hurtServer(p.level(), p.damageSources().mobAttack(husks(p).getFirst()), 1000));
		check("one falls", until(60, () -> guards() == 1));
		ctx.waitTicks(25); // on purpose: a body leaves what it has when it is gone, twenty ticks later
		check("and leaves nothing", test(p -> p.level().getEntities(EntityTypes.ITEM, e -> true).isEmpty() && p.level().getEntities(EntityTypes.EXPERIENCE_ORB, e -> true).isEmpty()));
		rest();
		tap(Keys.SLOT_5, 6);
		check("called again, they are two, not three", guards() == 2);
		check("they go after a time", until(PantherTactics.GUARD_TICKS + 60, () -> guards() == 0));

		rest();
		tap(Keys.SLOT_5, 6);
		boolean there = guards() == 2;
		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).respec("panther")));
		check("given back, the skill takes them away", there && until(40, () -> guards() == 0));
		become("panther", PantherTactics.KING);
		rest();
		tap(Keys.SLOT_5, 6);
		there = guards() == 2;
		check("nor do they stay when he changes worlds", there && goneInAnotherWorld(() -> guards() == 0));
		at(0.5);
		rest();
		tap(Keys.SLOT_5, 6);
		there = until(20, () -> guards() == 2);
		check("they come again once he is back (" + guards() + ")", there);
		die();
		check("they go with him", there && until(40, () -> of(p -> p.level().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Wakandan.class), Entity::isAlive).isEmpty())));
		live();
	}

	/** On the screen of the player. */
	private boolean outlined(net.minecraft.world.entity.EntityType<?> type) {
		return ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == type && InfraredScan.isPrey(e) && InfraredScan.shows(e)) return true;
			return false;
		});
	}

	private void hunter() {
		page("panther", "80_panther_tree");
		become("panther", PantherTactics.KING);
		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).respec("panther")));
		server(p -> maxOutTrunk(p, "panther"));
		wear(Phase3Suits.BLACK_PANTHER);
		husk(-3, 500);
		float plain = kept();
		become("panther", PantherTactics.HUNTER);
		wear(Phase3Suits.BLACK_PANTHER);
		husk(-3, 500);
		float less = kept();
		check("the suit of a hunter keeps less (" + less + " for " + plain + ")", Math.abs(less / plain - 0.7) < 0.03);

		// The claws
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		husk(-2, 500);
		rest();
		tap(Keys.PRIMARY, 2);
		float struck = zombies();
		check("the claws hurt", struck < 500);
		check("and the wound bleeds", until(60, () -> zombies() <= struck - 2));
		shot("80_deep_claws");
		check("for six seconds at the last rank", until(160, () -> zombies() <= struck - 5.9f));
		ctx.waitTicks(45); // on purpose: longer than between two losses
		check("then stops (" + (struck - zombies()) + ")", Math.abs(struck - zombies() - 6) < 0.1);

		// The hunt
		at(0.5);
		husk(-14, 500);
		float usual = hit();
		command("fill 57 " + y + " -8 64 " + (y + 4) + " -8 minecraft:stone_bricks");
		rest();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 6);
		check("nobody is hunted through a wall", !test(p -> p.hasAttached(McuAttachments.PREY)) && cooldown(PantherTactics.HUNT) == 0);
		command("fill 57 " + y + " -8 64 " + (y + 4) + " -8 minecraft:air");
		ctx.waitTicks(3);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 4);
		shot("80_hunt");
		check("the prey is told apart", until(20, () -> outlined(EntityTypes.HUSK)));
		command("fill 57 " + y + " -8 64 " + (y + 4) + " -8 minecraft:stone_bricks");
		view(CameraType.FIRST_PERSON, 180, 2);
		ctx.waitTicks(4);
		shot("80_prey_through_the_wall");
		check("and through a wall", outlined(EntityTypes.HUSK));
		server(p -> husks(p).forEach(e -> e.damageCooldownTime = 0));
		float more = hit();
		check("it takes more (" + more + " for " + usual + ")", Math.abs(more / usual - 1.15) < 0.01);
		command("fill 57 " + y + " -8 64 " + (y + 4) + " -8 minecraft:air");
		command("summon minecraft:warden 60.5 " + y + " -7 {NoAI:1b,PersistenceRequired:1b}");
		rest();
		view(CameraType.FIRST_PERSON, 180, 2);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 4);
		check("one prey at a time, and as big as one likes", until(20, () -> outlined(EntityTypes.WARDEN)) && !outlined(EntityTypes.HUSK));
		command("tp @e[type=minecraft:warden] 60.5 " + y + " " + (int) -(PantherTactics.TRAIL + 6));
		check("too far, it is lost", until(20, () -> !test(p -> p.hasAttached(McuAttachments.PREY))));
		command("kill @e[type=minecraft:warden]");
		until(60, () -> of(p -> p.level().getEntities(EntityTypes.WARDEN, e -> true).isEmpty()));
		rest();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 4);
		boolean hunted = test(p -> p.hasAttached(McuAttachments.PREY));
		server(p -> husks(p).forEach(e -> e.hurtServer(p.level(), p.damageSources().genericKill(), 100_000)));
		check("dead, it is over", hunted && until(20, () -> !test(p -> p.hasAttached(McuAttachments.PREY))));
		husk(-14, 500);
		rest();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 4);
		hunted = test(p -> p.hasAttached(McuAttachments.PREY));
		check("no longer than its time", hunted && until(PantherTactics.HUNT_TICKS + 40, () -> !test(p -> p.hasAttached(McuAttachments.PREY))));
		rest();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 4);
		hunted = test(p -> p.hasAttached(McuAttachments.PREY));
		check("nor into another world", hunted && goneInAnotherWorld(() -> !test(p -> p.hasAttached(McuAttachments.PREY))));

		// The leap
		at(0.5);
		husk(-2.5, 500);
		rest();
		tap(Keys.UTILITY, 2);
		check("a leap that does not kill is paid for", until(20, () -> zombies() < 500) && cooldown(PantherAbilities.POUNCE) > 0 && stamina() < 1);
		at(0.5);
		husk(-2.5, 5);
		rest();
		tap(Keys.UTILITY, 1);
		check("one that kills is free and ready at once", until(20, () -> zombies() == 0) && cooldown(PantherAbilities.POUNCE) == 0 && stamina() > 0.99);
		clear();
		rest();
		view(CameraType.THIRD_PERSON_BACK, 180, -20);
		command("tp @a 60.5 " + (y + 60) + " 0.5 180 -20");
		until(20, () -> !test(ServerPlayer::onGround));
		tap(Keys.UTILITY, 3);
		shot("80_second_leap");
		check("in the air, once", test(p -> p.getAttachedOrElse(McuAttachments.LEAPT, false)) && cooldown(PantherAbilities.POUNCE) > 0);
		rest();
		tap(Keys.UTILITY, 2);
		check("but not twice", cooldown(PantherAbilities.POUNCE) == 0 && !test(ServerPlayer::onGround));
		check("until he lands", until(200, () -> !test(p -> p.hasAttached(McuAttachments.LEAPT)) && test(ServerPlayer::onGround)));
	}

	// ------------------------------------------------------------------------------------------------ a boss of the story, by those who attack

	/** What the boss was dealt and what he lost, blow by blow: tick, dealt, lost. */
	private static final class Tally {
		private static Tally now;
		private final List<double[]> blows = new java.util.ArrayList<>();
		private float before;

		static {
			var type = com.mcumod.phases.story.entity.RedSkull.class;
			net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
				if (now != null && type.isInstance(victim)) now.before = victim.getHealth();
				return true;
			});
			net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
				if (now != null && type.isInstance(victim)) now.blows.add(new double[]{victim.level().getGameTime(), base, now.before - victim.getHealth()});
			});
		}

		/** The most of that column within so many ticks. */
		double most(int column, int ticks) {
			double most = 0;
			for (double[] from : blows) most = Math.max(most, blows.stream().filter(b -> b[0] >= from[0] && b[0] < from[0] + ticks).mapToDouble(b -> b[column]).sum());
			return most;
		}

		/** Whether nothing went round what a boss may lose to one player: 36 at once, and as much again every second. */
		boolean holds() {
			for (int ticks = 1; ticks <= 400; ticks++) if (most(2, ticks) > 36 + 36 * (ticks - 1) / 20.0 + 0.01) return false;
			return true;
		}
	}

	private com.mcumod.phases.story.entity.RedSkull skull(ServerPlayer p) {
		return p.level().getEntities(com.mcumod.phases.story.entity.StoryEntities.RED_SKULL, LivingEntity::isAlive).stream().findFirst().orElse(null);
	}

	/** Out in the open, awake, and never let down to his second half. */
	private void raiseSkull(double z) {
		clear();
		server(p -> {
			var boss = new com.mcumod.phases.story.entity.RedSkull(com.mcumod.phases.story.entity.StoryEntities.RED_SKULL, p.level());
			boss.snapTo(60.5, y, z, 0, 0);
			boss.setHomeTo(new net.minecraft.core.BlockPos(60, y, -10), 40);
			p.level().addFreshEntity(boss);
		});
		ctx.waitTicks(10);
	}

	/** One tick of it: he does not tire, nor does the boss. {@code held}: where the boss stands, or NaN and he is followed instead. */
	private void nurse(double held) {
		server(p -> {
			p.setHealth(p.getMaxHealth());
			fill(p);
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(PantherAbilities.KINETIC, 100f));
			var boss = skull(p);
			if (boss.getHealth() < boss.getMaxHealth() * 0.75f) boss.setHealth(boss.getMaxHealth());
			// Pressed, he steps back for ever, and out of his arena he goes.
			if (boss.position().distanceTo(new Vec3(60.5, y, -10)) > 14) boss.snapTo(60.5, y, -10, 0, 0);
			if (!Double.isNaN(held)) boss.snapTo(60.5, y, held, 0, 0);
			else if (p.distanceTo(boss) > 3.2 || p.distanceTo(boss) < 1) {
				Vec3 aside = p.position().subtract(boss.position()).multiply(1, 0, 1);
				Vec3 to = boss.position().add((aside.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : aside.normalize()).scale(2.2));
				p.teleportTo(to.x, boss.getY(), to.z);
			}
		});
	}

	private void faceSkull() {
		ctx.runOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof com.mcumod.phases.story.entity.RedSkull) mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, e.getBoundingBox().getCenter());
			}
		});
	}

	/** Everything he has, as fast as it comes back, for so long. */
	private void allOut(int ticks, java.util.Map<net.minecraft.client.KeyMapping, com.mcumod.core.abilities.AbilityId> abilities) {
		long until = of(p -> p.level().getGameTime()) + ticks;
		while (of(p -> p.level().getGameTime()) < until) {
			nurse(Double.NaN);
			faceSkull();
			net.minecraft.client.KeyMapping next = abilities.entrySet().stream().filter(a -> cooldown(a.getValue()) == 0).map(java.util.Map.Entry::getKey).findFirst().orElse(null);
			if (ctx.computeOnClient(mc -> mc.player.getAttackStrengthScale(0) >= 1)) next = Keys.ATTACK;
			if (next == null) ctx.waitTicks(1);
			else tap(next, 0);
		}
	}

	private void told(String who, Tally tally, int ticks) {
		double dealt = tally.blows.stream().mapToDouble(b -> b[1]).sum() * 20 / ticks, lost = tally.blows.stream().mapToDouble(b -> b[2]).sum() * 20 / ticks;
		McuMod.LOGGER.info("[check] note: {}, {} blows in {} ticks: dealt {} a second, of which the slope leaves {}, lost {} a second (his armour takes some more); worst second: dealt {}, lost {}; hardest blow: dealt {}, lost {}",
				who, tally.blows.size(), ticks, "%.1f".formatted(dealt), "%.1f".formatted(Math.min(26, dealt) + Math.min(10, Math.max(0, dealt - 26) / 3)), "%.1f".formatted(lost),
				"%.1f".formatted(tally.most(1, 20)), "%.1f".formatted(tally.most(2, 20)), "%.1f".formatted(tally.most(1, 1)), "%.1f".formatted(tally.most(2, 1)));
		check(who + " hurts him", lost > 3);
		check(who + " does not go round what a boss can lose", tally.holds());
	}

	private void bossAttack() {
		String sword = "item replace entity @a weapon.mainhand with minecraft:netherite_sword[enchantments={\"minecraft:sharpness\":5},unbreakable={}]";
		// The hunter: the hunt, the claws and what they leave, the leap, the burst, and the best sword there is.
		become("panther", PantherTactics.HUNTER);
		wear(Phase3Suits.BLACK_PANTHER);
		command(sword);
		raiseSkull(-6);
		// Awake he walks aside, and is drawn where he was: he stands still in front of the hunter for as long as he is aimed at.
		server(p -> {
			skull(p).setNoAi(true);
			skull(p).snapTo(60.5, y, -6, 0, 0);
		});
		view(CameraType.FIRST_PERSON, 180, 5);
		rest();
		check("the boss is in sight", soon(100, () -> test(p -> PantherTactics.aimed(p) == skull(p))));
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 0);
		boolean hunted = soon(20, () -> test(p -> PantherTactics.prey(p) == skull(p)));
		if (!hunted) McuMod.LOGGER.info("[check] note: hunted {}, aimed at {}, the boss at {}, {} to wait", sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			return PantherTactics.prey(p) + " by " + p.position() + " looking " + p.getLookAngle();
		}), sp.getServer().computeOnServer(s -> String.valueOf(PantherTactics.aimed(s.getPlayerList().getPlayers().getFirst()))),
				sp.getServer().computeOnServer(s -> String.valueOf(skull(s.getPlayerList().getPlayers().getFirst()).position())), cooldown(PantherTactics.HUNT));
		check("the boss is hunted", hunted);
		server(p -> skull(p).setNoAi(false));
		Tally tally = Tally.now = new Tally();
		allOut(400, new java.util.LinkedHashMap<>(java.util.Map.of(Keys.PRIMARY, PantherAbilities.CLAWS, Keys.SECONDARY, PantherAbilities.BURST, Keys.UTILITY, PantherAbilities.POUNCE)));
		shot("86_hunter_and_boss");
		Tally.now = null;
		told("the hunter", tally, 400);

		// The same wound and the same blows, far beyond what anybody deals: nothing of the hunter goes round it either.
		view(CameraType.FIRST_PERSON, 180, 5);
		tally = Tally.now = new Tally();
		for (int i = 0; i < 100; i++) {
			nurse(-6);
			server(p -> com.mcumod.core.combat.Combat.burn(skull(p), p.level(), p.damageSources().playerAttack(p), 40));
			ctx.waitTicks(1);
		}
		Tally.now = null;
		told("a hunter ten times as strong", tally, 100);

		// The acrobat: a kick at the end of every flight, then the sword and the webs.
		command("kill @e[type=mcu:red_skull]");
		ctx.waitTicks(25);
		become("spider", SpiderTactics.ACROBAT);
		wear(Phase3Suits.SPIDER_MAN);
		command(sword);
		beam(true);
		raiseSkull(-22);
		view(CameraType.FIRST_PERSON, 180, -35);
		tally = Tally.now = new Tally();
		long began = of(p -> p.level().getGameTime());
		int kicks = 0;
		for (int i = 0; i < 4; i++) {
			nurse(-22);
			rest();
			hang();
			for (int t = 0; t < 40 && playerZ() > -11.5; t++) {
				nurse(-22);
				ctx.waitTicks(1);
			}
			int before = tally.blows.size();
			ctx.getInput().releaseKey(Keys.UTILITY);
			for (int t = 0; t < 40 && tally.blows.size() == before; t++) {
				nurse(-22);
				ctx.waitTicks(1);
			}
			ctx.getInput().releaseKey(Keys.FORWARD);
			if (tally.blows.size() > before) {
				kicks++;
				McuMod.LOGGER.info("[check] note: a kick deals him {} and he loses {}", tally.blows.get(before)[1], tally.blows.get(before)[2]);
			}
			allOut(60, new java.util.LinkedHashMap<>(java.util.Map.of(Keys.PRIMARY, com.mcumod.phases.phase3.ability.SpiderAbilities.SHOT, Keys.SECONDARY, com.mcumod.phases.phase3.ability.SpiderAbilities.PULL)));
		}
		shot("86_acrobat_and_boss");
		Tally.now = null;
		check("the kick finds the boss (" + kicks + " of 4)", kicks >= 3);
		told("the acrobat", tally, (int) (of(p -> p.level().getGameTime()) - began));
		beam(false);
		command("kill @e[type=mcu:red_skull]");
	}

	// ------------------------------------------------------------------------------------------------ films

	/** Nothing over the picture but what is always there: these go in the notes of a release. */
	private void plain() {
		ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.mcumod.phases.story.QuietPayload(true)));
		until(20, () -> test(p -> com.mcumod.phases.story.Stories.progress(p).quiet()));
		ctx.waitTicks(2);
		ctx.runOnClient(mc -> {
			mc.gui.toastManager().clear();
			mc.gui.hud.getChat().clearMessages(false);
		});
	}

	/** The explanation of a way, its cost with it, as French readers have it. */
	private void wayPicture() {
		page("ant_man", "85_ant_tree");
		ctx.getInput().resizeWindow(1920, 1080);
		language("fr_fr");
		plain();
		open("ant_man");
		click(s -> s.centre(AntTactics.TINY), com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(5);
		shot("85_way");
		ctx.setScreen(() -> null);
		language("en_us");
	}

	private void films(String only) {
		if (only.equals("voie")) {
			wayPicture();
			return;
		}
		ctx.getInput().resizeWindow(1280, 720);
		command("gamerule show_advancement_messages false");
		command("gamerule advance_time false");
		if (only.isEmpty() || only.contains("garde")) guardFilm();
		if (only.isEmpty() || only.contains("traque")) huntFilm();
		if (only.isEmpty() || only.contains("balance")) kickFilm("balance", false);
		if (only.isEmpty() || only.contains("balance_yeux")) kickFilm("balance_yeux", true);
		if (only.isEmpty() || only.contains("piege")) trapFilm();
		if (only.isEmpty() || only.contains("projection")) boulderFilm();
		if (only.isEmpty() || only.contains("passage")) passFilm("passage", false);
		if (only.isEmpty() || only.contains("passage_yeux")) passFilm("passage_yeux", true);
	}

	private void boulderFilm() {
		become("ant_man", AntTactics.COLOSSUS);
		wear(Phase3Suits.ANT_MAN);
		clear();
		for (int i = -1; i <= 1; i++) summonHusk(60.5 + i * 1.6, -9 - Math.abs(i), 100);
		view(CameraType.FIRST_PERSON, 180, 2);
		stage(new Vec3(70.5, y + 4.6, 1.5), new Vec3(60.5, y + 3.0, -5.5), 72);
		Film film = Film.start(ctx, "projection").roll(4);
		tap(Keys.SLOT_5, 0);
		film.roll(54).stop();
		FixedCamera.leave(ctx);
	}

	private void passFilm(String name, boolean own) {
		become("ant_man", AntTactics.TINY);
		wear(Phase3Suits.ANT_MAN);
		clear();
		summonHusk(60.5, -5.5, 100);
		view(CameraType.FIRST_PERSON, 180, 6);
		if (!own) stage(new Vec3(66.5, y + 2.4, -1.6), new Vec3(60.5, y + 1.0, -3.8), 70);
		plain();
		Film film = Film.start(ctx, name).roll(8);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 0);
		film.roll(30);
		tap(Keys.ATTACK, 0);
		film.roll(16).stop();
		if (!own) FixedCamera.leave(ctx);
	}

	// ------------------------------------------------------------------------------------------------ Ant-Man and the Wasp

	private int boulders() {
		return of(p -> p.level().getEntities(Phase3Entities.GROWN_PEBBLE, e -> !e.isRemoved()).size());
	}

	private double scale() {
		return of(p -> (double) p.getScale());
	}

	private double value(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
		return of(p -> p.getAttributeValue(attribute));
	}

	/** What a blow of ten costs him. */
	private float takes() {
		return of(p -> {
			p.damageCooldownTime = 0;
			p.setHealth(p.getMaxHealth());
			float before = p.getHealth();
			p.hurtServer(p.level(), p.damageSources().generic(), 10);
			float lost = before - p.getHealth();
			p.setHealth(p.getMaxHealth());
			return lost;
		});
	}

	private void colossus() {
		page("ant_man", "83_ant_tree");
		ways("ant_man", AntTactics.COLOSSUS, AntTactics.TINY);
		become("ant_man", AntTactics.COLOSSUS);
		wear(Phase3Suits.ANT_MAN);
		husk(-12, 500);
		friend(61.7, -12);
		view(CameraType.FIRST_PERSON, 180, 3);
		rest();
		check("knocks further (" + value(Attributes.ATTACK_KNOCKBACK) + ")", Math.abs(value(Attributes.ATTACK_KNOCKBACK) - 1.8) < 0.01);

		tap(Keys.SLOT_5, 1);
		check("a pebble goes up", until(20, () -> boulders() == 1) && cooldown(AntTactics.PROJECTION) > 0);
		until(30, () -> of(p -> p.level().getEntities(Phase3Entities.GROWN_PEBBLE, e -> e.tickCount >= 16).size()) == 1);
		shot("83_grown");
		check("a boulder comes down (" + (500 - zombies()) + ")", until(40, () -> zombies() < 485));
		check("beside a friend, who is spared", friendsWhole());
		check("nothing stays", until(40, () -> boulders() == 0));
		check("nor is anything broken", test(p -> net.minecraft.core.BlockPos.betweenClosedStream(56, y - 1, -16, 65, y - 1, -8).noneMatch(pos -> p.level().getBlockState(pos).isAir())
				&& net.minecraft.core.BlockPos.betweenClosedStream(56, y, -16, 65, y + 2, -8).allMatch(pos -> p.level().getBlockState(pos).isAir())));
		command("kill @e[type=minecraft:wolf]");
		// Under a roof
		command("fill 56 " + (y + 4) + " -16 65 " + (y + 4) + " -8 minecraft:stone_bricks");
		husk(-12, 500);
		rest();
		tap(Keys.SLOT_5, 1);
		check("under a roof too", until(60, () -> zombies() < 485));
		command("fill 56 " + (y + 4) + " -16 65 " + (y + 4) + " -8 minecraft:air");
		husk(-12, 500);
		rest();
		tap(Keys.SLOT_5, 1);
		boolean there = until(10, () -> boulders() == 1);
		die();
		check("without who threw it there is none", there && until(20, () -> of(p -> p.level().getServer().overworld().getEntities(Phase3Entities.GROWN_PEBBLE, e -> !e.isRemoved()).isEmpty())) && zombies() == 500);
		live();

		// Growing
		become("ant_man", AntTactics.COLOSSUS);
		wear(Phase3Suits.ANT_MAN);
		clear();
		view(CameraType.THIRD_PERSON_BACK, 180, 25);
		rest();
		float usual = takes();
		double pace = of(p -> p.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue());
		tap(Keys.PRIMARY, 2);
		check("he shrinks", until(20, () -> scale() < 0.13));
		free(60.5, -1.5);
		friend(62, 0.5);
		rest();
		ctx.waitTicks(3);
		tap(Keys.PRIMARY, 3);
		shot("83_sudden_growth");
		check("growing throws them (" + zombies() + ")", until(20, () -> zombies() < 100 && of(p -> husks(p).getFirst().getZ()) < -2.7));
		check("not his friends", friendsWhole());
		command("kill @e[type=minecraft:wolf]");
		clear();
		until(20, () -> Math.abs(scale() - 1) < 0.01);
		free(60.5, -4.5);
		rest();
		tap(Keys.UTILITY, 6);
		shot("83_giant_growth");
		check("a giant throws them further", until(30, () -> zombies() < 100 && of(p -> husks(p).getFirst().getZ()) < -7));
		check("nine blocks tall", until(40, () -> scale() > 4.9));
		float less = takes();
		check("and holds better (" + less + " for " + usual + ")", usual > 0 && Math.abs(less / usual - 0.7) < 0.02);
		double strides = value(Attributes.MOVEMENT_SPEED) / pace;
		check("but goes slower (" + strides + ")", strides > 1.1 && strides < 1.15);
		check("knocks further still (" + value(Attributes.ATTACK_KNOCKBACK) + ")", Math.abs(value(Attributes.ATTACK_KNOCKBACK) - 3.8) < 0.01);

		// The Wasp, in the middle of it
		wear(Phase3Suits.WASP);
		check("the suit of the Wasp makes no giant", until(60, () -> Math.abs(scale() - 1) < 0.01));
		husk(-12, 500);
		view(CameraType.FIRST_PERSON, 180, 3);
		rest();
		tap(Keys.SLOT_5, 1);
		check("but it throws boulders", until(60, () -> zombies() < 485));
		clear();
		tap(Keys.PRIMARY, 2);
		until(20, () -> scale() < 0.13);
		free(60.5, -1.5);
		rest();
		ctx.waitTicks(3);
		tap(Keys.PRIMARY, 3);
		check("and grows as suddenly", until(20, () -> zombies() < 100));
		server(p -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.item.ItemStack.EMPTY));
		check("without the suit, nothing of it stays", until(20, () -> value(Attributes.ATTACK_KNOCKBACK) == 0));

		// Whoever stands in a dome, and whoever stands beside it
		wear(Phase3Suits.ANT_MAN);
		net.minecraft.core.BlockPos source = new net.minecraft.core.BlockPos(60, y - 1, -14);
		clear();
		summonHusk(60.5, -12, 100);
		dome(source);
		view(CameraType.FIRST_PERSON, 180, -15);
		rest();
		tap(Keys.SLOT_5, 5);
		check("no boulder is tossed into a dome", boulders() == 0 && cooldown(AntTactics.PROJECTION) == 0);
		view(CameraType.FIRST_PERSON, 180, 3);
		tap(Keys.SLOT_5, 5);
		boolean tossed = boulders() == 1;
		check("aimed at who is inside, it comes down before the dome", tossed && until(60, () -> boulders() == 0) && zombies() == 100);
		summonHusk(60.5, -5.2, 100);
		summonHusk(60.5, -6.8, 100);
		check("one of the two is in, the other is not", until(40, () -> covered(-6.8) && !covered(-5.2)));
		rest();
		tap(Keys.SLOT_5, 5);
		check("beside it, it falls on who is outside", until(60, () -> healthAt(-5.2) < 90) && until(60, () -> boulders() == 0));
		check("and not on who is inside", healthAt(-6.8) == 100 && healthAt(-12) == 100);
		clear();
		summonHusk(60.5, -5.2, 100);
		summonHusk(60.5, -6.8, 100);
		command("tp @a 60.5 " + y + " -4.2 180 5");
		ctx.waitTicks(3);
		tap(Keys.PRIMARY, 2);
		until(20, () -> scale() < 0.13);
		rest();
		ctx.waitTicks(3);
		tap(Keys.PRIMARY, 3);
		check("growing throws who is outside, not who is inside", until(20, () -> healthAt(-5.2) < 100) && healthAt(-6.8) == 100);
		server(p -> com.mcumod.core.energy.EnergyDomes.remove(p.level(), source));
	}

	/** One of energy, seven blocks and a half around there. */
	private void dome(net.minecraft.core.BlockPos source) {
		server(p -> com.mcumod.core.energy.EnergyDomes.raise(p.level(), com.mcumod.core.energy.EnergyDome.over(source, new Vec3(source.getX() + 0.5, y, source.getZ() - 0.5), y, 0.5f, 7.9f, 7.9f,
				com.mcumod.core.energy.EnergyDome.BLUE_VIOLET, new com.mcumod.core.energy.EnergyReserve.Rules(400, 1, 100, 0.5f))));
	}

	/** Those that stood there when it began: the first two of a row are told by where they were put, for a blow moves them. */
	private float healthAt(double z) {
		return of(p -> husks(p).stream().min(java.util.Comparator.comparingDouble(e -> Math.abs(e.getZ() - z))).map(LivingEntity::getHealth).orElse(-1f));
	}

	private boolean covered(double z) {
		return test(p -> com.mcumod.core.energy.EnergyDomes.covering(p.level(), new Vec3(60.5, y + 1, z)) != null);
	}

	private boolean friendsWhole() {
		return test(p -> p.level().getEntities(EntityTypes.WOLF, LivingEntity::isAlive).stream().allMatch(w -> w.getHealth() == w.getMaxHealth()));
	}


	/** Shrinks, and waits for it. */
	private void shrink() {
		tap(Keys.PRIMARY, 2);
		until(20, () -> scale() < 0.13);
	}

	private void grow() {
		tap(Keys.PRIMARY, 2);
		until(20, () -> Math.abs(scale() - 1) < 0.01);
	}

	/** What was spent comes back within a few ticks: the lowest it goes. */
	private float leastStamina() {
		float least = of(ResourceType.STAMINA);
		for (int i = 0; i < 20; i++) {
			ctx.waitTicks(1);
			least = Math.min(least, of(ResourceType.STAMINA));
		}
		return least;
	}

	/** It comes back several points at once, twice a second: just after that, what is spent shows. */
	private void rested() {
		rest();
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.STAMINA, 99)));
		for (int i = 0; i < 40 && of(ResourceType.STAMINA) < 100; i++) ctx.waitTicks(1);
	}

	private void passes(String who) {
		husk(-5, 100);
		view(CameraType.FIRST_PERSON, 180, 6);
		rest();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 1);
		check(who + " goes through", until(20, () -> playerZ() < -5.5) && zombies() < 100 && cooldown(AntTactics.PASS) > 0);
		check(who + " is back to size", until(20, () -> Math.abs(scale() - 1) < 0.01));
		check(who + " faces their back", ctx.computeOnClient(mc -> Math.abs(net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot()))) < 30);
	}

	private void tiny() {
		page("ant_man", "84_ant_tree");
		become("ant_man", AntTactics.TINY);
		wear(Phase3Suits.ANT_MAN);
		passes("Ant-Man");
		shot("84_behind");

		// Against a wall, in a niche, through a dome, through a boss
		command("fill 56 " + y + " -7 65 " + (y + 4) + " -7 minecraft:stone_bricks");
		husk(-5.4, 100);
		command("tp @a 60.5 " + y + " 0.5 180 6");
		rest();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 14);
		check("never into the wall behind them, nor past it (" + playerZ() + ")", playerZ() > -6 && test(p -> p.level().noCollision(p)));
		command("fill 59 " + y + " -7 61 " + (y + 4) + " -4 minecraft:stone_bricks");
		command("fill 60 " + y + " -6 60 " + (y + 4) + " -4 minecraft:air");
		husk(-5.4, 100);
		command("tp @a 60.5 " + y + " 0.5 180 6");
		rest();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 14);
		check("no room behind, no way", Math.abs(playerZ() - 0.5) < 0.1 && cooldown(AntTactics.PASS) == 0 && zombies() == 100 && Math.abs(scale() - 1) < 0.01);
		command("fill 56 " + y + " -7 65 " + (y + 4) + " -4 minecraft:air");
		net.minecraft.core.BlockPos source = new net.minecraft.core.BlockPos(60, y - 1, -13);
		husk(-5, 100);
		server(p -> com.mcumod.core.energy.EnergyDomes.raise(p.level(), com.mcumod.core.energy.EnergyDome.over(source, new Vec3(60.5, y, -13.5), y, 0.5f, 7.9f, 7.9f, com.mcumod.core.energy.EnergyDome.BLUE_VIOLET, new com.mcumod.core.energy.EnergyReserve.Rules(400, 1, 100, 0.5f))));
		rest();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 14);
		McuMod.LOGGER.info("[check] note: at the edge of a dome he ends at {}", playerZ());
		check("never into a dome", test(p -> com.mcumod.core.energy.EnergyDomes.covering(p.level(), p.getBoundingBox().getCenter()) == null));
		server(p -> com.mcumod.core.energy.EnergyDomes.remove(p.level(), source));
		clear();
		command("tp @a 60.5 " + y + " 0.5 180 0");
		command("summon minecraft:warden 60.5 " + y + " -4 {NoAI:1b}");
		ctx.waitTicks(3);
		rest();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 14);
		check("not through somebody as big as a room", Math.abs(playerZ() - 0.5) < 0.1 && cooldown(AntTactics.PASS) == 0);
		command("tp @e[type=minecraft:warden] 0 -100 0");
		command("kill @e[type=minecraft:warden]");
		friend(60.5, -4);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 14);
		check("nor through a friend", Math.abs(playerZ() - 0.5) < 0.1);
		command("kill @e[type=minecraft:wolf]");

		// Small
		husk(-2.5, 500);
		ctx.waitTicks(70);
		rest();
		float usual = hit();
		double pace = of(p -> p.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue());
		shrink();
		server(p -> husks(p).forEach(e -> e.damageCooldownTime = 0));
		float first = hit();
		server(p -> husks(p).forEach(e -> e.damageCooldownTime = 0));
		float second = hit();
		check("the first blow counts double (" + first + ", then " + second + " for " + usual + ")", Math.abs(first / usual - 2) < 0.02 && Math.abs(second / usual - 1) < 0.02);
		double steps = value(Attributes.MOVEMENT_SPEED) / pace;
		check("quick for his size (" + steps + ")", Math.abs(steps - 1.15) < 0.01);

		// In the middle of a blow
		rest();
		hit();
		float before = of(ResourceType.STAMINA);
		tap(Keys.PRIMARY, 0);
		float after = leastStamina();
		boolean changes = !test(PymSize::isSmall);
		check("growing after a blow is free (" + before + ", " + after + ")", changes && after >= before);
		until(20, () -> Math.abs(scale() - 1) < 0.01);
		ctx.waitTicks(30);
		rested();
		before = of(ResourceType.STAMINA);
		tap(Keys.PRIMARY, 0);
		after = leastStamina();
		changes = test(PymSize::isSmall);
		check("but not at any time (" + before + ", " + after + ")", changes && after < before);
		rest();
		grow();

		// A giant, for half the time
		clear();
		rest();
		tap(Keys.UTILITY, 1);
		long since = of(p -> p.level().getGameTime());
		check("a giant", until(40, () -> scale() > 4.9));
		rest();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 3);
		check("too big to go through anybody", cooldown(AntTactics.PASS) == 0);
		until(460, () -> of(p -> p.getAttachedOrElse(McuAttachments.PYM_SIZE, 0)) == 0);
		long lasted = of(p -> p.level().getGameTime()) - since;
		check("for half the time (" + lasted + " ticks)", lasted > 390 && lasted < 415);
		until(60, () -> Math.abs(scale() - 1) < 0.01);

		command("effect clear @a"); // worn out
		wear(Phase3Suits.WASP);
		passes("the Wasp");
		shot("84_wasp_behind");
		shrink();
		check("and she is quick too", Math.abs(value(Attributes.MOVEMENT_SPEED) / pace - 1.15) < 0.01);
		die();
		live();
		check("nothing is left of it", Math.abs(scale() - 1) < 0.01);
	}


	private void kickFilm(String name, boolean own) {
		become("spider", SpiderTactics.ACROBAT);
		wear(Phase3Suits.SPIDER_MAN);
		clear();
		beam(true);
		summonHusk(60.5, -25.5, 500);
		view(CameraType.FIRST_PERSON, 180, -35);
		if (!own) stage(new Vec3(68.7, y + 3.6, -19.5), new Vec3(60.5, y + 3.2, -19), 70);
		plain();
		hang();
		Film film = Film.start(ctx, name);
		film.until(26, () -> playerZ() < (own ? -12.5 : -11.5));
		if (own) ctx.runOnClient(mc -> mc.player.setXRot(24f));
		ctx.getInput().releaseKey(Keys.UTILITY);
		ctx.getInput().releaseKey(Keys.FORWARD);
		film.roll(34).stop();
		if (!own) FixedCamera.leave(ctx);
		beam(false);
	}

	private void trapFilm() {
		become("spider", SpiderTactics.WEAVER);
		wear(Phase3Suits.SPIDER_MAN);
		clear();
		walls(6);
		view(CameraType.FIRST_PERSON, 180, 9);
		stage(new Vec3(62.6, y + 3.4, 4.4), new Vec3(60.4, y + 1.0, -7), 66);
		command("summon minecraft:husk 60.5 " + y + " -17 {PersistenceRequired:1b,attributes:[{id:\"minecraft:movement_speed\",base:0.34}]}");
		Film film = Film.start(ctx, "piege").roll(3);
		tap(Keys.SLOT_5, 0);
		film.until(90, () -> hasEffect(MobEffects.SLOWNESS)).roll(34).stop();
		FixedCamera.leave(ctx);
		walls(0);
	}

	// ------------------------------------------------------------------------------------------------ Spider-Man

	/** Something to swing from, up there. */
	private void beam(boolean there) {
		command("fill 58 " + (y + 24) + " -20 63 " + (y + 26) + " -20 minecraft:" + (there ? "stone_bricks" : "air"));
	}

	/** From the height of a roof, on a web, going forward. */
	private void hang() {
		command("tp @a 60.5 " + (y + 6) + " 0.5 180 -35");
		ctx.waitTicks(2);
		ctx.getInput().holdKey(Keys.FORWARD);
		ctx.getInput().holdKey(Keys.UTILITY);
		until(20, () -> test(p -> p.hasAttached(McuAttachments.WEB_LINE)));
	}

	/** Whether he still had a line at the end of the very tick in which the key went up: the server only hears of it then, and cannot have answered. Null until it does. */
	private static volatile Boolean hangsOn;
	private static boolean watched;

	private void watchHisHand() {
		var key = com.mcumod.client.input.McuKeyMappings.key(com.mcumod.core.abilities.ActionSlot.UTILITY);
		if (!watched) net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (hangsOn == null && mc.player != null && !key.isDown()) hangsOn = mc.player.hasAttached(McuAttachments.WEB_LINE);
		});
		watched = true;
		hangsOn = null;
	}

	/** Lets go once that far. */
	private void letGoAt(double z) {
		for (int i = 0; i < 40 && playerZ() > z; i++) ctx.waitTicks(1);
		ctx.getInput().releaseKey(Keys.UTILITY);
	}

	private List<Vec3> straight(int moves, double pace) {
		return java.util.stream.IntStream.rangeClosed(1, moves).mapToObj(i -> new Vec3(60.5, y + 1, 0.5 - i * pace)).toList();
	}

	/** Whether the server takes that many moves of the other player in one tick, or pulls them back. @param pace blocks for each */
	private boolean lateBy(int moves, double pace, boolean web) {
		return of(p -> {
			ServerPlayer other = p.level().getServer().getPlayerList().getPlayerByName(Doll.NAME);
			other.teleportTo(60.5, y + 1, 0.5);
			if (web) other.setAttached(McuAttachments.WEB_LINE, new com.mcumod.core.attachment.WebLine(other.level().dimension().identifier().toString(), new Vec3(60.5, y + 24, -20), 30));
			boolean taken = Doll.takes(other, straight(moves, pace));
			other.removeAttached(McuAttachments.WEB_LINE);
			return taken;
		});
	}

	private int webbed() {
		return of(p -> (int) husks(p).stream().filter(e -> e.getAttachedOrElse(McuAttachments.WEBBED, 0L) > p.level().getGameTime()).count());
	}

	private double speed(net.minecraft.world.entity.EntityType<?> type) {
		return of(p -> p.level().getEntities(type, e -> true).stream().mapToDouble(e -> e.getDeltaMovement().length()).max().orElse(0));
	}

	private void acrobat() {
		page("spider", "81_spider_tree");
		ways("spider", SpiderTactics.ACROBAT, SpiderTactics.WEAVER);
		become("spider", SpiderTactics.ACROBAT);
		wear(Phase3Suits.SPIDER_MAN);
		husk(-6, 500);
		view(CameraType.FIRST_PERSON, 180, 5);
		rest();
		tap(Keys.PRIMARY, 2);
		check("he wraps them", until(20, () -> webbed() == 1));
		long holds = of(p -> husks(p).getFirst().getAttachedOrElse(McuAttachments.WEBBED, 0L) - p.level().getGameTime());
		check("for less long (" + holds + " ticks)", holds > 70 && holds <= 91);
		server(p -> husks(p).forEach(e -> e.damageCooldownTime = 0));
		float usual = hit();
		check("standing, he strikes as anybody (" + usual + ")", Math.abs(usual - 10) < 0.1);

		// The kick
		beam(true);
		husk(-22, 500);
		view(CameraType.THIRD_PERSON_BACK, 180, -35);
		rest();
		hang();
		watchHisHand();
		letGoAt(-11.5);
		check("his own game does not wait for the server to let go", soon(5, () -> hangsOn != null) && !hangsOn);
		check("let go in full flight, it is a kick", until(20, () -> test(SpiderTactics::isKicking) || zombies() < 500));
		shot("81_swing_kick");
		check("that finds whoever is ahead", until(40, () -> zombies() < 490));
		shot("81_kick_lands");
		check("he bounces off (" + (500 - zombies()) + ")", until(20, () -> !test(SpiderTactics::isKicking)));
		ctx.getInput().releaseKey(Keys.FORWARD);
		float own = of(ServerPlayer::getHealth);
		check("and lands unhurt", until(100, () -> test(ServerPlayer::onGround)) && ownHealth() >= own);

		// The server has fallen behind: there and back in the same tick.
		clear();
		husk(-6, 500);
		server(p -> {
			ServerPlayer other = Doll.join(p.level().getServer());
			other.setAttached(McuAttachments.HERO_PROGRESS, com.mcumod.core.progression.HeroProgress.NEW);
			HeroPowers.grantPath(other, "spider");
			HeroPowers.addXp(other, "spider", 1_000_000);
			other.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(other).buy(com.mcumod.core.progression.SkillTree.get(SpiderTactics.ACROBAT)));
			maxOut(other, "spider");
			dress(other, Phase3Suits.SPIDER_MAN);
			fill(other);
			other.teleportTo(60.5, y + 1, 0.5);
		});
		ctx.waitTicks(5);
		String said = of(p -> {
			ServerPlayer other = p.level().getServer().getPlayerList().getPlayerByName(Doll.NAME);
			var cast = com.mcumod.core.McuCore.PIPELINE.cast(SpiderTactics.KICK, new com.mcumod.core.abilities.AbilityContext(new com.mcumod.core.abilities.ServerPlayerCaster(other), com.mcumod.core.abilities.ActionSlot.UTILITY, com.mcumod.core.abilities.AbilitySource.INNATE, 1));
			Doll.walk(other, java.util.stream.DoubleStream.of(-1, -2.5, -4, -5.3, -4.5, -3.5, -2.5, -1.5, -0.5).mapToObj(z -> new Vec3(60.5, y + 1, z)).toList());
			return cast + ", then at " + other.position() + ", " + (500 - husks(p).getFirst().getHealth()) + " lost";
		});
		check("a kick counts wherever he is by the end of the tick (" + said + ")", until(5, () -> zombies() < 500));
		// No word from him for a while: the server lets him fall by itself, though he still flies.
		clear();
		husk(-6, 500);
		server(p -> Doll.with(p.level().getServer(), other -> other.teleportTo(60.5, y + 1, 0.5)));
		server(p -> Doll.with(p.level().getServer(), other -> {
			Doll.walk(other, List.of(new Vec3(60.5, y + 1.2, 0)));
			com.mcumod.core.McuCore.PIPELINE.cast(SpiderTactics.KICK, new com.mcumod.core.abilities.AbilityContext(new com.mcumod.core.abilities.ServerPlayerCaster(other), com.mcumod.core.abilities.ActionSlot.UTILITY, com.mcumod.core.abilities.AbilitySource.INNATE, 1));
		}));
		ctx.waitTicks(15); // on purpose: as long as his line is silent
		String silent = of(p -> {
			ServerPlayer other = p.level().getServer().getPlayerList().getPlayerByName(Doll.NAME);
			String before = "on the ground for the server: " + other.onGround();
			Doll.walk(other, java.util.stream.DoubleStream.of(-1, -2.5, -4, -5.3).mapToObj(z -> new Vec3(60.5, y + 1, z)).toList());
			return before + ", " + (500 - husks(p).getFirst().getHealth()) + " lost";
		});
		check("and however long nothing is heard of him (" + silent + ")", silent.contains("server: true") && until(5, () -> zombies() < 500));
		// Eight moves heard in one tick: on foot the game takes nobody that far, and on a web no further than webs go.
		clear();
		check("nobody goes that fast on foot, however late the server is", !lateBy(8, 1.65, false));
		check("on a web they do", lateBy(8, 1.65, true));
		check("but not twice as fast", !lateBy(8, 3.4, true));
		husk(-13, 500);
		server(p -> Doll.with(p.level().getServer(), other -> {
			fill(other);
			other.teleportTo(other.level(), 60.5, y + 1, 0.5, java.util.Set.of(), 180, -48, false);
			var cast = com.mcumod.core.McuCore.PIPELINE.cast(com.mcumod.phases.phase3.ability.SpiderAbilities.SWING, new com.mcumod.core.abilities.AbilityContext(new com.mcumod.core.abilities.ServerPlayerCaster(other), com.mcumod.core.abilities.ActionSlot.UTILITY, com.mcumod.core.abilities.AbilitySource.INNATE, 1));
			McuMod.LOGGER.info("[check] note: the other one swings: {}", cast);
			Doll.walk(other, List.of(new Vec3(60.5, y + 1.2, -0.8)));
		}));
		ctx.waitTicks(15); // on purpose: as long as his line is silent
		String late = of(p -> {
			ServerPlayer other = p.level().getServer().getPlayerList().getPlayerByName(Doll.NAME);
			String before = "on a web: " + other.hasAttached(McuAttachments.WEB_LINE) + ", on the ground for the server: " + other.onGround();
			com.mcumod.core.McuCore.PIPELINE.channels().release(new com.mcumod.core.abilities.ServerPlayerCaster(other), com.mcumod.core.abilities.ActionSlot.UTILITY);
			return before + ", a kick: " + SpiderTactics.isKicking(other);
		});
		check("he let go in the air, whatever the server believes (" + late + ")", late.equals("on a web: true, on the ground for the server: true, a kick: true"));
		boolean taken = of(p -> Doll.takes(p.level().getServer().getPlayerList().getPlayerByName(Doll.NAME), straight(8, 1.65)));
		check("and kicks from as far as he comes (" + taken + ")", taken && until(5, () -> zombies() < 500));
		server(p -> Doll.with(p.level().getServer(), other -> other.connection.disconnect(net.minecraft.network.chat.Component.literal("out"))));

		// Nobody ahead but a friend: straight on, and it ends with the flight.
		clear();
		friend(60.5, -23.5);
		rest();
		hang();
		letGoAt(-11.5);
		boolean kicks = until(20, () -> test(SpiderTactics::isKicking));
		ctx.getInput().releaseKey(Keys.FORWARD);
		check("a friend is not kicked", kicks && until(100, () -> !test(SpiderTactics::isKicking)) && test(p -> p.level().getEntities(EntityTypes.WOLF, LivingEntity::isAlive).stream().allMatch(w -> w.getHealth() == w.getMaxHealth())));
		command("kill @e[type=minecraft:wolf]");

		// Into a wall.
		command("fill 56 " + y + " -16 65 " + (y + 12) + " -16 minecraft:stone_bricks");
		husk(-19, 500);
		rest();
		hang();
		letGoAt(-10);
		ctx.getInput().releaseKey(Keys.FORWARD);
		check("a wall ends it", until(80, () -> !test(SpiderTactics::isKicking) && playerZ() > -15.8) && zombies() == 500);
		command("fill 56 " + y + " -16 65 " + (y + 12) + " -16 minecraft:air");
		// The hero is no more, in the middle of it.
		rest();
		hang();
		for (int i = 0; i < 40 && playerZ() > -11; i++) ctx.waitTicks(1);
		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).respec("spider")));
		ctx.getInput().releaseKey(Keys.UTILITY);
		ctx.getInput().releaseKey(Keys.FORWARD);
		ctx.waitTicks(4); // on purpose: a kick would begin at once
		check("given back, letting go is only letting go", !test(SpiderTactics::isKicking) && !test(p -> p.hasAttached(McuAttachments.WEB_LINE)));
		until(100, () -> test(ServerPlayer::onGround));
		beam(false);

		// Shots
		clear();
		become("spider", SpiderTactics.ACROBAT);
		wear(Phase3Suits.SPIDER_MAN);
		view(CameraType.FIRST_PERSON, 180, 0);
		rest();
		arrow(60.5, -12, 1.5);
		ctx.waitTicks(3); // on purpose: while it flies
		check("asleep, his sense slows nothing (" + speed(EntityTypes.ARROW) + ")", speed(EntityTypes.ARROW) > 1);
		command("kill @e[type=minecraft:arrow]");
		tap(Keys.ULTIMATE, 2);
		arrow(68.5, -7, 1.5);
		ctx.waitTicks(2); // on purpose: while it flies
		check("a shot that goes elsewhere keeps its pace", speed(EntityTypes.ARROW) > 1.2);
		command("kill @e[type=minecraft:arrow]");
		ctx.waitTicks(2);
		arrow(60.5, -9, 1.5);
		check("one that comes at him slows down", until(20, () -> of(p -> p.level().getEntities(EntityTypes.ARROW, SpiderTactics::isSlowed).size()) == 1) && speed(EntityTypes.ARROW) < 0.5);
		shot("81_slowed_shot");
		command("tp @a 64.5 " + y + " 0.5 180 0");
		boolean again = false;
		for (int i = 0; i < 30 && !again; i++) {
			ctx.waitTicks(1);
			again = speed(EntityTypes.ARROW) > 1.2;
		}
		check("out of its way, it goes on as before", again);
		command("kill @e[type=minecraft:arrow]");
	}

	private void arrow(double x, double z, double pace) {
		command("summon minecraft:arrow " + x + " " + (y + 1.2) + " " + z + " {Motion:[0.0,0.0," + pace + "]}");
	}

	/** Two walls on each side of the way north, that far apart, or none. */
	private void walls(int apart) {
		command("fill 50 " + y + " -14 71 " + (y + 4) + " -4 minecraft:air");
		if (apart == 0) return;
		int left = 60 - apart / 2 - 1, right = left + apart + 1;
		for (int x : new int[]{left, right}) command("fill " + x + " " + y + " -14 " + x + " " + (y + 4) + " -4 minecraft:stone_bricks");
	}

	private int traps() {
		return of(p -> p.level().getEntities(Phase3Entities.WEB_TRAP, e -> !e.isRemoved()).size());
	}

	private void weaver() {
		page("spider", "82_spider_tree");
		become("spider", SpiderTactics.WEAVER);
		wear(Phase3Suits.SPIDER_MAN);
		clear();
		walls(10);
		view(CameraType.FIRST_PERSON, 180, 9);
		rest();
		tap(Keys.SLOT_5, 4);
		check("too wide for a web", traps() == 0 && cooldown(SpiderTactics.TRAP) == 0);
		walls(6);
		ctx.waitTicks(3);
		tap(Keys.SLOT_5, 4);
		check("a web between two walls", until(20, () -> traps() == 1) && cooldown(SpiderTactics.TRAP) > 0);
		ctx.waitTicks(14);
		shot("82_web_trap");
		double z = of(p -> p.level().getEntities(Phase3Entities.WEB_TRAP, e -> true).getFirst().getZ());
		friend(60.5, z);
		ctx.waitTicks(5); // on purpose: a web takes whoever touches it at once
		check("friends pass", test(p -> p.level().getEntities(EntityTypes.WOLF, LivingEntity::isAlive).stream().noneMatch(w -> w.hasAttached(McuAttachments.WEBBED))));
		command("kill @e[type=minecraft:wolf]");
		command("tp @a 60.5 " + y + " " + z + " 180 5");
		ctx.waitTicks(4); // on purpose: a web takes whoever touches it at once
		check("and so does he", !test(p -> p.hasAttached(McuAttachments.WEBBED)));
		command("tp @a 60.5 " + y + " 0.5 180 9");
		command("summon minecraft:husk 60.5 " + y + " -14 {PersistenceRequired:1b,Health:100f,attributes:[{id:\"minecraft:max_health\",base:100},{id:\"minecraft:armor\",base:0}]}");
		server(p -> husks(p).forEach(e -> ((net.minecraft.world.entity.Mob) e).setTarget(p)));
		check("who comes at him is held", until(300, () -> webbed() == 1));
		shot("82_caught");
		check("in the web (" + of(p -> husks(p).getFirst().getZ()) + " for " + z + ")", Math.abs(of(p -> husks(p).getFirst().getZ()) - z) < 1);
		// The server has fallen behind, and another player has gone far past it by the end of the tick.
		server(p -> Doll.join(p.level().getServer()).teleportTo(60.5, y, z - 6));
		ctx.waitTicks(5);
		String far = of(p -> {
			ServerPlayer other = p.level().getServer().getPlayerList().getPlayerByName(Doll.NAME);
			Doll.walk(other, java.util.stream.IntStream.rangeClosed(1, 24).mapToObj(i -> new Vec3(60.5, y, z - 6 + i * 0.5)).toList());
			return other.hasAttached(McuAttachments.WEBBED) + " " + (other.getZ() - z);
		});
		check("so is another player, however late the server hears of it (" + far + ")", far.startsWith("true") && Math.abs(Double.parseDouble(far.split(" ")[1])) < 1);
		server(p -> Doll.with(p.level().getServer(), other -> other.connection.disconnect(net.minecraft.network.chat.Component.literal("out"))));
		server(p -> husks(p).forEach(e -> e.damageCooldownTime = 0));
		float more = hit();
		check("and takes more (" + more + ")", Math.abs(more - 12) < 0.1);
		check("the walls are whole", test(p -> net.minecraft.core.BlockPos.betweenClosedStream(56, y, -14, 56, y + 4, -4).allMatch(pos -> p.level().getBlockState(pos).is(net.minecraft.world.level.block.Blocks.STONE_BRICKS))));

		// More than two, too big, and all the ways it goes.
		clear();
		for (int i = 0; i < 2; i++) {
			rest();
			tap(Keys.SLOT_5, 5);
		}
		check("two at a time", until(20, () -> traps() == 2));
		command("summon minecraft:warden 60.5 " + y + " " + z + " {NoAI:1b}");
		check("as big as a room, one tears them", until(20, () -> traps() == 0));
		command("tp @e[type=minecraft:warden] 0 -100 0");
		command("kill @e[type=minecraft:warden]");
		rest();
		tap(Keys.SLOT_5, 5);
		boolean there = traps() == 1;
		walls(0);
		check("without its walls it falls", there && until(20, () -> traps() == 0));
		walls(6);
		ctx.waitTicks(3);
		rest();
		tap(Keys.SLOT_5, 5);
		there = traps() == 1;
		check("it goes after a time", there && until(WebTrap.LIFE + 40, () -> traps() == 0));
		rest();
		tap(Keys.SLOT_5, 5);
		there = traps() == 1;
		server(p -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.item.ItemStack.EMPTY));
		check("and with the suit", there && until(20, () -> traps() == 0));
		wear(Phase3Suits.SPIDER_MAN);
		rest();
		tap(Keys.SLOT_5, 5);
		there = traps() == 1;
		check("and when he changes worlds", there && goneInAnotherWorld(() -> traps() == 0));
		command("tp @a 60.5 " + y + " 0.5 180 9");
		ctx.waitTicks(5);
		rest();
		tap(Keys.SLOT_5, 5);
		there = traps() == 1;
		die();
		check("and with its owner", there && until(20, () -> of(p -> p.level().getServer().overworld().getEntities(Phase3Entities.WEB_TRAP, e -> !e.isRemoved()).isEmpty())));
		live();
		walls(0);

		// The shot and the pull
		become("spider", SpiderTactics.WEAVER);
		wear(Phase3Suits.SPIDER_MAN);
		clear();
		for (int i = 0; i < 5; i++) free(56.5 + i * 2, -10);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		rest();
		tap(Keys.PRIMARY, 3);
		shot("82_more_webs");
		check("one shot wraps four", until(20, () -> webbed() == 4));
		double before = of(p -> husks(p).stream().filter(e -> e.hasAttached(McuAttachments.WEBBED)).mapToDouble(Entity::getZ).min().orElse(0));
		rest();
		tap(Keys.SECONDARY, 6);
		shot("82_dragged_along");
		check("and pulling one brings them all", until(40, () -> of(p -> husks(p).stream().filter(e -> e.hasAttached(McuAttachments.WEBBED)).mapToDouble(Entity::getZ).min().orElse(0)) > before + 2));
		check("but not who was free", test(p -> husks(p).stream().filter(e -> !e.hasAttached(McuAttachments.WEBBED)).allMatch(e -> Math.abs(e.getZ() + 10) < 0.5)));
	}

	/** One that never walks, but can be moved. */
	private void free(double x, double z) {
		command("summon minecraft:husk " + x + " " + y + " " + z + " {PersistenceRequired:1b,Health:100f,attributes:[{id:\"minecraft:max_health\",base:100},{id:\"minecraft:armor\",base:0},{id:\"minecraft:movement_speed\",base:0},{id:\"minecraft:knockback_resistance\",base:0}]}");
	}

	/** Ready, alone, seen from there. */
	private void stage(Vec3 from, Vec3 towards, int fov) {
		command("kill @e[type=minecraft:item]");
		command("kill @e[type=minecraft:experience_orb]");
		rest();
		if (from != null) FixedCamera.place(ctx, from, towards, fov);
	}

	private void guardFilm() {
		become("panther", PantherTactics.KING);
		wear(Phase3Suits.BLACK_PANTHER);
		clear();
		for (int i = 0; i < 3; i++) command("summon minecraft:husk " + (57.5 + i * 3) + " " + y + " -11 {PersistenceRequired:1b,Health:24f}");
		view(CameraType.FIRST_PERSON, 180, 2);
		stage(new Vec3(65.6, y + 2.6, -4.6), new Vec3(60.2, y + 1.0, -2.2), 72);
		Film film = Film.start(ctx, "garde").roll(4);
		tap(Keys.SLOT_5, 0);
		film.roll(110).stop();
		FixedCamera.leave(ctx);
	}

	private void huntFilm() {
		become("panther", PantherTactics.HUNTER);
		wear(Phase3Suits.BLACK_PANTHER);
		clear();
		command("fill 61 " + y + " -8 66 " + (y + 3) + " -8 minecraft:stone_bricks");
		summonHusk(59.3, -9.6, 500);
		view(CameraType.FIRST_PERSON, 173, 3);
		stage(new Vec3(62.6, y + 2.6, 4.6), new Vec3(60.6, y + 1.2, -5), 66);
		Film film = Film.start(ctx, "traque").roll(4);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 0);
		film.roll(16);
		// It walks behind the wall, and still shows.
		for (int i = 0; i < 50; i++) {
			double x = 59.3 + i * 0.11;
			command("tp @e[type=minecraft:husk] " + x + " " + y + " -9.6 -90 0");
			film.roll(1);
		}
		film.roll(14).stop();
		FixedCamera.leave(ctx);
		command("fill 61 " + y + " -8 66 " + (y + 3) + " -8 minecraft:air");
	}
}
