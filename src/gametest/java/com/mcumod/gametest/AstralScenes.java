package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase2.astral.Astral;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** The mind out of the body, and what long practice brings. */
final class AstralScenes extends HeroScenes {


	AstralScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int ground) {
		super(ctx, sp, ground);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamerule advance_time false");
		command("time set noon");
		command("difficulty normal");
		command("gamemode survival @a");
		mastery();
		out();
		danger();
		relog();
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private Mannequin body(ServerPlayer p) {
		var all = p.level().getServer().overworld().getEntities(EntityTypes.MANNEQUIN, e -> e.isAlive());
		return all.isEmpty() ? null : all.getFirst();
	}

	private boolean isOut() {
		return test(p -> Astral.is(p) && p.isSpectator() && body(p) != null);
	}

	private boolean isBack() {
		return test(p -> !Astral.is(p) && p.gameMode() == GameType.SURVIVAL && body(p) == null);
	}

	private void ready() {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with("mystic"));
			maxOut(p, "mystic");
			p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY);
		});
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(10);
	}

	private void mastery() {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with("mystic"));
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.addXp(p, "mystic", HeroProgress.xpForLevel(10));
		});
		int novice = portalCooldown();
		server(p -> HeroPowers.addXp(p, "mystic", 1_000_000));
		int master = portalCooldown();
		check("a master waits 40 % less (" + novice + " -> " + master + ")", novice > 0 && master == Math.round(novice * 0.6f));
		tap(Keys.SKILLS, 3);
		ctx.waitTicks(4);
		shot("a1_mastery");
		ctx.setScreen(() -> null);
	}

	private int portalCooldown() {
		int[] ticks = new int[1];
		server(p -> {
			var portal = McuCore.ABILITIES.get(MysticAbilities.PORTAL).orElseThrow();
			ticks[0] = new PlayerCaster(p).adjustCost(portal, new com.mcumod.core.abilities.AbilityCost(null, 0, 0, 100)).cooldownTicks();
		});
		return ticks[0];
	}

	/** The key to leave one's body and come back: with five of them for a sorcerer, one is given to it. */
	private net.minecraft.client.KeyMapping leave() {
		return Reserve.key(ctx, Astral.ID);
	}

	private void out() {
		ready();
		server(p -> {
			dress(p, Phase1Suits.MARK_III);
			p.getInventory().add(new ItemStack(Items.DIAMOND, 5));
			p.setHealth(16f);
		});
		ctx.waitTicks(10);
		float before = ownHealth();
		// The key held down for a while: its repeats must not call the mind back.
		ctx.getInput().holdKey(leave());
		ctx.waitTicks(25);
		ctx.getInput().releaseKey(leave());
		check("out of one's body", until(20, this::isOut));
		if (!isOut()) return;
		shot("b1_out");
		check("the body sleeps in the likeness of the armour", test(p -> body(p).getItemBySlot(EquipmentSlot.CHEST).is(p.getItemBySlot(EquipmentSlot.CHEST).getItem())
				&& Math.abs(body(p).getHealth() - before) < 2.5f));
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		ctx.waitTicks(6);
		shot("b2_spirit");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

		// Through a wall, by flying, as a player does.
		command("fill 50 " + y + " -12 71 " + (y + 9) + " -8 minecraft:stone");
		command("tp @a 60.5 " + (y + 1) + " -5 180 0");
		ctx.waitTicks(3);
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.waitTicks(9);
		shot("b3_inside_the_wall");
		for (int i = 0; i < 80 && playerZ() > -15; i++) ctx.waitTicks(1);
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.waitTicks(10); // on purpose: one is through already: whoever came out of the stone must still be a spirit
		check("through five blocks of stone (z " + playerZ() + ")", playerZ() < -14 && isOut());
		command("tp @a 60.5 " + (y + 8) + " -18 0 24");
		ctx.waitTicks(6);
		shot("b4_the_body_through_the_wall");
		command("tp @a 60.5 " + (y + 8) + " -18 100 24");
		ctx.waitTicks(6);
		shot("b5_the_side_to_turn_to");

		tap(Keys.PRIMARY, 3);
		check("no spell without hands", isOut());
		command("summon minecraft:item 60.5 " + (y + 2) + " -18 {Item:{id:\"minecraft:emerald\",count:1}}");
		ctx.waitTicks(20); // on purpose: whoever has a body would have it by then
		check("nothing is picked up", test(p -> p.getInventory().countItem(Items.EMERALD) == 0));
		check("the energy goes down", test(p -> p.getAttached(McuAttachments.RESOURCES).ratio(ResourceType.MYSTIC_MANA) < 0.97f));

		int reach = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttached(McuAttachments.ASTRAL).reach());
		command("tp @a 60.5 " + (y + 20) + " -400 180 0");
		ctx.waitTicks(10);
		check("not further than " + reach + " blocks", soon(40, () -> test(p -> p.distanceTo(body(p)) <= reach + 1) && isOut()));

		tap(leave(), 2);
		check("the same key again: back in one's body", until(40, () -> isBack() && test(p -> p.distanceToSqr(60.5, y, 0.5) < 9)));
		ctx.waitTicks(20); // on purpose: what one had would be gone by then, had it been lost on the way
		check("still wearing the sealed suit, carrying the same things", test(p -> p.getItemBySlot(EquipmentSlot.CHEST).is(
				com.mcumod.phases.phase1.item.Phase1Items.piece(Phase1Suits.MARK_III, com.mcumod.core.suit.SuitPiece.CHEST)) && p.getInventory().countItem(Items.DIAMOND) == 5));
		check("as hurt as before (" + before + " -> " + ownHealth() + ")", Math.abs(ownHealth() - before) < 2.5f);
		command("fill 50 " + y + " -12 71 " + (y + 9) + " -8 air");
		command("kill @e[type=item]");
	}

	private void danger() {
		ready();
		tap(leave(), 2);
		ctx.waitTicks(5);
		command("time set midnight");
		command("summon minecraft:zombie 60.5 " + y + " -6.5 {PersistenceRequired:1b}");
		command("tp @a 63.5 " + (y + 1.5) + " -3 50 20");
		boolean hurt = until(300, () -> test(p -> Astral.is(p) && p.getAttached(McuAttachments.ASTRAL).health() < 20));
		shot("c1_attacked");
		check("a zombie goes for the body", hurt);
		check("and the spirit feels nothing", isOut());
		tap(leave(), 2);
		ctx.waitTicks(4);
		soon(40, this::isBack);
		check("one comes back wounded (" + ownHealth() + ")", isBack() && ownHealth() < 20);
		command("kill @e[type=zombie]");

		ready();
		tap(leave(), 2);
		ctx.waitTicks(5);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttached(McuAttachments.RESOURCES).with(ResourceType.MYSTIC_MANA, 5f)));
		check("out of energy, one is called back", until(100, this::isBack));

		ready();
		command("gamerule immediate_respawn true");
		command("gamerule keep_inventory false");
		server(p -> p.getInventory().add(new ItemStack(Items.DIAMOND, 7)));
		tap(leave(), 2);
		ctx.waitTicks(5);
		command("tp @a 60.5 " + (y + 30) + " -30");
		ctx.waitTicks(5);
		command("damage @e[type=mannequin,limit=1] 1000 minecraft:mob_attack");
		ctx.waitTicks(20);
		check("the body killed, one dies with it", soon(60, () -> test(p -> !Astral.is(p) && body(p) == null && !p.isSpectator() && p.getInventory().countItem(Items.DIAMOND) == 0)));
		int left = sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.ITEM, e -> e.getItem().is(Items.DIAMOND) && e.distanceToSqr(60.5, y, 0.5) < 100)
				.stream().mapToInt(e -> e.getItem().getCount()).sum());
		check("what they carried lies beside it (" + left + ")", left == 7);
		command("kill @e[type=item]");
		command("time set noon");
	}

	/** Whoever leaves the game outside their body finds themselves in it again. The mark of this life is dropped, as a restart does. */
	private void relog() {
		ready();
		tap(leave(), 2);
		ctx.waitTicks(5);
		command("tp @a 60.5 " + (y + 10) + " -40");
		ctx.waitTicks(5);
		server(p -> Astral.forgetAll());
		ctx.waitTicks(20);
		check("back in the game, back in one's body", soon(60, () -> isBack() && test(p -> p.distanceToSqr(60.5, y, 0.5) < 9)));
	}
}
