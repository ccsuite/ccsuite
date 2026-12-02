package ccsuite.taskbarslot.tray;

/** Starts {@link TrayDemo} from the class path (JavaFX refuses a main class that extends Application there). */
public class TrayDemoMain {
    public static void main(String[] args) { javafx.application.Application.launch(TrayDemo.class, args); }
}
