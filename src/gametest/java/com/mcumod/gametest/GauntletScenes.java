package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.ability.StoneAbilities;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.GauntletAbilities;
import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.phases.phase2.stone.InfinityGauntletItem;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.phase2.synth.Synthezoid;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Infinity Gauntlet: setting the stones, both powers of each, and the snap. */
final class GauntletScenes extends HeroScenes {

	GauntletScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int ground) {
		super(ctx, sp, ground);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamerule advance_time false");
		command("gamerule send_command_feedback false");
		command("time set midnight");
		command("gamemode survival @a");
		if ("latter".equals(Played.part())) {
			reality();
			time();
			soul();
			fallen();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
		if ("panels".equals(Played.part())) {
			mind();
			power();
			space();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
		setting();
		wheel();
		powers();
		snap();
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void wear(InfinityStone selected) {
		server(p -> {
			reset(p);
			p.setItemInHand(InteractionHand.MAIN_HAND, InfinityGauntletItem.put(new ItemStack(Phase2Items.INFINITY_GAUNTLET), new GauntletStones(GauntletStones.ALL, selected.ordinal())));
		});
		refill();
		calm();
		ctx.waitTicks(5);
	}

	/** Nothing left of the strain of the power before. */
	private void calm() {
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(StoneAbilities.OVERLOAD, -100f)));
	}

	private float strain() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(StoneAbilities.OVERLOAD));
	}

	private int count(EntityType<?> type) {
		return sp.getServer().computeOnServer(s -> {
			int n = 0;
			for (ServerLevel level : s.getAllLevels()) n += level.getEntities(type, e -> e.isAlive()).size();
			return n;
		});
	}

	private int set() {
		return sp.getServer().computeOnServer(s -> InfinityGauntletItem.stones(s.getPlayerList().getPlayers().getFirst().getMainHandItem()).set());
	}

	private void crouchUse() {
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(5);
	}

	private void setting() {
		server(p -> {
			reset(p);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase2Items.INFINITY_GAUNTLET));
		});
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(10);
		shot("g1_empty");
		tap(Keys.PRIMARY, 3);
		check("empty, it does nothing", strain() == 0);
		int expected = 0;
		for (InfinityStone stone : InfinityStone.values()) {
			server(p -> p.getInventory().setItem(4, new ItemStack(stone.bare())));
			crouchUse();
			expected |= 1 << stone.ordinal();
			check(stone + " set", set() == expected && test(p -> !InfinityStone.carriesBare(p) && InfinityGauntletItem.selected(p) == stone));
			if (stone == InfinityStone.REALITY) shot("g2_half");
			calm();
		}
		shot("g3_complete");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		ctx.waitTicks(4);
		shot("g4_on_the_hand");
		float before = strain();
		ctx.waitTicks(60);
		check("held in it, the stones no longer burn", strain() <= before && test(p -> p.getHealth() >= p.getMaxHealth()));
		server(p -> p.getInventory().setItem(3, new ItemStack(Phase2Items.INFINITY_GAUNTLET)));
		ctx.runOnClient(mc -> mc.gui.setScreen(new InventoryScreen(mc.player)));
		ctx.waitTicks(5);
		shot("g5_inventory");
		ctx.runOnClient(mc -> mc.player.closeContainer());
		// Right click on it in the inventory, with nothing on the cursor, as the screen does it.
		ctx.runOnClient(mc -> mc.gameMode.handleContainerInput(mc.player.inventoryMenu.containerId, 36, 1, net.minecraft.world.inventory.ContainerInput.PICKUP, mc.player));
		ctx.waitTicks(3);
		check("the one in use comes out in the inventory", set() == (GauntletStones.ALL & ~(1 << InfinityStone.SOUL.ordinal())) && test(p -> p.inventoryMenu.getCarried().is(Phase2Items.SOUL_STONE)));
		ctx.runOnClient(mc -> mc.gameMode.handleContainerInput(mc.player.inventoryMenu.containerId, 36, 1, net.minecraft.world.inventory.ContainerInput.PICKUP, mc.player));
		ctx.waitTicks(3);
		check("and goes back in", set() == GauntletStones.ALL && test(p -> p.inventoryMenu.getCarried().isEmpty()));
	}

	private void husk(double x, double z, String more) {
		command("summon minecraft:husk " + x + " " + y + " " + z + " {PersistenceRequired:1b" + more + "}");
	}

	private void sweep() {
		command("kill @e[type=!player]");
		ctx.waitTicks(3);
		command("kill @e[type=item]");
	}

	private boolean uses(InfinityStone stone) {
		return test(p -> InfinityGauntletItem.selected(p) == stone);
	}

	private void wheel() {
		ctx.getInput().moveCursor(3, 0); // the game takes no notice of the first one
		wear(InfinityStone.SPACE);
		view(CameraType.FIRST_PERSON, 180, 0);
		openStones();
		ctx.waitTicks(3);
		shot("g5b_wheel");
		pointAt(InfinityStone.POWER.ordinal());
		shot("g5c_wheel_power");
		check("nothing changes while one only points", uses(InfinityStone.SPACE));
		ctx.getInput().releaseKey(Keys.UTILITY);
		check("let go of over the Power: it is in use", until(20, () -> uses(InfinityStone.POWER)));
		tap(Keys.UTILITY, 4);
		check("a tap goes back to the Space", uses(InfinityStone.SPACE));
		tap(Keys.UTILITY, 4);
		check("and forth", uses(InfinityStone.POWER));

		openStones();
		ctx.waitTicks(70); // on purpose: longer than the snap takes
		ctx.getInput().releaseKey(Keys.UTILITY);
		ctx.waitTicks(5);
		check("staying in the middle and letting go: no snap, the same stone", !snapping() && uses(InfinityStone.POWER)
				&& test(p -> p.getAttachedOrCreate(McuAttachments.COOLDOWNS).isReady(GauntletAbilities.SNAP.toString(), p.level().getGameTime())));

		server(p -> InfinityGauntletItem.put(p.getMainHandItem(), GauntletStones.EMPTY.with(0).with(3)));
		ctx.waitTicks(4);
		openStones();
		pointAt(InfinityStone.SOUL.ordinal());
		shot("g5d_wheel_missing");
		ctx.getInput().releaseKey(Keys.UTILITY);
		ctx.waitTicks(4);
		check("a stone that is not there is not picked", uses(InfinityStone.POWER));
		clickSnap();
		ctx.waitTicks(5);
		check("without the six, a click does nothing", !snapping());
		server(p -> {
			InfinityGauntletItem.put(p.getMainHandItem(), GauntletStones.EMPTY);
			p.getInventory().setItem(20, new ItemStack(InfinityStone.TIME.bare()));
		});
		calm();
		ctx.waitTicks(4);
		openStones();
		pointAt(InfinityStone.TIME.ordinal());
		shot("g5e_wheel_carried");
		check("one that is carried waits for the key to come up", set() == 0);
		ctx.getInput().releaseKey(Keys.UTILITY);
		check("let go of over it: it is set in the empty gauntlet, and in use", until(20, () -> uses(InfinityStone.TIME)) && set() == 1 << InfinityStone.TIME.ordinal());
		check("and no longer in the bag", test(p -> !InfinityStone.carriesBare(p)));
		server(p -> InfinityGauntletItem.put(p.getMainHandItem(), GauntletStones.EMPTY.with(0).with(3)));
		calm();
		ctx.waitTicks(4);
		// Whatever a client asks for.
		server(p -> {
			GauntletAbilities.pick(p, InfinityStone.SOUL.ordinal());
			GauntletAbilities.pick(p, com.mcumod.core.network.StonePickPayload.SNAP);
			GauntletAbilities.pick(p, -5);
			GauntletAbilities.pick(p, 99);
		});
		ctx.waitTicks(2);
		check("nor does the server believe a client", !snapping() && uses(InfinityStone.POWER) && set() == 0b1001);
	}

	private void powers() {
		wear(InfinityStone.SPACE);
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(Keys.UTILITY, 4);
		check("a tap with no stone before it: the next one", test(p -> InfinityGauntletItem.selected(p) == InfinityStone.MIND));

		// Mind
		for (int i = 0; i < 4; i++) husk(56.5 + i * 2.5, -7.5, "");
		ctx.waitTicks(3);
		tap(Keys.SECONDARY, 4);
		shot("g6_mind_storm");
		check("Mind: they all obey", sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, h -> MindControl.masterOf(h) != null).size()) == 4);
		sweep();

		wear(InfinityStone.REALITY);
		view(CameraType.FIRST_PERSON, 180, 0);
		for (int i = 0; i < 3; i++) husk(58.5 + i * 2, -7.5, ",NoAI:1b");
		command("summon minecraft:arrow 60.5 " + (y + 3) + " -5.5 {NoGravity:1b,Motion:[0.0,0.0,0.01]}");
		ctx.waitTicks(3);
		tap(Keys.SECONDARY, 5);
		check("Reality: no monster left, no arrow", count(EntityTypes.HUSK) == 0 && count(EntityTypes.ARROW) == 0);
		check("three animals instead", sp.getServer().computeOnServer(s -> s.overworld().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.animal.Animal.class), a -> true).size()) == 3);
		shot("g7_reality");
		sweep();

		wear(InfinityStone.POWER);
		view(CameraType.FIRST_PERSON, 180, 0);
		command("fill 57 " + y + " -12 64 " + (y + 6) + " -10 minecraft:stone");
		husk(60.5, -8.5, ",NoAI:1b");
		ctx.waitTicks(3);
		ctx.getInput().holdKey(Keys.SECONDARY);
		ctx.waitTicks(15);
		shot("g8_lance_gathers");
		check("Power: the lance gathers first", count(EntityTypes.HUSK) == 1 && strain() == 0);
		ctx.waitTicks(20);
		ctx.getInput().releaseKey(Keys.SECONDARY);
		check("then it bursts on whoever stands there", until(20, () -> count(EntityTypes.HUSK) == 0));
		check("and breaks nothing", wall());
		check("it strains the body (" + strain() + ")", strain() > 15);
		command("fill 57 " + y + " -12 64 " + (y + 6) + " -10 minecraft:air");
		sweep();

		wear(InfinityStone.TIME);
		view(CameraType.FIRST_PERSON, 180, 0);
		command("summon minecraft:cow 60.5 " + y + " -4.5 {NoAI:1b}");
		ctx.waitTicks(50);
		command("damage @p 9 minecraft:mob_attack");
		command("tp @a 75.5 " + y + " 12.5 0 0");
		command("tp @e[type=cow] 66.5 " + y + " 3.5");
		ctx.waitTicks(20);
		check("hurt and elsewhere", test(p -> p.getHealth() < p.getMaxHealth() - 3 && p.getX() > 70));
		tap(Keys.SECONDARY, 4);
		check("Time: back where one was, unhurt", test(p -> Math.abs(p.getX() - 60.5) < 1.5 && Math.abs(p.getZ() - 0.5) < 1.5 && p.getHealth() >= p.getMaxHealth() - 0.5));
		check("the cow too", sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.COW, c -> c.distanceToSqr(60.5, y, -4.5) < 1).size()) == 1);
		shot("g9_rewind");
		sweep();

		wear(InfinityStone.SOUL);
		view(CameraType.FIRST_PERSON, 180, 0);
		server(p -> p.setHealth(8f));
		husk(60.5, -6.5, ",NoAI:1b");
		ctx.waitTicks(3);
		tap(Keys.PRIMARY, 3);
		shot("g10_soul");
		check("Soul: it is torn out and obeys", sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, h -> h.entityTags().contains(GauntletAbilities.TORN) && MindControl.masterOf(h) != null).size()) == 1);
		check("one heals", ownHealth() > 12);
		check("it kills whom it came from", until(300, () -> sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, h -> h.isAlive() && !h.entityTags().contains(GauntletAbilities.TORN)).isEmpty())));
		command("kill @e[type=item]");
		server(p -> p.level().getEntities(EntityTypes.HUSK, h -> true).forEach(h -> h.kill(p.level())));
		ctx.waitTicks(25);
		check("and leaves nothing behind", count(EntityTypes.HUSK) == 0 && count(EntityTypes.ITEM) == 0);
		sweep();

		// The jump last, it takes one away.
		wear(InfinityStone.SPACE);
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(Keys.PRIMARY, 5);
		check("Space: the jump (z " + playerZ() + ")", playerZ() < -10);
	}

	private boolean wall() {
		return sp.getServer().computeOnServer(s -> BlockPos.betweenClosedStream(57, y, -12, 64, y + 6, -10).allMatch(pos -> s.overworld().getBlockState(pos).is(Blocks.STONE)));
	}

	/** Of the husks that are alive: how far from there the nearest is, and the farthest. */
	private double[] away(double x, double z) {
		return sp.getServer().computeOnServer(s -> {
			double[] found = {1e9, 0};
			for (var husk : s.overworld().getEntities(EntityTypes.HUSK, e -> e.isAlive())) {
				double far = Math.hypot(husk.getX() - x, husk.getZ() - z);
				found[0] = Math.min(found[0], far);
				found[1] = Math.max(found[1], far);
			}
			return found;
		});
	}

	/** Shot after shot, each power of a panel waits for nothing. */
	private void ready(InfinityStone stone) {
		sweep();
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY));
		wear(stone);
		view(CameraType.FIRST_PERSON, 180, 0);
	}

	private void mind() {
		java.util.List<String> waits = new java.util.ArrayList<>();
		for (InfinityStone stone : InfinityStone.values()) {
			wear(stone);
			server(p -> {
				for (var slot : com.mcumod.core.abilities.ActionSlot.values()) {
					var id = GauntletAbilities.of(p, slot);
					if (id == null || slot == com.mcumod.core.abilities.ActionSlot.UTILITY || slot == com.mcumod.core.abilities.ActionSlot.SLOT_6) continue; // the wheel, the map
					if (com.mcumod.core.McuCore.ABILITIES.get(id).orElseThrow().cost().cooldownTicks() > 0) waits.add(id.toString());
				}
			});
		}
		check("no power of a stone has to wait " + waits, waits.isEmpty());
		ready(InfinityStone.MIND);
		command("fill 57 " + y + " -12 64 " + (y + 6) + " -10 minecraft:stone");
		husk(60.5, -4.5, ",NoAI:1b");
		husk(60.5, -7.5, ",NoAI:1b");
		husk(60.5, -14.5, ",NoAI:1b");
		ctx.waitTicks(3);
		ctx.getInput().holdKey(Keys.PRIMARY);
		ctx.waitTicks(12);
		shot("p1_mind_ray");
		ctx.waitTicks(28);
		check("Mind, R: through both, not through the wall", count(EntityTypes.HUSK) == 1 && wall());
		ctx.waitTicks(75);
		float spent = strain();
		ctx.waitTicks(10);
		check("five seconds at most (" + spent + ")", spent > 20 && strain() <= spent);
		ctx.getInput().releaseKey(Keys.PRIMARY);
		command("fill 57 " + y + " -12 64 " + (y + 6) + " -10 minecraft:air");

		ready(InfinityStone.MIND);
		tap(Keys.SLOT_5, 10);
		shot("p2_legion");
		check("B: three sentinels", count(Phase2Entities.SYNTHEZOID) == 3);
		float once = strain();
		tap(Keys.SLOT_5, 10);
		check("again at once: three others in their place, and the stone weighs more (" + once + " then " + strain() + ")", count(Phase2Entities.SYNTHEZOID) == 3 && strain() > once + 20);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(com.mcumod.phases.phase2.ability.StoneAbilities.OVERLOAD, -1000)));
		husk(60.5, -9.5, ",NoAI:1b");
		check("that fight", until(300, () -> count(EntityTypes.HUSK) == 0));
		check("and leave after thirty seconds", until(620, () -> count(Phase2Entities.SYNTHEZOID) == 0));

		ready(InfinityStone.MIND);
		husk(60.5, -5.5, "");
		husk(60.5, -19.5, ",NoAI:1b");
		check("one is after them", until(100, () -> sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, h -> h.getTarget() != null).size()) == 1));
		tap(Keys.ULTIMATE, 2);
		shot("p3_wave");
		check("Z: stunned, and after nobody; not the one farther away", sp.getServer().computeOnServer(s -> {
			var near = s.overworld().getEntities(EntityTypes.HUSK, h -> h.getZ() > -15).getFirst();
			var far = s.overworld().getEntities(EntityTypes.HUSK, h -> h.getZ() < -15).getFirst();
			return near.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS) && near.getTarget() == null && !far.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS);
		}));
	}

	private void power() {
		ready(InfinityStone.POWER);
		command("fill 57 " + y + " -12 64 " + (y + 6) + " -10 minecraft:stone");
		for (int i = 0; i < 4; i++) command("summon minecraft:iron_golem " + (60.5 + (i % 2 * 2 - 1) * (i < 2 ? 4 : 0)) + " " + y + " " + (0.5 + (i % 2 * 2 - 1) * (i < 2 ? 0 : 4)) + " {NoAI:0b}");
		ctx.waitTicks(5);
		tap(Keys.SLOT_5, 2);
		shot("p4_impact");
		ctx.waitTicks(12);
		check("Power, B: all around are thrown back, and hurt", sp.getServer().computeOnServer(s -> {
			var golems = s.overworld().getEntities(EntityTypes.IRON_GOLEM, g -> true);
			return golems.size() == 4 && golems.stream().allMatch(g -> Math.hypot(g.getX() - 60.5, g.getZ() - 0.5) > 5 && g.getHealth() < g.getMaxHealth());
		}));
		check("nothing broken", wall());
		command("fill 57 " + y + " -12 64 " + (y + 6) + " -10 minecraft:air");

		ready(InfinityStone.POWER);
		var rules = new com.mcumod.core.energy.EnergyReserve.Rules(1000, 1, 20, 0.5f);
		server(p -> com.mcumod.core.energy.EnergyDomes.raise(p.level(), new com.mcumod.core.energy.EnergyDome(new BlockPos(60, y, -7), new Vec3(60.5, y, -7), 3, 0, y, com.mcumod.core.energy.EnergyDome.BLUE_VIOLET, rules,
				com.mcumod.core.energy.EnergyReserve.full(rules, p.level().getGameTime()), true, p.level().getGameTime() - 200)));
		husk(60.5, -6.5, ",NoAI:1b");
		ctx.waitTicks(3);
		tap(Keys.SLOT_5, 4);
		check("a dome shelters those under it", sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, h -> h.getHealth() == h.getMaxHealth()).size()) == 1);
		server(p -> com.mcumod.core.energy.EnergyDomes.remove(p.level(), new BlockPos(60, y, -7)));

		ready(InfinityStone.POWER);
		command("fill 58 " + (y + 3) + " -2 63 " + (y + 3) + " 3 minecraft:stone");
		ctx.waitTicks(3);
		tap(Keys.ULTIMATE, 5);
		check("Z under a roof: refused, and nothing is paid", test(p -> p.getScale() == 1) && strain() == 0);
		command("fill 58 " + (y + 3) + " -2 63 " + (y + 3) + " 3 minecraft:air");
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		tap(Keys.ULTIMATE, 20);
		shot("p5_giant");
		check("in the open: three times larger", test(p -> Math.abs(p.getScale() - 3) < 1e-3) && strain() > 20);
		ctx.waitTicks(300);
		check("for as long as that", test(p -> p.getScale() == 3));
		check("and no more than twenty seconds", until(140, () -> test(p -> p.getScale() == 1)));
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}

	private void space() {
		ready(InfinityStone.SPACE);
		for (int i = 0; i < 4; i++) husk(54.5 + i * 4, -18.5 + i % 2 * 5, ",NoAI:1b");
		server(p -> p.level().getEntities(EntityTypes.HUSK, h -> true).forEach(h -> h.setNoAi(false)));
		double before = away(60.5, -14.5)[1];
		tap(Keys.SLOT_5, 15);
		shot("p6_pull");
		ctx.waitTicks(15);
		double during = away(60.5, -14.5)[1];
		check("Space, B: drawn together (" + before + " then " + during + ")", during < 3 && before > 5);
		ctx.waitTicks(20);
		sp.getServer().runOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, h -> true).forEach(h -> h.setDeltaMovement(0.8, 0.3, 0)));
		check("then let go", until(40, () -> away(60.5, -14.5)[1] > 3.5));

		ready(InfinityStone.SPACE);
		husk(60.5, -8.5, ",NoAI:1b");
		ctx.waitTicks(3);
		tap(Keys.ULTIMATE, 4);
		shot("p7_exile");
		double[] far = away(60.5, -8.5);
		check("Z: a hundred blocks away (" + far[0] + "), on its feet", far[0] > 98 && far[0] < 102 && sp.getServer().computeOnServer(s -> {
			var husk = s.overworld().getEntities(EntityTypes.HUSK, h -> h.isAlive()).getFirst();
			return !s.overworld().getBlockState(husk.blockPosition().below()).isAir() && s.overworld().noCollision(husk);
		}));
		ready(InfinityStone.SPACE);
		tap(Keys.ULTIMATE, 4);
		check("nobody there: nothing is paid", strain() == 0);
		command("summon minecraft:warden 60.5 " + y + " -8.5 {NoAI:1b}");
		ctx.waitTicks(3);
		tap(Keys.ULTIMATE, 4);
		check("one too strong for it stays, hurt", sp.getServer().computeOnServer(s -> {
			var warden = s.overworld().getEntities(EntityTypes.WARDEN, w -> true).getFirst();
			return Math.abs(warden.getZ() + 8.5) < 1 && warden.getHealth() < warden.getMaxHealth();
		}));
		sweep();
	}

	private int matter() {
		return sp.getServer().computeOnServer(s -> (int) BlockPos.betweenClosedStream(50, y - 1, -12, 72, y + 8, 12).filter(pos -> s.overworld().getBlockState(pos).is(com.mcumod.phases.phase2.stone.RealityWallBlock.WALL)).count());
	}

	private float hurtBy(EntityType<? extends net.minecraft.world.entity.LivingEntity> type) {
		return sp.getServer().computeOnServer(s -> (float) s.overworld().getEntities(type, e -> true).stream().mapToDouble(e -> e.getMaxHealth() - e.getHealth()).sum());
	}

	private void reality() {
		ready(InfinityStone.REALITY);
		tap(Keys.PRIMARY, 4);
		check("Reality, R: nobody there, nothing is paid", strain() == 0);
		command("summon minecraft:iron_golem 60.5 " + y + " -12.5 {NoAI:1b}");
		ctx.waitTicks(3);
		tap(Keys.PRIMARY, 3);
		command("tp @e[type=iron_golem] 65.5 " + y + " -12.5");
		ctx.waitTicks(4);
		shot("q1_shards");
		check("the shards turn after whom they were meant for", until(60, () -> hurtBy(EntityTypes.IRON_GOLEM) >= 24));
		ready(InfinityStone.REALITY);
		command("summon minecraft:iron_golem 60.5 " + y + " -12.5 {NoAI:1b}");
		ctx.waitTicks(3);
		tap(Keys.PRIMARY, 1);
		command("fill 50 " + y + " -8 71 " + (y + 12) + " -8 minecraft:stone");
		ctx.waitTicks(70);
		check("a wall stops them", hurtBy(EntityTypes.IRON_GOLEM) == 0);
		command("fill 50 " + y + " -8 71 " + (y + 12) + " -8 minecraft:air");

		ready(InfinityStone.REALITY);
		command("setblock 60 " + y + " -3 minecraft:chest");
		command("summon minecraft:cow 62.5 " + y + " -2.5 {NoAI:1b}");
		ctx.waitTicks(3);
		tap(Keys.SLOT_5, 6);
		shot("q2_wall");
		int placed = matter();
		check("B: a wall, but not where something or somebody is (" + placed + ")", placed >= 22 && placed < 28 && sp.getServer().computeOnServer(s -> s.overworld().getBlockState(new BlockPos(60, y, -3)).is(Blocks.CHEST)));
		check("it fades by itself", !until(250, () -> matter() < placed) && until(80, () -> matter() == 0) && count(EntityTypes.ITEM) == 0);
		command("setblock 60 " + y + " -3 minecraft:air");

		ready(InfinityStone.REALITY);
		husk(60.5, -12.5, "");
		check("one is after them", until(100, () -> sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, h -> h.getTarget() != null).size()) == 1));
		tap(Keys.ULTIMATE, 12);
		shot("q3_doubles");
		check("Z: three of them walk away", test(p -> com.mcumod.phases.loki.WalkingDouble.of(p).size() == 3));
		check("and are hunted instead", until(60, () -> sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, h -> h.getTarget() instanceof com.mcumod.phases.loki.WalkingDouble).size()) == 1));
		command("kill @e[type=husk]");
		check("fifteen seconds later nobody is left", until(330, () -> test(p -> com.mcumod.phases.loki.WalkingDouble.of(p).isEmpty())));
	}

	private void time() {
		ready(InfinityStone.TIME);
		husk(60.5, -12.5, "");
		ctx.waitTicks(3);
		tap(Keys.PRIMARY, 4);
		shot("q4_slow");
		check("Time, R: slowed", sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, h -> h.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS) && h.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)).size()) == 1);
		check("for eight seconds", until(180, () -> sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, h -> !h.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS)).size()) == 1));

		ready(InfinityStone.TIME);
		tap(Keys.ULTIMATE, 4);
		check("Z: no blow, nothing is paid", strain() == 0);
		command("gamerule natural_health_regeneration false");
		command("damage @p 6 minecraft:mob_attack");
		ctx.waitTicks(20);
		float hurt = ownHealth();
		tap(Keys.ULTIMATE, 4);
		check("the last blow never was (" + hurt + ", then " + ownHealth() + ")", hurt < 17 && ownHealth() > 19.5);
		ready(InfinityStone.TIME);
		command("effect clear @a");
		command("damage @p 6 minecraft:mob_attack");
		ctx.waitTicks(110); // on purpose: too late
		float late = ownHealth();
		tap(Keys.ULTIMATE, 4);
		check("five seconds later it is too late", ownHealth() == late && strain() == 0);

		ready(InfinityStone.TIME);
		tap(Keys.SLOT_5, 4);
		check("B: time stands still", strain() > 20);
		ctx.waitTicks(200);
	}

	private void soul() {
		ready(InfinityStone.SOUL);
		server(p -> p.setHealth(p.getMaxHealth()));
		command("summon minecraft:iron_golem 60.5 " + y + " -9.5 {NoAI:1b}");
		ctx.waitTicks(3);
		tap(Keys.SLOT_5, 6);
		shot("q5_bond");
		command("damage @p 10 minecraft:magic");
		ctx.waitTicks(3);
		check("Soul, B: half for each (" + ownHealth() + ", " + hurtBy(EntityTypes.IRON_GOLEM) + ")", Math.abs(ownHealth() - 15) < 0.1 && Math.abs(hurtBy(EntityTypes.IRON_GOLEM) - 5) < 0.6);
		ctx.waitTicks(210);
		float given = hurtBy(EntityTypes.IRON_GOLEM);
		command("damage @p 4 minecraft:magic");
		ctx.waitTicks(3);
		check("ten seconds later it is over", Math.abs(ownHealth() - 11) < 0.1 && hurtBy(EntityTypes.IRON_GOLEM) == given);

		ready(InfinityStone.SOUL);
		server(p -> p.setHealth(p.getMaxHealth()));
		command("summon minecraft:warden 60.5 " + y + " -9.5 {NoAI:1b,Health:3f}");
		ctx.waitTicks(3);
		tap(Keys.SLOT_5, 4);
		command("damage @p 16 minecraft:magic");
		ctx.waitTicks(5);
		check("one too strong for it does not die of it", count(EntityTypes.WARDEN) == 1 && hurtBy(EntityTypes.WARDEN) > 0);

		ready(InfinityStone.SOUL);
		server(p -> p.setHealth(8));
		tap(Keys.ULTIMATE, 4);
		check("Z: nobody beaten, nothing is paid", strain() == 0 && ownHealth() == 8);
		for (int i = 0; i < 2; i++) husk(58.5 + i * 4, -6.5, ",NoAI:1b");
		ctx.waitTicks(3);
		server(p -> p.level().getEntities(EntityTypes.HUSK, h -> true).forEach(h -> h.hurtServer(p.level(), p.damageSources().playerAttack(p), 1000)));
		ctx.waitTicks(3);
		tap(Keys.ULTIMATE, 5);
		shot("q6_harvest");
		check("two beaten: it heals for both (" + ownHealth() + ")", Math.abs(ownHealth() - 14) < 0.1);
		ready(InfinityStone.SOUL);
		server(p -> p.setHealth(8));
		tap(Keys.ULTIMATE, 4);
		check("and only once", ownHealth() == 8);
		command("gamerule natural_health_regeneration true");
		sweep();
	}

	/** Whoever threw them dies of what the first one does, while the others still fly. */
	private void fallen() {
		ready(InfinityStone.REALITY);
		command("gamerule keep_inventory true");
		command("summon minecraft:iron_golem 60.5 " + y + " -7.5 {NoAI:1b}");
		ctx.waitTicks(3);
		boolean[] armed = {true};
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (!armed[0] || victim.getType() != EntityTypes.IRON_GOLEM || !(source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)) return;
			armed[0] = false;
			player.kill(player.level());
		});
		tap(Keys.PRIMARY, 3);
		check("dead while one's shards fly: the world goes on", until(60, () -> test(p -> !p.isAlive())));
		ctx.waitTicks(10);
		check("and no other shard strikes", !armed[0] && hurtBy(EntityTypes.IRON_GOLEM) <= 5.1);
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.waitTicks(20);
		sweep();
	}

	private void snap() {
		wear(InfinityStone.SPACE);
		sweep();
		view(CameraType.FIRST_PERSON, 180, 0);
		for (int i = 0; i < 20; i++) command("summon minecraft:cow " + (50 + i) + ".5 " + y + " -" + (6 + i % 5) + ".5 {NoAI:1b}");
		for (int i = 0; i < 20; i++) command("summon minecraft:husk " + (50 + i) + ".5 " + y + " -" + (13 + i % 5) + ".5 {NoAI:1b,PersistenceRequired:1b}");
		server(p -> Synthezoid.create(p.level(), SyntheticBody.VISION, new Vec3(63.5, y, 40.5), 0, p).guard());
		// Loaded in another world.
		command("execute in minecraft:the_nether run forceload add 0 0");
		ctx.waitTicks(60);
		for (int i = 0; i < 10; i++) command("execute in minecraft:the_nether run summon minecraft:piglin " + (1 + i) + " 100 5 {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,IsImmuneToZombification:1b}");
		ctx.waitTicks(10);
		int cows = count(EntityTypes.COW), husks = count(EntityTypes.HUSK), piglins = count(EntityTypes.PIGLIN);
		int living = sp.getServer().computeOnServer(s -> {
			int n = 0;
			for (ServerLevel level : s.getAllLevels()) for (var e : level.getAllEntities()) if (e instanceof Mob mob && mob.isAlive() && !(e instanceof Synthezoid)) n++;
			return n;
		});
		check("a crowd in two worlds (" + cows + ", " + husks + ", " + piglins + ", " + living + " in all)", cows == 20 && husks == 20 && piglins == 10);
		calm();
		clickSnap();
		check("a click in the middle: the fingers close", until(10, this::snapping));
		ctx.waitTicks(20);
		tap(Keys.UTILITY, 4);
		check("the same key opens them", !snapping());
		ctx.waitTicks(60);
		check("and nothing happened", count(EntityTypes.COW) == 20);
		clickSnap();
		ctx.waitTicks(40);
		shot("g11_fingers_pressed");
		ctx.waitTicks(17);
		shot("g12_snap");
		ctx.waitTicks(45);
		shot("g13_dust");
		ctx.waitTicks(100);
		int left = sp.getServer().computeOnServer(s -> {
			int n = 0;
			for (ServerLevel level : s.getAllLevels()) for (var e : level.getAllEntities()) if (e instanceof Mob mob && mob.isAlive() && !(e instanceof Synthezoid)) n++;
			return n;
		});
		check("half of them, exactly (" + living + " then " + left + ")", left == living - living / 2);
		check("in both worlds, and of every kind (" + count(EntityTypes.COW) + ", " + count(EntityTypes.HUSK) + ", " + count(EntityTypes.PIGLIN) + ")",
				count(EntityTypes.COW) < 20 && count(EntityTypes.HUSK) < 20 && count(EntityTypes.PIGLIN) < 10);
		check("not twice in a row", test(p -> !p.getAttachedOrCreate(McuAttachments.COOLDOWNS).isReady(GauntletAbilities.SNAP.toString(), p.level().getGameTime() + 6000)));
		check("Vision is spared", count(Phase2Entities.SYNTHEZOID) == 1);
		check("nothing falls to the ground", count(EntityTypes.ITEM) == 0);
		check("the bearer barely survives (" + ownHealth() + ")", test(p -> p.isAlive() && p.getHealth() <= 4));
		shot("g14_after");
		command("execute in minecraft:the_nether run forceload remove all");
	}
}
