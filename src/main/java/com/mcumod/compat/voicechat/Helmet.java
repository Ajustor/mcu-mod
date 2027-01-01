package com.mcumod.compat.voicechat;

/** What a voice comes through: a closed helmet around the head, or a head that is a machine itself. */
public enum Helmet {

	SUIT(300, 3400, 101, 0.45, 0, 0),
	/** More metal around the head, and further away from it: lower. */
	HULKBUSTER(180, 2600, 206, 0.45, 0, 0),
	/** No throat in there: the voice beats with a low hum, and rings longer. */
	ULTRON(130, 3600, 131, 0.50, 70, 0.38);

	/** What gets through, in hertz. */
	final double low, high;
	/** How long the voice takes from one wall to the other and back, in samples: two thousandths of a second for a helmet. */
	final int echo;
	/** How much of it comes back each time. */
	final double ring;
	/** What the voice beats with, in hertz, and how much of it does, 0 to 1. */
	final double hum, machine;

	Helmet(double low, double high, int echo, double ring, double hum, double machine) {
		this.low = low;
		this.high = high;
		this.echo = echo;
		this.ring = ring;
		this.hum = hum;
		this.machine = machine;
	}
}
