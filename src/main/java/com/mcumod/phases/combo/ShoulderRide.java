package com.mcumod.phases.combo;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.octopus.ClawGrab;
import com.mcumod.phases.octopus.OctopusArms;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.ability.AntAbilities;
import com.mcumod.phases.phase3.ability.PymSize;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ant-Man, small, sits on the shoulder of a friend in a suit of Iron Man. It is the game's own riding, which moves him smoothly for everybody;
 * this says who may, where he sits, and all that puts an end to it. What comes of leaving in the air is {@link Passenger}.
 */
public final class ShoulderRide {

	/**
	 * The shoulder of a body of the usual size, before it leans.
	 *
	 * @param aside of the middle of the body, on the left; @param up its middle, from the feet; @param thick from there to what he sits on
	 */
	private record Shoulder(double aside, double up, double thick) {
	}

	private static final Shoulder PLAIN = new Shoulder(0.46, 1.34, 0.16), HUGE = new Shoulder(0.58, 1.43, 0.27);
	/** What a body leans and rolls around. */
	private static final double HIPS = 0.9;
	/** Any taller, he is not small enough yet, or no longer. */
	private static final double TALLEST = 0.35;
	/** No ground this near under him: he is in the air. */
	private static final double ALOFT = 1.2;
	private static final double KEEPS_PACE = 0.7;
	private static final int RETARGETS = 10;

	/** How a body leans is only known where it is drawn: degrees forward, then to the right. Set by the client. */
	public interface Leaning {
		float[] of(Player carrier);
	}

	public static Leaning leaning = carrier -> new float[2];

	/** @param crouched whether whoever carries him was crouching already */
	private record Seat(ServerPlayer carrier, boolean crouched) {
	}

	private static final Map<ServerPlayer, Seat> SEATS = new HashMap<>();
	/** The two who are at it right now: nobody else is let on. */
	private static Player boards, takes;

	private ShoulderRide() {
	}

	static void register() {
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
				hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer rider && entity instanceof ServerPlayer carrier && board(rider, carrier) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !isAboard(victim) || reaches(source));
		ServerTickEvents.END_SERVER_TICK.register(ShoulderRide::tick);
		// Before the game takes them out of the world: it would take whoever they ride along with them.
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ServerPlayer gone = handler.player;
			if (isAboard(gone)) gone.stopRiding();
			for (ServerPlayer rider : List.copyOf(SEATS.keySet())) {
				Seat seat = SEATS.get(rider);
				if (rider != gone && seat.carrier != gone) continue;
				if (rider != gone && rider.getVehicle() == gone) rider.stopRiding();
				SEATS.remove(rider);
				left(rider, seat.carrier, false);
			}
			Passenger.forget(gone);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SEATS.clear());
	}

	/** Known by both sides. */
	public static boolean isAboard(Entity one) {
		return one instanceof Player && one.getVehicle() instanceof Player;
	}

	/** Asked by the game as somebody gets on. */
	public static boolean isBoarding(Player rider, Player carrier) {
		return rider == boards && carrier == takes;
	}

	/** A whole suit of Iron Man, or at least what covers the shoulders. */
	private static boolean isArmored(Player carrier) {
		return carrier.getItemBySlot(ArmorGantryBlockEntity.slotOf(SuitPiece.CHEST)).getItem() instanceof MarkSuitPieceItem worn && worn.suit().isPowered();
	}

	// ------------------------------------------------------------------------------------------------ where

	private static Shoulder shoulder(Player carrier) {
		ItemStack chest = carrier.getItemBySlot(ArmorGantryBlockEntity.slotOf(SuitPiece.CHEST));
		return chest.getItem() instanceof MarkSuitPieceItem worn && worn.suit() == Phase2Suits.HULKBUSTER ? HUGE : PLAIN;
	}

	/** Where his feet are, for him to sit on the left shoulder. */
	public static Vec3 seat(Player carrier, Player rider) {
		float[] leans = carrier.level().isClientSide() ? leaning.of(carrier) : new float[2];
		return carrier.position().add(on(shoulder(carrier), carrier.getScale(), carrier.yBodyRot, leans[0], leans[1])).subtract(rider.getVehicleAttachmentPoint(carrier));
	}

	/** Upright he is on top of it, and on the back of it once the body lies flat in the air: always on the upper side. */
	private static Vec3 on(Shoulder shoulder, double scale, float yaw, float lean, float roll) {
		return turned(shoulder.aside, shoulder.up, yaw, lean, roll).add(0, shoulder.thick, 0).scale(scale);
	}

	/** The same turns as the body is drawn with. @param aside to the left @param up from the feet */
	static Vec3 turned(double aside, double up, float yaw, float lean, float roll) {
		double l = Math.toRadians(lean), r = Math.toRadians(roll), y = Math.toRadians(yaw), high = up - HIPS;
		double ahead = high * Math.sin(l), above = high * Math.cos(l);
		double left = aside * Math.cos(r) - above * Math.sin(r), top = aside * Math.sin(r) + above * Math.cos(r);
		return new Vec3(left * Math.cos(y) - ahead * Math.sin(y), HIPS + top, left * Math.sin(y) + ahead * Math.cos(y));
	}

	/** Where he gets off: from the shoulder in the air, beside them on the ground. Where they are themselves there is always room. */
	public static Vec3 off(Player carrier, Player rider) {
		// Whoever sits in something has their feet in the ground.
		Entity under = carrier.getRootVehicle();
		Vec3 feet = under.position();
		if (isAloft(carrier)) {
			Vec3 seat = seat(carrier, rider);
			return fits(rider, seat) ? seat : feet;
		}
		for (int turn : new int[]{-90, 90, 0, 180}) {
			Vec3 at = feet.add(Vec3.directionFromRotation(0, carrier.yBodyRot + turn).scale(under.getBbWidth() / 2 + rider.getBbWidth() / 2 + 0.2));
			if (fits(rider, at) && !rider.level().noCollision(rider, box(rider, at).move(0, -0.6, 0))) return at;
		}
		for (double up = 0; up <= 2; up += 0.25) if (fits(rider, feet.add(0, up, 0))) return feet.add(0, up, 0);
		return feet;
	}

	private static AABB box(Player rider, Vec3 feet) {
		return rider.getDimensions(rider.getPose()).makeBoundingBox(feet);
	}

	private static boolean fits(Player rider, Vec3 feet) {
		return rider.level().noCollision(rider, box(rider, feet).deflate(1.0e-3));
	}

	private static boolean isAloft(Player one) {
		return !one.onGround() && one.level().noCollision(one, one.getBoundingBox().expandTowards(0, -ALOFT, 0));
	}

	// ------------------------------------------------------------------------------------------------ on and off

	private static boolean board(ServerPlayer rider, ServerPlayer carrier) {
		if (!rider.getMainHandItem().isEmpty() || !TeamCombos.partners(rider, carrier) || rider.isPassenger() || rider.isVehicle() || carrier.isVehicle() || rider.isShiftKeyDown()) return false;
		if (over(rider, carrier) || refuses(carrier) || rider.hasAttached(McuAttachments.WEB_LINE)) return false;
		// Looks where they are going. Before he is on: his game takes no more orders of that kind then.
		rider.connection.teleport(rider.getX(), rider.getY(), rider.getZ(), carrier.getYRot(), carrier.getXRot());
		boards = rider;
		takes = carrier;
		try {
			if (!rider.startRiding(carrier)) return false;
		} finally {
			boards = takes = null;
		}
		if (rider.getAbilities().flying) {
			rider.getAbilities().flying = false;
			rider.onUpdateAbilities();
		}
		SEATS.put(rider, new Seat(carrier, carrier.isShiftKeyDown()));
		tell(carrier);
		carrier.sendOverlayMessage(Component.translatable("message.mcu.shoulder", rider.getDisplayName()));
		return true;
	}

	/** Gets off by himself, to grow for instance. */
	public static void leave(ServerPlayer rider) {
		if (isAboard(rider)) rider.stopRiding();
	}

	/** The game tells everybody around who rides whom, but never the one who is ridden. */
	private static void tell(ServerPlayer carrier) {
		if (!carrier.hasDisconnected()) carrier.connection.send(new ClientboundSetPassengersPacket(carrier));
	}

	private static boolean refuses(ServerPlayer carrier) {
		return carrier.onGround() && carrier.isShiftKeyDown();
	}

	/** Whatever makes it impossible to go on, whoever it comes from. */
	private static boolean over(ServerPlayer rider, ServerPlayer carrier) {
		return !carrier.isAlive() || carrier.isRemoved() || carrier.isSpectator() || carrier.isPassenger() || carrier.isSleeping() || Astral.is(carrier) || !isArmored(carrier)
				|| rider.level() != carrier.level() || !rider.isAlive() || rider.isSpectator() || Astral.is(rider)
				// The arms take the place of whoever sits there, and those a claw holds go where it wants.
				|| OctopusArms.wears(carrier) || OctopusArms.wears(rider) || ClawGrab.isHeld(carrier) || ClawGrab.isHeld(rider)
				|| !AntAbilities.able(rider) || !PymSize.isSmall(rider) || rider.getBbHeight() > TALLEST || !TeamCombos.partners(rider, carrier);
	}

	private static void tick(MinecraftServer server) {
		for (ServerPlayer rider : List.copyOf(SEATS.keySet())) {
			Seat seat = SEATS.get(rider);
			ServerPlayer carrier = seat.carrier;
			if (rider.getVehicle() != carrier) {
				SEATS.remove(rider);
				left(rider, carrier, true);
				continue;
			}
			// Landing with the key held is no refusal: it has to be pressed there.
			boolean refuses = refuses(carrier) && !seat.crouched;
			if (refuses || over(rider, carrier)) {
				rider.stopRiding();
				SEATS.remove(rider);
				left(rider, carrier, false);
				continue;
			}
			if (seat.crouched != carrier.isShiftKeyDown()) SEATS.put(rider, new Seat(carrier, carrier.isShiftKeyDown()));
			if (rider.tickCount % RETARGETS == 0) {
				// Those who were after him would strike at nothing.
				for (Mob mob : rider.level().getEntitiesOfClass(Mob.class, rider.getBoundingBox().inflate(40), m -> m.getTarget() == rider)) mob.setTarget(mob.canAttack(carrier) ? carrier : null);
			}
		}
		Passenger.fall(server);
	}

	/** He is off already, whatever the reason. @param himself rather than thrown off by what happened to them */
	private static void left(ServerPlayer rider, ServerPlayer carrier, boolean himself) {
		tell(carrier);
		rider.setOnGround(false); // it was last heard of as he got on
		if (!rider.isAlive() || rider.isRemoved() || rider.hasDisconnected() || !isAloft(rider)) return;
		FallGuard.untilLanding(rider);
		FallGuard.protect(rider, 40);
		if (!himself || !TeamCombos.partners(carrier, rider)) return;
		Vec3 aside = Vec3.directionFromRotation(0, carrier.yBodyRot - 90);
		rider.setDeltaMovement(carrier.getKnownMovement().scale(KEEPS_PACE).add(aside.scale(0.12)).add(0, 0.2, 0));
		rider.syncVelocity = true; // also tells the player himself, who owns his own movement
		Passenger.dropped(carrier, rider);
	}

	/** What still gets at him up there: the water, the fire, hunger, the end of the world; no blow, and no wall they brush against. */
	private static boolean reaches(DamageSource source) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
		return source.getEntity() == null && source.getDirectEntity() == null && !source.is(DamageTypeTags.IS_EXPLOSION) && !source.is(DamageTypeTags.IS_PROJECTILE) && !source.is(DamageTypeTags.IS_FALL)
				&& !source.is(DamageTypes.IN_WALL) && !source.is(DamageTypes.FLY_INTO_WALL) && !source.is(DamageTypes.CRAMMING);
	}
}
