package com.mcumod.phases.dormammu;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.dormammu.LoopRules.Beat;
import com.mcumod.phases.dormammu.LoopRules.Phase;
import com.mcumod.phases.dormammu.dark.DarkDimension;
import com.mcumod.phases.dormammu.dark.DarkPlan;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.story.Stories;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * Dormammu, and the loop that holds him. He is no creature: nothing reaches him, he is only what the level says he does, worked out
 * from {@link LoopRules}. Whoever dies brings everybody back to the start, as they were: health, gauges, place. What they carry and
 * wear is never read nor written, so nothing can be lost nor doubled. Being there is all it takes to be part of it; whoever leaves,
 * by whatever way, simply is not any more.
 */
public final class TimeLoop {

	/** What the missions call his word. */
	public static final String BARGAIN = "mcu:dormammu";
	public static final ResourceKey<DamageType> POWER = ResourceKey.create(Registries.DAMAGE_TYPE, McuMod.id("dark_power"));
	/** Nobody there for that long, and he forgets; at once when he had gone. */
	private static final int FORGETS = 6000, CALM = 60;
	private static final int GREEN = 0x5BE07A, VIOLET = 0xB06CFF;

	private static TimeLoop now;

	private final ServerLevel level;
	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("event.mcu.dormammu"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
	/** What each of them had when the loop began: only ever given back up to there. */
	private final Map<UUID, ResourcePool> gauges = new HashMap<>();
	private final Map<Integer, Set<UUID>> struck = new HashMap<>();
	private final List<Beat> script;
	private final long seed;
	private Phase phase;
	private int clock, loops, weary, touched, empty, terms;
	private boolean fell, asleep;

	private TimeLoop(ServerLevel level, long seed) {
		this.level = level;
		this.seed = seed;
		script = LoopRules.script(seed);
		phase = Phase.WAKING;
	}

	private TimeLoop(ServerLevel level, LoopState state) {
		this(level, state.seed());
		phase = state.phase();
		clock = state.clock();
		loops = state.loops();
		weary = state.weary();
		touched = state.touched();
		empty = state.empty();
		asleep = true;
		show();
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> now = null);
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (!DarkDimension.isDark(level)) return;
			if (now != null && now.level != level) now = null;
			if (now == null && level.hasAttached(DormammuModule.LOOP)) now = new TimeLoop(level, level.getAttached(DormammuModule.LOOP));
			if (now != null) now.tick();
			else if (level.getDifficulty() != Difficulty.PEACEFUL && level.players().stream().anyMatch(Stories::takesPart)) begin(level);
		});
		// Between two loops, and when he is gone, nothing hurts there.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer player) || !DarkDimension.isDark(player.level())
				|| source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || now != null && now.phase == Phase.LOOP && now.clock > CALM);
	}

	private static void begin(ServerLevel level) {
		now = new TimeLoop(level, level.getRandom().nextLong());
		now.show();
		now.save();
		now.tell("alert.mcu.dormammu", Alert.HOSTILE, SoundEvents.WITHER_SPAWN, 150);
	}

	/** For the scenes and for operators: the one that goes on, as it is saved. Null when nobody woke him. */
	public static LoopState state(ServerLevel dark) {
		return now == null ? dark.getAttached(DormammuModule.LOOP) : now.saved();
	}

	/** For the scenes: straight to that tick of the loop. */
	public static void hasten(int clock, int weary, int loops) {
		if (now == null) return;
		now.phase = Phase.LOOP;
		now.clock = clock;
		now.weary = weary;
		now.loops = loops;
		now.struck.clear();
		now.show();
		now.save();
	}

	// ------------------------------------------------------------------------------------------------ as time goes

	private List<ServerPlayer> here() {
		return level.players().stream().filter(Stories::takesPart).toList();
	}

	private LoopState saved() {
		return new LoopState(phase, clock, seed, loops, weary, touched, empty);
	}

	private void save() {
		level.setAttached(DormammuModule.LOOP, saved());
	}

	private void show() {
		level.setAttached(DormammuModule.LOOP_VIEW, new LoopView(phase, level.getGameTime() - clock, seed, loops, weary, touched));
		bar.setProgress(1 - weary / (float) LoopRules.WEARY);
		bar.setName(loops == 0 ? Component.translatable("event.mcu.dormammu") : Component.translatable("event.mcu.dormammu_loop", loops + 1));
	}

	private void forget() {
		bar.removeAllPlayers();
		level.removeAttached(DormammuModule.LOOP);
		level.removeAttached(DormammuModule.LOOP_VIEW);
		now = null;
	}

	private void tick() {
		List<ServerPlayer> here = here();
		for (ServerPlayer player : new ArrayList<>(bar.getPlayers())) if (phase == Phase.GONE || player.level() != level) bar.removePlayer(player);
		if (here.isEmpty()) {
			empty++;
			if (empty > (phase == Phase.GONE ? 40 : FORGETS)) forget();
			else if (empty % 20 == 0) save();
			return;
		}
		if (level.getDifficulty() == Difficulty.PEACEFUL && phase != Phase.GONE) {
			tell("alert.mcu.dormammu_peace", Alert.NEWS, SoundEvents.BEACON_DEACTIVATE, 100);
			here.forEach(player -> player.removeAttached(DormammuModule.SHARD));
			forget();
			return;
		}
		if (asleep || empty > 0) {
			// Somebody is back after a restart, or after everybody had left: the loop starts again, and counts for nothing.
			asleep = false;
			empty = 0;
			if (phase == Phase.LOOP) goBack(here);
			show();
		}
		if (phase != Phase.GONE) for (ServerPlayer player : level.players()) bar.addPlayer(player);
		if (phase != Phase.GONE) for (ServerPlayer player : here) lend(player);
		clock++;
		switch (phase) {
			case WAKING -> wake(here);
			case LOOP -> loop(here);
			case REWIND -> {
				if (clock >= phase.lasts()) start(here);
			}
			case BARGAIN -> bargain(here);
			case GONE -> {
				if (clock % 100 == 40) here.forEach(player -> player.sendOverlayMessage(Component.translatable("message.mcu.dormammu_gone")));
			}
		}
		if (now == this && level.getGameTime() % 20 == 0) save();
	}

	private void next(Phase to) {
		phase = to;
		clock = 0;
		show();
		save();
	}

	private void wake(List<ServerPlayer> here) {
		if (clock == 70) for (ServerPlayer player : here) {
			String key = "alert.mcu.eye_" + (hasEye(player) ? "opens" : "shard");
			Alerts.send(player, new Alert(Component.translatable(key), Component.translatable(key + ".text"), GREEN, SoundEvents.AMETHYST_BLOCK_CHIME, 120));
		}
		if (clock >= phase.lasts()) start(here);
	}

	/** The loop begins: this is where everything comes back to. */
	private void start(List<ServerPlayer> here) {
		struck.clear();
		touched = 0;
		fell = false;
		gauges.clear();
		for (ServerPlayer player : here) gauges.put(player.getUUID(), player.getAttachedOrCreate(McuAttachments.RESOURCES));
		next(Phase.LOOP);
	}

	private void loop(List<ServerPlayer> here) {
		for (ServerPlayer player : here) if (!gauges.containsKey(player.getUUID())) gauges.put(player.getUUID(), player.getAttachedOrCreate(McuAttachments.RESOURCES));
		for (int i = 0; i < script.size(); i++) {
			Beat beat = script.get(i);
			if (!beat.isBurning(clock)) continue;
			Set<UUID> already = struck.computeIfAbsent(i, n -> new HashSet<>());
			for (ServerPlayer player : here) {
				if (player.isCreative() || already.contains(player.getUUID())) continue;
				if (!beat.hits(clock, player.getX() - 0.5, player.getY() - DarkPlan.FLOOR, player.getZ() - 0.5)) continue;
				already.add(player.getUUID());
				player.damageCooldownTime = 0;
				player.hurtServer(level, level.damageSources().source(POWER), LoopRules.blow(player.getMaxHealth()));
			}
		}
		for (int i = 0; i < LoopRules.NODES; i++) {
			if ((touched >> i & 1) != 0 || !LoopRules.isShown(i, clock)) continue;
			for (ServerPlayer player : here) {
				if (!LoopRules.touches(seed, i, player.getX() - 0.5, player.getY() - DarkPlan.FLOOR, player.getZ() - 0.5)) continue;
				cut(i, player);
				break;
			}
		}
		if (phase != Phase.LOOP) return;
		if (fell || clock >= LoopRules.LENGTH) turn(here);
	}

	/** One of the nodes that tie him to the world gives way. */
	private void cut(int node, ServerPlayer by) {
		touched |= 1 << node;
		weary = Math.min(LoopRules.WEARY, weary + LoopRules.nodeTires());
		double[] at = LoopRules.node(seed, node);
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, at[0] + 0.5, DarkPlan.FLOOR + LoopRules.NODE_HIGH, at[1] + 0.5, 40, 0.4, 0.6, 0.4, 0.3);
		level.playSound(null, at[0], DarkPlan.FLOOR, at[1], SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 2f, 0.7f);
		level.playSound(null, at[0], DarkPlan.FLOOR, at[1], SoundEvents.WARDEN_HURT, SoundSource.HOSTILE, 3f, 0.5f);
		for (ServerPlayer player : here()) player.sendOverlayMessage(Component.translatable("message.mcu.node_cut", Integer.bitCount(touched), LoopRules.NODES));
		show();
		if (LoopRules.gives(weary, loops)) offer(here());
	}

	/** Somebody died, or everything was swallowed: back to the start, and he feels it. */
	private void turn(List<ServerPlayer> here) {
		boolean held = !fell;
		weary = Math.min(LoopRules.WEARY, weary + LoopRules.loopTires(clock));
		loops++;
		if (LoopRules.gives(weary, loops)) {
			goBack(here);
			offer(here);
			return;
		}
		goBack(here);
		if (loops == 1) tell(held ? "alert.mcu.loop_held" : "alert.mcu.loop_first", GREEN, SoundEvents.BELL_RESONATE, 130);
		else for (ServerPlayer player : here) player.sendOverlayMessage(Component.translatable("message.mcu.loop_again", loops + 1));
		if (loops <= 5) for (ServerPlayer player : here) Stories.hear(player, name(), "story.mcu.dormammu.loop_" + loops);
	}

	private void goBack(List<ServerPlayer> here) {
		fell = false;
		for (ServerPlayer player : here) restore(player);
		sound(SoundEvents.BELL_RESONATE, 1f, 1.7f);
		sound(SoundEvents.PORTAL_TRIGGER, 0.5f, 1.6f);
		next(Phase.REWIND);
	}

	/** Alive, whole, and where the loop starts. */
	private void restore(ServerPlayer player) {
		DarkDimension.place(player, level, DarkDimension.start(level, player));
		DarkDimension.heal(player);
		ResourcePool had = gauges.get(player.getUUID()), has = player.getAttachedOrCreate(McuAttachments.RESOURCES), pool = has;
		if (had == null) return;
		for (ResourceType type : ResourceType.all()) {
			// Heat and the like fill up: less of them is what one had.
			boolean fills = type.regenPerTick() < 0;
			if (fills ? pool.get(type) > had.get(type) : pool.get(type) < had.get(type)) pool = pool.with(type, had.get(type));
		}
		if (pool != has) player.setAttached(McuAttachments.RESOURCES, pool);
	}

	private void offer(List<ServerPlayer> here) {
		for (ServerPlayer player : here) DarkDimension.heal(player);
		terms = 0;
		next(Phase.BARGAIN);
		tell("alert.mcu.dormammu_yields", GREEN, SoundEvents.WARDEN_ROAR, 150);
	}

	private void bargain(List<ServerPlayer> here) {
		boolean there = here.stream().anyMatch(player -> Math.hypot(player.getX() - 0.5, player.getZ() - 0.5) < LoopRules.CIRCLE && Math.abs(player.getY() - DarkPlan.FLOOR) < 3);
		terms = there ? terms + 1 : Math.max(0, terms - 1);
		if (there && terms == 5) for (ServerPlayer player : here) Stories.hear(player, Component.translatable("event.mcu.dormammu_you"), "story.mcu.dormammu.terms");
		if (!there && clock % 60 == 0) for (ServerPlayer player : here) player.sendOverlayMessage(Component.translatable("message.mcu.dormammu_circle"));
		if (terms < LoopRules.TERMS) return;
		for (ServerPlayer player : here) {
			player.removeAttached(DormammuModule.SHARD);
			Stories.hear(player, name(), "story.mcu.dormammu.word");
			Stories.used(player, BARGAIN);
			reward(player);
		}
		next(Phase.GONE);
		tell("alert.mcu.dormammu_leaves", Alert.NEWS, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 140);
	}

	/** The book, once for each of them; whoever has had it finds what the dark leaves behind. */
	private void reward(ServerPlayer player) {
		player.giveExperiencePoints(900);
		if (Stories.giveOnce(player, BARGAIN)) {
			DormammuItems.give(player, new ItemStack(DormammuItems.BOOK));
			return;
		}
		var table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, McuMod.id("events/dormammu")));
		for (ItemStack stack : table.getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, player.position()).create(LootContextParamSets.CHEST))) {
			DormammuItems.give(player, stack);
		}
	}

	// ------------------------------------------------------------------------------------------------ who is there

	/** Somebody would have died, or fell off: nobody does, there. */
	public static void fell(ServerPlayer player) {
		if (now != null && now.phase == Phase.LOOP && Stories.takesPart(player)) {
			now.fell = true;
			// Out of harm until the end of the tick, when everybody goes back together.
			player.resetFallDistance();
			player.setDeltaMovement(Vec3.ZERO);
			if (player.getY() < DarkPlan.LOST) DarkDimension.place(player, player.level(), DarkDimension.start(player.level(), player));
			return;
		}
		DarkDimension.place(player, player.level(), DarkDimension.start(player.level(), player));
		DarkDimension.heal(player);
	}

	private static boolean hasEye(ServerPlayer player) {
		return MysticAbilities.carries(player, Phase2Items.EYE_OF_AGAMOTTO);
	}

	/** Whoever has no Eye is lent a shard of it: something that follows them there, never an object. */
	private void lend(ServerPlayer player) {
		boolean needs = !hasEye(player), has = player.hasAttached(DormammuModule.SHARD);
		if (needs && !has) player.setAttached(DormammuModule.SHARD, true);
		else if (!needs && has) player.removeAttached(DormammuModule.SHARD);
	}

	private static Component name() {
		return Component.translatable("event.mcu.dormammu").withStyle(style -> style.withColor(VIOLET));
	}

	private void tell(String key, int colour, SoundEvent sound, int ticks) {
		Alert alert = new Alert(Component.translatable(key), Component.translatable(key + ".text"), colour, sound, ticks);
		for (ServerPlayer player : here()) Alerts.send(player, alert);
	}

	private void sound(SoundEvent sound, float volume, float pitch) {
		level.playSound(null, 0.5, DarkPlan.FLOOR + 2, 0.5, sound, SoundSource.HOSTILE, volume * 4, pitch);
	}
}
