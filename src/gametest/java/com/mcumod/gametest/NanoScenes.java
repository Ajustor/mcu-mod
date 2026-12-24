package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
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
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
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
		tap(InputConstants.KEY_B, 10);
		check("not with the first reactor", wears(Costumes.CAPTAIN_AMERICA) && loaded());
		server(p -> p.setAttached(McuAttachments.ARC_REACTOR, ArcReactor.NANOTECH.ordinal()));
		ctx.waitTicks(60);
		refill();
		tap(InputConstants.KEY_B, 4);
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
		tap(InputConstants.KEY_N, 8);
		check("and back to the blade", test(p -> NanoSuit.Weapon.of(p) == NanoSuit.Weapon.BLADE));
		clearTargets();

		// Repairs.
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).setDamageValue(300);
			p.setHealth(10);
		});
		ctx.waitTicks(100);
		int little = worn();
		check("it mends itself (" + (1200 - little) + ")", little < 1200 && little > 1100);
		refill();
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(NanoSuit.NANITES, 1000)));
		float health = ownHealth();
		tap(InputConstants.KEY_H, 6);
		shot("50_repair");
		check("all of it at once (" + (little - worn()) + "), and its wearer (" + health + " to " + ownHealth() + ")", little - worn() > 400 && ownHealth() > health + 5);
		target(-4.6);
		ctx.waitTicks(15);
		for (int i = 1; i <= 4; i++) {
			server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(NanoSuit.NANITES, 1)));
			ctx.waitTicks(5);
			float before = health(), left = nanites();
			tap(InputConstants.KEY_G, 6);
			check("no nanites, no blade, " + i + " (" + before + " to " + health() + ", nanites " + left + " to " + nanites() + ")", health() == before);
		}
		clearTargets();

		// Back into the housing.
		look(CameraType.THIRD_PERSON_FRONT, 5);
		ctx.waitTicks(60);
		refill();
		tap(InputConstants.KEY_B, 3);
		ctx.waitTicks(6);
		shot("50_folding_1");
		check("still worn while it leaves", wears(Phase3Suits.MARK_50));
		ctx.waitTicks(7);
		shot("50_folding_2");
		ctx.waitTicks(20);
		shot("50_folded");
		check("the uniform underneath is back, the suit in its housing", wears(Costumes.CAPTAIN_AMERICA) && loaded());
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
		tap(InputConstants.KEY_B, 10);
		check("a new housing takes the pieces in", loaded() && test(p -> p.getInventory().getNonEquipmentItems().stream().filter(s -> !s.isEmpty()).count() == 1));

		// Worn on the belt.
		server(p -> {
			Gear.set(p, GearSlot.BELT_1, SuitCarrierItem.find(p, SuitCarrierItem::isLoaded).copy());
			p.getInventory().clearContent();
		});
		ctx.waitTicks(60);
		refill();
		tap(InputConstants.KEY_B, 40);
		check("out of the belt", wears(Phase3Suits.MARK_50) && test(p -> !SuitCarrierItem.isLoaded(Gear.get(p, GearSlot.BELT_1))));
		ctx.waitTicks(30);
		refill();
		tap(InputConstants.KEY_B, 45);
		check("and back into the belt", !wears(Phase3Suits.MARK_50) && test(p -> SuitCarrierItem.isLoaded(Gear.get(p, GearSlot.BELT_1))
				&& p.getInventory().getNonEquipmentItems().stream().allMatch(ItemStack::isEmpty)));
		server(p -> {
			p.getInventory().add(Gear.get(p, GearSlot.BELT_1).copy());
			Gear.set(p, GearSlot.BELT_1, ItemStack.EMPTY);
		});

		// Without the housing it cannot leave.
		ctx.waitTicks(60);
		refill();
		tap(InputConstants.KEY_B, 40);
		command("clear @a mcu:nano_housing");
		ctx.waitTicks(40);
		refill();
		tap(InputConstants.KEY_B, 45);
		check("no housing: it stays on", wears(Phase3Suits.MARK_50) && test(NanoSuit::armed));
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	/** The next weapon in both views, then what it does to a golem. {@code least} 0: the shield. */
	private void weapon(String name, int pitch, double z, float least) {
		if (!name.equals("blade")) tap(InputConstants.KEY_N, 10);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(NanoSuit.NANITES, 1000)));
		refill();
		target(z);
		look(CameraType.FIRST_PERSON, pitch);
		ctx.waitTicks(8);
		if (least > 0) {
			float before = health();
			tap(InputConstants.KEY_G, 4);
			shot("51_" + name + "_first");
			check(name + " hurts (" + (before - health()) + ")", before - health() >= least);
			ctx.waitTicks(4);
			shot("51_" + name + "_first_out");
			ctx.waitTicks(46);
			clearTargets();
			look(CameraType.THIRD_PERSON_FRONT, 5);
			ctx.waitTicks(4);
			tap(InputConstants.KEY_G, 2);
			shot("51_" + name + "_third");
			ctx.waitTicks(10);
			shot("51_" + name + "_third_out");
			return;
		}
		ctx.getInput().holdKey(InputConstants.KEY_G);
		ctx.waitTicks(10);
		shot("51_shield_first");
		check("shield: a blow from the front is stopped", struck(8, false) == 0f);
		server(p -> p.setAttached(McuAttachments.NANO_WEAPON, NanoSuit.Weapon.CANNON.ordinal()));
		ctx.waitTicks(3);
		check("shield: lowered when the weapon changes", !channelling() && struck(8, false) > 0f);
		ctx.getInput().releaseKey(InputConstants.KEY_G);
		server(p -> p.setAttached(McuAttachments.NANO_WEAPON, NanoSuit.Weapon.SHIELD.ordinal()));
		ctx.waitTicks(20);
		ctx.getInput().holdKey(InputConstants.KEY_G);
		ctx.waitTicks(10);
		struck(8, false);
		check("shield: one from behind is not", struck(8, true) > 0f);
		float nanites = nanites();
		check("shield: it costs nanites (" + nanites + " left)", nanites < 90 && nanites > 60);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(NanoSuit.NANITES, 5)));
		check("shield: a blow it cannot pay for goes through", struck(8, false) > 0f);
		ctx.waitTicks(3);
		check("shield: gone with the last nanite", !channelling());
		ctx.getInput().releaseKey(InputConstants.KEY_G);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(NanoSuit.NANITES, 100)));
		ctx.waitTicks(20);
		ctx.getInput().holdKey(InputConstants.KEY_G);
		ctx.waitTicks(5);
		clearTargets();
		look(CameraType.THIRD_PERSON_FRONT, 5);
		ctx.waitTicks(10);
		shot("51_shield_third");
		ctx.getInput().releaseKey(InputConstants.KEY_G);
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
