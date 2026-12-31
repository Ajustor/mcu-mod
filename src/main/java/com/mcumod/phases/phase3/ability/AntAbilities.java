package com.mcumod.phases.phase3.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.Renunciation;
import com.mcumod.phases.combo.ShoulderRide;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.entity.PymAnt;
import com.mcumod.phases.phase3.entity.PymDisc;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Ant-Man. Nothing in the blood: everything is in the suit, its regulator and the Pym particles it feeds. Small, one goes
 * anywhere unseen and still hits like a man ({@link PymSize}); a giant, one sweeps crowds, not for long.
 */
public final class AntAbilities {

	public static final String PATH = "ant_man";
	public static final AbilityId SHRINK = AbilityId.mcu("shrink");
	public static final AbilityId DISC = AbilityId.mcu("pym_disc");
	public static final AbilityId GIANT = AbilityId.mcu("giant");
	public static final AbilityId ANTS = AbilityId.mcu("ant_swarm");
	/** Passives: longer as a giant, more ants. */
	public static final String ENDURANCE = "giant_endurance", COLONY = "ant_colony";

	private static final int BASE_ANTS = 4;
	private static boolean sweeping;

	private AntAbilities() {
	}

	public static void register(AbilityRegistry registry) {
		Renunciation.ends(PATH, player -> {
			PymSize.update(player);
			for (PymAnt ant : player.level().getEntities(Phase3Entities.PYM_ANT, a -> a.getOwner() == player)) ant.leave();
		});
		registry.register(new Shrink());
		registry.register(new Disc());
		registry.register(new Giant());
		registry.register(new Ants());
		WaspAbilities.register(registry);
		AntTactics.register(registry);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				AntTactics.cross(player);
				PymSize.update(player);
			}
			PymSize.updateHits();
		});
		ServerPlayConnectionEvents.JOIN.register((connection, sender, server) -> PymSize.joined(connection.player));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> PymSize.clear());
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			// A giant's hand is wider than whoever it was meant for.
			if (sweeping || !(source.getDirectEntity() instanceof ServerPlayer player) || !PymSize.isGiant(player)) return;
			sweeping = true;
			try {
				for (LivingEntity e : Combat.inRadius(player, victim.position(), 3)) {
					if (e == victim) continue;
					e.hurtServer(player.level(), source, taken * 0.6f);
					Combat.knock(e, e.position().subtract(player.position()), 0.9, 0.35);
				}
			} finally {
				sweeping = false;
			}
		});
	}

	public static boolean suited(Player player) {
		return SpiderAbilities.wears(player, Phase3Suits.ANT_MAN);
	}

	/** Ant-Man's suit or the Wasp's: a regulator, and Pym particles in it. Only the first makes giants and talks to ants. */
	public static boolean pym(Player player) {
		return suited(player) || WaspAbilities.suited(player);
	}

	/** That chestplate, worn, is what gives the power. */
	public static boolean isPym(ItemStack stack) {
		return stack.getItem() instanceof MarkSuitPieceItem piece && piece.piece() == SuitPiece.CHEST && (piece.suit() == Phase3Suits.ANT_MAN || piece.suit() == Phase3Suits.WASP);
	}

	public static boolean able(Player player) {
		return HeroPowers.has(player, PATH) && pym(player) && player.isAlive() && !HeroPowers.profile(player).transformed();
	}

	/** Whoever puts the suit on is Ant-Man, or the Wasp. Batched every period. */
	public static void update(ServerPlayer player) {
		if (pym(player) && !HeroPowers.has(player, PATH)) HeroPowers.grantPath(player, PATH);
	}

	/** Not at the end of a web nor on a wall: those are made for one size. */
	static boolean free(Player player) {
		return able(player) && !player.hasAttached(McuAttachments.WEB_LINE) && WallCrawl.known(player) == WallCrawl.NONE && (!player.isPassenger() || ShoulderRide.isAboard(player));
	}

	/** The ground shakes where a giant lands. */
	static void stomp(ServerPlayer player, double force) {
		ServerLevel level = player.level();
		Combat.shockwave(player, player.damageSources().playerAttack(player), player.position(), 5 + 3 * force,
				HeroPowers.damage(player, PATH, (float) (6 + 6 * force)), 1.3, e -> { });
		level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 0.3, player.getZ(), 6, 2, 0.1, 2, 0);
		level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.2, player.getZ(), 70, 2.6, 0.1, 2.6, 0.12);
		level.playSound(null, player.blockPosition(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.4f, 0.6f);
	}

	static AbilityCost stamina(float amount, int cooldown) {
		return new AbilityCost(ResourceType.STAMINA, amount, 0f, cooldown);
	}

	/** Small, and back. */
	private static final class Shrink extends PlayerAbility {
		Shrink() {
			super(SHRINK, PATH, stamina(5f, 12));
		}

		@Override
		protected float expense(Player player) {
			return AntTactics.expense(player);
		}

		@Override
		protected boolean canUse(Player player) {
			return free(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			ShoulderRide.leave(player);
			return PymSize.ask(player, PymSize.isSmall(player) ? PymSize.NORMAL : PymSize.SMALL);
		}
	}

	private static final class Giant extends PlayerAbility {
		Giant() {
			super(GIANT, PATH, stamina(30f, 60));
		}

		@Override
		protected float expense(Player player) {
			return AntTactics.expense(player);
		}

		@Override
		protected boolean canUse(Player player) {
			return free(player) && suited(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			ShoulderRide.leave(player);
			return PymSize.ask(player, PymSize.isGiant(player) ? PymSize.NORMAL : PymSize.GIANT);
		}
	}

	/** Blue shrinks whoever it hits; red, thrown crouching, makes friends and beasts grow, and bursts on anything else. */
	private static final class Disc extends PlayerAbility {
		Disc() {
			super(DISC, PATH, stamina(12f, 25));
		}

		@Override
		protected boolean canUse(Player player) {
			return able(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			PymDisc disc = new PymDisc(level, player, player.isShiftKeyDown());
			disc.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, 1.9f, 0.3f);
			return level.addFreshEntity(disc);
		}
	}

	/** Calls the colony; again, crouching, sends it home. */
	private static final class Ants extends PlayerAbility {
		Ants() {
			super(ANTS, PATH, stamina(25f, 300));
		}

		@Override
		protected boolean canUse(Player player) {
			return able(player) && suited(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			List<PymAnt> before = level.getEntitiesOfClass(PymAnt.class, player.getBoundingBox().inflate(64), a -> a.getOwner() == player);
			before.forEach(PymAnt::leave);
			if (player.isShiftKeyDown()) return !before.isEmpty();
			LivingEntity prey = Combat.alongBeam(player, Combat.lookEnd(player, 24), 0.8).stream().findFirst().orElse(null);
			int count = BASE_ANTS + 2 * HeroPowers.rank(player, COLONY);
			for (int i = 0; i < count; i++) {
				double a = Math.PI * 2 * i / count;
				Vec3 at = player.position().add(Math.cos(a) * 1.3, 0.1, Math.sin(a) * 1.3);
				PymAnt ant = new PymAnt(level, player, HeroPowers.damage(player, PATH, 3f));
				if (!level.noCollision(ant, ant.getBoundingBox().move(at))) at = player.position();
				ant.snapTo(at, player.getYRot(), 0f);
				if (prey != null) ant.setTarget(prey);
				level.addFreshEntity(ant);
			}
			return true;
		}
	}
}
