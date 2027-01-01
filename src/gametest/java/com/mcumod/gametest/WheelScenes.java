package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.assistant.Suits;
import com.mcumod.client.hud.SuitWheel;
import com.mcumod.client.hud.Wheel;
import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.core.abilities.ActionSlot;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.SuitChoice;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.levelgen.Heightmap;

/** The suit one calls, picked on the wheel by the real key and the real mouse while one walks. */
final class WheelScenes extends HeroScenes {

	private WheelScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			WheelScenes scenes = new WheelScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
			scenes.command("gamerule spawn_mobs false");
			ctx.getInput().moveCursor(3, 0); // the game takes no notice of the first one
			ctx.waitTicks(2);
			scenes.picked();
			scenes.repeated();
			scenes.favourite();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	private static ItemStack loaded(Item carrier, SuitDefinition suit) {
		List<ItemStack> pieces = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) pieces.add(new ItemStack(Phase1Items.piece(suit, piece)));
		ItemStack stack = new ItemStack(carrier);
		stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces));
		return stack;
	}

	/** With three suits about them, none on. */
	private void ready() {
		server(p -> {
			reset(p);
			p.getInventory().clearContent();
			HeroPowers.grantPath(p, "iron_man");
			p.setAttached(McuAttachments.ARC_REACTOR, ArcReactor.NANOTECH.ordinal());
			p.getInventory().setItem(3, loaded(Phase2Items.MARK_5_CASE, Phase1Suits.MARK_V));
			p.getInventory().setItem(4, loaded(Phase3Items.NANO_HOUSING, Phase3Suits.MARK_50));
			p.getInventory().setItem(5, loaded(Phase3Items.MARK_85_HOUSING, Phase3Suits.MARK_85));
			fill(p);
		});
		command("tp @a 60.5 " + y + " 0.5 180 0");
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(80); // on purpose: the delay between two calls
	}

	private SuitChoice.View wheel() {
		return ctx.computeOnClient(mc -> SuitWheel.view());
	}

	private boolean open() {
		return ctx.computeOnClient(mc -> Wheel.isOpen() && SuitWheel.view() != null);
	}

	private int place(SuitDefinition suit) {
		List<SuitChoice.Entry> all = wheel().suits();
		for (int i = 0; i < all.size(); i++) if (all.get(i).suit().equals(suit.id())) return i;
		return -1;
	}

	/** From the middle to that suit. */
	private void point(SuitDefinition suit) {
		double turn = place(suit) * 2 * Math.PI / wheel().suits().size(), far = 50 * ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().moveCursor(Math.sin(turn) * far, -Math.cos(turn) * far);
		ctx.waitTicks(2);
	}

	private boolean pointsAt(SuitDefinition suit) {
		return ctx.computeOnClient(mc -> Wheel.pointed()) == place(suit);
	}

	private boolean on(SuitDefinition suit) {
		return test(p -> Suits.worn(p) == suit);
	}

	private void picked() {
		ready();
		ctx.getInput().holdKey(Keys.SLOT_5);
		check("held, it opens", soon(40, this::open));
		check("all three are there, and would come (" + wheel() + ")", wheel().suits().size() == 3 && wheel().suits().stream().allMatch(SuitChoice.Entry::comes));
		check("nothing is on yet", test(p -> Suits.worn(p) == null));
		ctx.waitTicks(3);
		shot("w0_open");
		double before = playerZ();
		float yaw = ctx.computeOnClient(mc -> mc.player.getYRot()), pitch = ctx.computeOnClient(mc -> mc.player.getXRot());
		ctx.getInput().holdKey(Keys.FORWARD);
		ctx.waitTicks(10);
		point(Phase3Suits.MARK_85);
		check("one walks on meanwhile", until(60, () -> playerZ() < before - 2) && open());
		check("the mouse turns no head", ctx.computeOnClient(mc -> mc.player.getYRot()) == yaw && ctx.computeOnClient(mc -> mc.player.getXRot()) == pitch);
		check("it points at the Mark 85", pointsAt(Phase3Suits.MARK_85));
		shot("w1_pointed");
		ctx.getInput().releaseKey(Keys.SLOT_5);
		check("let go of: it is that one that comes", until(100, () -> on(Phase3Suits.MARK_85)));
		ctx.getInput().releaseKey(Keys.FORWARD);
		check("the wheel is gone", !open());
		ctx.getInput().moveCursor(200, 0);
		check("and the mouse turns the head again", soon(20, () -> ctx.computeOnClient(mc -> mc.player.getYRot()) != yaw));

		ready();
		ctx.getInput().holdKey(Keys.SLOT_5);
		check("open once more", soon(40, this::open));
		ctx.getInput().releaseKey(Keys.SLOT_5);
		ctx.waitTicks(40); // on purpose: a suit that must not come has had the time to
		check("let go of in the middle: nothing", test(p -> Suits.worn(p) == null));
	}

	/** What a real keyboard does with a key that is held: one press more every now and then, from a quarter of a second on. */
	private void repeated() {
		ready();
		ctx.getInput().holdKey(Keys.SLOT_5);
		for (int i = 0; i < 60; i++) {
			ctx.waitTicks(1);
			if (i >= 2) ctx.runOnClient(mc -> KeyMapping.click(KeyMappingHelper.getBoundKeyOf(McuKeyMappings.key(ActionSlot.SLOT_5))));
		}
		check("held for long on a keyboard that repeats itself: it is open, and nothing was called", open() && test(p -> Suits.worn(p) == null));
		point(Phase3Suits.MARK_85);
		ctx.getInput().releaseKey(Keys.SLOT_5);
		check("and the one that is picked comes", until(100, () -> on(Phase3Suits.MARK_85)));
	}

	private void favourite() {
		ready();
		ctx.getInput().holdKey(Keys.SLOT_5);
		check("open for the favourite", soon(40, this::open));
		point(Phase3Suits.MARK_50);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		check("the Mark 50 is the favourite", soon(20, () -> wheel().favourite().equals(Phase3Suits.MARK_50.id())));
		shot("w2_favourite");
		double far = -50 * ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale()), turn = place(Phase3Suits.MARK_50) * 2 * Math.PI / 3;
		ctx.getInput().moveCursor(Math.sin(turn) * far, -Math.cos(turn) * far);
		ctx.waitTicks(2);
		shot("w3_middle");
		ctx.getInput().releaseKey(Keys.SLOT_5);
		ctx.waitTicks(20); // on purpose: a suit that must not come has had the time to
		check("choosing calls nothing", test(p -> Suits.worn(p) == null));
		tap(Keys.SLOT_5, 1);
		check("a tap calls it", until(100, () -> on(Phase3Suits.MARK_50)));

		// One that is nowhere.
		ready();
		server(p -> p.setAttached(McuAttachments.SUIT_CHOICE, new SuitChoice(Phase2Suits.MARK_42.id(), false)));
		tap(Keys.SLOT_5, 40);
		check("the favourite is not there: no other comes", test(p -> Suits.worn(p) == null));
		ctx.getInput().holdKey(Keys.SLOT_5);
		check("it is on the wheel all the same, and says why", soon(40, this::open) && place(Phase2Suits.MARK_42) >= 0 && !wheel().suits().get(place(Phase2Suits.MARK_42)).comes());
		point(Phase2Suits.MARK_42);
		shot("w4_absent");
		ctx.getInput().releaseKey(Keys.SLOT_5);
		ctx.waitTicks(80); // on purpose: the delay between two calls
		check("nor from there", test(p -> Suits.worn(p) == null));
		server(p -> p.setAttached(McuAttachments.SUIT_CHOICE, new SuitChoice(Phase2Suits.MARK_42.id(), true)));
		tap(Keys.SLOT_5, 1);
		check("or the first that can, if one would rather", until(100, () -> test(p -> Suits.worn(p) != null)));
		command("kill @a");
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> mc.player.respawn());
		check("still chosen after a death", until(100, () -> test(p -> p.isAlive() && SuitChoice.of(p).suit().equals(Phase2Suits.MARK_42.id()))));
	}
}
