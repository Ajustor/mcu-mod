package com.mcumod.client.anim;

import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.phases.phase2.stone.InfinityGauntletItem;
import com.mcumod.phases.phase3.ability.IronSpider;
import com.mcumod.phases.phase3.ability.Mark85Weapons;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import com.mcumod.phases.phase3.ability.PymSize;
import com.mcumod.phases.phase3.ability.WallCrawl;
import com.mcumod.phases.phase3.ability.WaspAbilities;
import com.mcumod.phases.phase3.ability.WebWings;
import com.mcumod.phases.warmachine.WarMachine;
import com.mcumod.client.render.portal.ForeignWorlds;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * What some suits have besides arms and legs: the four legs of the Iron Spider, the sails of Spider-Man, the wings of the
 * Wasp, the segments and the blade of light of the Mark 85. Like {@link BodyAnim}, a few numbers that glide towards what the moment asks for.
 */
public final class SuitLimbs {

	/** Ticks the legs stay out once they have served. */
	private static final int STAYS = 100;
	private static final int STRIKE = 11;
	private static final float GLIDE = 0.45f;

	/**
	 * Knee, then tip, of the upper and the lower leg of the right side, in pixels of the model from the neck: x away from
	 * the body, y down, z backwards. The left ones are the same in a mirror.
	 */
	static final float[][] IDLE = {{9, -9, 6, 13, -3, -8}, {11, 3, 8, 15, 13, -3}};
	static final float[][] WALL = {{12, -9, 7, 15, -14, -5}, {13, 11, 7, 16, 19, -5}};
	static final float[][] CEILING = {{12, 8, -5, 14, 23, -11}, {12, 10, 9, 14, 23, 14}};
	/** Crossed in front of the chest. */
	static final float[][] GUARD = {{11, -3, -5, -7, 9, -13}, {11, 10, -4, -7, -3, -14}};
	static final float[][] DRAWN = {{10, -10, 7, 9, -14, -8}, {12, 5, 9, 11, 1, -8}};
	static final float[][] THRUST = {{8, -4, -8, 3, 1, -25}, {9, 5, -7, 3, 5, -25}};

	private static final Map<Player, SuitLimbs> ALL = new WeakHashMap<>();

	private final float[] now = new float[24], before = new float[24];
	private float legs, legsBefore, sail, sailBefore, wings, wingsBefore, fan, fanBefore, blade, bladeBefore, gems, gemsBefore, gun, gunBefore, pace, spin, spinBefore;
	private long aimed = Long.MIN_VALUE / 2;
	private long used = Long.MIN_VALUE / 2, struck = Long.MIN_VALUE / 2;

	/**
	 * @param legs  knee and tip of each of the four legs: right upper, right lower, left upper, left lower
	 * @param out   how far those legs are out of the back, 0 to 1
	 * @param sail  how far the web wings are open, 0 to 1
	 * @param wings the same for those of the Wasp
	 * @param beat  angle of these, in radians
	 * @param fins  how much of the four segments on the back of the Mark 85 is made, 0 to 1
	 * @param fan   how far they are open, 0 to 1
	 * @param blade how far its blade of light is out, 0 to 1
	 * @param gems  how far its stones are out on the right hand, 0 to 1
	 * @param stones which ones, and the one in use
	 * @param gun   the minigun of the War Machine: below 0 there is none, 0 folded on the back, 1 over the shoulder
	 * @param spin  how far its barrels have turned, in radians
	 */
	public record Frame(float[] legs, float out, float sail, float wings, float beat, float fins, float fan, float blade, float gems, GauntletStones stones, float gun, float spin) {
	}

	private SuitLimbs() {
	}

	public static void register() {
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			for (Player player : level.players()) ALL.computeIfAbsent(player, p -> new SuitLimbs()).tick(player, level.getGameTime());
		});
	}

	/** The legs have just struck. */
	static void strike(Player player) {
		SuitLimbs limbs = ALL.computeIfAbsent(player, p -> new SuitLimbs());
		limbs.struck = limbs.used = player.level().getGameTime();
	}

	private void tick(Player player, long time) {
		System.arraycopy(now, 0, before, 0, now.length);
		legsBefore = legs;
		sailBefore = sail;
		wingsBefore = wings;
		fanBefore = fan;
		bladeBefore = blade;
		gemsBefore = gems;
		gems = approach(gems, !NanoGauntlet.worn(player).isEmpty() && player.isAlive(), 0.12f);
		sail = approach(sail, WebWings.glides(player), 0.25f);
		wings = approach(wings, WaspAbilities.suited(player) && (PymSize.isSmall(player) || BodyAnim.flies(player)), 0.2f);

		gunBefore = gun;
		spinBefore = spin;
		boolean fires = player.isAlive() && carriesGun(player) && player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(WarMachine.MINIGUN.toString());
		if (fires) aimed = time;
		gun = approach(gun, fires || gun > 0f && time - aimed < 25, 0.14f);
		pace = approach(pace, fires, fires ? 1f / WarMachine.SPIN_UP : 0.05f);
		spin += 1.1f * pace;

		fan = approach(fan, Mark85Weapons.collects(player) && player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(Mark85Weapons.COLLECTOR.toString()), 0.14f);
		blade = approach(blade, Mark85Weapons.isBladeLit(player) && player.isAlive(), 0.34f);

		boolean able = IronSpider.legs(player) && player.isAlive() && PymSize.of(player) == PymSize.NORMAL;
		int grip = WallCrawl.known(player);
		boolean holds = grip == WallCrawl.WALL || grip == WallCrawl.CEILING, guards = IronSpider.guards(player);
		if (able && (holds || guards)) used = time;
		boolean out = able && time - used < STAYS;
		boolean fresh = legs == 0f;
		legs = approach(legs, out, 0.17f);
		if (!out) return;
		float age = time - struck;
		boolean moves = player.position().distanceToSqr(player.xo, player.yo, player.zo) > 1.0E-4;
		for (int leg = 0; leg < 4; leg++) {
			int side = leg < 2 ? 1 : -1, row = leg % 2;
			float[] pose;
			float reach = 0f;
			if (age < STRIKE) {
				float own = age - (leg == 0 ? 0 : leg == 3 ? 1 : leg == 2 ? 3 : 4); // one after the other, across
				pose = own >= 1 && own < 4 ? THRUST[row] : DRAWN[row];
			} else if (guards) {
				pose = GUARD[row];
			} else if (holds) {
				pose = grip == WallCrawl.WALL ? WALL[row] : CEILING[row];
				if (moves) reach = 4f * Mth.sin(time * 0.55f + (leg == 0 || leg == 3 ? 0 : Mth.PI)); // two and two
			} else {
				pose = IDLE[row];
				reach = 0.6f * Mth.sin(time * 0.09f + leg * 1.7f);
			}
			for (int i = 0; i < 6; i++) {
				float to = pose[i] * (i % 3 == 0 ? -side : 1); // the right side of a body is at negative x
				if (i == (grip == WallCrawl.CEILING ? 5 : 4)) to += reach;
				int at = leg * 6 + i;
				if (fresh) now[at] = before[at] = to;
				else now[at] += (to - now[at]) * (age < STRIKE ? 0.75f : GLIDE);
			}
		}
	}

	private static boolean carriesGun(Player player) {
		return Phase1Suits.isOf(player.getItemBySlot(EquipmentSlot.CHEST), WarMachine.SUIT);
	}

	private static float approach(float from, boolean on, float step) {
		return on ? Math.min(1f, from + step) : Math.max(0f, from - step);
	}

	/** Null when there is nothing to draw. */
	public static Frame extract(Player player, float partial) {
		SuitLimbs limbs = ALL.get(player);
		if (limbs == null) return null;
		float out = Mth.lerp(partial, limbs.legsBefore, limbs.legs), sail = Mth.lerp(partial, limbs.sailBefore, limbs.sail), wings = Mth.lerp(partial, limbs.wingsBefore, limbs.wings);
		float fins = Mark85Weapons.hasFins(player) ? BodyAnim.nano(player, SuitPart.TORSO, partial) : 0f, blade = Mth.lerp(partial, limbs.bladeBefore, limbs.blade);
		float gems = Mth.lerp(partial, limbs.gemsBefore, limbs.gems);
		if (out <= 0f && sail <= 0f && wings <= 0f && fins <= 0f && blade <= 0f && gems <= 0f && !carriesGun(player)) return null;
		float[] legs = new float[24];
		for (int i = 0; i < 24; i++) legs[i] = Mth.lerp(partial, limbs.before[i], limbs.now[i]);
		// In the air they beat too fast for the eye; at rest they barely move.
		float time = player.tickCount + partial;
		float beat = BodyAnim.flies(player) && !player.onGround() ? 0.65f * Mth.sin(time * 2.6f) : 0.06f * Mth.sin(time * 0.15f) - 0.45f;
		return new Frame(legs, out, sail, wings, beat, fins, Mth.lerp(partial, limbs.fanBefore, limbs.fan), blade, gems, gems > 0f ? InfinityGauntletItem.stones(player.getItemBySlot(EquipmentSlot.CHEST)) : GauntletStones.EMPTY,
				carriesGun(player) ? Mth.lerp(partial, limbs.gunBefore, limbs.gun) : -1f, Mth.lerp(partial, limbs.spinBefore, limbs.spin));
	}

}
