package net.reysen.manhunt.gui;

/** A click on a GUI slot: left/right button and whether shift was held. */
public record Click(boolean right, boolean shift) {
	/** +1 for left click, -1 for right click. */
	public int direction() {
		return right ? -1 : 1;
	}
}
