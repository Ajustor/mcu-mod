package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.gear.GearMenu;
import com.mcumod.phases.phase3.item.Phase3Items;
import java.util.Arrays;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Which powers may live in the same body, tried with the objects that give them. */
final class ConflictScenes {

	private final ClientGameTestContext ctx;
	private final TestSingleplayerContext sp;
	private int failures;

	ConflictScenes(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		this.ctx = ctx;
		this.sp = sp;
	}

	private void check(String what, boolean ok) {
		if (!ok) failures++;
		McuMod.LOGGER.info("[check] {} {}", ok ? "ok" : "FAIL", what);
	}

	private void server(Consumer<ServerPlayer> change) {
		sp.getServer().runOnServer(s -> change.accept(s.getPlayerList().getPlayers().getFirst()));
		ctx.waitTicks(3);
	}

	private boolean test(Predicate<ServerPlayer> what) {
		return sp.getServer().computeOnServer(s -> what.test(s.getPlayerList().getPlayers().getFirst()));
	}

	/** With these powers, uses that object, to the end if it is drunk. */
	private void takes(Item item, String gives, boolean works, String... owned) {
		server(p -> {
			HeroProfile profile = HeroProfile.NONE.withValor(1000);
			for (String path : owned) profile = profile.with(path);
			p.getInventory().clearContent();
			p.setAttached(McuAttachments.HERO_PROFILE, profile);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
		});
		ctx.getInput().holdKey(options -> options.keyUse); // to the last drop, as a player would
		ctx.waitTicks(45);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(5);
		boolean had = Set.of(owned).contains(gives);
		check(gives + (works ? " joins " : " is kept out by ") + Arrays.toString(owned),
				test(p -> HeroPowers.has(p, gives) == (works || had)) && (works || test(p -> p.getInventory().contains(new ItemStack(item)))));
	}

	/** The hammer in hand: it stays, or stands at one's feet. */
	private void lifts(boolean works, String... owned) {
		server(p -> {
			HeroProfile profile = HeroProfile.NONE.withValor(1000);
			for (String path : owned) profile = profile.with(path);
			p.getInventory().clearContent();
			p.setAttached(McuAttachments.HERO_PROFILE, profile);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.MJOLNIR));
		});
		ctx.waitTicks(40); // on purpose: the hand has been looked at several times: whoever may not have it has let go of it, and whoever may must still have it
		check("the hammer " + (works ? "obeys " : "refuses ") + Arrays.toString(owned),
				test(p -> p.getMainHandItem().is(Phase1Items.MJOLNIR) == works && HeroPowers.has(p, "thor") == works));
	}

	void play() {
		sp.getServer().runCommand("gamemode survival @a");
		sp.getServer().runCommand("gamerule spawn_mobs false");
		sp.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 -60"); // nothing within reach but the object in hand
		ctx.waitTicks(10);
		takes(Phase1Items.SUPER_SOLDIER_SERUM, "soldier", true);
		takes(Phase1Items.SUPER_SOLDIER_SERUM, "soldier", true, "iron_man");
		takes(Phase1Items.SUPER_SOLDIER_SERUM, "soldier", true, "thor");
		takes(Phase1Items.SUPER_SOLDIER_SERUM, "soldier", false, "hulk");
		takes(Phase1Items.GAMMA_SERUM, "hulk", true, "mystic", "agent", "ant_man");
		for (String other : new String[]{"iron_man", "soldier", "thor", "spider", "panther"}) takes(Phase1Items.GAMMA_SERUM, "hulk", false, other);
		takes(Phase1Items.ARC_REACTOR, "iron_man", true, "soldier", "panther");
		takes(Phase1Items.ARC_REACTOR, "iron_man", false, "thor");
		takes(Phase1Items.ARC_REACTOR, "iron_man", false, "hulk");
		takes(Phase3Items.SPIDER_JAR, "spider", true, "thor", "soldier");
		takes(Phase3Items.SPIDER_JAR, "spider", false, "panther");
		takes(Phase3Items.HEART_SHAPED_ELIXIR, "panther", false, "spider");
		takes(Phase3Items.HEART_SHAPED_ELIXIR, "panther", true, "iron_man");
		lifts(true, "soldier");
		lifts(false, "iron_man");
		lifts(false, "hulk");

		// The gear screen is another way in for a reactor.
		for (boolean thor : new boolean[]{true, false}) {
			server(p -> p.setAttached(McuAttachments.HERO_PROFILE, thor ? HeroProfile.NONE.with("thor") : HeroProfile.NONE));
			check("a place for the reactor " + (thor ? "but not for Thor" : "for an ordinary human"), test(p -> {
				com.mcumod.phases.phase2.gear.Gear.open(p);
				boolean open = p.containerMenu instanceof GearMenu menu && menu.slots.stream()
						.anyMatch(slot -> slot instanceof GearMenu.Place place && place.gear == com.mcumod.phases.phase2.gear.GearSlot.REACTOR && place.mayPlace(new ItemStack(Phase1Items.ARC_REACTOR)));
				p.closeContainer();
				return open != thor;
			}));
		}

		// An operator changes sides at will.
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with("iron_man").with("soldier").with("mystic")));
		sp.getServer().runCommand("execute as @a run mcu path hulk");
		for (int i = 0; i < 40 && !test(p -> HeroPowers.profile(p).paths().equals(Set.of("hulk", "mystic"))); i++) ctx.waitTicks(1);
		check("the command makes room", test(p -> HeroPowers.profile(p).paths().equals(Set.of("hulk", "mystic"))));

		// Thor and a sorcerer: that place stays with the portals, the call is offered all the same.
		server(p -> {
			p.getInventory().clearContent();
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with("thor").with("mystic"));
			p.setAttached(McuAttachments.HERO_PROGRESS, com.mcumod.core.progression.HeroProgress.NEW);
		});
		check("a sorcerer's slot 6 keeps to the portals, the call is offered beside", test(p -> {
			var caster = new com.mcumod.core.abilities.PlayerCaster(p);
			return !key(p, com.mcumod.core.abilities.ActionSlot.SLOT_6).equals("heimdall_call")
					&& com.mcumod.core.McuCore.INPUT_ROUTER.offers(caster).contains(com.mcumod.phases.phase3.bifrost.Bifrost.CALL);
		}));
		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).assign(com.mcumod.core.abilities.ActionSlot.SLOT_5, "mcu:heimdall_call")));
		check("put on slot 5, it works there", test(p -> key(p, com.mcumod.core.abilities.ActionSlot.SLOT_5).equals("heimdall_call")));
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private static String key(ServerPlayer player, com.mcumod.core.abilities.ActionSlot slot) {
		return com.mcumod.core.McuCore.INPUT_ROUTER.resolve(new com.mcumod.core.abilities.PlayerCaster(player), slot).map(g -> g.ability().path()).orElse("");
	}
}
