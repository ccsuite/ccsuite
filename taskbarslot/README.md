# taskbarslot: cards in the Windows taskbar, from any tool, each on its own

A tool shows a small card (a JavaFX canvas, or any picture) in the Windows taskbar. Each card is a window of the tool's own process; the taskbar gives up a strip for the cards that are there, so its buttons never run under them; a tool that is not running takes no room, and no tool needs another. It works on the Windows 11 taskbar and on the Windows 10 taskbar (Windows 10, or Windows 11 with ExplorerPatcher), and picks the way by what is running. Java 25, FFM, nothing installed into Explorer. JavaFX is needed only for `FxTrayCard`.

## Strips (package `ccsuite.taskbarslot.tray`)

- A card is a layered child of `Shell_TrayWnd` (class `CcsuiteTrayCard`), made by the tool's own process. Its window text is the card's title and its `GWLP_USERDATA` its order (low 32 bits) and size in card units (16 bits width, 16 bits height), so every process can see which cards are on the bar, in what order and how big. Its picture is pushed with `UpdateLayeredWindow`: a JavaFX window re-parented there is not drawn on Windows 11 (Direct3D output does not reach a layered child), and a plain child is not drawn at all (the taskbar is composed by DWM).
- Room (`TrayRoom`): neither taskbar can reserve space for another program, but each lays its buttons out inside one window. Windows 11: the XAML content window (`DesktopWindowContentBridge`, buttons, tray and clock); shortening it (vertical taskbar) or narrowing it (horizontal) frees a strip at the far end of the bar. Windows 10: the window list (`ReBarWindow32`); shortening it frees a strip just before the notification area. Every tool works out the same size from the cards on the bar (`TrayPlace.room`), so they agree without talking; the last card to leave gives the window its full length back. The Windows 11 idea is the one of github.com/chrisalimiller/windows-usage-tracker (SpaceReserver.cs). Placeholder taskbar buttons do not work for this (a full taskbar puts new buttons in its overflow, see TrafficMonitor PR 2387).
- Layout (`TrayPlace`): cards fill the strip edge to edge, by order then title, the first one nearest the clock (Windows 11) or nearest the window list (Windows 10). A vertical taskbar gives each card its full width and the card's own height; a horizontal one the full height and the card's own width (units at 96 dpi; ccacc's cards are 101 x 47, another app's 101 x 27). ccacc's cards use orders 0 (free) and 1 (usage), second 10.
- The old shared band (below), if Explorer still shows it, is taken off once per run through `ITrayDeskBand::HideDeskBand` (`DeskBands`), the same as unticking it in the Toolbars menu.
- An Explorer restart kills the card windows with the taskbar; the next beat makes them again (`SlotState.LOST` once). Measured: on Windows 11 build 26300 the XAML taskbar answers `ITrayDeskBand::ShowDeskBand` with S_OK and shows nothing, so a deskband cannot be used there.
- Known limits: if a tool is killed while its card is out, the strip stays until another card tool runs or Explorer restarts (Windows 10 often gives its window list back by itself). Explorer may give its window the full size back (a settings change, tray icons coming and going); the next beat shrinks it again. Multiple monitors: the main taskbar only.

```java
var card = new FxTrayCard("second-taskbar-card", 10, 101, 27, canvas, this::paint, this::input);   // title, order, size in units; on the FX thread
if (TrayCard.route()) card.tick();       // every second: makes room, places, sizes the canvas (in units), paints, shows
card.show();                              // after a redraw between beats
card.release();                           // off the taskbar; the strip shrinks and the other cards close up
```

`TrayCard` is the same without JavaFX (`tick`, `size`, `paint(int[] argbPre, w, h)`). `TrayCard.route()` is true whenever either taskbar is found. The bindings in `tray/win32` are made by `jextract\gen.cmd`. `TrayDemoMain` (test sources) is a live check: `-Dcards=a:0,b:20 -Dsecs=30`.

# The old shared band (a deskband DLL), kept for older tools

Before the strips, the cards shared one band: a deskband DLL (`native/slot.c`) reserved a strip in the Windows 10 taskbar's rebar and tools parented their windows into it. It still builds and works, but a band's length is fixed when Explorer creates it, it lives inside Explorer, and it does not exist on the Windows 11 taskbar; tools built on this version use the strips and take the band off. Registered cards may now give their size (DWORD `width`, `height` in card units); the Java side places them by it, the DLL still gives every card the same length.

## The band contract (all a tool and the DLL share)

- Each card is a subkey `HKCU\Software\ccsuite\taskbar\cards\<id>` with SZ `title` (title of the window to host) and DWORD `order`.
- Band length in cards = ccacc's DWORD `HKCU\Software\ccsuite\ccacc\slotCards` (1 or 2, default 1) + the number of subkeys, at most 16.
- ccacc's cards keep slots 0..legacy-1. Registered cards follow, sorted by `order`, ties by id. The band always reserves ccacc's first slot, so with ccacc not running it shows as an empty dark slot before the first registered card (accepted until ccacc moves to registered cards).
- The DLL reads the registry only when the band is created (Explorer: toggle the band in the taskbar's Toolbars menu, or restart Explorer). It names the band window class `CcuSlotWnd` (1 card in all), `CcuSlotWnd2`, `CcuSlotWnd3` ... and its text `legacy:total` (for example `1:3`).

## Band API (package `ccsuite.taskbarslot`)

```java
SlotInstaller.install();                                  // once: extracts the DLL (named by hash) to ~/ccsuite/taskbarslot and regsvr32s it for the current user
var cards = Cards.live();
cards.register("second", "second-taskbar-card", 10);            // id, window title, order; takes effect when Explorer next creates the band
var slot = Slot.registered(cards, "second", "second-taskbar-card");
// every second, on the thread that owns the window:
switch (slot.tick()) {
    case WAITING -> {}                                    // no band yet, or not long enough to hold this card yet
    case EMBEDDED -> {}                                   // in its slot; kept sized to it
    case LOST -> recreateTheWindow();                     // the band is gone (Explorer restarted): the window died with it
}
slot.release();                                           // on exit: the window leaves the band
cards.unregister("second");                                  // the card is no longer wanted
Relayout.send();                                          // STRETCH, unproven live: asks the loaded band to read the registry again
```

`Cards.registered()` is cached for ten seconds (each read is a `reg.exe` process); `Cards.registeredNow()` reads again. `BandLayout.target(w, h, vertical, cards, index[, span])` is the pure placement: slots stacked down a vertical taskbar, side by side along a horizontal one.

## Build and test

- `native\build-slot.cmd` builds the DLL into `src/main/resources/ccsuite/taskbarslot/ccuslot.dll` (`gcc` from llvm-mingw, `-Wall -Wextra` clean). It never registers it.
- `native\hosttest.cmd` builds a copy that reads only `HKCU\Software\ccsuite\taskbar-test`, and drives it with a fake rebar site (`hosttest.c`): class, text and length for 1 to 16 cards on a vertical and a horizontal band, and the relayout message. `DllHostTest` runs it from `mvn test`.
- Registry tests use the scratch key `HKCU\Software\ccsuite\taskbar-test` only.
- The shared window procedure of the DLL runs inside `explorer.exe`: keep it tiny and stateless.

