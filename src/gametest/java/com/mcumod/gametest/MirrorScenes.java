package com.mcumod.gametest;

import com.mcumod.client.render.loki.FaceView;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.dimension.Ghosts;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.dormammu.entity.DormammuEntities;
import com.mcumod.phases.dormammu.entity.Kaecilius;
import com.mcumod.phases.loki.Face;
import com.mcumod.phases.loki.LokiAttachments;
import com.mcumod.phases.loki.LokiPath;
import com.mcumod.phases.loki.WalkingDouble;
import com.mcumod.phases.phase2.ability.MysticTactics;
import com.mcumod.phases.phase2.ability.PortalPlaces;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.item.StoryItems;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnifferEggBlock;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/** Nobody lives in the Mirror Dimension: neither the people of a copied base, nor what is born in the dark; and what one brings or makes there does. */
final class MirrorScenes extends HydraFights {

	private static final int TOWER = 300;
	private static final String SPAWNER = "minecraft:spawner{Delay:20s,MinSpawnDelay:20s,MaxSpawnDelay:40s,SpawnData:{entity:{id:\"minecraft:wandering_trader\"}}}";
	/** What stands in front of the tower, and what is put beside it on the other side. */
	private final BlockPos spawner = new BlockPos(TOWER, high, 26), stone = spawner.east(4), egg = spawner.east(6), spawn = spawner.east(8);

	private MirrorScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		if ("living".equals(Played.part(""))) twice(ctx, MirrorScenes::new, MirrorScenes::living, MirrorScenes::stillThere);
		else twice(ctx, MirrorScenes::new, MirrorScenes::first, MirrorScenes::again);
	}

	// ------------------------------------------------------------------------------------------------ tools

	private void there(double x, double y, double z) {
		command("execute in mcu:mirror_world run tp @a " + x + " " + y + " " + z);
		ctx.waitTicks(3);
	}

	private void mirrored(java.util.function.Consumer<ServerLevel> what) {
		sp.getServer().runOnServer(s -> what.accept(s.getLevel(MirrorDimension.KEY)));
	}

	private int mirrored(EntityType<?> type) {
		return sp.getServer().computeOnServer(s -> s.getLevel(MirrorDimension.KEY).getEntities(type, Entity::isAlive).size());
	}

	private static List<? extends Mob> creatures(ServerLevel level) {
		return level.getEntities(EntityTypeTest.forClass(Mob.class), Entity::isAlive);
	}

	/** Everybody who was there at one moment or another. */
	private TreeSet<String> watch(int ticks) {
		TreeSet<String> all = new TreeSet<>();
		for (int i = 0; i < ticks; i += 5) {
			mirrored(level -> creatures(level).forEach(one -> all.add(EntityType.getKey(one.getType()).toString())));
			ctx.waitTicks(5);
		}
		return all;
	}

	private String overlay() {
		return ctx.computeOnClient(mc -> read(Hud.class, "overlayMessageString", mc.gui.hud) instanceof Component said ? said.getString() : "");
	}

	private int bars() {
		return ctx.computeOnClient(mc -> ((Map<?, ?>) read(BossHealthOverlay.class, "events", mc.gui.hud.getBossOverlay())).size());
	}

	private static Object read(Class<?> type, String name, Object of) {
		try {
			var field = type.getDeclaredField(name);
			field.setAccessible(true);
			return field.get(of);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** One who stands still, and whom the game would not take away by itself. */
	private <T extends Mob> T plant(ServerLevel level, EntityType<T> type, double x, double z) {
		T one = type.create(level, EntitySpawnReason.COMMAND);
		one.snapTo(x, y, z, 0, 0);
		one.setNoAi(true);
		one.setPersistenceRequired();
		level.addFreshEntity(one);
		return one;
	}

	// ------------------------------------------------------------------------------------------------ nobody

	private void first() {
		build("glass_tower", TOWER);
		server(this::reset);
		command("effect give @a minecraft:resistance infinite 4 true");
		command("effect give @a minecraft:saturation infinite 0 true");
		// Far from the tower and from where one will stand, without a light.
		command("fill 285 " + (high - 1) + " 40 315 " + (high + 5) + " 70 minecraft:stone hollow");
		command("setblock " + at(spawner) + " " + SPAWNER);
		command("setblock " + at(stone) + " minecraft:infested_stone");
		command("setblock " + at(egg) + " minecraft:sniffer_egg[hatch=2]");
		command("setblock " + at(spawn.below()) + " minecraft:water");
		command("setblock " + at(spawn) + " minecraft:frogspawn");
		for (int i : new int[]{10, 12}) command("setblock " + at(spawner.east(i)) + " mcu:arc_generator[facing=south,reactor=4]");
		command("time set midnight");
		command("gamerule spawn_mobs true");
		// That rule alone is not looked at for monsters until this one changes.
		command("gamerule spawn_monsters false");
		command("gamerule spawn_monsters true");
		check("in the real world the night brings some", within(1200, p -> creatures(p.level()).stream().anyMatch(e -> e instanceof Enemy && !(e instanceof Trooper))));

		server(MirrorDimension::enter);
		there(TOWER + 0.5, high + Post.TERRACE, 4.5);
		settle();
		command("gamemode survival @a");
		check("the tower is there with its machine", test(p -> MirrorDimension.isMirror(p.level()) && p.level().getBlockEntity(machine()) instanceof TransmitterBlockEntity radio && radio.post() == Post.GLASS_TOWER));
		TreeSet<String> seen = watch(500);
		check("nobody holds it, no master waits on its terrace, and the dark brings nobody " + seen, seen.isEmpty());
		check("nor is there a bar of one (" + bars() + ")", bars() == 0);
		check("the place does not count as found", test(p -> Stories.progress(p).deed("reach:mcu:glass_tower") == 0));
		shot("m01_terrace");
		there(machine().getX() + 0.5, machine().getY(), machine().getZ() + 2.5);
		face(Vec3.atCenterOf(machine()));
		use();
		String said = overlay();
		check("its console says what it is (" + said + ")", said.equals(ctx.computeOnClient(mc -> Component.translatable("message.mcu.only_a_reflection").getString())));

		there(TOWER + 0.5, high, 22.5);
		seen = watch(300);
		check("nor at its foot, beside a spawner " + seen, seen.isEmpty());
		reactors();
		machines();
		kaecilius();
		command("execute as @a run mcu return");
		command("gamerule spawn_mobs false");
		company();
		pale();
		old();
	}

	private static String at(BlockPos pos) {
		return pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}

	private BlockPos machine() {
		return new BlockPos(TOWER, high, 0).offset(Post.GLASS_TOWER.at);
	}

	// ------------------------------------------------------------------------------------------------ what is made there

	/** The stone breaks, the eggs hatch. */
	private void open(BlockPos stone, BlockPos egg, BlockPos spawn) {
		mirrored(level -> {
			level.destroyBlock(stone, true);
			for (BlockPos one : List.of(egg, spawn)) level.getBlockState(one).tick(level, one, level.getRandom());
		});
	}

	/** A reactor is a part of its block, and the mirror copies blocks. */
	private void reactors() {
		BlockPos used = spawner.east(10), broken = spawner.east(12), real = spawner.east(14);
		there(used.getX() + 1.5, high, used.getZ() + 2.5);
		server(p -> {
			p.getInventory().clearContent();
			p.setShiftKeyDown(true);
			p.gameMode.useItemOn(p, p.level(), ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(used), net.minecraft.core.Direction.SOUTH, used, false));
			p.setShiftKeyDown(false);
			p.level().destroyBlock(broken, true);
		});
		check("a reflected reactor cannot be taken", test(p -> com.mcumod.phases.stark.ReactorBay.reactor(p.level().getBlockState(used)) != null && p.getInventory().isEmpty()));
		check("nor does it fall out of its machine", reactorsThere() == 0);
		server(p -> {
			p.level().setBlockAndUpdate(real, com.mcumod.phases.stark.StarkBlocks.GENERATOR.defaultBlockState().setValue(com.mcumod.phases.stark.ArcGeneratorBlock.REACTOR, 4));
			p.level().destroyBlock(real, true);
		});
		check("one that was brought there does", reactorsThere() == 1);
		command("execute in " + MirrorDimension.KEY.identifier() + " run kill @e[type=item]");
	}

	private int reactorsThere() {
		return sp.getServer().computeOnServer(s -> s.getLevel(MirrorDimension.KEY).getEntities(EntityTypes.ITEM, e -> e.getItem().is(com.mcumod.phases.phase1.item.Phase1Items.ARC_REACTOR_NANOTECH)).size());
	}

	private void machines() {
		check("stone and eggs are there", sp.getServer().computeOnServer(s -> {
			ServerLevel level = s.getLevel(MirrorDimension.KEY);
			return level.getBlockState(stone).is(Blocks.INFESTED_STONE) && level.getBlockState(egg).getValue(SnifferEggBlock.HATCH) == 2 && level.getBlockState(spawn).is(Blocks.FROGSPAWN);
		}));
		open(stone, egg, spawn);
		check("nobody comes out of a reflection " + watch(5), sp.getServer().computeOnServer(s -> creatures(s.getLevel(MirrorDimension.KEY)).isEmpty()));

		int west = -20;
		mirrored(level -> {
			level.setBlockAndUpdate(stone.east(west), Blocks.INFESTED_STONE.defaultBlockState());
			level.setBlockAndUpdate(egg.east(west), Blocks.SNIFFER_EGG.defaultBlockState().setValue(SnifferEggBlock.HATCH, 2));
			level.setBlockAndUpdate(spawn.east(west).below(), Blocks.WATER.defaultBlockState());
			level.setBlockAndUpdate(spawn.east(west), Blocks.FROGSPAWN.defaultBlockState());
		});
		ctx.waitTicks(2); // the floor the water took the place of was a reflection, gone on that very tick
		open(stone.east(west), egg.east(west), spawn.east(west));
		check("but out of what one put there (" + mirrored(EntityTypes.SILVERFISH) + ", " + mirrored(EntityTypes.SNIFFER) + ", " + mirrored(EntityTypes.TADPOLE) + ")",
				mirrored(EntityTypes.SILVERFISH) == 1 && mirrored(EntityTypes.SNIFFER) == 1 && mirrored(EntityTypes.TADPOLE) > 0);

		BlockPos foot = spawner.offset(-8, 0, -4);
		mirrored(level -> {
			for (BlockPos one : List.of(foot, foot.above(), foot.above().east(), foot.above().west())) level.setBlockAndUpdate(one, Blocks.IRON_BLOCK.defaultBlockState());
			level.setBlockAndUpdate(foot.above(2), Blocks.CARVED_PUMPKIN.defaultBlockState());
		});
		check("a golem built by hand stands up", mirrored(EntityTypes.IRON_GOLEM) == 1);
		command("execute in mcu:mirror_world run setblock " + at(spawner.north(3).east(2)) + " " + SPAWNER);
		check("a spawner put there works", within(400, p -> p.level().getEntities(EntityTypes.WANDERING_TRADER, Entity::isAlive).size() > 0));
		command("execute in mcu:mirror_world run setblock " + at(spawner.north(3).east(2)) + " minecraft:air");
		command("execute in mcu:mirror_world run summon minecraft:zombie " + at(spawner.north(8)));
		check("a command too", mirrored(EntityTypes.ZOMBIE) == 1);
		server(p -> {
			HeroPowers.grantPath(p, LokiPath.PATH);
			maxOut(p, LokiPath.PATH);
		});
		ctx.waitTicks(10); // his magic comes
		server(p -> {
			fill(p);
			McuCore.PIPELINE.cast(LokiPath.DOUBLE, new AbilityContext(new ServerPlayerCaster(p), ActionSlot.PRIMARY, AbilitySource.INNATE, 1));
		});
		check("so does a double of Loki", soon(20, () -> test(p -> WalkingDouble.of(p).stream().anyMatch(one -> one.isAlive() && MirrorDimension.isMirror(one.level())))));
		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW));
		check("no shrieker brings a warden", !sp.getServer().computeOnServer(s -> {
			ServerLevel level = s.getLevel(MirrorDimension.KEY);
			Mob one = EntityTypes.WARDEN.create(level, EntitySpawnReason.TRIGGERED);
			one.snapTo(TOWER, high, 20, 0, 0);
			return level.addFreshEntity(one);
		}));
		mirrored(level -> creatures(level).forEach(Entity::discard));
	}

	private void kaecilius() {
		check("Kaecilius still comes", test(p -> Kaecilius.meet(p.level(), p.position())) && mirrored(DormammuEntities.KAECILIUS) == 1);
		check("and gets up", within(200, p -> p.level().getEntities(DormammuEntities.KAECILIUS, Entity::isAlive).stream().anyMatch(k -> k.action() != Trooper.AWAKEN)));
		check("half beaten, his own come when he calls", within(2000, p -> {
			if (!p.level().getEntities(DormammuEntities.ZEALOT, Entity::isAlive).isEmpty()) return true;
			for (Kaecilius one : p.level().getEntities(DormammuEntities.KAECILIUS, Entity::isAlive)) one.setHealth(one.getMaxHealth() * 0.4f);
			return false;
		}));
		mirrored(level -> creatures(level).forEach(Entity::discard));
	}

	// ------------------------------------------------------------------------------------------------ whom one takes along

	private void company() {
		command("time set noon");
		command("forceload add 32 -32 95 31");
		put(60.5, y, 0.5);
		settle();
		server(p -> {
			p.level().getEntities(EntityTypeTest.forClass(Mob.class), e -> true).forEach(Entity::discard);
			HeroPowers.grantPath(p, "mystic");
			plant(p.level(), EntityTypes.HUSK, 60.5, -3.5);
		});
		server(MirrorDimension::enter);
		ctx.waitTicks(5); // on purpose: it would have come along by now
		check("without the prison a husk four blocks away stays behind", mirrored(EntityTypes.HUSK) == 0 && count(EntityTypes.HUSK) == 1);
		command("execute as @a run mcu return");
		put(60.5, y, 0.5);
		server(p -> {
			HeroPowers.addXp(p, "mystic", 1_000_000);
			HeroProgress progress = HeroPowers.progress(p).buy(SkillTree.get(MysticTactics.GUARDIAN));
			p.setAttached(McuAttachments.HERO_PROGRESS, progress);
			maxOut(p, "mystic");
			plant(p.level(), EntityTypes.HUSK, 60.5, -13.5);
			plant(p.level(), EntityTypes.HUSK, 60.5, -20.5);
		});
		check("the prison is learnt", test(p -> HeroPowers.rank(p, MysticTactics.PRISON) > 0));
		server(MirrorDimension::enter);
		check("with it those within sixteen blocks come along, not the one beyond (" + mirrored(EntityTypes.HUSK) + ", " + count(EntityTypes.HUSK) + ")", soon(20, () -> mirrored(EntityTypes.HUSK) == 2 && count(EntityTypes.HUSK) == 1));
		settle();
		command("execute as @a run mcu return");
		check("and back again (" + mirrored(EntityTypes.HUSK) + ", " + count(EntityTypes.HUSK) + ")", soon(40, () -> mirrored(EntityTypes.HUSK) == 0 && count(EntityTypes.HUSK) == 3));
		server(p -> p.level().getEntities(EntityTypes.HUSK, e -> true).forEach(Entity::discard));
	}

	/** Somebody of the real world who has borrowed a look: from here it is as pale as they would be. */
	private void pale() {
		sp.getServer().runOnServer(Doll::join);
		String who = "@a[name=!" + Doll.NAME + "]";
		view(CameraType.FIRST_PERSON, 180, 2); // which moves everybody
		command("tp " + Doll.NAME + " 60.5 " + y + " -4.5 0 0");
		sp.getServer().runOnServer(s -> Doll.with(s, p -> {
			long now = p.level().getGameTime();
			p.setAttached(LokiAttachments.FACE, new Face(EntityType.getKey(StoryEntities.HYDRA_RIFLEMAN), new ItemStack(StoryItems.HYDRA_RIFLE), "hydra", now, now + 6000));
		}));
		settle();
		ctx.waitTicks(50); // on purpose: what is seen of the crossing is over
		shot("m04_borrowed_beside");
		check("beside them, a soldier like any other", until(40, () -> borrowed() == 0));
		server(MirrorDimension::enter);
		check("from the mirror, a pale one", until(100, () -> borrowed() == 1));
		settle();
		ctx.waitTicks(50); // on purpose: the same
		shot("m05_borrowed_from_the_mirror");
		command("execute as " + who + " run mcu return");
		sp.getServer().runOnServer(s -> Doll.with(s, p -> p.removeAttached(LokiAttachments.FACE)));
		command("tp " + Doll.NAME + " 60.5 " + y + " 90.5");
		ctx.waitTicks(4);
	}

	/** 1 when the borrowed look of the other one is seen as a ghost, 0 when it is seen as it is, -1 when it is not. */
	private int borrowed() {
		return ctx.computeOnClient(mc -> {
			for (var one : mc.level.players()) if (one != mc.player && FaceView.of(one, 1) != one) return Ghosts.isGhost(one) ? 1 : 0;
			return -1;
		});
	}

	// ------------------------------------------------------------------------------------------------ living there

	private static final int HOME = 60;

	private BlockPos bed() {
		return new BlockPos(HOME, y, 4);
	}

	private boolean inMirror() {
		return test(p -> MirrorDimension.isMirror(p.level()));
	}

	private void rise() {
		check("dead, for real", soon(60, () -> ctx.computeOnClient(mc -> mc.player.isDeadOrDying())));
		ctx.waitTicks(25); // the screen holds its buttons back for a second
		ctx.runOnClient(mc -> mc.player.respawn());
		check("and up again", soon(200, () -> test(p -> p.isAlive() && p.getHealth() == p.getMaxHealth())));
		settle();
	}

	private int lying(net.minecraft.world.item.Item item) {
		return sp.getServer().computeOnServer(s -> s.getLevel(MirrorDimension.KEY).getEntities(EntityTypes.ITEM, one -> one.getItem().is(item)).stream().mapToInt(one -> one.getItem().getCount()).sum());
	}

	private void enter() {
		put(HOME + 0.5, y, 0.5);
		server(MirrorDimension::enter);
		settle();
	}

	/** A bed to come back to, a death that counts, blows between players, and portals that stay on their side. */
	private void living() {
		command("forceload add 32 -32 95 31");
		put(HOME + 0.5, y, 0.5);
		settle();
		command("gamerule pvp true");
		command("gamerule natural_health_regeneration false");
		server(p -> {
			HeroPowers.grantPath(p, "mystic");
			HeroPowers.addXp(p, "mystic", 1_000_000);
			maxOut(p, "mystic");
		});
		Vec3 outside = sp.getServer().computeOnServer(s -> Vec3.atBottomCenterOf(s.overworld().getRespawnData().pos()));
		enter();

		// Without a bed.
		server(p -> {
			p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
		});
		mirrored(level -> plant(level, EntityTypes.HUSK, HOME + 6.5, 0.5).setAttached(McuAttachments.MIRROR_GUEST, true));
		sp.getServer().runOnServer(Doll::join);
		command("execute in mcu:mirror_world run tp " + Doll.NAME + " " + (HOME + 0.5) + " " + y + " -1.5 0 0");
		ctx.waitTicks(65); // on purpose: nobody is hurt just after they came
		server(p -> Doll.with(p.level().getServer(), doll -> {
			p.setHealth(20);
			p.hurtServer(p.level(), p.damageSources().playerAttack(doll), 6);
		}));
		check("one player hurts another there", test(p -> p.getHealth() < 20));
		ctx.waitTicks(25); // on purpose: nobody is hurt twice at once
		server(p -> Doll.with(p.level().getServer(), doll -> {
			p.setHealth(1);
			p.hurtServer(p.level(), p.damageSources().playerAttack(doll), 100);
		}));
		check("what they had lies in the mirror", soon(40, () -> lying(net.minecraft.world.item.Items.DIAMOND) == 3));
		check("the enemies of a prison stay while somebody else is there", mirrored(EntityTypes.HUSK) == 1);
		// Whoever comes back to life is the last of the list: the scene would look at the other one.
		sp.getServer().runOnServer(all -> Doll.with(all, all.getPlayerList()::remove));
		rise();
		check("without a bed, in the real world, empty-handed", !inMirror() && test(p -> p.position().distanceTo(outside) < 40 && p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 0));
		enter();
		server(p -> p.hurtServer(p.level(), p.damageSources().genericKill(), Float.MAX_VALUE));
		rise();
		check("and go home with the last one, dead or not", soon(40, () -> mirrored(EntityTypes.HUSK) == 0) && count(EntityTypes.HUSK) == 1);
		server(p -> p.level().getEntities(EntityTypes.HUSK, e -> true).forEach(Entity::discard));

		// With one.
		enter();
		command("execute in mcu:mirror_world run setblock " + at(bed()) + " minecraft:red_bed[part=foot,facing=south]");
		command("execute in mcu:mirror_world run setblock " + at(bed().south()) + " minecraft:red_bed[part=head,facing=south]");
		there(HOME + 0.5, y, 2.5);
		face(Vec3.atCenterOf(bed()));
		use();
		String said = overlay();
		check("nobody lies down, the sky never changes (" + said + ")", test(p -> !p.isSleeping()) && said.equals(ctx.computeOnClient(mc -> Component.translatable("message.mcu.mirror_bed").getString())));
		shot("m06_bed");
		there(HOME + 20.5, y, 2.5);
		server(p -> p.hurtServer(p.level(), p.damageSources().genericKill(), Float.MAX_VALUE));
		rise();
		check("with a bed, beside it", inMirror() && test(p -> p.position().distanceTo(Vec3.atBottomCenterOf(bed())) < 4));

		// Portals.
		there(HOME + 0.5, y, 10.5);
		server(p -> PortalPlaces.handle(p, com.mcumod.core.network.DestinationPayload.save("house")));
		check("a place there is remembered", test(p -> PortalPlaces.of(p).places().size() == 1 && PortalPlaces.of(p).target().orElseThrow().place().dimension().equals(MirrorDimension.KEY)));
		there(HOME + 20.5, y, -8.5);
		check("a portal leads to it", opens());
		ctx.waitTicks(20);
		shot("m07_portal");
		check("both ends in the mirror", sp.getServer().computeOnServer(s -> s.getLevel(MirrorDimension.KEY).getEntities(com.mcumod.phases.phase2.entity.Phase2Entities.SLING_PORTAL, e -> true).size()) == 2);
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.close(p.getUUID()));
		command("execute as @a run mcu return");
		settle();
		check("from outside, none", !opens() && overlay().equals(ctx.computeOnClient(mc -> Component.translatable("message.mcu.mirror_apart").getString())));
		server(p -> PortalPlaces.handle(p, com.mcumod.core.network.DestinationPayload.save("real")));
		enter();
		check("nor out of it", !opens() && inMirror());
		server(p -> PortalPlaces.handle(p, com.mcumod.core.network.DestinationPayload.onPlace(com.mcumod.core.network.DestinationPayload.CHOOSE, 0)));
		check("one that is begun there and ends outside leads nowhere", leavesOnTheWay());

		// Kaecilius, and the void.
		enter();
		server(p -> Kaecilius.meet(p.level(), p.position()));
		ctx.waitTicks(5);
		server(p -> {
			p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.EMERALD, 2));
			p.setHealth(1);
			p.hurtServer(p.level(), p.damageSources().mobAttack(p.level().getEntities(DormammuEntities.KAECILIUS, Entity::isAlive).getFirst()), 100);
		});
		check("Kaecilius only throws them out, with what they carry", soon(40, () -> !inMirror() && test(p -> p.isAlive() && p.getInventory().countItem(net.minecraft.world.item.Items.EMERALD) == 2)));
		mirrored(level -> creatures(level).forEach(Entity::discard));
		settle();
		enter();
		there(HOME + 0.5, -90, 0.5);
		check("so does the void", soon(100, () -> !inMirror() && test(p -> p.isAlive() && p.getInventory().countItem(net.minecraft.world.item.Items.EMERALD) == 2)));
		settle();
		enter();
		mirrored(level -> level.setBlockAndUpdate(bed().west(3), Blocks.GOLD_BLOCK.defaultBlockState()));
	}

	/** Draws the circle for as long as it takes, looking ahead, towards the chosen place. */
	private boolean opens() {
		server(p -> {
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(com.mcumod.phases.phase2.item.Phase2Items.SLING_RING));
			p.removeAttached(McuAttachments.COOLDOWNS);
			fill(p);
		});
		command("execute as @a at @s run tp @s ~ ~ ~ 180 0"); // where they are: a plain one would lead to the real world
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(4);
		ctx.getInput().holdKey(Keys.UTILITY);
		boolean open = soon(80, () -> sp.getServer().computeOnServer(s -> {
			for (ServerLevel level : s.getAllLevels()) if (!level.getEntities(com.mcumod.phases.phase2.entity.Phase2Entities.SLING_PORTAL, e -> true).isEmpty()) return true;
			return false;
		}));
		ctx.getInput().releaseKey(Keys.UTILITY);
		ctx.getInput().releaseKey(options -> options.keyShift);
		return open;
	}

	/** The command that leads out works while one draws: the place was fine when they began. */
	private boolean leavesOnTheWay() {
		server(p -> {
			p.removeAttached(McuAttachments.COOLDOWNS);
			fill(p);
		});
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(4);
		ctx.getInput().holdKey(Keys.UTILITY);
		ctx.waitTicks(8);
		server(MirrorDimension::exit);
		ctx.waitTicks(40);
		ctx.getInput().releaseKey(Keys.UTILITY);
		ctx.getInput().releaseKey(options -> options.keyShift);
		return !inMirror() && sp.getServer().computeOnServer(s -> s.getLevel(MirrorDimension.KEY).getEntities(com.mcumod.phases.phase2.entity.Phase2Entities.SLING_PORTAL, e -> true).isEmpty());
	}

	private void stillThere() {
		settle();
		check("what was built is there when the world opens again", within(200, p -> MirrorDimension.isMirror(p.level()) && p.level().getBlockState(bed().west(3)).is(Blocks.GOLD_BLOCK)));
		server(p -> p.hurtServer(p.level(), p.damageSources().genericKill(), Float.MAX_VALUE));
		rise();
		check("and so is the bed one comes back to", inMirror());
	}

	// ------------------------------------------------------------------------------------------------ those of before

	/** As a world of before kept them: the base they are of is only told once they are there, or they would not be let in. */
	private void old() {
		put(60.5, y, 0.5);
		server(MirrorDimension::enter);
		settle();
		mirrored(level -> {
			BlockPos base = new BlockPos(60, y, -10);
			plant(level, EntityTypes.ZOMBIE, 54.5, -4.5);
			plant(level, EntityTypes.HUSK, 56.5, -4.5).setCustomName(Component.literal("Bob"));
			plant(level, EntityTypes.STRAY, 58.5, -4.5).setAttached(McuAttachments.MIRROR_GUEST, true);
			plant(level, EntityTypes.COW, 60.5, -4.5);
			plant(level, EntityTypes.DROWNED, 62.5, -4.5).startRiding(plant(level, EntityTypes.CHICKEN, 62.5, -4.5));
			Entity boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.COMMAND);
			boat.snapTo(65.5, y, -4.5, 0, 0);
			level.addFreshEntity(boat);
			plant(level, EntityTypes.SKELETON, 65.5, -4.5).startRiding(boat);
			plant(level, DormammuEntities.ZEALOT, 68.5, -4.5);
			plant(level, StoryEntities.HYDRA_RIFLEMAN, 54.5, -8.5).station(base, base, 8);
			plant(level, StoryEntities.SHIELD_AGENT, 56.5, -8.5).station(base, base, 8);
			plant(level, StoryEntities.RED_SKULL, 58.5, -8.5).station(base, base, 8);
		});
		check("eleven of them before the world is closed", soon(20, () -> sp.getServer().computeOnServer(s -> creatures(s.getLevel(MirrorDimension.KEY)).size()) == 11));
		check("two ride", sp.getServer().computeOnServer(s -> creatures(s.getLevel(MirrorDimension.KEY)).stream().filter(Entity::isPassenger).count()) == 2);
		shot("m02_before");
	}

	private void again() {
		settle();
		check("back in the mirror, the cow is there", within(400, p -> MirrorDimension.isMirror(p.level()) && !p.level().getEntities(EntityTypes.COW, Entity::isAlive).isEmpty()));
		ctx.waitTicks(40);
		shot("m03_after");
		check("the zombie nobody put there is gone", mirrored(EntityTypes.ZOMBIE) == 0);
		check("so are the people of a base", mirrored(StoryEntities.HYDRA_RIFLEMAN) == 0 && mirrored(StoryEntities.SHIELD_AGENT) == 0);
		check("and its master, with his bar (" + bars() + ")", mirrored(StoryEntities.RED_SKULL) == 0 && bars() == 0);
		check("the one with a name stays", mirrored(EntityTypes.HUSK) == 1);
		check("the one somebody brought too", mirrored(EntityTypes.STRAY) == 1);
		check("and the one in a boat", mirrored(EntityTypes.SKELETON) == 1);
		check("and one of Kaecilius' own", mirrored(DormammuEntities.ZEALOT) == 1);
		check("the chicken stays, its rider is gone", mirrored(EntityTypes.CHICKEN) == 1 && mirrored(EntityTypes.DROWNED) == 0
				&& test(p -> p.level().getEntities(EntityTypes.CHICKEN, Entity::isAlive).stream().noneMatch(Entity::isVehicle)));
		check("the game of the player sees no other (" + shown() + ")", shown() == 6);
		check("nothing fell from them", mirrored(EntityTypes.ITEM) == 0 && mirrored(EntityTypes.EXPERIENCE_ORB) == 0);
		check("and nobody beat anybody", test(p -> Stories.progress(p).deed("defeat:mcu:red_skull") == 0 && Stories.progress(p).deed("defeat:#mcu:hydra") == 0));
	}

	/** Mobs his own game knows of. */
	private int shown() {
		return ctx.computeOnClient(mc -> {
			int all = 0;
			for (Entity one : mc.level.entitiesForRendering()) if (one instanceof Mob) all++;
			return all;
		});
	}
}
