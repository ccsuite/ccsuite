package ccsuite.taskbarslot.tray;

/** The mouse on a tray card: {@code x, y} in the card's own pixels, {@code screenX, screenY} on the screen (physical pixels), {@code wheel} in notches (down is negative). */
public record TrayEvent(Kind kind, int x, int y, int screenX, int screenY, int wheel) {
    public enum Kind { MOVE, PRESS, RIGHT, WHEEL, LEAVE }
}
