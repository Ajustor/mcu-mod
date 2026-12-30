package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the sides: joining one, losing its trust, and what its people say of the other. */
final class SideTexts {

	private SideTexts() {
	}

	static void write() {
		add("message.mcu.side.already", "You are already on that side", "Vous êtes déjà de ce côté");
		add("message.mcu.side.too_soon", "You changed sides less than a day ago", "Vous avez changé de camp il y a moins d'un jour");
		add("message.mcu.side.none", "No side has any trust to give: choose one first", "Personne n'a de confiance à accorder : choisissez d'abord un camp");
		add("message.mcu.side.trust", "Trust: %s", "Confiance : %s");
		add("message.mcu.side.now.free", "On nobody's side", "D'aucun camp");
		add("message.mcu.side.now.shield", "On the side of S.H.I.E.L.D.", "Du côté du S.H.I.E.L.D.");
		add("message.mcu.side.now.hydra", "On the side of HYDRA", "Du côté d'HYDRA");
		add("message.mcu.side.struck.shield", "You keep striking your own: S.H.I.E.L.D. turns on you for three minutes", "Vous frappez les vôtres : le S.H.I.E.L.D. se retourne contre vous pendant trois minutes");
		add("message.mcu.side.struck.hydra", "You keep striking your own: HYDRA turns on you for three minutes", "Vous frappez les vôtres : HYDRA se retourne contre vous pendant trois minutes");
		add("message.mcu.side.killed.shield", "You killed one of your own: S.H.I.E.L.D. turns on you for three minutes", "Vous avez tué l'un des vôtres : le S.H.I.E.L.D. se retourne contre vous pendant trois minutes");
		add("message.mcu.side.killed.hydra", "You killed one of your own: HYDRA turns on you for three minutes", "Vous avez tué l'un des vôtres : HYDRA se retourne contre vous pendant trois minutes");
		add("message.mcu.side.over.shield", "S.H.I.E.L.D. lowers its weapons", "Le S.H.I.E.L.D. baisse ses armes");
		add("message.mcu.side.over.hydra", "HYDRA lowers its weapons", "HYDRA baisse ses armes");
		add("message.mcu.side.expelled.shield", "S.H.I.E.L.D. no longer trusts you, and casts you out", "Le S.H.I.E.L.D. ne vous fait plus confiance et vous chasse");
		add("message.mcu.side.expelled.hydra", "HYDRA no longer trusts you, and casts you out", "HYDRA ne vous fait plus confiance et vous chasse");
		add("message.mcu.side.beaten", "You have beaten %s: experience and trust earned", "Vous avez battu %s : expérience et confiance gagnées");
		add("message.mcu.transmitter_hydra", "HYDRA frequency: orders received", "Fréquence d'HYDRA : ordres reçus");
		add("story.mcu.nick_fury.hydra", "I know who you work for. We have nothing to say to each other.", "Je sais pour qui vous travaillez. Nous n'avons rien à nous dire.");
	}
}
