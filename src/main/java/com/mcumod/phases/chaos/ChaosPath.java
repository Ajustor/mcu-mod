package com.mcumod.phases.chaos;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.phase1.ability.Phase1Abilities;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The path of Wanda: chaos, moved by the mind. Two ways, the Scarlet Witch or the one who protects. Ids are frozen. */
public final class ChaosPath {

	public static final String PATH = "chaos";
	public static final int SCARLET_RED = 0xE3193F, PALE = 0xFF9DB4, DEEP = 0x7A0A2A;

	public static final AbilityId BOLT = AbilityId.mcu("chaos_bolt");
	public static final AbilityId GRASP = AbilityId.mcu("chaos_grasp");
	public static final AbilityId SHIELD = AbilityId.mcu("chaos_shield");
	public static final AbilityId DREAD = AbilityId.mcu("chaos_dread");
	public static final AbilityId STORM = AbilityId.mcu("hex_storm");
	public static final AbilityId AEGIS = AbilityId.mcu("scarlet_aegis");
	/** The skills read by name. The first two name the branches; the last of each crowns it. */
	public static final String SCARLET = "scarlet_witch", WARDEN = "scarlet_guardian";
	public static final String GLIDE = "scarlet_glide", HEAVY = "heavy_mind", DEEPER = "deeper_chaos", UNBOUND = "unbound_chaos", WIDE = "wide_aegis", SHARED = "shared_shield";

	/** How close chaos is to getting away from a Scarlet Witch. Nobody else has any. */
	public static final ResourceType CHAOS = ResourceType.register(new ResourceType("chaos_rising", 100f, -0.3f, false, false));
	private static final int INNATE_PRIORITY = 33;

	private ChaosPath() {
	}

	static void register() {
		McuCore.ABILITIES.register(new Bolt());
		McuCore.ABILITIES.register(new Hold());
		McuCore.ABILITIES.register(new Shield());
		McuCore.ABILITIES.register(new Fear());
		McuCore.ABILITIES.register(new Storm());
		McuCore.ABILITIES.register(new Aegis());
		HeroPowers.temper(PATH, player -> ChaosRules.temper(isScarlet(player), HeroPowers.rank(player, WARDEN) > 0, player.getAttachedOrCreate(McuAttachments.RESOURCES).ratio(CHAOS)));
		McuCore.INPUT_ROUTER.register(INNATE_PRIORITY, (caster, slot) -> caster.handle(Player.class)
				.map(player -> onKey(player, slot)).map(id -> new AbilityProvider.Grant(id, AbilitySource.INNATE, 1)));
		skillTree();
	}

	private static AbilityId onKey(Player player, ActionSlot slot) {
		if (!HeroPowers.has(player, PATH)) return null;
		return switch (slot) {
			case PRIMARY -> BOLT;
			case SECONDARY -> GRASP;
			case UTILITY -> Phase1Abilities.learnt(player, SHIELD);
			case ULTIMATE -> Phase1Abilities.learnt(player, DREAD);
			case SLOT_5 -> Phase1Abilities.learnt(player, STORM) != null ? STORM : Phase1Abilities.learnt(player, AEGIS);
			default -> null;
		};
	}

	/** What strikes above, what holds in the middle, what guards below; then the two ways. */
	static void skillTree() {
		String path = HeroPath.register(new HeroPath(PATH, 0xFF000000 | SCARLET_RED)).id();
		SkillTree.register(SkillNode.ability(BOLT, path, 0, 0, 0, 1));
		SkillTree.register(SkillNode.ability(GRASP, path, 0, 1, 0, 1));
		SkillTree.register(new SkillNode(GLIDE, path, 1, 0, 0, 1, 1, List.of(BOLT.path()), null, Passive.SPECIAL, 1f));
		SkillTree.register(SkillNode.ability(SHIELD, path, 0, 2, 1, 2, GRASP.path()));
		SkillTree.register(SkillNode.passive("scarlet_power", path, 2, 0, 4, 3, Passive.DAMAGE, 0.15f, GLIDE));
		SkillTree.register(SkillNode.passive(HEAVY, path, 1, 1, 3, 3, Passive.SPECIAL, 1f, GRASP.path()));
		SkillTree.register(SkillNode.ability(DREAD, path, 2, 1, 2, 6, HEAVY));
		SkillTree.register(SkillNode.passive("quiet_mind", path, 1, 2, 3, 3, Passive.COST, 0.1f, SHIELD.path()));
		SkillTree.branch(path, SCARLET, 3, STORM, SkillNode.passive(DEEPER, path, 2, 3, 14, 3, Passive.SPECIAL, 1f, STORM.path()), UNBOUND);
		SkillTree.branch(path, WARDEN, 4, AEGIS, SkillNode.passive(WIDE, path, 2, 4, 14, 3, Passive.SPECIAL, 1f, AEGIS.path()), SHARED);
	}

	/** Theirs, and nothing in the way of it. Known by both sides. */
	public static boolean isReady(Player player) {
		return HeroPowers.has(player, PATH) && !HeroPowers.profile(player).transformed() && player.isAlive() && !player.isSpectator();
	}

	static boolean isScarlet(Player player) {
		return HeroPowers.rank(player, SCARLET) > 0;
	}

	/** Chaos rises in a Scarlet Witch each time she calls on it, and in the end it gets away. */
	static void stir(ServerPlayer player, float much) {
		if (!isScarlet(player)) return;
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES).setEnabled(CHAOS, true).add(CHAOS, much);
		boolean escapes = pool.isSaturated(CHAOS);
		player.setAttached(McuAttachments.RESOURCES, escapes ? pool.add(CHAOS, -CHAOS.max()) : pool);
		if (!escapes) return;
		ServerLevel level = player.level();
		ChaosFx.show(level, ChaosFx.Kind.ESCAPE, player, ChaosRules.ESCAPES);
		level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.9f, 1.3f);
		float damage = HeroPowers.damage(player, PATH, ChaosRules.ESCAPE);
		for (LivingEntity one : Combat.inRadius(player, player.position(), ChaosRules.ESCAPES)) {
			Combat.burn(one, level, player.damageSources().indirectMagic(player, player), ChaosRules.against(damage, one instanceof Player));
			Combat.knock(one, one.position().subtract(player.position()), 1.2, 0.5);
		}
		if (HeroPowers.rank(player, UNBOUND) > 0 || player.isCreative()) return;
		// It hurts; it does not kill.
		player.damageCooldownTime = 0;
		player.hurtServer(level, player.damageSources().magic(), Math.min(ChaosRules.BACKLASH, Math.max(0, player.getHealth() - 1)));
		player.sendOverlayMessage(Component.translatable("message.mcu.chaos.escapes"));
	}

	/** Every second: only a Scarlet Witch has that gauge. */
	static void update(ServerPlayer player) {
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		if (pool.isEnabled(CHAOS) != isScarlet(player)) player.setAttached(McuAttachments.RESOURCES, pool.with(CHAOS, 0).setEnabled(CHAOS, isScarlet(player)));
	}

	private static AbilityCost mana(float amount, int cooldown) {
		return new AbilityCost(ResourceType.MYSTIC_MANA, amount, 0f, cooldown);
	}

	/** Also read by the client: only what it knows too. */
	private static boolean knows(Player player, AbilityId id) {
		return isReady(player) && HeroPowers.rank(player, id.path()) > 0;
	}

	private abstract static class Hex extends PlayerAbility {
		private final AbilityId id;

		Hex(AbilityId id, AbilityCost cost) {
			super(id, PATH, cost);
			this.id = id;
		}

		@Override
		protected boolean canUse(Player player) {
			return knows(player, id);
		}
	}

	/** A ball of it that bursts on what it meets. */
	private static final class Bolt extends Hex {
		Bolt() {
			super(BOLT, mana(14f, 11));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Vec3 end = Combat.lookEnd(player, ChaosRules.BOLT_RANGE);
			LivingEntity hit = Combat.alongBeam(player, end, 0.5).stream().findFirst().orElse(null);
			if (hit != null) end = hit.getBoundingBox().getCenter();
			ChaosFx.show(level, ChaosFx.Kind.BOLT, player, hit, player.getEyePosition(), end, 1);
			level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.7f, 1.3f);
			float damage = HeroPowers.damage(player, PATH, ChaosRules.BOLT);
			for (LivingEntity one : Combat.inRadius(player, end, ChaosRules.SPLASH)) {
				Combat.burn(one, level, player.damageSources().indirectMagic(player, player), ChaosRules.against(one == hit ? damage : damage / 2, one instanceof Player));
				Combat.knock(one, player.getLookAngle(), one == hit ? 0.55 : 0.3, 0.12);
			}
			stir(player, ChaosRules.STIRS_BOLT);
			return true;
		}
	}

	/** Held: it hangs before her. Let go: it flies. */
	private static final class Hold extends PlayerAbility.Channeled {
		Hold() {
			super(GRASP, PATH, mana(30f, 60), mana(1.2f, 0), 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return knows(player, GRASP);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (!Grasp.take(player, Grasp.aimed(player, ChaosRules.reach(HeroPowers.rank(player, HEAVY))))) {
				player.sendOverlayMessage(Component.translatable("message.mcu.no_target"));
				return false;
			}
			level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.PLAYERS, 0.8f, 0.8f);
			return true;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			return Grasp.carry(player, level, tick);
		}

		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			ctx.caster().handle(ServerPlayer.class).ifPresent(Grasp::hurl);
		}
	}

	private static final class Shield extends PlayerAbility.Channeled {
		Shield() {
			super(SHIELD, PATH, mana(12f, 20), mana(1.1f, 0), 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return knows(player, SHIELD);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			return true;
		}
	}

	private static final class Fear extends Hex {
		Fear() {
			super(DREAD, mana(80f, 320));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (!Dread.spread(player, level)) {
				player.sendOverlayMessage(Component.translatable("message.mcu.no_target"));
				return false;
			}
			level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, SoundSource.PLAYERS, 1f, 0.7f);
			stir(player, ChaosRules.STIRS_DREAD);
			return true;
		}
	}

	/** All around: torn off the ground, and struck. */
	private static final class Storm extends Hex {
		Storm() {
			super(STORM, mana(120f, 400));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			int rank = HeroPowers.rank(player, DEEPER);
			double reach = ChaosRules.hex(rank);
			ChaosFx.show(level, ChaosFx.Kind.STORM, player, reach);
			level.playSound(null, player.blockPosition(), SoundEvents.EVOKER_PREPARE_WOLOLO, SoundSource.PLAYERS, 1.2f, 0.6f);
			float damage = ChaosRules.storm(HeroPowers.damage(player, PATH, ChaosRules.STORM), rank);
			for (LivingEntity one : Combat.inRadius(player, player.position(), reach)) {
				boolean massive = Combat.isMassive(one);
				Combat.burn(one, level, player.damageSources().indirectMagic(player, player), ChaosRules.against(damage, one instanceof Player));
				if (!massive) Combat.knock(one, one.position().subtract(player.position()), 0.5, one instanceof Player ? 0.5 : 0.95);
			}
			stir(player, ChaosRules.STIRS_STORM);
			return true;
		}
	}

	private static final class Aegis extends Hex {
		Aegis() {
			super(AEGIS, mana(120f, 500));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Ward.give(player, level);
			level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 1.3f);
			return true;
		}
	}
}
