package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.falcon.Falcon;
import com.mcumod.phases.falcon.FalconFlight;
import com.mcumod.phases.falcon.FalconItems;
import com.mcumod.phases.falcon.FalconPlans;
import com.mcumod.phases.falcon.GlideRules;
import com.mcumod.phases.falcon.RedwingPowers;
import com.mcumod.phases.octopus.OctopusItems;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.stark.StarkItems;
import com.mcumod.phases.story.entity.EnergyBolt;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The Falcon as it is played: plans, wings, flight, pistols, drone, by the real keys. */
final class FalconScenes extends HeroScenes {

	private static final double X = 0.5, Z = 0.5;
	private static final String STAYS = "PersistenceRequired:1b,Silent:1b,IsBaby:0b,NoAI:1b,Health:100f,attributes:[{id:\"minecraft:max_health\",base:100},{id:\"minecraft:armor\",base:0}]";

	private FalconScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx, String part) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			FalconScenes scenes = new FalconScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
			scenes.begin();
			switch (part) {
				case "film" -> scenes.film();
				case "powers" -> scenes.powers();
				default -> scenes.flight();
			}
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	private void begin() {
		for (String rule : new String[]{"spawn_mobs", "advance_time", "advance_weather", "natural_health_regeneration"}) command("gamerule " + rule + " false");
		command("difficulty normal");
		command("time set noon");
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
		});
		home(180, 0);
	}

	// ------------------------------------------------------------------------------------------------ plans, wings, flight

	private void flight() {
		plans();
		check("no path to begin with", test(p -> !HeroPowers.has(p, Falcon.PATH)));
		wear();
		check("wearing the wings opens the path", test(p -> HeroPowers.has(p, Falcon.PATH)) && does(ActionSlot.PRIMARY, "falcon_guns") && does(ActionSlot.SLOT_6, ""));
		check("the hud has their reserve", until(40, () -> ctx.computeOnClient(mc -> mc.player.getAttachedOrCreate(McuAttachments.RESOURCES).isEnabled(Falcon.RESERVE))));
		around("a_folded_back", 180, 12, 3.2, 1.1);
		around("aa_folded_side", 90, 8, 3.2, 1.1);

		home(180, 0);
		double ground = playerY();
		open();
		check("jumping twice opens them, for the server too", until(20, () -> glides() && test(FalconFlight::glides)));
		check("and lifts one off the ground (" + (playerY() - ground) + ")", until(20, () -> playerY() > ground + 4));
		check("it costs a little of the reserve (" + reserve() + ")", until(20, () -> reserve() < 98 && reserve() > 92));
		ctx.runOnClient(mc -> mc.player.setXRot(-35));
		ctx.getInput().holdKey(o -> o.keySprint);
		check("the engines take one up", until(160, () -> playerY() > ground + 45));
		ctx.runOnClient(mc -> mc.player.setXRot(0));
		check("at full speed they are over a sprint of the Mark 85 (" + pace() + ")", until(80, () -> pace() > HoverFlight.full(0.092f)) && pace() < GlideRules.FASTEST + 0.05);
		beside("b_flight", 2.6, 1.4, -3.4);
		beside("ba_flight_below", 1.2, -2.6, 3.2);
		beside("bb_flight_front", -0.8, 0.6, -5.5);
		double at = playerZ();
		ctx.waitTicks(20); // on purpose: a second of it
		check("nobody is pulled back (" + Math.abs(playerZ() - at) + " in a second)", Math.abs(playerZ() - at) > 34);
		check("the server knows the engines are on", test(FalconFlight::isPushed));
		float before = reserve();
		ctx.waitTicks(80); // on purpose: four seconds of it
		check("they burn an eighth a tick (" + (before - reserve()) + " in 80)", before - reserve() > 8 && before - reserve() < 13);

		ctx.runOnClient(mc -> mc.player.setYRot(-90));
		check("a right angle takes less than half a second", until(10, () -> ctx.computeOnClient(mc -> mc.player.getDeltaMovement().normalize().x > 0.97)));
		ctx.runOnClient(mc -> mc.player.setXRot(60));
		check("a dive is faster still (" + total() + ")", until(30, () -> total() > GlideRules.PUSHED + 0.2) || total() > GlideRules.PUSHED + 0.2);
		ctx.runOnClient(mc -> mc.player.setXRot(-20));
		server(p -> reserve(p, 0.5f));
		check("empty, they push no more and still carry", until(60, () -> !ctx.computeOnClient(mc -> FalconFlight.isPushed(mc.player))) && glides());
		check("and one is told", until(40, () -> said("empty")));
		ctx.getInput().releaseKey(o -> o.keySprint);
		ctx.runOnClient(mc -> mc.player.setXRot(0));
		double high = playerY();
		ctx.getInput().holdKey(o -> o.keyShift);
		check("crouching brakes (" + total() + ")", until(60, () -> total() < 0.6));
		ctx.getInput().releaseKey(o -> o.keyShift);
		check("and nobody hovers", until(100, () -> playerY() < high - 5));
		float health = life();
		ctx.getInput().holdKeyFor(o -> o.keyJump, 2);
		check("one more jump folds them", until(20, () -> !glides() && test(p -> !FalconFlight.glides(p))));
		ctx.waitTicks(12);
		ctx.getInput().holdKeyFor(o -> o.keyJump, 2);
		check("and one opens them again, falling", until(20, this::glides));
		ctx.runOnClient(mc -> mc.player.setXRot(25));
		check("down to the ground", until(1200, () -> test(Entity::onGround)));
		check("without a scratch (" + life() + " of " + health + ")", until(20, () -> !glides()) && life() == health);
		check("the ground fills them up", until(260, () -> reserve() >= 100));

		walls();
		conflicts();
	}

	/** Without the plans the workbench gives nothing. */
	private void plans() {
		check("without the plans, nothing comes out of the workbench", made().isEmpty());
		check("and one is told", until(20, () -> said("plans")));
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(FalconItems.PLANS)));
		ctx.waitTicks(3);
		tap(ctx.computeOnClient(mc -> mc.options.keyUse), 6);
		check("reading them is enough", until(40, () -> test(FalconPlans::knows)) && said("learnt"));
		check("they are still there", test(p -> p.getMainHandItem().is(FalconItems.PLANS)));
		check("then the wings can be made", made().is(FalconItems.WINGS));
		int chests = sp.getServer().computeOnServer(s -> {
			var table = s.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, McuMod.id("chests/hydra_base")));
			var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(s.overworld()).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.ZERO)
					.create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
			int with = 0;
			for (int i = 0; i < 20; i++) if (table.getRandomItems(params).stream().anyMatch(one -> one.is(FalconItems.PLANS))) with++;
			return with;
		});
		check("every chest of a HYDRA base has them (" + chests + " of 20)", chests == 20);
	}

	private ItemStack made() {
		return sp.getServer().computeOnServer(s -> {
			var p = s.getPlayerList().getPlayers().getFirst();
			CraftingMenu menu = new CraftingMenu(1, p.getInventory(), ContainerLevelAccess.create(p.level(), p.blockPosition()));
			Item t = Phase1Items.TITANIUM_INGOT, e = Phase1Items.REPULSOR_EMITTER;
			Item[] grid = {t, t, t, e, OctopusItems.HARNESS, e, t, StarkItems.ADVANCED_CIRCUIT, t};
			for (int i = 0; i < 9; i++) menu.getSlot(i + 1).set(new ItemStack(grid[i]));
			ItemStack out = menu.getSlot(0).getItem().copy();
			for (int i = 0; i < 9; i++) menu.getSlot(i + 1).set(ItemStack.EMPTY);
			return out;
		});
	}

	/** Straight into a wall, at full speed. */
	private void walls() {
		server(p -> {
			for (int x = -6; x <= 6; x++) for (int up = 0; up < 24; up++) p.level().setBlock(new BlockPos(x, y + up, -60), Blocks.STONE.defaultBlockState(), 2);
			p.setHealth(p.getMaxHealth());
		});
		home(180, -20);
		float health = life();
		open();
		ctx.getInput().holdKey(o -> o.keySprint);
		until(20, () -> playerY() > y + 6);
		ctx.runOnClient(mc -> mc.player.setXRot(0));
		check("a wall stops them", until(400, () -> playerZ() < -57.5));
		ctx.getInput().releaseKey(o -> o.keySprint);
		check("down along it", until(300, () -> test(Entity::onGround)));
		check("and does not hurt (" + life() + ")", life() == health);
		server(p -> {
			for (int x = -6; x <= 6; x++) for (int up = 0; up < 24; up++) p.level().setBlock(new BlockPos(x, y + up, -60), Blocks.AIR.defaultBlockState(), 2);
		});
	}

	private void conflicts() {
		home(180, 0);
		server(p -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA)));
		check("an elytra leaves them no room", until(20, () -> test(p -> !FalconFlight.wears(p))));
		server(p -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY));
		check("taken off, there is", until(20, () -> test(FalconFlight::wears)));
		server(p -> Gear.set(p, GearSlot.BACK, ItemStack.EMPTY));
		ctx.waitTicks(4);
		tap(Keys.PRIMARY, 3);
		check("off, the keys say so", until(20, () -> said("off")));
		open();
		ctx.waitTicks(10); // on purpose: nothing may happen
		check("and nobody flies", !glides());
		server(p -> {
			p.setAttached(McuAttachments.HERO_PROFILE, com.mcumod.core.attachment.HeroProfile.NONE);
			HeroPowers.grantPath(p, "hulk");
			Gear.set(p, GearSlot.BACK, new ItemStack(FalconItems.WINGS));
		});
		ctx.waitTicks(20); // on purpose: nothing may happen
		check("the Hulk has no use for them", test(p -> !HeroPowers.has(p, Falcon.PATH)));
	}

	// ------------------------------------------------------------------------------------------------ pistols, drone, shield, branches

	private void powers() {
		wear();
		learn(node -> node.branch() == null);
		check("every key has something to do", does(ActionSlot.PRIMARY, "falcon_guns") && does(ActionSlot.SECONDARY, "redwing") && does(ActionSlot.SLOT_6, "wing_shield"));
		guns();
		shield();
		drone();
		winger();
		pilot();
	}

	private void guns() {
		home(180, 4);
		husk(X, -9);
		ctx.getInput().holdKey(Keys.PRIMARY);
		ctx.waitTicks(12);
		around("c_guns", 30, 10, 3.4, 1.2);
		check("the pistols hurt for as long as the key is held (" + hurt() + ")", until(60, () -> hurt() > 15));
		ctx.getInput().releaseKey(Keys.PRIMARY);
		view(CameraType.FIRST_PERSON, 180, 0);
		command("tp @a " + X + " " + y + " " + Z + " 180 4");
		ctx.waitTicks(10);
		ctx.getInput().holdKey(Keys.PRIMARY);
		ctx.waitTicks(8);
		shot("ca_guns_first_person");
		ctx.getInput().releaseKey(Keys.PRIMARY);
		ctx.waitTicks(10);

		// The same in the air, in a pass over them.
		husk(X, -60);
		home(180, -25);
		open();
		until(30, () -> playerY() > y + 6);
		ctx.getInput().holdKey(o -> o.keySprint);
		ctx.runOnClient(mc -> aim(mc, new Vec3(X, y + 1, -60)));
		ctx.getInput().holdKey(Keys.PRIMARY);
		check("in flight too (" + hurt() + ")", until(60, () -> {
			ctx.runOnClient(mc -> aim(mc, new Vec3(X, y + 1, -60)));
			return hurt() > 3;
		}) && glides());
		beside("cb_guns_in_flight", 2.4, 1.2, -3);
		ctx.getInput().releaseKey(Keys.PRIMARY);
		ctx.getInput().releaseKey(o -> o.keySprint);
	}

	private void shield() {
		home(180, 0);
		heal();
		float health = life();
		check("a shot hurts without the wings in front", shoot(-8) && until(20, () -> life() < health));
		heal();
		ctx.waitTicks(15);
		ctx.getInput().holdKey(Reserve.key(ctx, ActionSlot.SLOT_6));
		ctx.waitTicks(10);
		around("d_shield_front", 15, 8, 3.4, 1.1);
		around("da_shield_side", 80, 10, 3.4, 1.1);
		shoot(-8);
		ctx.waitTicks(15); // on purpose: nothing may happen
		check("behind the wings it does not (" + life() + ")", life() == health);
		shoot(8);
		check("from behind it does", until(20, () -> life() < health));
		heal();
		ctx.waitTicks(15);
		server(p -> p.hurtServer(p.level(), p.damageSources().mobAttack(golemOf(p)), 4));
		check("a blow gets through", until(10, () -> life() < health));
		ctx.getInput().releaseKey(Reserve.last(ActionSlot.SLOT_6));
		check("let go, they fold again", until(20, () -> test(p -> !com.mcumod.phases.falcon.WingShield.isUp(p))));
		heal();
	}

	private LivingEntity golemOf(Player p) {
		LivingEntity one = EntityTypes.HUSK.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		one.snapTo(p.getX(), p.getY(), p.getZ() - 1.5);
		return one;
	}

	private boolean shoot(double z) {
		server(p -> {
			LivingEntity one = golemOf(p);
			EnergyBolt.fire(p.level(), one, new Vec3(X, y + 1.2, Z + z), new Vec3(X, y + 1.2, Z), 1.5, 5, 0, EnergyBolt.TESSERACT);
		});
		return true;
	}

	private void drone() {
		home(180, 2);
		husk(X, -14);
		tap(Keys.SECONDARY, 4);
		check("Redwing goes out", until(20, () -> drones() == 1));
		check("and marks whoever is there", until(80, () -> test(p -> first(p).hasEffect(MobEffects.GLOWING))));
		check("and shoots (" + hurt() + ")", until(120, () -> hurt() > 2));
		ctx.runOnClient(mc -> {
			Vec3 at = RedwingPowers.of(mc.player).getFirst().position();
			FixedCamera.put(mc, at.add(1.4, 0.9, 1.8), at.add(0, 0.1, 0), 50);
		});
		ctx.waitTicks(1);
		shot("e_redwing");
		FixedCamera.leave(ctx);
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		tap(Keys.SECONDARY, 4);
		check("again, it comes back", until(120, () -> drones() == 0));
	}

	private void winger() {
		learn(node -> node.branch() == null || node.branch().equals(Falcon.WINGER));
		check("the winger has a dive", does(ActionSlot.ULTIMATE, "wing_ram"));
		home(180, 0);
		tap(Keys.ULTIMATE, 4);
		check("only in flight", until(20, () -> said("ground")));
		husk(X, -30);
		home(180, -30);
		open();
		until(40, () -> playerY() > y + 5);
		ctx.runOnClient(mc -> aim(mc, new Vec3(X, y + 1.2, -30)));
		ctx.waitTicks(4);
		ctx.runOnClient(mc -> aim(mc, new Vec3(X, y + 1.2, -30)));
		tap(Keys.ULTIMATE, 2);
		check("the dive goes through them (" + hurt() + ")", until(40, () -> hurt() >= 10));

		home(180, -30);
		open();
		ctx.getInput().holdKey(o -> o.keySprint);
		until(80, () -> playerY() > y + 25);
		ctx.runOnClient(mc -> mc.player.setXRot(0));
		until(60, () -> pace() > 1.9);
		ctx.getInput().holdKey(o -> o.keyShift);
		ctx.runOnClient(mc -> mc.player.setYRot(0));
		check("round on a wing tip in a quarter of a second", until(6, () -> ctx.computeOnClient(mc -> mc.player.getDeltaMovement().z > 1.6)));
		ctx.getInput().releaseKey(o -> o.keyShift);
		ctx.getInput().releaseKey(o -> o.keySprint);
		until(600, () -> test(Entity::onGround));
	}

	private void pilot() {
		learn(node -> node.branch() == null || node.branch().equals(Falcon.PILOT));
		check("the pilot jams", does(ActionSlot.ULTIMATE, "redwing_jam"));
		home(180, 18); // near enough for what they do around them
		clear();
		tap(Keys.ULTIMATE, 4);
		check("not without a drone", until(20, () -> said("no_drone")));
		server(p -> p.setHealth(8));
		tap(Keys.SECONDARY, 4);
		check("two of them go out", until(20, () -> drones() == 2));
		check("they heal", until(160, () -> life() > 8));
		command("summon mcu:hydra_rifleman " + X + " " + y + " -9 {NoAI:1b,PersistenceRequired:1b}");
		ctx.waitTicks(5);
		tap(Keys.ULTIMATE, 6);
		boolean silent = sp.getServer().computeOnServer(s -> {
			var agent = s.overworld().getEntitiesOfClass(com.mcumod.phases.story.entity.Trooper.class, new net.minecraft.world.phys.AABB(new BlockPos(0, y, -9)).inflate(8)).getFirst();
			return EnergyBolt.fire(s.overworld(), agent, agent.getEyePosition(), agent.getEyePosition().add(0, 0, 5), 1, 1, 0, EnergyBolt.TESSERACT).tickCount == 0
					&& s.overworld().getEntities(com.mcumod.phases.story.entity.StoryEntities.ENERGY_BOLT, one -> one.getOwner() == agent).isEmpty();
		});
		check("and their guns do not answer", silent);
		shot("f_jam");
	}

	// ------------------------------------------------------------------------------------------------ for the notes

	private void film() {
		wear();
		learn(node -> node.branch() == null || node.branch().equals(Falcon.WINGER));
		server(p -> {
			for (int z = -20; z > -300; z -= 20) for (int side : new int[]{-9, 9}) for (int up = 0; up < 14; up++)
				p.level().setBlock(new BlockPos(side, y + up, z), (up == 13 ? Blocks.SEA_LANTERN : up % 4 == 0 ? Blocks.STONE_BRICKS : Blocks.QUARTZ_BLOCK).defaultBlockState(), 2);
		});
		home(180, -12);
		ctx.waitTicks(20);
		Film film = Film.start(ctx, "falcon").roll(12);
		ctx.getInput().holdKeyFor(o -> o.keyJump, 2);
		film.roll(8);
		ctx.getInput().holdKeyFor(o -> o.keyJump, 2);
		ctx.getInput().holdKey(o -> o.keySprint);
		film.roll(12);
		for (int i = 0; i < 110; i++) {
			int step = i;
			ctx.runOnClient(mc -> {
				mc.player.setYRot(180 + (float) (Math.sin(step * 0.085) * 26));
				mc.player.setXRot((float) (Math.max(-12, Math.min(20, (mc.player.getY() - y - 8) * 3)) + Math.sin(step * 0.06) * 6));
			});
			film.roll(1);
		}
		check("filmed in flight", glides());
		ctx.getInput().releaseKey(o -> o.keySprint);
		film.stop();
	}

	// ------------------------------------------------------------------------------------------------ tools

	private void wear() {
		server(p -> {
			Gear.set(p, GearSlot.BACK, new ItemStack(FalconItems.WINGS));
			fill(p);
		});
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		check("the wings are on", until(20, () -> test(FalconFlight::wears) && ctx.computeOnClient(mc -> FalconFlight.wears(mc.player))));
	}

	private void learn(Predicate<SkillNode> which) {
		server(p -> {
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.addXp(p, Falcon.PATH, 1_000_000);
			var progress = HeroPowers.progress(p);
			for (int pass = 0; pass < 4; pass++) for (SkillNode node : SkillTree.ofPath(Falcon.PATH)) if (which.test(node)) progress = progress.buy(node);
			p.setAttached(McuAttachments.HERO_PROGRESS, progress);
		});
		ctx.waitTicks(2);
	}

	/** Back to the middle, full, and everything ready again. */
	private void home(float yaw, float pitch) {
		view(CameraType.THIRD_PERSON_BACK, yaw, pitch);
		command("tp @a " + X + " " + y + " " + Z + " " + yaw + " " + pitch);
		server(p -> {
			fill(p);
			if (FalconFlight.wears(p)) reserve(p, 100);
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
		});
		until(40, () -> test(Entity::onGround) && !glides());
		ctx.waitTicks(10);
	}

	/** Jumps, then jumps again in the air; once more when a slow machine was already back on the ground by then. */
	private void open() {
		for (int i = 0; i < 5; i++) {
			until(40, () -> ctx.computeOnClient(mc -> mc.player.onGround()));
			ctx.getInput().holdKeyFor(o -> o.keyJump, 2);
			until(10, () -> ctx.computeOnClient(mc -> !mc.player.onGround()));
			ctx.waitTicks(3); // on purpose: between two jumps
			ctx.getInput().holdKeyFor(o -> o.keyJump, 2);
			if (until(6, this::glides)) return;
		}
	}

	private boolean glides() {
		return ctx.computeOnClient(mc -> FalconFlight.glides(mc.player));
	}

	private double pace() {
		return ctx.computeOnClient(mc -> mc.player.getDeltaMovement().horizontalDistance());
	}

	private double total() {
		return ctx.computeOnClient(mc -> mc.player.getDeltaMovement().length());
	}

	private float reserve() {
		return sp.getServer().computeOnServer(s -> FalconFlight.reserve(s.getPlayerList().getPlayers().getFirst()));
	}

	private static void reserve(net.minecraft.server.level.ServerPlayer p, float much) {
		p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(Falcon.RESERVE, much));
	}

	private float life() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getHealth());
	}

	private void heal() {
		server(p -> {
			p.setHealth(p.getMaxHealth());
			p.damageCooldownTime = 0;
		});
	}

	private boolean does(ActionSlot slot, String ability) {
		return test(p -> Reserve.now(p, slot).equals(ability));
	}

	private boolean said(String what) {
		return ctx.computeOnClient(mc -> {
			try {
				var field = net.minecraft.client.gui.Hud.class.getDeclaredField("overlayMessageString");
				field.setAccessible(true);
				return field.get(mc.gui.hud) instanceof net.minecraft.network.chat.Component line && line.getString().equals(net.minecraft.network.chat.Component.translatable("message.mcu.falcon." + what).getString());
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private void clear() {
		sp.getServer().runOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, e -> true).forEach(Entity::discard));
	}

	private void husk(double x, double z) {
		clear();
		command("summon minecraft:husk " + x + " " + y + " " + z + " {" + STAYS + "}");
		ctx.waitTicks(4);
	}

	private static LivingEntity first(Player p) {
		return (LivingEntity) ((net.minecraft.server.level.ServerLevel) p.level()).getEntities(EntityTypes.HUSK, e -> true).getFirst();
	}

	private float hurt() {
		return sp.getServer().computeOnServer(s -> {
			List<? extends LivingEntity> all = s.overworld().getEntities(EntityTypes.HUSK, e -> true);
			return all.isEmpty() ? 100f : 100f - all.getFirst().getHealth();
		});
	}

	private int drones() {
		return sp.getServer().computeOnServer(s -> RedwingPowers.of(s.getPlayerList().getPlayers().getFirst()).size());
	}

	private static void aim(net.minecraft.client.Minecraft mc, Vec3 at) {
		Vec3 way = at.subtract(mc.player.getEyePosition());
		mc.player.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
		mc.player.setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
	}

	private void around(String name, double yaw, double pitch, double far, double up) {
		Vec3 at = ctx.computeOnClient(mc -> mc.player.position()).add(0, up, 0);
		double a = Math.toRadians(yaw), b = Math.toRadians(pitch);
		FixedCamera.follow(ctx, at.add(-Math.sin(a) * Math.cos(b) * far, Math.sin(b) * far, -Math.cos(a) * Math.cos(b) * far), at, 60);
		ctx.waitTicks(3);
		shot(name);
		FixedCamera.leave(ctx);
	}

	/** Where they will be when the picture is drawn. */
	private void beside(String name, double x, double up, double z) {
		for (int i = 0; i < 3; i++) {
			ctx.runOnClient(mc -> {
				Vec3 middle = mc.player.position().add(mc.player.getDeltaMovement()).add(0, 0.3, 0);
				FixedCamera.put(mc, middle.add(x, up, z), middle, 60);
			});
			if (i < 2) ctx.waitTicks(1);
		}
		shot(name);
		FixedCamera.leave(ctx);
	}
}
