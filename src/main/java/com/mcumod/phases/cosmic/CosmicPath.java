package com.mcumod.phases.cosmic;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.ability.Phase1Abilities;
import com.mcumod.phases.phase3.space.Space;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The path of whoever stood in the light of an engine as it burst: a star in the body. Two ways: to burn, or to give light. Ids are frozen. */
public final class CosmicPath {

	public static final String PATH = "cosmic";
	public static final int AMBER = 0xFFAE42, PALE = 0xFFF1CC, VIOLET = 0x6A4BFF;

	public static final AbilityId BLAST = AbilityId.mcu("photon_blast");
	public static final AbilityId ABSORB = AbilityId.mcu("cosmic_absorb");
	public static final AbilityId DASH = AbilityId.mcu("light_dash");
	public static final AbilityId KINDLE = AbilityId.mcu("inner_star");
	public static final AbilityId NOVA = AbilityId.mcu("nova");
	public static final AbilityId DAYBREAK = AbilityId.mcu("daybreak");
	/** Skills read by name. The first two name the branches. */
	public static final String STAR = "burning_star", DAWN = "star_of_dawn";
	public static final String FLIGHT = "cosmic_flight", WELL = "deeper_well", WHITE = "white_heat", LONG = "long_burn", FAR = "far_light", GIVEN = "given_light";

	public static final ResourceType ENERGY = ResourceType.register(new ResourceType("cosmic_energy", CosmicRules.FULL, 0f, false, false));

	private static final int INNATE_PRIORITY = 32;

	/** A dash still going: ticks left, and whom it has struck already. */
	private static final class Rush {
		private int left = CosmicRules.DASHES;
		private final Set<Integer> struck = new HashSet<>();
	}

	private static final Map<UUID, Rush> RUSHES = new HashMap<>();

	private CosmicPath() {
	}

	static void register() {
		McuCore.ABILITIES.register(new Blast());
		McuCore.ABILITIES.register(new Absorb());
		McuCore.ABILITIES.register(new Dash());
		McuCore.ABILITIES.register(new Kindle());
		McuCore.ABILITIES.register(new Nova());
		McuCore.ABILITIES.register(new Daybreak());
		HeroPowers.temper(PATH, player -> CosmicRules.temper(HeroPowers.rank(player, STAR) > 0, HeroPowers.rank(player, DAWN) > 0, burns(player)));
		HoverFlight.addSource(new HoverFlight.Source(CosmicPath::isReady, ENERGY, 0.08f, 12f, false));
		McuCore.INPUT_ROUTER.register(INNATE_PRIORITY, (caster, slot) -> caster.handle(Player.class)
				.map(player -> onKey(player, slot)).map(id -> new AbilityProvider.Grant(id, AbilitySource.INNATE, 1)));
		skillTree();
	}

	private static AbilityId onKey(Player player, ActionSlot slot) {
		if (!HeroPowers.has(player, PATH)) return null;
		return switch (slot) {
			case PRIMARY -> BLAST;
			case SECONDARY -> ABSORB;
			case UTILITY -> Phase1Abilities.learnt(player, DASH);
			case ULTIMATE -> Phase1Abilities.learnt(player, KINDLE);
			case SLOT_5 -> Phase1Abilities.learnt(player, NOVA) != null ? NOVA : Phase1Abilities.learnt(player, DAYBREAK);
			default -> null;
		};
	}

	static void skillTree() {
		String path = HeroPath.register(new HeroPath(PATH, 0xFF000000 | AMBER)).id();
		SkillTree.register(SkillNode.ability(BLAST, path, 0, 0, 0, 1));
		SkillTree.register(SkillNode.ability(ABSORB, path, 0, 1, 0, 1));
		SkillTree.register(new SkillNode(FLIGHT, path, 1, 0, 0, 1, 1, List.of(BLAST.path()), null, Passive.SPECIAL, 1f));
		SkillTree.register(SkillNode.ability(DASH, path, 0, 2, 1, 2, ABSORB.path()));
		SkillTree.register(SkillNode.passive("starlight", path, 2, 0, 4, 3, Passive.DAMAGE, 0.15f, FLIGHT));
		SkillTree.register(SkillNode.passive(WELL, path, 1, 1, 3, 3, Passive.SPECIAL, 1f, ABSORB.path()));
		SkillTree.register(SkillNode.ability(KINDLE, path, 2, 1, 2, 6, WELL));
		SkillTree.register(SkillNode.passive("steady_light", path, 1, 2, 3, 3, Passive.COST, 0.1f, DASH.path()));
		SkillTree.branch(path, STAR, 3, NOVA, SkillNode.passive(WHITE, path, 2, 3, 14, 3, Passive.SPECIAL, 1f, NOVA.path()), LONG);
		SkillTree.branch(path, DAWN, 4, DAYBREAK, SkillNode.passive(FAR, path, 2, 4, 14, 3, Passive.SPECIAL, 1f, DAYBREAK.path()), GIVEN);
	}

	/** Theirs, and nothing in the way of it. Known by both sides. */
	public static boolean isReady(Player player) {
		return HeroPowers.has(player, PATH) && !HeroPowers.profile(player).transformed() && player.isAlive() && !player.isSpectator();
	}

	/** With the whole star out. Known by both sides. */
	public static boolean burns(Player player) {
		return player.getAttachedOrElse(CosmicAttachments.BURNS, 0L) > player.level().getGameTime();
	}

	public static boolean absorbs(Player player) {
		return player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(ABSORB.toString());
	}

	/** How many times as fast as others they fly. */
	public static float flight(Player player) {
		return !isReady(player) ? 1 : burns(player) ? CosmicRules.FLIES_BURNING : CosmicRules.FLIES;
	}

	private static ResourcePool pool(ServerPlayer player) {
		return player.getAttachedOrCreate(McuAttachments.RESOURCES);
	}

	static void gain(ServerPlayer player, float much) {
		player.setAttached(McuAttachments.RESOURCES, pool(player).setEnabled(ENERGY, true).add(ENERGY, much));
	}

	/** Every second. */
	static void update(ServerPlayer player) {
		boolean has = HeroPowers.has(player, PATH);
		if (pool(player).isEnabled(ENERGY) != has) player.setAttached(McuAttachments.RESOURCES, pool(player).with(ENERGY, has ? CosmicRules.FULL / 2 : 0).setEnabled(ENERGY, has));
		if (has && player.isAlive() && !pool(player).isSaturated(ENERGY)) gain(player, CosmicRules.RETURNS * (Space.isSpace(player.level()) ? CosmicRules.IN_SPACE : 1));
	}

	/** Every tick. */
	static void tick(ServerPlayer player) {
		Rush rush = RUSHES.get(player.getUUID());
		if (rush == null) return;
		if (rush.left-- <= 0 || !isReady(player)) {
			RUSHES.remove(player.getUUID());
			return;
		}
		player.resetFallDistance();
		float damage = HeroPowers.damage(player, PATH, CosmicRules.RAM);
		for (LivingEntity one : Combat.around(player, player.getBoundingBox().inflate(0.9))) {
			if (!rush.struck.add(one.getId())) continue;
			Combat.burn(one, player.level(), player.damageSources().indirectMagic(player, player), CosmicRules.against(damage, one instanceof Player));
			if (!Combat.isMassive(one)) Combat.knock(one, player.getDeltaMovement(), 1.1, 0.4);
		}
	}

	static void undo(ServerPlayer player) {
		RUSHES.remove(player.getUUID());
		player.removeAttached(CosmicAttachments.BURNS);
	}

	static void clear() {
		RUSHES.clear();
	}

	/** Shots, fire, blasts and lightning: what is energy goes in, as long as there is room. A fist or a sword does not. */
	static boolean takes(LivingEntity victim, DamageSource source, float amount) {
		if (!(victim instanceof ServerPlayer player) || amount <= 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !isReady(player)) return false;
		if (burns(player) && (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.FREEZE))) return true;
		if (!absorbs(player) || !isEnergy(source) || source.getEntity() == player || pool(player).isSaturated(ENERGY)) return false;
		gain(player, CosmicRules.absorbed(amount, HeroPowers.rank(player, WELL)));
		Vec3 middle = player.getBoundingBox().getCenter(), from = source.getSourcePosition();
		CosmicFx.show(player.level(), CosmicFx.Kind.TAKEN, player, middle, from == null ? middle : middle.add(from.subtract(middle).normalize()), 1);
		player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1.5f);
		return true;
	}

	static boolean isEnergy(DamageSource source) {
		return source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_LIGHTNING)
				|| source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC) || source.is(DamageTypes.SONIC_BOOM);
	}

	private static AbilityCost energy(float amount, int cooldown) {
		return new AbilityCost(ENERGY, amount, 0f, cooldown);
	}

	/** Also read by the client: only what it knows too. */
	private static boolean knows(Player player, AbilityId id) {
		return isReady(player) && HeroPowers.rank(player, id.path()) > 0;
	}

	private abstract static class Light extends PlayerAbility {
		private final AbilityId id;

		Light(AbilityId id, AbilityCost cost) {
			super(id, PATH, cost);
			this.id = id;
		}

		@Override
		protected boolean canUse(Player player) {
			return knows(player, id);
		}
	}

	/** Straight, and at once: nothing outruns light. */
	private static final class Blast extends Light {
		Blast() {
			super(BLAST, energy(9f, 9));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Vec3 end = Combat.lookEnd(player, CosmicRules.RANGE);
			LivingEntity hit = Combat.alongBeam(player, end, 0.35).stream().findFirst().orElse(null);
			if (hit != null) end = hit.getBoundingBox().getCenter();
			CosmicFx.show(level, CosmicFx.Kind.BLAST, player, player.getEyePosition(), end, burns(player) ? 1.6 : 1);
			level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.8f, 1.5f);
			if (hit == null) return true;
			Combat.burn(hit, level, player.damageSources().indirectMagic(player, player), CosmicRules.against(HeroPowers.damage(player, PATH, CosmicRules.BLAST), hit instanceof Player));
			Combat.knock(hit, player.getLookAngle(), 0.5, 0.1);
			return true;
		}
	}

	/** Held: what strikes goes in, and whoever one looks at gives some of theirs. */
	private static final class Absorb extends PlayerAbility.Channeled {
		Absorb() {
			super(ABSORB, PATH, energy(0f, 10), energy(0f, 0), 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return knows(player, ABSORB);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6f, 1.8f);
			return true;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (tick % CosmicRules.DRAWS_EVERY != 0) return true;
			LivingEntity from = Combat.alongBeam(player, Combat.lookEnd(player, CosmicRules.DRAWS), 0.5).stream().findFirst().orElse(null);
			if (from == null) return true;
			if (from instanceof ServerPlayer other) {
				ResourcePool theirs = pool(other);
				for (ResourceType one : new ResourceType[]{ResourceType.ARC_ENERGY, ResourceType.MYSTIC_MANA, ENERGY}) if (theirs.isEnabled(one)) theirs = theirs.add(one, -one.max() * CosmicRules.DRAINS);
				other.setAttached(McuAttachments.RESOURCES, theirs);
			}
			Combat.burn(from, level, player.damageSources().indirectMagic(player, player), CosmicRules.against(CosmicRules.DRAWN, from instanceof Player));
			gain(player, CosmicRules.gives(HeroPowers.rank(player, WELL)));
			CosmicFx.show(level, CosmicFx.Kind.DRAW, player, from.getBoundingBox().getCenter(), player.getBoundingBox().getCenter(), 1);
			return true;
		}
	}

	private static final class Dash extends Light {
		Dash() {
			super(DASH, energy(35f, 50));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Vec3 way = player.getLookAngle();
			if (player.onGround() && way.y < 0.12) way = new Vec3(way.x, 0.12, way.z).normalize();
			player.setDeltaMovement(way.scale(CosmicRules.DASH));
			player.syncVelocity = true;
			RUSHES.put(player.getUUID(), new Rush());
			Vec3 from = player.getBoundingBox().getCenter();
			CosmicFx.show(level, CosmicFx.Kind.JUMP, player, from, from.add(way.scale(9)), 0.6);
			level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.2f, 0.8f);
			return true;
		}
	}

	private static final class Kindle extends Light {
		Kindle() {
			super(KINDLE, energy(180f, 900));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			player.setAttached(CosmicAttachments.BURNS, level.getGameTime() + CosmicRules.lasts(HeroPowers.rank(player, LONG) > 0));
			player.clearFire();
			CosmicFx.show(level, CosmicFx.Kind.KINDLED, player, 3.5);
			level.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.7f, 1.4f);
			return true;
		}
	}

	private static final class Nova extends Light {
		Nova() {
			super(NOVA, energy(120f, 400));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			int rank = HeroPowers.rank(player, WHITE);
			double reach = CosmicRules.nova(rank);
			CosmicFx.show(level, CosmicFx.Kind.NOVA, player, reach);
			level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2f, 1.4f);
			float damage = HeroPowers.damage(player, PATH, CosmicRules.STRIKES) * (1 + 0.12f * rank);
			for (LivingEntity one : Combat.inRadius(player, player.position(), reach)) {
				Combat.burn(one, level, player.damageSources().indirectMagic(player, player), CosmicRules.against(damage, one instanceof Player));
				if (!Combat.isMassive(one)) Combat.knock(one, one.position().subtract(player.position()), 1.2, 0.5);
			}
			return true;
		}
	}

	/** Her own light, given: health, and what their suits and spells live on. */
	private static final class Daybreak extends Light {
		Daybreak() {
			super(DAYBREAK, energy(120f, 500));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			int rank = HeroPowers.rank(player, FAR);
			double reach = CosmicRules.dawn(rank);
			boolean given = HeroPowers.rank(player, GIVEN) > 0;
			CosmicFx.show(level, CosmicFx.Kind.DAWN, player, reach);
			level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 1.5f);
			for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach), e -> e.isAlive() && !e.isSpectator() && e.distanceTo(player) <= reach && (e == player || Combat.isFriend(player, e)))) {
				one.heal(CosmicRules.heals(rank));
				one.clearFire();
				if (one == player || !(one instanceof ServerPlayer other)) continue;
				ResourcePool theirs = pool(other);
				for (ResourceType type : new ResourceType[]{ResourceType.ARC_ENERGY, ResourceType.MYSTIC_MANA, ResourceType.STAMINA, ENERGY}) if (theirs.isEnabled(type)) theirs = theirs.add(type, type.max() * CosmicRules.SHARES * (given ? 2 : 1));
				other.setAttached(McuAttachments.RESOURCES, theirs);
				other.sendOverlayMessage(Component.translatable("message.mcu.cosmic.given", player.getName()));
			}
			return true;
		}
	}
}
