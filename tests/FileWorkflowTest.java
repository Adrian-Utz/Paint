import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.FutureTask;

import javafx.application.Platform;
import javafx.event.Event;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.Window;
import myPaint.AppShell;
import myPaint.userTools.ImagePlacement;
import myPaint.userTools.HandTool;
import myPaint.userTools.SelectionTool;
import myPaint.utils.Layers;
import myPaint.utils.ProjectIO;
import myPaint.utils.HotKeys;

public class FileWorkflowTest {
    public static void main(String[] args) throws Exception {
        Platform.startup(() -> {});
        Platform.setImplicitExit(false);
        try {
            FutureTask<Void> task = new FutureTask<>(() -> {
                testPlacementAndDocumentLifecycle();
                testPendingSelectionSave();
                return null;
            });
            Platform.runLater(task);
            task.get();
            System.out.println("File workflow tests passed.");
        } finally {
            Platform.exit();
        }
    }

    private static void testPlacementAndDocumentLifecycle() throws Exception {
        Path dir = Files.createTempDirectory("paint-workflow-test-");
        Path project = dir.resolve("project.paint");
        Path png = dir.resolve("open.png");
        Path invalid = dir.resolve("broken.paint");
        Stage stage = new Stage();
        try {
            AppShell app = new AppShell();
            field("hotkeys").set(app, new HotKeys(dir.resolve("unused-shortcuts.properties")));
            app.start(stage);
            Scene scene = stage.getScene();
            BorderPane root = (BorderPane) scene.getRoot();
            VBox properties = (VBox) ((ScrollPane) root.getRight()).getContent();
            ((TextField) properties.getChildren().get(2)).setText("64");
            ((TextField) properties.getChildren().get(4)).setText("64");
            ((Button) properties.getChildren().get(5)).fire();
            root.applyCss();
            root.layout();
            StackPane viewport = (StackPane) root.getCenter();
            StackPane frame = (StackPane) viewport.getChildren().get(0);
            Canvas input = (Canvas) frame.getChildren().get(3);
            @SuppressWarnings("unchecked")
            ListView<Layers.Layer> list = (ListView<Layers.Layer>) properties.getChildren().get(9);
            Layers.Layer original = list.getItems().get(0);
            WritableImage image = new WritableImage(8, 8);
            for (int y = 0; y < 8; y++) {
                for (int x = 0; x < 8; x++) {
                    image.getPixelWriter().setColor(x, y, Color.RED);
                }
            }
            Method begin = method("beginPlacement", WritableImage.class);
            Method commit = method("commitPlacement");
            begin.invoke(app, image);
            if (!root.getLeft().isDisable() || !root.getRight().isDisable()) {
                throw new AssertionError("Editing controls should be disabled during placement");
            }
            expect(scenePixel(scene, input, 32, 32), 0xffff0000, "placement preview");
            drag(viewport, input, 32, 32, 36, 34);
            expect(scenePixel(scene, input, 36, 34), 0xffff0000, "dragged placement preview");
            drag(viewport, input, 40, 38, 44, 42);
            commit.invoke(app);
            if (list.getItems().size() != 2 || list.getItems().get(1) != original
                    || list.getSelectionModel().getSelectedItem() != list.getItems().get(0)) {
                throw new AssertionError("Placed image should create and select a layer above the active layer");
            }
            Layers.Layer placed = list.getItems().get(0);
            expect(pixel(placed.getCanvas(), 32, 30), 0xffff0000, "dragged image top-left");
            expect(pixel(placed.getCanvas(), 43, 41), 0xffff0000, "resized image bottom-right");
            expect(pixel(placed.getCanvas(), 31, 30), 0, "placement does not change outside pixels");
            if (root.getLeft().isDisable() || root.getRight().isDisable()) {
                throw new AssertionError("Placement controls should be restored after commit");
            }
            begin.invoke(app, image);
            drag(viewport, input, 32, 32, 1, 32);
            Canvas clipped = new Canvas(64, 64);
            ((ImagePlacement) field("placement").get(app)).drawTo(clipped);
            expect(pixel(clipped, 0, 32), 0xffff0000, "placement extending past canvas is clipped");
            expect(pixel(clipped, 5, 32), 0, "clipped placement has correct bounds");
            Event.fireEvent(scene, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE,
                false, false, false, false));
            if (list.getItems().size() != 2) {
                throw new AssertionError("Cancelling placement must not add a layer");
            }
            if (field("placement").get(app) != null) {
                throw new AssertionError("Escape should cancel placement");
            }

            Field projectPath = field("projectPath");
            projectPath.set(app, project);
            Method save = method("saveProject", boolean.class);
            ((HandTool) field("handTool").get(app)).zoomAt(1);
            if (!(Boolean) save.invoke(app, false) || !Files.exists(project)
                    || stage.getTitle().startsWith("*")) {
                throw new AssertionError("Save should write the project and clear the dirty indicator");
            }
            expect(pixel(ProjectIO.loadProject(project).getLayers().get(0).getCanvas(), 32, 30),
                0xffff0000, "saving while zoomed preserves the layer pixels");
            ProjectIO.exportPng(png, (Layers) field("layers").get(app));
            ((Button) ((HBox) properties.getChildren().get(10)).getChildren().get(0)).fire();
            if (!stage.getTitle().startsWith("*")) {
                throw new AssertionError("Layer changes must mark the document dirty");
            }

            Method open = method("openDocument", Path.class);
            respond("Cancel");
            open.invoke(app, png);
            if (list.getItems().size() != 3 || !stage.getTitle().startsWith("*")) {
                throw new AssertionError("Cancelling the unsaved-changes prompt must keep the document");
            }
            respond("Discard");
            open.invoke(app, png);
            if (list.getItems().size() != 1 || ((Layers) field("layers").get(app)).getWidth() != 64
                    || stage.getTitle().startsWith("*") || projectPath.get(app) != null) {
                throw new AssertionError("Opening a PNG should replace the document at its original size");
            }
            expect(pixel(list.getItems().get(0).getCanvas(), 32, 30), 0xffff0000, "opened PNG pixels");
            open.invoke(app, project);
            if (list.getItems().size() != 2 || !project.equals(projectPath.get(app))) {
                throw new AssertionError("Opening a project should restore its layers and save path");
            }
            Files.writeString(invalid, "broken project");
            respond("OK");
            open.invoke(app, invalid);
            if (list.getItems().size() != 2 || !project.equals(projectPath.get(app))) {
                throw new AssertionError("Failed open must preserve the current document");
            }
            begin.invoke(app, image);
            respond("Cancel");
            Method confirm = method("confirmDiscard");
            if ((Boolean) confirm.invoke(app) || field("placement").get(app) == null) {
                throw new AssertionError("Cancelling a pending placement prompt must preserve placement");
            }
            respond("Save");
            if (!(Boolean) confirm.invoke(app) || field("placement").get(app) != null
                    || ProjectIO.loadProject(project).getLayers().size() != 3) {
                throw new AssertionError("Saving from the prompt must include a pending placement");
            }
            Layers.Layer middle = list.getItems().get(1);
            list.getSelectionModel().select(middle);
            begin.invoke(app, image);
            Event.fireEvent(scene, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
                false, false, false, false));
            if (list.getItems().get(2) != middle || list.getSelectionModel().getSelectedIndex() != 1) {
                throw new AssertionError("Enter should place the image above the selected middle layer");
            }
            respond("Cancel");
            javafx.stage.WindowEvent close = new javafx.stage.WindowEvent(stage,
                javafx.stage.WindowEvent.WINDOW_CLOSE_REQUEST);
            Event.fireEvent(stage, close);
            if (!close.isConsumed() || !stage.isShowing()) {
                throw new AssertionError("Cancelling close must leave the edited document open");
            }
        } finally {
            stage.close();
            Files.deleteIfExists(project);
            Files.deleteIfExists(png);
            Files.deleteIfExists(invalid);
            Files.deleteIfExists(dir);
        }
    }

    private static void testPendingSelectionSave() throws Exception {
        Path project = Files.createTempFile("paint-selection-test-", ".paint");
        Stage stage = new Stage();
        try {
            AppShell app = new AppShell();
            field("hotkeys").set(app, new HotKeys(project.resolveSibling("unused-shortcuts.properties")));
            app.start(stage);
            BorderPane root = (BorderPane) stage.getScene().getRoot();
            VBox properties = (VBox) ((ScrollPane) root.getRight()).getContent();
            ((TextField) properties.getChildren().get(2)).setText("64");
            ((TextField) properties.getChildren().get(4)).setText("64");
            ((Button) properties.getChildren().get(5)).fire();
            @SuppressWarnings("unchecked")
            ListView<Layers.Layer> list = (ListView<Layers.Layer>) properties.getChildren().get(9);
            Layers.Layer source = list.getItems().get(0);
            source.getCanvas().getGraphicsContext2D().getPixelWriter().setColor(20, 20, Color.RED);
            ((Button) ((HBox) properties.getChildren().get(10)).getChildren().get(0)).fire();
            Layers.Layer destination = list.getSelectionModel().getSelectedItem();
            field("projectPath").set(app, project);
            Method save = method("saveProject", boolean.class);
            if (!(Boolean) save.invoke(app, false)) {
                throw new AssertionError("Initial project save failed");
            }
            list.getSelectionModel().select(source);
            SelectionTool selection = (SelectionTool) field("selectionTool").get(app);
            selection.setSelectionVariant(SelectionTool.SelectionVariant.RECTANGLE);
            selection.pressed(10, 10);
            selection.dragged(40, 40);
            selection.released(40, 40);
            list.requestFocus();
            Event.fireEvent(list, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
                false, false, false, false));
            if (selection.hasSelection() || stage.getTitle().startsWith("*")) {
                throw new AssertionError("Committing an unchanged selection must not dirty the document");
            }
            selection.pressed(10, 10);
            selection.dragged(40, 40);
            selection.released(40, 40);
            list.getSelectionModel().select(destination);
            respond("Cancel");
            if ((Boolean) method("confirmDiscard").invoke(app) || !selection.hasSelection()) {
                throw new AssertionError("A pending transfer must prompt before discarding");
            }
            if (!(Boolean) save.invoke(app, false) || selection.hasSelection() || stage.getTitle().startsWith("*")) {
                throw new AssertionError("Saving must commit the pending transfer and clear the dirty indicator");
            }
            Layers saved = ProjectIO.loadProject(project);
            expect(pixel(saved.getLayers().get(0).getCanvas(), 20, 20), 0xffff0000,
                "saved destination contains the transferred pixel");
            expect(pixel(saved.getLayers().get(1).getCanvas(), 20, 20), 0,
                "saved source no longer contains the transferred pixel");
        } finally {
            stage.close();
            Files.deleteIfExists(project);
        }
    }

    private static void drag(StackPane viewport, Canvas input, double fromX, double fromY,
            double toX, double toY) {
        Point2D start = input.localToScene(fromX, fromY);
        Point2D end = input.localToScene(toX, toY);
        mouse(viewport, MouseEvent.MOUSE_PRESSED, start, true);
        mouse(viewport, MouseEvent.MOUSE_DRAGGED, end, true);
        mouse(viewport, MouseEvent.MOUSE_RELEASED, end, false);
    }

    private static void mouse(StackPane viewport, javafx.event.EventType<MouseEvent> type,
            Point2D point, boolean down) {
        Event.fireEvent(viewport, new MouseEvent(type, point.getX(), point.getY(), point.getX(), point.getY(),
            MouseButton.PRIMARY, 1, false, false, false, false,
            down, false, false, false, false, true, null));
    }

    private static void respond(String buttonText) {
        Platform.runLater(() -> {
            for (Window window : Window.getWindows()) {
                if (window.getScene() != null && window.getScene().getRoot() instanceof DialogPane dialog) {
                    for (ButtonType type : dialog.getButtonTypes()) {
                        if (type.getText().equals(buttonText)) {
                            ((Button) dialog.lookupButton(type)).fire();
                            return;
                        }
                    }
                }
            }
            throw new AssertionError("Dialog button not found: " + buttonText);
        });
    }

    private static int pixel(Canvas canvas, int x, int y) {
        SnapshotParameters parameters = new SnapshotParameters();
        parameters.setFill(Color.TRANSPARENT);
        return canvas.snapshot(parameters, null).getPixelReader().getArgb(x, y);
    }

    private static int scenePixel(Scene scene, Canvas input, double x, double y) {
        Point2D point = input.localToScene(x, y);
        return scene.snapshot(null).getPixelReader().getArgb((int) point.getX(), (int) point.getY());
    }

    private static Method method(String name, Class<?>... types) throws Exception {
        Method result = AppShell.class.getDeclaredMethod(name, types);
        result.setAccessible(true);
        return result;
    }

    private static Field field(String name) throws Exception {
        Field result = AppShell.class.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    private static void expect(int actual, int expected, String message) {
        if (actual != expected) {
            throw new AssertionError(message + ": expected " + Integer.toHexString(expected)
                + ", got " + Integer.toHexString(actual));
        }
    }
}
