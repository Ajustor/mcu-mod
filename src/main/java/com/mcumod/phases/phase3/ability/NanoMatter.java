package com.mcumod.phases.phase3.ability;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.matter.MovingMatter;
import com.mcumod.core.matter.Needs;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase3.ability.NanoSharing.Need;
import com.mcumod.phases.phase3.space.Vacuum;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The nanites of a worn suit go where they are needed, see {@link NanoSharing}. The server alone knows how many are left and what
 * their wearer does; it says so to everybody, and each game works out the same body from it. Nothing depends on the holes but how a
 * fall is taken: a blow finds the armour it always did, and the suit keeps the air in.
 */
public final class NanoMatter {

	/** Ticks a weapon stays out after it was used, the arm that made it with it. */
	public static final int STAYS = 100;
	/** The same for an arm that only fired: longer than it takes to fire again. */
	private static final int FIRED = 14;
	/** Blocks of fall before it is one: a jump is not. */
	private static final double FALLS = 1.5;

	/**
	 * What everybody is told.
	 *
	 * @param missing see {@link NanoSharing#missing}
	 * @param needs   see {@link Need}
	 */
	public record State(int missing, int needs) {

		static final StreamCodec<ByteBuf, State> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, State::missing,
				ByteBufCodecs.VAR_INT, State::needs,
				State::new);

		/** Of a suit as good as new, at rest. */
		public static final State WHOLE = new State(0, 0);
	}

	/** On whoever wears some of them. Seen by everybody, never saved. */
	public static final AttachmentType<State> STATE = AttachmentRegistry.create(McuMod.id("nano_matter"),
			b -> b.syncWith(State.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** What the server follows for one player. */
	private static final class Wearer {
		private final MovingMatter matter = NanoSharing.matter();
		private final Needs needs = NanoSharing.needs();
		private int there, falling;
		/** Tick of the server at which the right arm last was a weapon, and at which each of them last fired. */
		private int weapon = Integer.MIN_VALUE / 2, right = Integer.MIN_VALUE / 2, left = Integer.MIN_VALUE / 2;
	}

	private static final Map<ServerPlayer, Wearer> WEARERS = new WeakHashMap<>();

	private static final Set<String> BOTH_HANDS = Set.of(Mark85Weapons.BOLTS.toString(), Mark85Weapons.BURST.toString(), Mark85Weapons.COLLECTOR.toString());
	/** What the right arm turns into. */
	private static final Set<String> WEAPONS = Set.of(NanoSuit.Weapon.BLADE.id.toString(), NanoSuit.Weapon.SHIELD.id.toString(), NanoSuit.Weapon.CANNON.id.toString(),
			NanoSuit.Weapon.HAMMER.id.toString(), NanoSuit.Weapon.CLAMPS.id.toString(), NanoSuit.Weapon.SENTRIES.id.toString(), Mark85Weapons.BLADE.toString());

	private NanoMatter() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(NanoMatter::update));
	}

	public static State of(Player player) {
		return player.getAttachedOrElse(STATE, State.WHOLE);
	}

	/** A power was used: which arm did that. */
	public static void used(ServerPlayer player, AbilityId ability) {
		Wearer wearer = WEARERS.get(player);
		if (wearer == null) return;
		String id = ability.toString();
		if (WEAPONS.contains(id)) wearer.weapon = now(player);
		boolean both = BOTH_HANDS.contains(id), one = id.equals(IronManAbilities.REPULSOR.toString()), left = SuitParts.isLeftHanded(player);
		if (both || one && !left) wearer.right = now(player);
		if (both || one && left) wearer.left = now(player);
	}

	private static void update(ServerPlayer player) {
		int there = player.isAlive() && !player.isSpectator() ? SuitPart.mask(NanoSuit.worn(player)) : 0;
		if (there == 0) {
			WEARERS.remove(player);
			if (player.hasAttached(STATE)) player.removeAttached(STATE);
			return;
		}
		Wearer wearer = WEARERS.computeIfAbsent(player, p -> new Wearer());
		wearer.there = there;
		State told = player.getAttached(STATE);
		float wear = NanoSharing.wear(wear(player), there), store = store(player) / NanoSuit.NANITES.max();
		State state = new State(told == null ? NanoSharing.missing(wear, store) : NanoSharing.missing(wear, store, told.missing), wearer.needs.tick(does(player, wearer)));
		wearer.falling = (state.needs & Need.FALL.bit()) == 0 ? 0 : wearer.falling + 1;
		wearer.matter.tick(NanoSharing.left(state.missing), NanoSharing.wanted(state.needs), there);
		if (!state.equals(told)) player.setAttached(STATE, state);
	}

	private static float store(ServerPlayer player) {
		return player.getAttachedOrCreate(McuAttachments.RESOURCES).get(NanoSuit.NANITES);
	}

	private static float[] wear(Player player) {
		float[] wear = new float[SuitPart.values().length];
		for (SuitPart part : SuitPart.values()) {
			ItemStack piece = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(part.piece()));
			wear[part.ordinal()] = piece.isDamageableItem() ? piece.getDamageValue() / (float) piece.getMaxDamage() : 0f;
		}
		return wear;
	}

	/** At this very tick, see {@link Needs} for the rest. */
	private static int does(ServerPlayer player, Wearer wearer) {
		int needs = 0;
		boolean flies = HoverFlight.isUp(player);
		if (flies) needs |= Need.FLIGHT.bit();
		else if (!player.onGround() && player.fallDistance > FALLS && !player.isInWater() && !player.isPassenger() && !player.onClimbable()) needs |= Need.FALL.bit();
		String held = player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability();
		if (held.equals(NanoSuit.Weapon.SHIELD.id.toString())) {
			needs |= Need.RIGHT_SHIELD.bit();
			wearer.weapon = now(player); // it stays out for a while once it is lowered
		}
		if (held.equals(Mark85Weapons.SHIELD.toString())) needs |= Need.LEFT_SHIELD.bit();
		boolean both = BOTH_HANDS.contains(held);
		if (both || NanoSuit.armed(player) && stays(player, wearer.weapon, STAYS) || stays(player, wearer.right, FIRED) || Mark85Weapons.isBladeLit(player)) needs |= Need.RIGHT_ARM.bit();
		if (both || stays(player, wearer.left, FIRED)) needs |= Need.LEFT_ARM.bit();
		boolean closed = NanoSuit.worn(player).contains(SuitPart.HELMET) && !player.getAttachedOrElse(McuAttachments.HELMET_OPEN, false);
		if (closed && (player.isUnderWater() || Vacuum.isAirless(player.level()))) needs |= Need.SEALED.bit();
		return needs;
	}

	private static boolean stays(ServerPlayer player, int since, int ticks) {
		return now(player) - since < ticks;
	}

	private static int now(ServerPlayer player) {
		return player.level().getServer().getTickCount();
	}

	/**
	 * The end of a fall, for those whose nanites had the time to run to their legs.
	 *
	 * @return what is left of the damage: never more than it was, and never none of it
	 */
	public static float landing(LivingEntity victim, DamageSource source, float damage) {
		if (!(victim instanceof ServerPlayer player) || !source.is(DamageTypeTags.IS_FALL) || damage <= 0f) return damage;
		Wearer wearer = WEARERS.get(player);
		if (wearer == null || wearer.falling == 0 || FallGuard.isProtected(player)) return damage;
		float softened = NanoSharing.softened(damage, wearer.falling, NanoSharing.cover(wearer.matter, wearer.there), store(player));
		if (softened <= 0f) return damage;
		NanoSuit.spend(player, NanoSharing.price(softened));
		return damage - softened;
	}
}
