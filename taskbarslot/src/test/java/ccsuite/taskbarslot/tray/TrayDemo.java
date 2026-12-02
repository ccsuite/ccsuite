package ccsuite.taskbarslot.tray;

import module java.base;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

/** Live check of the Windows 11 route: {@code -Dcards=a:0,b:20 -Dsecs=30}; each card counts up, prints its mouse events and its state. */
public class TrayDemo extends Application {
    public static void main(String[] args) { launch(args); }

    @Override public void start(Stage ignored) {
        Platform.setImplicitExit(false);
        var n = new int[1];
        var cards = new ArrayList<FxTrayCard>();
        for (var spec : System.getProperty("cards", "demo-a:0").split(",")) {
            var p = spec.split(":");
            var c = new Canvas(101, 47);
            var col = Color.hsb(Math.abs(p[0].hashCode()) % 360, 0.7, 0.5);
            Runnable draw = () -> {
                var g = c.getGraphicsContext2D();
                g.setFill(col); g.fillRect(0, 0, c.getWidth(), c.getHeight());
                g.setFill(Color.ORANGE); g.fillRect(3, 3, (n[0] * 3) % Math.max(1, c.getWidth() - 6), 6);
                g.setFill(Color.WHITE); g.fillText(p[0] + " " + n[0] + " " + (int) c.getWidth() + "x" + (int) c.getHeight(), 4, 30);
            };
            cards.add(new FxTrayCard(p[0], Integer.parseInt(p[1]), c, draw, e -> System.out.println(p[0] + " " + e)));
        }
        var end = System.currentTimeMillis() + Integer.getInteger("secs", 30) * 1000L;
        var t = new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.seconds(1), e -> {
            n[0]++;
            for (var c : cards) { var s = c.tick(); if (n[0] <= 2 || s != ccsuite.taskbarslot.SlotState.EMBEDDED) System.out.println(s + " route=" + TrayCard.route()); }
            if (System.currentTimeMillis() > end) { cards.forEach(FxTrayCard::release); Platform.exit(); }
        }));
        t.setCycleCount(javafx.animation.Animation.INDEFINITE);
        t.play();
    }
}
