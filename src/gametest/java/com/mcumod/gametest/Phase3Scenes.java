package com.mcumod.gametest;

import com.mcumod.client.gui.SkillScreen;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.McuMod;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.block.Phase3Blocks;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Phase 3 through its keys. */
final class Phase3Scenes extends HeroScenes {

	Phase3Scenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	private void finish() {
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private float kinetic() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(PantherAbilities.KINETIC));
	}

	private void charge(float amount) {
		server(p -> {
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(PantherAbilities.KINETIC, amount));
			p.setHealth(p.getMaxHealth());
		});
		ctx.waitTicks(12);
	}

	private void wear(SuitDefinition suit) {
		server(p -> {
			for (SuitPiece piece : suit.pieces()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(suit, piece)));
		});
		ctx.waitTicks(12);
	}

	/** A blow from a golem, as the game deals it. */
	private void blow(float damage) {
		server(p -> {
			ServerLevel level = p.level();
			LivingEntity golem = level.getEntities(EntityTypes.IRON_GOLEM, e -> true).getFirst();
			p.damageCooldownTime = 0;
			p.hurtServer(level, p.damageSources().mobAttack(golem), damage);
		});
		ctx.waitTicks(3);
	}

	/** Loss of the golem ahead when the burst goes off with that much energy. */
	private float burst(float energy) {
		target(-2);
		charge(energy);
		float before = health();
		tap(InputConstants.KEY_G, 4);
		float lost = before - health();
		ctx.waitTicks(35);
		return lost;
	}

	void panther() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		server(this::reset);

		// The herb, then its elixir, drunk as a player does.
		view(CameraType.FIRST_PERSON, 170, 25);
		server(p -> p.level().setBlock(p.blockPosition().offset(1, 0, -3), Phase3Blocks.HEART_SHAPED_HERB.defaultBlockState(), 3));
		ctx.waitTicks(5);
		shot("20a_heart_shaped_herb");
		check("the herb stands on grass", test(p -> p.level().getBlockState(p.blockPosition().offset(1, 0, -3)).is(Phase3Blocks.HEART_SHAPED_HERB)));
		tap(InputConstants.KEY_R, 3);
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.HEART_SHAPED_ELIXIR)));
		view(CameraType.FIRST_PERSON, 180, -20);
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(45);
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(12);
		check("the elixir makes a Black Panther", test(p -> HeroPowers.has(p, PantherAbilities.PATH) && !p.getMainHandItem().is(Phase3Items.HEART_SHAPED_ELIXIR)));
		check("faster than an ordinary human", test(p -> p.getSpeed() > 0.115 && p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) > 2.5));
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.HEART_SHAPED_ELIXIR)));
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(45);
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		check("a second one is not wasted", holds(Phase3Items.HEART_SHAPED_ELIXIR));
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		ctx.setScreen(SkillScreen::new);
		ctx.waitTicks(4);
		shot("20b_skills_panther");
		check("only the panther's skills are shown", ctx.computeOnClient(mc -> ((SkillScreen) mc.gui.screen()).paths().stream().map(HeroPath::id).toList().equals(java.util.List.of("panther"))));
		ctx.setScreen(() -> null);

		// Without the suit there is neither claw nor energy.
		target(-2);
		view(CameraType.FIRST_PERSON, 180, 5);
		float hp = health();
		tap(InputConstants.KEY_R, 4);
		tap(InputConstants.KEY_G, 4);
		blow(4);
		check("without the suit: no claws, no burst, nothing kept", health() == hp && kinetic() == 0f);
		check("pounce has to be learned", !test(p -> new PlayerCaster(p).isUnlocked(PantherAbilities.POUNCE)));

		server(p -> p.setHealth(p.getMaxHealth() / 2));
		ctx.waitTicks(12);
		wear(Phase3Suits.BLACK_PANTHER);
		check("the suit lends health and keeps the bar's proportion", test(p -> p.getMaxHealth() == 32 && Math.abs(p.getHealth() / p.getMaxHealth() - 0.5) < 0.1));
		check("it needs no reactor and does not fly", test(p -> !ArmorGantryBlockEntity.needsReactor(p) && !p.getAbilities().mayfly));
		view(CameraType.THIRD_PERSON_FRONT, 0, 5);
		ctx.waitTicks(25);
		shot("20c_suit_at_rest");

		server(p -> p.setHealth(p.getMaxHealth()));
		blow(8);
		float once = kinetic();
		check("a blow of 8 is kept (" + once + ")", once > 20f && once < 30f);
		server(p -> p.hurtServer(p.level(), p.damageSources().magic(), 1f));
		ctx.waitTicks(2);
		check("magic is not", kinetic() <= once);
		ctx.waitTicks(60);
		check("the energy leaks slowly (" + kinetic() + ")", kinetic() < once && kinetic() > once - 5);

		charge(0);
		server(p -> p.setHealth(p.getMaxHealth()));
		command("tp @a 60.5 " + (y + 14) + " 0.5 180 5");
		ctx.waitTicks(45);
		check("a fall of 14 blocks costs nothing and is kept (" + kinetic() + ")", kinetic() > 8f && ownHealth() == test1(p -> p.getMaxHealth()));

		view(CameraType.THIRD_PERSON_FRONT, 0, 5);
		charge(100);
		ctx.waitTicks(10);
		shot("20d_suit_charged");
		view(CameraType.FIRST_PERSON, 180, 5);
		ctx.waitTicks(10);
		shot("20e_charged_first_person");

		check("too little energy: nothing", burst(10) == 0f);
		float weak = burst(30), strong = burst(100);
		check("the burst hurts with what was kept (" + weak + " then " + strong + ")", weak > 2f && strong > weak * 1.7f && strong < 16f);
		check("and empties the suit", kinetic() == 0f);
		target(-3);
		view(CameraType.THIRD_PERSON_BACK, 160, 12);
		charge(100);
		tap(InputConstants.KEY_G, 1);
		for (int i = 0; i < 4; i++) {
			shot("20f_burst_" + i);
			ctx.waitTicks(3);
		}

		target(-3);
		view(CameraType.THIRD_PERSON_BACK, 160, 8);
		hp = health();
		tap(InputConstants.KEY_R, 1);
		shot("20g_claws");
		ctx.waitTicks(2);
		shot("20h_claws");
		check("the claws hurt (" + (hp - health()) + ")", health() < hp - 4f);

		server(p -> maxOut(p, PantherAbilities.PATH));
		refill();
		target(-6);
		view(CameraType.THIRD_PERSON_BACK, 180, -5);
		hp = health();
		tap(InputConstants.KEY_V, 5);
		shot("20i_pounce");
		ctx.waitTicks(20);
		check("the pounce lands on its prey (" + (hp - health()) + ")", health() < hp && playerZ() < -2);
		clearTargets();

		// Off a wall, in the air.
		command("fill 58 " + y + " -2 63 " + (y + 9) + " -2 minecraft:stone");
		refill();
		view(CameraType.THIRD_PERSON_BACK, 180, -60);
		command("tp @a 60.5 " + (y + 1) + " -0.68 180 -60");
		tap(InputConstants.KEY_V, 5);
		double first = playerY();
		ctx.waitTicks(16);
		double low = playerY();
		tap(InputConstants.KEY_V, 5);
		check("leaps again from a wall (" + first + ", " + low + ", " + playerY() + ")", playerY() > low + 0.8);
		command("fill 58 " + y + " -2 63 " + (y + 9) + " -2 minecraft:air");
		ctx.waitTicks(20);

		refill();
		target(-12);
		command("fill 58 " + y + " -8 63 " + (y + 3) + " -8 minecraft:stone");
		command("time set midnight");
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(InputConstants.KEY_Z, 10);
		shot("20j_night_hunt");
		check("sees in the dark", test(p -> p.hasEffect(MobEffects.NIGHT_VISION)));
		command("time set noon");
		command("fill 58 " + y + " -8 63 " + (y + 3) + " -8 minecraft:air");

		// Someone else's suit is only cloth of metal; two heroes at once keep their own keys.
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE));
		target(-2);
		view(CameraType.FIRST_PERSON, 180, 5);
		ctx.waitTicks(10);
		blow(8);
		hp = health();
		tap(InputConstants.KEY_R, 4);
		check("the suit serves nobody else", health() == hp && kinetic() == 0f);
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "soldier");
			HeroPowers.grantPath(p, "thor");
			HeroPowers.grantPath(p, "panther");
		});
		wear(Phase3Suits.BLACK_PANTHER);
		charge(100);
		target(-2);
		hp = health();
		tap(InputConstants.KEY_G, 5);
		check("with other powers too, the suit answers first", health() < hp);
		check("a soldier's strength is not added twice", test(p -> p.getSpeed() < 0.13));
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
		});
		ctx.waitTicks(12);
		check("taken off, the suit keeps nothing", kinetic() == 0f && test(p -> p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()));
		clearTargets();
		structure("vibranium_meteorite", 160, Phase3Blocks.HEART_SHAPED_HERB);
		finish();
	}

	private float test1(java.util.function.Function<net.minecraft.server.level.ServerPlayer, Float> value) {
		return sp.getServer().computeOnServer(s -> value.apply(s.getPlayerList().getPlayers().getFirst()));
	}
}
