package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.fx.ComboFx;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CastResult;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.combo.ComboEffect.Shown;
import com.mcumod.phases.combo.DoubleHit;
import com.mcumod.phases.combo.Fan;
import com.mcumod.phases.combo.ShoulderRide;
import com.mcumod.phases.loki.LokiPath;
import com.mcumod.phases.loki.WalkingDouble;
import com.mcumod.phases.octopus.ClawGrab;
import com.mcumod.phases.octopus.Octopus;
import com.mcumod.phases.octopus.OctopusArms;
import com.mcumod.phases.octopus.OctopusItems;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.ShieldGuard;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.ability.PymSize;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.phases.phase3.ability.SpiderTactics;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.skull.SkullPath;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.Hud;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * What two players do together, one of them being {@link Doll}: it does what it is told, with the same abilities, but sends no movement of its
 * own. Two real players do it all again in {@code duo:combos}. With MCU_GIF=1 every combo is a film. {@code MCU_PART=heirs}: only the last three.
 */
final class ComboScenes extends HydraFights {

	private ComboScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		twice(ctx, ComboScenes::new, ComboScenes::all, null);
	}

	private void all() {
		sp.getServer().runOnServer(Doll::join);
		command("gamerule fall_damage true");
		command("gamerule mob_drops false"); // the other one would pick them up, and hold them in every picture
		if ("heirs".equals(Played.part())) {
			heirs();
			return;
		}
		if ("powers".equals(Played.part())) {
			powers();
			return;
		}
		opposed();
		assault();
		overcharge();
		fan();
		gong();
		springboard();
		thunder();
		vice();
		doubleHit();
		heirs();
		beams();
	}

	/** Of those who came after the first ones: Spider-Man, Black Panther, Ant-Man. */
	private void heirs() {
		late();
		chargedWeb();
		givenBack();
		passenger();
		hammers();
	}

	/** Doctor Octopus, Loki and the Red Skull among them. */
	private void powers() {
		counted("octopus", p -> way(p, Octopus.PATH, Octopus.STEEL), Octopus.STRIKE, "four claws in a row");
		counted("loki", p -> way(p, LokiPath.PATH, LokiPath.CONQUEROR), LokiPath.BLADES, "blades that fall four times");
		counted("skull", p -> { }, SkullPath.VOLLEY, "a volley");
		counted("skull", p -> { }, SkullPath.MARKS, "circles that burst");
		clawed();
		byThemselves();
		passers();
		noRoom();
		nobody();
		flawed();
		fists();
		strangers();
	}

	// ------------------------------------------------------------------------------------------------ tools

	private void doll(java.util.function.Consumer<ServerPlayer> what) {
		sp.getServer().runOnServer(s -> Doll.with(s, what));
	}

	private boolean dolls(Predicate<ServerPlayer> what) {
		return sp.getServer().computeOnServer(s -> what.test(s.getPlayerList().getPlayerByName(Doll.NAME)));
	}

	/** Me at the middle, looking north; the other one there, looking at that. */
	private void round(String mine, String theirs, Vec3 other, Vec3 at) {
		command("kill @e[type=!minecraft:player]");
		sp.getServer().runOnServer(s -> s.getPlayerList().getPlayers().forEach(p -> Gear.set(p, GearSlot.BACK, ItemStack.EMPTY)));
		server(p -> DuoServer.kit(p, mine));
		doll(p -> DuoServer.kit(p, theirs));
		command("tp @a[name=!" + Doll.NAME + "] 0.5 " + y + " 0.5 180 0");
		command("tp " + Doll.NAME + " " + other.x + " " + other.y + " " + other.z);
		ctx.waitTicks(4);
		doll(p -> p.lookAt(EntityAnchorArgument.Anchor.EYES, at));
		rested();
		ctx.waitTicks(12);
	}

	/** Neither of them has to wait, nor to gather strength. */
	private void rested() {
		sp.getServer().runOnServer(s -> s.getPlayerList().getPlayers().forEach(p -> {
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
			fill(p);
			p.setHealth(p.getMaxHealth());
		}));
	}

	private Vec3 at(double x, double up, double z) {
		return new Vec3(x, y + up, z);
	}

	/** Stands there and takes it. */
	private void husk(String name, double x, double z) {
		husk(name, x, z, 100);
	}

	private void husk(String name, double x, double z, int health) {
		command("summon minecraft:husk " + x + " " + y + " " + z + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:[\"" + name + "\"],attributes:[{id:\"minecraft:max_health\",base:" + health + "}],Health:" + health + "f}");
		ctx.waitTicks(2);
	}

	private LivingEntity find(net.minecraft.server.MinecraftServer s, String name) {
		return s.overworld().getEntities(EntityTypes.HUSK, e -> e.isAlive() && e.entityTags().contains(name)).stream().findFirst().orElse(null);
	}

	private float hp(String name) {
		return sp.getServer().computeOnServer(s -> find(s, name) == null ? 0f : find(s, name).getHealth());
	}

	/** Strength of the slowness they are under, -1 without. */
	private int slowed(String name) {
		return sp.getServer().computeOnServer(s -> {
			MobEffectInstance slow = find(s, name) == null ? null : find(s, name).getEffect(MobEffects.SLOWNESS);
			return slow == null ? -1 : slow.getAmplifier();
		});
	}

	/** Through the pipeline, as from a key. */
	private void cast(ServerPlayer p, AbilityId ability) {
		CastResult result = McuCore.PIPELINE.cast(ability, new AbilityContext(new ServerPlayerCaster(p), ActionSlot.PRIMARY, AbilitySource.INNATE, 1));
		if (!result.succeeded()) McuMod.LOGGER.info("[check] note: {} of {} came to nothing, {}", ability, p.getGameProfile().name(), result);
	}

	private String told() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = Hud.class.getDeclaredField("overlayMessageString");
				field.setAccessible(true);
				return field.get(mc.gui.hud) instanceof Component said ? said.getString() : "";
			} catch (ReflectiveOperationException e) {
				return e.toString();
			}
		});
	}

	private void says(String name) {
		soon(10, () -> told().startsWith(name + ":")); // it comes after the blow
		String told = told();
		check("its name is said (" + told + ")", told.startsWith(name + ":"));
	}

	private long glowing(Shown shown) {
		return ctx.computeOnClient(mc -> ComboFx.glowing(shown, null));
	}

	private float mine() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getHealth());
	}

	private float theirs() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayerByName(Doll.NAME).getHealth());
	}

	private float energy() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY));
	}

	/** Seen from there while it goes off: a picture a few ticks later, and a film of the whole. */
	private void seen(String name, Vec3 from, Vec3 towards, Runnable goesOff, int ticks) {
		FixedCamera.place(ctx, from, towards, 60);
		Film film = Film.start(ctx, name).roll(6);
		goesOff.run();
		film.roll(4);
		shot(name);
		film.roll(ticks).stop();
		FixedCamera.leave(ctx);
	}

	private void raise() {
		doll(p -> p.startUsingItem(InteractionHand.MAIN_HAND));
		check("the shield is up", soon(40, () -> dolls(ShieldGuard::isUp)));
		check("and shows that it is ready", soon(30, () -> glowing(Shown.SHIELD) == 1));
	}

	/** My palm, twice, then the lightning of the other one. */
	private void threeBlows() {
		tap(Keys.PRIMARY, 14);
		tap(Keys.PRIMARY, 6);
		doll(p -> cast(p, ThorAbilities.STRIKE));
	}

	// ------------------------------------------------------------------------------------------------ the combos

	private void sides(String mine, String theirs) {
		command("execute as @a[name=!" + Doll.NAME + "] run mcu side " + mine);
		command("execute as " + Doll.NAME + " run mcu side " + theirs);
	}

	/** Of opposed sides, they make nothing together. */
	private void opposed() {
		round("iron_man", "thor", at(5.5, 0, 0.5), at(0.5, 1, -7.5));
		husk("a", 0.5, -7.5);
		sides("hydra", "shield");
		float before = hp("a");
		threeBlows();
		check("three blows of two enemies hurt (" + before + " -> " + hp("a") + ")", soon(30, () -> hp("a") < before - 15));
		ctx.waitTicks(6); // on purpose: what must not come of it has had the time to
		check("and do nothing more", slowed("a") < 0 && glowing(Shown.TARGET) == 0);
		sides("free", "free");
	}

	/** The same with what is newest: whoever strikes with them is nobody's partner on the other side. */
	private void strangers() {
		apart("octopus", p -> way(p, Octopus.PATH, Octopus.STEEL), Octopus.STRIKE, "a claw");
		apart("loki", p -> way(p, LokiPath.PATH, LokiPath.CONQUEROR), LokiPath.BLADES, "a blade");
		apart("skull", p -> { }, SkullPath.VOLLEY, "a volley");
		round("iron_man", "skull", at(0.5, 0, -6.5), at(0.5, 1.6, 0.5));
		doll(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.VIBRANIUM_SHIELD)));
		husk("a", 3.5, -1.5);
		sides("hydra", "shield");
		doll(p -> p.startUsingItem(InteractionHand.MAIN_HAND));
		check("the shield of an enemy is up", soon(40, () -> dolls(ShieldGuard::isUp)));
		float a = hp("a");
		tap(Keys.PRIMARY, 0);
		check("shows nothing, and spreads nothing", !soon(20, () -> glowing(Shown.SHIELD) > 0 || hp("a") < a));
		sides("free", "free");
	}

	private void apart(String theirs, java.util.function.Consumer<ServerPlayer> learnt, AbilityId ability, String what) {
		round("iron_man", theirs, at(3.5, 0, -6.5), at(0.5, 0.2, -6.5));
		doll(learnt);
		husk("a", 0.5, -6.5, 400);
		sides("hydra", "shield");
		rested();
		ctx.waitTicks(4);
		doll(p -> cast(p, ability));
		check(what + " of an enemy hurt", soon(60, () -> hp("a") < 400));
		ctx.waitTicks(19); // on purpose: all of it has struck by now
		float left = hp("a");
		face(sp.getServer().computeOnServer(s -> find(s, "a").getBoundingBox().getCenter()));
		boolean hurt = false;
		int blows = 0;
		for (; blows < 3 && !hurt; blows++) { // whoever was struck a moment ago may not feel it
			rested();
			tap(Keys.PRIMARY, 0);
			hurt = soon(8, () -> hp("a") < left);
		}
		check("and one's own after it (" + blows + ")", hurt);
		check("which begins nothing together", !soon(16, () -> glowing("a") > 0));
	}

	/** The two signals: what a key casts, and whom it touches. */
	private void assault() {
		round("iron_man", "thor", at(5.5, 0, 0.5), at(0.5, 1, -7.5));
		husk("a", 0.5, -7.5);
		float before = hp("a");
		for (int i = 0; i < 3; i++) tap(Keys.PRIMARY, 14);
		check("one player alone makes no combo (" + before + " -> " + hp("a") + ")", hp("a") < before - 15 && slowed("a") < 0);
		check("but shows the other one where to strike", glowing(Shown.TARGET) == 1);
		check("not for ever", soon(80, () -> glowing(Shown.TARGET) == 0));

		rested();
		seen("assault", at(7.5, 3, -11.5), at(1.5, 1, -5), () -> {
			tap(Keys.PRIMARY, 14);
			tap(Keys.PRIMARY, 6);
			doll(p -> cast(p, ThorAbilities.STRIKE));
		}, 3);
		check("the third blow staggers", slowed("a") == 3);
		says("Coordinated assault");

		rested();
		sp.getServer().runOnServer(s -> find(s, "a").removeAllEffects());
		threeBlows();
		ctx.waitTicks(3); // on purpose: the blow has staggered them by now, or never will
		check("not twice in a row", slowed("a") < 0);
	}

	private void overcharge() {
		round("iron_man", "thor", at(7.5, 0, 0.5), at(2.4, 0, 0.5));
		husk("a", 0.5, -7.5);
		husk("b", 1.7, -9.5);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, 200)));
		float health = mine();
		doll(p -> cast(p, ThorAbilities.STRIKE));
		ctx.waitTicks(4); // on purpose: it would have hurt him by now
		check("lightning next to him does not hurt Iron Man (" + health + " -> " + mine() + ")", mine() >= health);
		check("it gives him energy (" + energy() + ")", energy() > 450);
		check("it shows on him", glowing(Shown.TARGET) == 1);
		float a = hp("a"), b = hp("b");
		seen("overcharge", at(6.5, 3.5, 3.5), at(0.5, 1, -5), () -> tap(Keys.PRIMARY, 0), 24);
		check("his repulsor is stronger (" + a + " -> " + hp("a") + ")", hp("a") < a - 14);
		check("and wider (" + b + " -> " + hp("b") + ")", hp("b") < b - 8);
		says("Overcharge");
		check("he is no longer charged", glowing(Shown.TARGET) == 0);
	}

	private void fan() {
		round("iron_man", "soldier", at(0.5, 0, -6.5), at(0.5, 1.6, 0.5));
		husk("a", 3.5, -1.5);
		husk("b", -2.5, -0.5);
		husk("behind", 0.5, -10.5);
		raise();
		float a = hp("a"), b = hp("b"), health = theirs(), behind = hp("behind");
		seen("fan", at(5.5, 4.5, 3.5), at(0, 1, -3), () -> tap(Keys.PRIMARY, 0), 24);
		check("the beam leaves the shield for both of them (" + a + " -> " + hp("a") + ", " + b + " -> " + hp("b") + ")", hp("a") < a - 6 && hp("b") < b - 6);
		check("not for who is behind it, nor for who holds it (" + theirs() + ")", hp("behind") == behind && theirs() >= health);
		says("Fan");
	}

	private void gong() {
		round("soldier", "thor", at(0.5, 0, -8.5), at(0.5, 1.4, 0.5));
		husk("a", 3.5, 0.5);
		husk("b", -2.5, 2.5);
		ctx.getInput().holdKey(Keys.USE);
		check("my shield is up", soon(40, () -> test(ShieldGuard::isUp)));
		check("and shows that it is ready", soon(30, () -> glowing(Shown.SHIELD) == 1));
		float a = hp("a"), b = hp("b"), health = mine();
		seen("gong", at(7.5, 4, -5.5), at(0.5, 1, -0.5), () -> {
			doll(p -> cast(p, ThorAbilities.THROW));
			ctx.waitTicks(4);
		}, 26);
		ctx.getInput().releaseKey(Keys.USE);
		check("the shield rings all around (" + a + " -> " + hp("a") + ", " + b + " -> " + hp("b") + ")", hp("a") < a - 4 && hp("b") < b - 4);
		check("whoever holds it feels nothing (" + mine() + ")", mine() >= health);
		says("Gong");
		boolean home = false;
		for (int i = 0; i < 80 && !home; i++) {
			home = dolls(p -> p.getMainHandItem().is(Phase1Items.MJOLNIR));
			if (!home) ctx.waitTick();
		}
		check("the hammer goes home", home);
	}

	private void springboard() {
		round("none", "soldier", at(0.5, 0, -5.5), at(0.5, 1.6, 0.5));
		raise();
		// Next to it, looking elsewhere.
		command("tp @a[name=!" + Doll.NAME + "] 1.5 " + y + " -4 0 0");
		ctx.waitTicks(4);
		tap(Keys.JUMP, 1);
		double low = highest(12);
		check("a jump next to it is only a jump (" + low + ")", low < 1.6);
		command("tp @a[name=!" + Doll.NAME + "] 0.5 " + y + " 0.5 180 0");
		ctx.waitTicks(6);
		float health = mine();
		FixedCamera.place(ctx, at(9.5, 3, -3.5), at(0.5, 4, -5), 80);
		Film film = Film.start(ctx, "springboard").roll(4);
		ctx.getInput().holdKey(Keys.FORWARD);
		film.until(60, () -> test(p -> p.getZ() < -3.4));
		ctx.getInput().holdKey(Keys.JUMP);
		film.roll(2);
		ctx.getInput().releaseKey(Keys.JUMP);
		ctx.getInput().releaseKey(Keys.FORWARD);
		film.roll(5);
		shot("springboard");
		says("Springboard");
		double top = 0;
		for (int i = 0; i < 120 && !(i > 10 && test(ServerPlayer::onGround)); i++) {
			top = Math.max(top, ctx.computeOnClient(mc -> mc.player.getY()) - y);
			film.roll(1);
		}
		film.roll(4).stop();
		FixedCamera.leave(ctx);
		check("thrown up high (" + top + ")", top > 8);
		check("without a fall to pay for (" + health + " -> " + mine() + ")", mine() >= health);
	}

	private double highest(int ticks) {
		double top = 0;
		for (int i = 0; i < ticks; i++) {
			top = Math.max(top, ctx.computeOnClient(mc -> mc.player.getY()) - y);
			ctx.waitTick();
		}
		return top;
	}

	private void hulk() {
		server(p -> cast(p, HulkAbilities.TRANSFORM));
		ctx.waitTicks(60);
		rested();
		check("he is the Hulk", test(HulkAbilities::isHulk));
	}

	private void thunder() {
		round("hulk", "thor", at(8.5, 0, 1.5), at(-3.5, 0, -2.5));
		hulk();
		husk("a", 0.5, -6.5);
		husk("b", 4.5, -11);
		husk("c", 7.5, -16);
		float c = hp("c"), b = hp("b");
		seen("thunder", at(-6.5, 5, -3.5), at(3, 1, -8), () -> {
			doll(p -> cast(p, ThorAbilities.STRIKE));
			check("it shows where the lightning came down", soon(30, () -> glowing(Shown.GROUND) == 1));
			ctx.waitTicks(4);
			server(p -> cast(p, HulkAbilities.CLAP));
		}, 20);
		check("the lightning goes from one to the next, out of reach of the clap (" + b + " -> " + hp("b") + ", " + c + " -> " + hp("c") + ")", hp("b") < b - 6 && hp("c") < c - 5);
		says("Thunder");
	}

	private void vice() {
		round("hulk", "mystic", at(4.5, 0, -1.5), at(0.5, 1, -4.5));
		hulk();
		husk("a", 0.5, -4.5, 200);
		husk("b", -2.5, -0.5);
		husk("c", 1.5, -3);
		doll(p -> cast(p, MysticAbilities.WHIP));
		check("both of those who are bound show it (" + glowing(Shown.TARGET) + ")", soon(20, () -> glowing(Shown.TARGET) == 2));
		float a = hp("a"), b = hp("b"), full = sp.getServer().computeOnServer(s -> HulkAbilities.smash(s.getPlayerList().getPlayers().getFirst()));
		seen("vice", at(5.5, 3.5, 2.5), at(0, 1, -3.5), () -> server(p -> cast(p, HulkAbilities.SMASH)), 20);
		float lost = a - hp("a");
		check("they take one and a half of the whole blow (" + lost + " of " + full + ")", lost > full * 1.3f && lost < full * 1.6f);
		check("the one next to them no more than usual (" + b + " -> " + hp("b") + ")", b - hp("b") <= full);
		check("and stay where they are (" + slowed("c") + ")", slowed("c") == 9);
		check("except somebody that big", slowed("a") < 0);
		says("Vice");
	}

	private void doubleHit() {
		round("soldier", "agent", at(3.5, 0, -4.5), at(0.5, 1, -8.5));
		command("tp @a[name=!" + Doll.NAME + "] 0.5 " + y + " 4.5 145 0"); // thirty-five degrees off
		husk("a", 0.5, -8.5);
		doll(p -> cast(p, AgentAbilities.BITE));
		check("whoever is stunned shows it", soon(20, () -> glowing(Shown.TARGET) == 1));
		float a = hp("a");
		seen("double_hit", at(7.5, 4, 1.5), at(0.5, 1, -4), () -> server(p -> cast(p, SoldierAbilities.SHIELD_THROW)), 26);
		check("the shield finds them (" + a + " -> " + hp("a") + ")", hp("a") < a - 10);
		says("Double hit");
		check("and comes back", within(80, p -> p.getMainHandItem().is(Phase1Items.VIBRANIUM_SHIELD)));
	}

	/** A blow that lands after its key was pressed counts like the others. */
	private void late() {
		round("panther", "thor", at(6.5, 0, -2.5), at(0.5, 1, -3.5));
		husk("a", 0.5, -3.5);
		doll(p -> cast(p, ThorAbilities.STRIKE));
		ctx.waitTicks(8);
		tap(Keys.PRIMARY, 0); // his claws reach that far
		check("his claws reach them", soon(10, () -> hp("a") < 80));
		server(p -> find(p.level().getServer(), "a").damageCooldownTime = 0);
		float before = hp("a");
		tap(Keys.UTILITY, 0);
		check("the pounce lands (" + before + ")", soon(20, () -> hp("a") < before - 5));
		check("and is the third blow", soon(5, () -> slowed("a") == 3));
		says("Coordinated assault");
	}

	/** Me at the middle, webs on three of them, then the lightning of the other one on the first. */
	private void chargedWeb() {
		round("spider_man", "thor", at(7.5, 0, -1.5), at(0.5, 1, -8.5));
		husk("a", 0.5, -8.5);
		husk("b", 5.5, -12.5);
		husk("c", -4.5, -11.5);
		husk("free", -4.5, -8);
		husk("far", 0.5, -24.5);
		command("execute as @e[tag=b] run data merge entity @s {NoAI:0b}");
		command("execute as @e[tag=b] run attribute @s minecraft:movement_speed base set 0");
		server(p -> SpiderAbilities.bind(p, find(p.level().getServer(), "far"), 200));
		web("b");
		check("one in a web alone shows nothing", glowing("b") == 0);
		web("c");
		web("a");
		check("whoever is caught after another shows it", soon(20, () -> glowing("a") + glowing("c") == 2));
		server(p -> ((Mob) find(p.level().getServer(), "b")).setTarget(p));
		float b = hp("b"), c = hp("c"), free = hp("free"), far = hp("far");
		seen("charged_web", at(1.7, 4.6, -3), at(0.5, 0.6, -11), () -> doll(p -> cast(p, ThorAbilities.STRIKE)), 34);
		// His own lightning leaps too, whoever it finds: what the threads bring comes on top.
		float leapt = free - hp("free");
		check("the lightning runs to the others (" + b + " -> " + hp("b") + ", " + c + " -> " + hp("c") + ")", hp("b") < b - leapt - 3 && hp("c") < c - leapt - 3);
		check("not to who is in no web, nor too far (" + free + " -> " + hp("free") + ", " + far + " -> " + hp("far") + ")", leapt < 10 && hp("far") == far);
		says("Charged web");
		check("b goes back to its prey", soon(40, () -> test(p -> ((Mob) find(p.level().getServer(), "b")).getTarget() == p)));
	}

	private void web(String name) {
		face(sp.getServer().computeOnServer(s -> find(s, name).getBoundingBox().getCenter()));
		tap(Keys.PRIMARY, 0);
		check(name + " is in a web", soon(20, () -> sp.getServer().computeOnServer(s -> SpiderTactics.webbed(find(s, name)))));
		ctx.waitTicks(12);
	}

	private long glowing(String name) {
		int id = sp.getServer().computeOnServer(s -> find(s, name).getId());
		return ctx.computeOnClient(mc -> ComboFx.glowing(Shown.TARGET, mc.level.getEntity(id)));
	}

	private float kinetic() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(PantherAbilities.KINETIC));
	}

	private void givenBack() {
		round("panther", "soldier", at(0.5, 0, 6.5), at(0.5, 1, 0.5));
		husk("a", 2.5, -2.5);
		husk("b", -5.5, -4.5); // out of reach of his own burst
		husk("far", 0.5, -11.5);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(PantherAbilities.KINETIC, 0)));
		ctx.waitTicks(4);
		float health = mine();
		Vec3 near = at(2.6, 2, 2.6), away = at(6.5, 4.4, 5.5);
		FixedCamera.place(ctx, near, at(0.2, 1, 0.7), 65);
		Film film = Film.start(ctx, "given_back").roll(4);
		doll(p -> cast(p, SoldierAbilities.SHIELD_THROW));
		film.until(30, () -> ctx.computeOnClient(mc -> ComboFx.fedSuits() > 0));
		check("the suit keeps the shield of a friend (" + kinetic() + ")", ctx.computeOnClient(mc -> ComboFx.fedSuits() == 1) && kinetic() > 15);
		film.roll(4);
		shot("suit_fed");
		check("which does not hurt him (" + health + " -> " + mine() + ")", mine() >= health);
		check("it shows on him", glowing(Shown.TARGET) == 1);
		film.roll(12);
		for (int i = 0; i < 4; i++) {
			doll(p -> {
				p.teleportTo(0.5, y, 2.5);
				p.attack(p.level().getServer().getPlayerList().getPlayers().getFirst());
			});
			film.roll(6);
		}
		check("nor do his fists, and all of it is no more than a third (" + kinetic() + ", " + mine() + ")", mine() >= health && kinetic() <= PantherAbilities.KINETIC.max() / 3 + 0.1f && kinetic() > 30);
		for (int i = 1; i <= 8; i++) {
			FixedCamera.follow(ctx, near.lerp(away, i / 8.0), at(0.2, 1, 0.7).lerp(at(0, 0.6, -1), i / 8.0), 65);
			film.roll(1);
		}
		float a = hp("a"), b = hp("b"), far = hp("far"), friend = theirs(); // the shield has been to some of them on its way back
		tap(Keys.SECONDARY, 0);
		film.roll(4);
		shot("given_back");
		film.roll(20).stop();
		FixedCamera.leave(ctx);
		says("Energy given back");
		check("the burst goes further than his own (" + a + " -> " + hp("a") + ", " + b + " -> " + hp("b") + ")", hp("a") < a - 9 && hp("b") < b - 3);
		check("not that far, and spares his friend (" + far + " -> " + hp("far") + ", " + friend + " -> " + theirs() + ")", hp("far") == far && theirs() >= friend);
		doll(p -> p.attack(p.level().getServer().getPlayerList().getPlayers().getFirst()));
		check("not twice in a row: that one hurts (" + mine() + ")", soon(20, () -> mine() < health));
	}

	private boolean aboard() {
		return test(ShoulderRide::isAboard) && ctx.computeOnClient(mc -> ShoulderRide.isAboard(mc.player));
	}

	/** Sits on the shoulder of the other one, whose feet are there. */
	private void climb(Vec3 feet) {
		command("tp " + Doll.NAME + " " + feet.x + " " + feet.y + " " + feet.z + " 180 0"); // it has been pushed aside, and does not hold on by itself
		command("tp @a[name=!" + Doll.NAME + "] " + feet.x + " " + feet.y + " " + (feet.z + 1.6) + " 180 0");
		face(feet.add(0, 0.7, 0));
		use();
		check("he sits on the shoulder", soon(20, this::aboard));
	}

	/** I am small, and the other one wears the armour. */
	private void passenger() {
		round("ant_man", "iron_man", at(0.5, 0, -2.5), at(0.5, 1.6, -12.5));
		Vec3 feet = at(0.5, 0, -2.5);
		face(feet.add(0, 1.2, 0));
		command("tp @a[name=!" + Doll.NAME + "] 0.5 " + y + " -0.9 180 0");
		use();
		check("not as large as he is", !aboard());
		tap(Keys.PRIMARY, 0);
		check("he is small", until(40, () -> test(p -> PymSize.isSmall(p) && p.getBbHeight() < 0.3)));
		face(feet.add(0, 0.7, 0));
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.STICK)));
		use();
		check("not with something in hand", !aboard());
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		doll(p -> p.setShiftKeyDown(true));
		use();
		check("not if the other one crouches", !aboard());
		doll(p -> p.setShiftKeyDown(false));
		climb(feet);
		ctx.waitTicks(10);
		Vec3 seat = ctx.computeOnClient(mc -> mc.player.position().subtract(mc.player.getVehicle().position()));
		check("up there, on the left (" + seat + ")", seat.y > 1.2 && seat.y < 1.7 && seat.x < -0.3 && seat.x > -0.7);
		shot("passenger_inside");
		FixedCamera.place(ctx, at(-1.5, 2.1, -4.6), at(0.4, 1.35, -2.5), 45);
		shot("passenger_seated");
		FixedCamera.leave(ctx);
		husk("a", 1.5, -2.5);
		float health = mine();
		server(p -> {
			LivingEntity a = find(p.level().getServer(), "a");
			p.hurtServer(p.level(), p.damageSources().mobAttack(a), 6);
			p.hurtServer(p.level(), p.damageSources().inWall(), 2);
		});
		check("nothing strikes him there (" + health + " -> " + mine() + ")", mine() >= health && !test(p -> p.isPickable() || com.mcumod.core.combat.Combat.canHit(find(p.level().getServer(), "a"), p)));
		command("kill @e[tag=a]");

		doll(p -> p.setShiftKeyDown(true));
		off("the other one crouches on the ground");
		doll(p -> p.setShiftKeyDown(false));
		climb(feet);
		tap(Keys.SNEAK, 0);
		off("he crouches himself");
		climb(feet);
		doll(p -> p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR));
		off("the other one is but a spectator");
		doll(p -> p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL));
		climb(feet);
		command("summon minecraft:minecart 0.5 " + y + " -2.5");
		ctx.waitTicks(2);
		doll(p -> p.startRiding(p.level().getEntities(EntityTypes.MINECART, e -> true).getFirst()));
		off("the other one gets into something");
		doll(net.minecraft.world.entity.Entity::stopRiding);
		command("kill @e[type=minecraft:minecart]");
		command("tp " + Doll.NAME + " " + feet.x + " " + feet.y + " " + feet.z);
		ctx.waitTicks(4);
		climb(feet);
		tap(Keys.PRIMARY, 0);
		off("he grows");
		check("as large as before", until(40, () -> test(p -> p.getBbHeight() > 1.7)));
		tap(Keys.PRIMARY, 0);
		until(40, () -> test(p -> p.getBbHeight() < 0.3));
		climb(feet);
		var chest = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayerByName(Doll.NAME).getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).copy());
		doll(p -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY));
		off("the other one takes the suit off");
		doll(p -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, chest));
		ctx.waitTicks(4);

		// Up there and down again, as small as before: nothing.
		husk("a", 2.5, -14.5);
		husk("b", -1.5, -16.5);
		husk("far", 0.5, -28.5);
		climb(feet);
		fly(null, 40, 0);
		tap(Keys.SNEAK, 0);
		off("he crouches in the air");
		check("down", until(200, () -> test(ServerPlayer::onGround)));
		ctx.waitTicks(4); // on purpose: it would have gone off by now
		check("that small, he lands like a feather (" + mine() + ")", mine() >= health && hp("a") == 100 && !told().startsWith("Passenger"));

		doll(p -> p.getAbilities().flying = false);
		command("tp " + Doll.NAME + " " + feet.x + " " + feet.y + " " + feet.z + " 180 0");
		ctx.waitTicks(10);
		climb(feet);
		float a = hp("a"), b = hp("b"), far = hp("far");
		FixedCamera.place(ctx, theirPlace().add(BESIDE), theirPlace().add(0, 1.3, 0), 60);
		Film film = Film.start(ctx, "passenger").roll(12);
		fly(film, 50, 0);
		Vec3 high = theirPlace().add(BEHIND), low = at(-8.5, 4.5, -10.5);
		shot("passenger_flight");
		ctx.getInput().holdKey(Keys.SNEAK);
		boolean down = false;
		for (int i = 0; i < 100 && !down; i++) {
			if (i == 1) ctx.getInput().releaseKey(Keys.SNEAK);
			if (i == 4) ctx.getInput().holdKey(Keys.PRIMARY);
			if (i == 5) ctx.getInput().releaseKey(Keys.PRIMARY);
			if (i == 12) shot("passenger_falls");
			// The camera goes down with him.
			Vec3 me = ctx.computeOnClient(mc -> mc.player.position());
			FixedCamera.follow(ctx, high.lerp(low, Math.min(1, i / 18.0)), me.add(0, 1, 0), 60);
			film.roll(1);
			down = i > 8 && test(ServerPlayer::onGround);
		}
		film.roll(4);
		shot("passenger");
		film.roll(24).stop();
		FixedCamera.leave(ctx);
		says("Passenger");
		check("the ground feels it (" + a + " -> " + hp("a") + ", " + b + " -> " + hp("b") + ")", hp("a") < a - 8 && hp("b") < b - 6);
		check("not that far, and he feels nothing (" + far + " -> " + hp("far") + ", " + mine() + ")", hp("far") == far && mine() >= health);
	}

	/** What the hammer does where the lightning and the shield did it before: they have all rested by now. */
	private void hammers() {
		round("spider_man", "thor", at(2.5, 0, 1.5), at(0.5, 1, -8));
		server(p -> {
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.grantPath(p, SpiderAbilities.PATH);
			HeroPowers.addXp(p, SpiderAbilities.PATH, 1_000_000);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).buy(SkillTree.get(SpiderTactics.WEAVER)));
			HeroScenes.maxOut(p, SpiderAbilities.PATH);
		});
		rested();
		for (int wall : new int[]{-4, 3}) command("fill " + wall + " " + y + " -14 " + wall + " " + (y + 4) + " -4 minecraft:stone_bricks");
		command("tp @a[name=!" + Doll.NAME + "] 0.5 " + y + " 0.5 180 9");
		ctx.waitTicks(4);
		server(p -> cast(p, SpiderTactics.TRAP));
		check("a web hangs between two walls", soon(20, () -> test(p -> p.level().getEntities(Phase3Entities.WEB_TRAP, e -> !e.isRemoved()).size() == 1)));
		double z = sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase3Entities.WEB_TRAP, e -> true).getFirst().getZ());
		charged("a", "b", z, at(0.5, 1, z), () -> husk("a", 0.5, z));
		command("fill -4 " + y + " -14 3 " + (y + 4) + " -4 minecraft:air");

		round("panther", "thor", at(0.5, 0, 6.5), at(0.5, 1, 0.5));
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(PantherAbilities.KINETIC, 0)));
		ctx.waitTicks(4);
		float health = mine();
		doll(p -> cast(p, ThorAbilities.THROW));
		check("the suit keeps the hammer of a friend", soon(30, () -> ctx.computeOnClient(mc -> ComboFx.fedSuits() == 1)));
		check("which does not hurt him either (" + kinetic() + ", " + health + " -> " + mine() + ")", kinetic() > 15 && mine() >= health);

		ctx.waitTicks(330); // the threads rest between two times
		round("spider_man", "thor", at(2.5, 0, 1.5), at(2, 0, -7.5));
		charged("a", "b", -7.5, at(2, 0, -7.5), () -> {
			husk("a", 0.5, -7.5);
			server(p -> SpiderAbilities.bind(p, find(p.level().getServer(), "a"), 100));
		});
	}

	/** One in a web already, the other caught that way, then the hammer, spun, comes down there. */
	private void charged(String struck, String other, double z, Vec3 there, Runnable caught) {
		husk(other, 0.5, z - 6);
		doll(p -> {
			p.lookAt(EntityAnchorArgument.Anchor.EYES, there);
			p.startUsingItem(InteractionHand.MAIN_HAND);
		});
		ctx.waitTicks(44);
		server(p -> SpiderAbilities.bind(p, find(p.level().getServer(), other), 200));
		ctx.waitTicks(2);
		caught.run();
		check("it holds who runs into it", soon(20, () -> sp.getServer().computeOnServer(s -> SpiderTactics.webbed(find(s, struck)))));
		check("and shows it", soon(20, () -> glowing(struck) == 1));
		float before = hp(other);
		doll(p -> cast(p, ThorAbilities.THROW));
		check("the hammer lights the threads as well", soon(30, () -> ctx.computeOnClient(mc -> ComboFx.threads() > 0)));
		check("up to the other one (" + before + " -> " + hp(other) + ")", soon(10, () -> hp(other) < before - 3));
		says("Charged web");
	}

	// ------------------------------------------------------------------------------------------------ among the new powers

	/** At their last level, gone that way. */
	private static void way(ServerPlayer p, String path, String way) {
		p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
		HeroPowers.grantPath(p, path);
		HeroPowers.addXp(p, path, 1_000_000);
		p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).buy(SkillTree.get(way)));
		HeroScenes.maxOut(p, path);
	}

	/** Two gestures on the same one, and it shows that a third is awaited: so theirs, whatever it is made of, is one of them, and no more than one. */
	private void counted(String theirs, java.util.function.Consumer<ServerPlayer> learnt, AbilityId ability, String what) {
		round("iron_man", theirs, at(3.5, 0, -6.5), at(0.5, 0.2, -6.5));
		doll(learnt);
		husk("a", 0.5, -6.5, 400);
		rested();
		ctx.waitTicks(4);
		doll(p -> cast(p, ability));
		check(what + " hurt", soon(60, () -> hp("a") < 400));
		ctx.waitTicks(19); // on purpose: all of it has struck by now
		alone(what, "a");
	}

	private void alone(String what, String name) {
		check(what + " is one gesture (" + hp(name) + ")", glowing(name) == 0);
		face(sp.getServer().computeOnServer(s -> find(s, name).getBoundingBox().getCenter()));
		tap(Keys.PRIMARY, 0);
		check("and counts with that of a friend", soon(16, () -> glowing(name) == 1));
	}

	/** The one who is held is swung at another, then thrown at them. */
	private void clawed() {
		round("iron_man", "octopus", at(3.5, 0, -8.5), at(3.5, 0.6, -12.5));
		doll(p -> way(p, Octopus.PATH, Octopus.STEEL));
		husk("a", 3.5, -12.5, 100);
		husk("b", 0.5, -7.5, 400);
		husk("c", -2.5, -10.5, 400);
		command("execute as @e[tag=a] run data merge entity @s {NoAI:0b}");
		command("execute as @e[tag=a] run attribute @s minecraft:movement_speed base set 0");
		rested();
		doll(p -> cast(p, Octopus.GRAB));
		check("a claw holds the first one", soon(60, () -> sp.getServer().computeOnServer(s -> ClawGrab.isHeld(find(s, "a")) && find(s, "a").getY() > y + 0.3)));
		doll(p -> p.lookAt(EntityAnchorArgument.Anchor.EYES, at(0.5, 1.4, -7.5)));
		ctx.waitTicks(16);
		doll(p -> cast(p, Octopus.STRIKE));
		check("swung, they hurt the other one", soon(20, () -> hp("b") < 400));
		alone("one who is swung", "b");
		doll(p -> p.lookAt(EntityAnchorArgument.Anchor.EYES, at(-2.5, 1.4, -10.5)));
		ctx.waitTicks(16);
		rested();
		doll(p -> cast(p, Octopus.GRAB));
		check("thrown, they hurt whoever stands there", soon(30, () -> hp("c") < 400));
		alone("one who is thrown", "c");
	}

	/** Arms that fight on their own are no more a friend's blow than ants are. */
	private void byThemselves() {
		round("iron_man", "octopus", at(3.5, 0, -6.5), at(3.5, 1, -12.5));
		doll(p -> way(p, Octopus.PATH, Octopus.ENGINEER));
		husk("a", 0.5, -6.5, 400);
		sp.getServer().runOnServer(s -> ((Mob) find(s, "a")).setTarget(s.getPlayerList().getPlayerByName(Doll.NAME)));
		rested();
		doll(p -> cast(p, Octopus.FREE));
		check("the arms fight on their own", soon(60, () -> hp("a") < 390));
		float before = hp("a");
		face(sp.getServer().computeOnServer(s -> find(s, "a").getBoundingBox().getCenter()));
		tap(Keys.PRIMARY, 10); // on purpose: it would show by now
		check("which is no blow of a friend (" + before + " -> " + hp("a") + ")", glowing("a") == 0 && hp("a") < before - 7);
	}

	/** An arrow that goes by, half a block away, to somebody behind me. */
	private void arrow(java.util.function.Function<net.minecraft.server.MinecraftServer, net.minecraft.world.entity.Entity> from) {
		sp.getServer().runOnServer(s -> {
			var shot = EntityTypes.ARROW.create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			shot.setPos(1.05, y + 1, 3.5);
			shot.setOwner(from.apply(s));
			shot.setNoGravity(true);
			shot.setDeltaMovement(0, 0, -1);
			s.overworld().addFreshEntity(shot);
		});
	}

	/** Claws stop what comes at their wearer, not what a friend sends at somebody else. */
	private void passers() {
		round("octopus", "agent", at(1.5, 0, 4.5), at(1.05, 1, -2.5));
		husk("a", 1.05, -2.5);
		husk("archer", 1.05, 8.5);
		check("I wear the arms", soon(20, () -> test(OctopusArms::isPowered)));
		arrow(s -> s.getPlayerList().getPlayerByName(Doll.NAME));
		check("a friend's arrow goes by, to whoever it is for", soon(20, () -> hp("a") < 100));
		float before = hp("a");
		ctx.waitTicks(20);
		arrow(s -> find(s, "archer"));
		ctx.waitTicks(20); // on purpose: it would be there by now
		check("an enemy's does not (" + before + " -> " + hp("a") + ")", hp("a") == before);
		server(p -> Gear.set(p, GearSlot.BACK, ItemStack.EMPTY));
		check("I have no arms any more", soon(40, () -> !test(OctopusArms::wears)));
		arrow(s -> find(s, "archer"));
		check("but for the claws it would have", soon(20, () -> hp("a") < before));
	}

	private void arms(boolean on) {
		doll(p -> Gear.set(p, GearSlot.BACK, on ? new ItemStack(OctopusItems.ARMS) : ItemStack.EMPTY));
		check("the other one " + (on ? "wears arms" : "has no arms any more"), soon(40, () -> dolls(OctopusArms::wears) == on));
	}

	/** Mechanical arms leave no room on a shoulder. */
	private void noRoom() {
		round("ant_man", "iron_man", at(0.5, 0, -2.5), at(0.5, 1.6, -12.5));
		Vec3 feet = at(0.5, 0, -2.5);
		tap(Keys.PRIMARY, 0);
		check("he is small again", until(40, () -> test(p -> PymSize.isSmall(p) && p.getBbHeight() < 0.3)));
		arms(true);
		command("tp @a[name=!" + Doll.NAME + "] 0.5 " + y + " -0.9 180 0");
		face(feet.add(0, 0.7, 0));
		use();
		ctx.waitTicks(6); // on purpose: he would be up there by now
		check("no room beside the arms", !aboard());
		arms(false);
		climb(feet);
		arms(true);
		off("the other one puts arms on");
		arms(false);
		climb(feet);
		server(p -> Gear.set(p, GearSlot.BACK, new ItemStack(OctopusItems.ARMS)));
		off("he puts some on himself");
	}

	/** There is nobody in a double of Loki. */
	private void nobody() {
		round("spider_man", "thor", at(4.5, 0, -1.5), at(4.5, 1.6, -12.5));
		doll(p -> {
			HeroPowers.grantPath(p, LokiPath.PATH);
			HeroScenes.maxOut(p, LokiPath.PATH);
		});
		ctx.waitTicks(10); // his magic comes
		rested();
		husk("a", 0.5, -5.5);
		husk("b", -2.5, -5.5);
		doll(p -> cast(p, LokiPath.DOUBLE));
		check("a double walks", soon(20, () -> dolls(p -> WalkingDouble.of(p).size() == 1)));
		server(p -> SpiderAbilities.bind(p, find(p.level().getServer(), "a"), 200));
		ctx.waitTicks(2);
		doll(p -> SpiderAbilities.bind(p.level().getServer().getPlayerList().getPlayers().getFirst(), WalkingDouble.of(p).getFirst(), 200));
		ctx.waitTicks(12); // on purpose: it would show by now
		check("in a web, it is still nobody", glowing(Shown.TARGET) == 0 && dolls(p -> WalkingDouble.of(p).size() == 1));
		server(p -> SpiderAbilities.bind(p, find(p.level().getServer(), "b"), 200));
		check("where somebody would show", soon(20, () -> glowing(Shown.TARGET) > 0));
	}

	/** The serum of the Red Skull: a shield can be held up as before, never thrown. */
	private void flawed() {
		round("iron_man", "skull", at(0.5, 0, -6.5), at(0.5, 1.6, 0.5));
		doll(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.VIBRANIUM_SHIELD)));
		husk("a", 3.5, -1.5);
		check("nobody awaits a throw of theirs", !offered());
		raise();
		float a = hp("a");
		tap(Keys.PRIMARY, 0);
		check("their shield spreads a beam (" + a + " -> " + hp("a") + ")", soon(10, () -> hp("a") < a - 6));
		says("Fan");
		doll(p -> {
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			DuoServer.kit(p, "soldier");
		});
		check("as one awaits that of a soldier", offered());
	}

	private boolean offered() {
		return dolls(p -> new DoubleHit().offers(p.level().getServer().getPlayerList().getPlayers().getFirst(), p, null));
	}

	/** The suit of the panther keeps the blow of an arm of flesh; not what a power does in the same instant. */
	private void fists() {
		round("panther", "octopus", at(0.5, 0, -2.5), at(0.5, 1, 0.5));
		doll(p -> way(p, Octopus.PATH, Octopus.ENGINEER));
		ctx.waitTicks(10); // the arms are there
		rested();
		float health = mine();
		doll(p -> p.attack(p.level().getServer().getPlayerList().getPlayers().getFirst()));
		ctx.waitTicks(4); // on purpose: it would have hurt by now
		check("the suit keeps a fist (" + kinetic() + ", " + mine() + ")", kinetic() > 0 && mine() >= health);
		doll(p -> {
			ServerPlayer me = p.level().getServer().getPlayerList().getPlayers().getFirst();
			p.attack(me);
			com.mcumod.core.combat.Combat.burn(me, p.level(), p.damageSources().playerAttack(p), 8); // as claws and rays do
		});
		check("not a power that strikes in that same instant (" + health + " -> " + mine() + ")", mine() < health);
	}

	/** He is off, on both sides, where he can stand. */
	private void off(String why) {
		check("off when " + why, soon(20, () -> !test(ShoulderRide::isAboard) && ctx.computeOnClient(mc -> !mc.player.isPassenger() && mc.level.players().stream().noneMatch(net.minecraft.world.entity.Entity::isVehicle))));
		check("and in nobody's wall", test(p -> p.isAlive() && p.level().noCollision(p, p.getBoundingBox().deflate(1.0e-3))));
		ctx.waitTicks(4);
	}

	/** From where one sees who sits on their left shoulder: as they stand, then as they lie in the air. */
	private static final Vec3 BESIDE = new Vec3(-1.7, 2.1, -1.9), BEHIND = new Vec3(-3.4, 2.4, -1.4);

	private Vec3 theirPlace() {
		return ctx.computeOnClient(mc -> mc.level.players().stream().filter(p -> p != mc.player).findFirst().orElseThrow().position());
	}

	/** The other one takes off with me and goes north, high up. @param film may be null */
	private void fly(Film film, int ticks, double aside) {
		doll(p -> {
			fill(p);
			cast(p, IronManAbilities.HOVER);
			p.setSprinting(true);
		});
		for (int i = 0; i < ticks; i++) {
			double part = (i + 1) / (double) ticks, up = 11 * Math.sin(Math.min(1, part * 1.6) * Math.PI / 2), ahead = 12.5 * part * part;
			doll(p -> {
				fill(p);
				p.setDeltaMovement(Vec3.ZERO);
				p.getAbilities().flying = true;
				p.setOnGround(false);
				p.setPos(0.5 + aside * part, y + up, -2.5 - ahead);
			});
			if (film == null) ctx.waitTicks(1);
			else {
				FixedCamera.follow(ctx, theirPlace().add(BESIDE.lerp(BEHIND, part)), theirPlace().add(0, 1.3, 0), 60);
				film.roll(1);
			}
		}
		check("still on the shoulder up there", aboard());
	}

	/** What the unibeam makes of the first two, once the pair has rested. */
	private void beams() {
		ctx.waitTicks(200);
		round("iron_man", "thor", at(7.5, 0, 0.5), at(2.4, 0, 0.5));
		husk("a", 0.5, -7.5);
		husk("b", 1.9, -9.5);
		doll(p -> cast(p, ThorAbilities.STRIKE));
		ctx.waitTicks(4);
		float b = hp("b");
		ctx.getInput().holdKey(Keys.ULTIMATE);
		seen("overcharge_unibeam", at(6.5, 3.5, 3.5), at(0.5, 1, -5), () -> ctx.waitTicks(16), 24);
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		check("his unibeam is wider (" + b + " -> " + hp("b") + ")", hp("b") < b - 8);
		says("Overcharge");

		round("iron_man", "soldier", at(0.5, 0, -6.5), at(0.5, 1.6, 0.5));
		husk("a", 3.5, -1.5);
		husk("behind", 0.5, -10.5);
		raise();
		float a = hp("a"), behind = hp("behind"), health = theirs();
		ctx.getInput().holdKey(Keys.ULTIMATE);
		seen("fan_unibeam", at(5.5, 4.5, 3.5), at(0, 1, -3), () -> {
			doll(this::fill); // or the shield would fall
			ctx.waitTicks(22);
		}, 20);
		check("everybody knows where the beam goes", ctx.computeOnClient(mc -> Fan.rays(mc.player) != null));
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		check("the unibeam goes on through the shield (" + a + " -> " + hp("a") + ")", soon(20, () -> hp("a") < a - 9));
		check("and stops there (" + behind + " -> " + hp("behind") + ", " + health + " -> " + theirs() + ")", hp("behind") == behind && theirs() >= health);
		check("until it is let go", until(40, () -> ctx.computeOnClient(mc -> Fan.rays(mc.player) == null)));
	}
}
