package com.mcumod.phases.phase1.ability;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What sets one suit apart from the next besides its weapons. One table, read from the piece that does the job: the
 * boots for flight, the chestplate for the rest.
 *
 * @param flySpeed vanilla creative flight is 0.05
 * @param drain    share of the usual energy a tick of flight costs
 * @param steady   thrusters of its own keep it still: firing in the air does not push it back
 * @param walk     bonus to walking speed
 * @param ices     freezes up at high altitude (Mark II)
 * @param aquatic  made for deep water (Mark VI)
 * @param openBack hits from behind hurt more (Mark I)
 */
public record SuitTraits(float flySpeed, float drain, boolean steady, double walk, boolean ices, boolean aquatic, boolean openBack) {

	public static final float WALK_IN_THE_AIR = 0.05f;
	private static final SuitTraits PLAIN = flight(WALK_IN_THE_AIR, 1f, false, 0);
	private static final Map<String, SuitTraits> TABLE = new HashMap<>();
	private static final Identifier FRAME = McuMod.id("suit_frame");
	private static final Identifier OPEN_HELMET = McuMod.id("open_helmet");
	private static final float FROM_BEHIND = 1.5f;

	static {
		add("mark1", new SuitTraits(WALK_IN_THE_AIR, 1f, false, 0, false, false, true));
		add("mark2", new SuitTraits(WALK_IN_THE_AIR, 1f, false, 0, true, false, false));
		add("mark4", flight(WALK_IN_THE_AIR, 1f, false, 0.12));
		add("mark5", flight(0.04f, 1.6f, false, 0)); // light enough to carry: small thrusters, small reserve
		add("mark6", new SuitTraits(WALK_IN_THE_AIR, 1f, false, 0, false, true, false));
		add("mark7", flight(0.055f, 0.6f, true, 0));
		add("mark8", flight(0.065f, 0.6f, true, 0.12));
		add("mark9", flight(0.07f, 0.6f, true, 0.12));
		add("mark10", flight(0.12f, 0.6f, true, 0.12));
	}

	public static void add(String suit, SuitTraits traits) {
		TABLE.put(suit, traits);
	}

	public static SuitTraits flight(float speed, float drain, boolean steady, double walk) {
		return new SuitTraits(speed, drain, steady, walk, false, false, false);
	}

	/** Traits of whatever suit that piece belongs to. */
	public static SuitTraits of(Player player, SuitPiece piece) {
		return player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem worn
				? TABLE.getOrDefault(worn.suit().id(), PLAIN) : PLAIN;
	}

	public static void update(ServerPlayer player) {
		SuitTraits suit = of(player, SuitPiece.CHEST);
		HeroStats.set(player, Attributes.MOVEMENT_SPEED, FRAME, suit.walk > 0, suit.walk, Operation.ADD_MULTIPLIED_BASE);
		HeroStats.set(player, Attributes.WATER_MOVEMENT_EFFICIENCY, FRAME, suit.aquatic, 1, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.SUBMERGED_MINING_SPEED, FRAME, suit.aquatic, 0.8, Operation.ADD_VALUE);
		if (suit.aquatic) player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 40, 0, true, false, false));

		boolean open = player.getAttachedOrElse(McuAttachments.HELMET_OPEN, false);
		if (open && !IronManAbilities.suitOffers(player, SuitWeapons.OPEN_HELMET)) {
			player.setAttached(McuAttachments.HELMET_OPEN, false);
			open = false;
		}
		HeroStats.set(player, Attributes.ARMOR, OPEN_HELMET, open, -3, Operation.ADD_VALUE);
	}

	/** Damage once the weak spots of the suit are taken into account. */
	public static float exposed(Player player, DamageSource source, float damage) {
		Vec3 from = source.getSourcePosition();
		if (from == null || !of(player, SuitPiece.CHEST).openBack) return damage;
		Vec3 to = from.subtract(player.position()).multiply(1, 0, 1).normalize();
		return to.dot(Vec3.directionFromRotation(0f, player.getYRot())) < -0.3 ? damage * FROM_BEHIND : damage;
	}
}
