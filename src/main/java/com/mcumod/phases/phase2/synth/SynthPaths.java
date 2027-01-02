package com.mcumod.phases.phase2.synth;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import java.util.HashSet;
import com.mcumod.phases.phase2.stone.InfinityStone;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What one learns in the body of Vision, and in that of Ultron: a tree each, there as long as one is in that body. Ids are frozen. */
public final class SynthPaths {

	public static final String VISION = "vision", ULTRON = "ultron";

	public static final AbilityId SOOTHE = AbilityId.mcu("vision_soothe");
	public static final AbilityId FALL = AbilityId.mcu("vision_fall");
	public static final AbilityId HAND = AbilityId.mcu("vision_hand");
	public static final AbilityId DETONATE = AbilityId.mcu("ultron_detonate");
	public static final AbilityId DEBRIS = AbilityId.mcu("ultron_debris_shield");
	/** The skills read by name. */
	static final String REACH = "vision_reach", GLIDE = "vision_glide", LIGHT = "vision_light", VISION_MENDS = "vision_mends";
	static final String PIERCING = "ultron_piercing", FISTS = "ultron_fists", SWARM = "ultron_swarm", LEAP = "ultron_leap", GRIP = "ultron_grip", ULTRON_MENDS = "ultron_mends";

	private static final double CALMS = 14, DROP = 48, BLAST = 4.5, DRONES = 48;
	private static final int CALM = 160, SHIELDED = 160;

	private SynthPaths() {
	}

	static void register(AbilityRegistry registry) {
		registry.register(new Learnt(SOOTHE, VISION, 20f, 300, SynthPaths::soothe));
		registry.register(new Learnt(FALL, VISION, 12f, 80, SynthPaths::fall));
		registry.register(new Learnt(HAND, VISION, 14f, 60, SynthPaths::hand));
		registry.register(new Learnt(DETONATE, ULTRON, 8f, 60, SynthPaths::detonate));
		registry.register(new Learnt(DEBRIS, ULTRON, 22f, 400, SynthPaths::debris));
		vision(HeroPath.registerBody(new HeroPath(VISION, 0xFFFFD23F)).id());
		ultron(HeroPath.registerBody(new HeroPath(ULTRON, 0xFFFF4A3D)).id());
	}

	/** The stone and his weight above, his density in the middle, his body below. */
	private static void vision(String path) {
		SkillTree.register(SkillNode.ability(SynthAbilities.MIND_BEAM, path, 0, 0, 0, 1));
		SkillTree.register(SkillNode.passive("vision_focus", path, 1, 0, 3, 3, Passive.DAMAGE, 0.12f, SynthAbilities.MIND_BEAM.path()));
		SkillTree.register(SkillNode.ability(SOOTHE, path, 2, 0, 2, 8, "vision_focus"));
		SkillTree.register(SkillNode.ability(SynthAbilities.DENSITY, path, 0, 1, 0, 1));
		SkillTree.register(SkillNode.ability(SynthAbilities.PHASE_WALK, path, 1, 1, 0, 1, SynthAbilities.DENSITY.path()));
		SkillTree.register(SkillNode.passive(REACH, path, 2, 1, 3, 3, Passive.SPECIAL, 1f, SynthAbilities.PHASE_WALK.path()));
		SkillTree.register(SkillNode.ability(HAND, path, 3, 1, 3, 10, REACH));
		SkillTree.register(SkillNode.ability(FALL, path, 3, 0, 2, 9, SOOTHE.path()));
		SkillTree.register(SkillNode.ability(Disguise.ID, path, 0, 2, 0, 1));
		SkillTree.register(SkillNode.passive(GLIDE, path, 1, 2, 2, 3, Passive.SPECIAL, 1f, Disguise.ID.path()));
		SkillTree.register(SkillNode.passive(LIGHT, path, 2, 2, 4, 3, Passive.SPECIAL, 1f, GLIDE));
		SkillTree.register(SkillNode.passive(VISION_MENDS, path, 3, 2, 7, 3, Passive.SPECIAL, 1f, LIGHT));
	}

	/** The arsenal above, the swarm in the middle, the metal below. */
	private static void ultron(String path) {
		SkillTree.register(SkillNode.ability(SynthAbilities.ULTRON_BEAM, path, 0, 0, 0, 1));
		SkillTree.register(SkillNode.passive("ultron_power", path, 1, 0, 3, 3, Passive.DAMAGE, 0.12f, SynthAbilities.ULTRON_BEAM.path()));
		SkillTree.register(new SkillNode(PIERCING, path, 2, 0, 2, 6, 1, List.of("ultron_power"), null, Passive.SPECIAL, 1f));
		SkillTree.register(SkillNode.passive(FISTS, path, 3, 0, 8, 3, Passive.SPECIAL, 1f, PIERCING));
		SkillTree.register(SkillNode.ability(SynthAbilities.LEGION, path, 0, 1, 0, 1));
		SkillTree.register(SkillNode.passive(SWARM, path, 1, 1, 4, 2, Passive.SPECIAL, 1f, SynthAbilities.LEGION.path()));
		SkillTree.register(SkillNode.ability(DETONATE, path, 2, 1, 2, 7, SWARM));
		SkillTree.register(SkillNode.passive(LEAP, path, 3, 1, 10, 2, Passive.SPECIAL, 1f, DETONATE.path()));
		SkillTree.register(SkillNode.ability(SynthAbilities.MAGNETISM, path, 0, 2, 0, 1));
		SkillTree.register(SkillNode.passive(GRIP, path, 1, 2, 3, 3, Passive.SPECIAL, 1f, SynthAbilities.MAGNETISM.path()));
		SkillTree.register(SkillNode.ability(DEBRIS, path, 2, 2, 2, 7, GRIP));
		SkillTree.register(SkillNode.passive(ULTRON_MENDS, path, 3, 2, 9, 2, Passive.SPECIAL, 1f, DEBRIS.path()));
	}

	/** A body made to fly is faster than whoever merely floats. */
	private static final float BODY_FLIGHT = 1.6f;

	/** How much faster than walking on air. */
	public static float flight(Player player) {
		return (SyntheticBody.is(player) ? BODY_FLIGHT : 1) * (1 + 0.2f * HeroPowers.rank(player, GLIDE));
	}

	static String of(int body) {
		return body == SyntheticBody.VISION ? VISION : body == SyntheticBody.ULTRON || body == SyntheticBody.INFINITE ? ULTRON : null;
	}

	/** In the body of Vision, Ultron has both: what it can do, and what he knows. */
	private static Set<String> trees(int body) {
		return body == SyntheticBody.INFINITE ? Set.of(VISION, ULTRON) : of(body) == null ? Set.of() : Set.of(of(body));
	}

	/** The tree of the body they are in, and of no other. What was learnt in each is kept. */
	static void keep(ServerPlayer player) {
		HeroProfile now = HeroPowers.profile(player);
		Set<String> paths = new HashSet<>(now.paths());
		paths.remove(VISION);
		paths.remove(ULTRON);
		paths.addAll(trees(SyntheticBody.of(player)));
		if (!paths.equals(now.paths())) player.setAttached(McuAttachments.HERO_PROFILE, new HeroProfile(paths, now.transformed(), now.valor()));
	}

	/** What a crouching Vision does with the keys of his body, or null. */
	public static AbilityId crouched(Player player, ActionSlot slot) {
		if (SyntheticBody.of(player) != SyntheticBody.VISION || VisionStone.isInUse(player)) return null;
		AbilityId id = switch (slot) {
			case PRIMARY -> HAND;
			case SECONDARY -> FALL;
			case SLOT_5 -> SOOTHE;
			default -> null;
		};
		return id != null && knows(player, id) ? id : null;
	}

	/** What the Hexarch learnt as Vision, for the keys he gives it: his own are those of Ultron and of the stones. */
	public static List<AbilityId> besides(Player player) {
		return Infinite.is(player) ? List.of(HAND, FALL, SOOTHE).stream().filter(id -> knows(player, id)).toList() : List.of();
	}

	static AbilityId learnt(Player player, AbilityId id) {
		return knows(player, id) ? id : null;
	}

	private static boolean knows(Player player, AbilityId id) {
		return HeroPowers.rank(player, id.path()) > 0;
	}

	private static final class Learnt extends PlayerAbility {
		private final BiPredicate<ServerPlayer, ServerLevel> deed;

		/** @param deed false: nothing happened, nothing is paid */
		Learnt(AbilityId id, String path, float energy, int cooldown, BiPredicate<ServerPlayer, ServerLevel> deed) {
			super(id, path, new AbilityCost(SynthLife.ENERGY, energy, 0f, cooldown));
			this.deed = deed;
		}

		@Override
		protected boolean canUse(Player player) {
			return trees(SyntheticBody.of(player)).contains(path()) && knows(player, id()) && (!id().equals(SOOTHE) || Infinite.stones(player).has(InfinityStone.MIND.ordinal()));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			return deed.test(player, level);
		}
	}

	// ------------------------------------------------------------------------------------------------ Vision

	/** They forget whom they were after. */
	private static boolean soothe(ServerPlayer player, ServerLevel level) {
		int calmed = 0;
		for (LivingEntity one : Combat.inRadius(player, player.position(), CALMS)) {
			if (!(one instanceof Mob mob) || Combat.isMassive(mob)) continue;
			SynthLife.calm(mob, CALM);
			level.sendParticles(ParticleTypes.END_ROD, mob.getX(), mob.getEyeY() + 0.4, mob.getZ(), 6, 0.2, 0.1, 0.2, 0.01);
			calmed++;
		}
		if (calmed == 0) player.sendOverlayMessage(Component.translatable("message.mcu.synth_nobody"));
		else level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5f, 0.6f);
		return calmed > 0;
	}

	/** As heavy as he can be, straight down: the higher, the harder. No block suffers from it. */
	private static boolean fall(ServerPlayer player, ServerLevel level) {
		Vec3 from = player.position();
		BlockHitResult ground = level.clip(new ClipContext(from.add(0, 0.1, 0), from.add(0, -DROP, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (ground.getType() == HitResult.Type.MISS) return false;
		double height = Math.max(0, from.y - ground.getLocation().y);
		if (height > 0.2) player.teleportTo(from.x, ground.getLocation().y, from.z);
		player.getAbilities().flying = false;
		player.onUpdateAbilities();
		player.fallDistance = 0;
		Vec3 at = player.position();
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(ground.getBlockPos())), at.x, at.y + 0.1, at.z, 90, 1.6, 0.1, 1.6, 0.2);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 3, 1, 0.1, 1, 0);
		level.playSound(null, player.blockPosition(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.2f, 0.8f);
		float damage = HeroPowers.damage(player, VISION, (float) Math.min(18, 6 + 0.6 * height));
		Combat.shockwave(player, player.damageSources().playerAttack(player), at, 4.5, damage, 0.9, hit -> { });
		return true;
	}

	/** His hand goes through whatever they wear. */
	private static boolean hand(ServerPlayer player, ServerLevel level) {
		List<LivingEntity> met = Combat.alongBeam(player, Combat.lookEnd(player, 4), 0.4);
		if (met.isEmpty()) return false;
		LivingEntity one = met.getFirst();
		one.hurtServer(level, player.damageSources().indirectMagic(player, player), HeroPowers.damage(player, VISION, 15f));
		one.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2), player);
		Vec3 heart = one.getBoundingBox().getCenter();
		level.sendParticles(ParticleTypes.END_ROD, heart.x, heart.y, heart.z, 24, 0.2, 0.3, 0.2, 0.05);
		level.playSound(null, one.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1f, 0.7f);
		return true;
	}

	// ------------------------------------------------------------------------------------------------ Ultron

	static List<Synthezoid> drones(ServerPlayer player, double within) {
		return List.copyOf(player.level().getEntities(Phase2Entities.SYNTHEZOID, s -> s.isAlive() && s.kind() == Synthezoid.DRONE && s.belongsTo(player) && s.distanceTo(player) <= within));
	}

	/** All of them at once, wherever they are. */
	private static boolean detonate(ServerPlayer player, ServerLevel level) {
		List<Synthezoid> all = drones(player, DRONES);
		if (all.isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.mcu.synth_no_drone"));
			return false;
		}
		for (Synthezoid drone : all) {
			Vec3 at = drone.getBoundingBox().getCenter();
			drone.discard();
			level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			level.playSound(null, drone.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2f, 1.1f);
			Combat.shockwave(player, player.damageSources().indirectMagic(player, player), at, BLAST, HeroPowers.damage(player, ULTRON, 12f), 0.8, hit -> { });
		}
		return true;
	}

	/** What lies around turns about him and takes the blows. */
	private static boolean debris(ServerPlayer player, ServerLevel level) {
		player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, SHIELDED, 1, false, false, true));
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState()), player.getX(), player.getY() + 1, player.getZ(), 120, 1.1, 0.9, 1.1, 0.1);
		level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.7f, 0.6f);
		return true;
	}
}
