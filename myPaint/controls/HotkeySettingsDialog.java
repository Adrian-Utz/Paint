package myPaint.controls;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import myPaint.utils.HotKeys;
import myPaint.utils.ToolType;

/*
Controls the Hotkeys settings

Written by: AJ Utz
Written on: 12/24/2026
Last Update: 12/24/2026
*/

public class HotkeySettingsDialog {
    private final HotKeys hotkeys;
    private final Function<ToolType, String> displayName;
    private final Map<ToolType, Button> buttons = new EnumMap<>(ToolType.class);
    private final Label status = new Label();
    private ToolType recording;

    public HotkeySettingsDialog(HotKeys hotkeys, Function<ToolType, String> displayName) {
        this.hotkeys = hotkeys;
        this.displayName = displayName;
    }

    public void show(Stage owner) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Tool Shortcuts");
        dialog.setHeaderText("Click a shortcut, then press a key combination.");
        dialog.getDialogPane().setId("hotkey-settings");
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(8);
        int row = 0;
        for (ToolType tool : ToolType.values()) {
            if (tool == ToolType.NONE) {
                continue;
            }
            Button record = new Button();
            record.setId("shortcut-" + tool.name());
            record.setMinWidth(170);
            record.setAccessibleText("Record shortcut for " + displayName.apply(tool));
            record.setOnAction(event -> {
                recording = tool;
                status.setText("Press a key combination, or Escape to cancel.");
                refreshButtons();
            });
            buttons.put(tool, record);
            grid.addRow(row++, new Label(displayName.apply(tool)), record);
        }
        Button reset = new Button("Reset to Defaults");
        reset.setId("reset-shortcuts");
        reset.setOnAction(event -> {
            recording = null;
            try {
                hotkeys.reset();
                status.setText("Defaults restored and saved.");
            } catch (IOException ex) {
                status.setText("Could not save defaults: " + ex.getMessage());
            }
            refreshButtons();
        });
        status.setId("shortcut-status");
        status.setWrapText(true);
        VBox content = new VBox(12, grid, reset, status);
        content.setPadding(new Insets(8));
        dialog.getDialogPane().setContent(content);
        refreshButtons();

        Scene scene = dialog.getDialogPane().getScene();
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (recording == null) {
                return;
            }
            event.consume();
            if (event.getCode() == KeyCode.ESCAPE) {
                recording = null;
                status.setText("Recording cancelled.");
                refreshButtons();
                return;
            }
            if (event.getCode().isModifierKey()) {
                return;
            }
            try {
                hotkeys.assign(recording, HotKeys.fromEvent(event));
                status.setText(displayName.apply(recording) + " shortcut saved.");
                recording = null;
            } catch (IllegalArgumentException ex) {
                status.setText(ex.getMessage() + " Choose another key or press Escape.");
            } catch (IOException ex) {
                status.setText("Could not save shortcut: " + ex.getMessage());
                recording = null;
            }
            refreshButtons();
        });
        dialog.showAndWait();
    }

    private void refreshButtons() {
        for (Map.Entry<ToolType, Button> entry : buttons.entrySet()) {
            ToolType tool = entry.getKey();
            entry.getValue().setText(tool == recording ? "Press a key..." : hotkeys.get(tool).getDisplayText());
        }
    }
}
