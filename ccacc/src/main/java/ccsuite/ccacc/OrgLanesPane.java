package ccsuite.ccacc;

import module java.base;
import ccsuite.base.model.CCAPICredential;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * The Org lanes tab: every lane as a coloured circle and a name (the free lane, the main paid lane, one per organisation), and for the one chosen its name, colour, launcher
 * command (claude, p2claude, yclaude ...), Claude Code config folder and whether it shows in the widget, plus "Make main" (F3). Apply (F2) saves through {@link OrgLaneEdits}, the
 * same checks as {@code ccacc lanes org}. Nothing is hidden in a file: this is the whole configuration of the lanes.
 */
final class OrgLanesPane extends VBox implements Page {

    final Parts parts;
    final ListView<OrgLane> list = new ListView<>();
    final TextField name = new TextField(), color = new TextField(), launcher = new TextField(), dir = new TextField();
    final CheckBox show = new CheckBox("Show this lane's button in the widget");
    final Label org = new Label(), accountsLabel = new Label(), command = new Label(), note = new Label();
    final Circle swatch = new Circle(9);
    final TextField scriptsDir = new TextField();
    final ComboBox<String> mode = new ComboBox<>(javafx.collections.FXCollections.observableArrayList("default", "auto", "locked", "paused"));
    final CheckBox enabled = new CheckBox("Lane on (off: hidden, no watcher, no token keeper; accounts and logins are kept)");
    final Button addLane = new Button("Add lane…"), removeLane = new Button("Remove lane…");
    final Button main = new Button("Make main  (F3)"), apply = new Button("Apply  (F2)");
    /** Called after a change is saved, so the widget and the other tabs redraw. */
    Runnable changed = () -> {};
    boolean filling, active;

    OrgLanesPane(Parts parts) {
        super(10);
        this.parts = parts;
        setPadding(new Insets(12, 14, 10, 14));
        list.setPrefWidth(260);
        list.setCellFactory(v -> new ListCell<>() {
            @Override protected void updateItem(OrgLane l, boolean empty) {
                super.updateItem(l, empty);
                setText(empty || l == null ? null : "%-9s %s%s".formatted(l.launcher(), l.name(), l.main() ? "  (main)" : l.show() ? "" : "  (hidden)"));
                setGraphic(empty || l == null ? null : new Circle(7, Color.web(l.color())));
            }
        });
        list.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> fill());
        var grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(7);
        grid.addRow(0, new Label("Name"), name);
        grid.addRow(1, new Label("Colour"), new HBox(8, color, swatch));
        grid.addRow(2, new Label("Launcher command"), launcher);
        grid.addRow(3, new Label("Config folder"), dir);
        grid.addRow(4, new Label("Watcher mode"), mode);
        color.setPromptText("#rrggbb");
        color.textProperty().addListener((o, was, now) -> swatch.setFill(now.matches("#[0-9a-fA-F]{6}") ? Color.web(now) : Color.TRANSPARENT));
        dir.setPromptText("full path; blank is the default");
        apply.setOnAction(e -> apply());
        scriptsDir.setPromptText("folder for the launcher scripts; blank: next to ccacc on the PATH");
        var scripts = new Button("Create launcher scripts");
        scripts.setOnAction(e -> scripts());
        main.setOnAction(e -> makeMain());
        for (var l : List.of(org, accountsLabel, command)) l.setStyle("-fx-text-fill: #555;");
        accountsLabel.setWrapText(true);
        note.setWrapText(true);
        note.setStyle("-fx-text-fill: #8a3b1c;");
        addLane.setOnAction(e -> addLane());
        removeLane.setOnAction(e -> removeLane());
        var form = new VBox(10, grid, show, enabled, org, command, accountsLabel, new HBox(10, apply, main, addLane, removeLane), new HBox(8, scriptsDir, scripts), note);
        form.setPadding(new Insets(0, 0, 0, 14));
        HBox.setHgrow(form, Priority.ALWAYS);
        var split = new HBox(0, list, form);
        VBox.setVgrow(split, Priority.ALWAYS);
        var hint = new Label("One lane for the free accounts, one for each paid organisation. Accounts are placed by their organisation id (Manage tab). Each paid lane has its own Claude Code login, so working in one never logs another out.");
        hint.setWrapText(true);
        hint.setStyle("-fx-text-fill: #555;");
        getChildren().addAll(hint, split);
    }

    List<CCAPICredential> all() { return parts.core == null ? List.of() : parts.core.creds.credentials(); }

    OrgLanes lanes() { return OrgLanes.of(all(), parts.settings); }

    @Override public void start() { active = true; scriptsDir.setText(parts.settings.launcherDir()); redraw(null); }

    @Override public void stop() { active = false; }

    @Override public List<KeyAction> keys() { return List.of(new KeyAction(KeyCode.F2, "Apply", this::apply), new KeyAction(KeyCode.F3, "Make main", this::makeMain)); }

    /** Reads the lanes again (new organisations appear, with their defaults remembered) and keeps the chosen one. */
    void redraw(String keep) {
        var lanes = lanes();
        if (lanes.remember(parts.settings)) parts.store.save(parts.settings);
        var id = keep != null ? keep : chosen() == null ? null : chosen().id();
        list.getItems().setAll(lanes.lanes);
        list.getSelectionModel().select(lanes.byId(id == null ? "" : id).orElse(lanes.lanes.getFirst()));
        fill();
    }

    OrgLane chosen() { return list.getSelectionModel().getSelectedItem(); }

    void fill() {
        var l = chosen();
        filling = true;
        try {
            for (var n : List.of(name, color, launcher, dir, show, apply)) n.setDisable(l == null);
            if (l == null) return;
            name.setText(l.name());
            color.setText(l.color());
            launcher.setText(l.launcher());
            dir.setText(l.configDir() == null ? (l.free() ? "" : OrgLanes.NORMAL_DIR) : l.configDir().toString());
            show.setSelected(l.show() || !enabledNow(l));   // a lane that is off is shown as ticked "show" only if its own show flag says so
            enabled.setSelected(enabledNow(l));
            mode.setValue(parts.settings.decl(l.id()).map(OrgLaneDecl::mode).filter(m -> !m.isBlank()).orElse("default"));
            mode.setDisable(l.free() || l.configDir() == null);   // the free lane has no watcher, Claude Code's own folder follows the global mode
            enabled.setDisable(l.free() || l.configDir() == null);   // the free lane and Claude Code's own folder are hidden, not switched off
            removeLane.setDisable(l.free());
            launcher.setDisable(l.free());
            dir.setDisable(l.free());
            main.setDisable(l.free() || l.main());
            org.setText(l.free() ? "The free accounts: one lane, because every free account is its own organisation." : "Organisation id: " + l.orgId() + (l.main() ? "   (the main lane)" : ""));
            command.setText(l.free() ? "Run it with: ccacc fclaude" : "Run it with: " + l.launcher() + (l.configDir() == null ? "   (Claude Code's normal folder)" : "   (its own login in " + l.configDir() + ")"));
            var mine = lanes().accountsOf(l, all());
            accountsLabel.setText("Accounts (" + mine.size() + "): " + mine.stream().map(CCAPICredential::id).collect(Collectors.joining(", ")));
        } finally {
            filling = false;
        }
    }

    boolean enabledNow(OrgLane l) { return l.free() || parts.settings.decl(l.id()).map(OrgLaneDecl::enabled).orElse(true); }

    void addLane() {
        var dialog = new Dialog<ButtonType>();
        dialog.setTitle("Add lane");
        var org = new TextField(); var nm = new TextField();
        var grid = new GridPane();
        grid.setHgap(8); grid.setVgap(7); grid.setPadding(new Insets(12));
        grid.addRow(0, new Label("Organisation id"), org);
        grid.addRow(1, new Label("Name"), nm);
        grid.add(new Label("Accounts join the lane by this organisation id (Manage tab)."), 0, 2, 2, 1);
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        try {
            OrgLaneEdits.addLane(parts.settings, all(), org.getText(), nm.getText());
            parts.store.save(parts.settings);
            note.setText("Added the lane for " + org.getText().strip() + ".");
            changed.run();
            redraw(org.getText().strip());
        } catch (IllegalArgumentException e) {
            note.setText(e.getMessage());
        }
    }

    void removeLane() {
        var l = chosen();
        if (l == null || l.free()) return;
        var ask = new Alert(Alert.AlertType.CONFIRMATION, "Remove the lane " + l.name() + "? Only a lane with no account can be removed.", ButtonType.OK, ButtonType.CANCEL);
        ask.setHeaderText(null);
        if (ask.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        try {
            OrgLaneEdits.removeLane(parts.settings, all(), l.id());
            parts.store.save(parts.settings);
            note.setText("Removed " + l.name() + ".");
            changed.run();
        } catch (IllegalArgumentException e) {
            note.setText(e.getMessage());
        }
        redraw(null);
    }

    void apply() {
        var l = chosen();
        if (l == null || filling) return;
        try {
            var d = dir.getText().strip();
            OrgLaneEdits.set(parts.settings, all(), l.id(), name.getText(), color.getText(), launcher.getText(), l.free() ? null : d, show.isSelected());
            if (!l.free() && l.configDir() != null && enabled.isSelected() != enabledNow(l)) OrgLaneEdits.enable(parts.settings, all(), l.id(), enabled.isSelected());
            if (!l.free() && l.configDir() != null) { OrgLaneEdits.mode(parts.settings, all(), l.id(), mode.getValue()); parts.laneRunner.applyModes(); }
            parts.store.save(parts.settings);
            var moved = l.free() || l.configDir() == null ? "" : OrgLaneCommands.renamed(parts.settings, all(), l.launcher(), launcher.getText().strip());
            note.setText("Saved " + l.id() + "." + (moved.isBlank() ? "" : " " + moved));
            changed.run();
        } catch (IllegalArgumentException e) {
            note.setText(e.getMessage());
        }
        redraw(l.id());
    }

    void scripts() {
        try {
            parts.settings.launcherDir(scriptsDir.getText().strip());
            parts.store.save(parts.settings);
            note.setText(String.join("\n", OrgLaneCommands.writeScripts(parts.settings, all())));
        } catch (java.io.IOException | RuntimeException e) {
            note.setText(String.valueOf(e.getMessage()));
        }
    }

    void makeMain() {
        var l = chosen();
        if (l == null || l.free() || l.main()) return;
        try {
            OrgLaneEdits.makeMain(parts.settings, all(), l.id());
            parts.store.save(parts.settings);
            note.setText(l.name() + " is the main lane now.");
            changed.run();
        } catch (IllegalArgumentException e) {
            note.setText(e.getMessage());
        }
        redraw(l.id());
    }
}
