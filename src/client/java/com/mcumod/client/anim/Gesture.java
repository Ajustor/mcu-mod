package com.mcumod.client.anim;

import com.mcumod.phases.phase2.stone.LatterPanels;
import com.mcumod.phases.phase2.ability.AgentTactics;
import com.mcumod.phases.chaos.ChaosPath;
import com.mcumod.phases.loki.LokiPath;
import com.mcumod.phases.skull.SkullPath;
import com.mcumod.phases.winter.WinterPath;
import com.mcumod.phases.phase1.ability.SoldierTactics;
import com.mcumod.phases.phase3.ability.IronSpider;
import com.mcumod.phases.phase3.ability.Mark45Weapons;
import com.mcumod.phases.warmachine.WarMachine;
import com.mcumod.phases.phase3.ability.Mark85Weapons;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.ability.SpiderGadgets;
import com.mcumod.phases.phase3.ability.SpiderTactics;
import com.mcumod.phases.phase3.ability.WaspAbilities;
import com.mcumod.phases.phase3.ability.AntTactics;
import com.mcumod.phases.phase3.bifrost.Bifrost;
import com.mcumod.phases.phase3.ability.Phase3SuitWeapons;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.phases.phase1.ability.Artillery;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.ability.ThorTactics;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase2.ability.MysticTactics;
import com.mcumod.phases.phase2.ability.Phase2SuitWeapons;
import com.mcumod.phases.phase2.stone.GauntletAbilities;
import com.mcumod.phases.phase2.stone.StonePanels;
import com.mcumod.phases.phase2.synth.SynthAbilities;
import com.mcumod.phases.phase2.synth.SynthPaths;
import com.mcumod.phases.phase2.ability.SpacePortal;
import com.mcumod.phases.phase2.ability.StoneAbilities;
import com.mcumod.phases.phase2.ability.SuitCall;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.ability.PantherTactics;
import com.mcumod.phases.stark.ward.Legion;
import java.util.HashMap;
import java.util.Map;

/**
 * What the body does when a power is used. A gesture only gives, for each tick of its life, where the arms should be;
 * {@link BodyAnim} moves them there smoothly.
 */
public enum Gesture {

	/** Right arm straight at the target. */
	POINT(12, (a, p) -> p.right(-1.57f, -0.05f, 0f).aim()),
	/** The same for longer, sweeping from left to right. */
	SWEEP(12, (a, p) -> p.right(-1.57f, -0.6f + 1.2f * Math.min(1f, a / 8f), 0f).aim()),
	BOTH(12, (a, p) -> p.right(-1.57f, -0.15f, 0f).left(-1.57f, 0.15f, 0f).aim()),
	/** A bow held out, the other hand at the string; then that hand flies back past the cheek. */
	DRAW(13, (a, p) -> p.right(-1.57f, -0.12f, 0f).left(a < 4 ? -1.5f : -1.35f, a < 4 ? 0.62f : 1.25f, 0f).legs(0.1f).aim()),
	/** Chest forward, arms thrown back. */
	CHEST(10, (a, p) -> p.right(0.55f, 0f, 0.55f).left(0.55f, 0f, -0.55f).lean(-9f)),
	/** Picking targets: one hand goes from one to the next, both feet planted under the launchers. */
	TARGETING(1, (a, p) -> p.right(-1.5f + 0.12f * (float) Math.sin(a * 0.5f), 0.35f * (float) Math.sin(a * 0.31f), 0f).left(-0.55f, 0.2f, -0.45f).legs(0.18f).lean(9f).aim()),
	/** What the shoulders send off throws the body back. */
	VOLLEY(18, (a, p) -> a < 4 ? p.right(0.7f, 0f, 0.6f).left(0.7f, 0f, -0.6f).legs(0.24f).lean(-15f) : p.right(-0.3f, 0f, 0.35f).left(-0.3f, 0f, -0.35f).legs(0.2f).lean(8f)),
	/** Every weapon at once: drawn in and shaking, then one palm after the other, the chest offered to its beam. */
	WEAPONS_FREE(1, (a, p) -> {
		if (a < Artillery.GATHERS) {
			float shake = 0.05f * (float) Math.sin(a * 2.6f);
			return p.right(-0.75f + shake, -0.55f, 0.35f).left(-0.75f - shake, 0.55f, -0.35f).legs(0.2f).lean(20f);
		}
		boolean first = (int) (a - Artillery.GATHERS) / Artillery.SHOT_EVERY % 2 == 0;
		return p.right(first ? -1.57f : -0.45f, first ? -0.05f : 0.2f, first ? 0f : 0.45f).left(first ? -0.45f : -1.57f, first ? -0.2f : 0.05f, first ? -0.45f : 0f).legs(0.24f).lean(-4f).aim();
	}),
	/** The heat goes: bent, arms held off the body, then slowly up again. */
	VENTING(44, (a, p) -> p.right(-0.25f + 0.02f * (float) Math.sin(a * 1.7f), 0f, 0.8f).left(-0.25f - 0.02f * (float) Math.sin(a * 1.7f), 0f, -0.8f).legs(0.2f).lean(a < 26 ? 22f : 8f)),
	/** Steady on both legs while the shoulders fire. */
	BRACE(10, (a, p) -> p.right(-0.35f, 0f, 0.3f).left(-0.35f, 0f, -0.3f).legs(0.14f).lean(7f)),
	WIDE(12, (a, p) -> p.right(0f, 0f, 1.45f).left(0f, 0f, -1.45f).legs(0.14f)),
	RAISE(16, (a, p) -> p.right(-3.0f, 0f, 0.1f)),
	THROW(12, (a, p) -> p.right(a < 4 ? -2.9f : -0.9f, a < 4 ? 0.3f : -0.3f, 0f).lean(a < 4 ? -6f : 10f)),
	SMASH(14, (a, p) -> p.right(a < 4 ? -2.9f : -0.7f, -0.2f, 0f).left(a < 4 ? -2.9f : -0.7f, 0.2f, 0f).lean(a < 4 ? -8f : 18f)),
	CLAP(12, (a, p) -> p.right(-1.5f, a < 4 ? 1.1f : -0.35f, 0f).left(-1.5f, a < 4 ? -1.1f : 0.35f, 0f)),
	/** Something too big for one hand, from over the head. */
	HURL(14, (a, p) -> p.right(a < 5 ? -3.0f : -1.2f, -0.15f, 0f).left(a < 5 ? -3.0f : -1.2f, 0.15f, 0f).legs(0.16f).lean(a < 5 ? -14f : 16f)),
	/** Fists down and apart, head thrown back. */
	ROARING(24, (a, p) -> p.right(-0.75f + 0.09f * (float) Math.sin(a * 2.6f), 0f, 1.15f).left(-0.75f - 0.09f * (float) Math.sin(a * 2.6f), 0f, -1.15f).legs(0.22f).lean(-16f)),
	/** One fist after the other, for as long as it is held. */
	PUNCHES(1, (a, p) -> ((int) (a / 5)) % 2 == 0 ? p.right(-1.6f, -0.25f, 0f).left(-0.6f, 0.4f, 0f).legs(0.18f).lean(14f)
			: p.left(-1.6f, 0.25f, 0f).right(-0.6f, -0.4f, 0f).legs(0.18f).lean(14f)),
	/** Arm out, the weapon going round and round. */
	WHIRLING(1, (a, p) -> p.right(-1.5f, 1.2f * (float) Math.sin(a * 1.25f), 0.25f).left(0.3f, 0f, -0.7f).legs(0.2f).lean(6f)),
	/** Becoming the Hulk: bent double and shaking, a jolt at each surge, then upright, fists out, roaring. */
	TRANSFORM(HulkAbilities.GROW + 20, (a, p) -> {
		float shake = 0.09f * (float) Math.sin(a * 2.6f);
		if (a < BodyAnim.TEAR) return p.right(-1.9f + shake, -0.75f, 0.1f).left(-1.9f - shake, 0.75f, -0.1f).legs(0.1f).lean(30f + 40f * shake);
		if (a < HulkAbilities.GROW - 3) return p.right(-0.7f + 2 * shake, 0.1f, 0.75f).left(-0.7f - 2 * shake, -0.1f, -0.75f).legs(0.2f).lean(16f + 50f * shake);
		return p.right(-0.75f + shake, 0f, 1.15f).left(-0.75f - shake, 0f, -1.15f).legs(0.22f).lean(-16f);
	}),
	/** Calming down: he sags, arms hanging, then straightens up as himself. */
	CALM(HulkAbilities.SHRINK + 6, (a, p) -> a < HulkAbilities.SHRINK - 4 ? p.right(-0.5f, 0f, 0.05f).left(-0.5f, 0f, -0.05f).lean(26f) : p.right(-0.1f, 0f, 0.05f).left(-0.1f, 0f, -0.05f).lean(6f)),
	LEAP(14, (a, p) -> p.right(0.9f, 0f, 0.3f).left(0.9f, 0f, -0.3f).lean(14f)),
	/** The hand that draws the ring of a portal. */
	CIRCLE(10, (a, p) -> p.right(-1.57f + 0.55f * (float) Math.sin(a * 0.45f), 0.45f * (float) Math.cos(a * 0.45f), 0f)
			.left(-1.35f, 0.1f, 0f).aim()),
	CROSS(16, (a, p) -> p.right(-1.4f, -0.75f, 0f).left(-1.4f, 0.75f, 0f).aim()),
	/** Arms crossed on the chest, then thrown open. */
	RELEASE(16, (a, p) -> a < 5 ? p.right(-1.15f, -0.95f, 0f).left(-1.15f, 0.95f, 0f).lean(10f) : p.right(-0.3f, 0f, 1.3f).left(-0.3f, 0f, -1.3f).legs(0.18f).lean(-8f)),
	/** Fists crossed on the chest, chin up: the salute of Wakanda. */
	SALUTE(20, (a, p) -> p.right(-1.15f, -0.95f, 0f).left(-1.15f, 0.95f, 0f).legs(0.08f).lean(a < 4 ? 8f : -5f)),
	/** One claw, then the other. */
	CLAW(12, (a, p) -> p.right(a < 2 ? -2.6f : -0.9f, a < 2 ? 0.5f : -0.9f, 0f).left(a < 6 ? -2.4f : -0.9f, a < 6 ? -0.5f : 0.9f, 0f).lean(9f)),
	/** Hand to the side of the helmet. */
	TEMPLE(12, (a, p) -> p.right(-2.35f, -0.55f, 0f)),
	/** Hand held out to call something over. */
	CALL(14, (a, p) -> p.right(-1.75f, 0.45f, 0f)),
	/** Open, waiting for the pieces of a suit. */
	ASSEMBLE(1, (a, p) -> p.right(-0.15f, 0f, 0.95f).left(-0.15f, 0f, -0.95f).legs(0.16f)),
	/** Arms a little apart, inside an open suit. */
	STEP_IN(1, (a, p) -> p.right(0f, 0f, 0.3f).left(0f, 0f, -0.3f).legs(0.07f)),
	/** The suit is complete: fists down, chest out. */
	READY(14, (a, p) -> p.right(a < 6 ? -0.5f : 0.12f, 0f, 0.22f).left(a < 6 ? -0.5f : 0.12f, 0f, -0.22f).legs(0.1f).lean(a < 6 ? 6f : -5f)),
	/** Throws a line, then draws it in with both hands. */
	PULLING(12, (a, p) -> p.right(a < 4 ? -1.57f : -0.7f, -0.05f, 0f).left(a < 4 ? -1.2f : -0.9f, 0.4f, 0f).lean(a < 4 ? 6f : -10f)),
	/** From a web, one hand on the line. */
	HANG(1, (a, p) -> p.right(-3.0f, 0f, 0.12f).left(-0.5f, 0f, -0.35f).legs(0.06f)),
	/** The same by the feet: one hand on the line, knees apart, the other hand hanging. */
	HEAD_DOWN(1, (a, p) -> p.right(-0.25f, 0f, 0.05f).left(-2.7f, 0f, -0.25f).legs(0.3f)),
	/** Letting go of the web feet first: lying back in the air, one leg straight out. */
	FLYING_KICK(18, (a, p) -> p.right(0.7f, 0f, 0.75f).left(-0.9f, 0f, -0.9f).lean(-38f).kick(a < 15 ? 1f : 0f)),
	/** On a wall: one hand after the other. */
	CRAWL(1, (a, p) -> p.right(-2.5f + 0.5f * (float) Math.sin(a * 0.45), 0f, 0.35f).left(-2.5f - 0.5f * (float) Math.sin(a * 0.45), 0f, -0.35f).legs(0.3f)),
	/** One hand held out towards what it carries. */
	LIFTING(1, (a, p) -> p.right(-1.57f, -0.1f, 0f).left(-0.2f, 0f, -0.35f).legs(0.12f).aim()),
	/** Nanites run over the body: chest offered, hands open. */
	FLOW(1, (a, p) -> p.right(0.12f, 0f, 0.42f).left(0.12f, 0f, -0.42f).legs(0.1f).lean(-5f)),
	/** Forearm across the body, shield outwards. */
	GUARD(1, (a, p) -> p.right(-1.35f, -1.15f, 0f).legs(0.12f).lean(8f).aim()),
	/** The other forearm across the body, light in front of it. */
	PARRY(1, (a, p) -> p.left(-1.45f, 0.75f, 0f).legs(0.12f).lean(6f).aim()),
	/** Crouched under the segments that open on the back, then everything forward. */
	THUNDER(1, (a, p) -> a < Mark85Weapons.GATHERS ? p.right(-0.55f, 0f, 0.75f).left(-0.55f, 0f, -0.75f).legs(0.2f).lean(12f)
			: p.right(-1.57f, -0.22f, 0f).left(-1.57f, 0.22f, 0f).legs(0.24f).lean(8f).aim()),
	SLASH(9, (a, p) -> p.right(a < 2 ? -2.3f : -1.0f, a < 2 ? 0.7f : -1.0f, 0f).lean(8f)),
	/** The left fist, that comes from behind the hip. */
	LEFT_HOOK(11, (a, p) -> p.left(a < 3 ? 0.7f : -1.65f, a < 3 ? 0f : 0.25f, a < 3 ? -0.35f : 0f).right(-0.5f, -0.3f, 0f).legs(0.18f).lean(a < 3 ? -6f : 15f)),
	/** The left hand open, in the way of what comes. */
	PARRY_OPEN(com.mcumod.phases.winter.WinterRules.CATCH, (a, p) -> p.left(-1.6f, 0.15f, 0f).right(-0.2f, 0f, 0.25f).legs(0.16f).lean(4f).aim()),
	SHOULDER(1, (a, p) -> p.left(-1.2f, 0.5f, 0f).lean(22f)),
	/** The legs of the Iron Spider do the work: braced under them, arms out of their way. */
	FOUR_LEGS(11, (a, p) -> p.right(-0.45f, 0f, 0.55f).left(-0.45f, 0f, -0.55f).legs(0.16f).lean(9f)),
	/** Both palms on one point, held. */
	CONVERGE(1, (a, p) -> p.right(-1.57f, -0.3f, 0f).left(-1.57f, 0.3f, 0f).legs(0.1f).aim()),
	/** Hands low and open on both sides, in the middle of a bubble. */
	WARDING(1, (a, p) -> p.right(-0.75f, 0.1f, 0.6f).left(-0.75f, -0.1f, -0.6f).legs(0.12f)),
	/** Carried by what comes out of her hands: palms down, wide of the hips, lying a little forward. */
	HOVER(1, (a, p) -> p.right(0.15f, 0f, 0.7f).left(0.15f, 0f, -0.7f).legs(0.1f).lean(14f)),
	/** Gliding on the web wings: arms wide, the cloth stretched. */
	GLIDE(1, (a, p) -> p.right(-0.1f, 0f, 1.25f).left(-0.1f, 0f, -1.25f).legs(0.22f));

	/** Where a gesture wants the body; angles in radians, lean in degrees (forward). */
	public static final class Target {
		final float[] right = new float[3], left = new float[3];
		float rightWeight, leftWeight, aim, lean, legs, kick;

		Target right(float x, float y, float z) {
			right[0] = x;
			right[1] = y;
			right[2] = z;
			rightWeight = 1f;
			return this;
		}

		Target left(float x, float y, float z) {
			left[0] = x;
			left[1] = y;
			left[2] = z;
			leftWeight = 1f;
			return this;
		}

		/** Done with the other hand. */
		Target mirrored() {
			Target other = new Target();
			if (rightWeight > 0f) other.left(right[0], -right[1], -right[2]);
			if (leftWeight > 0f) other.right(left[0], -left[1], -left[2]);
			other.aim = aim;
			other.lean = lean;
			other.legs = legs;
			other.kick = kick;
			return other;
		}

		/** The arms follow the eyes. */
		Target aim() {
			aim = 1f;
			return this;
		}

		Target lean(float degrees) {
			lean = degrees;
			return this;
		}

		Target legs(float apart) {
			legs = apart;
			return this;
		}

		/** The right leg straight out in front. */
		Target kick(float out) {
			kick = out;
			return this;
		}
	}

	private interface Move {
		Target at(float age, Target target);
	}

	/** Ticks it lasts after a cast. Held powers keep theirs until released. */
	public final int life;
	private final Move move;

	Gesture(int life, Move move) {
		this.life = life;
		this.move = move;
	}

	Target at(float age) {
		return move.at(age, new Target());
	}

	private static final Map<String, Gesture> OF = new HashMap<>();

	private static void put(Gesture gesture, AbilityId... abilities) {
		for (AbilityId ability : abilities) OF.put(ability.toString(), gesture);
	}

	static {
		put(POINT, IronManAbilities.REPULSOR, IronManAbilities.FLAMETHROWER, SuitWeapons.SCRAP_ROCKET, SuitWeapons.WRIST_MISSILE,
				Phase2SuitWeapons.BUNKER_BUSTER, MysticAbilities.BOLT, AgentAbilities.BITE, AgentAbilities.GRAPPLE, StoneAbilities.POWER_BLAST);
		put(SWEEP, SuitWeapons.WRIST_LASERS, SuitWeapons.HAND_LASERS, MysticAbilities.WHIP);
		put(BOTH, MysticAbilities.MANDALA, MysticAbilities.BANDS, Phase2SuitWeapons.SLEEPING_GAS);
		put(CHEST, IronManAbilities.UNIBEAM);
		put(BRACE, SuitWeapons.SHOULDER_GUNS, Phase2SuitWeapons.SHOULDER_MUNITIONS, IronManAbilities.MISSILES);
		put(POINT, LokiPath.BOLT);
		put(CALL, LokiPath.DOUBLE);
		put(CROSS, LokiPath.VANISH);
		put(RELEASE, LokiPath.EXCHANGE);
		put(RAISE, LokiPath.BLADES);
		put(POINT, ChaosPath.BOLT);
		put(CONVERGE, ChaosPath.GRASP);
		put(WARDING, ChaosPath.SHIELD);
		put(BOTH, ChaosPath.DREAD);
		put(RAISE, ChaosPath.STORM);
		put(WIDE, ChaosPath.AEGIS);
		put(POINT, com.mcumod.phases.cosmic.CosmicPath.BLAST);
		put(CONVERGE, com.mcumod.phases.cosmic.CosmicPath.ABSORB);
		put(RAISE, com.mcumod.phases.cosmic.CosmicPath.KINDLE, com.mcumod.phases.cosmic.CosmicPath.NOVA);
		put(WIDE, com.mcumod.phases.cosmic.CosmicPath.DAYBREAK);
		put(POINT, SkullPath.VOLLEY, SkullPath.BEAM);
		put(RAISE, SkullPath.MARKS);
		put(CALL, SkullPath.ORDER);
		put(RELEASE, SkullPath.OVERFLOW);
		put(LEFT_HOOK, WinterPath.FIST);
		put(PARRY_OPEN, WinterPath.CATCH);
		put(HURL, WinterPath.HURL);
		put(RELEASE, WinterPath.VEIL);
		put(SMASH, WinterPath.QUAKE);
		put(TARGETING, Artillery.BARRAGE);
		put(VOLLEY, Artillery.VOLLEY);
		put(WEAPONS_FREE, Artillery.SALVO);
		put(CALL, Legion.REINFORCEMENTS);
		put(RAISE, Legion.IRON_LEGION);
		put(VENTING, Artillery.VENT);
		put(WIDE, SuitWeapons.FLANK_REPULSORS, MysticAbilities.NOVA, MysticAbilities.MIRROR, StoneAbilities.REALITY_WARP, Phase2SuitWeapons.SPARE_MODULE);
		put(RAISE, ThorAbilities.STRIKE, ThorAbilities.STORM, ThorAbilities.FLIGHT, Bifrost.ID, Bifrost.CALL);
		put(THROW, SoldierAbilities.SHIELD_THROW, ThorAbilities.THROW, SuitWeapons.GRENADES);
		put(SMASH, SoldierAbilities.SLAM, HulkAbilities.SMASH);
		put(RAISE, SoldierTactics.RALLY);
		put(BOTH, SoldierTactics.HOLD);
		put(CALL, SoldierTactics.RECALL);
		put(POINT, AgentTactics.ICER);
		put(THROW, AgentTactics.SMOKE);
		put(SLASH, AgentTactics.EXECUTION);
		put(BOTH, AgentTactics.TURRET);
		put(SMASH, ThorAbilities.DIVE);
		put(RAISE, ThorTactics.STORM_CALL);
		put(WHIRLING, ThorTactics.WHIRL);
		put(WIDE, MysticTactics.IMAGES);
		put(BOTH, MysticTactics.RETURN);
		put(POINT, MysticTactics.BEHIND);
		put(CLAP, HulkAbilities.CLAP);
		put(HURL, HulkAbilities.ROCK);
		put(ROARING, HulkAbilities.ROAR);
		put(PUNCHES, HulkAbilities.RAMPAGE);
		put(RELEASE, HulkAbilities.GAMMA_WAVE);
		put(LEAP, HulkAbilities.LEAP, IronManAbilities.ROCKET_JUMP);
		put(CIRCLE, MysticAbilities.PORTAL);
		put(POINT, SynthAbilities.ULTRON_BEAM);
		put(PULLING, SynthAbilities.MAGNETISM);
		put(RAISE, SynthAbilities.LEGION);
		put(RAISE, SynthPaths.SOOTHE);
		put(POINT, SynthPaths.HAND);
		put(CROSS, SynthPaths.DETONATE);
		put(PULLING, SynthPaths.DEBRIS);
		put(POINT, LatterPanels.SHARDS, LatterPanels.SLOW, LatterPanels.BOND);
		put(RAISE, LatterPanels.WALL);
		put(WIDE, LatterPanels.DOUBLES);
		put(CROSS, LatterPanels.UNDO);
		put(PULLING, LatterPanels.HARVEST);
		put(POINT, StonePanels.MIND_RAY, StonePanels.LANCE, StonePanels.EXILE);
		put(PULLING, StonePanels.PULL);
		put(WIDE, StonePanels.WAVE, StonePanels.IMPACT);
		put(RAISE, StonePanels.LEGION, StonePanels.GIANT);
		put(RAISE, GauntletAbilities.MIND_STORM, GauntletAbilities.SNAP);
		put(WIDE, GauntletAbilities.REALITY_SHIFT);
		put(CROSS, GauntletAbilities.TIME_REWIND, StoneAbilities.TIME_FREEZE);
		put(PULLING, GauntletAbilities.SOUL_TEAR);
		put(TEMPLE, SynthAbilities.RETURN, StoneAbilities.SOUL_SIGHT);
		put(POINT, SpacePortal.ID, StoneAbilities.SCEPTER_BOLT, StoneAbilities.MIND_SWAY);
		put(CROSS, MysticAbilities.TIME_STOP, com.mcumod.phases.phase2.astral.Astral.ID);
		put(TEMPLE, SuitWeapons.OPEN_HELMET, Phase2SuitWeapons.INFRARED, Phase2SuitWeapons.REMOTE);
		put(CALL, SuitCall.ID, ThorAbilities.CALL, MysticAbilities.MARK);
		put(CLAW, PantherAbilities.CLAWS);
		put(RELEASE, PantherAbilities.BURST);
		put(LEAP, PantherAbilities.POUNCE);
		put(TEMPLE, PantherAbilities.SIGHT);
		put(SALUTE, PantherTactics.ROYAL_GUARD);
		put(POINT, PantherTactics.HUNT);
		put(TEMPLE, Phase3SuitWeapons.ANALYSIS);
		put(LIFTING, Phase3SuitWeapons.RESCUE);
		put(SLASH, NanoSuit.Weapon.BLADE.id);
		put(GUARD, NanoSuit.Weapon.SHIELD.id);
		put(POINT, NanoSuit.Weapon.CANNON.id);
		put(SMASH, NanoSuit.Weapon.HAMMER.id);
		put(POINT, NanoSuit.Weapon.CLAMPS.id);
		put(BRACE, NanoSuit.Weapon.SENTRIES.id, NanoSuit.BOOST);
		put(LIFTING, com.mcumod.phases.phase2.ability.Hulkbuster.GRIP);
		put(CALL, com.mcumod.phases.phase2.ability.Hulkbuster.CAGE);
		put(CALL, NanoSuit.SWITCH);
		put(CHEST, NanoSuit.REPAIR);
		put(POINT, SpiderAbilities.SHOT);
		put(PULLING, SpiderAbilities.PULL);
		put(HANG, SpiderAbilities.SWING);
		put(FLYING_KICK, SpiderTactics.KICK);
		put(BOTH, SpiderTactics.TRAP);
		put(TEMPLE, SpiderAbilities.SENSE);
		put(SHOULDER, SoldierAbilities.CHARGE);
		put(BRACE, Mark45Weapons.DARTS);
		put(CONVERGE, Mark45Weapons.BEAM, WarMachine.CANNONS);
		put(BRACE, WarMachine.MINIGUN, WarMachine.EX_WIFE);
		put(CONVERGE, Mark85Weapons.BOLTS);
		put(BOTH, Mark85Weapons.BURST);
		put(SLASH, Mark85Weapons.BLADE);
		put(PARRY, Mark85Weapons.SHIELD);
		put(THUNDER, Mark85Weapons.COLLECTOR);
		put(CALL, SpiderGadgets.SWITCH);
		put(POINT, SpiderGadgets.Gadget.ELECTRIC_WEB.id);
		put(THROW, SpiderGadgets.Gadget.WEB_GRENADE.id);
		put(CHEST, SpiderGadgets.Gadget.SCOUT_DRONE.id);
		put(FOUR_LEGS, IronSpider.LEGS);
		put(THROW, AntTactics.PROJECTION);
		put(LEAP, AntTactics.PASS);
		put(BOTH, WaspAbilities.STING);
		put(LEAP, WaspAbilities.DIVE);
		for (com.mcumod.phases.hawkeye.ArrowKind arrow : com.mcumod.phases.hawkeye.ArrowKind.values()) put(DRAW, arrow.id);
		put(DRAW, com.mcumod.phases.hawkeye.Hawkeye.VOLLEY);
		put(BOTH, com.mcumod.phases.falcon.Falcon.GUNS);
		put(POINT, com.mcumod.phases.falcon.Falcon.REDWING);
		put(GUARD, com.mcumod.phases.falcon.Falcon.SHIELD);
		put(TEMPLE, com.mcumod.phases.falcon.Falcon.JAM);
	}

	static Gesture of(String ability) {
		return OF.get(ability);
	}
}
