package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;
import static com.mcumod.client.datagen.RogersTexts.mission;

/** Texts of the rivals: what they say, the missions they are the end of, and what they leave. */
final class RivalTexts {

	private RivalTexts() {
	}

	static void write() {
		add("message.mcu.rival.gone", "%s is gone. That is not the last of it", "%s est parti. Ce n'est que partie remise");
		add("message.mcu.rivals.on", "Rivals come for heroes on this server. To stop them: /mcu rivals off", "Les rivaux s'en prennent aux héros sur ce serveur. Pour les arrêter : /mcu rivals off");
		add("message.mcu.rivals.off", "Rivals leave heroes alone on this server. To bring them back: /mcu rivals on", "Les rivaux laissent les héros tranquilles sur ce serveur. Pour les faire revenir : /mcu rivals on");
		add("message.mcu.rivals.forgotten", "You and your rivals have never met", "Vos rivaux et vous ne vous êtes jamais rencontrés");
		add("message.mcu.rivals.nobody", "Nobody came: unknown rival, or no room around you under the open sky", "Personne n'est venu : rival inconnu, ou pas de place autour de vous à ciel ouvert");
		add("message.mcu.whiplash.torn", "He has torn it off: %s. Pick it up", "Il vous l'a arraché : %s. Ramassez-le");
		add("message.mcu.points_won", "+%s skill points: %s", "+%s points de compétence : %s");
		add("message.mcu.point_won", "+1 skill point: %s", "+1 point de compétence : %s");
		crossbones();
		whiplash();
		mordo();
		abomination();
		killmonger();
	}

	/** Everything a rival has, but for his three missions. @param said English then French: the first meeting, the second, the duel, a revenge, his two flights, and once beaten */
	private static void rival(String id, String en, String fr, String enWarn, String frWarn, String enSecond, String frSecond, String enTrophy, String frTrophy, String... said) {
		add("entity.mcu." + id, en, fr);
		add("alert.mcu." + id, enWarn, frWarn);
		add("alert.mcu." + id + ".text", en + " is coming for you: get ready to fight", fr + " vient pour vous : préparez-vous à vous battre");
		add("alert.mcu." + id + "_2", en + " no longer holds back", fr + " ne se retient plus");
		add("alert.mcu." + id + "_2.text", enSecond, frSecond);
		add("alert.mcu." + id + "_3", en + " is beaten", fr + " est vaincu");
		add("alert.mcu." + id + "_3.text", "He is on his knees. He will remember it", "Il est à genoux. Il s'en souviendra");
		String[] when = {"comes.0", "comes.1", "comes.2", "comes.3", "flees.0", "flees.1", "beaten"};
		for (int i = 0; i < when.length; i++) add("story.mcu." + id + "." + when[i], said[2 * i], said[2 * i + 1]);
		add("item.mcu.trophy_" + id + "_helmet", enTrophy, frTrophy);
		add("tooltip.mcu.trophy_" + id + "_helmet", "Taken from " + en + ". Worn on the head or in the hero equipment, for the looks", "Pris à " + fr + ". Se porte sur la tête ou dans l'équipement de héros, pour l'allure");
	}

	/** His three missions. @param words English then French: title, name, description and goals of each */
	private static void story(String id, String en, String fr, String[] trail, String[] trial, String[] duel) {
		String act = "rival_" + id;
		add("story.mcu." + act, en, fr);
		mission(act, "trail", trail[0], trail[1], trail[2], trail[3], trail[4], trail[5], "Be out in the open when he comes, and hurt him enough", "Être à découvert quand il viendra, et le blesser assez");
		mission(act, "trial", trial[0], trial[1], trial[2], trial[3], trial[4], trial[5], "Push him back again, out in the open", "Le repousser encore, à découvert");
		mission(act, "duel", duel[0], duel[1], duel[2], duel[3], duel[4], duel[5]);
	}

	private static void crossbones() {
		rival("crossbones", "Crossbones", "Crossbones", "Pistons, behind you", "Des pistons, derrière vous",
				"His fists go two by two, and the ground shakes", "Il frappe le sol, et il ne s'arrête plus",
				"Mask of Crossbones", "Masque de Crossbones",
				"So you are the one they gave the serum to. They could have asked me.", "Alors c'est à vous qu'ils ont donné le sérum. Ils auraient pu me demander.",
				"I have had time to think about your little tricks.", "J'ai eu le temps de réfléchir à vos petits tours.",
				"No more running. This is for the building you dropped on my face.", "Fini de courir. Ça, c'est pour l'immeuble que vous m'avez fait tomber sur la figure.",
				"Did you miss me?", "Je vous ai manqué ?",
				"Not bad, for something out of a bottle. We will meet again.", "Pas mal, pour quelqu'un sorti d'une fiole. On se reverra.",
				"Keep your shield up. It will not help.", "Gardez votre bouclier levé. Ça ne servira à rien.",
				"Order only comes through pain... I taught you that much.", "L'ordre ne vient que par la douleur... Je vous aurai au moins appris ça.");
		story("crossbones", "Rival: Crossbones", "Rival : Crossbones",
				new String[]{"The Man Without a Serum", "L'homme sans sérum", "Somebody is asking about you in the outposts of HYDRA. He wears a skull on his face, and pistons on his fists.",
						"Quelqu'un pose des questions sur vous dans les avant-postes d'HYDRA. Il porte un crâne sur le visage, et des pistons aux poings.",
						"Look around a HYDRA outpost", "Fouiller un avant-poste d'HYDRA"},
				new String[]{"Without a Break", "Sans reprendre son souffle", "Rumlow says you need rest. Beat one enemy after the other, less than ten seconds apart.",
						"Rumlow dit que vous vous fatiguez. Battez vos ennemis l'un après l'autre, à moins de dix secondes d'intervalle.",
						"Beat enemies less than ten seconds after the one before", "Vaincre des ennemis moins de dix secondes après le précédent"},
				new String[]{"Shield Against Piston", "Bouclier contre piston", "He is waiting for you near a HYDRA fortress, out in the open. No guard holds his fists: dodge.",
						"Il vous attend près d'une forteresse d'HYDRA, à découvert. Aucune garde ne tient devant ses poings : esquivez.",
						"Beat Crossbones near a HYDRA fortress, out in the open", "Vaincre Crossbones près d'une forteresse d'HYDRA, à découvert"});
	}

	private static void whiplash() {
		rival("whiplash", "Whiplash", "Whiplash", "The air crackles", "L'air crépite",
				"Two whips at once: keep away when he spins", "Les deux fouets à la fois : écartez-vous quand il tourne",
				"Goggles of Whiplash", "Lunettes de Whiplash",
				"My father drew that reactor. You wear it like jewellery.", "Mon père a dessiné ce réacteur. Vous le portez comme un bijou.",
				"I have a new suit. Yours is mine too, in a moment.", "J'ai de nouveaux fouets. Et bientôt, j'aurai aussi votre armure.",
				"If you can make God bleed, people stop believing in Him. Come and bleed.", "Si on peut faire saigner Dieu, on cesse de croire en lui. Venez saigner.",
				"You look tired. Is your battery low?", "Vous avez l'air fatigué. La batterie est faible ?",
				"You lose. I have seen how it opens.", "Vous avez perdu. J'ai vu comment elle s'ouvre.",
				"One more plate, and I will have all of it.", "Encore une plaque, et je l'aurai tout entière.",
				"...You lose, all the same.", "...Vous avez perdu quand même.");
		story("whiplash", "Rival: Whiplash", "Rival : Whiplash",
				new String[]{"A Matter of Fathers", "Une histoire de pères", "Somebody is building a reactor out of what HYDRA throws away. There may be drawings left in one of their laboratories.",
						"Quelqu'un fabrique un réacteur avec ce qu'HYDRA jette. Il reste peut-être des dessins dans un de leurs laboratoires.",
						"Look around a HYDRA laboratory", "Fouiller un laboratoire d'HYDRA"},
				new String[]{"Off the Ground", "Sans toucher terre", "Vanko fights on the ground. Show him what he cannot do: beat enemies in your suit, without touching the ground.",
						"Vanko se bat au sol. Montrez-lui ce qu'il ne sait pas faire : battez des ennemis en armure, sans toucher terre.",
						"Beat enemies in a suit, off the ground", "Vaincre des ennemis en armure, sans toucher terre"},
				new String[]{"Two Reactors", "Deux réacteurs", "He is waiting for you near a drone factory, out in the open. His whips drain your suit, and tear a piece off: pick it up, only you can.",
						"Il vous attend près d'une usine de drones, à découvert. Ses fouets vident votre armure et en arrachent une pièce : ramassez-la, vous seul le pouvez.",
						"Beat Whiplash near a drone factory, out in the open", "Vaincre Whiplash près d'une usine de drones, à découvert"});
	}

	private static void mordo() {
		rival("mordo", "Mordo", "Mordo", "The bill comes due", "L'addition arrive",
				"More bolts, and his staff breaks every shield", "Plus de projectiles, et son bâton brise tous les boucliers",
				"Hood of Mordo", "Capuche de Mordo",
				"You break the laws of nature, and call it magic. Somebody has to pay.", "Vous violez les lois de la nature, et vous appelez ça de la magie. Il faut que quelqu'un paie.",
				"Still opening doors? I will close them all.", "Vous ouvrez encore des portes ? Je les fermerai toutes.",
				"Too many sorcerers. Today there will be one less.", "Il y a trop de sorciers. Aujourd'hui, il y en aura un de moins.",
				"The bill comes due. Always.", "L'addition finit toujours par arriver.",
				"You have learnt a lot. Not what matters.", "Vous avez beaucoup appris. Pas l'essentiel.",
				"I know your spells now. All of them.", "Je connais vos sorts, maintenant. Tous.",
				"...And who will make you pay, when I am gone?", "...Et qui vous fera payer, quand je ne serai plus là ?");
		story("mordo", "Rival: Mordo", "Rival : Mordo",
				new String[]{"Too Many Sorcerers", "Trop de sorciers", "A sorcerer in green takes their powers back from those who use them. He was seen near a shrine of the Tesseract.",
						"Un sorcier vêtu de vert reprend leurs pouvoirs à ceux qui s'en servent. On l'a vu près d'un sanctuaire du Tesseract.",
						"Look around a Tesseract shrine", "Fouiller un sanctuaire du Tesseract"},
				new String[]{"Discipline", "Discipline", "Mordo says you lack discipline. Beat enemies without being hurt: a wound, and none counts for twenty seconds.",
						"Mordo dit que vous manquez de discipline. Battez des ennemis sans être blessé : à la moindre blessure, plus aucun ne compte pendant vingt secondes.",
						"Beat enemies, unhurt for twenty seconds", "Vaincre des ennemis, sans blessure depuis vingt secondes"},
				new String[]{"The Bill", "L'addition", "He is waiting for you near a Sanctum, out in the open. He closes portals and breaks shields, and the air carries him as high as you.",
						"Il vous attend près d'un Sanctum, à découvert. Il ferme les portails et brise les boucliers, et l'air le porte aussi haut que vous.",
						"Beat Mordo near a Sanctum, out in the open", "Vaincre Mordo près d'un Sanctum, à découvert"});
	}

	private static void abomination() {
		rival("abomination", "Abomination", "L'Abomination", "The ground shakes", "Le sol tremble",
				"He strikes wider, and throws two rocks in a row", "Il frappe plus large, et lance parfois deux rochers de suite",
				"Crest of the Abomination", "Crête de l'Abomination",
				"Is that all? Give me a real fight.", "C'est tout ? Donnez-moi un vrai combat.",
				"I feel stronger every day. Do you?", "Je suis plus fort chaque jour. Et vous ?",
				"There is only room for one of us.", "Il n'y a de la place que pour un seul d'entre nous.",
				"Come on. Get angry.", "Allez. Mettez-vous en colère.",
				"Now that was a hit. Do it again, some day.", "Ça, c'était un coup. Il faudra recommencer.",
				"I will find more of it. More of everything. Then I will find you.", "J'en trouverai plus. Toujours plus. Et puis je vous trouverai.",
				"...Finish it... No? You will be sorry.", "...Finissez-en... Non ? Vous le regretterez.");
		story("abomination", "Rival: Abomination", "Rival : L'Abomination",
				new String[]{"A Soldier Who Wanted More", "Un soldat qui en voulait plus", "A soldier took what made you, and then took more. His file is somewhere in a Pegasus centre.",
						"Un soldat a pris ce qui vous a fait, puis il en a repris. Son dossier est quelque part dans un centre Pegasus.",
						"Look around a Pegasus centre", "Fouiller un centre Pegasus"},
				new String[]{"Always Angry", "Toujours en colère", "Blonsky never turns back into a man. Show him what you do with it: beat enemies as Hulk.",
						"Blonsky ne redevient jamais un homme. Montrez-lui ce que vous en faites : battez des ennemis en étant Hulk.",
						"Beat enemies as Hulk", "Vaincre des ennemis en étant Hulk"},
				new String[]{"Hulk Against Hulk", "Hulk contre Hulk", "He is waiting for you near the crater of a hammer, out in the open. He strikes harder than anybody, but slowly: watch his arms.",
						"Il vous attend près du cratère d'un marteau, à découvert. Personne ne frappe plus fort, mais il est lent : regardez ses bras.",
						"Beat the Abomination near the crater of Mjolnir, out in the open", "Vaincre l'Abomination près du cratère de Mjolnir, à découvert"});
	}

	private static void killmonger() {
		rival("killmonger", "Killmonger", "Killmonger", "A golden panther", "Une panthère d'or",
				"Faster claws. His suit gives your blows back: step away when it glows", "Des griffes plus rapides. Son armure rend vos coups : écartez-vous quand elle brille",
				"Mask of the Golden Jaguar", "Masque du Jaguar d'or",
				"Is this your king? I have come for what is mine.", "C'est lui, votre roi ? Je viens prendre ce qui est à moi.",
				"I have trained for this all my life. You were born with it.", "Je me suis entraîné toute ma vie pour ça. Vous, vous êtes né avec.",
				"By the law of the challenge: you, me, and nobody in between.", "Par la loi du défi : vous, moi, et personne entre nous.",
				"What is up, cousin?", "Ça va, cousin ?",
				"All right, you can fight. I will take the throne another day.", "D'accord, vous savez vous battre. Je prendrai le trône un autre jour.",
				"My suit remembers every one of your blows. So do I.", "Mon armure se souvient de chacun de vos coups. Moi aussi.",
				"...It is beautiful, up there. My father said it was.", "...C'est beau, là-haut. Mon père me l'avait dit.");
		story("killmonger", "Rival: Killmonger", "Rival : Killmonger",
				new String[]{"The Other Heir", "L'autre héritier", "Somebody sells vibranium from Wakanda to HYDRA, and wants more than money. One of their bases must keep a trace of him.",
						"Quelqu'un vend à HYDRA du vibranium du Wakanda, et il veut plus que de l'argent. Une de leurs bases doit garder sa trace.",
						"Look around a HYDRA base", "Fouiller une base d'HYDRA"},
				new String[]{"The Way of the Panther", "La manière de la panthère", "Killmonger strikes from the front, for all to see. A panther is not seen at all: beat enemies from behind.",
						"Killmonger frappe de face, pour qu'on le voie. Une panthère, on ne la voit pas : battez des ennemis dans leur dos.",
						"Beat enemies from behind", "Vaincre des ennemis dans leur dos"},
				new String[]{"The Challenge", "Le défi", "He is waiting for you near a vibranium meteorite, out in the open. The more you hit him, the harder his suit gives it back.",
						"Il vous attend près d'une météorite de vibranium, à découvert. Plus vous le frappez, plus son armure vous le rend.",
						"Beat Killmonger near a vibranium meteorite, out in the open", "Vaincre Killmonger près d'une météorite de vibranium, à découvert"});
	}
}
