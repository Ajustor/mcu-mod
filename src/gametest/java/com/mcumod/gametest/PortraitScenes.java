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
import com.mcumod.phases.phase3.entity.Outworlder;
import com.mcumod.phases.phase3.morag.MoragEntities;
import com.mcumod.phases.phase3.morag.Sakaaran;
import com.mcumod.phases.phase3.svartalfheim.DarkElf;
import com.mcumod.phases.phase3.svartalfheim.Malekith;
import com.mcumod.phases.phase3.svartalfheim.SvartalfEntities;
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

		if ("costumes".equals(Played.part())) {
			costumes();
			return;
		}
		if ("hydra".equals(Played.part())) {
			for (var type : List.of(StoryEntities.HYDRA_RIFLEMAN, StoryEntities.HYDRA_HEAVY, StoryEntities.HYDRA_OFFICER, StoryEntities.RED_SKULL)) soldier(type);
			return;
		}
		if ("agents".equals(Played.part())) {
			agents();
			return;
		}
		if ("story".equals(Played.part())) {
			leaders();
			return;
		}
		if ("outworld".equals(Played.part())) {
			outworld();
			return;
		}
		boolean heroes = "heroes".equals(Played.part()); // without the suits of Stark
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

	/** The four faces of the agents of S.H.I.E.L.D., what each of them may be doing, the one the scepter holds and the one who is tied up. */
	private void agents() {
		for (float yaw : new float[]{0, 180, 40, -40}) {
			crowd(p -> {
				for (int i = 0; i < Trooper.FACES; i++) stand(p, StoryEntities.SHIELD_AGENT, (i - 2) * 1.25, 0, yaw, i);
				stand(p, StoryEntities.HYDRA_OFFICER, 2 * 1.25, 0, yaw, 0);
			}, "agents_" + (int) yaw, 5, 2);
		}
		for (int action : new int[]{Trooper.AIM, Trooper.RADIO, Trooper.NONE}) {
			crowd(p -> {
				for (int i = 0; i < Trooper.FACES; i++) {
					Trooper one = stand(p, StoryEntities.SHIELD_AGENT, (i - 1.5) * 1.6, 0, new float[]{0, 35, -60, 180}[i], i);
					one.setLeftHanded(i % 2 == 1);
					one.act(action);
					if (action == Trooper.NONE) one.hurtTime = one.hurtDuration = 10;
					if (action == Trooper.NONE) p.level().broadcastDamageEvent(one, p.level().damageSources().generic());
				}
			}, "agents_" + (action == Trooper.AIM ? "aiming" : action == Trooper.RADIO ? "radio" : "hurt"), action == Trooper.NONE ? 3 : 12, 2);
		}
		walk(StoryEntities.SHIELD_AGENT, "agents_walking");
		for (int action : new int[]{Trooper.NONE, Trooper.DAZED}) crowd(p -> {
			for (int i = 0; i < Trooper.FACES; i++) stand(p, StoryEntities.ENTHRALLED_AGENT, (i - 1.5) * 1.6, 0, new float[]{0, 35, -40, 180}[i], i).act(action);
		}, "enthralled_" + action, 12, 2);
		for (boolean bound : new boolean[]{true, false}) crowd(p -> {
			for (int i = 0; i < Trooper.FACES; i++) {
				var one = (com.mcumod.phases.contract.entity.Captive) stand(p, com.mcumod.phases.contract.ContractEntities.CAPTIVE_AGENT, (i - 1.5) * 1.6, 0, new float[]{0, 40, -60, 180}[i], i);
				one.bind();
				if (bound) continue;
				one.free();
				one.setNoAi(true);
				one.act(i % 2 == 0 ? Trooper.AIM : Trooper.NONE);
			}
		}, bound ? "captive_bound" : "captive_free", 12, bound ? 14 : 2);
		// One of each, as far as they must be told from each other, by day and by night.
		for (String time : new String[]{"noon", "midnight"}) {
			command("time set " + time);
			ctx.runOnClient(mc -> mc.options.fov().set(70));
			server(p -> {
				reset(p);
				stand(p, StoryEntities.SHIELD_AGENT, -1, -4, 0, 0);
				stand(p, StoryEntities.ENTHRALLED_AGENT, 1, -4, 0, 0);
			});
			command("tp @a 60.5 " + y + " 7.3 180 0");
			ctx.waitTicks(20);
			picture("fifteen_blocks_" + time);
			clear();
			ctx.runOnClient(mc -> mc.options.fov().set(40));
		}
		command("time set noon");
	}

	/** The senior agent, Nick Fury, Loki and his double: turned around, their faces, what they may be doing, and as they walk. */
	private void leaders() {
		for (var type : List.of(StoryEntities.SHIELD_SENIOR_AGENT, StoryEntities.NICK_FURY, StoryEntities.LOKI)) {
			String name = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
			crowd(p -> {
				for (int i = 0; i < 4; i++) stand(p, type, (i - 1.5) * 1.6, 0, new float[]{0, 40, -90, 180}[i], 0);
			}, name, 5, 2);
			server(p -> {
				reset(p);
				stand(p, type, 0, 0, 0, 0);
				stand(p, type, 1.1, 0.2, 35, 0);
			});
			command("tp @a 61 " + y + " -1.2 180 -2");
			ctx.waitTicks(12);
			picture(name + "_face");
			clear();
			walk(type, name + "_walking");
		}
		crowd(p -> {
			stand(p, StoryEntities.SHIELD_AGENT, -2.4, 0, 0, 0);
			stand(p, StoryEntities.SHIELD_SENIOR_AGENT, -0.8, 0, 0, 0);
			stand(p, StoryEntities.SHIELD_SENIOR_AGENT, 0.8, 0, 180, 0);
			stand(p, StoryEntities.SHIELD_AGENT, 2.4, 0, 180, 0);
		}, "senior_and_agent", 5, 2);
		crowd(p -> {
			int[] actions = {Trooper.AIM, Trooper.RADIO, Trooper.AIM};
			for (int i = 0; i < 3; i++) stand(p, StoryEntities.SHIELD_SENIOR_AGENT, (i - 1) * 1.7, 0, new float[]{35, 0, -60}[i], 0).act(actions[i]);
		}, "senior_doing", 12, 2);
		crowd(p -> {
			for (int i = 0; i < 4; i++) stand(p, i % 2 == 0 ? StoryEntities.LOKI : StoryEntities.LOKI_DOUBLE, (i - 1.5) * 1.6, 0, i < 2 ? 0 : 180, 0);
		}, "loki_and_double", 12, 2);
		int[][] doing = {{Trooper.AIM, Trooper.WIND_UP, Trooper.LUNGE, Trooper.THROW}, {Trooper.SWAY, Trooper.SPLIT, Trooper.STAGGER, Trooper.BEAM}, {Trooper.CHARGE, Trooper.BURST, Trooper.DAZED, Trooper.AWAKEN}};
		for (int row = 0; row < doing.length; row++) for (float yaw : new float[]{30, 150}) {
			int[] actions = doing[row];
			crowd(p -> {
				for (int i = 0; i < 4; i++) stand(p, StoryEntities.LOKI, (i - 1.5) * 1.8, 0, yaw, 0).act(actions[i]);
			}, "loki_doing_" + row + "_" + (int) yaw, 14, 2);
		}
		crowd(p -> {
			var types = List.of(StoryEntities.SHIELD_SENIOR_AGENT, StoryEntities.NICK_FURY, StoryEntities.LOKI, StoryEntities.HYDRA_OFFICER);
			for (int i = 0; i < 4; i++) stand(p, types.get(i), (i - 1.5) * 1.5, 0, 0, 0);
		}, "lineup", 5, 2);
		// Told from the others at twenty blocks.
		ctx.runOnClient(mc -> mc.options.fov().set(70));
		server(p -> {
			reset(p);
			for (int i = 0; i < 4; i++) stand(p, i == 1 ? StoryEntities.SHIELD_SENIOR_AGENT : StoryEntities.SHIELD_AGENT, (i - 1.5) * 1.8, -4, i == 3 ? 180 : 0, i);
		});
		command("tp @a 60.5 " + y + " 12.3 180 0");
		ctx.waitTicks(20);
		picture("twenty_blocks");
		clear();
		ctx.runOnClient(mc -> mc.options.fov().set(40));
	}

	/** One of those of Morag or of the Dark Elves, and what is particular to it. */
	private record Outsider(String name, EntityType<? extends Outworlder> type, int look, java.util.function.Consumer<Outworlder> with) {
	}

	private static final Outsider KORATH = new Outsider("korath", MoragEntities.KORATH, 0, one -> { }), MALEKITH = new Outsider("malekith", SvartalfEntities.MALEKITH, 0, one -> { }),
			AETHER = new Outsider("malekith_aether", SvartalfEntities.MALEKITH, 0, one -> ((Malekith) one).setAether(true)), ELF = new Outsider("dark_elf", SvartalfEntities.DARK_ELF, 0, one -> { }),
			RIFLE_ELF = new Outsider("dark_elf_rifle", SvartalfEntities.DARK_ELF, 0, one -> ((DarkElf) one).arm(true));
	private static final List<Outsider> SAKAARANS = java.util.stream.IntStream.range(0, Sakaaran.LOOKS).mapToObj(i -> new Outsider("sakaaran_" + i, MoragEntities.SAKAARAN, i, one -> { })).toList();
	private static final float[] AROUND = {0, 40, -90, 180};

	private Outworlder stand(net.minecraft.server.level.ServerPlayer p, Outsider who, double x, double back, float yaw) {
		Outworlder one = (Outworlder) stand(p, who.type, x, back, yaw, new java.util.UUID(java.util.UUID.randomUUID().getMostSignificantBits(), who.look));
		who.with.accept(one);
		return one;
	}

	/** Korath, the Sakaarans, Malekith and his soldiers: turned around, their faces, walking, aiming, striking, then what may happen to them, and beside those one knows. */
	private void outworld() {
		List<Outsider> all = List.of(KORATH, SAKAARANS.get(0), MALEKITH, AETHER, ELF, RIFLE_ELF);
		nearer = 1.2;
		for (Outsider who : all) {
			crowd(p -> {
				for (int i = 0; i < 4; i++) stand(p, who, (i - 1.5) * 1.6, 0, AROUND[i]);
			}, who.name, 5, 2);
			server(p -> {
				reset(p);
				stand(p, who, 0, 0, 0);
				stand(p, who, 1.2, 0.2, 35);
			});
			command("tp @a 61 " + y + " -1.2 180 -2");
			ctx.waitTicks(12);
			picture(who.name + "_face");
			clear();
			walk(p -> {
				for (int i = 0; i < 4; i++) walkers.add(stand(p, who, WALK_X[i], WALK_BACK[i], WALK_YAW[i]));
			}, who.name + "_walking");
			crowd(p -> {
				for (int i = 0; i < 4; i++) {
					Outworlder one = stand(p, who, (i - 1.5) * 1.7, 0, AROUND[i]);
					one.setXRot(new float[]{0, -30, 25, 0}[i]);
					if (i == 1) one.setYHeadRot(75);
					one.act(Trooper.AIM);
				}
			}, who.name + "_aiming", 12, 2);
			for (int time : new int[]{Outworlder.STRIKE_SIGN - 5, Outworlder.STRIKE_SIGN + 1}) crowd(p -> {
				for (int i = 0; i < 4; i++) stand(p, who, (i - 1.5) * 1.7, 0, AROUND[i]).act(Outworlder.STRIKE);
			}, who.name + (time < Outworlder.STRIKE_SIGN ? "_raising" : "_striking"), time, 2);
		}
		for (float yaw : new float[]{0, 180, 40}) crowd(p -> {
			for (int i = 0; i < Sakaaran.LOOKS; i++) stand(p, SAKAARANS.get(i), (i - 1) * 1.5, 0, yaw);
		}, "sakaarans_" + (int) yaw, 5, 2);
		List<Outsider> four = List.of(KORATH, SAKAARANS.get(2), AETHER, ELF);
		crowd(p -> {
			for (int i = 0; i < 4; i++) {
				Outworlder one = stand(p, four.get(i), (i - 1.5) * 1.7, 0, 30);
				one.hurtTime = one.hurtDuration = 10;
				p.level().broadcastDamageEvent(one, p.level().damageSources().generic());
			}
		}, "outworld_hurt", 3, 2);
		for (int time : new int[]{9, 16}) crowd(p -> {
			for (int i = 0; i < 4; i++) stand(p, four.get(i), (i - 1.5) * 2, 0, 30).setHealth(0);
		}, "outworld_dead_" + time, time, 14);
		crowd(p -> {
			for (int i = 0; i < 4; i++) stand(p, four.get(i), (i - 1.5) * 1.7, 0, 30).setInvisible(i % 2 == 0);
		}, "outworld_two_invisible", 5, 2);
		crowd(p -> {
			for (int i = 0; i < 4; i++) stand(p, four.get(i), (i - 1.5) * 1.7, 0, 30).act(Trooper.STAGGER);
		}, "outworld_staggered", 12, 2);
		// Beside those one knows.
		nearer = 0;
		crowd(p -> {
			stand(p, StoryEntities.NICK_FURY, -3, 0, 0, 0);
			for (int i = 0; i < 3; i++) stand(p, List.of(KORATH, SAKAARANS.get(0), MALEKITH).get(i), (i - 1) * 1.5, 0, 0);
			stand(p, StoryEntities.LOKI, 3, 0, 0, 0);
		}, "outworld_lineup", 5, 2);
		crowd(p -> {
			stand(p, StoryEntities.RED_SKULL, -3, 0, 0, 0);
			for (int i = 0; i < 3; i++) stand(p, List.of(ELF, AETHER, RIFLE_ELF).get(i), (i - 1) * 1.5, 0, 0);
			stand(p, StoryEntities.LOKI, 3, 0, 0, 0);
		}, "outworld_lineup_elves", 5, 2);
		for (String time : new String[]{"noon", "midnight"}) {
			command("time set " + time);
			ctx.runOnClient(mc -> mc.options.fov().set(70));
			server(p -> {
				reset(p);
				for (int i = 0; i < all.size(); i++) stand(p, all.get(i), (i - 2.5) * 1.8, -4, i % 2 == 0 ? 0 : 25);
			});
			command("tp @a 60.5 " + y + " 12.3 180 0");
			ctx.waitTicks(20);
			picture("outworld_twenty_blocks_" + time);
			clear();
			ctx.runOnClient(mc -> mc.options.fov().set(40));
			if (time.equals("midnight")) crowd(p -> {
				for (int i = 0; i < 4; i++) stand(p, four.get(i), (i - 1.5) * 1.7, 0, 20);
			}, "outworld_midnight", 5, 2);
		}
		command("time set noon");
	}

	/** @param x and back: from the middle of the picture, in blocks */
	private Trooper stand(net.minecraft.server.level.ServerPlayer p, EntityType<? extends Trooper> type, double x, double back, float yaw, int face) {
		java.util.UUID id = java.util.UUID.randomUUID();
		return stand(p, type, x, back, yaw, new java.util.UUID(id.getMostSignificantBits(), id.getLeastSignificantBits() & -Trooper.FACES | face));
	}

	private Trooper stand(net.minecraft.server.level.ServerPlayer p, EntityType<? extends Trooper> type, double x, double back, float yaw, java.util.UUID id) {
		Trooper one = type.create(p.level(), EntitySpawnReason.EVENT);
		one.setUUID(id);
		one.setNoAi(true);
		one.setPos(60.5 + x, y, 0.5 - 4.2 + back);
		one.setYRot(yaw);
		one.setYHeadRot(yaw);
		one.setYBodyRot(yaw);
		p.level().addFreshEntity(one);
		return one;
	}

	/** Four of them on their way: from the side, from behind and towards us. */
	private void walk(EntityType<? extends Trooper> type, String name) {
		walk(p -> {
			for (int i = 0; i < 4; i++) walkers.add(stand(p, type, WALK_X[i], WALK_BACK[i], WALK_YAW[i], i));
		}, name);
	}

	private static final double[] WALK_X = {-3.4, 2.6, 0.7, 2.2}, WALK_BACK = {0, -1.8, 0.6, -2.6};
	private static final float[] WALK_YAW = {-90, 90, 180, 0};
	private final List<Trooper> walkers = new java.util.ArrayList<>();

	private void walk(java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> who, String name) {
		view(CameraType.FIRST_PERSON, 180, 2);
		server(p -> {
			reset(p);
			walkers.clear();
			who.accept(p);
		});
		command("tp @a 60.5 " + y + " 2.8 180 7");
		ctx.waitTicks(5);
		for (int i = 0; i < 12; i++) {
			server(p -> walkers.forEach(one -> {
				double yaw = Math.toRadians(WALK_YAW[walkers.indexOf(one)]);
				one.setNoAi(false);
				one.getMoveControl().setWantedPosition(one.getX() - 3 * Math.sin(yaw), one.getY(), one.getZ() + 3 * Math.cos(yaw), 1);
			}));
			ctx.waitTicks(1);
		}
		picture(name);
		clear();
	}

	/** By how much the camera comes nearer to a crowd. */
	private double nearer;

	private void crowd(java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> who, String name, int ticks, int pitch) {
		view(CameraType.FIRST_PERSON, 180, pitch);
		server(p -> {
			reset(p);
			who.accept(p);
		});
		command("tp @a 60.5 " + y + " " + (2.8 - nearer) + " 180 " + (pitch + 5));
		ctx.waitTicks(ticks);
		picture(name);
		clear();
	}

	private void clear() {
		server(p -> p.level().getEntitiesOfClass(Trooper.class, p.getBoundingBox().inflate(40)).forEach(e -> e.discard()));
		ctx.waitTicks(2);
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
		tap(Keys.PRIMARY, 2);
		picture("power_iron_man_repulsor");

		hero("soldier", Phase1Items.VIBRANIUM_SHIELD, null);
		server(p -> wear(p, Costumes.CAPTAIN_AMERICA));
		view(CameraType.THIRD_PERSON_BACK, 215, 14);
		tap(Keys.SECONDARY, 6);
		picture("power_captain_america_slam");

		hero("thor", Phase1Items.MJOLNIR, null);
		server(p -> wear(p, Costumes.ASGARDIAN));
		golem(60.5, -6);
		view(CameraType.THIRD_PERSON_BACK, 180, 8);
		tap(Keys.PRIMARY, 3);
		picture("power_thor_lightning");
		clearTargets();

		hero("hulk", null, null);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(HulkAbilities.RAGE, 100f)));
		ctx.waitTicks(45);
		view(CameraType.THIRD_PERSON_FRONT, 150, 5);
		tap(Keys.ULTIMATE, 1);
		for (int i = 0; i < 16; i++) {
			picture("becoming_hulk");
			ctx.waitTicks(3);
		}
		tap(Keys.PRIMARY, 3);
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
		ctx.getInput().holdKey(Keys.SECONDARY);
		ctx.waitTicks(9);
		picture("power_doctor_strange_mandala");
		ctx.getInput().releaseKey(Keys.SECONDARY);
	}
}
