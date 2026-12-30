package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the contracts: what each asks for, how it goes, and why not. */
final class ContractTexts {

	private ContractTexts() {
	}

	private static void contract(String name, String en, String fr, String brief, String said) {
		add("contract.mcu." + name, en, fr);
		add("contract.mcu." + name + ".brief", brief, said);
	}

	static void write() {
		contract("shield_courier", "The Courier", "Le courrier", "An HYDRA officer carries orders across open country with two men. Stop them.", "Un officier d'HYDRA traverse la campagne avec des ordres et deux hommes. Arrêtez-les.");
		contract("shield_scouts", "The Scouts", "Les éclaireurs", "An officer and three riflemen are looking for a place to build. They must not find one.", "Un officier et trois fusiliers cherchent où bâtir. Ils ne doivent pas trouver.");
		contract("shield_paymaster", "The Paymaster", "Le trésorier", "Whoever pays HYDRA's soldiers travels with a heavy gunner. Bring them all down.", "Celui qui paie les soldats d'HYDRA voyage avec un canonnier. Neutralisez-les tous.");
		contract("shield_instructor", "The Instructor", "L'instructeur", "An officer trains five recruits in the open. End the lesson.", "Un officier entraîne cinq recrues en plein air. Mettez fin à la leçon.");
		contract("shield_council", "A Secret Meeting", "Une réunion secrète", "Two HYDRA officers meet far from any base, under heavy guard. We will not get another chance.", "Deux officiers d'HYDRA se rencontrent loin de toute base, sous bonne garde. L'occasion ne se représentera pas.");
		contract("shield_armorer", "The Armorer", "L'armurier", "Their best armorer tries out his cannons in the field. Four men carry them.", "Leur meilleur armurier essaie ses canons sur le terrain. Quatre hommes les portent.");
		contract("hydra_patrol", "The Patrol", "La patrouille", "Three S.H.I.E.L.D. agents walk the same round every day. This is the last one.", "Trois agents du S.H.I.E.L.D. font la même ronde chaque jour. Celle-ci sera la dernière.");
		contract("hydra_surveyors", "The Surveyors", "Les géomètres", "S.H.I.E.L.D. is measuring the ground for a new outpost. There will be no outpost.", "Le S.H.I.E.L.D. prend des mesures pour un nouvel avant-poste. Il n'y aura pas d'avant-poste.");
		contract("hydra_trackers", "The Trackers", "Les pisteurs", "Five agents follow the trail of one of our officers. Find them first.", "Cinq agents suivent la piste d'un de nos officiers. Trouvez-les les premiers.");
		contract("hydra_convoy", "The Escort", "L'escorte", "Six agents have just handed over a prisoner, and are on their way back. Make them pay.", "Six agents viennent de livrer un prisonnier et rentrent à pied. Faites-le leur payer.");
		contract("hydra_strike_team", "The Strike Team", "L'équipe d'intervention", "Eight agents gather before an attack on one of our bases. Strike before they do.", "Huit agents se rassemblent avant d'attaquer une de nos bases. Frappez avant eux.");
		contract("hydra_infiltrators", "The Infiltrators", "Les infiltrés", "Seven of theirs have learned to pass for ours. None may come back.", "Sept des leurs ont appris à passer pour des nôtres. Aucun ne doit revenir.");

		add("contract.mcu.task.target.go", "Go to the place marked", "Rendez-vous à l'endroit indiqué");
		add("contract.mcu.task.target.there", "Bring them down: %s/%s", "Neutralisez-les : %s/%s");

		add("alert.mcu.contract.done", "Contract fulfilled", "Contrat rempli");
		add("alert.mcu.contract.failed", "Contract lost", "Contrat perdu");
		add("alert.mcu.contract.failed.late", "%s: too late, they are gone", "%s : trop tard, ils sont partis");
		add("alert.mcu.contract.failed.peaceful", "%s: nobody fights in a peaceful world", "%s : personne ne se bat dans un monde paisible");
		add("alert.mcu.contract.failed.lost", "%s: it cannot be done any more", "%s : ce n'est plus possible");

		add("message.mcu.contract.no_offer", "Nobody offers you that today", "Personne ne vous propose cela aujourd'hui");
		add("message.mcu.contract.no_offers", "Nobody offers you anything", "Personne ne vous propose rien");
		add("message.mcu.contract.locked", "You are not trusted enough for that yet", "On ne vous fait pas encore assez confiance pour cela");
		add("message.mcu.contract.not_now", "Not in the state you are in", "Pas dans l'état où vous êtes");
		add("message.mcu.contract.busy", "You are already on a contract", "Vous avez déjà un contrat en cours");
		add("message.mcu.contract.elsewhere", "There is only work in the Overworld", "Il n'y a de travail que dans l'Overworld");
		add("message.mcu.contract.peaceful", "Nobody fights in a peaceful world", "Personne ne se bat dans un monde paisible");
		add("message.mcu.contract.nowhere", "There is no place for that around here", "Aucun endroit ne convient dans les environs");
		add("message.mcu.contract.busy_place", "Something else is going on there", "Il se passe déjà autre chose à cet endroit");
		add("message.mcu.contract.wrong_side", "That work is not for your side", "Ce travail n'est pas pour votre camp");
		add("message.mcu.contract.too_late", "It is too late to join", "Il est trop tard pour vous joindre à eux");
		add("message.mcu.contract.none", "No contract under way", "Aucun contrat en cours");
		add("message.mcu.contract.abandoned", "Contract abandoned", "Contrat abandonné");
		add("message.mcu.contract.left_side", "You changed sides: the contract goes on without you", "Vous avez changé de camp : le contrat continue sans vous");
		add("message.mcu.contract.missed", "The contract ended without you", "Le contrat s'est achevé sans vous");
		add("message.mcu.contract.asked", "%s asks you along: %s", "%s vous propose de l'accompagner : %s");
		add("message.mcu.contract.asked.joins", "%s asks you along: %s. Accepting means joining S.H.I.E.L.D.", "%s vous propose de l'accompagner : %s. Accepter, c'est rejoindre le S.H.I.E.L.D.");
		add("message.mcu.contract.offer", "%s (%s)", "%s (%s)");
		add("message.mcu.contract.offer.locked", "%s (%s), once trusted: %s", "%s (%s), avec assez de confiance : %s");
		add("message.mcu.contract.started", "Contract started: %s", "Contrat commencé : %s");
		add("message.mcu.contract.stopped", "The contract is over", "Le contrat est terminé");
	}
}
