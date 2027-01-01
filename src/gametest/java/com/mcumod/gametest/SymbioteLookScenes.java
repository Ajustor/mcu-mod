package com.mcumod.gametest;

import com.mcumod.client.render.McuRenderData;
import com.mcumod.client.render.symbiote.SymbioteLayer;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.symbiote.Symbiote;
import com.mcumod.phases.symbiote.SymbioteRules;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** What one sees of a symbiote: how it comes out and goes in, over whatever they wear, and what it does with its body. */
final class SymbioteLookScenes extends HydraFights {

	private SymbioteLookScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		twice(ctx, SymbioteLookScenes::new, SymbioteLookScenes::all, null);
	}

	private void all() {
		command("time set noon");
		server(p -> {
			Symbiote.join(p);
			Symbiote.setFood(p, 100, 0);
		});
		ctx.waitTicks(SymbioteRules.SHOWS + 30); // on purpose: until it is under the skin
		comes();
		for (SuitDefinition suit : new SuitDefinition[] {Phase3Suits.SPIDER_MAN, Phase3Suits.BLACK_PANTHER, Phase3Suits.IRON_SPIDER}) over(suit);
		for (SuitDefinition suit : new SuitDefinition[] {Phase1Suits.MARK_III, Phase3Suits.MARK_50}) notOver(suit);
		gestures(CameraType.THIRD_PERSON_FRONT, "front");
		gestures(CameraType.FIRST_PERSON, "own");
		arms();
		hulk();
		carnage();
		mass();
	}

	private void carnage() {
		call(false);
		command("kill @e[type=!player]");
		server(p -> {
			com.mcumod.phases.phase1.ability.HulkAbilities.calm(p);
			p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 4000, 4));
			p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.INVISIBILITY, 4000, 0));
			p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
		});
		command("difficulty normal");
		ctx.waitTicks(40);
		command("summon mcu:carnage 60.5 " + y + " -11.5");
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(2);
		shot("l30_carnage");
		Film film = Film.start(ctx, "carnage");
		for (int i = 0; i < 24; i++) {
			look();
			film.roll(10);
			if (i % 2 == 1) shot("l31_carnage_" + i / 2);
		}
		film.stop();
		command("kill @e[type=!player]");
		command("difficulty peaceful");
		command("effect clear @a");
	}

	private void look() {
		server(p -> p.level().getEntitiesOfClass(com.mcumod.phases.symbiote.Carnage.class, new net.minecraft.world.phys.AABB(p.blockPosition()).inflate(30)).stream().findFirst()
				.ifPresent(one -> p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, one.getBoundingBox().getCenter())));
	}

	private void mass() {
		server(Symbiote::leave);
		ctx.waitTicks(40);
		command("gamemode creative @a");
		command("summon mcu:symbiote_mass 60.5 " + y + " -3");
		view(CameraType.FIRST_PERSON, 180, 30);
		ctx.waitTicks(20);
		shot("l40_mass_feels");
		command("gamemode survival @a");
		Film film = Film.start(ctx, "mass").roll(7);
		shot("l41_mass_leaps");
		film.until(80, () -> test(Symbiote::lives)).roll(10).stop();
		check("it still gets whoever comes near", test(Symbiote::lives));
	}

	/** What hangs from their back stays: it uses it too. */
	private void arms() {
		server(p -> com.mcumod.phases.phase2.gear.Gear.set(p, com.mcumod.phases.phase2.gear.GearSlot.BACK, new ItemStack(com.mcumod.phases.octopus.OctopusItems.ARMS)));
		view(CameraType.THIRD_PERSON_BACK, 215, 8);
		ctx.waitTicks(40);
		call(true);
		ctx.waitTicks(25);
		shot("l18_arms");
		server(p -> com.mcumod.phases.phase2.gear.Gear.set(p, com.mcumod.phases.phase2.gear.GearSlot.BACK, ItemStack.EMPTY));
	}

	private void call(boolean out) {
		if (test(Symbiote::isOut) != out) tap(Keys.HELMET, 1);
	}

	private <T> T state(java.util.function.Function<AvatarRenderState, T> what) {
		return ctx.computeOnClient(mc -> what.apply((AvatarRenderState) mc.getEntityRenderDispatcher().extractEntity(mc.player, 1)));
	}

	private void comes() {
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		Film film = Film.start(ctx, "comes").roll(4);
		call(true);
		film.roll(8);
		shot("l01_comes_a");
		film.roll(6);
		shot("l01_comes_b");
		film.roll(22).stop();
		check("it is whole", state(SymbioteLayer::isWhole));
		shot("l02_front");
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		shot("l03_back");
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		film = Film.start(ctx, "goes");
		call(false);
		film.roll(30).stop();
		check("nothing of it is left", state(s -> s.getDataOrDefault(SymbioteLayer.SPREAD, 0f)) == 0);
	}

	private void over(SuitDefinition suit) {
		server(p -> dress(p, suit));
		ctx.waitTicks(40); // on purpose: a suit may take its time
		call(true);
		ctx.waitTicks(10); // on purpose: half of the way
		shot("l04_half_" + suit.id());
		check("what they wear is seen until it is whole: " + suit.id(), state(s -> !s.chestEquipment.isEmpty()));
		ctx.waitTicks(14);
		shot("l05_over_" + suit.id());
		check("and not after", state(s -> s.chestEquipment.isEmpty() && s.headEquipment.isEmpty() && s.getData(McuRenderData.PLATES) == null));
		call(false);
		check("it is seen again once they are back", soon(40, () -> state(s -> !s.chestEquipment.isEmpty() && !s.headEquipment.isEmpty() && s.getDataOrDefault(SymbioteLayer.SPREAD, 0f) == 0)));
		bare();
	}

	/** An armour leaves it no room. */
	private void notOver(SuitDefinition suit) {
		server(p -> dress(p, suit));
		ctx.waitTicks(40); // on purpose: a suit may take its time
		tap(Keys.HELMET, 4);
		check("it does not come out over " + suit.id(), !test(p -> Symbiote.form(p).isSeen()));
		if (suit == Phase1Suits.MARK_III) quietly();
		check("the key opens the helmet, without crouching", test(p -> p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false)));
		server(p -> p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY));
		ctx.waitTicks(3);
		tap(Keys.HELMET, 4);
		check("nor over a part of it", !test(p -> Symbiote.form(p).isSeen()));
		bare();
		call(true);
		check("bare, it does", soon(20, () -> test(Symbiote::isOut)));
		ctx.waitTicks(20); // on purpose: whole, for the picture
		server(p -> dress(p, suit));
		check("and it goes in when that armour comes over them", soon(10, () -> !test(p -> Symbiote.form(p).isSeen())));
		shot("l06_never_over_" + suit.id());
		bare();
	}

	private static final java.util.List<String> HEARD = new java.util.ArrayList<>();
	private static boolean listens;

	/** In there it cannot help: it neither asks to be let out nor helps itself. */
	private void quietly() {
		if (!listens) net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message, overlay) -> HEARD.add(message.toString()));
		listens = true;
		HEARD.clear();
		command("summon minecraft:cow 62.5 " + y + " 0.5 {NoAI:1b}");
		ctx.waitTicks(5);
		server(p -> {
			Symbiote.setFood(p, 60, 0);
			p.hurtServer(p.level(), p.damageSources().mobAttack(near(p)), 1);
			Symbiote.setFood(p, 1, 0);
		});
		ctx.waitTicks(SymbioteRules.DECIDES * 20 + 60); // on purpose: it would have lost patience
		check("under an armour it asks for nothing and takes nothing", HEARD.stream().noneMatch(s -> s.contains("symbiote.mcu.calls") || s.contains("symbiote.mcu.decides")) && test(p -> near(p).getHealth() == near(p).getMaxHealth()));
		command("kill @e[type=cow]");
		server(p -> Symbiote.setFood(p, 100, 0));
	}

	private static net.minecraft.world.entity.animal.cow.Cow near(net.minecraft.server.level.ServerPlayer p) {
		return p.level().getEntitiesOfClass(net.minecraft.world.entity.animal.cow.Cow.class, p.getBoundingBox().inflate(10)).getFirst();
	}

	private void bare() {
		server(p -> {
			for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmor()) p.setItemSlot(slot, ItemStack.EMPTY);
		});
		ctx.waitTicks(20);
	}

	private void ready() {
		command("kill @e[type=!player]");
		server(p -> {
			Symbiote.setFood(p, 100, 0);
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
		});
		ctx.waitTicks(25); // on purpose: what was there is gone
	}

	private void gestures(CameraType camera, String from) {
		call(true);
		ctx.waitTicks(24);
		// One looks along the wall, for their arms not to come at the camera.
		view(camera, camera == CameraType.FIRST_PERSON ? 180 : 205, camera == CameraType.FIRST_PERSON ? 5 : 8);
		shot("l10_idle_" + from);
		ready();
		Film film = Film.start(ctx, "claws_" + from);
		for (int i = 0; i < 3; i++) {
			tap(key(ActionSlot.PRIMARY), 0);
			film.roll(3);
			shot("l11_claws_" + from + "_" + i);
			film.roll(6);
		}
		film.stop();
		ready();
		command("summon minecraft:husk 60.5 " + y + " -8.5 {NoAI:1b,Silent:1b}");
		face(new net.minecraft.world.phys.Vec3(60.5, y + 1, -8.5));
		film = Film.start(ctx, "lash_" + from);
		tap(key(ActionSlot.SECONDARY), 0);
		film.roll(4);
		shot("l12_lash_" + from);
		film.roll(16).stop();
		ready();
		film = Film.start(ctx, "shield_" + from);
		ctx.getInput().holdKey(key(ActionSlot.UTILITY));
		film.roll(14);
		shot("l13_shield_" + from);
		ctx.getInput().releaseKey(key(ActionSlot.UTILITY));
		film.roll(8).stop();
		ready();
		film = Film.start(ctx, "spikes_" + from);
		tap(key(ActionSlot.ULTIMATE), 0);
		film.roll(4);
		shot("l14_spikes_" + from);
		film.roll(14).stop();
		ready();
		command("summon minecraft:husk 60.5 " + y + " -1.5 {NoAI:1b,Silent:1b,Health:3f}");
		ctx.waitTicks(4);
		film = Film.start(ctx, "devour_" + from);
		tap(key(ActionSlot.SLOT_5), 0);
		film.roll(4);
		shot("l15_devour_" + from);
		film.roll(14).stop();
		ready();
	}

	private void hulk() {
		call(false);
		ctx.waitTicks(26);
		server(p -> {
			com.mcumod.core.progression.HeroPowers.grantPath(p, "hulk");
			maxOut(p, "hulk");
			p.setAttached(McuAttachments.HERO_PROFILE, p.getAttachedOrElse(McuAttachments.HERO_PROFILE, com.mcumod.core.attachment.HeroProfile.NONE).withTransformed(true));
		});
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		ctx.waitTicks(50);
		shot("l20_hulk_before");
		call(true);
		ctx.waitTicks(28);
		shot("l21_hulk_covered");
		check("it covers him too", state(SymbioteLayer::isWhole));
	}
}
