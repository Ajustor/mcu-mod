package com.mcumod.gametest;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase2.ability.StoneAbilities;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.story.entity.Baron;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The Infinity Stones: out of what held them, their powers, and where the Mind Stone waits. */
final class StoneScenes extends HeroScenes {

	StoneScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int ground) {
		super(ctx, sp, ground);
	}

	void stones() {
		command("gamerule spawn_mobs false");
		command("gamerule advance_time false");
		command("time set noon");
		command("gamemode survival @a");
		vessels();
		tesseract();
		space();
		mind();
		time();
		base();
		com.mcumod.McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void hold(Item item) {
		server(p -> {
			reset(p);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
		});
		ctx.waitTicks(5);
	}

	/** Crouches, then right-clicks. */
	private void crouchAndUse() {
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(4);
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(3);
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(4);
	}

	private boolean has(Item item) {
		return test(p -> p.getInventory().countItem(item) == 1);
	}

	private float overload() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(StoneAbilities.OVERLOAD));
	}

	private void vessels() {
		view(CameraType.FIRST_PERSON, 0, -60);
		Item[][] vessels = {{Phase2Items.EYE_OF_AGAMOTTO, Phase2Items.EYE_EMPTY, Phase2Items.TIME_STONE}, {Phase2Items.LOKI_SCEPTER, Phase2Items.SCEPTER_EMPTY, Phase2Items.MIND_STONE}};
		for (Item[] v : vessels) {
			hold(v[0]);
			ctx.waitTicks(30); // on purpose: a bare one burns well before that
			check(v[0] + " holds its stone quietly", overload() == 0);
			crouchAndUse();
			check(v[0] + " gives its stone", holds(v[1]) && has(v[2]));
			ctx.waitTicks(20);
			soon(40, () -> overload() > 5);
			check("the bare stone burns (" + overload() + ")", overload() > 5);
			crouchAndUse();
			check(v[1] + " takes it back", holds(v[0]) && !has(v[2]));
			refill();
		}
		hold(Phase2Items.SCEPTER_EMPTY);
		crouchAndUse();
		check("no stone to put back", holds(Phase2Items.SCEPTER_EMPTY));
	}

	/** Mined from above, from the block next to it. */
	private void mine(boolean crouching) {
		server(p -> {
			reset(p);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
			p.level().setBlockAndUpdate(new BlockPos(60, y, -2), Phase1Blocks.TESSERACT.defaultBlockState());
		});
		view(CameraType.FIRST_PERSON, 180, 28);
		if (crouching) ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(4);
		ctx.getInput().holdKey(options -> options.keyAttack);
		for (int i = 0; i < 200 && !test(p -> p.level().getBlockState(new BlockPos(60, y, -2)).isAir()); i++) ctx.waitTicks(1);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		if (crouching) shot("s1_tesseract_shattered");
		ctx.getInput().releaseKey(options -> options.keyShift);
		command("execute as @a at @s run tp @s ~ ~ -1.5");
		for (int i = 0; i < 60 && test(p -> p.getInventory().countItem(Phase1Blocks.TESSERACT_ITEM) + p.getInventory().countItem(Phase2Items.SPACE_STONE) == 0); i++) ctx.waitTicks(1);
	}

	private void tesseract() {
		mine(false);
		check("mined, the Tesseract comes along whole", has(Phase1Blocks.TESSERACT_ITEM) && !has(Phase2Items.SPACE_STONE));
		mine(true);
		check("broken crouching, only its stone is left", !has(Phase1Blocks.TESSERACT_ITEM) && has(Phase2Items.SPACE_STONE));
	}

	private int portals() {
		return sp.getServer().computeOnServer(s -> (int) s.overworld().getEntities(Phase2Entities.SLING_PORTAL, SlingPortal::isSmoke).size());
	}

	private void space() {
		command("fill 50 " + y + " -31 71 " + (y + 8) + " -31 minecraft:red_wool");
		for (Item item : new Item[]{Phase1Blocks.TESSERACT_ITEM, Phase2Items.SPACE_VESSEL}) {
			boolean first = item == Phase1Blocks.TESSERACT_ITEM;
			hold(item);
			view(CameraType.FIRST_PERSON, 180, 3);
			ctx.getInput().holdKey(Keys.SECONDARY);
			ctx.waitTicks(14);
			if (first) shot("s2_smoke_gathers");
			for (int i = 0; i < 60 && portals() == 0; i++) ctx.waitTicks(1);
			ctx.getInput().releaseKey(Keys.SECONDARY);
			check(item + " opens a portal of smoke without any training", portals() == 2);
			ctx.waitTicks(16);
			if (first) {
				shot("s3_smoke_portal");
				view(CameraType.FIRST_PERSON, 58.8, 150, 5);
				ctx.waitTicks(6);
				shot("s4_smoke_portal_side");
				view(CameraType.FIRST_PERSON, 180, 3);
				ctx.getInput().holdKey(options -> options.keyUp);
				ctx.waitTicks(24);
				ctx.getInput().releaseKey(options -> options.keyUp);
				ctx.waitTicks(5);
				soon(60, () -> playerZ() < -18);
				check("one walks through (z " + playerZ() + ")", playerZ() < -18);
			}
			sp.getServer().runOnServer(SlingPortal::clear);
			command("kill @e[type=mcu:sling_portal]");
			ctx.waitTicks(5);
		}
		hold(Phase1Blocks.TESSERACT_ITEM);
		view(CameraType.FIRST_PERSON, 180, 3);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 8);
		check("the list of places opens", until(40, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.DestinationScreen)));
		shot("s5_places");
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);
		double before = playerZ();
		tap(Keys.UTILITY, 10);
		check("utility still jumps (z " + playerZ() + ")", Math.abs(playerZ() - before) > 5);
	}

	private float healthOf(String tag) {
		return sp.getServer().computeOnServer(s -> {
			float sum = 0;
			for (Mob mob : s.overworld().getEntities(EntityTypes.HUSK, e -> e.entityTags().contains(tag))) sum += mob.getHealth();
			return sum;
		});
	}

	private void mind() {
		hold(Phase2Items.LOKI_SCEPTER);
		view(CameraType.THIRD_PERSON_FRONT, 180, 0);
		shot("s6_scepter_worn");
		target(-8);
		view(CameraType.FIRST_PERSON, 180, 0);
		float golem = health();
		ctx.getInput().holdKey(Keys.PRIMARY);
		ctx.waitTicks(2);
		shot("s7_scepter_bolt");
		ctx.getInput().releaseKey(Keys.PRIMARY);
		ctx.waitTicks(4);
		check("the scepter's bolt hurts", soon(40, () -> health() < golem));
		check("and costs nothing", overload() == 0);
		clearTargets();

		command("summon minecraft:husk 60.5 " + y + " -7.5 {Tags:[\"mine\"],NoAI:1b,PersistenceRequired:1b}");
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(4);
		ctx.getInput().holdKey(Keys.SECONDARY);
		ctx.waitTicks(3);
		shot("s8_mind_sway");
		ctx.getInput().releaseKey(Keys.SECONDARY);
		ctx.waitTicks(3);
		check("the monster obeys", soon(20, () -> test(p -> p.level().getEntities(EntityTypes.HUSK, e -> MindControl.obeys(e, p)).size() == 1)));
		check("it had its price (" + overload() + ")", overload() > 0);
		command("summon minecraft:husk 64.5 " + y + " -9.5 {Tags:[\"other\"],PersistenceRequired:1b,attributes:[{id:\"minecraft:movement_speed\",base:0.0}]}");
		command("data merge entity @e[type=husk,tag=mine,limit=1] {NoAI:0b}");
		float other = healthOf("other"), own = ownHealth();
		for (int i = 0; i < 200 && healthOf("other") >= other; i++) ctx.waitTicks(1);
		check("it attacks its own kind (" + healthOf("other") + " of " + other + ")", healthOf("other") < other);
		command("kill @e[type=husk,tag=other]");
		command("tp @e[type=husk,tag=mine] 60.5 " + y + " -2.5");
		ctx.waitTicks(60); // on purpose: long enough for it to turn on its master
		check("and never its master", ownHealth() >= own && test(p -> p.level().getEntities(EntityTypes.HUSK, e -> e.getTarget() == p).isEmpty()));
		server(p -> p.level().getEntities(EntityTypes.HUSK, e -> true).forEach(e -> MindControl.sway(e, p, 1)));
		ctx.waitTicks(80);
		check("a minute later it is a monster again", soon(100, () -> test(p -> p.level().getEntities(EntityTypes.HUSK, e -> e.getTarget() == p).size() == 1)));
		command("kill @e[type=husk]");
	}

	private void time() {
		hold(Phase2Items.TIME_STONE);
		view(CameraType.FIRST_PERSON, 180, 0);
		command("summon minecraft:husk 60.5 " + y + " -6.5 {PersistenceRequired:1b}");
		tap(Keys.SECONDARY, 6);
		double there = sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, e -> true).getFirst().getZ());
		ctx.waitTicks(25);
		double now = sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, e -> true).getFirst().getZ());
		check("the bare Time Stone stops time without a sorcerer", Math.abs(there - now) < 0.01);
		command("kill @e[type=husk]");
	}

	/** From one point of the bunker to another, as its drawing counts them. */
	private void look(Bunker bunker, double x, double y, double z, double atX, double atY, double atZ) {
		Vec3 from = bunker.at(x, y, z), to = bunker.at(atX, atY, atZ);
		command("tp @a " + from.x + " " + (from.y - 1.62) + " " + from.z + " facing " + to.x + " " + to.y + " " + to.z);
		ctx.waitTicks(10);
		settle();
	}

	private void base() {
		int y = this.y + 14; // the flat world is not deep enough
		server(p -> reset(p));
		command("gamemode creative @a");
		command("tp @a 320.5 " + (y + 9) + " 14.5 180 35");
		settle();
		server(p -> {
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		command("fill 286 " + (y - 1) + " -34 354 " + (y - 1) + " 34 minecraft:grass_block");
		command("place feature mcu:hydra_base 320 " + y + " 0");
		ctx.waitTicks(10);
		settle();
		Bunker bunker = sp.getServer().computeOnServer(s -> Bunker.near(s.overworld(), new BlockPos(320, y, 0)));
		look(bunker, 9, 8, 34, 0, 1, 6);
		shot("s9_hydra_blockhouse");
		AABB all = new AABB(290, y - 14, -30, 350, y + 16, 30);
		command("gamemode creative @a");
		ctx.waitTicks(30);
		check("five soldiers of HYDRA who stay", soon(60, () -> test(p -> p.level().getEntitiesOfClass(com.mcumod.phases.story.entity.HydraAgent.class, all, e -> !(e instanceof Baron) && e.isPersistenceRequired() && e.base() != null).size() == 5)));
		check("and Strucker, alone of his kind, who stays too", test(p -> p.level().getEntitiesOfClass(Baron.class, all, Baron::isPersistenceRequired).size() == 1));
		command("gamemode spectator @a");
		look(bunker, 6, -6, -8.6, -3, -7.5, -14);
		shot("s10_hydra_laboratory");
		look(bunker, -5.4, -8, 6, -8, -9, -2);
		shot("s11_hydra_cells");
		check("the scepter is in the chest, without the stone that was already found", test(p -> {
			for (BlockPos pos : java.util.List.of(bunker.chest())) {
				if (p.level().getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
					chest.unpackLootTable(p);
					return chest.countItem(Phase2Items.SCEPTER_EMPTY) == 1;
				}
			}
			return false;
		}));
		command("kill @e[type=!player]");
	}
}
