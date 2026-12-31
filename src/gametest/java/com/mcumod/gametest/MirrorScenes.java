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
		twice(ctx, MirrorScenes::new, MirrorScenes::first, MirrorScenes::again);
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
