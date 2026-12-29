package com.mcumod.compat.create;

import com.mcumod.McuMod;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.phases.stark.ArcGeneratorBlock;
import com.mcumod.phases.stark.CrouchClick;
import com.mcumod.phases.stark.jarvis.Probes;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** The Arc Motor. Only loaded along with Create: nothing outside of this package may mention these classes. */
public final class ArcMotor {

	/**
	 * @param force  for each turn a minute, in the units of Create (a large water wheel gives 128, a steam engine 1024)
	 * @param speed  turns a minute, at most
	 * @param ingot  ticks an ingot of palladium lasts, 0 when it needs none
	 */
	record Output(int force, int speed, int ingot) {
	}

	/** Null without a reactor. */
	static Output of(ArcReactor reactor) {
		return reactor == null ? null : switch (reactor) {
			case PALLADIUM -> new Output(128, 64, 20 * 60 * 10);
			case REFINED -> new Output(512, 128, 20 * 60 * 20);
			case NEW_ELEMENT -> new Output(1024, 256, 0);
			case NANOTECH -> new Output(4096, 256, 0);
		};
	}

	private static final ResourceKey<Block> KEY = ResourceKey.create(Registries.BLOCK, McuMod.id("arc_motor"));
	public static final Block BLOCK = Registry.register(BuiltInRegistries.BLOCK, KEY, new ArcMotorBlock(BlockBehaviour.Properties.of().setId(KEY).mapColor(MapColor.METAL)
			.strength(3.5f, 8f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> s.getValue(ArcMotorBlock.LIT) ? 11 : 0)));
	public static final BlockEntityType<ArcMotorBlockEntity> ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, McuMod.id("arc_motor"),
			FabricBlockEntityTypeBuilder.create(ArcMotorBlockEntity::new, BLOCK).build());

	/** What a sensor calls it, and the turns a minute it makes. */
	static final Identifier KIND = McuMod.id("arc_motor"), SPEED = McuMod.id("speed");

	private ArcMotor() {
	}

	public static void register() {
		CrouchClick.register(BLOCK, ArcGeneratorBlock::takes);
		Probes.register((level, pos, state, entity, side) -> entity instanceof ArcMotorBlockEntity motor ? motor.read() : null);
		ShaftProbe.register();
		RelayLink.register();
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, McuMod.id("arc_motor"));
		Item item = Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(BLOCK, new Item.Properties().setId(key).useBlockDescriptionPrefix()));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(out -> out.accept(new ItemStack(item), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
	}
}
