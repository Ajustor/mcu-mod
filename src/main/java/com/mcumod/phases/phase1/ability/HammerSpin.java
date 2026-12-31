package com.mcumod.phases.phase1.ability;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.item.ThrowableWeapon;
import com.mcumod.phases.Renunciation;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import com.mcumod.phases.phase2.astral.Astral;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Mjolnir spun by its strap, for as long as right click is held: it charges the throw ({@link SpunThrow}). The button is an
 * ordinary use of the item, which slows nobody down; the movement seen by all is {@link #SPIN}, set here every tick from what
 * the hand really does. It outlives the button while the hammer slows down, and may be shown without any button.
 */
public final class HammerSpin {

	/** From this level of slowness, somebody is stunned or tied up rather than slowed down. */
	private static final int HELD_DOWN = 6;

	/**
	 * @param since  game time of the start
	 * @param charge share of the full strength the throw already had at the start
	 */
	public record Spin(long since, SpinMotion motion, float charge, boolean offHand) {

		private static final StreamCodec<ByteBuf, SpinMotion> MOTION = StreamCodec.composite(
				ByteBufCodecs.FLOAT, SpinMotion::speed,
				ByteBufCodecs.FLOAT, SpinMotion::angle,
				ByteBufCodecs.VAR_INT, SpinMotion::rises,
				SpinMotion::new);

		static final StreamCodec<ByteBuf, Spin> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_LONG, Spin::since,
				MOTION, Spin::motion,
				ByteBufCodecs.FLOAT, Spin::charge,
				ByteBufCodecs.BOOL, Spin::offHand,
				Spin::new);

		public InteractionHand hand() {
			return offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
		}

		private boolean isHeld() {
			return motion.rises() == SpinMotion.HELD;
		}

		/** Only shown: nothing is held, and no throw has anything to gain from it. */
		public boolean isGesture() {
			return !isHeld() && charge <= 0f;
		}

		/** Rises with the time spent holding it, falls with the speed; one that is only shown has none. */
		private float chargeAt(long time) {
			long age = Math.max(0, time - since);
			if (isHeld()) return Math.min(1f, charge + age / (float) SpinMotion.FULL_AFTER);
			return charge <= 0 || motion.speed() <= 0 ? 0f : charge * motion.speedAt(age) / motion.speed();
		}
	}

	/** On a player: the hammer turning in their hand. Seen by everybody, never saved. */
	public static final AttachmentType<Spin> SPIN = AttachmentRegistry.create(McuMod.id("hammer_spin"),
			b -> b.syncWith(Spin.STREAM_CODEC, AttachmentSyncPredicate.all()));

	private HammerSpin() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(HammerSpin::update));
		Renunciation.ends(ThorAbilities.PATH, HammerSpin::stop);
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> stop(player));
	}

	/** Whether right click with that hand spins it now. A shield in the other hand keeps the click for itself. Asked by both sides. */
	public static boolean canSpin(Player player, InteractionHand hand) {
		ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
		return ThrowableWeapon.hand(player) == hand && !other.has(DataComponents.BLOCKS_ATTACKS) && isFree(player)
				&& player.getItemInHand(hand).getItem() instanceof ThorWeaponItem weapon && weapon.spins() && weapon.obeys(player);
	}

	private static boolean isFree(Player player) {
		if (!player.isAlive() || player.isSpectator() || player.isPassenger() || Astral.is(player)) return false;
		MobEffectInstance slowed = player.getEffect(MobEffects.SLOWNESS);
		return player.getAttachedOrElse(McuAttachments.WEBBED, 0L) <= player.level().getGameTime() && (slowed == null || slowed.getAmplifier() < HELD_DOWN);
	}

	/**
	 * Mjolnir makes a few turns in the hand that holds it, then slows down: only a gesture, it charges nothing and asks for no
	 * button. Does nothing without Mjolnir in hand, nor to a player who is already spinning it.
	 *
	 * @param ticks during which it gathers speed, {@link SpinMotion#FULL_AFTER} to reach the highest
	 */
	public static void show(ServerPlayer player, int ticks) {
		boolean offHand = !player.getMainHandItem().is(Phase1Items.MJOLNIR);
		Spin now = player.getAttached(SPIN);
		if (ticks <= 0 || offHand && !player.getOffhandItem().is(Phase1Items.MJOLNIR) || now != null && now.isHeld()) return;
		carryOn(player, now, ticks, 0f, offHand);
	}

	/** Whether it still turns in that hand after the button, with some of the strength it gathered. */
	public static boolean isCharged(Player player, InteractionHand hand) {
		Spin spin = player.getAttached(SPIN);
		return spin != null && spin.hand() == hand && spin.chargeAt(player.level().getGameTime()) > 0;
	}

	/** Ticks of spinning a throw from that hand is worth at this instant, as the server counted them. */
	static float ticks(ServerPlayer player, InteractionHand hand) {
		Spin spin = player.getAttached(SPIN);
		return spin == null || spin.hand() != hand || !player.getItemInHand(hand).is(Phase1Items.MJOLNIR) ? 0f
				: spin.chargeAt(player.level().getGameTime()) * SpinMotion.FULL_AFTER;
	}

	/** The hammer is no longer in that hand, or not in that world: nothing left to slow down. */
	static void stop(ServerPlayer player) {
		if (isUsing(player)) player.stopUsingItem();
		player.removeAttached(SPIN);
	}

	private static boolean isUsing(Player player) {
		return player.isUsingItem() && player.getUseItem().is(Phase1Items.MJOLNIR);
	}

	/** Whatever ends it ends up here: button released, hand or slot changed, weapon dropped, death, a stun, a hammer that no longer obeys. */
	private static void update(ServerPlayer player) {
		Spin spin = player.getAttached(SPIN);
		boolean using = isUsing(player);
		if (spin == null && !using) return;
		InteractionHand hand = using ? player.getUsedItemHand() : spin.hand();
		if (!player.isAlive() || !player.getItemInHand(hand).is(Phase1Items.MJOLNIR)) {
			stop(player);
			return;
		}
		boolean stopped = using && !canSpin(player, hand);
		if (stopped) player.stopUsingItem();
		long now = player.level().getGameTime();
		if (using && !stopped) {
			if (spin == null || !spin.isHeld() || spin.hand() != hand) {
				carryOn(player, spin, SpinMotion.HELD, spin == null || spin.hand() != hand ? 0f : spin.chargeAt(now), hand == InteractionHand.OFF_HAND);
			}
		} else if (spin != null && spin.isHeld()) {
			carryOn(player, spin, 0, stopped ? 0f : spin.chargeAt(now), spin.offHand());
		} else if (spin != null && spin.motion().isOver(now - spin.since())) {
			player.removeAttached(SPIN);
		}
	}

	/** From the speed and the place it has at this instant, if it already turned in that hand. */
	private static void carryOn(ServerPlayer player, Spin before, int rises, float charge, boolean offHand) {
		long now = player.level().getGameTime();
		SpinMotion next = before == null || before.offHand() != offHand ? new SpinMotion(0f, 0f, rises) : before.motion().then(Math.max(0, now - before.since()), rises);
		player.setAttached(SPIN, new Spin(now, next, charge, offHand));
	}
}
