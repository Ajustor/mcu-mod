package com.mcumod.client.config;

import com.mcumod.McuMod;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/** The texts of the mod in another language than the game, which keeps its own. The assistants speak and listen in it too. */
public final class ModLanguage {

	/** What a text missing from the chosen one falls back to. */
	private static final String BASE = "en_us";

	private ModLanguage() {
	}

	/** Lays our texts in the chosen language over those of the game; nothing if we follow it. */
	public static void overlay(ResourceManager resources, Map<String, String> texts) {
		String chosen = ClientSettings.get().language;
		if (chosen.isEmpty()) return;
		for (String code : chosen.equals(BASE) ? List.of(BASE) : List.of(BASE, chosen)) {
			for (Resource resource : resources.getResourceStack(McuMod.id("lang/" + code + ".json"))) {
				try (InputStream in = resource.open()) {
					Language.loadFromJson(in, texts::put);
				} catch (IOException | RuntimeException e) {
					McuMod.LOGGER.warn("Unreadable language: {} ({})", code, resource.sourcePackId(), e);
				}
			}
		}
	}

	/** Those the mod is written in. */
	public static List<String> available() {
		return Minecraft.getInstance().getResourceManager().listResources("lang", id -> id.getNamespace().equals(McuMod.MOD_ID) && id.getPath().endsWith(".json")).keySet().stream()
				.map(id -> id.getPath().substring("lang/".length(), id.getPath().length() - ".json".length())).sorted().toList();
	}

	public static Component name(String code) {
		LanguageInfo info = Minecraft.getInstance().getLanguageManager().getLanguage(code);
		return info != null ? info.toComponent() : Component.literal(code);
	}

	/** At once, and the texts alone are read again. */
	public static void choose(String code) {
		ClientSettings.get().language = code;
		ClientSettings.get().save();
		Minecraft mc = Minecraft.getInstance();
		mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
	}

	/** Else English: the two languages an assistant knows. */
	public static boolean french() {
		String chosen = ClientSettings.get().language;
		return (chosen.isEmpty() ? Minecraft.getInstance().getLanguageManager().getSelected() : chosen).toLowerCase(Locale.ROOT).startsWith("fr");
	}
}
