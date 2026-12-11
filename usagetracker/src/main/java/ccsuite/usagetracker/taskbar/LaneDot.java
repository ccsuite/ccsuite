package ccsuite.usagetracker.taskbar;

/** One lane as a coloured circle on the card's lane strip: the id the owner gets back when it is pressed, the name for a tooltip, the colour as #rrggbb. */
public record LaneDot(String id, String name, String color) {}
