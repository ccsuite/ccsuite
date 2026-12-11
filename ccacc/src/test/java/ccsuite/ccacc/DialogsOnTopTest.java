package ccsuite.ccacc;

import module java.base;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DialogsOnTopTest {

    @Test void aDialogOpensOnTopOfAnAlwaysOnTopWindowAndOtherWindowsAreLeftAlone() throws Exception {
        MainWindowTest.toolkit();
        DialogsOnTop.install();
        var other = MainWindowTest.onFx(() -> { var s = new Stage(); s.setScene(new javafx.scene.Scene(new javafx.scene.layout.StackPane(), 100, 100)); s.show(); return s; });
        assertFalse(MainWindowTest.onFx(other::isAlwaysOnTop), "an ordinary window is not forced on top");
        var alert = MainWindowTest.onFx(() -> { var a = new Alert(Alert.AlertType.INFORMATION, "x"); a.show(); return a; });
        assertTrue(MainWindowTest.onFx(() -> ((Stage) alert.getDialogPane().getScene().getWindow()).isAlwaysOnTop()));
        MainWindowTest.onFx(() -> { alert.close(); other.close(); return null; });
    }
}
