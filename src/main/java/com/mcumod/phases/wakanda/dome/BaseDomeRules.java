package com.mcumod.phases.wakanda.dome;

import com.mcumod.core.energy.EnergyReserve;
import com.mcumod.core.progression.ArcReactor;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;

/** How wide a dome is, how close to another, what a reactor gives it, and who may do what. Nothing of the game is asked here. */
public final class BaseDomeRules {

	public static final int LEAST = 16, MOST = 48, USUAL = 24;
	/** Between two of them, so that neither shows what the other one hides. */
	public static final int APART = 30;
	/** Names on the list of a generator. */
	public static final int FRIENDS = 24;
	/** What a generator that has just been put down has in store: taking it up and putting it down again wins nothing. */
	public static final float FIRST = 0.25f;

	/** Somebody the owner lets in. */
	public record Friend(UUID id, String name) {
	}

	private BaseDomeRules() {
	}

	public static int radius(int asked) {
		return Math.clamp(asked, LEAST, MOST);
	}

	/** Whether two domes there would be too close. */
	public static boolean clash(Vec3 one, double radius, Vec3 other, double otherRadius) {
		return one.distanceTo(other) < radius + otherRadius + APART;
	}

	/** A palladium reactor holds six sticks of dynamite, and is back a minute later. */
	public static EnergyReserve.Rules reserve(ArcReactor reactor) {
		float strength = switch (reactor) { // not what it gives a suit: a dome must be possible to bring down
			case PALLADIUM -> 1;
			case REFINED -> 1.35f;
			case NEW_ELEMENT -> 1.8f;
			case NANOTECH -> 2.5f;
		};
		return new EnergyReserve.Rules(200 * strength, 0.1f * strength, 200, 0.5f);
	}

	/** With an amplifier, a reactor keeps half as much again; it fills up no faster. */
	public static EnergyReserve.Rules reserve(ArcReactor reactor, boolean amplified) {
		EnergyReserve.Rules rules = reserve(reactor);
		return amplified ? new EnergyReserve.Rules(1.5f * rules.capacity(), rules.recharge(), rules.delay(), rules.returns()) : rules;
	}

	/** An amplifier goes in or comes out: what there is stays what it was, as far as there is room for it. Nothing is won by the change. */
	public static EnergyReserve amplified(EnergyReserve before, EnergyReserve.Rules old, EnergyReserve.Rules rules, long now) {
		return new EnergyReserve(Math.min(before.chargeAt(old, now), rules.capacity()), now, !before.holds(old, now));
	}

	/** Another reactor, or the same one after a while out: nothing is won by the change. */
	public static EnergyReserve moved(EnergyReserve before, EnergyReserve.Rules old, EnergyReserve.Rules rules, long now) {
		return new EnergyReserve(before.left(old, now) * rules.capacity(), now, !before.holds(old, now));
	}

	/** Whether that player may open it, switch it, change its reactor and its radius, and take it away. */
	public static boolean mayUse(UUID owner, List<Friend> friends, UUID who, boolean operator) {
		return mayManage(owner, who, operator) || friends.stream().anyMatch(friend -> friend.id().equals(who));
	}

	/** Whether that player says who may. */
	public static boolean mayManage(UUID owner, UUID who, boolean operator) {
		return operator || who.equals(owner);
	}

	/** With one more, or the same list if it is there already, is the owner, or if the list is full. */
	public static List<Friend> with(UUID owner, List<Friend> friends, Friend friend) {
		if (friend.id().equals(owner) || friends.size() >= FRIENDS || friends.stream().anyMatch(known -> known.id().equals(friend.id()))) return friends;
		List<Friend> more = new ArrayList<>(friends);
		more.add(friend);
		return List.copyOf(more);
	}
}
