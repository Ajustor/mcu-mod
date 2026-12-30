package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the contracts in the journal and in its reminder. What each contract says is in {@link ContractTexts}. */
final class ContractScreenTexts {

	private ContractScreenTexts() {
	}

	private static void text(String name, String en, String fr) {
		add("screen.mcu.contracts." + name, en, fr);
	}

	static void write() {
		text("missions", "Missions", "Missions");
		text("contracts", "Contracts", "Contrats");
		text("waiting", "an invitation is waiting", "une invitation attend");

		text("side.free", "Independent", "Indépendant");
		text("side.shield", "S.H.I.E.L.D.", "S.H.I.E.L.D.");
		text("side.hydra", "HYDRA", "HYDRA");
		text("trust", "%s · trust %s", "%s · confiance %s");

		text("invitation", "Invitation", "Invitation");
		text("current", "Under way", "En cours");
		text("offer", "Today", "Aujourd'hui");
		text("renewed", "New offers in\u00a0%s\u00a0min", "Nouvelles offres dans\u00a0%s\u00a0min");
		text("renewed.soon", "New offers in less than a minute", "Nouvelles offres dans moins d'une minute");
		text("nothing", "Nothing else today", "Rien d'autre aujourd'hui");

		text("rank.0", "Simple", "Simple");
		text("rank.1", "Hard", "Difficile");
		text("rank.2", "Priority", "Prioritaire");
		text("rank_giver", "%s · %s", "%s · %s");
		text("giver.nick_fury", "Nick Fury", "Nick Fury");
		text("giver.strucker", "Baron Strucker", "Baron Strucker");
		text("giver.zemo", "Baron Zemo", "Baron Zemo");
		text("giver.red_skull", "Red Skull", "Crâne Rouge");

		text("experience", "%s experience points", "%s points d'expérience");
		text("accept", "Accept", "Accepter");
		text("trust_needed", "Trust needed: %s", "Confiance demandée\u00a0: %s");
		text("one_at_a_time", "One contract at a time", "Un seul contrat à la fois");
		text("joins", "Accepting means joining S.H.I.E.L.D.", "Accepter, c'est entrer au S.H.I.E.L.D.");

		text("with", "With %s", "Avec %s");
		text("and", "%s and %s", "%s et %s");
		text("left", "%s min left", "Encore %s min");
		text("left.soon", "Less than a minute left", "Encore moins d'une minute");
		text("left.seconds", "%s s left", "Encore %s s");
		text("abandon", "Abandon", "Abandonner");
		text("abandon.sure", "Really abandon it?", "Vraiment abandonner\u00a0?");

		text("asks", "%s offers you this contract", "%s vous propose ce contrat");
		text("join", "Join", "Rejoindre");
		text("decline", "Decline", "Refuser");

		add("hud.mcu.contract_asked", "%s offers you a contract", "%s vous propose un contrat");
		add("hud.mcu.contract_answer", "Journal [%s] · %s s", "Journal [%s] · %s s");
	}
}
