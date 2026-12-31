package com.mcumod.phases.stark.jarvis;

/** Something on the network of a server that its owner may give a name to. */
public interface NamedMachine {

	/** Empty until it is given one. */
	String name();

	/** Once cleaned, see {@link DeviceNames}. */
	void rename(String to);
}
