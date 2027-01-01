package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of Wakanda: the city, its people, the challenge, and what one takes home. */
final class WakandaTexts {

	private WakandaTexts() {
	}

	static void write() {
		things();
		messages();
		king();
		people();
	}

	private static void things() {
		McuTranslations.block("wakandan_clay", "Wakandan Clay", "Argile du Wakanda");
		McuTranslations.block("wakandan_dark_clay", "Dark Wakandan Clay", "Argile sombre du Wakanda");
		McuTranslations.block("wakandan_carving", "Wakandan Carving", "Frise du Wakanda");
		McuTranslations.block("wakandan_metal", "Wakandan Metal", "Métal du Wakanda");
		McuTranslations.block("wakandan_vein", "Vibranium Vein", "Veine de vibranium");
		McuTranslations.block("wakandan_paving", "Wakandan Paving", "Dallage du Wakanda");
		McuTranslations.block("wakandan_lit_paving", "Lit Wakandan Paving", "Dallage lumineux du Wakanda");
		McuTranslations.block("wakandan_thatch", "Wakandan Thatch", "Chaume du Wakanda");
		McuTranslations.block("wakandan_window", "Wakandan Window", "Fenêtre du Wakanda");
		McuTranslations.block("wakandan_lamp", "Wakandan Lamp", "Lampe du Wakanda");
		McuTranslations.block("wakandan_screen", "Wakandan Screen", "Écran du Wakanda");
		McuTranslations.block("wakandan_stairs", "Wakandan Clay Stairs", "Escalier en argile du Wakanda");
		McuTranslations.block("shuri_bench", "Shuri's Bench", "Établi de Shuri");
		McuTranslations.block("dome_generator", "Dome Generator", "Générateur du dôme");
		McuTranslations.block("base_dome_generator", "Personal Dome Generator", "Générateur de dôme personnel");
		McuTranslations.item("wakandan_spear", "Wakandan Spear", "Lance wakandaise");
		add("tooltip.mcu.wakandan_spear", "Use: a shot of energy from the tip", "Clic droit : un tir d'énergie depuis la pointe");
		add("tooltip.mcu.vibranium_weave", "Vibranium weave %s/%s: keeps more of each blow", "Tissage de vibranium %s/%s : garde davantage de chaque coup");
		add("entity.mcu.tchalla", "T'Challa", "T'Challa");
		add("entity.mcu.shuri", "Shuri", "Shuri");
		add("entity.mcu.mbaku", "M'Baku", "M'Baku");
		add("entity.mcu.wakandan_spear_guard", "Royal Guard", "Garde royale");
		add("entity.mcu.wakandan_shield_guard", "Border Guard", "Garde de la frontière");
		add("entity.mcu.wakandan_citizen", "Wakandan", "Wakandais");
		add("entity.mcu.energy_shot", "Energy Shot", "Tir d'énergie");
		McuTranslations.advancement("wakandan_spear", "Behind the Savanna", "Derrière la savane", "Bring a spear back from the hidden city", "Rapportez une lance de la cité cachée");
	}

	private static void messages() {
		McuTranslations.advancement("base_dome", "A Hill Like Any Other", "Une colline comme les autres", "Get a dome generator of your own", "Obtenez votre propre générateur de dôme");
		add("alert.mcu.base_dome", "Your dome has fallen", "Votre dôme est tombé");
		add("alert.mcu.base_dome.text", "At %s, %s: the base is in plain sight. The dome is back in %s seconds if the fire stops", "En %s, %s : la base est à découvert. Le dôme revient dans %s secondes si les tirs cessent");
		add("screen.mcu.dome_redstone_on", "On. %s", "Activé. %s");
		add("screen.mcu.dome_redstone_off", "Off. %s", "Désactivé. %s");
		add("screen.mcu.dome_redstone_button", "Redstone", "Redstone");
		add("screen.mcu.dome_redstone", "A signal that comes switches the dome on, one that goes switches it off. Anyone who walks in may then place a torch beside it.", "Un signal qui arrive allume le dôme, un signal qui s'arrête l'éteint. Qui entre à pied peut alors y poser une torche.");
		add("message.mcu.base_dome_theirs", "This generator belongs to %s", "Ce générateur appartient à %s");
		add("message.mcu.base_dome_fed", "The reactor feeds the dome", "Le réacteur alimente le dôme");
		add("message.mcu.base_dome_fed_off", "The reactor is in place. The dome is switched off", "Le réacteur est en place. Le dôme est éteint");
		add("message.mcu.base_dome_no_reactor", "Put an arc reactor in it: hold one and use the generator", "Il lui faut un réacteur arc : tenez-en un et utilisez le générateur");
		add("message.mcu.base_dome_close", "Another dome is too close: at most %s blocks here", "Un autre dôme est trop proche : %s blocs au plus ici");
		add("message.mcu.base_dome_too_close", "Another dome is too close: put the generator farther away", "Un autre dôme est trop proche : posez le générateur plus loin");
		add("message.mcu.base_dome_gave_way", "Your dome at %s, %s has gone out: there is another one too close to it", "Votre dôme en %s, %s s'est éteint : un autre est trop proche");
		add("message.mcu.base_dome_unknown", "Nobody called %s is online", "Personne du nom de %s n'est en ligne");
		add("message.mcu.base_dome_known", "%s may already use it", "%s peut déjà l'utiliser");
		add("message.mcu.base_dome_full", "The list is full", "La liste est pleine");
		add("message.mcu.bench_dome", "With an arc reactor in hand, a Stark circuit and %s vibranium ingots on you, the bench makes a dome generator", "Avec un réacteur arc en main, un circuit Stark et %s lingots de vibranium sur vous, l'établi fabrique un générateur de dôme");
		add("message.mcu.bench_dome_missing", "That takes %s vibranium ingots and a Stark circuit", "Il faut %s lingots de vibranium et un circuit Stark");
		add("message.mcu.bench_dome_done", "A dome generator. It takes another reactor to feed it", "Un générateur de dôme. Il faut un autre réacteur pour l'alimenter");
		add("screen.mcu.dome_up", "The dome is up", "Le dôme est actif");
		add("screen.mcu.dome_off", "The dome is off", "Le dôme est éteint");
		add("screen.mcu.dome_empty", "No power", "Pas d'énergie");
		add("screen.mcu.dome_fallen", "Fallen, back in %s s", "Tombé, retour dans %s s");
		add("screen.mcu.dome_switch_on", "Switch on", "Allumer");
		add("screen.mcu.dome_switch_off", "Switch off", "Éteindre");
		add("screen.mcu.dome_eject", "Take out", "Retirer");
		add("screen.mcu.dome_no_reactor", "Hold an arc reactor and use the generator to put it in", "Tenez un réacteur arc et utilisez le générateur pour l'installer");
		add("screen.mcu.dome_radius", "Radius: %s", "Rayon : %s");
		add("screen.mcu.dome_friends", "Allowed besides %s:", "Autorisés en plus de %s :");
		add("screen.mcu.dome_nobody", "Nobody", "Personne");
		add("screen.mcu.dome_name", "Name of a player", "Nom d'un joueur");
		add("screen.mcu.dome_add", "Allow", "Autoriser");
		add("message.mcu.generator", "It feeds the dome (%s%%). Crouch and use it to cut it off", "Il nourrit le dôme (%s %%). Accroupissez-vous et utilisez-le pour le couper");
		add("message.mcu.generator_alone", "It feeds nothing here", "Il ne nourrit rien ici");
		add("message.mcu.generator_off", "The dome goes out. The guards know who did it", "Le dôme s'éteint. Les gardes savent qui l'a coupé");
		add("message.mcu.generator_on", "The dome closes again", "Le dôme se referme");
		add("message.mcu.grudge_generator", "The guards are after you: keep away from them for three minutes", "Les gardes vous poursuivent : évitez-les trois minutes");
		add("message.mcu.grudge_attack", "You struck one of theirs: the guards are after you for three minutes", "Vous avez frappé l'un des leurs : les gardes vous poursuivent pendant trois minutes");
		add("message.mcu.grudge_theft", "Someone saw you steal: the guards are after you for three minutes", "On vous a vu voler : les gardes vous poursuivent pendant trois minutes");
		add("message.mcu.grudge_over", "The guards lower their spears", "Les gardes baissent leurs lances");
		add("message.mcu.bench", "Hold a piece of the Black Panther suit, with %s vibranium ingots on you, and use the bench", "Tenez une pièce de la combinaison de la Panthère noire, avec %s lingots de vibranium sur vous, et utilisez l'établi");
		add("message.mcu.bench_missing", "That takes %s vibranium ingots", "Il faut %s lingots de vibranium");
		add("message.mcu.bench_full", "Nothing more can be woven into this piece", "Cette pièce ne peut plus rien recevoir");
		add("message.mcu.bench_done", "Vibranium woven in: %s/%s", "Vibranium tissé : %s/%s");
		add("message.mcu.challenge_ask", "In the circle, without armour: speak to them again to take up the challenge", "Dans le cercle, sans armure : parlez-leur de nouveau pour relever le défi");
		add("message.mcu.challenge_busy", "The circle is taken", "Le cercle est pris");
		add("message.mcu.challenge_armour", "One fights here without armour and without a borrowed body", "On se bat ici sans armure et sans changer de corps");
		add("message.mcu.challenge_outside", "Step into the circle", "Entrez dans le cercle");
		add("message.mcu.challenge_hurt", "You are hurt: come back when you are healed", "Vous êtes blessé : revenez une fois guéri");
		add("message.mcu.challenge_begins", "%s challenges %s", "%s défie %s");
		add("message.mcu.challenge_count", "The challenge begins in %s", "Le défi commence dans %s");
		add("message.mcu.challenge_fight", "Fight! Do not leave the circle", "Battez-vous ! Ne sortez pas du cercle");
		add("message.mcu.challenge_out", "Out of the circle: the challenge is over", "Hors du cercle : le défi est terminé");
		add("message.mcu.challenge_armour_on", "Armour is not allowed: the challenge is over", "L'armure est interdite : le défi est terminé");
		add("message.mcu.challenge_beaten", "You are beaten. Nobody dies here", "Vous êtes battu. Personne ne meurt ici");
		add("message.mcu.challenge_lost", "%s keeps the circle", "%s garde le cercle");
		add("message.mcu.challenge_won", "%s wins the challenge", "%s remporte le défi");
	}

	private static void king() {
		line("tchalla.first.0", "So you walked through the savanna and found a city. Few people try to touch the horizon.", "Vous avez donc traversé la savane et trouvé une cité. Peu de gens essaient de toucher l'horizon.");
		line("tchalla.first.1", "You are a guest here. Take nothing that is not given to you, and you will remain one.", "Vous êtes ici un invité. Ne prenez rien qu'on ne vous donne pas, et vous le resterez.");
		line("tchalla.first.2", "The metal under this hill draws greedy eyes. If one of them is on its way, I want to hear it from you first.", "Le métal sous cette colline attire les convoitises. Si quelqu'un vient le prendre, je veux l'apprendre de vous en premier.");
		line("tchalla.0", "My sister has a bench at the laboratory. If you wear our suit, she can make it better.", "Ma sœur a un établi au laboratoire. Si vous portez notre combinaison, elle peut l'améliorer.");
		line("tchalla.1", "The herb is not for sale. It is won, in the circle under the falls.", "L'herbe-cœur ne se vend pas. Elle se gagne, dans le cercle sous la cascade.");
		line("tchalla.2", "The dome has kept us safe for longer than most kingdoms have existed.", "Le dôme nous protège depuis plus longtemps que n'ont duré la plupart des royaumes.");
		line("tchalla.3", "Walk as you like. My guards only look at hands.", "Promenez-vous. Mes gardes ne regardent que les mains.");
		line("tchalla.angry", "Not while my guards are looking for you. Let their anger pass, then come back.", "Pas tant que mes gardes vous cherchent. Laissez passer leur colère, puis revenez.");
		line("tchalla.dome.0", "You won in the circle, before everyone. My father used to say that such a guest leaves with more than an herb.", "Vous avez gagné dans le cercle, devant tous. Mon père disait qu'un tel invité ne repart pas qu'avec une herbe.");
		line("tchalla.dome.1", "Take this. It hides a home as ours hides the city. It needs one of your reactors, and an honest reason.", "Prenez ceci. Il cache une maison comme le nôtre cache la cité. Il lui faut un de vos réacteurs, et une bonne raison.");
		line("tchalla.dome.2", "If you want another one, my sister can make it at her bench: bring a lot of vibranium and a Stark circuit.", "S'il vous en faut un autre, ma sœur peut le faire à son établi : apportez beaucoup de vibranium et un circuit Stark.");
		line("shuri.first.0", "Do not touch the crystal. Everybody touches the crystal.", "Ne touchez pas au cristal. Tout le monde touche au cristal.");
		line("shuri.first.1", "It feeds the dome: arrows, blasts, monsters, it all stops outside. People walk through, I insisted on that.", "Il nourrit le dôme : flèches, explosions, monstres, tout s'arrête dehors. Les gens passent, j'y ai tenu.");
		line("shuri.first.2", "The bench next to me is for vibranium suits. Bring ingots, I will not lend you mine.", "L'établi à côté sert aux combinaisons de vibranium. Apportez vos lingots, je ne prête pas les miens.");
		line("shuri.0", "Three times on the same piece, no more. After that the weave would tear.", "Trois fois sur la même pièce, pas plus. Ensuite, le tissage céderait.");
		line("shuri.1", "Our spears shoot what the dome is made of. A smaller amount, luckily.", "Nos lances tirent ce dont est fait le dôme. En plus petit, heureusement.");
		line("shuri.2", "The capes of the border guards? Mine. They fold them to strike: remember that if you ever annoy them.", "Les capes de la garde de la frontière ? C'est moi. Ils les replient pour frapper : souvenez-vous-en si vous les fâchez.");
		line("shuri.3", "If the dome goes out, it starts again within three minutes. I timed it.", "Si le dôme s'éteint, il repart en trois minutes. J'ai chronométré.");
		line("shuri.angry", "The guards are looking for you, and you come to my laboratory? Out.", "Les gardes vous cherchent et vous venez dans mon laboratoire ? Dehors.");
		line("mbaku.first.0", "This is the circle. Kings are made here, and guests get wet.", "Voici le cercle. On y fait les rois, et on y mouille les invités.");
		line("mbaku.first.1", "No armour, no tricks, no friends. Whoever would fall gives up instead: nobody dies here.", "Pas d'armure, pas de ruse, pas d'amis. Celui qui allait tomber abandonne : personne ne meurt ici.");
		line("mbaku.first.2", "Beat me and the herb is yours. When I raise my fist, do not stand in front of it.", "Battez-moi et l'herbe-cœur est à vous. Quand je lève le poing, ne restez pas devant.");
		line("mbaku.0", "You again. The water is as cold as last time.", "Encore vous. L'eau est toujours aussi froide.");
		line("mbaku.1", "Whoever wins against me fights the king next. He is quicker.", "Qui gagne contre moi affronte ensuite le roi. Il est plus rapide.");
		line("mbaku.2", "One step in the water and it is over. Many people forget the water.", "Un pas dans l'eau et c'est fini. Beaucoup oublient l'eau.");
		line("mbaku.3", "I hold the circle. It is not a job, it is a pleasure.", "Je garde le cercle. Ce n'est pas un travail, c'est un plaisir.");
		line("mbaku.angry", "The guards want you. I do not fight thieves.", "Les gardes vous cherchent. Je ne me bats pas contre les voleurs.");
		line("challenge.lost", "Well fought. The circle will still be here tomorrow.", "Beau combat. Le cercle sera encore là demain.");
		line("challenge.won", "I yield. The herb is yours: you have earned it before everyone.", "J'abandonne. L'herbe-cœur est à vous : vous l'avez gagnée devant tous.");
		line("challenge.king", "Go and see the king, up in the palace. He has something for whoever wins here.", "Allez voir le roi, au palais. Il a quelque chose pour qui gagne ici.");
		line("challenge.won_again", "I yield. The garden must grow back before we give another herb: come again in a few days.", "J'abandonne. Le jardin doit repousser avant qu'on donne une autre herbe : revenez dans quelques jours.");
	}

	private static void people() {
		line("guard.0", "Welcome. Keep your hands where I can see them.", "Bienvenue. Gardez vos mains en vue.");
		line("guard.1", "The palace is to the north, the market to the east.", "Le palais est au nord, le marché à l'est.");
		line("guard.2", "The mine is guarded. So is the garden.", "La mine est gardée. Le jardin aussi.");
		line("guard.3", "Nothing hostile gets through the dome. I check anyway.", "Rien d'hostile ne passe le dôme. Je vérifie quand même.");
		line("guard.angry", "Do not move!", "Ne bougez plus !");
		line("citizen.0", "From outside we are grass and three trees.", "De l'extérieur, nous sommes de l'herbe et trois arbres.");
		line("citizen.1", "The traders take emeralds. They prefer them to stories.", "Les marchands prennent les émeraudes. Ils les préfèrent aux histoires.");
		line("citizen.2", "Go and see the falls when the sun is low.", "Allez voir la cascade quand le soleil est bas.");
		line("citizen.3", "My grandmother says the panther on the plaza blinks at night.", "Ma grand-mère dit que la panthère de la place cligne des yeux la nuit.");
		line("citizen.angry", "Go away, the guards are looking for you!", "Partez, les gardes vous cherchent !");
	}

	private static void line(String key, String en, String fr) {
		add("message.mcu.wakanda." + key, en, fr);
	}
}
