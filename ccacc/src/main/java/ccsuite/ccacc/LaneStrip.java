package ccsuite.ccacc;

import module java.base;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * The vertical strip of coloured circles that picks the lane (free, the main paid lane, each other organisation): one button per lane in the lane's own colour, the chosen one ringed
 * in white and larger. A button is a real button: click it, or Tab to it and press Space.
 */
final class LaneStrip extends VBox {

    static final double R = 12, R_ON = 14;

    /** Called with the lane that was picked. */
    Consumer<OrgLane> onSelect = l -> {};
    final Map<String, Circle> dots = new LinkedHashMap<>();
    List<OrgLane> lanes = List.of();

    LaneStrip() {
        super(10);
        setAlignment(Pos.TOP_CENTER);
        setPadding(new Insets(14, 10, 10, 10));
        setStyle("-fx-background-color: #2b2b2b;");
        setMinWidth(46);
    }

    /** Draws one circle per lane, {@code chosen} ringed. Safe to call again with the same lanes (it only restyles). */
    void show(List<OrgLane> lanes, String chosen) {
        if (!lanes.equals(this.lanes)) rebuild(lanes);
        dots.forEach((id, c) -> mark(c, id.equals(chosen)));
        setVisible(lanes.size() > 1);   // one lane needs no choosing
        setManaged(lanes.size() > 1);
    }

    void rebuild(List<OrgLane> lanes) {
        this.lanes = List.copyOf(lanes);
        dots.clear();
        getChildren().setAll(lanes.stream().map(l -> {
            var c = new Circle(R, Color.web(l.color()));
            dots.put(l.id(), c);
            var b = new Button();
            b.setGraphic(c);
            b.setStyle("-fx-background-color: transparent; -fx-padding: 2;");
            b.setTooltip(new Tooltip(l.name() + "  (" + l.launcher() + ")" + (l.main() ? "  main" : "")));
            b.setOnAction(e -> onSelect.accept(l));
            return (javafx.scene.Node) b;
        }).toList());
    }

    static void mark(Circle c, boolean on) {
        c.setRadius(on ? R_ON : R);
        c.setStroke(on ? Color.WHITE : Color.TRANSPARENT);
        c.setStrokeWidth(on ? 3 : 0);
    }

    /** The lane after {@code chosen}, wrapping round. */
    OrgLane next(String chosen) {
        if (lanes.isEmpty()) return null;
        var i = IntStream.range(0, lanes.size()).filter(k -> lanes.get(k).id().equals(chosen)).findFirst().orElse(-1);
        return lanes.get((i + 1) % lanes.size());
    }
}
