package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;
import static com.mcumod.client.datagen.McuTranslations.skill;
import static com.mcumod.client.datagen.RogersTexts.mission;
import static com.mcumod.client.datagen.RogersTexts.said;

/** Texts of the Winter Soldier, of the two missions he is the end of, and of his serum. */
final class WinterTexts {

	private WinterTexts() {
	}

	static void write() {
		add("entity.mcu.winter_soldier", "The Winter Soldier", "Le Soldat de l'hiver");
		add("entity.mcu.bucky_barnes", "Bucky Barnes", "Bucky Barnes");
		add("alert.mcu.winter_soldier", "Somebody is following you", "Quelqu'un vous suit");
		add("alert.mcu.winter_soldier.text", "The Winter Soldier is coming: get ready to fight", "Le Soldat de l'hiver arrive : préparez-vous à vous battre");
		add("alert.mcu.winter_soldier_2", "He no longer holds back", "Il ne se retient plus");
		add("alert.mcu.winter_soldier_2.text", "Longer bursts, less rest. No guard stops his metal fist", "Des rafales plus longues, moins de répit. Aucune garde n'arrête son poing de métal");
		add("alert.mcu.winter_soldier_3", "The Winter Soldier is on his knees", "Le Soldat de l'hiver est à genoux");
		add("alert.mcu.winter_soldier_3.text", "Go and talk to him before he leaves", "Allez lui parler avant qu'il ne parte");
		add("message.mcu.winter_soldier.seen", "A man with a metal arm. He is gone", "Un homme au bras de métal. Il a disparu");
		add("message.mcu.winter_soldier.gone", "The Winter Soldier slips away. He will be back, another time", "Le Soldat de l'hiver s'éclipse. Il reviendra, une autre fois");
		add("story.mcu.winter_soldier.saved", "...Bucky. You called me Bucky. There was a train, and snow. Take this, it is what they gave me. I do not want it near me any more.",
				"...Bucky. Vous m'avez appelé Bucky. Il y avait un train, et de la neige. Prenez ça, c'est ce qu'ils m'ont donné. Je n'en veux plus près de moi.");
		add("story.mcu.winter_soldier.kept", "...Ready to comply.", "...Prêt à obéir.");
		add("story.mcu.barnes.hydra", "I remember every one of you. Go, before I start counting.", "Je me souviens de chacun de vous. Partez, avant que je me mette à compter.");
		add("story.mcu.barnes.serum", "You gave it up? Good for you. If you ever need it again, here. Be careful with it.", "Vous y avez renoncé ? Tant mieux pour vous. Si vous en avez encore besoin, tenez. Faites attention.");
		add("story.mcu.zemo.serum", "You have lost what I entrusted to you. Here is another vial. I am a patient man.", "Vous avez perdu ce que je vous avais confié. Voici une autre fiole. Je suis un homme patient.");
		String[] idle = {
				"Steve tells me I used to be the charming one.", "Steve me dit qu'avant, c'était moi le charmeur.",
				"I sleep better on the floor. Do not ask.", "Je dors mieux par terre. Ne demandez pas.",
				"The arm is cold in winter. Very funny, I know.", "Le bras est froid en hiver. Très drôle, je sais.",
				"You could have left me on my knees. I will not forget that you did not.", "Vous auriez pu me laisser à genoux. Je n'oublierai pas que vous ne l'avez pas fait."};
		for (int i = 0; i < idle.length; i += 2) add("story.mcu.barnes.idle." + i / 2, idle[i], idle[i + 1]);
		ghost();
		orders();
		power();
	}

	private static void ghost() {
		add("story.mcu.ghost", "The Ghost", "Le fantôme");
		mission("ghost", "shadow", "A Ghost Story", "Une histoire de fantôme",
				"Captain America is looking for somebody nobody believes in. He only comes out at night.", "Captain America cherche quelqu'un à qui personne ne croit. Il ne sort que la nuit.",
				"Talk to Captain America", "Parler à Captain America", "At night, in the open, look at the one who is watching you", "La nuit, à découvert, regarder celui qui vous observe",
				"Report to Captain America", "Faire votre rapport à Captain America");
		said("ghost", "shadow", "Most of our people do not believe he exists. Those who do call him the Winter Soldier. If he is after you, he will watch you first, at night, from far away. Look around you, and tell me what you see.",
				"La plupart des nôtres ne croient pas qu'il existe. Les autres l'appellent le Soldat de l'hiver. S'il en a après vous, il vous observera d'abord, la nuit, de loin. Regardez autour de vous, et dites-moi ce que vous voyez.",
				"At night, under the open sky. Listen for the bolt of a rifle, look for a glint of metal. He leaves as soon as you look straight at him.",
				"La nuit, à ciel ouvert. Écoutez la culasse d'un fusil, cherchez un éclat de métal. Il part dès que vous le regardez en face.",
				"A metal arm... and his face? Never mind. I knew a man who fell from a train, in 1945. I went back for his body. There was none.",
				"Un bras de métal... et son visage ? Peu importe. J'ai connu un homme tombé d'un train, en 1945. Je suis retourné chercher son corps. Il n'y en avait pas.");
		mission("ghost", "friend", "Until the End of the Line", "Jusqu'au bout de la route",
				"He will come for you now. Beat him, and when he is on his knees, call him by his name.", "Maintenant, il viendra pour vous. Battez-le, et quand il sera à genoux, appelez-le par son nom.",
				"Beat the Winter Soldier, at night, far from any home", "Vaincre le Soldat de l'hiver, la nuit, loin de toute maison", "Talk to him while he is on his knees", "Lui parler tant qu'il est à genoux",
				"Report to Captain America", "Faire votre rapport à Captain America");
		said("ghost", "friend", "His name is Bucky. He is my friend, and he does not know it. He will come at night, in the open, far from homes. Do not trust your shield: he throws them back, and no guard holds his fist. When he falls to his knees, talk to him.",
				"Il s'appelle Bucky. C'est mon ami, et il ne le sait pas. Il viendra la nuit, à découvert, loin des maisons. Ne comptez pas sur votre bouclier : il les renvoie, et aucune garde ne tient devant son poing. Quand il tombera à genoux, parlez-lui.",
				"He never comes near a home, nor near where this world begins. Walk away from everything, at night, and wait for him.",
				"Il ne vient jamais près d'une maison, ni près de là où ce monde commence. Éloignez-vous de tout, la nuit, et attendez-le.",
				"He said my name? ...Thank you. He will find his way here, in his own time. And so will you, always.",
				"Il a dit mon nom ? ...Merci. Il trouvera le chemin jusqu'ici, quand il sera prêt. Et vous aussi, toujours.");
	}

	private static void orders() {
		add("story.mcu.ghost_orders", "The Ghost, for HYDRA", "Le fantôme, pour HYDRA");
		mission("ghost_orders", "shadow", "Lost Property", "Objet perdu",
				"Zemo has mislaid something. It has a metal arm, and it only comes out at night.", "Zemo a égaré quelque chose. Cela a un bras de métal, et ne sort que la nuit.",
				"Talk to Zemo", "Parler à Zemo", "At night, in the open, look at the one who is watching you", "La nuit, à découvert, regarder celui qui vous observe",
				"Report to Zemo", "Faire votre rapport à Zemo");
		said("ghost_orders", "shadow", "Fifty years of work, and he walked out of his cell. He still follows people; it is all he knows how to do. Go out at night, under the open sky, and let him look at you. Then look back.",
				"Cinquante ans de travail, et il est sorti de sa cellule. Il suit encore les gens ; c'est tout ce qu'il sait faire. Sortez la nuit, à ciel ouvert, et laissez-le vous regarder. Puis regardez-le.",
				"The bolt of a rifle, a glint of metal, far away. He leaves as soon as you look straight at him. A bad habit we taught him.",
				"La culasse d'un fusil, un éclat de métal, au loin. Il part dès qu'on le regarde en face. Une mauvaise habitude, de notre faute.",
				"Then he has not gone far. Weapons always come back to the hand that made them.", "Alors il n'est pas allé loin. Les armes reviennent toujours à la main qui les a faites.");
		mission("ghost_orders", "friend", "Ten Words", "Dix mots",
				"He will come for you now. Beat him, and when he is on his knees, say the words.", "Maintenant, il viendra pour vous. Battez-le, et quand il sera à genoux, dites les mots.",
				"Beat the Winter Soldier, at night, far from any home", "Vaincre le Soldat de l'hiver, la nuit, loin de toute maison", "Talk to him while he is on his knees", "Lui parler tant qu'il est à genoux",
				"Report to Zemo", "Faire votre rapport à Zemo");
		said("ghost_orders", "friend", "He does not know a friend from a target. Beat him first: at night, in the open, far from homes. He throws shields back, and no guard holds his fist. On his knees, he will listen. Ten words are enough.",
				"Il ne distingue pas un ami d'une cible. Battez-le d'abord : la nuit, à découvert, loin des maisons. Il renvoie les boucliers, et aucune garde ne tient devant son poing. À genoux, il écoutera. Dix mots suffisent.",
				"He avoids homes, and the place where this world begins. Walk away from everything, at night, and wait.", "Il évite les maisons, et l'endroit où ce monde commence. Éloignez-vous de tout, la nuit, et attendez.",
				"Good morning, soldier. And well done to you. The serum is yours: I have the recipe.", "Bonjour, soldat. Et bravo à vous. Le sérum est à vous : j'ai la recette.");
	}

	private static void power() {
		add("hero_path.mcu.winter_soldier", "Winter Soldier", "Soldat de l'hiver");
		add("item.mcu.winter_serum", "Winter Serum", "Sérum de l'hiver");
		add("tooltip.mcu.winter_serum", "Makes you a Winter Soldier. If you are another Super Soldier: level kept, skill points given back", "Fait de vous un Soldat de l'hiver. Si vous êtes un autre Super-soldat : niveau gardé, points de compétence rendus");
		add("message.mcu.serum.winter", "You are a Winter Soldier now. Your level is kept, your skill points are given back.", "Vous voilà Soldat de l'hiver. Votre niveau est gardé, vos points de compétence vous sont rendus.");

		add("skill.mcu.soldier_charge.winter_soldier", "Hold: rush forward, knife in hand. The higher your rage, the deeper it cuts", "Maintenir : foncez, le couteau à la main. Plus votre rage est haute, plus il entaille");
		skill("winter_fist", "Metal Fist", "Poing de métal", "A blow that breaks any guard: a raised shield is useless for five seconds. Each blow you give or take raises your rage: up to 25% more damage, but 15% more taken",
				"Un coup qui brise toute garde : un bouclier levé ne sert plus à rien pendant cinq secondes. Chaque coup donné ou reçu fait monter votre rage : jusqu'à 25 % de dégâts en plus, mais 15 % de plus reçus");
		skill("winter_hard_fist", "Vibranium Knuckles", "Phalanges de vibranium", "The Metal Fist hits 10% harder per rank", "Le Poing de métal frappe 10 % plus fort par rang");
		skill("winter_catch", "Catch", "Interception", "For one second, your metal hand catches what is thrown or shot at you from ahead, and sends it back", "Pendant une seconde, votre main de métal attrape ce qu'on vous lance ou vous tire de face, et le renvoie");
		skill("winter_cold", "Cryosleep", "Cryosommeil", "Cold and falls deal 70% less damage to you", "Le froid et les chutes vous font 70 % de dégâts en moins");
		skill("winter_hurl", "Throw", "Projection", "Grab the enemy in front of you and throw them far away. They knock over whoever is behind", "Empoignez l'ennemi devant vous et jetez-le au loin. Il renverse ceux qui sont derrière");

		skill("winter_ghost", "Ghost", "Fantôme", "Your blows and shots from behind deal 25% more damage", "Vos coups et vos tirs dans le dos font 25 % de dégâts en plus");
		skill("winter_smoke", "Smoke Grenade", "Grenade fumigène", "You vanish in the smoke for four seconds, or until you strike", "Vous disparaissez dans la fumée pendant quatre secondes, ou jusqu'à ce que vous frappiez");
		skill("winter_thick_smoke", "Thick Smoke", "Fumée épaisse", "You stay hidden one second longer per rank", "Vous restez caché une seconde de plus par rang");
		skill("winter_first_blade", "First Blade", "Première lame", "The first blow out of the smoke deals 80% more damage", "Le premier coup qui sort de la fumée fait 80 % de dégâts en plus");

		skill("winter_fury", "Winter's Fist", "Poing de l'hiver", "Your rage falls twice as slowly", "Votre rage retombe deux fois moins vite");
		skill("winter_quake", "Ground Blow", "Coup au sol", "Your fist into the ground: everybody around is hurt and thrown back, the more so the higher your rage", "Votre poing dans le sol : tous ceux qui vous entourent sont blessés et repoussés, d'autant plus que votre rage est haute");
		skill("winter_wide_quake", "Shockwave", "Onde de choc", "The Ground Blow reaches half a block further per rank", "Le Coup au sol porte un demi-bloc plus loin par rang");
		skill("winter_unstoppable", "Unstoppable", "Inarrêtable", "At full rage, the Metal Fist hits everybody in front of you, and armor does not stop it", "Rage au plus haut, le Poing de métal touche tous ceux qui sont devant vous, et l'armure ne l'arrête pas");
	}
}
