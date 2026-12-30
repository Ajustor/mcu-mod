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
		contract("shield_samples", "Stolen Samples", "Échantillons volés", "HYDRA has made off with a crate of ours. They camp in the open tonight: take it back, and bring it to our people.", "HYDRA nous a pris une caisse et campe en pleine nature cette nuit. Reprenez-la et apportez-la à nos agents.");
		contract("shield_black_case", "The Black Case", "La mallette noire", "Files that never existed are in the hands of one of their officers. I want them back, unopened.", "Des dossiers qui n'ont jamais existé sont aux mains d'un de leurs officiers. Je les veux, et fermés.");
		contract("shield_reactor_core", "The Core", "Le cœur", "They stole the core of a reactor. If it reaches one of their laboratories, we will read about it in the papers.", "Ils ont volé le cœur d'un réacteur. S'il atteint un de leurs laboratoires, les journaux en parleront.");
		contract("shield_dead_air", "Dead Air", "Silence radio", "One of their outposts talks too much. Turn off its radio, and stay with it until it is quiet.", "Un de leurs avant-postes parle trop. Coupez sa radio, et restez auprès d'elle jusqu'au silence.");
		contract("shield_blackout", "Blackout", "Coupure", "We cross their lines tonight. For that, one of their outposts must not be able to warn anybody.", "Nous traversons leurs lignes cette nuit. Un de leurs avant-postes ne doit pouvoir prévenir personne.");
		contract("shield_severed_head", "One Head Less", "Une tête de moins", "All their orders go through one outpost, and they know it: it is well kept. Cut it off.", "Tous leurs ordres passent par un avant-poste, et ils le savent : il est bien gardé. Coupez-le du reste.");
		contract("shield_missing_agent", "Missing", "Porté disparu", "One of my agents is held in a laboratory of HYDRA. Untie them, and bring them back to me alive.", "Un de mes agents est retenu dans un laboratoire d'HYDRA. Détachez-le, et ramenez-le-moi vivant.");
		contract("shield_analyst", "The Analyst", "L'analyste", "They took somebody who knows our codes. Nobody holds out for ever: get there before they talk.", "Ils tiennent quelqu'un qui connaît nos codes. Personne ne résiste toujours : arrivez avant qu'il parle.");
		contract("shield_double_agent", "The Double Agent", "L'agent double", "Ten years among them, and they have just found out. They are under heavy guard. We owe them this.", "Dix ans parmi eux, et ils viennent de le découvrir. La garde est renforcée. Nous le lui devons.");
		contract("shield_relay", "The Relay", "Le relais", "Our transmitter in the field guides a whole convoy, and HYDRA has found it. Hold until they give up.", "Notre émetteur de campagne guide tout un convoi, et HYDRA l'a trouvé. Tenez jusqu'à ce qu'ils renoncent.");
		contract("shield_last_light", "The Last Light", "La dernière lumière", "If that transmitter falls, three of our teams are lost in the night. They will send everything they have.", "Si cet émetteur tombe, trois de nos équipes sont perdues dans la nuit. Ils enverront tout ce qu'ils ont.");
		contract("hydra_arms_crate", "The Arms Crate", "La caisse d'armes", "S.H.I.E.L.D. has seized one of our crates, and only two agents watch over it. Bring it back to our men.", "Le S.H.I.E.L.D. a saisi une de nos caisses, et deux agents seulement la surveillent. Rapportez-la à nos hommes.");
		contract("hydra_archives", "The Archives", "Les archives", "Thirty years of research, in one crate, in the hands of people who will burn it. I want it back.", "Trente ans de recherches dans une caisse, aux mains de gens qui la brûleront. Je veux la récupérer.");
		contract("hydra_relic", "The Relic", "La relique", "What they dug up belongs to us, and has for seventy years. Bring it to me.", "Ce qu'ils ont déterré nous appartient depuis soixante-dix ans. Rapportez-le-moi.");
		contract("hydra_static", "Static", "Parasites", "An outpost of S.H.I.E.L.D. listens to us. Turn off its radio, and see that it stays off.", "Un avant-poste du S.H.I.E.L.D. nous écoute. Coupez sa radio, et veillez à ce qu'elle le reste.");
		contract("hydra_cut_line", "The Cut Line", "La ligne coupée", "Our trucks leave at dusk. Until then, one of their outposts must hear nothing and say nothing.", "Nos camions partent au crépuscule. D'ici là, un de leurs avant-postes ne doit rien entendre ni rien dire.");
		contract("hydra_blind_eye", "The Blind Eye", "L'œil aveugle", "Fury sees through his outposts. Put out one of his eyes, however many stand before it.", "Fury voit par ses avant-postes. Crevez-lui un œil, quel que soit le nombre de ceux qui le gardent.");
		contract("hydra_captain", "The Captain", "Le capitaine", "One of our officers let himself be taken. He sits in an outpost of S.H.I.E.L.D.: untie him, and bring him back.", "Un de nos officiers s'est laissé prendre. Il est dans un avant-poste du S.H.I.E.L.D. : détachez-le, et ramenez-le.");
		contract("hydra_engineer", "The Engineer", "L'ingénieur", "Without him, half of our cannons are scrap. They question him at this very moment. Alive, please.", "Sans lui, la moitié de nos canons ne sont que ferraille. Ils l'interrogent en ce moment même. Vivant, je vous prie.");
		contract("hydra_witness", "The Witness", "Le témoin", "He knows my face, my plans and my bases. He comes back to us, or S.H.I.E.L.D. learns all of it.", "Il connaît mon visage, mes plans et mes bases. Il nous revient, ou le S.H.I.E.L.D. apprendra tout.");
		contract("hydra_foothold", "The Foothold", "La tête de pont", "Our transmitter marks where the next base will stand. S.H.I.E.L.D. wants it gone. It stays.", "Notre émetteur marque l'emplacement de la prochaine base. Le S.H.I.E.L.D. veut le détruire. Il restera.");
		contract("hydra_signal", "The Signal", "Le signal", "When it has spoken, HYDRA rises on three continents. Until then, nobody touches it.", "Quand il aura parlé, HYDRA se lèvera sur trois continents. D'ici là, personne n'y touche.");

		add("contract.mcu.task.target.go", "Go to the place marked", "Rendez-vous à l'endroit indiqué");
		add("contract.mcu.task.target.there", "Bring them down: %s/%s", "Neutralisez-les : %s/%s");
		add("contract.mcu.task.retrieve.go", "Go to the place marked", "Rendez-vous à l'endroit indiqué");
		add("contract.mcu.task.retrieve.there", "Take the crate: right click", "Prenez la caisse : clic droit");
		add("contract.mcu.task.retrieve.bring", "Bring the crate to your people (crouch + right click: put it down)", "Apportez la caisse aux vôtres (accroupi + clic droit : la poser)");
		add("contract.mcu.task.retrieve.again", "Pick the crate up again", "Reprenez la caisse");
		add("contract.mcu.task.sabotage.go", "Go to the enemy outpost", "Rendez-vous à l'avant-poste ennemi");
		add("contract.mcu.task.sabotage.there", "Turn off the radio: right click", "Coupez la radio : clic droit");
		add("contract.mcu.task.sabotage.hold", "Stay by the radio: %s/%s s", "Restez près de la radio : %s/%s s");
		add("contract.mcu.task.extraction.go", "Go to the base where they are held", "Rendez-vous à la base où l'on retient le prisonnier");
		add("contract.mcu.task.extraction.there", "Find the prisoner and untie them: hold right click", "Trouvez le prisonnier et détachez-le : maintenez le clic droit");
		add("contract.mcu.task.extraction.bring", "Bring them alive to your people", "Ramenez-le vivant jusqu'aux vôtres");
		add("contract.mcu.task.extraction.back", "They were left behind: go back for them", "Le prisonnier est resté en arrière : retournez le chercher");
		add("contract.mcu.task.defence.go", "Go to the transmitter", "Rendez-vous à l'émetteur");
		add("contract.mcu.task.defence.there", "Get ready: they are coming", "Préparez-vous : ils arrivent");
		add("contract.mcu.task.defence.wave", "Protect the transmitter: wave %s/%s", "Protégez l'émetteur : vague %s/%s");
		add("contract.mcu.task.defence.rest", "Wave %s/%s is over: stay by the transmitter to repair it", "Vague %s/%s repoussée : restez près de l'émetteur pour le réparer");

		add("contract.mcu.task.retrieve.taken", "The other side has the crate: take it back", "L'autre camp a la caisse : reprenez-la");
		add("contract.mcu.task.retrieve.rival.go", "Take the crate before they do", "Prenez la caisse avant eux");
		add("contract.mcu.task.retrieve.rival.there", "Take the crate before they do: right click", "Prenez la caisse avant eux : clic droit");
		add("contract.mcu.task.retrieve.rival.bring", "Bring the crate to your own people (crouch + right click: put it down)", "Apportez la caisse aux vôtres (accroupi + clic droit : la poser)");
		add("contract.mcu.task.retrieve.rival.again", "Pick the crate up before they do", "Ramassez la caisse avant eux");
		add("contract.mcu.task.retrieve.rival.taken", "They have the crate: take it from them", "Ils ont la caisse : prenez-la-leur");
		add("contract.mcu.task.defence.rival.go", "Go to their transmitter", "Rendez-vous à leur émetteur");
		add("contract.mcu.task.defence.rival.there", "Destroy their transmitter", "Détruisez leur émetteur");

		add("contract.mcu.rival.retrieve.shield", "S.H.I.E.L.D. is after a crate that our soldiers hold. Take it first, and bring it to our people.", "Le S.H.I.E.L.D. veut une caisse que gardent nos soldats. Prenez-la avant lui, et apportez-la aux nôtres.");
		add("contract.mcu.rival.retrieve.hydra", "HYDRA is after a crate that our agents hold. Take it first, and bring it to our people.", "HYDRA veut une caisse que gardent nos agents. Prenez-la avant elle, et apportez-la aux nôtres.");
		add("contract.mcu.rival.defence.shield", "S.H.I.E.L.D. protects a transmitter in the field. Our soldiers attack it: help them destroy it.", "Le S.H.I.E.L.D. protège un émetteur de campagne. Nos soldats l'attaquent : aidez-les à le détruire.");
		add("contract.mcu.rival.defence.hydra", "HYDRA protects a transmitter in the field. Our agents attack it: help them destroy it.", "HYDRA protège un émetteur de campagne. Nos agents l'attaquent : aidez-les à le détruire.");

		add("entity.mcu.contract_crate", "Crate", "Caisse");
		add("entity.mcu.field_beacon", "Field Transmitter", "Émetteur de campagne");
		add("entity.mcu.captive_agent", "S.H.I.E.L.D. Prisoner", "Prisonnier du S.H.I.E.L.D.");
		add("entity.mcu.captive_officer", "HYDRA Prisoner", "Prisonnier d'HYDRA");

		add("alert.mcu.squad.shield", "S.H.I.E.L.D. has found you", "Le S.H.I.E.L.D. vous a retrouvé");
		add("alert.mcu.squad.shield.text", "You left it for HYDRA: a team is here for you", "Vous l'avez quitté pour HYDRA : une équipe vient vous chercher");
		add("alert.mcu.squad.hydra", "HYDRA has found you", "HYDRA vous a retrouvé");
		add("alert.mcu.squad.hydra.text", "You left it for S.H.I.E.L.D.: its soldiers are here for you", "Vous l'avez quittée pour le S.H.I.E.L.D. : ses soldats viennent vous chercher");

		add("alert.mcu.contract.done", "Contract fulfilled", "Contrat rempli");
		add("alert.mcu.contract.stopped", "You stopped them", "Vous les avez arrêtés");
		add("alert.mcu.contract.disputed", "The other side is there too: there is more to win", "L'autre camp est là aussi : il y a plus à gagner");
		add("alert.mcu.contract.won", "%s: won against the other side", "%s : gagné contre l'autre camp");
		add("alert.mcu.contract.over", "Contract over", "Contrat terminé");
		add("alert.mcu.contract.over.text", "%s: the other side gave up", "%s : l'autre camp a renoncé");
		add("alert.mcu.contract.failed", "Contract lost", "Contrat perdu");
		add("alert.mcu.contract.failed.late", "%s: too late, they are gone", "%s : trop tard, ils sont partis");
		add("alert.mcu.contract.failed.peaceful", "%s: nobody fights in a peaceful world", "%s : personne ne se bat dans un monde paisible");
		add("alert.mcu.contract.failed.lost", "%s: it cannot be done any more", "%s : ce n'est plus possible");

		add("alert.mcu.contract.failed.faster", "%s: the other side was faster", "%s : l'autre camp a été plus rapide");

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
		add("message.mcu.contract.asked.joins", "%s asks you along: %s (joins S.H.I.E.L.D.)", "%s vous invite : %s (entrée au S.H.I.E.L.D.)");
		add("message.mcu.contract.called", "The other side is on a contract, %s: stop them", "L'autre camp a un contrat, %s : arrêtez-les");
		add("message.mcu.contract.offer", "%s (%s)", "%s (%s)");
		add("message.mcu.contract.offer.locked", "%s (%s), once trusted: %s", "%s (%s), avec assez de confiance : %s");
		add("message.mcu.contract.started", "Contract started: %s", "Contrat commencé : %s");
		add("message.mcu.contract.stopped", "The contract is over", "Le contrat est terminé");
	}
}
