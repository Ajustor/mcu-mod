package com.mcumod.phases.phase2.synth;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase1.Phase1SuitRules;
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.ultron.entity.UltronDrone;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** A life of metal: it runs on energy, food does nothing for it, and it is mended rather than healed. */
public final class SynthLife {

	public static final ResourceType ENERGY = ResourceType.register(new ResourceType("synthetic_energy", 100f, 0f, true, false));
	private static final Identifier FISTS = McuMod.id("ultron_fists");
	/** Enough to run, not enough to heal by itself. */
	private static final int NEITHER_HUNGRY_NOR_FED = 17;
	private static final double FEARED = 10;
	/** Who was soothed, until which tick of the game. */
	private static final Map<Mob, Long> CALM = new WeakHashMap<>();

	private SynthLife() {
	}

	public static void start() {
		SynthBodies.register();
		UseItemCallback.EVENT.register((player, level, hand) -> use(player, level, hand));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (!(entity instanceof ServerPlayer player) || !SyntheticBody.is(player) || !source.is(DamageTypeTags.IS_LIGHTNING) || !player.isAlive()) return;
			charge(player, ENERGY.max());
			player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SynthRules.STUNNED, 3));
			player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, SynthRules.STUNNED, 1));
			player.sendOverlayMessage(Component.translatable("message.mcu.synth_lightning"));
		});
	}

	// ------------------------------------------------------------------------------------------------ energy

	private static void charge(ServerPlayer player, float much) {
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		player.setAttached(McuAttachments.RESOURCES, pool.add(ENERGY, much));
	}

	/** They are in another body from now on: as full as can be. */
	static void begin(ServerPlayer player) {
		player.setAttached(McuAttachments.RESOURCES, player.getAttachedOrCreate(McuAttachments.RESOURCES).setEnabled(ENERGY, true).with(ENERGY, ENERGY.max()));
		player.level().updateSleepingPlayerList(); // one fewer for the night to wait for
	}

	/** Theirs again: nothing of the machine is left on them. */
	static void end(ServerPlayer player) {
		player.setAttached(McuAttachments.RESOURCES, player.getAttachedOrCreate(McuAttachments.RESOURCES).setEnabled(ENERGY, false));
		player.removeEffect(MobEffects.NIGHT_VISION);
		player.level().updateSleepingPlayerList();
		HeroStats.set(player, Attributes.ATTACK_DAMAGE, FISTS, false, 0, Operation.ADD_VALUE);
	}

	static boolean isInTheSun(ServerPlayer player) {
		ServerLevel level = player.level();
		return level.isBrightOutside() && !level.isRaining() && level.canSeeSky(BlockPos.containing(player.getEyePosition()));
	}

	private static boolean hasReactor(ServerPlayer player) {
		return Phase1Items.reactors().stream().anyMatch(reactor -> player.getInventory().countItem(reactor) > 0);
	}

	/** Every {@link Phase1SuitRules#PERIOD} ticks, in a synthetic body only. */
	static void update(ServerPlayer player) {
		ServerLevel level = player.level();
		float seconds = Phase1SuitRules.PERIOD / 20f;
		SynthPaths.keep(player);
		player.getFoodData().setFoodLevel(NEITHER_HUNGRY_NOR_FED);
		player.getFoodData().setSaturation(0);
		if (!player.getAttachedOrCreate(McuAttachments.RESOURCES).isEnabled(ENERGY)) begin(player); // from before there was any
		boolean vision = SyntheticBody.of(player) == SyntheticBody.VISION;
		float gain = vision ? SynthRules.vision(isInTheSun(player), VisionStone.has(player), HeroPowers.rank(player, SynthPaths.LIGHT)) : SynthRules.ultron(hasReactor(player)) + SynthRules.infinite(Infinite.isCut(player) ? 0 : Integer.bitCount(Infinite.stones(player).set()));
		float mend = vision ? 0.25f * HeroPowers.rank(player, SynthPaths.VISION_MENDS) : 0;
		if (isByACradle(player)) {
			gain += SynthRules.CRADLE_FEEDS;
			mend += SynthRules.CRADLE_MENDS;
		}
		charge(player, gain * seconds);
		if (mend > 0 && player.getHealth() < player.getMaxHealth()) player.heal(mend * seconds);
		player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, true, false, false));
		HeroStats.set(player, Attributes.ATTACK_DAMAGE, FISTS, HeroPowers.rank(player, SynthPaths.FISTS) > 0, 2 * HeroPowers.rank(player, SynthPaths.FISTS), Operation.ADD_VALUE);
		if (player.getHealth() < player.getMaxHealth() / 2 && Disguise.of(player) == null) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.1, player.getZ(), 5, 0.25, 0.4, 0.25, 0.15);
		}
	}

	private static boolean isByACradle(ServerPlayer player) {
		for (BlockPos pos : BlockPos.betweenClosed(player.getBoundingBox().inflate(1.5, 1, 1.5))) {
			if (player.level().isLoaded(pos) && player.level().getBlockState(pos).getBlock() instanceof CradleBlock) return true;
		}
		return false;
	}

	// ------------------------------------------------------------------------------------------------ metal

	private static SynthRules.Metal metal(ItemStack stack) {
		return stack.is(Items.IRON_INGOT) ? SynthRules.Metal.IRON : stack.is(Phase1Items.TITANIUM_INGOT) ? SynthRules.Metal.TITANIUM
				: stack.is(Phase1Items.VIBRANIUM_INGOT) ? SynthRules.Metal.VIBRANIUM : null;
	}

	/** Metal mends the body; Ultron drinks redstone. */
	private static InteractionResult use(Player player, Level level, InteractionHand hand) {
		if (!SyntheticBody.is(player) || player.isSpectator()) return InteractionResult.PASS;
		ItemStack held = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(held)) return InteractionResult.PASS;
		SynthRules.Metal metal = metal(held);
		boolean drinks = SyntheticBody.isUltron(player) && held.is(Items.REDSTONE);
		if (metal == null && !drinks || metal != null && player.getHealth() >= player.getMaxHealth()) return InteractionResult.PASS;
		if (drinks && player.getAttachedOrElse(McuAttachments.RESOURCES, ResourcePool.createDefault()).ratio(ENERGY) >= 1) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		player.getCooldowns().addCooldown(held, SynthRules.BETWEEN);
		held.consume(1, player);
		if (drinks) charge(server, SynthRules.REDSTONE);
		else server.heal(SynthRules.mends(metal, HeroPowers.rank(server, SynthPaths.ULTRON_MENDS)));
		level.playSound(null, player.blockPosition(), drinks ? SoundEvents.REDSTONE_TORCH_BURNOUT : SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 0.7f, 1.3f);
		return InteractionResult.SUCCESS_SERVER;
	}

	// ------------------------------------------------------------------------------------------------ what the others make of it

	static void calm(Mob mob, int ticks) {
		CALM.put(mob, mob.level().getGameTime() + ticks);
		mob.setTarget(null);
		mob.getNavigation().stop();
	}

	/** Golems take them for one of their own, Ultron's sentinels their master for himself; unless they strike first. And who was soothed goes for nobody. */
	public static boolean mayAttack(Mob mob, LivingEntity target) {
		Long until = CALM.get(mob);
		if (until != null) {
			if (mob.level().getGameTime() < until) return false;
			CALM.remove(mob);
		}
		if (!(target instanceof Player player) || !SyntheticBody.is(player) || mob.getLastHurtByMob() == target) return true;
		return !(mob instanceof IronGolem) && !(mob instanceof UltronDrone && SyntheticBody.isUltron(player));
	}

	/** To villagers he is worse than a zombie. */
	public static boolean frightens(LivingEntity one, LivingEntity villager) {
		return one instanceof Player player && SyntheticBody.isUltron(player) && !player.isSpectator() && player.distanceToSqr(villager) < FEARED * FEARED;
	}
}
