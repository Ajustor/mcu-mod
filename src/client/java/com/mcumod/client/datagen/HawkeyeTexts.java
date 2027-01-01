package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;
import static com.mcumod.client.datagen.McuTranslations.skill;
import static com.mcumod.client.datagen.RogersTexts.mission;
import static com.mcumod.client.datagen.RogersTexts.said;

/** Texts of Clint Barton, of his bow, and of what he asks for. */
final class HawkeyeTexts {

	private HawkeyeTexts() {
	}

	static void write() {
		add("item.mcu.hawkeye_bow", "Hawkeye's Bow", "Arc d'Œil-de-Faucon");
		add("item.mcu.hawkeye_quiver", "Hawkeye's Quiver", "Carquois d'Œil-de-Faucon");
		add("item.mcu.explosive_arrow", "Explosive Arrow", "Flèche explosive");
		add("item.mcu.shock_arrow", "Shock Arrow", "Flèche électrique");
		add("item.mcu.net_arrow", "Net Arrow", "Flèche-filet");
		add("item.mcu.parasite_arrow", "Parasite Arrow", "Flèche parasite");
		add("item.mcu.parasite_core", "Parasite Core", "Noyau parasite");
		add("tooltip.mcu.parasite_arrow", "For Hawkeye's bow. In the eye of the Hexarch, silences his stones for a minute; stuns any other machine. Does not look for its target", "Pour l'arc d'Œil-de-Faucon. Dans l'œil de l'Hexarque, fait taire ses Pierres une minute ; étourdit toute autre machine. Ne cherche pas sa cible");
		add("tooltip.mcu.parasite_core", "A program that lives in the machines of others. HYDRA keeps some in its bases; on an arrow, it gets into any of them", "Un programme qui vit dans les machines des autres. HYDRA en garde dans ses bases ; au bout d'une flèche, il entre dans n'importe laquelle");
		add("message.mcu.parasite_eye", "In the eye, or the parasite does not get in", "Dans l'œil, sinon le parasite n'entre pas");
		add("message.mcu.parasite_cut", "%s no longer hears the stones, for a minute", "%s n'entend plus les Pierres, pour une minute");
		skill("parasite_arrow", "Parasite arrow", "Flèche parasite", "Straight ahead. In the eye of the Hexarch, silences his stones for a minute", "Tout droit. Dans l'œil de l'Hexarque, fait taire ses Pierres une minute");
		add("item.mcu.grapple_arrow", "Grapple Arrow", "Flèche-grappin");
		add("tooltip.mcu.hawkeye_bow", "For agents: wear the badge. Every arrow looks for its target", "Pour les agents : portez le badge. Chaque flèche cherche sa cible");
		add("tooltip.mcu.hawkeye_quiver", "Worn on the back in the hero equipment: plain arrows never run out", "À porter dans le dos dans l'équipement de héros : les flèches simples ne s'épuisent jamais");
		add("tooltip.mcu.explosive_arrow", "For Hawkeye's bow. Blows up without breaking anything", "Pour l'arc d'Œil-de-Faucon. Explose sans rien casser");
		add("tooltip.mcu.shock_arrow", "For Hawkeye's bow. Stuns, and jumps to two enemies nearby", "Pour l'arc d'Œil-de-Faucon. Étourdit, et saute sur deux ennemis proches");
		add("tooltip.mcu.net_arrow", "For Hawkeye's bow. Ties its target up", "Pour l'arc d'Œil-de-Faucon. Ligote sa cible");
		add("tooltip.mcu.grapple_arrow", "For Hawkeye's bow. Pulls you to a wall, or an enemy to you", "Pour l'arc d'Œil-de-Faucon. Vous tire vers un mur, ou tire un ennemi vers vous");
		add("message.mcu.hawkeye.agent", "Only an agent can use this bow: wear the S.H.I.E.L.D. badge", "Seul un agent sait se servir de cet arc : portez le badge du S.H.I.E.L.D.");
		add("message.mcu.hawkeye.none", "No more arrows. With the quiver on your back, they never run out", "Plus de flèches. Avec le carquois dans le dos, elles ne s'épuisent jamais");
		add("message.mcu.hawkeye.left", "%s: %s left", "%s : il en reste %s");

		skill("hawk_arrow", "Homing arrow", "Flèche à tête chercheuse", "The arrow turns towards the enemy closest to your crosshair", "La flèche tourne vers l'ennemi le plus proche de votre viseur");
		skill("explosive_arrow", "Explosive arrow", "Flèche explosive", "Finds its target and blows up around it, without breaking any block", "Trouve sa cible et explose autour d'elle, sans casser de bloc");
		skill("shock_arrow", "Shock arrow", "Flèche électrique", "Finds its target, stuns it, and jumps to two enemies nearby", "Trouve sa cible, l'étourdit, et saute sur deux ennemis proches");
		skill("net_arrow", "Net arrow", "Flèche-filet", "Finds its target and ties it up for a few seconds", "Trouve sa cible et la ligote quelques secondes");
		skill("grapple_arrow", "Grapple arrow", "Flèche-grappin", "Pulls you to the wall it hits, or the enemy it finds to you", "Vous tire vers le mur touché, ou tire vers vous l'ennemi qu'elle trouve");
		skill("arrow_switch", "Next arrow", "Flèche suivante", "Goes through the arrows you carry. Crouch: the one before", "Passe à la flèche suivante parmi celles que vous portez. Accroupi : la précédente");
		skill("arrow_volley", "Three at once", "Trois d'un coup", "Three plain arrows, each for a different enemy", "Trois flèches simples, chacune pour un ennemi différent");

		add("entity.mcu.hawk_arrow", "Arrow", "Flèche");
		add("entity.mcu.clay_target", "Flying target", "Cible volante");
		add("entity.mcu.clint_barton", "Hawkeye", "Œil-de-Faucon");
		add("story.mcu.clint_barton.hydra", "I can see that insignia from here. I could also hit it from here.", "Je vois cet insigne d'ici. Je pourrais aussi le toucher d'ici.");
		add("story.mcu.clint_barton.early", "Talk to Fury first. I only watch the roof.", "Voyez d'abord Fury. Moi, je surveille le toit.");
		String[] idle = {
				"I see better from a distance.", "Je vois mieux de loin.",
				"There is a wasp nest under that antenna. I am leaving it alone.", "Il y a un nid de guêpes sous l'antenne. Je n'y touche pas.",
				"Everybody asks about the arrows. Nobody asks who picks them up.", "Tout le monde me parle des flèches. Personne ne demande qui les ramasse.",
				"My wife wants a new kitchen. I want a new roof. This one is fine.", "Ma femme veut une nouvelle cuisine. Moi, un nouveau toit. Celui-ci est très bien."};
		for (int i = 0; i < idle.length; i += 2) add("story.mcu.clint_barton.idle." + i / 2, idle[i], idle[i + 1]);

		add("story.mcu.aim", "The Archer", "L'archer");
		mission("aim", "contest", "Five Out of Five", "Cinq sur cinq",
				"Somebody watches from the roof of a S.H.I.E.L.D. outpost. There is a ladder behind a corner.",
				"Quelqu'un veille sur le toit d'un avant-poste du S.H.I.E.L.D. Une échelle y monte, à l'angle du bâtiment.",
				"Climb up and talk to Hawkeye", "Monter parler à Œil-de-Faucon", "Shoot his targets down in the air", "Abattre ses cibles en plein vol",
				"Talk to Hawkeye", "Parler à Œil-de-Faucon");
		said("aim", "contest", "Clint Barton. Fury says you are good; I like to see it. I throw, you shoot: five targets, before they touch the ground. Take your time, I have all day.",
				"Clint Barton. Fury dit que vous êtes bon ; j'aime bien voir ça. Je lance, vous tirez : cinq cibles, avant qu'elles ne touchent le sol. Prenez votre temps, j'ai toute la journée.",
				"Stay near me and look up. Aim a little ahead of it.", "Restez près de moi et regardez en l'air. Visez un peu devant.",
				"Not bad. Take this bow: with my arrows, you look at them and they do the rest. Wear the badge, and keep the quiver on your back.",
				"Pas mal. Prenez cet arc : avec mes flèches, vous regardez et elles font le reste. Portez le badge, et gardez le carquois dans le dos.");
		mission("aim", "partner", "Never Miss", "Ne jamais rater",
				"Hawkeye wants to know that his bow is in good hands. Use it.",
				"Œil-de-Faucon veut savoir son arc en de bonnes mains. Servez-vous-en.",
				"Hit enemies with Hawkeye's bow", "Toucher des ennemis avec l'arc d'Œil-de-Faucon", "Report to Hawkeye", "Faire votre rapport à Œil-de-Faucon");
		said("aim", "partner", "Go and try it on something that deserves it. Twenty hits, and I will show you two more tricks.",
				"Allez l'essayer sur quelqu'un qui le mérite. Vingt tirs au but, et je vous montre deux autres tours.",
				"Badge on, bow in hand. The purple light is whoever your next arrow is for.", "Badge sur vous, arc en main. La lumière violette montre pour qui est votre prochaine flèche.",
				"I watched. From quite far away. One arrow ties them up, the other brings them here, or you there. Look after yourself, partner.",
				"J'ai regardé. D'assez loin. Une flèche les ligote, l'autre les amène ici, ou vous là-bas. Prenez soin de vous, partenaire.");
	}
}
