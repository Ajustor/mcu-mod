package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.SkillScreen;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroExperience;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** The two ways each tree parts in: the choice on the skill screen, then what each of them does. */
class BranchScenes extends HeroScenes {

	BranchScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void play() {
		experience();
		screen();
		hulk();
		clear();
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	// ------------------------------------------------------------------------------------------------ experience

	private void experience() {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			p.setAttached(McuAttachments.WINS, Map.of());
			HeroPowers.grantPath(p, "hulk");
			HeroPowers.grantPath(p, "mystic");
			HeroPowers.addXp(p, "mystic", 100);
			HeroExperience.share(p, 80);
		});
		check("all of it for the main path, half for the other", xp("mystic") == 180 && xp("hulk") == 40);
		server(p -> HeroExperience.won(p, "mcu:red_skull", HeroExperience.BOSS));
		check("the first win is the business of the story", xp("mystic") == 180);
		server(p -> HeroExperience.won(p, "mcu:red_skull", HeroExperience.BOSS));
		check("nothing twice in a day", xp("mystic") == 180);
		server(p -> p.setAttached(McuAttachments.WINS, Map.of("mcu:red_skull", p.level().getServer().overworld().getGameTime() - HeroExperience.DAY)));
		server(p -> HeroExperience.won(p, "mcu:red_skull", HeroExperience.BOSS));
		check("but the day after", xp("mystic") == 330 && xp("hulk") == 115);
	}

	private int xp(String path) {
		return sp.getServer().computeOnServer(s -> HeroPowers.progress(s.getPlayerList().getPlayers().getFirst()).xp(path));
	}

	// ------------------------------------------------------------------------------------------------ the choice

	private void screen() {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.grantPath(p, "hulk");
			HeroPowers.addXp(p, "hulk", HeroProgress.xpForLevel(14));
		});
		ctx.getInput().resizeWindow(1920, 1080);
		language("fr_fr");
		open("hulk");
		hover(s -> s.centre("professor"));
		shot("70_both_open");
		click(s -> s.centre("ravager"), InputConstants.MOUSE_BUTTON_LEFT);
		shot("70_about_to_choose");
		learn();
		check("the ravager is learnt", rank("ravager") == 1);
		click(s -> s.centre("professor"), InputConstants.MOUSE_BUTTON_LEFT);
		shot("70_other_closed");
		learn();
		check("the other way is closed", rank("professor") == 0);
		click(s -> s.centre("rampage"), InputConstants.MOUSE_BUTTON_LEFT);
		learn();
		check("the same way goes on", rank("rampage") == 1);

		server(p -> p.setAttached(McuAttachments.FIGHTING, p.level().getGameTime() + 200));
		ctx.waitTicks(3);
		click(SkillScreen::centreOfRespec, InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
		check("no reset in the middle of a fight", rank("ravager") == 1);
		shot("70_no_reset_fighting");
		server(p -> p.setAttached(McuAttachments.FIGHTING, 0L));
		ctx.waitTicks(3);
		click(SkillScreen::centreOfRespec, InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
		check("a reset opens both ways again", rank("ravager") == 0);
		click(s -> s.centre("professor"), InputConstants.MOUSE_BUTTON_LEFT);
		learn();
		check("and the other can be taken", rank("professor") == 1);
		ctx.getInput().resizeWindow(640, 480);
		ctx.waitTicks(4);
		open("hulk");
		shot("70_small");
		ctx.setScreen(() -> null);
		ctx.getInput().resizeWindow(854, 480);
		language("en_us");
	}

	private void learn() {
		click(SkillScreen::centreOfLearn, InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
	}

	// ------------------------------------------------------------------------------------------------ Hulk

	private void hulk() {
		become("hulk", "ravager");
		check("the ravager has nothing of the professor", rank("aftershock") == 1 && rank("gamma_wave") == 0);
		transform();
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		rage(100);
		ctx.waitTicks(25);
		check("a full gauge strikes harder", test(p -> p.getAttributeValue(Attributes.ATTACK_DAMAGE) > 12));

		zombie(-14);
		float hp = zombies();
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(InputConstants.KEY_B, 4);
		shot("71_rock_in_the_air");
		ctx.waitTicks(15);
		check("the rock hurts", zombies() < hp);

		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		zombie(-3);
		tap(InputConstants.KEY_N, 5);
		shot("71_roar");
		check("the roar weakens", sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, e -> e.hasEffect(MobEffects.WEAKNESS)).size() == 1));

		zombie(-3);
		rage(100);
		hp = zombies();
		double z = playerZ();
		ctx.getInput().holdKey(InputConstants.KEY_H);
		ctx.waitTicks(8);
		shot("71_rampage");
		ctx.waitTicks(24);
		ctx.getInput().releaseKey(InputConstants.KEY_H);
		check("the rampage hurts (" + (hp - zombies()) + ")", hp - zombies() > 20);
		check("and goes forward (" + (z - playerZ()) + ")", z - playerZ() > 1);

		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		rage(100);
		zombie(-10); // out of reach of the first wave
		hp = zombies();
		tap(InputConstants.KEY_G, 4);
		check("the first wave does not get there", zombies() == hp);
		ctx.waitTicks(10);
		shot("71_aftershock");
		check("the second does", zombies() < hp);

		rage(20);
		float before = rage();
		zombie(-3);
		server(p -> husks(p).forEach(e -> e.hurtServer(p.level(), p.damageSources().playerAttack(p), 10000)));
		ctx.waitTicks(3);
		check("beating somebody feeds the rage (" + (rage() - before) + ")", rage() - before > 12);
		server(HulkAbilities::calm);
		ctx.waitTicks(40);

		become("hulk", "professor");
		transform();
		check("transformed with 20 rage", transformed());
		server(p -> p.setAttached(McuAttachments.FIGHTING, 0L));
		rage(60);
		before = rage();
		ctx.waitTicks(100);
		check("the professor stays himself away from a fight", rage() >= before);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		zombie(-4);
		server(p -> p.setHealth(10));
		hp = zombies();
		tap(InputConstants.KEY_H, 4);
		shot("72_gamma_wave");
		check("the gamma wave mends him", ownHealth() > 16);
		check("and burns the others", zombies() < hp);
		check("he strikes less hard", test(p -> p.getAttributeValue(Attributes.ATTACK_DAMAGE) < 9));
		server(HulkAbilities::calm);
		ctx.waitTicks(40);
	}

	private void transform() {
		int needed = test(p -> HeroPowers.rank(p, HulkAbilities.SELF_CONTROL) > 0) ? 25 : 60;
		rage(needed);
		tap(InputConstants.KEY_Z, 35);
	}

	private void rage(float amount) {
		server(p -> {
			var pool = p.getAttachedOrCreate(McuAttachments.RESOURCES);
			p.setAttached(McuAttachments.RESOURCES, pool.add(HulkAbilities.RAGE, amount - pool.get(HulkAbilities.RAGE)));
		});
	}

	private float rage() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(HulkAbilities.RAGE));
	}

	// ------------------------------------------------------------------------------------------------ helpers

	/** Every skill of a path, but those of its other branch. */
	private void become(String path, String branch) {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.grantPath(p, path);
			HeroPowers.addXp(p, path, 1_000_000);
			HeroProgress progress = HeroPowers.progress(p).buy(SkillTree.get(branch));
			p.setAttached(McuAttachments.HERO_PROGRESS, progress);
			maxOut(p, path);
		});
		ctx.waitTicks(20);
	}

	private int rank(String skill) {
		return sp.getServer().computeOnServer(s -> HeroPowers.rank(s.getPlayerList().getPlayers().getFirst(), skill));
	}

	/** One alone, that far: hostile, and in no hurry. */
	private void zombie(double z) {
		clear();
		command("summon minecraft:husk 60.5 " + y + " " + z + " {NoAI:1b,PersistenceRequired:1b,Health:500f,attributes:[{id:\"minecraft:max_health\",base:500}]}");
		ctx.waitTicks(3);
	}

	private void clear() {
		command("kill @e[type=minecraft:husk]");
		ctx.waitTicks(25);
	}

	private List<? extends LivingEntity> husks(ServerPlayer p) {
		return p.level().getEntities(EntityTypes.HUSK, LivingEntity::isAlive);
	}

	private float zombies() {
		return sp.getServer().computeOnServer(s -> (float) husks(s.getPlayerList().getPlayers().getFirst()).stream().mapToDouble(LivingEntity::getHealth).sum());
	}

	private void open(String path) {
		ctx.setScreen(() -> {
			SkillScreen screen = new SkillScreen();
			screen.select(path);
			return screen;
		});
		ctx.waitTicks(4);
	}

	private void language(String code) {
		var loading = ctx.computeOnClient(mc -> {
			mc.getLanguageManager().setSelected(code);
			return mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> loading.isDone() && mc.gui.overlay() == null, 1200);
	}
}
