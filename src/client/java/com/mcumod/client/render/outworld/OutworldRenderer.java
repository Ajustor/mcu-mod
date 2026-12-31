package com.mcumod.client.render.outworld;

import com.mcumod.McuMod;
import com.mcumod.client.render.SuitModelLoader;
import com.mcumod.client.render.hela.Glow;
import com.mcumod.phases.phase3.morag.Korath;
import com.mcumod.phases.phase3.morag.MoragEntities;
import com.mcumod.phases.phase3.morag.Sakaaran;
import com.mcumod.phases.phase3.svartalfheim.DarkElf;
import com.mcumod.phases.phase3.svartalfheim.Malekith;
import com.mcumod.phases.phase3.svartalfheim.SvartalfEntities;
import com.mcumod.phases.story.entity.Trooper;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;

/** Korath and the soldiers of Morag, Malekith and his: bodies made like the suits, with pieces that move by themselves (tools/morag_bodies.py, svartalf_bodies.py). */
public final class OutworldRenderer extends HumanoidMobRenderer<Trooper, OutworldRenderer.State, OutworldModel> {

	/** Whose body, in which folder its pictures are, and how tall they stand beside a player. */
	enum Look {
		KORATH("morag", 1.03f), SAKAARAN("morag", 0.98f), MALEKITH("svartalf", 1.1f), DARK_ELF("svartalf", 1f);

		final String id = name().toLowerCase(Locale.ROOT), folder;
		final float size;
		final ModelLayerLocation layer = new ModelLayerLocation(McuMod.id(id), "main");

		Look(String folder, float size) {
			this.folder = folder;
			this.size = size;
		}

		Identifier texture(String suffix) {
			return McuMod.id("textures/entity/" + folder + "/" + id + suffix + ".png");
		}
	}

	public static final class State extends HumanoidRenderState {
		int action, look;
		float time;
		/** What they have in hand is a rifle; the Aether is in him. */
		boolean rifle, aether;
	}

	private static final String AETHER = "_aether";

	private final Look look;
	private final Identifier texture, burning;

	private OutworldRenderer(EntityRendererProvider.Context context, Look look) {
		super(context, new OutworldModel(context.bakeLayer(look.layer), look), 0.5f * look.size);
		this.look = look;
		texture = look.texture("");
		burning = look == Look.MALEKITH ? look.texture(AETHER) : texture;
		// It goes out with them.
		addLayer(new Glow<>(this, look.folder, look == Look.MALEKITH ? look.id + AETHER : look.id, state -> {
			float alive = 1 - state.deathTime / 15f;
			return look != Look.MALEKITH ? alive : state.aether ? alive * (0.85f + 0.15f * Mth.sin(state.ageInTicks * 0.13f)) : 0f;
		}));
	}

	private static void register(EntityType<? extends Trooper> type, Look look) {
		ModelLayerRegistry.registerModelLayer(look.layer, () -> SuitModelLoader.loadMoving(look.id));
		EntityRendererRegistry.register(type, context -> new OutworldRenderer(context, look));
	}

	public static void register() {
		register(MoragEntities.KORATH, Look.KORATH);
		register(MoragEntities.SAKAARAN, Look.SAKAARAN);
		register(SvartalfEntities.MALEKITH, Look.MALEKITH);
		register(SvartalfEntities.DARK_ELF, Look.DARK_ELF);
		DarkMatterRenderers.register();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Trooper one, State state, float partialTick) {
		super.extractRenderState(one, state, partialTick);
		state.action = one.action();
		state.time = one.actionTime() + partialTick;
		state.look = one instanceof Sakaaran soldier ? soldier.look() : 0;
		state.aether = one instanceof Malekith lord && lord.hasAether();
		state.rifle = one instanceof Sakaaran || one instanceof Korath hunter && !hunter.hasBlades() || one instanceof DarkElf elf && elf.hasRifle();
	}

	@Override
	protected void scale(State state, PoseStack pose) {
		pose.scale(look.size, look.size, look.size);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return state.aether ? burning : texture;
	}
}
