package com.mcumod.core.world;

import com.mcumod.McuMod;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.IntStream;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.storage.TagValueInput;

/** What a {@link Sketch} asks for once its blocks are there. Done once, with the chunk: nothing of it comes back afterwards. */
public final class Touches {

	private Touches() {
	}

	/** The barrel or the chest there is filled from {@code data/mcu/loot_table/chests/<table>.json} when first opened. */
	public static Sketch.Touch loot(String table) {
		return (level, pos, turn) -> RandomizableContainer.setBlockEntityLootTable(level, RandomSource.create(Place.seed(level.getSeed(), pos.getX(), pos.getZ()) + pos.getY()), pos,
				ResourceKey.create(Registries.LOOT_TABLE, McuMod.id("chests/" + table)));
	}

	/** On the lectern there, drawn with its book: see {@link #written}. */
	public static Sketch.Touch book(String name, String author, int pages) {
		return (level, pos, turn) -> {
			if (level.getBlockEntity(pos) instanceof LecternBlockEntity lectern) lectern.setBook(written(name, author, pages));
		};
	}

	/** {@code book.mcu.<name>} is its title, then {@code .0}, {@code .1} and so on its pages: read in the language of whoever opens it. */
	public static ItemStack written(String name, String author, int pages) {
		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		List<Filterable<Component>> text = IntStream.range(0, pages).mapToObj(i -> Filterable.<Component>passThrough(Component.translatable("book.mcu." + name + "." + i))).toList();
		// A title is the same in every language: this one has none, and the item is called by its own name.
		book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(""), author, 0, text, true));
		book.set(DataComponents.ITEM_NAME, Component.translatable("book.mcu." + name));
		return book;
	}

	/** Four lines, {@code sign.mcu.<name>.0} to {@code .3}, that nobody writes over. */
	public static Sketch.Touch sign(String name, DyeColor colour, boolean glows) {
		return (level, pos, turn) -> {
			if (!(level.getBlockEntity(pos) instanceof SignBlockEntity sign)) return;
			List<Component> lines = IntStream.range(0, SignText.LINES).mapToObj(i -> (Component) Component.translatable("sign.mcu." + name + "." + i)).toList();
			// As if read from a save: a sign that is told anything else speaks to its world, and it has none yet while its chunk is made.
			CompoundTag tag = new CompoundTag();
			tag.store("front_text", SignText.CODEC, level.registryAccess().createSerializationContext(NbtOps.INSTANCE), new SignText(lines, lines, colour, glows));
			tag.putBoolean("is_waxed", true);
			sign.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
		};
	}

	/** Somebody who stands there, saved with the chunk like anybody else. */
	public static <T extends Mob> Sketch.Touch somebody(Function<ServerLevel, T> made, Consumer<T> told) {
		return (level, pos, turn) -> {
			T one = made.apply(level.getLevel());
			float yaw = RandomSource.create(pos.asLong()).nextFloat() * 360;
			one.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
			one.setYHeadRot(yaw);
			one.setYBodyRot(yaw);
			one.setPersistenceRequired();
			told.accept(one);
			level.addFreshEntity(one);
		};
	}
}
