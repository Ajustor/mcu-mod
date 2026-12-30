package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.fx.InfraredScan;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.ability.PantherTactics;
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

	private static final List<String> PARTS = List.of("panther_king", "panther_hunter", "last_films");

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
		fits("panther", PantherTactics.KING, PantherTactics.HUNTER);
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
		ctx.waitTicks(25);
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
		ctx.waitTicks(45);
		check("then stops (" + (struck - zombies()) + ")", Math.abs(struck - zombies() - 6) < 0.1);

		// The hunt
		at(0.5);
		husk(-14, 500);
		float usual = hit();
		command("fill 57 " + y + " -8 64 " + (y + 4) + " -8 minecraft:stone_bricks");
		rest();
		tap(Keys.SLOT_6, 6);
		check("nobody is hunted through a wall", !test(p -> p.hasAttached(McuAttachments.PREY)) && cooldown(PantherTactics.HUNT) == 0);
		command("fill 57 " + y + " -8 64 " + (y + 4) + " -8 minecraft:air");
		ctx.waitTicks(3);
		tap(Keys.SLOT_6, 4);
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
		tap(Keys.SLOT_6, 4);
		check("one prey at a time, and as big as one likes", until(20, () -> outlined(EntityTypes.WARDEN)) && !outlined(EntityTypes.HUSK));
		command("tp @e[type=minecraft:warden] 60.5 " + y + " " + (int) -(PantherTactics.TRAIL + 6));
		check("too far, it is lost", until(20, () -> !test(p -> p.hasAttached(McuAttachments.PREY))));
		command("kill @e[type=minecraft:warden]");
		until(60, () -> of(p -> p.level().getEntities(EntityTypes.WARDEN, e -> true).isEmpty()));
		rest();
		tap(Keys.SLOT_6, 4);
		boolean hunted = test(p -> p.hasAttached(McuAttachments.PREY));
		server(p -> husks(p).forEach(e -> e.hurtServer(p.level(), p.damageSources().genericKill(), 100_000)));
		check("dead, it is over", hunted && until(20, () -> !test(p -> p.hasAttached(McuAttachments.PREY))));
		husk(-14, 500);
		rest();
		tap(Keys.SLOT_6, 4);
		hunted = test(p -> p.hasAttached(McuAttachments.PREY));
		check("no longer than its time", hunted && until(PantherTactics.HUNT_TICKS + 40, () -> !test(p -> p.hasAttached(McuAttachments.PREY))));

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

	// ------------------------------------------------------------------------------------------------ films

	private void films(String only) {
		ctx.getInput().resizeWindow(1280, 720);
		command("gamerule advance_time false");
		if (only.isEmpty() || only.contains("garde")) guardFilm();
		if (only.isEmpty() || only.contains("traque")) huntFilm();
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
		tap(Keys.SLOT_6, 0);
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
