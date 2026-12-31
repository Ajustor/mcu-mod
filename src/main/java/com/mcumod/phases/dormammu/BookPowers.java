package com.mcumod.phases.dormammu;

import com.mcumod.McuMod;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.Renunciation;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.story.Stories;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What the Book of Cagliostro teaches whoever has read it, once they are far enough in the mystic arts: to go back a few seconds, and
 * to live a few of them again and again. Both only ever touch where one is and how one feels: no object, no block, nobody else.
 */
public final class BookPowers {

	public static final AbilityId REWIND = AbilityId.mcu("book_rewind"), LOOP = AbilityId.mcu("book_loop");
	/** What reading it teaches, in the sense of {@link SkillNode#taught}. */
	static final String KNOWLEDGE = "cagliostro";
	/** Below everything else: the screen of skills lists them, and puts them wherever one likes. */
	private static final int LEARNT = 1;

	private record Moment(long time, ResourceKey<Level> world, Vec3 at, float yaw, float pitch, float health) {
	}

	/** The start of a loop somebody is in. */
	private record Start(Moment moment, long since) {
	}

	private static final Map<ServerPlayer, Deque<Moment>> TRAILS = new WeakHashMap<>();
	private static final Map<UUID, Start> LOOPS = new HashMap<>();

	private BookPowers() {
	}

	static void register() {
		Renunciation.ends(MysticAbilities.PATH, player -> {
			if (LOOPS.containsKey(player.getUUID())) end(player);
		});
		McuCore.ABILITIES.register(new Rewind());
		McuCore.ABILITIES.register(new Loop());
		SkillTree.register(SkillNode.ability(REWIND, MysticAbilities.PATH, 4, 3, 0, BookRules.REWIND_LEVEL, Astral.ID.path()).taught(KNOWLEDGE));
		SkillTree.register(SkillNode.ability(LOOP, MysticAbilities.PATH, 5, 3, 0, BookRules.LOOP_LEVEL, REWIND.path()).taught(KNOWLEDGE));
		McuCore.INPUT_ROUTER.register(LEARNT, (caster, slot) -> caster.handle(Player.class).map(player -> {
			AbilityId id = slot == ActionSlot.PRIMARY ? REWIND : slot == ActionSlot.SECONDARY ? LOOP : null;
			return id != null && may(player, id) ? id : null;
		}).map(id -> new AbilityProvider.Grant(id, AbilitySource.INNATE, 1)));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (LOOPS.containsKey(player.getUUID())) goOn(player, LOOPS.get(player.getUUID()));
				else if (player.hasAttached(DormammuModule.SHORT_LOOP)) player.removeAttached(DormammuModule.SHORT_LOOP);
				if (server.getTickCount() % BookRules.EVERY == 0) remember(player);
			}
			LOOPS.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			LOOPS.clear();
			TRAILS.clear();
		});
		// After the law of the Dark Dimension, before anything else that could be done of a death.
		Identifier second = McuMod.id("short_loop");
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(second, Event.DEFAULT_PHASE);
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(McuMod.id("before_all"), second);
		ServerLivingEntityEvents.ALLOW_DEATH.register(second, (entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer player) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
			Start start = LOOPS.get(player.getUUID());
			if (start == null || !start.moment().world().equals(player.level().dimension())) return true;
			// Dying in it takes one back to its start, and uses it up.
			goBack(player, start.moment());
			end(player);
			return false;
		});
	}

	/** Whether that player has learnt the book, for good. The one test of it, true on the server and for oneself on the client. */
	public static boolean hasLearnt(Player player) {
		return HeroPowers.knows(player, KNOWLEDGE);
	}

	/** Teaches it to them, whatever their level: the powers wait for it. @return false when they knew it already */
	public static boolean learn(ServerPlayer player) {
		return HeroPowers.teach(player, KNOWLEDGE);
	}

	/** Whether they are far enough in the mystic arts for that one. */
	static boolean isReady(Player player, AbilityId id) {
		return HeroPowers.has(player, MysticAbilities.PATH)
				&& HeroPowers.progress(player).level(MysticAbilities.PATH) >= (id.equals(REWIND) ? BookRules.REWIND_LEVEL : BookRules.LOOP_LEVEL);
	}

	private static boolean may(Player player, AbilityId id) {
		return HeroPowers.rank(player, id.path()) > 0;
	}

	// ------------------------------------------------------------------------------------------------ a few seconds back

	private static Moment moment(ServerPlayer player) {
		return new Moment(player.level().getServer().getTickCount(), player.level().dimension(), player.position(), player.getYRot(), player.getXRot(), player.getHealth());
	}

	private static void remember(ServerPlayer player) {
		if (!may(player, REWIND) || !Stories.takesPart(player)) {
			TRAILS.remove(player);
			return;
		}
		Deque<Moment> trail = TRAILS.computeIfAbsent(player, p -> new ArrayDeque<>());
		Moment now = moment(player);
		if (!trail.isEmpty() && !trail.getLast().world().equals(now.world())) trail.clear();
		trail.addLast(now);
		while (now.time() - trail.getFirst().time() > BookRules.BACK) trail.removeFirst();
	}

	/** Whether one still fits there: something may have been built since. */
	private static boolean isFree(ServerPlayer player, Moment then) {
		return then.world().equals(player.level().dimension()) && player.level().noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(then.at()).deflate(0.05));
	}

	private static void goBack(ServerPlayer player, Moment then) {
		ServerLevel level = player.level();
		glow(level, player.position());
		player.stopRiding();
		if (player.isFallFlying()) player.stopFallFlying();
		player.teleportTo(level, then.at().x, then.at().y, then.at().z, Set.of(), then.yaw(), then.pitch(), true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		FallGuard.protect(player, 20);
		player.setHealth(BookRules.health(then.health(), player.getMaxHealth()));
		glow(level, then.at());
	}

	private static void glow(ServerLevel level, Vec3 at) {
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, at.x, at.y + 1, at.z, 24, 0.3, 0.7, 0.3, 0.15);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 1.6f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.5f, 1.9f);
	}

	private static final class Rewind extends PlayerAbility {
		Rewind() {
			super(REWIND, MysticAbilities.PATH, new AbilityCost(ResourceType.MYSTIC_MANA, BookRules.REWIND_MANA, 0f, BookRules.REWIND_REST));
		}

		@Override
		protected boolean canUse(Player player) {
			return may(player, REWIND);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Deque<Moment> trail = TRAILS.get(player);
			long now = level.getServer().getTickCount();
			Moment then = trail == null ? null : trail.stream().filter(m -> now - m.time() >= 20 && isFree(player, m)).findFirst().orElse(null);
			if (then == null || LOOPS.containsKey(player.getUUID())) {
				player.sendOverlayMessage(Component.translatable(then == null ? "message.mcu.book_nothing" : "message.mcu.book_in_loop"));
				return false;
			}
			for (Moment one : List.copyOf(trail)) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, one.at().x, one.at().y + 1, one.at().z, 2, 0.15, 0.4, 0.15, 0);
			goBack(player, then);
			trail.clear();
			return true;
		}
	}

	// ------------------------------------------------------------------------------------------------ the same seconds again

	private static void end(ServerPlayer player) {
		LOOPS.remove(player.getUUID());
		player.removeAttached(DormammuModule.SHORT_LOOP);
		player.sendOverlayMessage(Component.translatable("message.mcu.book_loop_over"));
	}

	private static void goOn(ServerPlayer player, Start start) {
		if (!Stories.takesPart(player) || !start.moment().world().equals(player.level().dimension())) {
			end(player);
			return;
		}
		long into = player.level().getServer().getTickCount() - start.since();
		if (BookRules.turns(into) && isFree(player, start.moment())) goBack(player, start.moment());
		if (BookRules.isOver(into)) end(player);
	}

	private static final class Loop extends PlayerAbility {
		Loop() {
			super(LOOP, MysticAbilities.PATH, new AbilityCost(ResourceType.MYSTIC_MANA, BookRules.LOOP_MANA, 0f, BookRules.LOOP_REST));
		}

		@Override
		protected boolean canUse(Player player) {
			return may(player, LOOP);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (LOOPS.containsKey(player.getUUID())) return false;
			LOOPS.put(player.getUUID(), new Start(moment(player), level.getServer().getTickCount()));
			player.setAttached(DormammuModule.SHORT_LOOP, new ShortLoop(player.getX(), player.getY(), player.getZ(), level.getGameTime()));
			glow(level, player.position());
			player.sendOverlayMessage(Component.translatable("message.mcu.book_loop", BookRules.TURNS, BookRules.TURN / 20));
			return true;
		}
	}
}
