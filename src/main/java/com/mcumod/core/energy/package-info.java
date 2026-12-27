/**
 * Energy as a material: shields that ripple, give way and come back, and shots that are seen coming. Everything here is meant to be
 * used in a few lines by a suit, a weapon, a guard or a building; nothing here knows who uses it.
 *
 * <h2>A shield somebody carries</h2>
 * <pre>{@code
 * static final EnergyShield.Kind PALM = EnergyShield.Kind.front(70, 1.1f, 0x66C8FF, new EnergyReserve.Rules(40, 0.4f, 60, 0.5f));
 *
 * EnergyShields.raise(player, PALM);   // as often as one likes: raised once
 * EnergyShields.lower(player);         // what is left of it goes on recharging
 * EnergyShields.left(player);          // 0 to 1, for a display
 * }</pre>
 * It stops what comes from where it stands, loses as much as it stopped, breaks when it has nothing left and comes back by itself.
 * It is synced and drawn for everyone without a line on the client.
 *
 * <h2>A shot</h2>
 * <pre>{@code
 * EnergyShot.fire(level, owner, from, at, new EnergyShot.Charge(1.8, 6, 0, 0xB07CFF));
 * }</pre>
 * Energy shields and domes stop it, a held shield too; it harms no block. {@link com.mcumod.core.energy.EnergyShotItem} is a weapon that does just that.
 *
 * <h2>A dome over a place</h2>
 * <pre>{@code
 * EnergyDomes.raise(level, EnergyDome.over(generator, middle, ground, 16, 76, 56, EnergyDome.BLUE_VIOLET, rules));
 * EnergyDomes.power(level, generator, false);   // it melts from the top
 * }</pre>
 * Whoever walks goes through. Shots, explosions and hostile creatures from outside do not. The core (56) is how far from the
 * middle what is under it is hidden from those who are outside; 0 hides nothing.
 *
 * <p>The rules ({@link com.mcumod.core.energy.EnergyReserve}, {@link com.mcumod.core.energy.EnergySphere},
 * {@link com.mcumod.core.energy.EnergyFade}) depend on nothing but numbers and the game time: server and client reckon the same thing from what is
 * sent once.
 */
package com.mcumod.core.energy;
