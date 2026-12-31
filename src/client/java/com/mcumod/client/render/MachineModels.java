package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.suit.PlateSequence.Plate;
import com.mcumod.core.suit.PlatformRig.Load;
import com.mcumod.core.suit.SuitFilm;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.stark.SuitReactor;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.SimpleUnbakedExtraModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/** The models of a machine that puts suits on, which are no blocks: read with the others, then drawn where its rig says, and the suit it holds with them. */
final class MachineModels {

	private static final RenderType METAL = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);

	private final Map<String, ExtraModelKey<BlockStateModel>> models = new HashMap<>();
	private final String folder;

	/** @param folder of its models, among those of the blocks */
	MachineModels(String folder) {
		this.folder = folder;
	}

	/** While the game starts. */
	void register(Set<String> names) {
		for (String name : names) models.put(name, ExtraModelKey.create(() -> "mcu:" + folder + "/" + name));
		ModelLoadingPlugin.register(plugin -> models.forEach((name, key) -> plugin.addModel(key, SimpleUnbakedExtraModel.blockStateModel(McuMod.id("block/" + folder + "/" + name)))));
	}

	private List<BlockStateModelPart> parts(String name) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		BlockStateModel model = Minecraft.getInstance().getModelManager().getModel(models.get(name));
		if (model != null) model.collectParts(RandomSource.create(0), parts);
		return parts;
	}

	Drawing drawing(SuitFilm film) {
		return new Drawing(film);
	}

	/** Kept by a renderer: new ones are made when the resources are read again. */
	final class Drawing {

		private final SuitFilm film;
		/** One of each suit. */
		private final Map<String, PlatformPlates> suits = new HashMap<>();
		private final Map<String, List<BlockStateModelPart>> parts = new HashMap<>();

		private Drawing(SuitFilm film) {
			this.film = film;
		}

		void metal(String model, Matrix4f at, int light, PoseStack pose, SubmitNodeCollector collector) {
			pose.pushPose();
			pose.mulPose(at);
			collector.submitBlockModel(pose, METAL, parts.computeIfAbsent(model, MachineModels.this::parts), BlockModelRenderState.EMPTY_TINTS, light, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}

		/**
		 * @param rack    of each piece, {@link ItemStack#EMPTY} without it
		 * @param lamps   how bright those of the suit are
		 * @param ownEyes seen by whoever puts it on
		 */
		void suits(ItemStack[] rack, float t, float lamps, boolean ownEyes, int light, PoseStack pose, SubmitNodeCollector collector) {
			// One may hang the boots of one suit under the legs of another.
			Map<String, Set<SuitPiece>> all = new HashMap<>();
			for (SuitPiece piece : SuitPiece.values()) {
				if (rack[piece.ordinal()].getItem() instanceof MarkSuitPieceItem one) all.computeIfAbsent(one.suit().id(), id -> EnumSet.noneOf(SuitPiece.class)).add(piece);
			}
			int lit = Math.round(255 * Mth.clamp(lamps, 0f, 1f)) << 24 | 0xFFFFFF;
			all.forEach((id, pieces) -> {
				ArcReactor reactor = pieces.contains(SuitPiece.CHEST) ? SuitReactor.get(rack[SuitPiece.CHEST.ordinal()]) : null;
				for (Load load : Load.values()) plates(id, pieces, load, t, lit, ownEyes, load == Load.TORSO ? reactor : null, light, pose, collector);
			});
		}

		private void plates(String id, Set<SuitPiece> pieces, Load load, float t, int lit, boolean ownEyes, ArcReactor reactor, int light, PoseStack pose, SubmitNodeCollector collector) {
			RenderType shell = SuitArmorRenderer.shell(id), lamps = SuitArmorRenderer.lamps(id);
			if (shell == null) return;
			PlatformPlates plates = suits.computeIfAbsent(id, one -> new PlatformPlates(one, SuitArmorRenderer.isCrude(one), film));
			plates.draw(load, t, pieces, ownEyes, (piece, lining, part, at) -> {
				pose.pushPose();
				pose.mulPose(at);
				collector.submitModelPart(part, pose, lining ? SuitArmorRenderer.LINED : shell, light, OverlayTexture.NO_OVERLAY, null);
				if (!lining && lit >>> 24 > 0) collector.order(1).submitModelPart(part, pose, lamps, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, lit);
				pose.popPose();
			});
			if (reactor == null) return;
			pose.pushPose();
			pose.mulPose(film.place(load, "body", t).mul(PlatformPlates.standing()));
			ArcReactorLayer.onSuit(pose, collector, light, 0, reactor, plates.open(load, t)[Plate.LEFT_DOOR.ordinal()], ArcReactorLayer.pulseColor(0f, 1f, 0f));
			pose.popPose();
		}
	}
}
