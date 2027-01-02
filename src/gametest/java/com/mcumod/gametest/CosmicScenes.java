package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.cosmic.CosmicPath;
import com.mcumod.phases.cosmic.CosmicRules;
import com.mcumod.phases.cosmic.LightEngineBlock;
import com.mcumod.phases.phase1.item.Costumes;
import com.mcumod.phases.phase3.space.Planet;
import com.mcumod.phases.phase3.space.Space;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** The path of the star: the engine that bursts, what it leaves, its two ways; and space, without a ship. */
final class CosmicScenes extends HydraFights {

	private CosmicScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		if ("space".equals(Played.part(""))) twice(ctx, CosmicScenes::new, CosmicScenes::space, null);
		else twice(ctx, CosmicScenes::new, CosmicScenes::path, null);
	}

	private void path() {
		engine();
		command("tp @a 60.5 " + y + " 0.5 180 0");
		settle();
		server(p -> dress(p, Costumes.COSMIC));
		check("a diadem of 1.15.4 comes back as gold", test(p -> {
			var saved = new net.minecraft.nbt.CompoundTag();
			saved.putString("id", "mcu:cosmic_helmet");
			saved.putInt("count", 1);
			return net.minecraft.world.item.ItemStack.CODEC.parse(p.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), saved).result()
					.filter(stack -> stack.is(net.minecraft.world.item.Items.GOLD_INGOT)).isPresent();
		}));
		blast();
		absorb();
		learn(null);
		dash();
		kindle();
		learn(CosmicPath.STAR);
		nova();
		learn(CosmicPath.DAWN);
		daybreak();
	}

	private void husk(double x, double z, String more) {
		command("summon minecraft:husk " + x + " " + y + " " + z + " {PersistenceRequired:1b,Rotation:[0f,0f],Health:140f,attributes:[{id:\"minecraft:max_health\",base:140},{id:\"minecraft:armor\",base:0}]" + more + "}");
	}

	private void none() {
		command("kill @e[type=minecraft:husk]");
		ctx.waitTicks(22);
	}

	private List<? extends Mob> husks(ServerPlayer p) {
		return p.level().getEntities(EntityTypes.HUSK, LivingEntity::isAlive);
	}

	private float lost() {
		return sp.getServer().computeOnServer(s -> (float) husks(s.getPlayerList().getPlayers().getFirst()).stream().mapToDouble(h -> 140 - h.getHealth()).sum());
	}

	private float energy() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(CosmicPath.ENERGY));
	}

	private float own() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getHealth());
	}

	private void energy(float much) {
		server(p -> {
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(CosmicPath.ENERGY, much));
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
			p.setHealth(p.getMaxHealth());
			p.getFoodData().setFoodLevel(10); // no health comes back by itself
		});
		ctx.waitTicks(2);
	}

	private void learn(String way) {
		server(p -> {
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.addXp(p, CosmicPath.PATH, 1_000_000);
			HeroProgress progress = HeroPowers.progress(p);
			if (way != null) progress = progress.buy(SkillTree.get(way));
			for (int pass = 0; pass < 6; pass++) for (SkillNode node : SkillTree.ofPath(CosmicPath.PATH)) if (node.branch() == null || node.branch().equals(way)) progress = progress.buy(node);
			p.setAttached(McuAttachments.HERO_PROGRESS, progress);
		});
		ctx.waitTicks(24);
	}

	private void engine() {
		command("tp @a 60.5 " + y + " 0.5 180 20");
		settle();
		BlockPos at = new BlockPos(60, y, -3);
		server(p -> {
			p.level().setBlockAndUpdate(at, LightEngineBlock.ENGINE.defaultBlockState());
			p.level().setBlockAndUpdate(at.west(), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState());
		});
		command("summon minecraft:husk 60.5 " + y + " -10.5 {PersistenceRequired:1b,NoAI:1b,Health:140f,attributes:[{id:\"minecraft:max_health\",base:140},{id:\"minecraft:armor\",base:0}]}");
		energy(0);
		view(CameraType.FIRST_PERSON, 180, 20);
		shot("a0_engine");
		float before = own();
		face(Vec3.atCenterOf(at));
		use();
		check("started by hand", soon(10, () -> test(p -> p.level().getBlockState(at).is(LightEngineBlock.ENGINE) && p.level().getBlockState(at).getValue(LightEngineBlock.HEAT) > 0)));
		FixedCamera.place(ctx, new Vec3(68.5, y + 3.5, 4.5), new Vec3(60.5, y + 1, -2), 70);
		ctx.waitTicks(50);
		shot("a1_heats");
		ctx.waitTicks(40);
		shot("a2_hot");
		check("nobody has it before it bursts", test(p -> !HeroPowers.has(p, CosmicPath.PATH)));
		check("it bursts", soon(60, () -> test(p -> p.level().getBlockState(at).isAir())));
		ctx.waitTicks(3);
		shot("a3_bursts");
		FixedCamera.leave(ctx);
		check("its light has stayed in them", soon(20, () -> test(p -> HeroPowers.has(p, CosmicPath.PATH))));
		check("it has hurt them badly, but not killed them (" + before + ", " + own() + ")", own() > 0 && before - own() > 12);
		check("no block is broken", test(p -> p.level().getBlockState(at.west()).is(net.minecraft.world.level.block.Blocks.GLASS) && p.level().getBlockState(at.below()).isSolid()));
		check("further away one is only scorched (" + lost() + ")", lost() > 1 && lost() <= CosmicRules.SCORCHES + 0.1);
		server(p -> p.level().removeBlock(at.west(), false));
		check("full of energy (" + energy() + ")", energy() > CosmicRules.FULL - 1);
		check("and the challenge is done", test(p -> p.getAdvancements().getOrStartProgress(p.level().getServer().getAdvancements().get(McuMod.id("cosmic"))).isDone()));
		none();
	}

	private void blast() {
		view(CameraType.THIRD_PERSON_FRONT, 180, 0);
		ctx.waitTicks(5);
		shot("b0_front");
		view(CameraType.FIRST_PERSON, 180, 3);
		husk(60.5, -14.5, ",NoAI:1b");
		ctx.waitTicks(4);
		energy(100);
		FixedCamera.place(ctx, new Vec3(66.5, y + 2.4, 3.6), new Vec3(60.5, y + 1.1, -5.5), 70);
		tap(Keys.PRIMARY, 2);
		shot("b1_blast");
		check("a ray strikes at once (" + lost() + ")", soon(10, () -> Math.abs(lost() - CosmicRules.BLAST) < 0.6));
		check("and costs energy (" + energy() + ")", energy() < 97);
		FixedCamera.leave(ctx);
		none();
	}

	private void absorb() {
		view(CameraType.FIRST_PERSON, 180, 0);
		energy(20);
		float life = own();
		ctx.getInput().holdKey(Keys.SECONDARY);
		ctx.waitTicks(5);
		server(p -> p.hurtServer(p.level(), p.damageSources().explosion(null, null), 8));
		check("a blast goes in (" + energy() + ")", soon(10, () -> energy() > 60) && own() == life);
		server(p -> p.setRemainingFireTicks(40));
		ctx.waitTicks(25);
		check("fire too", own() == life); // on purpose: nothing is to happen for as long as the fire lasts
		husk(63.5, 3.5, ",NoAI:1b");
		ctx.waitTicks(3);
		server(p -> {
			p.clearFire();
			p.damageCooldownTime = 0;
			p.hurtServer(p.level(), p.damageSources().mobAttack(husks(p).getFirst()), 6);
		});
		check("a fist still hurts", soon(10, () -> own() < life));
		ctx.getInput().releaseKey(Keys.SECONDARY);
		none();
		server(p -> p.hurtServer(p.level(), p.damageSources().explosion(null, null), 4));
		energy(20);
		server(p -> {
			p.damageCooldownTime = 0;
			p.hurtServer(p.level(), p.damageSources().explosion(null, null), 8);
		});
		check("without it a blast hurts", soon(10, () -> own() < life));
		view(CameraType.FIRST_PERSON, 180, 0); // the blows have pushed them
		husk(60.5, -6.5, ",NoAI:1b");
		energy(20);
		ctx.getInput().holdKey(Keys.SECONDARY);
		FixedCamera.place(ctx, new Vec3(65.5, y + 2.2, 1.6), new Vec3(60.5, y + 1.1, -3), 70);
		ctx.waitTicks(46);
		shot("b2_draws");
		FixedCamera.leave(ctx);
		ctx.getInput().releaseKey(Keys.SECONDARY);
		check("drawn from whoever they look at (" + lost() + ", " + energy() + ")", lost() > 4 && energy() > 50);
		none();
	}

	private void dash() {
		view(CameraType.FIRST_PERSON, 180, 0);
		husk(60.5, -5.5, ",NoAI:1b");
		ctx.waitTicks(3);
		energy(300);
		Vec3 from = ctx.computeOnClient(mc -> mc.player.position());
		tap(Keys.UTILITY, 2);
		check("they shoot forward", soon(30, () -> ctx.computeOnClient(mc -> mc.player.position()).distanceTo(from) > 9));
		check("through whoever is there (" + lost() + ")", lost() > 6);
		command("tp @a 60.5 " + y + " 0.5 180 0");
		none();
	}

	private void kindle() {
		energy(300);
		view(CameraType.THIRD_PERSON_FRONT, 180, 0);
		tap(Keys.ULTIMATE, 2);
		check("the star is out", soon(10, () -> test(CosmicPath::burns) && ctx.computeOnClient(mc -> CosmicPath.burns(mc.player))));
		ctx.waitTicks(20);
		shot("c0_star");
		float life = own();
		server(p -> p.hurtServer(p.level(), p.damageSources().lava(), 6));
		ctx.waitTicks(3);
		check("lava does nothing", own() == life); // on purpose: nothing is to happen
		husk(60.5, -8.5, ",NoAI:1b");
		energy(300);
		view(CameraType.FIRST_PERSON, 180, 3);
		tap(Keys.PRIMARY, 2);
		check("and the ray is stronger (" + lost() + ")", soon(10, () -> lost() > CosmicRules.BLAST * 1.5));
		check("it goes out by itself", soon(360, () -> test(p -> !CosmicPath.burns(p))));
		none();
	}

	private void nova() {
		for (int i = 0; i < 4; i++) husk(60.5 + 4 * Math.cos(i * 1.57), 0.5 + 4 * Math.sin(i * 1.57), ",NoAI:1b");
		energy(300);
		FixedCamera.place(ctx, new Vec3(70.5, y + 6, 10.5), new Vec3(60.5, y + 1, 0.5), 70);
		tap(Keys.SLOT_5, 3);
		shot("d0_nova");
		FixedCamera.leave(ctx);
		check("everybody around is struck (" + lost() + ")", soon(10, () -> lost() > 4 * CosmicRules.STRIKES));
		none();
	}

	private void daybreak() {
		energy(300);
		server(p -> p.setHealth(4));
		FixedCamera.place(ctx, new Vec3(70.5, y + 6, 10.5), new Vec3(60.5, y + 1, 0.5), 70);
		tap(Keys.SLOT_5, 5);
		shot("d1_daybreak");
		FixedCamera.leave(ctx);
		check("their light heals (" + own() + ")", soon(10, () -> own() >= 4 + CosmicRules.HEALS));
	}

	// ------------------------------------------------------------------------------------------------ space

	private Vec3 at() {
		return ctx.computeOnClient(mc -> mc.player.position());
	}

	private void space() {
		server(p -> {
			HeroPowers.grantPath(p, CosmicPath.PATH);
			dress(p, Costumes.COSMIC);
		});
		learn(null);
		command("execute in " + Space.KEY.identifier() + " run tp @a -150.5 90 -480.5");
		check("out there", soon(200, () -> ctx.computeOnClient(mc -> mc.level != null && Space.isSpace(mc.level))));
		server(p -> {
			p.getAbilities().mayfly = true;
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		energy(300);
		float life = own();
		int air = ctx.computeOnClient(mc -> mc.player.getAirSupply());
		ctx.waitTicks(220); // on purpose: longer than a breath lasts
		check("they need no air there", own() >= life && ctx.computeOnClient(mc -> mc.player.getAirSupply()) >= air);
		check("and still fly", test(p -> p.getAbilities().flying));
		check("starlight fills them in space (" + energy() + ")", energy() > 250);
		Planet goal = Planet.VORMIR;
		Vec3 from = at();
		float yaw = (float) Math.toDegrees(Math.atan2(-(goal.x - from.x), goal.z - from.z));
		ctx.runOnClient(mc -> {
			mc.player.setYRot(yaw);
			mc.player.setXRot(0);
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		ctx.waitTicks(5);
		shot("e0_space");
		ctx.getInput().holdKey(o -> o.keyUp);
		ctx.waitTicks(30); // on purpose: without the sprint nothing happens
		check("without sprinting they only fly", at().distanceTo(from) < 200);
		float before = energy();
		ctx.getInput().holdKey(o -> o.keySprint);
		check("at the speed of light (" + from + ")", soon(80, () -> at().distanceTo(from) > 900));
		ctx.getInput().releaseKey(o -> o.keySprint);
		ctx.getInput().releaseKey(o -> o.keyUp);
		ctx.waitTicks(4);
		shot("e1_out");
		check("before that planet (" + at() + ")", Math.hypot(at().x - goal.x, at().z - goal.z) < 800);
		check("it took energy (" + before + ", " + energy() + ")", energy() < before);
		check("alive, and flying", test(p -> p.isAlive() && p.getAbilities().flying));
	}
}
