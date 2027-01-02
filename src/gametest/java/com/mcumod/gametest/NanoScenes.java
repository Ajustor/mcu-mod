package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Costumes;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/** The Mark 50: out of its housing and back, its four weapons, its repairs. */
final class NanoScenes extends HeroScenes {

	NanoScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void run() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		command("time set noon");
		String only = Played.part();
		if (only == null || only.isEmpty() || only.equals("more")) more();
		if ("more".equals(only)) {
			McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
		if (only == null || only.isEmpty() || only.equals("parts")) parts();
		if ("parts".equals(only)) {
			McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) {
				pieces.add(new ItemStack(Phase1Items.piece(Phase3Suits.MARK_50, piece)));
				p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(Costumes.CAPTAIN_AMERICA, piece)));
			}
			ItemStack housing = new ItemStack(Phase3Items.NANO_HOUSING);
			housing.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces));
			p.getInventory().setItem(5, housing);
			p.setAttached(McuAttachments.ARC_REACTOR, 0);
		});
		command("tp @a 60.5 " + (int) Math.round(playerY()) + " -1.5 180 5");
		look(CameraType.THIRD_PERSON_FRONT, 5);
		ctx.waitTicks(15);
		tap(Keys.SLOT_5, 10);
		check("not with the first reactor", wears(Costumes.CAPTAIN_AMERICA) && loaded());
		server(p -> p.setAttached(McuAttachments.ARC_REACTOR, ArcReactor.NANOTECH.ordinal()));
		ctx.waitTicks(60);
		refill();
		tap(Keys.SLOT_5, 4);
		for (int i = 1; i <= 5; i++) {
			shot("50_forming_" + i);
			ctx.waitTicks(4);
		}
		ctx.waitTicks(12);
		shot("50_formed");
		check("it came out over the uniform", wears(Phase3Suits.MARK_50) && !loaded());

		// Weapons.
		look(CameraType.FIRST_PERSON, 5);
		refill();
		weapon("blade", 5, -4.6, 9);
		weapon("shield", 0, -4.6, 0);
		weapon("cannon", 5, -14, 15);
		command("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
		weapon("hammer", 5, -5, 9);
		command("item replace entity @a weapon.mainhand with minecraft:air");
		tap(Reserve.key(ctx, ActionSlot.SLOT_6), 4);
		tap(Reserve.key(ctx, ActionSlot.SLOT_6), 4);
		tap(Reserve.key(ctx, ActionSlot.SLOT_6), 8);
		check("and back to the blade", test(p -> NanoSuit.Weapon.of(p) == NanoSuit.Weapon.BLADE));
		clearTargets();

		// Repairs.
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).setDamageValue(300);
			p.setHealth(10);
		});
		ctx.waitTicks(100);
		int little = worn();
		check("worn, it does not mend itself (" + little + ")", little == 1200);
		core(true);
		ctx.waitTicks(100);
		little = worn();
		check("not even with what the core of Ultron taught (" + little + ")", little == 1200);
		core(false);
		refill();
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(NanoSuit.NANITES, 1000)));
		float health = ownHealth();
		tap(Reserve.key(ctx, ActionSlot.SLOT_7), 6);
		shot("50_repair");
		check("all of it at once (" + (little - worn()) + "), and its wearer (" + health + " to " + ownHealth() + ")", little - worn() > 400 && ownHealth() > health + 5);
		target(-4.6);
		ctx.waitTicks(15);
		for (int i = 1; i <= 4; i++) {
			server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(NanoSuit.NANITES, 1)));
			ctx.waitTicks(5);
			float before = health(), left = nanites();
			tap(Keys.SECONDARY, 6);
			check("no nanites, no blade, " + i + " (" + before + " to " + health() + ", nanites " + left + " to " + nanites() + ")", health() == before);
		}
		clearTargets();

		// Back into the housing.
		look(CameraType.THIRD_PERSON_FRONT, 5);
		ctx.waitTicks(60);
		refill();
		tap(Keys.SLOT_5, 3);
		ctx.waitTicks(6);
		shot("50_folding_1");
		check("still worn while it leaves", wears(Phase3Suits.MARK_50));
		ctx.waitTicks(7);
		shot("50_folding_2");
		ctx.waitTicks(20);
		shot("50_folded");
		check("the uniform underneath is back, the suit in its housing", wears(Costumes.CAPTAIN_AMERICA) && loaded());
		server(p -> {
			ItemStack housing = SuitCarrierItem.find(p, s -> SuitCarrierItem.isLoaded(s));
			var inside = SuitCarrierItem.contents(housing);
			inside.forEach(piece -> piece.setDamageValue(100));
			SuitCarrierItem.setContents(p, housing, inside);
		});
		ctx.waitTicks(230);
		int folded = housed();
		check("in there, it mends (" + folded + ")", folded < 400 && folded >= 320);
		core(true);
		ctx.waitTicks(230);
		int faster = folded - housed();
		check("and the core makes it faster (" + faster + ")", faster >= 120 && faster <= 180);
		core(false);
		check("nothing left behind", test(p -> p.getInventory().getNonEquipmentItems().stream().filter(s -> !s.isEmpty()).count() == 1));

		// Fresh from the crafting table: loose pieces and an empty housing.
		server(p -> {
			p.getInventory().clearContent();
			for (SuitPiece piece : SuitPiece.values()) p.getInventory().add(new ItemStack(Phase1Items.piece(Phase3Suits.MARK_50, piece)));
			p.getInventory().add(new ItemStack(Phase3Items.NANO_HOUSING));
		});
		ctx.waitTicks(60);
		check("not by hand", test(p -> {
			ItemStack helmet = new ItemStack(Phase1Items.piece(Phase3Suits.MARK_50, SuitPiece.HELMET));
			return p.inventoryMenu.slots.subList(5, 9).stream().noneMatch(s -> s.mayPlace(helmet));
		}));
		refill();
		tap(Keys.SLOT_5, 10);
		check("a new housing takes the pieces in", loaded() && test(p -> p.getInventory().getNonEquipmentItems().stream().filter(s -> !s.isEmpty()).count() == 1));

		// Worn on the belt.
		server(p -> {
			Gear.set(p, GearSlot.BELT_1, SuitCarrierItem.find(p, SuitCarrierItem::isLoaded).copy());
			p.getInventory().clearContent();
		});
		ctx.waitTicks(60);
		refill();
		tap(Keys.SLOT_5, 40);
		check("out of the belt", wears(Phase3Suits.MARK_50) && test(p -> !SuitCarrierItem.isLoaded(Gear.get(p, GearSlot.BELT_1))));
		ctx.waitTicks(30);
		refill();
		tap(Keys.SLOT_5, 45);
		check("and back into the belt", !wears(Phase3Suits.MARK_50) && test(p -> SuitCarrierItem.isLoaded(Gear.get(p, GearSlot.BELT_1))
				&& p.getInventory().getNonEquipmentItems().stream().allMatch(ItemStack::isEmpty)));
		server(p -> {
			p.getInventory().add(Gear.get(p, GearSlot.BELT_1).copy());
			Gear.set(p, GearSlot.BELT_1, ItemStack.EMPTY);
		});

		// Without the housing it cannot leave.
		ctx.waitTicks(60);
		refill();
		tap(Keys.SLOT_5, 40);
		command("clear @a mcu:nano_housing");
		ctx.waitTicks(40);
		refill();
		tap(Keys.SLOT_5, 45);
		check("no housing: it stays on", wears(Phase3Suits.MARK_50) && test(NanoSuit::armed));
		replaced(ActionSlot.SECONDARY, "weapon is", CameraType.THIRD_PERSON_FRONT);
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	/** Clamps, floating cannons, thrusters. */
	private void more() {
		prepare(null);
		command("tp @a 60.5 " + (int) Math.round(playerY()) + " -1.5 180 5");
		ctx.waitTicks(30);
		refill();
		tap(Keys.SLOT_5, 40);
		check("dressed", wears(Phase3Suits.MARK_50));
		double y = playerY();
		server(p -> p.setAttached(McuAttachments.NANO_WEAPON, NanoSuit.Weapon.CLAMPS.ordinal()));
		weaponOut("clamps", y, "minecraft:zombie 60.5 " + y + " -8.5 {Silent:1b,Tags:[\"foe\"],equipment:{head:{id:\"minecraft:iron_helmet\"}}}");
		double at = foe().getZ();
		ctx.waitTicks(40);
		check("held by the feet (" + at + " to " + foe().getZ() + ")", Math.abs(foe().getZ() - at) < 0.3 && restraints() == 1);
		look(CameraType.FIRST_PERSON, 15);
		ctx.waitTicks(3);
		shot("53_clamped");
		ctx.waitTicks(80);
		double after = foe().getZ();
		check("then free again (" + after + ")", restraints() == 0 && Math.abs(after - at) > 0.5);
		command("kill @e[tag=foe]");
		server(p -> p.setAttached(McuAttachments.NANO_WEAPON, NanoSuit.Weapon.SENTRIES.ordinal()));
		command("tp @a 60.5 " + y + " -1.5 180 5");
		for (int x = 59; x <= 62; x++) command("summon minecraft:iron_golem " + (x * 3 - 120.5) + " " + y + " -12 {NoAI:1b,Tags:[\"foe\"]}");
		weaponOut("sentries", y, null);
		ctx.waitTicks(20);
		int hurt = sp.getServer().computeOnServer(s -> (int) s.overworld().getEntities(net.minecraft.world.entity.EntityTypes.IRON_GOLEM, e -> e.getHealth() < e.getMaxHealth()).stream().count());
		check("each cannon has its own target (" + hurt + ")", hurt >= 2);
		command("kill @e[tag=foe]");
		command("tp @a 60.5 " + y + " -1.5 180 0");
		command("summon minecraft:zombie 60.5 " + y + " -5.5 {NoAI:1b,Silent:1b,Tags:[\"foe\"],equipment:{head:{id:\"minecraft:iron_helmet\"}}}");
		look(CameraType.THIRD_PERSON_BACK, 0);
		refill();
		ctx.waitTicks(20);
		float before = foe().getHealth();
		tap(Reserve.key(ctx, ActionSlot.SLOT_8), 5);
		shot("55_thrusters");
		ctx.waitTicks(15);
		double z = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getZ());
		check("thrown ahead (" + z + ")", z < -7);
		check("and through what was there (" + before + " to " + foe().getHealth() + ")", foe().getHealth() < before);
		command("kill @e[tag=foe]");
		command("tp @a 60.5 " + (y + 20) + " -1.5 180 0");
		server(p -> {
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		ctx.getInput().holdKey(Keys.SPRINT);
		ctx.getInput().holdKey(Keys.FORWARD);
		ctx.waitTicks(16);
		shot("55_fast_flight");
		ctx.getInput().releaseKey(Keys.FORWARD);
		ctx.getInput().releaseKey(Keys.SPRINT);
		// The rest starts from the ground, with the first weapon.
		server(p -> {
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
			p.setAttached(McuAttachments.NANO_WEAPON, NanoSuit.Weapon.BLADE.ordinal());
		});
		replaced(ActionSlot.SLOT_8, "thrusters are", CameraType.THIRD_PERSON_BACK);
		replaced(ActionSlot.SLOT_8, "thrusters are", CameraType.FIRST_PERSON);
		command("tp @a 60.5 " + y + " -1.5 180 0");
		ctx.waitTicks(10);
	}

	private void weaponOut(String name, double y, String foe) {
		if (foe != null) command("summon " + foe);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(NanoSuit.NANITES, 1000)));
		refill();
		look(CameraType.THIRD_PERSON_FRONT, 5);
		ctx.waitTicks(6);
		tap(Keys.SECONDARY, 8);
		shot("53_" + name);
	}

	private net.minecraft.world.entity.LivingEntity foe() {
		return sp.getServer().computeOnServer(s -> {
			for (var e : s.overworld().getAllEntities()) if (e instanceof net.minecraft.world.entity.LivingEntity foe && e.entityTags().contains("foe")) return foe;
			return null;
		});
	}

	private int restraints() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(com.mcumod.phases.phase2.entity.Phase2Entities.RESTRAINT, e -> true).size());
	}

	/** Ready with a full housing, over that suit or over nothing. */
	private void prepare(SuitDefinition under) {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack made = new ItemStack(Phase1Items.piece(Phase3Suits.MARK_50, piece));
				made.setDamageValue(7);
				pieces.add(made);
				if (under != null) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(under, piece)));
			}
			ItemStack housing = new ItemStack(Phase3Items.NANO_HOUSING);
			housing.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces));
			p.getInventory().setItem(5, housing);
			p.setAttached(McuAttachments.ARC_REACTOR, ArcReactor.NANOTECH.ordinal());
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(NanoSuit.NANITES, 100));
		});
		refill();
		ctx.waitTicks(15);
	}

	private void panel() {
		refill();
		ctx.getInput().holdKey(Keys.SNEAK);
		ctx.waitTicks(3);
		tap(Keys.SLOT_5, 3);
		ctx.getInput().releaseKey(Keys.SNEAK);
		check("crouching, the suit call opens the panel", ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.SuitPartsScreen));
	}

	/** Picks that number on the panel and closes it. */
	private void pick(int number, int wait) {
		panel();
		ctx.getInput().pressKey(InputConstants.KEY_1 + number - 1);
		ctx.waitTicks(1);
		tap(Keys.SLOT_5, 1);
		ctx.waitTicks(wait);
	}

	private boolean wearsExactly(SuitPart... parts) {
		return test(p -> NanoSuit.worn(p).equals(Set.of(parts)));
	}

	/** Pieces in the housing, as good as they went in. */
	private int stored() {
		return sp.getServer().computeOnServer(s -> {
			int whole = 0;
			for (ItemStack in : SuitCarrierItem.contents(SuitCarrierItem.find(me(s), i -> i.is(Phase3Items.NANO_HOUSING)))) {
				ItemStack made = new ItemStack(in.getItem());
				made.setDamageValue(in.getDamageValue());
				if (ItemStack.matches(in, made)) whole++;
			}
			return whole;
		});
	}

	private double armour() {
		return sp.getServer().computeOnServer(s -> me(s).getAttributeValue(Attributes.ARMOR));
	}

	/** One part after the other: what each allows, what is seen and still protects where it is not. */
	private void parts() {
		command("tp @a 60.5 " + (int) Math.round(playerY()) + " -1.5 180 5");
		prepare(Costumes.CAPTAIN_AMERICA);
		look(CameraType.THIRD_PERSON_FRONT, 5);
		double bare = armour();
		pick(5, 2);
		shot("60_glove_coming");
		ctx.waitTicks(20);
		shot("60_glove");
		double glove = armour();
		check("only the right gauntlet, over the uniform", wearsExactly(SuitPart.RIGHT_GLOVE));
		check("it does not make the uniform worse (" + bare + " to " + glove + ")", glove >= bare);
		check("no weapon with the gauntlet alone", !test(NanoSuit::armed));
		look(CameraType.FIRST_PERSON, 5);
		target(-6);
		float hp = health();
		tap(Keys.PRIMARY, 8);
		shot("60_glove_first");
		check("but it fires", health() < hp);
		pick(3, 25);
		check("the arm as well: armed", wearsExactly(SuitPart.RIGHT_GLOVE, SuitPart.RIGHT_ARM) && test(NanoSuit::armed));
		target(-4.6);
		refill();
		ctx.waitTicks(20);
		hp = health();
		tap(Keys.SECONDARY, 4);
		shot("61_blade_first");
		check("the blade hurts", health() < hp);
		clearTargets();
		look(CameraType.THIRD_PERSON_FRONT, 5);
		ctx.waitTicks(4);
		tap(Keys.SECONDARY, 4);
		shot("61_blade");
		check("nothing to fly with", !test(p -> p.getAbilities().mayfly));
		pick(8, 2);
		shot("62_boots_coming");
		ctx.waitTicks(25);
		check("the boots fly", test(p -> p.getAbilities().mayfly));
		pick(1, 25);
		shot("62_helmet_boots_arm");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.waitTicks(3);
		shot("62_back");
		look(CameraType.THIRD_PERSON_FRONT, 5);
		panel();
		shot("63_panel");
		tap(Keys.SLOT_5, 3);
		pick(5, 6);
		shot("64_glove_leaving");
		ctx.waitTicks(20);
		check("the gauntlet is gone, and the weapons with it", wearsExactly(SuitPart.RIGHT_ARM, SuitPart.BOOTS, SuitPart.HELMET) && !test(NanoSuit::armed));
		pick(3, 25);
		check("the uniform protects like before (" + armour() + ")", test(p -> p.getItemBySlot(EquipmentSlot.CHEST).is(Phase1Items.piece(Costumes.CAPTAIN_AMERICA, SuitPiece.CHEST))));
		pick(5, 25);
		check("and the gauntlet over it gives the same as the first time (" + glove + ")", wearsExactly(SuitPart.RIGHT_GLOVE, SuitPart.BOOTS, SuitPart.HELMET));
		pick(1, 25);
		pick(8, 25);
		check("exactly the same (" + armour() + ")", Math.abs(armour() - glove) < 1e-6);
		for (int i : new int[]{1, 2, 3, 4, 6, 7}) pick(i, 20);
		check("all but the boots", test(p -> NanoSuit.worn(p).size() == 7));
		check("not airtight", !test(com.mcumod.phases.phase3.space.Vacuum::airtight));
		pick(8, 20);
		check("one by one, all of it", wears(Phase3Suits.MARK_50) && test(p -> NanoSuit.worn(p).size() == 8) && !loaded());
		check("airtight", test(com.mcumod.phases.phase3.space.Vacuum::airtight));
		shot("65_all");
		for (int i = 1; i <= 8; i++) pick(i, 20);
		check("one by one, all of it gone; four whole pieces (" + stored() + ")", stored() == 4 && wears(Costumes.CAPTAIN_AMERICA));

		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(NanoSuit.NANITES, 60)));
		pick(7, 1);
		float used = nanites();
		check("a part is made of nanites (" + used + ")", used < 58 && used > 54);
		ctx.waitTicks(25);
		refill();
		tap(Keys.SLOT_5, 6);
		shot("66_the_rest_coming");
		ctx.waitTicks(50);
		check("the suit call brings the rest", wears(Phase3Suits.MARK_50) && test(p -> NanoSuit.worn(p).size() == 8) && !loaded());
		refill();
		tap(Keys.SLOT_5, 50);
		check("and takes all of it back", stored() == 4 && wears(Costumes.CAPTAIN_AMERICA));

		// Over ordinary armour, with the housing on the belt.
		prepare(null);
		server(p -> {
			Gear.set(p, GearSlot.BELT_1, p.getInventory().getItem(5).copy());
			p.getInventory().clearContent();
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE));
			p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(net.minecraft.world.item.Items.DIAMOND_LEGGINGS));
		});
		ctx.waitTicks(10);
		double diamond = armour();
		pick(5, 25);
		shot("67_glove_over_diamond");
		check("out of the belt", wearsExactly(SuitPart.RIGHT_GLOVE));
		check("the diamond still protects (" + diamond + " to " + armour() + ")", diamond > 10 && armour() >= diamond - 1);
		pick(8, 25);
		pick(1, 25);
		pick(4, 25);
		pick(6, 25);
		shot("67_more_over_diamond");
		for (int i : new int[]{1, 4, 5, 6, 8}) pick(i, 20);
		check("back into the belt, the diamond as it was", test(p -> SuitCarrierItem.contents(Gear.get(p, GearSlot.BELT_1)).size() == 4
				&& ItemStack.matches(p.getItemBySlot(EquipmentSlot.CHEST), new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE))));

		// On bare skin.
		prepare(null);
		pick(5, 20);
		pick(3, 20);
		shot("68_arm_alone");
		pick(2, 20);
		shot("68_torso_too");
		server(p -> Gear.set(p, GearSlot.BELT_1, ItemStack.EMPTY));
	}

	/** The next weapon in both views, then what it does to a golem. {@code least} 0: the shield. */
	private void weapon(String name, int pitch, double z, float least) {
		if (!name.equals("blade")) tap(Reserve.key(ctx, ActionSlot.SLOT_6), 10);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(NanoSuit.NANITES, 1000)));
		refill();
		target(z);
		look(CameraType.FIRST_PERSON, pitch);
		ctx.waitTicks(8);
		if (least > 0) {
			float before = health();
			tap(Keys.SECONDARY, 4);
			shot("51_" + name + "_first");
			check(name + " hurts (" + (before - health()) + ")", before - health() >= least);
			ctx.waitTicks(4);
			shot("51_" + name + "_first_out");
			ctx.waitTicks(46);
			clearTargets();
			look(CameraType.THIRD_PERSON_FRONT, 5);
			ctx.waitTicks(4);
			tap(Keys.SECONDARY, 2);
			shot("51_" + name + "_third");
			ctx.waitTicks(10);
			shot("51_" + name + "_third_out");
			return;
		}
		ctx.getInput().holdKey(Keys.SECONDARY);
		ctx.waitTicks(10);
		shot("51_shield_first");
		check("shield: a blow from the front is stopped", struck(8, false) == 0f);
		server(p -> p.setAttached(McuAttachments.NANO_WEAPON, NanoSuit.Weapon.CANNON.ordinal()));
		ctx.waitTicks(3);
		check("shield: lowered when the weapon changes", !channelling() && struck(8, false) > 0f);
		ctx.getInput().releaseKey(Keys.SECONDARY);
		server(p -> p.setAttached(McuAttachments.NANO_WEAPON, NanoSuit.Weapon.SHIELD.ordinal()));
		ctx.waitTicks(20);
		ctx.getInput().holdKey(Keys.SECONDARY);
		ctx.waitTicks(10);
		struck(8, false);
		check("shield: one from behind is not", struck(8, true) > 0f);
		float nanites = nanites();
		check("shield: it costs nanites (" + nanites + " left)", nanites < 90 && nanites > 60);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(NanoSuit.NANITES, 5)));
		check("shield: a blow it cannot pay for goes through", struck(8, false) > 0f);
		ctx.waitTicks(3);
		check("shield: gone with the last nanite", !channelling());
		ctx.getInput().releaseKey(Keys.SECONDARY);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(NanoSuit.NANITES, 100)));
		ctx.waitTicks(20);
		ctx.getInput().holdKey(Keys.SECONDARY);
		ctx.waitTicks(5);
		clearTargets();
		look(CameraType.THIRD_PERSON_FRONT, 5);
		ctx.waitTicks(10);
		shot("51_shield_third");
		ctx.getInput().releaseKey(Keys.SECONDARY);
		server(p -> p.setHealth(p.getMaxHealth()));
		ctx.waitTicks(20);
	}

	private static ServerPlayer me(net.minecraft.server.MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	private float struck(float damage, boolean behind) {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = me(s);
			var golem = p.level().getEntities(EntityTypes.IRON_GOLEM, e -> true).getFirst();
			var at = golem.position();
			if (behind) golem.setPos(p.position().scale(2).subtract(at));
			p.damageCooldownTime = 0;
			p.setHealth(p.getMaxHealth());
			float before = p.getHealth() + p.getAbsorptionAmount();
			p.hurtServer(p.level(), p.damageSources().mobAttack(golem), damage);
			golem.setPos(at);
			float lost = before - p.getHealth() - p.getAbsorptionAmount();
			if (p.isAlive()) p.setHealth(p.getMaxHealth());
			return lost;
		});
	}

	private float nanites() {
		return sp.getServer().computeOnServer(s -> me(s).getAttachedOrCreate(McuAttachments.RESOURCES).get(NanoSuit.NANITES));
	}

	private int worn() {
		return sp.getServer().computeOnServer(s -> {
			int sum = 0;
			for (SuitPiece piece : SuitPiece.values()) sum += me(s).getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getDamageValue();
			return sum;
		});
	}

	private boolean loaded() {
		return test(p -> p.getInventory().contains(s -> s.is(Phase3Items.NANO_HOUSING) && SuitCarrierItem.isLoaded(s)));
	}

	/** What the core of Ultron taught them, or not. */
	private void core(boolean known) {
		server(p -> p.setAttached(com.mcumod.phases.ultron.UltronModule.SELF_REPAIR, known));
	}

	private int housed() {
		int[] all = {0};
		server(p -> SuitCarrierItem.contents(SuitCarrierItem.find(p, s -> SuitCarrierItem.isLoaded(s))).forEach(piece -> all[0] += piece.getDamageValue()));
		return all[0];
	}

	private boolean wears(SuitDefinition suit) {
		return test(p -> {
			for (SuitPiece piece : SuitPiece.values()) if (!p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).is(Phase1Items.piece(suit, piece))) return false;
			return true;
		});
	}

	private void look(CameraType camera, float pitch) {
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(camera);
			mc.player.setYRot(180);
			mc.player.setXRot(pitch);
		});
	}
}
