package com.mcumod.gametest;

import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.entity.StoryEntities;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.registries.BuiltInRegistries;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Costumes;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** One picture of every character, seen from three sides, then the heroes using a power. Pictures only, no checks. */
class PortraitScenes extends HeroScenes {

	private int number;

	PortraitScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		command("fill 45 " + (y - 1) + " -9 76 " + (y - 1) + " 12 minecraft:smooth_stone");
		command("fill 45 " + y + " -9 76 " + (y + 14) + " -9 minecraft:light_gray_concrete");
		ctx.getInput().resizeWindow(1600, 900);
		ctx.runOnClient(mc -> mc.options.fov().set(40));
		if (!ctx.computeOnClient(mc -> mc.gui.hud.isHidden())) ctx.runOnClient(mc -> mc.gui.hud.toggle());
		check("no interface on the pictures", ctx.computeOnClient(mc -> mc.gui.hud.isHidden()));

		if ("costumes".equals(System.getenv("MCU_PART"))) {
			costumes();
			return;
		}
		if ("hydra".equals(System.getenv("MCU_PART"))) {
			for (var type : List.of(StoryEntities.HYDRA_RIFLEMAN, StoryEntities.HYDRA_HEAVY, StoryEntities.HYDRA_OFFICER, StoryEntities.RED_SKULL)) soldier(type);
			return;
		}
		if ("story".equals(System.getenv("MCU_PART"))) {
			for (var type : List.of(StoryEntities.SHIELD_AGENT, StoryEntities.ENTHRALLED_AGENT, StoryEntities.NICK_FURY, StoryEntities.LOKI)) soldier(type);
			return;
		}
		boolean heroes = "heroes".equals(System.getenv("MCU_PART")); // without the suits of Stark
		for (SuitDefinition suit : heroes ? List.<SuitDefinition>of() : List.of(Phase1Suits.PROTOTYPE_RIG, Phase1Suits.MARK_I, Phase1Suits.MARK_II, Phase1Suits.MARK_III,
				Phase1Suits.MARK_IV, Phase1Suits.MARK_V, Phase1Suits.MARK_VI, Phase1Suits.MARK_VII, Phase1Suits.MARK_VIII,
				Phase1Suits.MARK_IX, Phase1Suits.MARK_X, Phase2Suits.MARK_42, Phase2Suits.MARK_43, com.mcumod.phases.phase3.item.Phase3Suits.MARK_45, com.mcumod.phases.phase3.item.Phase3Suits.MARK_85, Phase2Suits.HULKBUSTER)) {
			portrait("iron_man_" + suit.id(), HeroProfile.NONE.with(HeroProfile.IRON_MAN), suit, null, null);
		}
		portrait("captain_america", HeroProfile.NONE.with("soldier"), Costumes.CAPTAIN_AMERICA, Phase1Items.VIBRANIUM_SHIELD, null);
		portrait("thor", HeroProfile.NONE.with("thor"), Costumes.ASGARDIAN, Phase1Items.MJOLNIR, null);
		portrait("hulk", HeroProfile.NONE.with("hulk").withTransformed(true), null, null, null);
		portrait("doctor_strange", HeroProfile.NONE.with("mystic"), Costumes.MYSTIC_ROBES, Phase2Items.SLING_RING, null);
		portrait("shield_agent", HeroProfile.NONE.with("agent"), Costumes.SHIELD_SUIT, Phase2Items.WIDOW_BITE, Phase2Items.GRAPPLE_GUN);
		portrait("black_panther", HeroProfile.NONE.with("panther"), com.mcumod.phases.phase3.item.Phase3Suits.BLACK_PANTHER, null, null);
		portrait("spider_man", HeroProfile.NONE.with("spider"), com.mcumod.phases.phase3.item.Phase3Suits.SPIDER_MAN, null, null);
		portrait("iron_spider", HeroProfile.NONE.with("spider"), com.mcumod.phases.phase3.item.Phase3Suits.IRON_SPIDER, null, null);
		portrait("wasp", HeroProfile.NONE.with("ant_man"), com.mcumod.phases.phase3.item.Phase3Suits.WASP, null, null);
		portrait("ant_man", HeroProfile.NONE.with("ant_man"), com.mcumod.phases.phase3.item.Phase3Suits.ANT_MAN, null, null);
		powers();
	}

	/** With the Cloak of Levitation on the back, over the costume. */
	private boolean cloaked;

	/** The costumes of the others alone: turned around, then the hand of whoever wears them, crouching, and the cloak over nothing. */
	private void costumes() {
		List<SuitDefinition> all = List.of(Costumes.CAPTAIN_AMERICA, Costumes.ASGARDIAN, Costumes.MYSTIC_ROBES, Costumes.SHIELD_SUIT,
				com.mcumod.phases.phase3.item.Phase3Suits.BLACK_PANTHER, com.mcumod.phases.phase3.item.Phase3Suits.SPIDER_MAN,
				com.mcumod.phases.phase3.item.Phase3Suits.ANT_MAN, com.mcumod.phases.phase3.item.Phase3Suits.IRON_SPIDER, com.mcumod.phases.phase3.item.Phase3Suits.WASP, Phase2Suits.CLOAK);
		for (SuitDefinition suit : all) portrait(suit.id(), HeroProfile.NONE, suit, null, null);
		cloaked = true;
		for (SuitDefinition suit : all) if (suit != Phase2Suits.CLOAK) portrait("cloak_over_" + suit.id(), HeroProfile.NONE, suit, null, null);
		cloaked = false;
		for (SuitDefinition suit : all) {
			server(p -> {
				reset(p);
				wear(p, suit);
			});
			view(CameraType.THIRD_PERSON_BACK, 180, 10);
			ctx.getInput().holdKey(o -> o.keyShift);
			ctx.waitTicks(10);
			picture("crouching_" + suit.id());
			ctx.getInput().releaseKey(o -> o.keyShift);
			ctx.runOnClient(mc -> mc.gui.hud.toggle()); // the hand goes with the interface
			view(CameraType.FIRST_PERSON, 180, 5);
			ctx.waitTicks(15);
			picture("hand_" + suit.id());
			ctx.runOnClient(mc -> mc.gui.hud.toggle());
		}
	}

	private void portrait(String name, HeroProfile profile, SuitDefinition suit, Item main, Item off) {
		float size = suit == Phase2Suits.HULKBUSTER ? 1.65f : profile.transformed() ? 1.55f : 1f;
		server(p -> {
			reset(p);
			float[] yaws = {0f, 40f, 180f};
			for (int i = 0; i < yaws.length; i++) {
				Mannequin m = EntityTypes.MANNEQUIN.create(p.level(), EntitySpawnReason.COMMAND);
				m.getAttribute(Attributes.SCALE).setBaseValue(size);
				m.setPos(60.5 + (i - 1) * 1.45 * size, y, 0.5 - 4.2 * size);
				m.setYRot(yaws[i]);
				m.setYHeadRot(yaws[i]);
				m.setYBodyRot(yaws[i]);
				if (suit != null) for (SuitPiece piece : SuitPiece.values()) {
					Item item = Phase1Items.SUITS.get(suit.id()).get(piece);
					if (item != null) m.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(item));
				}
				if (main != null) m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(main));
				if (off != null) m.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(off));
				m.setAttached(McuAttachments.HERO_PROFILE, profile);
				if (cloaked || suit == Costumes.MYSTIC_ROBES && !profile.equals(HeroProfile.NONE)) m.setAttached(McuAttachments.CLOAKED, true);
				p.level().addFreshEntity(m);
			}
		});
		view(CameraType.FIRST_PERSON, 180, size > 1f ? 2 : 9);
		picture(name);
		server(p -> p.level().getEntities(EntityTypes.MANNEQUIN, e -> true).forEach(e -> e.discard()));
	}

	/** One of HYDRA's, or of the others of the story, from three sides, then aiming. */
	private void soldier(EntityType<? extends Trooper> type) {
		String name = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
		for (int action : new int[]{Trooper.NONE, Trooper.AIM}) {
			server(p -> {
				reset(p);
				float[] yaws = {0f, 40f, 180f};
				for (int i = 0; i < yaws.length; i++) {
					Trooper one = type.create(p.level(), EntitySpawnReason.EVENT);
					one.finalizeSpawn(p.level(), p.level().getCurrentDifficultyAt(p.blockPosition()), EntitySpawnReason.EVENT, null);
					one.setNoAi(true);
					one.setPos(60.5 + (i - 1) * 1.45, y, 0.5 - 4.2);
					one.setYRot(yaws[i]);
					one.setYHeadRot(yaws[i]);
					one.setYBodyRot(yaws[i]);
					p.level().addFreshEntity(one);
					one.act(action);
				}
			});
			view(CameraType.FIRST_PERSON, 180, 9);
			ctx.waitTicks(10);
			picture(name + (action == Trooper.NONE ? "" : "_aiming"));
			server(p -> p.level().getEntities(type, e -> true).forEach(e -> e.discard()));
		}
	}

	private void picture(String name) {
		shot(String.format("%02d_%s", ++number, name));
	}

	private void hero(String path, Item main, Item off) {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(1000));
			HeroPowers.grantPath(p, path);
			maxOut(p, path);
			if (main != null) p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(main));
			if (off != null) p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(off));
		});
		ctx.waitTicks(30);
		refill();
	}

	private static void wear(net.minecraft.server.level.ServerPlayer p, SuitDefinition suit) {
		for (SuitPiece piece : suit.pieces()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(suit, piece)));
	}

	private void powers() {
		ctx.runOnClient(mc -> mc.options.fov().set(55));
		hero("iron_man", null, null);
		server(p -> dress(p, Phase1Suits.MARK_III));
		view(CameraType.THIRD_PERSON_FRONT, 150, 5);
		ctx.waitTicks(25);
		refill();
		tap(InputConstants.KEY_R, 2);
		picture("power_iron_man_repulsor");

		hero("soldier", Phase1Items.VIBRANIUM_SHIELD, null);
		server(p -> wear(p, Costumes.CAPTAIN_AMERICA));
		view(CameraType.THIRD_PERSON_BACK, 215, 14);
		tap(InputConstants.KEY_G, 6);
		picture("power_captain_america_slam");

		hero("thor", Phase1Items.MJOLNIR, null);
		server(p -> wear(p, Costumes.ASGARDIAN));
		golem(60.5, -6);
		view(CameraType.THIRD_PERSON_BACK, 180, 8);
		tap(InputConstants.KEY_R, 3);
		picture("power_thor_lightning");
		clearTargets();

		hero("hulk", null, null);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(HulkAbilities.RAGE, 100f)));
		ctx.waitTicks(45);
		view(CameraType.THIRD_PERSON_FRONT, 150, 5);
		tap(InputConstants.KEY_Z, 1);
		for (int i = 0; i < 16; i++) {
			picture("becoming_hulk");
			ctx.waitTicks(3);
		}
		tap(InputConstants.KEY_R, 3);
		picture("power_hulk_thunderclap");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		ctx.waitTicks(25);
		ctx.runOnClient(mc -> mc.gui.hud.toggle()); // the hand goes with the interface
		ctx.waitTicks(3);
		picture("hulk_first_person");
		ctx.runOnClient(mc -> mc.gui.hud.toggle());
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		server(HulkAbilities::calm);
		for (int i = 0; i < 8; i++) {
			ctx.waitTicks(4);
			picture("calming_down");
		}

		hero("mystic", Phase2Items.SLING_RING, null);
		server(p -> {
			wear(p, Costumes.MYSTIC_ROBES);
			com.mcumod.phases.phase2.gear.Gear.set(p, com.mcumod.phases.phase2.gear.GearSlot.BACK, new ItemStack(Phase1Items.piece(Phase2Suits.CLOAK, SuitPiece.CHEST)));
		});
		view(CameraType.THIRD_PERSON_FRONT, 150, 5);
		ctx.getInput().holdKey(InputConstants.KEY_G);
		ctx.waitTicks(9);
		picture("power_doctor_strange_mandala");
		ctx.getInput().releaseKey(InputConstants.KEY_G);
	}
}
