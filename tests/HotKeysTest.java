import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicReference;

import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import myPaint.AppShell;
import myPaint.controls.HotkeySettingsDialog;
import myPaint.utils.HotKeys;
import myPaint.utils.ToolType;

public class HotKeysTest {
    public static void main(String[] args) throws Exception {
        Platform.startup(() -> {});
        Platform.setImplicitExit(false);
        try {
            FutureTask<Void> task = new FutureTask<>(() -> {
                testSettingsAndDispatch();
                return null;
            });
            Platform.runLater(task);
            task.get();
            System.out.println("Hotkey tests passed.");
        } finally {
            Platform.exit();
        }
    }

    private static void testSettingsAndDispatch() throws Exception {
        Path dir = Files.createTempDirectory("paint-hotkeys-test-");
        Path path = dir.resolve("settings.properties");
        Path blocker = dir.resolve("blocker");
        Stage stage = new Stage();
        try {
            HotKeys keys = HotKeys.load(path);
            expect(keys, ToolType.BRUSH, KeyCode.B);
            expect(keys, ToolType.ERASER, KeyCode.E);
            expect(keys, ToolType.FILL, KeyCode.F);
            expect(keys, ToolType.HAND, KeyCode.H);
            expect(keys, ToolType.PICKER, KeyCode.I);
            expect(keys, ToolType.SELECT, KeyCode.M);
            expectRejected(keys, ToolType.BRUSH, new KeyCodeCombination(KeyCode.E), "Eraser");
            expectRejected(keys, ToolType.BRUSH,
                new KeyCodeCombination(KeyCode.S, KeyCombination.CONTROL_DOWN), "reserved");
            expectRejected(keys, ToolType.BRUSH,
                new KeyCodeCombination(KeyCode.S, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN), "reserved");
            expectRejected(keys, ToolType.BRUSH,
                new KeyCodeCombination(KeyCode.O, KeyCombination.CONTROL_DOWN), "reserved");
            expectRejected(keys, ToolType.BRUSH,
                new KeyCodeCombination(KeyCode.E, KeyCombination.CONTROL_DOWN), "reserved");
            expectRejected(keys, ToolType.BRUSH,
                new KeyCodeCombination(KeyCode.F4, KeyCombination.ALT_DOWN), "reserved");
            expectRejected(keys, ToolType.BRUSH,
                new KeyCodeCombination(KeyCode.Q, KeyCombination.META_DOWN), "reserved");
            expectRejected(keys, ToolType.BRUSH, new KeyCodeCombination(KeyCode.ESCAPE), "reserved");
            expectRejected(keys, ToolType.BRUSH, new KeyCodeCombination(KeyCode.TAB), "reserved");

            Files.writeString(blocker, "not a directory");
            HotKeys unwritable = new HotKeys(blocker.resolve("settings.properties"));
            try {
                unwritable.assign(ToolType.BRUSH, new KeyCodeCombination(KeyCode.Q));
                throw new AssertionError("Failed writes must be reported");
            } catch (IOException expected) {
                expect(unwritable, ToolType.BRUSH, KeyCode.B);
            }

            AppShell app = new AppShell();
            field("hotkeys").set(app, keys);
            app.start(stage);
            Scene scene = stage.getScene();
            press(scene, KeyCode.B, false, false, false, false);
            expectActive(app, ToolType.BRUSH);
            press(scene, KeyCode.F, false, false, false, false);
            expectActive(app, ToolType.FILL);
            press(scene, KeyCode.F, false, false, false, false);
            expectActive(app, ToolType.NONE);
            key(scene, KeyEvent.KEY_PRESSED, KeyCode.B, false, false, false, false);
            key(scene, KeyEvent.KEY_PRESSED, KeyCode.B, false, false, false, false);
            expectActive(app, ToolType.BRUSH);
            key(scene, KeyEvent.KEY_RELEASED, KeyCode.B, false, false, false, false);
            press(scene, KeyCode.B, false, false, false, false);
            expectActive(app, ToolType.NONE);

            VBox properties = (VBox) ((ScrollPane) ((BorderPane) scene.getRoot()).getRight()).getContent();
            TextField width = (TextField) properties.getChildren().get(2);
            width.requestFocus();
            if (scene.getFocusOwner() != width) {
                throw new AssertionError("Text field should have focus");
            }
            press(width, KeyCode.B, false, false, false, false);
            expectActive(app, ToolType.NONE);
            VBox sidebar = (VBox) ((BorderPane) scene.getRoot()).getLeft();
            VBox shared = (VBox) sidebar.getChildren().get(2);
            Slider size = (Slider) shared.getChildren().get(3);
            size.requestFocus();
            press(size, KeyCode.B, false, false, false, false);
            expectActive(app, ToolType.BRUSH);
            press(size, KeyCode.B, false, false, false, false);
            expectActive(app, ToolType.NONE);
            keys.assign(ToolType.HAND, new KeyCodeCombination(KeyCode.RIGHT));
            press(size, KeyCode.RIGHT, false, false, false, false);
            expectActive(app, ToolType.NONE);
            keys.reset();
            ColorPicker color = (ColorPicker) shared.getChildren().get(1);
            color.requestFocus();
            press(color, KeyCode.H, false, false, false, false);
            expectActive(app, ToolType.HAND);
            press(color, KeyCode.H, false, false, false, false);
            expectActive(app, ToolType.NONE);
            ListView<?> layerList = (ListView<?>) properties.getChildren().get(9);
            layerList.requestFocus();
            press(layerList, KeyCode.E, false, false, false, false);
            expectActive(app, ToolType.ERASER);
            press(layerList, KeyCode.E, false, false, false, false);
            expectActive(app, ToolType.NONE);

            AtomicReference<Throwable> failure = new AtomicReference<>();
            Platform.runLater(() -> {
                DialogPane pane = null;
                try {
                    pane = findDialog();
                    Scene dialogScene = pane.getScene();
                    Button brush = (Button) pane.lookup("#shortcut-BRUSH");
                    Label status = (Label) pane.lookup("#shortcut-status");
                    brush.fire();
                    press(dialogScene, KeyCode.E, false, false, false, false);
                    if (!status.getText().contains("Eraser")) {
                        throw new AssertionError("Conflicts must identify the assigned tool");
                    }
                    press(dialogScene, KeyCode.S, true, false, false, false);
                    if (!status.getText().contains("reserved")) {
                        throw new AssertionError("Reserved shortcuts must be rejected");
                    }
                    press(dialogScene, KeyCode.ESCAPE, false, false, false, false);
                    expect(keys, ToolType.BRUSH, KeyCode.B);
                    if (!pane.getScene().getWindow().isShowing()) {
                        throw new AssertionError("Escape should cancel capture, not close settings");
                    }
                    brush.fire();
                    press(dialogScene, KeyCode.K, true, true, false, false);
                    if (!keys.get(ToolType.BRUSH).equals(new KeyCodeCombination(KeyCode.K,
                            KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN))
                            || !HotKeys.load(path).get(ToolType.BRUSH).equals(keys.get(ToolType.BRUSH))) {
                        throw new AssertionError("Recorded modifiers must persist between loads");
                    }
                    ((Button) pane.lookup("#reset-shortcuts")).fire();
                    expect(keys, ToolType.BRUSH, KeyCode.B);
                    expect(HotKeys.load(path), ToolType.BRUSH, KeyCode.B);
                    brush.fire();
                    press(dialogScene, KeyCode.Q, true, false, false, false);
                    if (!HotKeys.load(path).get(ToolType.BRUSH).equals(
                            new KeyCodeCombination(KeyCode.Q, KeyCombination.CONTROL_DOWN))) {
                        throw new AssertionError("Reassigned shortcut was not persisted");
                    }
                } catch (Throwable ex) {
                    failure.set(ex);
                } finally {
                    if (pane != null) {
                        ((Button) pane.lookupButton(ButtonType.CLOSE)).fire();
                    }
                }
            });
            ((MenuButton) scene.lookup("#settings-menu")).getItems().get(0).fire();
            if (failure.get() != null) {
                throw new AssertionError("Settings dialog failed", failure.get());
            }

            scene.getRoot().requestFocus();
            press(scene, KeyCode.B, false, false, false, false);
            expectActive(app, ToolType.NONE);
            press(scene, KeyCode.Q, true, false, false, false);
            expectActive(app, ToolType.BRUSH);
            press(scene, KeyCode.Q, true, false, false, false);
            expectActive(app, ToolType.NONE);

            var beginPlacement = AppShell.class.getDeclaredMethod("beginPlacement", WritableImage.class);
            beginPlacement.setAccessible(true);
            beginPlacement.invoke(app, new WritableImage(2, 2));
            press(scene, KeyCode.Q, true, false, false, false);
            expectActive(app, ToolType.NONE);
            press(scene, KeyCode.ESCAPE, false, false, false, false);
            if (field("placement").get(app) != null) {
                throw new AssertionError("Escape must still cancel image placement");
            }

            AtomicReference<Throwable> saveFailure = new AtomicReference<>();
            Platform.runLater(() -> {
                DialogPane pane = null;
                try {
                    pane = findDialog();
                    ((Button) pane.lookup("#shortcut-BRUSH")).fire();
                    press(pane.getScene(), KeyCode.Q, false, false, false, false);
                    Label status = (Label) pane.lookup("#shortcut-status");
                    if (!status.getText().contains("Could not save")) {
                        throw new AssertionError("Failed saves must be reported in settings");
                    }
                    expect(unwritable, ToolType.BRUSH, KeyCode.B);
                } catch (Throwable ex) {
                    saveFailure.set(ex);
                } finally {
                    if (pane != null) {
                        ((Button) pane.lookupButton(ButtonType.CLOSE)).fire();
                    }
                }
            });
            new HotkeySettingsDialog(unwritable, tool -> tool.name()).show(stage);
            if (saveFailure.get() != null) {
                throw new AssertionError("Failed-save dialog test failed", saveFailure.get());
            }

            Files.writeString(path, "BRUSH=broken\n");
            try {
                HotKeys.load(path);
                throw new AssertionError("Corrupt settings must report an error");
            } catch (IOException expected) {
                if (!Files.readString(path).equals("BRUSH=broken\n")) {
                    throw new AssertionError("Loading corrupt settings must not overwrite them");
                }
            }
            testCorruptSettingsAtStartup(dir);
        } finally {
            stage.close();
            Files.deleteIfExists(path);
            Files.deleteIfExists(blocker);
            Files.deleteIfExists(dir);
        }
    }

    private static void testCorruptSettingsAtStartup(Path dir) throws Exception {
        Path configDirectory = dir.resolve(".paint-studio");
        Path config = configDirectory.resolve("hotkeys.properties");
        String oldHome = System.getProperty("user.home");
        Stage stage = new Stage();
        try {
            Files.createDirectory(configDirectory);
            new HotKeys(config).assign(ToolType.BRUSH, new KeyCodeCombination(KeyCode.Q));
            System.setProperty("user.home", dir.toString());
            AppShell app = new AppShell();
            app.start(stage);
            expect((HotKeys) field("hotkeys").get(app), ToolType.BRUSH, KeyCode.Q);
            press(stage.getScene(), KeyCode.Q, false, false, false, false);
            expectActive(app, ToolType.BRUSH);
            stage.close();

            Files.writeString(config, "invalid shortcut settings");
            stage = new Stage();
            app = new AppShell();
            app.start(stage);
            DialogPane warning = null;
            for (Window window : Window.getWindows()) {
                if (window.getScene() != null && window.getScene().getRoot() instanceof DialogPane pane
                        && pane.getContentText().contains("Could not load tool shortcuts")) {
                    warning = pane;
                    break;
                }
            }
            if (warning == null) {
                throw new AssertionError("Corrupt settings must trigger a visible startup warning");
            }
            expect((HotKeys) field("hotkeys").get(app), ToolType.BRUSH, KeyCode.B);
            if (!Files.readString(config).equals("invalid shortcut settings")) {
                throw new AssertionError("Startup must not overwrite corrupt settings");
            }
            ((Button) warning.lookupButton(ButtonType.OK)).fire();
        } finally {
            stage.close();
            System.setProperty("user.home", oldHome);
            Files.deleteIfExists(config);
            Files.deleteIfExists(configDirectory);
        }
    }

    private static DialogPane findDialog() {
        for (Window window : Window.getWindows()) {
            if (window.getScene() != null && window.getScene().getRoot() instanceof DialogPane pane
                    && "hotkey-settings".equals(pane.getId())) {
                pane.applyCss();
                pane.layout();
                return pane;
            }
        }
        throw new AssertionError("Settings dialog not found");
    }

    private static void expectRejected(HotKeys keys, ToolType tool, KeyCodeCombination key, String reason)
            throws IOException {
        try {
            keys.assign(tool, key);
        } catch (IllegalArgumentException ex) {
            if (!ex.getMessage().contains(reason)) {
                throw new AssertionError("Expected " + reason + ", got " + ex.getMessage());
            }
            return;
        }
        throw new AssertionError("Expected rejection: " + reason);
    }

    private static void expect(HotKeys keys, ToolType tool, KeyCode code) {
        if (!keys.get(tool).equals(new KeyCodeCombination(code))) {
            throw new AssertionError("Wrong shortcut for " + tool + ": " + keys.get(tool));
        }
    }

    private static void expectActive(AppShell app, ToolType expected) throws Exception {
        if (field("activeTool").get(app) != expected) {
            throw new AssertionError("Expected active tool " + expected + ", got " + field("activeTool").get(app));
        }
    }

    private static Field field(String name) throws Exception {
        Field field = AppShell.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void press(javafx.event.EventTarget target, KeyCode code, boolean control,
            boolean shift, boolean alt, boolean meta) {
        key(target, KeyEvent.KEY_PRESSED, code, control, shift, alt, meta);
        key(target, KeyEvent.KEY_RELEASED, code, control, shift, alt, meta);
    }

    private static void key(javafx.event.EventTarget target, javafx.event.EventType<KeyEvent> type,
            KeyCode code, boolean control, boolean shift, boolean alt, boolean meta) {
        Event.fireEvent(target, new KeyEvent(type, "", "", code, shift, control, alt, meta));
    }
}
