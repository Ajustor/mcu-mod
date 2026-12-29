package com.mcumod.compat.voicechat;

/** How a closed helmet makes the voice in it sound. */
public enum Helmet {

	SUIT(300, 3400, 101),
	/** More metal around the head, and further away from it: lower. */
	HULKBUSTER(180, 2600, 206);

	/** What gets through, in hertz. */
	final double low, high;
	/** How long the voice takes from one wall to the other and back, in samples: two thousandths of a second for a helmet. */
	final int echo;

	Helmet(double low, double high, int echo) {
		this.low = low;
		this.high = high;
		this.echo = echo;
	}
}
