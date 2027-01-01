package com.mcumod.phases.cosmic;

import com.mcumod.McuMod;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.item.ItemHints;
import com.mcumod.core.progression.HeroPowers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** An engine as fast as light, on its stand. Started without a ship around it, it bursts: whoever stands close and lives keeps the light of it. No block is broken. */
public final class LightEngineBlock extends Block {

	/** Seconds since it was started; 0 as long as nobody did. */
	public static final IntegerProperty HEAT = IntegerProperty.create("heat", 0, CosmicRules.SECONDS);
	public static final Block ENGINE = register();

	private LightEngineBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(HEAT, 0));
	}

	private static Block register() {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, McuMod.id("light_engine"));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, new LightEngineBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4f, 1200f).requiresCorrectToolForDrops()
				.sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 5 + s.getValue(HEAT) * 10 / CosmicRules.SECONDS).setId(key)));
		ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, key.identifier());
		Registry.register(BuiltInRegistries.ITEM, item, new BlockItem(block, ItemHints.hint(new Item.Properties().rarity(Rarity.EPIC).fireResistant(), "light_engine").setId(item).useBlockDescriptionPrefix()));
		return block;
	}

	static void bootstrap() {
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(HEAT);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (state.getValue(HEAT) > 0) return InteractionResult.PASS;
		if (!(level instanceof ServerLevel here)) return InteractionResult.SUCCESS;
		here.setBlockAndUpdate(pos, state.setValue(HEAT, 1));
		here.scheduleTick(pos, this, 20);
		pulse(here, pos, 1);
		for (ServerPlayer one : here.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(CosmicRules.THROWS))) one.sendSystemMessage(Component.translatable("message.mcu.cosmic.started"));
		return InteractionResult.SUCCESS;
	}

	private static void pulse(ServerLevel level, BlockPos pos, int heat) {
		Vec3 middle = Vec3.atCenterOf(pos);
		CosmicFx.show(level, CosmicFx.Kind.PULSE, null, middle, middle, heat / (double) CosmicRules.SECONDS);
		level.playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 1.6f, 0.5f + 0.25f * heat);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int heat = state.getValue(HEAT);
		if (heat == 0) return;
		if (heat < CosmicRules.SECONDS) {
			level.setBlockAndUpdate(pos, state.setValue(HEAT, heat + 1));
			level.scheduleTick(pos, this, 20);
			pulse(level, pos, heat + 1);
			return;
		}
		level.removeBlock(pos, false);
		burst(level, Vec3.atCenterOf(pos));
	}

	private static void burst(ServerLevel level, Vec3 at) {
		CosmicFx.show(level, CosmicFx.Kind.BURST, null, at, at, CosmicRules.THROWS);
		level.playSound(null, BlockPos.containing(at), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2f, 0.7f);
		for (LivingEntity one : List.copyOf(level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, 2 * CosmicRules.THROWS, 2 * CosmicRules.THROWS, 2 * CosmicRules.THROWS), LivingEntity::isAlive))) {
			double away = one.getBoundingBox().getCenter().distanceTo(at);
			if (one.isSpectator() || away > CosmicRules.THROWS) continue;
			boolean close = CosmicRules.isStruck(away);
			Combat.burn(one, level, level.damageSources().magic(), close ? CosmicRules.BLOWS : CosmicRules.SCORCHES);
			Combat.knock(one, one.position().subtract(at), close ? 0.8 : 1.2, 0.5);
			if (close && one instanceof ServerPlayer player && player.isAlive()) kindle(player);
		}
	}

	private static void kindle(ServerPlayer player) {
		if (HeroPowers.has(player, CosmicPath.PATH)) {
			CosmicPath.gain(player, CosmicRules.FULL);
			return;
		}
		if (HeroPowers.refuses(player, CosmicPath.PATH)) {
			player.sendSystemMessage(Component.translatable("message.mcu.cosmic.refused"));
			return;
		}
		HeroPowers.grantPath(player, CosmicPath.PATH);
		CosmicPath.update(player);
		CosmicPath.gain(player, CosmicRules.FULL);
		player.sendSystemMessage(Component.translatable("message.mcu.cosmic.awake"));
		var advancement = player.level().getServer().getAdvancements().get(McuMod.id("cosmic"));
		if (advancement != null) player.getAdvancements().award(advancement, "done");
	}
}
