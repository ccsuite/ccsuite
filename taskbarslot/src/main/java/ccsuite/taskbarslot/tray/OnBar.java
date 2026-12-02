package ccsuite.taskbarslot.tray;

/** A card window found on the taskbar, with its order and title. */
record OnBar(long hwnd, long order, String title) {}
