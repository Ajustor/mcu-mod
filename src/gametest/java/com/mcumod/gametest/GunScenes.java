package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.CastEventPayload;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.contract.ContractEntities;
import com.mcumod.phases.contract.entity.Captive;
import com.mcumod.phases.invasion.InvasionItems;
import com.mcumod.phases.invasion.entity.InvasionEntities;
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.ability.AgentTactics;
import com.mcumod.phases.phase2.ability.StoneAbilities;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.story.entity.EnergyBolt;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.item.EnergyWeaponItem;
import com.mcumod.phases.story.item.StoryItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Every weapon that shoots, in the hands of those who hold it: at rest, walking and aiming, from all around, in either hand, then in one's own.
 * Always the same place for the same weapon, so that two series can be put side by side. Pictures to be looked at.
 */
class GunScenes extends HeroScenes {

	private static final List<List<Item>> RACKS = List.of(
			List.of(StoryItems.HYDRA_PISTOL, StoryItems.SHIELD_PISTOL, StoryItems.SKULL_PISTOL, Phase2Items.ICER, Phase2Items.GRAPPLE_GUN),
			List.of(StoryItems.HYDRA_RIFLE, StoryItems.HYDRA_CANNON, InvasionItems.CHITAURI_RIFLE, InvasionItems.CHITAURI_LANCE, Phase2Items.LOKI_SCEPTER));
	/** Those whose shot is a power of whoever holds them. */
	private static final Map<Item, String> POWERS = Map.of(Phase2Items.ICER, AgentTactics.ICER.toString(), Phase2Items.GRAPPLE_GUN, AgentAbilities.GRAPPLE.toString(),
			Phase2Items.LOKI_SCEPTER, StoneAbilities.SCEPTER_BOLT.toString());
	private static final Map<String, Float> AROUND = new java.util.TreeMap<>(Map.of("1_front", 0f, "2_three_quarters", 40f, "3_right_side", 90f, "4_left_side", -90f, "5_back", 180f));
	private static final double APART = 1.3, ROW = -3.7;

	private record Man(EntityType<? extends Trooper> type, Item gun) {
	}

	private static final List<List<Man>> SQUADS = List.of(
			List.of(new Man(StoryEntities.HYDRA_OFFICER, StoryItems.HYDRA_PISTOL), new Man(StoryEntities.RED_SKULL, StoryItems.SKULL_PISTOL), new Man(StoryEntities.STRUCKER, StoryItems.HYDRA_PISTOL),
					new Man(StoryEntities.ZEMO, StoryItems.HYDRA_PISTOL), new Man(ContractEntities.CAPTIVE_OFFICER, StoryItems.HYDRA_PISTOL)),
			List.of(new Man(StoryEntities.SHIELD_AGENT, StoryItems.SHIELD_PISTOL), new Man(StoryEntities.SHIELD_SENIOR_AGENT, StoryItems.SHIELD_PISTOL), new Man(StoryEntities.ENTHRALLED_AGENT, StoryItems.SHIELD_PISTOL),
					new Man(ContractEntities.CAPTIVE_AGENT, StoryItems.SHIELD_PISTOL), new Man(StoryEntities.LOKI, Phase2Items.LOKI_SCEPTER)),
			List.of(new Man(StoryEntities.HYDRA_RIFLEMAN, StoryItems.HYDRA_RIFLE), new Man(StoryEntities.HYDRA_HEAVY, StoryItems.HYDRA_CANNON), new Man(InvasionEntities.CHITAURI_SOLDIER, InvasionItems.CHITAURI_RIFLE),
					new Man(InvasionEntities.CHITAURI_LANCER, InvasionItems.CHITAURI_LANCE)));

	private final List<ServerPlayer> wide = new ArrayList<>(), slim = new ArrayList<>();
	private int number, shots, strays;

	GunScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamemode creative @a");
		command("time set noon");
		command("fill 45 " + (y - 1) + " -12 76 " + (y - 1) + " 20 minecraft:smooth_stone");
		command("fill 45 " + y + " -12 76 " + (y + 14) + " -12 minecraft:light_gray_concrete");
		ctx.getInput().resizeWindow(1600, 900);
		String part = Played.part();
		if (part == null || part.isEmpty() || part.equals("players")) players();
		if (part == null || part.isEmpty() || part.equals("soldiers")) soldiers();
		if (part == null || part.isEmpty() || part.equals("own")) own();
		if (shots + strays > 0) check(shots + " shots left from the hand that has the gun, " + strays + " did not", strays == 0);
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void picture(String name) {
		shot(String.format("%03d_%s", ++number, name));
	}

	private void look(double far) {
		command("tp @p 60.5 " + y + " 9 180 0");
		FixedCamera.place(ctx, new Vec3(60.5, y + 1.3, ROW + far), new Vec3(60.5, y + 1.02, ROW), 40);
	}

	// ------------------------------------------------------------------------------------------------ players

	/** Five of each build: a game without their skin gives them one of its own, by their id. */
	private void recruit() {
		sp.getServer().runOnServer(s -> {
			for (int i = 0; wide.size() < 5 || slim.size() < 5; i++) {
				String name = "Gun" + i;
				List<ServerPlayer> crew = Math.floorMod(Doll.id(name).id().hashCode(), 18) < 9 ? slim : wide;
				if (crew.size() == 5) continue;
				ServerPlayer one = Doll.join(s, name);
				one.getAbilities().invulnerable = true;
				one.setMainArm(crew == slim ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
				one.snapTo(50 + i, y, 15, 0, 0);
				crew.add(one);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			for (List<ServerPlayer> crew : List.of(wide, slim)) for (ServerPlayer one : crew) one.doTick();
		});
		check("five slim players and five who are not", soon(100, () -> ctx.computeOnClient(mc -> mc.level.players().stream().filter(p -> p != mc.player && p.getSkin().model() == PlayerModelType.SLIM
				&& p.getMainArm() == HumanoidArm.LEFT).count() == 5 && mc.level.players().stream().filter(p -> p != mc.player && p.getSkin().model() == PlayerModelType.WIDE).count() == 5)));
	}

	private void place(List<ServerPlayer> crew, float yaw, float pitch) {
		sp.getServer().runOnServer(s -> {
			for (List<ServerPlayer> each : List.of(wide, slim)) for (int i = 0; i < each.size(); i++) {
				ServerPlayer one = each.get(i);
				if (each != crew) one.snapTo(50 + i, y, 15, 0, 0);
				else one.snapTo(60.5 + (i - 2) * APART, y, ROW, yaw, pitch);
				one.setYBodyRot(yaw);
				one.setYHeadRot(yaw);
				one.setDeltaMovement(Vec3.ZERO);
			}
		});
	}

	/** The body follows the head by itself, but not all the way: for each of them to be seen from the same side. */
	private void face(List<ServerPlayer> crew, float yaw) {
		List<UUID> ids = crew.stream().map(Entity::getUUID).toList();
		ctx.runOnClient(mc -> ids.stream().map(mc.level::getPlayerByUUID).forEach(one -> one.yBodyRot = one.yBodyRotO = yaw));
	}

	/** @param seen whether what they shoot is left to fly */
	private void fire(List<ServerPlayer> crew, List<Item> rack, boolean seen) {
		sp.getServer().runOnServer(s -> {
			for (int i = 0; i < rack.size(); i++) if (rack.get(i) instanceof EnergyWeaponItem gun) gun.use(crew.get(i).level(), crew.get(i), InteractionHand.MAIN_HAND);
			for (Entity bolt : s.overworld().getEntities(StoryEntities.ENERGY_BOLT, e -> e.tickCount == 0)) {
				ServerPlayer by = crew.stream().min(java.util.Comparator.comparingDouble(bolt::distanceToSqr)).orElseThrow();
				leaves(by.position(), by.getYRot(), by.getMainArm(), bolt.position());
			}
			if (!seen) s.overworld().getEntities(StoryEntities.ENERGY_BOLT, e -> true).forEach(Entity::discard);
		});
		List<UUID> ids = crew.stream().map(Entity::getUUID).toList();
		ctx.runOnClient(mc -> {
			for (int i = 0; i < rack.size(); i++) {
				String power = POWERS.get(rack.get(i));
				Player one = power == null ? null : mc.level.getPlayerByUUID(ids.get(i));
				if (one != null) BodyAnim.cast(one, power);
			}
		});
	}

	/** What is shot leaves from the side of the arm that has the gun. */
	private void leaves(Vec3 feet, float yaw, HumanoidArm arm, Vec3 from) {
		double a = Math.toRadians(yaw), right = -(from.x - feet.x) * Math.cos(a) - (from.z - feet.z) * Math.sin(a);
		if (arm == HumanoidArm.RIGHT ? right > 0.05 : right < -0.05) shots++;
		else strays++;
	}

	private void aimed(List<ServerPlayer> crew, List<Item> rack, float yaw, float pitch, String name) {
		aimed(crew, rack, yaw, pitch, false, name);
	}

	private void aimed(List<ServerPlayer> crew, List<Item> rack, float yaw, float pitch, boolean seen, String name) {
		place(crew, yaw, pitch);
		ctx.waitTicks(24); // whatever they did before is over
		face(crew, yaw);
		fire(crew, rack, false);
		ctx.waitTicks(6);
		if (seen) fire(crew, rack, true);
		ctx.waitTicks(1);
		picture(name);
		sp.getServer().runOnServer(s -> s.overworld().getEntities(StoryEntities.ENERGY_BOLT, e -> true).forEach(Entity::discard));
	}

	private void players() {
		recruit();
		look(5.5);
		for (int r = 0; r < RACKS.size(); r++) for (List<ServerPlayer> crew : List.of(wide, slim)) {
			List<Item> rack = RACKS.get(r);
			String who = (r == 0 ? "small_" : "long_") + (crew == wide ? "wide_right_" : "slim_left_");
			sp.getServer().runOnServer(s -> {
				for (int i = 0; i < 5; i++) crew.get(i).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(rack.get(i)));
			});
			AROUND.forEach((from, yaw) -> {
				place(crew, yaw, 0);
				ctx.waitTicks(8);
				face(crew, yaw);
				ctx.waitTicks(4);
				picture(who + "rest_" + from);
			});
			for (float yaw : new float[]{-90, 40}) {
				for (int step = 0; step < 14; step++) {
					double gone = (step - 13) * 0.16, a = Math.toRadians(yaw);
					sp.getServer().runOnServer(s -> {
						for (int i = 0; i < 5; i++) {
							crew.get(i).snapTo(60.5 + (i - 2) * APART - Math.sin(a) * gone, y, ROW + Math.cos(a) * gone, yaw, 0);
							crew.get(i).setYBodyRot(yaw);
							crew.get(i).setYHeadRot(yaw);
						}
					});
					ctx.waitTicks(1);
				}
				picture(who + "walking_" + (int) yaw);
			}
			AROUND.forEach((from, yaw) -> aimed(crew, rack, yaw, 0, who + "aiming_" + from));
			aimed(crew, rack, 180, 0, true, who + "shooting_5_back");
			aimed(crew, rack, 40, 0, true, who + "shooting_2_three_quarters");
			aimed(crew, rack, 90, -40, who + "aiming_up");
			aimed(crew, rack, 90, 40, who + "aiming_down");
			sp.getServer().runOnServer(s -> crew.forEach(one -> one.setShiftKeyDown(true)));
			aimed(crew, rack, 40, 0, who + "crouching");
			sp.getServer().runOnServer(s -> crew.forEach(one -> one.setShiftKeyDown(false)));
			if (crew == wide) {
				turned(true);
				aimed(crew, rack, 40, 0, who + "hulk_aiming");
				place(crew, 40, 0);
				ctx.waitTicks(24);
				face(crew, 40);
				ctx.waitTicks(4);
				picture(who + "hulk_rest");
				turned(false);
			}
			SuitDefinition suit = r == 0 ? Phase1Suits.MARK_III : Phase1Suits.MARK_VII;
			sp.getServer().runOnServer(s -> crew.forEach(one -> dress(one, suit)));
			ctx.waitTicks(40);
			place(crew, 40, 0);
			ctx.waitTicks(20);
			face(crew, 40);
			ctx.waitTicks(4);
			picture(who + "suit_rest");
			aimed(crew, rack, 40, 0, who + "suit_aiming");
			sp.getServer().runOnServer(s -> crew.forEach(this::reset));
			ctx.waitTicks(30);
		}
		sp.getServer().runOnServer(s -> {
			List<ServerPlayer> all = new ArrayList<>(wide);
			all.addAll(slim);
			wide.clear();
			slim.clear();
			all.forEach(s.getPlayerList()::remove);
		});
		FixedCamera.leave(ctx);
	}

	/** The Hulk does not put down what he has in his hand. */
	private void turned(boolean hulk) {
		sp.getServer().runOnServer(s -> {
			for (ServerPlayer one : wide) {
				one.setAttached(McuAttachments.HERO_PROFILE, hulk ? HeroProfile.NONE.with(HulkAbilities.PATH).withTransformed(true) : HeroProfile.NONE);
				one.setAttached(McuAttachments.RESOURCES, one.getAttachedOrCreate(McuAttachments.RESOURCES).setEnabled(HulkAbilities.RAGE, hulk).add(HulkAbilities.RAGE, hulk ? 100 : 0));
				HeroStats.update(one);
			}
		});
		ctx.waitTicks(HulkAbilities.GROW + 10);
	}

	// ------------------------------------------------------------------------------------------------ soldiers

	private void squad(List<Man> men, boolean left, float yaw, float pitch, int action, int ticks, String name) {
		List<Trooper> all = new ArrayList<>();
		server(p -> {
			for (int i = 0; i < men.size(); i++) {
				Trooper one = men.get(i).type.create(p.level(), EntitySpawnReason.EVENT);
				one.setUUID(new UUID(7, 4 * i));
				if (one instanceof Captive captive) {
					captive.bind();
					captive.free();
				}
				one.setNoAi(true);
				one.setLeftHanded(left);
				one.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(men.get(i).gun));
				one.snapTo(60.5 + (i - (men.size() - 1) / 2.0) * APART, y, ROW, yaw, pitch);
				one.setYBodyRot(yaw);
				one.setYHeadRot(yaw);
				p.level().addFreshEntity(one);
				one.act(action == Trooper.AIM && men.get(i).type == StoryEntities.HYDRA_HEAVY ? Trooper.CHARGE : action);
				all.add(one);
				leaves(one.position(), yaw, one.getMainArm(), one.muzzle());
			}
		});
		if (action == Trooper.NONE && ticks < 0) {
			for (int step = 0; step < 14; step++) {
				double a = Math.toRadians(yaw);
				server(p -> all.forEach(one -> one.setPos(one.getX() - Math.sin(a) * 0.11, y, one.getZ() + Math.cos(a) * 0.11)));
				ctx.waitTicks(1);
			}
		} else {
			ctx.waitTicks(ticks);
		}
		if (name.contains("shooting")) {
			server(p -> all.forEach(one -> EnergyBolt.fire(p.level(), one, one.muzzle(), one.muzzle().add(one.getLookAngle().scale(12)), 1.5, 0, 0, EnergyBolt.TESSERACT)));
			ctx.waitTicks(1);
		}
		picture(name);
		server(p -> {
			all.forEach(Entity::discard);
			p.level().getServer().overworld().getEntities(StoryEntities.ENERGY_BOLT, e -> true).forEach(Entity::discard);
		});
		ctx.waitTicks(2);
	}

	private void soldiers() {
		look(5.5);
		String[] names = {"hydra", "shield", "long"};
		for (int i = 0; i < SQUADS.size(); i++) {
			List<Man> men = SQUADS.get(i);
			String who = "soldiers_" + names[i] + "_";
			AROUND.forEach((from, yaw) -> squad(men, false, yaw, 0, Trooper.NONE, 8, who + "rest_" + from));
			AROUND.forEach((from, yaw) -> squad(men, false, yaw, 0, Trooper.AIM, 12, who + "aiming_" + from));
			squad(men, false, 180, 0, Trooper.AIM, 12, who + "shooting_back");
			squad(men, true, 180, 0, Trooper.AIM, 12, who + "left_shooting_back");
			squad(men, false, 40, 0, Trooper.AIM, 12, who + "shooting_three_quarters");
			squad(men, false, 90, -30, Trooper.AIM, 12, who + "aiming_up");
			squad(men, false, 90, 30, Trooper.AIM, 12, who + "aiming_down");
			squad(men, false, -90, 0, Trooper.NONE, -1, who + "walking");
			squad(men, true, 40, 0, Trooper.NONE, 8, who + "left_rest");
			squad(men, true, 0, 0, Trooper.AIM, 12, who + "left_aiming_front");
			squad(men, true, -40, 0, Trooper.AIM, 12, who + "left_aiming_three_quarters");
			squad(men, true, 40, 0, Trooper.RADIO, 12, who + "left_radio");
		}
		FixedCamera.leave(ctx);
	}

	// ------------------------------------------------------------------------------------------------ one's own

	private void own() {
		view(CameraType.FIRST_PERSON, 180, 0);
		for (HumanoidArm arm : HumanoidArm.values()) {
			ctx.runOnClient(mc -> {
				mc.options.mainHand().set(arm);
				mc.options.broadcastOptions();
			});
			for (List<Item> rack : RACKS) for (Item gun : rack) {
				server(p -> {
					p.getInventory().clearContent();
					p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(gun));
				});
				ctx.waitTicks(16);
				String name = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(gun).getPath();
				picture("own_" + arm.getSerializedName() + "_" + name);
				if (gun instanceof EnergyWeaponItem) ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
				else server(p -> ServerPlayNetworking.send(p, new CastEventPayload(p.getId(), POWERS.get(gun), 0)));
				ctx.waitTicks(gun instanceof EnergyWeaponItem ? 1 : 2);
				picture("own_" + arm.getSerializedName() + "_" + name + "_fires");
				ctx.waitTicks(4);
			}
		}
		ctx.runOnClient(mc -> {
			mc.options.mainHand().set(HumanoidArm.RIGHT);
			mc.options.broadcastOptions();
		});
	}
}
