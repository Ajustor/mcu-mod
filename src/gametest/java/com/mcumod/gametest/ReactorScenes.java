package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The four arc reactors, everywhere one sees them: hand, inventory, ground, frame, chest. */
final class ReactorScenes extends HeroScenes {

	ReactorScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamerule advance_time false");
		command("time set noon");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			for (ArcReactor one : ArcReactor.values()) p.getInventory().setItem(one.ordinal(), new ItemStack(Phase1Items.reactor(one)));
		});
		ctx.waitTicks(30);
		for (ArcReactor one : ArcReactor.values()) for (String end : new String[]{"", "_off"}) {
			boolean there = ctx.computeOnClient(mc -> {
				ItemStack stack = new ItemStack(Phase1Items.reactor(one));
				var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).withSuffix(end);
				stack.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, id);
				ItemStackRenderState state = new ItemStackRenderState();
				mc.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.NONE, mc.level, null, 0);
				var box = state.getModelBoundingBox();
				return !state.isEmpty() && box.getZsize() > 0.15 && box.getZsize() < 0.7; // the missing model is a whole block
			});
			check(one + end + " has a model in relief", there);
		}

		for (ArcReactor one : ArcReactor.values()) {
			ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(one.ordinal()));
			view(CameraType.FIRST_PERSON, 180, 5);
			ctx.waitTicks(12);
			shot("a" + one.ordinal() + "_hand_" + one.name().toLowerCase(Locale.ROOT));
		}
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		ctx.waitTicks(12);
		shot("b0_held");
		tap(InputConstants.KEY_E, 10);
		shot("b1_inventory");
		tap(InputConstants.KEY_ESCAPE, 5);

		// Seen from behind, their plug.
		view(CameraType.FIRST_PERSON, 180, 20);
		String[] names = {"arc_reactor", "arc_reactor_mark2", "arc_reactor_new_element", "arc_reactor_nanotech"};
		for (int i = 0; i < 4; i++) for (int side = 0; side < 2; side++) command("execute at @p run summon item_display ~" + (i * 1.1 - 1.65) + " ~" + (side == 0 ? 2.2 : 1.1) + " ~-2.6 {item:{id:\"mcu:" + names[i]
				+ "\"},item_display:\"none\",Rotation:[" + (side == 0 ? 0 : 150) + "f,0f],Tags:[\"r\"]}");
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(8));
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(12);
		shot("c0_both_sides");
		command("kill @e[tag=r]");

		tap(InputConstants.KEY_F1, 2);
		for (ArcReactor one : ArcReactor.values()) {
			server(p -> p.setAttached(McuAttachments.ARC_REACTOR, one.ordinal()));
			chest("d" + one.ordinal() + "_chest_" + one.name().toLowerCase(Locale.ROOT));
		}
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, 0)));
		chest("e0_nearly_out");
		server(p -> p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE)));
		chest("e1_over_diamond");
		for (SuitDefinition suit : new SuitDefinition[]{Phase3Suits.MARK_50, Phase1Suits.MARK_VI, Phase1Suits.MARK_III}) {
			server(p -> dress(p, suit));
			chest("f_" + suit.id().replace(':', '_'));
			check(suit.id() + " is on", test(p -> p.getItemBySlot(EquipmentSlot.CHEST).is(Phase1Items.piece(suit, SuitPiece.CHEST))));
		}
		command("time set midnight");
		chest("g_night");
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	/** Close to the chest, a little from the side. */
	private void chest(String name) {
		refillFood();
		view(CameraType.THIRD_PERSON_FRONT, 180, 0);
		ctx.runOnClient(mc -> mc.options.fov().set(30));
		ctx.waitTicks(25);
		ctx.runOnClient(mc -> mc.player.yBodyRot = 205);
		ctx.waitTicks(1);
		shot(name);
		ctx.runOnClient(mc -> mc.options.fov().set(70));
	}

	private void refillFood() {
		server(p -> p.getFoodData().setFoodLevel(20));
	}
}
