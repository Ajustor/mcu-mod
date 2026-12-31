package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase3.ability.AntAbilities;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.phases.phase3.ability.WaspAbilities;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The server is late, and hears of ten moves of a guest at once: whatever our powers do to them, it does not take them for a cheat. */
final class FastMovesScenes extends HeroScenes {

	private static final int LATE = 10;

	private FastMovesScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			FastMovesScenes scenes = new FastMovesScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
			scenes.moves();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	private void moves() {
		command("gamerule spawn_mobs false");
		command("tp @a 60.5 " + y + " 0.5 180 0");
		command("fill 56 " + (y + 24) + " -32 65 " + (y + 36) + " -32 minecraft:stone_bricks"); // to hold on to, and to run into
		server(p -> Doll.join(p.level().getServer()));
		ctx.waitTicks(5);

		become("", other -> {});
		check("on foot nobody goes that fast", !takes(steady(HoverFlight.full(0.13f))));

		fly();
		check("the fastest suit does", takes(steady(HoverFlight.full(0.13f))));
		fly();
		check("but not twice as fast", !takes(steady(2 * HoverFlight.full(0.13f))));
		fly();
		of(-14);
		check("nor through a wall", !takes(steady(HoverFlight.full(0.13f))));
		fly();
		thrown("the thrusters of a suit that flies", 0, other -> {
			IronManAbilities.launch(other, other.getLookAngle().scale(3));
			return "launched";
		});

		become(ThorAbilities.PATH, other -> other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.STORMBREAKER)));
		thrown("a leap of Thor", 0, cast(ThorAbilities.FLIGHT));
		ctx.waitTicks(30); // on purpose: the leap is over
		check("and it is over after a second", !takes(steady(2)));
		become(ThorAbilities.PATH, other -> other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.STORMBREAKER)));
		thrown("his dive", 60, cast(ThorAbilities.FLIGHT));
		doll(other -> {
			other.setDeltaMovement(0, 0, -0.1);
			other.syncVelocity = true;
		});
		ctx.waitTicks(2); // on purpose: the server tells him at the end of its tick
		check("a light blow on the way changes nothing", takes(steady(1.7)));
		become(HulkAbilities.PATH, other -> other.setAttached(McuAttachments.HERO_PROFILE, new HeroProfile(Set.of(HulkAbilities.PATH), true, 0)));
		thrown("a leap of Hulk", 0, cast(HulkAbilities.LEAP));
		become(AgentAbilities.PATH, other -> other.getInventory().add(new ItemStack(Phase2Items.GRAPPLE_GUN)));
		thrown("the grapple", 0, cast(AgentAbilities.GRAPPLE));
		become(SpiderAbilities.PATH, other -> dress(other, Phase3Suits.SPIDER_MAN));
		thrown("a web that pulls him", 0, cast(SpiderAbilities.PULL));
		become(AntAbilities.PATH, other -> dress(other, Phase3Suits.WASP));
		thrown("the dive of the Wasp", 0, cast(WaspAbilities.DIVE));
	}

	/** The other player, far above the ground. */
	private void become(String path, Consumer<ServerPlayer> gear) {
		doll(other -> {
			reset(other);
			other.getAbilities().flying = false;
			other.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			other.removeAttached(McuAttachments.COOLDOWNS);
			if (!path.isEmpty()) {
				HeroPowers.grantPath(other, path);
				maxOut(other, path);
			}
			gear.accept(other);
			fill(other);
			other.setAttached(McuAttachments.RESOURCES, other.getAttachedOrCreate(McuAttachments.RESOURCES).add(HulkAbilities.RAGE, 100));
		});
		ctx.waitTicks(30); // on purpose: nothing is left of what they were
		of(0.5);
	}

	/** In the air in the fastest of the suits. */
	private void fly() {
		become(IronManAbilities.PATH, other -> dress(other, Phase3Suits.MARK_39));
		doll(other -> {
			other.getAbilities().mayfly = true;
			other.getAbilities().flying = true;
		});
		ctx.waitTicks(3);
		of(0.5);
		check("it flies", of(p -> doll(p).getAbilities().flying && doll(p).getAbilities().getFlyingSpeed() == 0.13f));
	}

	private void of(double z) {
		doll(other -> other.teleportTo(other.level(), 60.5, y + 30, z, Set.of(), 180, 0, false));
	}

	private java.util.function.Function<ServerPlayer, Object> cast(AbilityId ability) {
		return other -> McuCore.PIPELINE.cast(ability, new AbilityContext(new ServerPlayerCaster(other), ActionSlot.UTILITY, AbilitySource.INNATE, 1));
	}

	/** Thrown by a power, one goes on as the air lets them; the server hears of it all at once. */
	private void thrown(String what, float down, java.util.function.Function<ServerPlayer, Object> power) {
		Object[] said = of(p -> {
			ServerPlayer other = doll(p);
			other.setXRot(down);
			other.setOnGround(false);
			other.setDeltaMovement(Vec3.ZERO);
			Object cast = power.apply(other);
			return new Object[] {cast, other.getDeltaMovement(), other.getAbilities().flying};
		});
		ctx.waitTicks(2);
		Vec3 speed = (Vec3) said[1];
		List<Vec3> way = new ArrayList<>();
		Vec3 far = Vec3.ZERO;
		for (int i = 0; i < LATE; i++) {
			way.add(far = far.add(speed));
			speed = new Vec3(speed.x * 0.91, (boolean) said[2] ? speed.y * 0.6 : (speed.y - 0.08) * 0.98, speed.z * 0.91);
		}
		boolean taken = takes(way);
		check(String.format(Locale.ROOT, "%s: %s, %.2f blocks a tick, %.1f in seven moves and %.1f in ten", what, said[0], ((Vec3) said[1]).length(), way.get(6).length(), far.length()), taken && ((Vec3) said[1]).length() > 1);
	}

	private static List<Vec3> steady(double pace) {
		return java.util.stream.IntStream.rangeClosed(1, LATE).mapToObj(i -> new Vec3(0, 0, -i * pace)).toList();
	}

	/** @param way from where they are */
	private boolean takes(List<Vec3> way) {
		return of(p -> {
			ServerPlayer other = doll(p);
			Vec3 from = other.position();
			return Doll.takes(other, way.stream().map(from::add).toList());
		});
	}

	private <T> T of(java.util.function.Function<ServerPlayer, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.getPlayerList().getPlayers().getFirst()));
	}

	private static ServerPlayer doll(ServerPlayer p) {
		return p.level().getServer().getPlayerList().getPlayerByName(Doll.NAME);
	}

	private void doll(Consumer<ServerPlayer> what) {
		server(p -> what.accept(doll(p)));
	}
}
