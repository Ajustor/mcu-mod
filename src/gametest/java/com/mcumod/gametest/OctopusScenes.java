package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.GearScreen;
import com.mcumod.client.render.octopus.ArmsLayer;
import com.mcumod.client.render.octopus.ArmsView;
import com.mcumod.phases.octopus.ArmChain;
import com.mcumod.phases.octopus.ArmMode;
import com.mcumod.phases.octopus.ArmMotion;
import com.mcumod.phases.octopus.ArmOrder;
import com.mcumod.phases.octopus.ArmsState;
import com.mcumod.phases.octopus.ArmsStow;
import com.mcumod.phases.octopus.OctopusArms;
import com.mcumod.phases.octopus.OctopusCharge;
import com.mcumod.phases.octopus.OctopusItems;
import com.mcumod.phases.phase1.item.Costumes;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkItems;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import team.reborn.energy.api.EnergyStorage;

/** The mechanical arms: made, worn, seen from everywhere, holding a wall, out of energy, charged, saved and lost. */
final class OctopusScenes extends HeroScenes {

	/** Where the pictures are taken, and how high over the ground is looked at. */
	private static final double X = 60.5, Z = 0.5, MIDDLE = 1.35;
	private static final long LEFT = 41_000;

	private OctopusScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		String part = Played.part() == null || Played.part().isEmpty() ? "look" : Played.part();
		int ground, failures;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			if (part.equals("path")) {
				OctopusPathScenes path = new OctopusPathScenes(ctx, sp, ground);
				path.path();
				McuMod.LOGGER.info("[check] finished, {} failure(s)", path.failures);
				return;
			}
			OctopusScenes scenes = new OctopusScenes(ctx, sp, ground);
			scenes.begin();
			if (part.equals("film")) {
				scenes.films();
				McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
				return;
			}
			scenes.made();
			scenes.putOn();
			scenes.seen();
			scenes.over();
			scenes.moves();
			scenes.wall();
			scenes.carried();
			scenes.glow();
			scenes.energy();
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		try (TestSingleplayerContext sp = save.open()) {
			sp.getConnection().waitForChunksRender();
			ctx.waitTicks(10);
			OctopusScenes scenes = new OctopusScenes(ctx, sp, ground);
			scenes.failures = failures;
			scenes.later();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	private void begin() {
		command("gamerule spawn_mobs false");
		command("gamerule advance_time false");
		command("gamerule advance_weather false");
		command("time set noon");
		command("gamemode creative @a");
		server(this::reset);
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
	}

	// ------------------------------------------------------------------------------------------------ the thing itself

	private void made() {
		Item t = Phase1Items.TITANIUM_INGOT, r = Items.REDSTONE, c = StarkItems.CIRCUIT, l = Items.LEATHER, a = OctopusItems.MECHANICAL_ARM, no = Items.AIR;
		check("an arm is made of titanium, a circuit, redstone and a piston", crafts(t, r, t, no, Items.PISTON, no, t, c, t) == a);
		check("a harness is made of titanium, leather and an advanced circuit", crafts(l, no, l, t, StarkItems.ADVANCED_CIRCUIT, t, l, t, l) == OctopusItems.HARNESS);
		check("four arms and a harness make the whole", crafts(a, no, a, no, OctopusItems.HARNESS, no, a, no, a) == OctopusItems.ARMS);
	}

	private Item crafts(Item... grid) {
		return sp.getServer().computeOnServer(s -> {
			var input = CraftingInput.of(3, 3, Arrays.stream(grid).map(ItemStack::new).toList());
			return s.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, s.overworld()).map(recipe -> recipe.value().assemble(input).getItem()).orElse(Items.AIR);
		});
	}

	private void putOn() {
		check("nobody has any to begin with", !worn() && !client());
		server(p -> p.getInventory().setItem(0, new ItemStack(OctopusItems.ARMS))); // the place in hand
		ctx.waitTicks(4);
		check("full when it has just been made", soon(40, () -> test(p -> OctopusCharge.percent(p.getMainHandItem()) == 100)));
		around("a_in_hand", 25, 6, 3.2, 1.1);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		FixedCamera.leave(ctx);
		view(CameraType.FIRST_PERSON, 180, 5);
		clear();
		shot("b_in_own_hand");
		tap(Keys.GEAR, 5);
		check("the hero equipment opens", ctx.computeOnClient(mc -> mc.gui.screen() instanceof GearScreen));
		shot("c_icon");
		shiftClick(OctopusItems.ARMS);
		ctx.waitTicks(4);
		check("one click puts it on the back", soon(40, () -> test(p -> Gear.get(p, GearSlot.BACK).is(OctopusItems.ARMS)) && worn()));
		check("and the client knows", client());
		ctx.waitTicks(20);
		shot("d_equipment");
		ctx.setScreen(() -> null);
		check("that opens the path of whoever has such arms", test(p -> com.mcumod.core.progression.HeroPowers.has(p, OctopusPathScenes.PATH)));
	}

	private void seen() {
		ctx.waitTicks(20);
		around("e_rest_front", 0, 8, 5.2, MIDDLE);
		around("f_rest_three_quarter", 34, 12, 5.0, MIDDLE);
		around("g_rest_back", 180, 10, 5.2, MIDDLE);
		around("h_rest_back_quarter", 212, 16, 5.0, MIDDLE);
		around("i_harness", 200, 12, 2.6, 1.2);
		FixedCamera.leave(ctx);
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(15);
		clear();
		shot("j_first_person");
	}

	private void over() {
		server(p -> dress(p, Costumes.CAPTAIN_AMERICA));
		ctx.waitTicks(20);
		check("over a costume", soon(40, () -> client()));
		around("k_costume", 212, 16, 5.0, MIDDLE);
		server(p -> dress(p, Phase1Suits.MARK_VII));
		ctx.waitTicks(20);
		check("over a suit", soon(40, () -> client()));
		around("l_mark7", 205, 12, 3.4, 1.2);
		server(p -> dress(p, Phase3Suits.IRON_SPIDER));
		ctx.waitTicks(6);
		check("not with a suit that has legs of its own there", soon(40, () -> !worn() && !client()));
		check("but they keep it", test(p -> Gear.get(p, GearSlot.BACK).is(OctopusItems.ARMS)));
		server(p -> {
			ItemStack arms = Gear.get(p, GearSlot.BACK);
			reset(p);
			Gear.set(p, GearSlot.BACK, arms);
		});
		ctx.waitTicks(6);
		check("back once it is off", soon(40, () -> worn() && client()));
	}

	private void moves() {
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.waitTicks(30);
		following("m_walk", 66, 12, 5.8);
		ctx.getInput().releaseKey(options -> options.keyUp);
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(40);
		around("n_folded", 200, 16, 4.0, 0.9);
		ctx.getInput().releaseKey(options -> options.keyShift);
		command("tp @a " + X + " " + (y + 60) + " " + Z + " 180 0");
		ctx.waitTicks(28);
		following("o_fall", 35, 6, 6.6);
		ctx.waitTicks(40);
	}

	// ------------------------------------------------------------------------------------------------ on a wall

	private void wall() {
		command("fill " + 55 + " " + y + " -1 " + 66 + " " + (y + 11) + " -1 stone_bricks");
		command("tp @a " + X + " " + (y + 1) + " 0.35 180 0");
		server(p -> {
			p.setNoGravity(true);
			OctopusArms.stance(p, ArmMode.HOLD);
		});
		ctx.waitTicks(45);
		check("four claws hold the wall", soon(40, () -> planted() == 4));
		check("each of them on it", ctx.computeOnClient(mc -> {
			for (int i = 0; i < ArmChain.ARMS; i++) {
				Vec3 palm = ArmsView.palm(mc.player, i);
				if (palm == null || Math.abs(palm.z - 0.25) > 0.12) return false;
			}
			return true;
		}));
		around("p_wall", 212, 14, 5.8, 1.2);
		Vec3[] was = new Vec3[ArmChain.ARMS];
		long[] since = new long[ArmChain.ARMS];
		int most = 0, steps = 0, looks = 0;
		double slips = 0, from = height();
		for (int t = 0; t < 70; t++) {
			ctx.runOnClient(mc -> mc.player.setDeltaMovement(0, 0.09, 0));
			ctx.waitTicks(1);
			int moving = 0;
			for (int i = 0; i < ArmChain.ARMS; i++) {
				int arm = i;
				boolean holds = ctx.computeOnClient(mc -> ArmsView.isPlanted(mc.player, arm));
				long told = ctx.computeOnClient(mc -> order(mc, arm).since());
				Vec3 palm = ctx.computeOnClient(mc -> ArmsView.palm(mc.player, arm));
				if (ctx.computeOnClient(mc -> mc.level.getGameTime()) - told < 5) moving++; // by when it was sent: what comes late from the server lands late
				if (told != since[i]) steps++;
				if (holds && palm != null && was[i] != null && told == since[i]) {
					slips = Math.max(slips, palm.distanceTo(was[i]));
					looks++;
				}
				was[i] = holds ? palm : null; // null too when nothing is drawn, which a check has said already
				since[i] = told;
			}
			most = Math.max(most, moving);
		}
		check("they climbed " + (height() - from) + " blocks", height() - from > 3);
		check("a planted claw does not slip, " + slips + " at most over " + looks, looks > 60 && slips < 0.06);
		check("two at most leave at once, " + most + " did", most <= 2);
		check("they step on as the body goes, " + steps + " times", steps > 8);
		following("q_climbing", 258, 8, 5.4);
		FixedCamera.leave(ctx);
		view(CameraType.FIRST_PERSON, 180, 0);
		command("tp @a " + X + " " + (y + 2) + " 0.6 180 -10");
		ctx.waitTicks(30);
		shot("r_wall_first_person");
		server(p -> {
			OctopusArms.release(p);
			OctopusArms.reach(p, 0, new Vec3(X + 0.8, y + 3.2, 0.05));
		});
		ctx.waitTicks(4);
		check("one arm on its own", soon(40, () -> test(p -> OctopusArms.STATE != null && p.getAttached(OctopusArms.STATE).arm(0).mode() == ArmMode.REACH && p.getAttached(OctopusArms.STATE).arm(1).mode() == ArmMode.REST)));
		server(p -> OctopusArms.strike(p, 2, new Vec3(X - 0.6, y + 2.5, 0.05)));
		ctx.waitTicks(25);
		check("a strike is over on its own", soon(40, () -> test(p -> p.getAttached(OctopusArms.STATE).arm(2).mode() == ArmMode.REST)));
		server(p -> {
			OctopusArms.release(p);
			p.setNoGravity(false);
		});
		command("fill " + 55 + " " + y + " -1 " + 66 + " " + (y + 11) + " -1 air");
	}

	// ------------------------------------------------------------------------------------------------ carried over the ground

	private void carried() {
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		command("tp @a " + X + " " + y + " " + Z + " 180 0");
		server(p -> p.setNoGravity(true));
		ctx.waitTicks(20);
		cost("at rest", 5);
		lift(4);
		check("four claws stand on the ground, 4 blocks under", planted() == 4 && grounded());
		around("v_carry_4", 38, 6, 8.2, -0.9);
		stride(4);
		following("w_carry_4_walking", 60, 8, 9, -0.9);
		lift(16);
		check("four claws stand on the ground, 16 blocks under", planted() == 4 && grounded());
		around("x_carry_16", 38, 4, 20.5, -7.1);
		around("xa_carry_16_far", 38, 4, 44, -7.1);
		for (double far : new double[]{5, 30, 60}) cost("16 blocks high", far);
		Vec3 palm = ctx.computeOnClient(mc -> ArmsView.palm(mc.player, 0));
		FixedCamera.place(ctx, palm.add(2.4, 1.6, -2.4), palm.add(0, 0.3, 0), 50);
		ctx.waitTicks(3);
		shot("y_carry_16_claw"); // with nobody on the screen above it
		stride(16);
		following("z_carry_16_walking", 62, 4, 22, -7.1);
		FixedCamera.leave(ctx);
		view(CameraType.FIRST_PERSON, 180, 0);
		command("tp @a " + X + " " + (y + 16) + " " + Z + " 180 55"); // that has put them back on the ground
		ctx.waitTicks(40);
		clear();
		shot("za_carry_16_first_person");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		double before = ctx.computeOnClient(mc -> ArmsView.reach(mc.player));
		server(OctopusArms::release);
		ctx.waitTicks(12);
		look(38, 4, 14, -3);
		double meanwhile = ctx.computeOnClient(mc -> ArmsView.reach(mc.player));
		shot("zaa_sliding_in");
		ctx.waitTicks(33);
		double after = ctx.computeOnClient(mc -> ArmsView.reach(mc.player));
		check("let go, they slide back in, from " + before + " to " + meanwhile + " to " + after, before > 16 && meanwhile < before && meanwhile > after && after < 3.6);
		around("zb_back_in", 34, 12, 5, MIDDLE);
		command("tp @a " + X + " " + y + " " + Z + " 180 0");
		server(p -> p.setNoGravity(false));
		ctx.waitTicks(10);
	}

	/** Up from where they are, a quarter of a block at a time. */
	private void lift(double height) {
		server(p -> OctopusArms.carry(p, height));
		for (int t = 0; t < 120 && height() < y + height; t++) {
			ctx.runOnClient(mc -> mc.player.setDeltaMovement(0, Math.min(0.25, y + height - mc.player.getY()), 0));
			ctx.waitTicks(1);
		}
		ctx.runOnClient(mc -> mc.player.setDeltaMovement(Vec3.ZERO));
		ctx.waitTicks(50);
		soon(40, () -> Math.abs(height() - y - height) < 0.3);
		check("lifted by " + (height() - y), Math.abs(height() - y - height) < 0.3);
	}

	/** To the north, as fast as one walks. */
	private void stride(double height) {
		long[] since = new long[ArmChain.ARMS];
		int most = 0, steps = -ArmChain.ARMS, fewest = 4;
		double from = ctx.computeOnClient(mc -> mc.player.getZ());
		for (int t = 0; t < 60; t++) {
			ctx.runOnClient(mc -> mc.player.setDeltaMovement(0, 0, -0.2));
			ctx.waitTicks(1);
			int moving = 0;
			for (int i = 0; i < ArmChain.ARMS; i++) {
				int arm = i;
				long told = ctx.computeOnClient(mc -> order(mc, arm).since());
				if (ctx.computeOnClient(mc -> mc.level.getGameTime()) - told < 5) moving++;
				if (told != since[i]) steps++;
				since[i] = told;
			}
			most = Math.max(most, moving);
			fewest = Math.min(fewest, planted());
		}
		check("they walked " + (from - ctx.computeOnClient(mc -> mc.player.getZ())) + " blocks, " + height + " high, in " + steps + " steps", steps >= 4);
		check("two at most leave at once, " + most + " did, and " + fewest + " at least hold", most <= 2 && fewest >= 1);
	}

	/** Every claw that holds is on the ground, and not over it. */
	private boolean grounded() {
		return ctx.computeOnClient(mc -> {
			for (int i = 0; i < ArmChain.ARMS; i++) {
				Vec3 palm = ArmsView.palm(mc.player, i);
				if (palm == null || Math.abs(palm.y - y - ArmMotion.STANDS_OFF) > 0.12) return false;
			}
			return true;
		});
	}

	/** What it takes to write all of it into a buffer, seen from the ground that far from their feet. */
	private void cost(String how, double far) {
		String said = ctx.computeOnClient(mc -> {
			AvatarRenderer<?> renderer = (AvatarRenderer<?>) (Object) mc.getEntityRenderDispatcher().getRenderer(mc.player);
			return cost(mc, renderer, far);
		});
		McuMod.LOGGER.info("[cost] {}, seen from {} blocks: {}", how, far, said);
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private String cost(Minecraft mc, AvatarRenderer renderer, double far) {
		int[] vertices = new int[1];
		try (ByteBufferBuilder bytes = new ByteBufferBuilder(1 << 22)) {
			SubmitNodeCollector[] self = new SubmitNodeCollector[1];
			self[0] = (SubmitNodeCollector) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{SubmitNodeCollector.class}, (proxy, method, args) -> {
				if (method.getName().equals("order")) return self[0];
				if (!method.getName().equals("submitCustomGeometry")) throw new UnsupportedOperationException(method.getName());
				RenderType type = (RenderType) args[1];
				BufferBuilder into = new BufferBuilder(bytes, type.primitiveTopology(), type.format());
				((SubmitNodeCollector.CustomGeometryRenderer) args[2]).render(((PoseStack) args[0]).last(), into);
				try (var mesh = into.build()) {
					if (mesh != null) vertices[0] += mesh.drawState().vertexCount();
				}
				return null;
			});
			ArmsLayer layer = new ArmsLayer(renderer);
			long solved = 0, written = 0;
			int times = 400;
			for (int i = -times; i < times; i++) {
				long a = System.nanoTime();
				AvatarRenderState state = (AvatarRenderState) renderer.createRenderState(mc.player, 1f);
				long b = System.nanoTime();
				PoseStack pose = new PoseStack();
				pose.translate(0, mc.player.getY() - y - 1.6, -far);
				pose.scale(-0.9375f, -0.9375f, 0.9375f);
				pose.translate(0, -1.501f, 0);
				vertices[0] = 0;
				layer.submit(pose, self[0], 0xF000F0, state, 0f, 0f);
				long c = System.nanoTime();
				if (i < 0) continue; // until it is compiled
				solved += b - a;
				written += c - b;
			}
			return vertices[0] + " vertices, " + written / times / 1000 + " us to write them, " + solved / times / 1000 + " us for the state of the player, their arms with it";
		}
	}

	/** A strike seen from the side, for its light. */
	private void glow() {
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		around("zc_light", 20, 4, 2.6, 1.9);
		command("time set midnight");
		ctx.waitTicks(5);
		around("zca_light_at_night", 20, 4, 2.6, 1.9);
		look(50, 8, 4.6, 1.3);
		server(p -> OctopusArms.strike(p, 0, new Vec3(X + 0.4, y + 1.5, Z - 2.6)));
		ctx.waitTicks(ArmMotion.DRAWN + ArmMotion.THROWN + 1);
		shot("zd_strike_at_night");
		command("time set noon");
		ctx.waitTicks(15);
	}

	private static ArmOrder order(Minecraft mc, int arm) {
		ArmsState state = mc.player.getAttached(OctopusArms.STATE);
		return state == null ? new ArmsState(false, ArmsStow.OUT, ArmChain.LENGTH, List.of()).arm(arm) : state.arm(arm);
	}

	private int planted() {
		return ctx.computeOnClient(mc -> {
			int n = 0;
			for (int i = 0; i < ArmChain.ARMS; i++) if (ArmsView.isPlanted(mc.player, i)) n++;
			return n;
		});
	}

	private double height() {
		return ctx.computeOnClient(mc -> mc.player.getY());
	}

	// ------------------------------------------------------------------------------------------------ energy

	private void energy() {
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		charge(0);
		ctx.waitTicks(45);
		check("nothing left in them", soon(40, () -> ctx.computeOnClient(mc -> OctopusArms.wears(mc.player) && !OctopusArms.isPowered(mc.player))));
		check("they cannot be paid with", !test(p -> OctopusCharge.spend(p, 10)));
		around("s_no_energy", 145, 20, 5.4, 0.8);
		FixedCamera.leave(ctx);
		BlockPos at = new BlockPos(60, y, 6);
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StarkBlocks.STATION));
			p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(at), Direction.UP, at.below(), false)));
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		check("a charging station stands", test(p -> p.level().getBlockState(at).is(StarkBlocks.STATION)));
		command("tp @a 60.5 " + (y + 0.6) + " 6.5 180 0");
		server(p -> {
			for (Direction side : Direction.Plane.HORIZONTAL) {
				EnergyStorage socket = EnergyStorage.SIDED.find(p.level(), at, side);
				if (socket == null) continue;
				try (Transaction transaction = Transaction.openOuter()) {
					socket.insert(20_000, transaction);
					transaction.commit();
				}
				return;
			}
		});
		ctx.waitTicks(80);
		long now = sp.getServer().computeOnServer(s -> OctopusCharge.get(Gear.get(s.getPlayerList().getPlayers().getFirst(), GearSlot.BACK)));
		check("it fills them, " + now + " so far", now == 20_000);
		check("and they rise again", ctx.computeOnClient(mc -> OctopusArms.isPowered(mc.player)));
		around("t_charged", 40, 12, 5.2, 1.6);
		FixedCamera.leave(ctx);
		check("what is spent is gone", test(p -> OctopusCharge.spend(p, 5000) && OctopusCharge.get(Gear.get(p, GearSlot.BACK)) == 15_000));
		charge(LEFT);
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		tap(Keys.UTILITY, 30);
		check("in the harness", test(OctopusArms::isStowed));
	}

	private void charge(long left) {
		server(p -> {
			ItemStack arms = Gear.get(p, GearSlot.BACK);
			OctopusCharge.set(arms, left);
			Gear.set(p, GearSlot.BACK, arms);
		});
	}

	private void later() {
		check("still worn in a world opened again", worn() && client());
		check("in the harness as they were", test(OctopusArms::isStowed) && ctx.computeOnClient(mc -> com.mcumod.client.render.octopus.ArmsView.out(mc.player)) == 0f);
		check("with what was left in them", test(p -> OctopusCharge.get(Gear.get(p, GearSlot.BACK)) == LEFT));
		command("gamemode survival @a");
		server(p -> p.kill(p.level()));
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.setScreen(() -> null);
		ctx.waitTicks(15);
		check("gone from the back on death", soon(40, () -> test(p -> Gear.get(p, GearSlot.BACK).isEmpty()) && !worn() && !client()));
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		ctx.waitTicks(20);
		check("lying where they died, its energy with it", soon(40, () -> test(p -> {
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (kept(p.getInventory().getItem(i))) return true;
			return p.level().getEntities(EntityTypes.ITEM, e -> kept(e.getItem())).size() == 1;
		})));
		sp.getServer().runOnServer(s -> s.overworld().getEntities(EntityTypes.ITEM, e -> true).forEach(Entity::discard));
		server(p -> {
			p.getInventory().clearContent();
			var item = new net.minecraft.world.entity.item.ItemEntity(p.level(), X, y + 0.1, Z - 2, new ItemStack(OctopusItems.ARMS), 0, 0, 0);
			item.setPickUpDelay(400);
			p.level().addFreshEntity(item);
		});
		ctx.waitTicks(10);
		FixedCamera.place(ctx, new Vec3(X + 0.8, y + 1.1, Z - 0.4), new Vec3(X, y + 0.4, Z - 2), 60);
		shot("u_on_the_ground");
		FixedCamera.leave(ctx);
	}

	private static boolean kept(ItemStack stack) {
		return stack.is(OctopusItems.ARMS) && OctopusCharge.get(stack) == LEFT;
	}

	// ------------------------------------------------------------------------------------------------ films

	private void films() {
		server(p -> Gear.set(p, GearSlot.BACK, new ItemStack(OctopusItems.ARMS)));
		ctx.waitTicks(30);
		look(34, 12, 5.0, MIDDLE);
		Film.start(ctx, "octopus_rest").roll(160).stop();
		look(206, 14, 4.8, MIDDLE);
		Film stow = Film.start(ctx, "octopus_stow").roll(10);
		for (int i = 0; i < 2; i++) {
			tap(Keys.UTILITY, 0);
			stow.roll(35);
		}
		stow.stop();
		look(66, 12, 7.5, MIDDLE);
		Film walk = Film.start(ctx, "octopus_walk");
		walk.roll(10);
		ctx.getInput().holdKey(options -> options.keyUp);
		for (int t = 0; t < 70; t++) {
			look(66, 12, 5.8, MIDDLE);
			walk.roll(1);
		}
		ctx.getInput().releaseKey(options -> options.keyUp);
		walk.roll(30).stop();
		command("fill " + 55 + " " + y + " -1 " + 66 + " " + (y + 11) + " -1 stone_bricks");
		command("tp @a " + X + " " + (y + 1) + " 0.35 180 0");
		server(p -> p.setNoGravity(true));
		ctx.waitTicks(20);
		look(214, 12, 6.2, MIDDLE);
		Film climb = Film.start(ctx, "octopus_climb");
		climb.roll(10);
		server(p -> OctopusArms.stance(p, ArmMode.HOLD));
		climb.roll(30);
		for (int t = 0; t < 70; t++) {
			ctx.runOnClient(mc -> mc.player.setDeltaMovement(0, 0.09, 0));
			look(214, 12, 6.2, MIDDLE);
			climb.roll(1);
		}
		climb.roll(20).stop();
		FixedCamera.leave(ctx);
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private boolean worn() {
		return test(OctopusArms::wears);
	}

	private boolean client() {
		return ctx.computeOnClient(mc -> OctopusArms.wears(mc.player));
	}

	/** From around the player, who looks to the north. @param yaw 0 from the front, to their left */
	private void look(double yaw, double pitch, double far, double up) {
		Vec3 at = ctx.computeOnClient(mc -> mc.player.position()).add(0, up, 0);
		double a = Math.toRadians(yaw), b = Math.toRadians(pitch);
		FixedCamera.follow(ctx, at.add(-Math.sin(a) * Math.cos(b) * far, Math.sin(b) * far, -Math.cos(a) * Math.cos(b) * far), at, 60);
	}

	private void around(String name, double yaw, double pitch, double far, double up) {
		ctx.runOnClient(mc -> mc.player.yBodyRot = mc.player.yBodyRotO = mc.player.getYRot()); // straight, not on its way there
		look(yaw, pitch, far, up);
		ctx.waitTicks(10);
		look(yaw, pitch, far, up);
		ctx.waitTicks(1);
		shot(name);
	}

	private void clear() {
		ctx.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
	}

	/** Somebody who moves: where they are at that very moment. */
	private void following(String name, double yaw, double pitch, double far) {
		following(name, yaw, pitch, far, MIDDLE);
	}

	private void following(String name, double yaw, double pitch, double far, double up) {
		for (int i = 0; i < 4; i++) {
			look(yaw, pitch, far, up);
			ctx.waitTicks(1);
		}
		shot(name);
	}

	private void shiftClick(Item item) {
		double[] at = ctx.computeOnClient(mc -> {
			for (Slot slot : mc.player.containerMenu.slots) if (slot.index >= GearSlot.values().length && slot.getItem().is(item))
				return new double[]{(mc.getWindow().getGuiScaledWidth() - 176) / 2 + slot.x + 8, (mc.getWindow().getGuiScaledHeight() - 190) / 2 + slot.y + 8};
			throw new AssertionError(item + " is not in the inventory");
		});
		ctx.runOnClient(mc -> {
			var event = new net.minecraft.client.input.MouseButtonEvent(at[0], at[1], new net.minecraft.client.input.MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOD_SHIFT));
			mc.gui.screen().mouseClicked(event, false);
			mc.gui.screen().mouseReleased(event);
		});
		ctx.waitTicks(3);
	}
}
