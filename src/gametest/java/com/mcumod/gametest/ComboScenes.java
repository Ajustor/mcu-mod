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
import com.mcumod.phases.combo.ComboEffect.Shown;
import com.mcumod.phases.combo.Fan;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.ShieldGuard;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.ability.MysticAbilities;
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
import net.minecraft.world.phys.Vec3;

/**
 * What two players do together, one of them being {@link Doll}: it does what it is told, with the same abilities, but sends no movement of its
 * own. Two real players do it all again in {@code duo:combos}. With MCU_GIF=1 every combo is a film.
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
		opposed();
		assault();
		overcharge();
		fan();
		gong();
		springboard();
		thunder();
		vice();
		doubleHit();
		beams();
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
		ctx.waitTicks(16);
		check("the shield is up", dolls(ShieldGuard::isUp));
		check("and shows that it is ready", glowing(Shown.SHIELD) == 1);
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
		ctx.waitTicks(6);
		check("three blows of two enemies hurt (" + before + " -> " + hp("a") + ")", hp("a") < before - 15);
		check("and do nothing more", slowed("a") < 0 && glowing(Shown.TARGET) == 0);
		sides("free", "free");
	}

	/** The two signals: what a key casts, and whom it touches. */
	private void assault() {
		round("iron_man", "thor", at(5.5, 0, 0.5), at(0.5, 1, -7.5));
		husk("a", 0.5, -7.5);
		float before = hp("a");
		for (int i = 0; i < 3; i++) tap(Keys.PRIMARY, 14);
		check("one player alone makes no combo (" + before + " -> " + hp("a") + ")", hp("a") < before - 15 && slowed("a") < 0);
		check("but shows the other one where to strike", glowing(Shown.TARGET) == 1);
		ctx.waitTicks(50);
		check("not for ever", glowing(Shown.TARGET) == 0);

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
		ctx.waitTicks(3);
		check("not twice in a row", slowed("a") < 0);
	}

	private void overcharge() {
		round("iron_man", "thor", at(7.5, 0, 0.5), at(2.4, 0, 0.5));
		husk("a", 0.5, -7.5);
		husk("b", 1.7, -9.5);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, 200)));
		float health = mine();
		doll(p -> cast(p, ThorAbilities.STRIKE));
		ctx.waitTicks(4);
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
		ctx.waitTicks(16);
		check("my shield is up", test(ShieldGuard::isUp));
		check("and shows that it is ready", glowing(Shown.SHIELD) == 1);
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
			ctx.waitTicks(8);
			check("it shows where the lightning came down", glowing(Shown.GROUND) == 1);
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
		ctx.waitTicks(3);
		check("both of those who are bound show it (" + glowing(Shown.TARGET) + ")", glowing(Shown.TARGET) == 2);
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
		ctx.waitTicks(3);
		check("whoever is stunned shows it", glowing(Shown.TARGET) == 1);
		float a = hp("a");
		seen("double_hit", at(7.5, 4, 1.5), at(0.5, 1, -4), () -> server(p -> cast(p, SoldierAbilities.SHIELD_THROW)), 26);
		check("the shield finds them (" + a + " -> " + hp("a") + ")", hp("a") < a - 10);
		says("Double hit");
		check("and comes back", within(80, p -> p.getMainHandItem().is(Phase1Items.VIBRANIUM_SHIELD)));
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
		ctx.waitTicks(4);
		check("the unibeam goes on through the shield (" + a + " -> " + hp("a") + ")", hp("a") < a - 9);
		check("and stops there (" + behind + " -> " + hp("behind") + ", " + health + " -> " + theirs() + ")", hp("behind") == behind && theirs() >= health);
		check("until it is let go", ctx.computeOnClient(mc -> Fan.rays(mc.player) == null));
	}
}
