package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;
import static com.mcumod.client.datagen.McuTranslations.advancement;
import static com.mcumod.client.datagen.McuTranslations.skill;

/** What a symbiote says, and what is said of it. */
final class SymbioteTexts {

	private SymbioteTexts() {
	}

	/** Three ways to say the same, English then French. */
	private static void says(String what, String... lines) {
		for (int i = 0; i < 3; i++) add("symbiote.mcu." + what + "." + (i + 1), lines[2 * i], lines[2 * i + 1]);
	}

	static void write() {
		add("entity.mcu.symbiote_mass", "Symbiote", "Symbiote");
		add("entity.mcu.carnage", "Carnage", "Carnage");
		add("symbiote.mcu.says", "§8[Symbiote]§r %s", "§8[Symbiote]§r %s");
		says("joins", "Ah. A warm one. We will get along.", "Ah. Un corps bien chaud. Nous allons nous entendre.",
				"Do not move. There. Now we are one.", "Ne bouge pas. Voilà. Nous ne faisons plus qu'un.",
				"We have waited so long in that rock. We are hungry.", "Nous avons attendu si longtemps dans ce caillou. Nous avons faim.");
		says("leaves", "The bells! You did that on purpose!", "Les cloches ! Tu l'as fait exprès !",
				"Enough! We are leaving. You will miss us.", "Assez ! Nous partons. Nous te manquerons.",
				"Ungrateful. We will find better.", "Ingrat. Nous trouverons mieux.");
		says("hungry", "We are hungry. Meat, or something that runs.", "Nous avons faim. De la viande, ou quelque chose qui court.",
				"When do we eat?", "On mange quand ?",
				"Feed us. Or we will help ourselves.", "Nourris-nous. Ou nous nous servirons.");
		says("calls", "Let us out. We would make short work of them.", "Laisse-nous sortir. Ils ne feraient pas long feu.",
				"They hit us! Call us!", "Ils nous frappent ! Appelle-nous !",
				"Why do we stay under? Let us fight.", "Pourquoi rester dessous ? Laisse-nous nous battre.");
		says("decides", "You were too slow. We took it.", "Tu étais trop lent. Nous l'avons pris.",
				"That one. Now.", "Celui-là. Maintenant.",
				"Do not look. It will be quick.", "Ne regarde pas. Ce sera rapide.");
		says("fire", "Fire! Get us out of here!", "Du feu ! Sors-nous de là !",
				"It burns! Water, quick!", "Ça brûle ! De l'eau, vite !",
				"Not the fire!", "Pas le feu !");
		says("sound", "That noise! Make it stop!", "Ce bruit ! Fais-le cesser !",
				"Our head! Get away from it!", "Notre tête ! Éloigne-toi !",
				"Anything but that sound!", "Tout sauf ce son !");
		says("full", "We could not eat another bite. Well. One.", "Nous n'avalerions plus rien. Enfin. Juste un.",
				"You spoil us. Something is growing.", "Tu nous gâtes. Quelque chose grandit.",
				"Still more? Careful what you feed.", "Encore ? Attention à ce que tu nourris.");
		says("birth", "We told you it was too much. He is not like us.", "Nous t'avions dit que c'était trop. Il n'est pas comme nous.",
				"Our child. We have to kill it.", "Notre enfant. Il faut le tuer.",
				"The red one. Ring a bell, quick!", "Le rouge. Une cloche, vite !");
		add("message.mcu.symbiote.key", "%s: lets the symbiote out, or back in. Crouching: your helmet.", "%s : faire sortir ou rentrer le symbiote. Accroupi : votre casque.");
		add("message.mcu.symbiote.stunned", "The symbiote is still hurt: it will not come out yet", "Le symbiote a encore mal : il ne sortira pas tout de suite");
		add("message.mcu.symbiote.empty", "The symbiote is too weak to come out: feed it", "Le symbiote est trop faible pour sortir : nourrissez-le");
		add("message.mcu.symbiote.busy", "Not while you are doing something else", "Pas pendant que vous faites autre chose");
		add("message.mcu.symbiote.armour", "It cannot come out over an Iron Man armour", "Il ne peut pas sortir par-dessus une armure d'Iron Man");
		add("message.mcu.symbiote.strong", "Still too strong to be eaten: weaken it first", "Encore trop fort pour être dévoré : affaiblissez-le d'abord");
		skill("symbiote_claws", "Claws", "Griffes", "Two blows of its claws, then a blade that reaches further", "Deux coups de griffes, puis une lame qui porte plus loin");
		skill("symbiote_lash", "Tendril", "Tentacule", "Brings back whoever it seizes; takes you to a wall, or to somebody too heavy to come. Costs 3 food.", "Ramène qui il saisit ; vous tire vers un mur, ou vers qui est trop lourd pour venir. Coûte 3 de faim.");
		skill("symbiote_shield", "Living Shield", "Bouclier de matière", "Hold: 70% less damage from the front, and no shot goes through. Costs 1.5 food per second.", "Maintenir : 70 % de dégâts en moins de face, et aucun tir ne passe. Coûte 1,5 de faim par seconde.");
		skill("symbiote_spikes", "Eruption", "Éruption", "Spikes burst out of the whole body, 5 blocks around. Costs 15 food.", "Des pointes jaillissent de tout le corps, à 5 blocs à la ronde. Coûte 15 de faim.");
		skill("symbiote_devour", "Devour", "Dévorer", "Eats whole an enemy with less than 30% of its health: it feeds the symbiote and heals you", "Avale un ennemi à moins de 30 % de sa vie : cela nourrit le symbiote et vous soigne");
		add("alert.mcu.carnage_1", "Carnage is born", "Carnage est né");
		add("alert.mcu.carnage_1.text", "Fed too much, the symbiote had a child. Fire and bells hurt him.", "Trop nourri, le symbiote a eu un enfant. Le feu et les cloches lui font mal.");
		add("alert.mcu.carnage_2", "Carnage goes wild", "Carnage se déchaîne");
		add("alert.mcu.carnage_2.text", "He strikes twice, and each wound mends him.", "Il frappe deux fois, et chaque blessure le soigne.");
		advancement("symbiote", "We", "Nous", "Let the symbiote of a black meteorite jump on you, in a dark forest", "Laissez le symbiote d'une météorite noire vous sauter dessus, dans une forêt sombre");
		advancement("carnage", "Bad Blood", "Mauvais sang", "Beat Carnage, born of a symbiote fed too much", "Battez Carnage, né d'un symbiote trop nourri");
	}
}
