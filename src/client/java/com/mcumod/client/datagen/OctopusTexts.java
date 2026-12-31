package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;
import static com.mcumod.client.datagen.McuTranslations.skill;

/** Texts of the mechanical arms, and of what one does with them. */
final class OctopusTexts {

	private OctopusTexts() {
	}

	static void write() {
		add("item.mcu.octopus_arms", "Octopus Harness", "Harnais Octopus");
		add("item.mcu.mechanical_arm", "Mechanical Arm", "Bras mécanique");
		add("item.mcu.arm_harness", "Titanium Harness", "Harnais de titane");
		add("tooltip.mcu.octopus_arms", "Four arms, worn on the back in the hero equipment. Stand on your charging station to fill them", "Quatre bras, à porter dans le dos dans l'équipement de héros. Tenez-vous sur votre station de charge pour les recharger");
		add("message.mcu.octopus_arms.no_room", "What you wear leaves no room on your back for the arms", "Ce que vous portez ne laisse pas de place aux bras dans votre dos");

		add("hero_path.mcu.octopus", "Doctor Octopus", "Docteur Octopus");
		add("start.mcu.octopus.desc", "Four mechanical arms on the back: they strike, seize, dig, protect you and carry you over the ground.", "Quatre bras mécaniques dans le dos : ils frappent, saisissent, creusent, vous protègent et vous portent au-dessus du sol.");
		skill("claw_strike", "Claw strike", "Coup de pince", "A free claw strikes what you look at, 5 blocks away at most. Press again: each strikes in its turn", "Une pince libre frappe ce que vous regardez, à 5 blocs au plus. Appuyez encore : chacune frappe à son tour");
		skill("claw_grab", "Grab and throw", "Saisir et lancer", "A claw holds an enemy off the ground, 7 blocks away at most; again: throws it where you look. Also brings back items; crouching, only these", "Une pince tient un ennemi au-dessus du sol, à 7 blocs au plus ; encore : elle le lance où vous regardez. Rapporte aussi les objets ; accroupi, seulement eux");
		skill("arms_lift", "Stand up", "Se soulever", "Jump twice: the arms carry you. Jump to go up, crouch to go down, up to 4 blocks. Along a wall, they climb. Jump twice again: they put you down. Its key folds them away", "Sautez deux fois : les bras vous portent. Sautez pour monter, accroupissez-vous pour descendre, jusqu'à 4 blocs. Le long d'un mur, ils grimpent. Sautez encore deux fois : ils vous reposent. Sa touche les range");
		skill("arms_stow", "Fold away the arms", "Ranger les bras", "The arms go into the harness, where nobody sees them and where they do nothing. Again, or as soon as you strike, seize or jump twice: they come out", "Les bras rentrent dans le harnais : on ne les voit plus, et ils ne font plus rien. Encore, ou dès que vous frappez, saisissez ou sautez deux fois : ils ressortent");
		skill("long_arms", "Long arms", "Longs bras", "They carry you 4 blocks higher per rank: 8, 12, then 16", "Ils vous portent 4 blocs plus haut par rang : 8, 12, puis 16");
		skill("claw_ward", "Protection", "Protection", "By themselves, free claws stop projectiles and take a third off blows. Each then rests for a second and a half", "D'elles-mêmes, les pinces libres arrêtent les projectiles et ôtent un tiers des coups. Chacune se repose ensuite une seconde et demie");
		skill("arms_guard", "Guard", "Garde", "Hold: two arms cross in front of you and stop almost everything. You walk slowly", "Maintenir : deux bras se croisent devant vous et arrêtent presque tout. Vous marchez lentement");
		skill("claw_dig", "Digging", "Creuser", "Free claws dig with you: bare hands are worth an iron tool, and each claw makes a tool 20% faster", "Les pinces libres creusent avec vous : à mains nues, elles valent un outil en fer, et chacune accélère un outil de 20 %");
		skill("octopus_might", "Heavy claws", "Pinces lourdes", "+15% damage per rank", "+15 % de dégâts par rang");
		skill("octopus_battery", "Thrifty motors", "Moteurs économes", "-12% energy per rank", "-12 % d'énergie par rang");
		skill("octopus_engineer", "Engineer", "Ingénieur", "Dig 3 by 3, one block when crouching, and claws bring back what falls within 6 blocks. But blows -15%", "Creusez en 3 × 3, un seul bloc accroupi, et les pinces rapportent ce qui tombe à moins de 6 blocs. Mais coups -15 %");
		skill("free_arms", "Free arms", "Bras libres", "For 12 seconds, two arms fight whoever attacks you by themselves", "Pendant 12 secondes, deux bras se battent seuls contre qui vous attaque");
		skill("arms_overtime", "Overtime", "Heures supplémentaires", "Free arms last 2 seconds longer per rank", "Les bras libres durent 2 secondes de plus par rang");
		skill("mending_arms", "Mending arms", "Bras réparateurs", "The arms slowly heal you and friends within 4 blocks, and mend metal suits a little", "Les bras vous soignent lentement, ainsi que vos amis à moins de 4 blocs, et réparent un peu les armures de métal");
		skill("steel_grip", "Steel grip", "Poigne d'acier", "Up to four claws strike in a row. But energy is spent 20% faster", "Jusqu'à quatre pinces frappent d'affilée. Mais l'énergie se dépense 20 % plus vite");
		skill("steel_embrace", "Embrace", "Étreinte", "Squeezes the enemy a claw holds for 3 seconds: it can do nothing meanwhile", "Serre pendant 3 secondes l'ennemi que tient une pince : il ne peut rien faire pendant ce temps");
		skill("steel_vice", "Vice", "Étau", "The embrace hurts 15% more per rank", "L'étreinte fait 15 % de dégâts de plus par rang");
		skill("living_mace", "Living mace", "Masse vivante", "Strike while a claw holds an enemy: it is swung at all the others in front, and both are hurt", "Frappez pendant qu'une pince tient un ennemi : elle le balance contre tous ceux d'en face, et chacun en souffre");
		add("message.mcu.octopus.off", "Without the arms on your back, nothing answers", "Sans les bras dans le dos, rien ne répond");
		add("message.mcu.octopus.empty", "The arms have no energy left: recharge them on a charging station", "Les bras n'ont plus d'énergie : rechargez-les sur une station de charge");
		add("message.mcu.octopus.short", "The arms do not have enough energy for that", "Les bras n'ont pas assez d'énergie pour cela");
		add("message.mcu.octopus.busy", "All the arms are busy", "Tous les bras sont occupés");
		add("message.mcu.octopus.no_hold", "Nothing within reach of the claws", "Rien à portée des pinces");
		add("message.mcu.octopus.nobody", "A claw has to hold an enemy first", "Une pince doit d'abord tenir un ennemi");
	}
}
