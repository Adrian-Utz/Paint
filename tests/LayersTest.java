import java.util.concurrent.FutureTask;

import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.transform.Scale;
import javafx.stage.Stage;
import javafx.stage.Window;
import myPaint.AppShell;
import myPaint.userTools.HandTool;
import myPaint.userTools.SelectionTool;
import myPaint.utils.Layers;
import myPaint.utils.Layers.Layer;
import myPaint.utils.PixelZoomView;
import myPaint.utils.HotKeys;

public class LayersTest {
    public static void main(String[] args) throws Exception {
        Platform.startup(() -> {});
        Platform.setImplicitExit(false);
        try {
            FutureTask<Void> tests = new FutureTask<>(() -> {
                testResizeAndLimits();
                testLayerControlsAndTools();
                testSelectionAcrossLayers();
                testLassoTransfer();
                testSmallCanvasZoom();
                testLargeCanvasPanning();
                return null;
            });
            Platform.runLater(tests);
            tests.get();
            System.out.println("Layers tests passed.");
        } finally {
            Platform.exit();
        }
    }

    private static void testLargeCanvasPanning() throws Exception {
        Stage stage = new Stage();
        try {
            AppShell app = newApp();
            app.start(stage);
            Scene scene = stage.getScene();
            BorderPane root = (BorderPane) scene.getRoot();
            VBox properties = (VBox) ((ScrollPane) root.getRight()).getContent();
            ((TextField) properties.getChildren().get(2)).setText("4000");
            ((TextField) properties.getChildren().get(4)).setText("4000");
            ((Button) properties.getChildren().get(5)).fire();
            root.applyCss();
            root.layout();

            StackPane viewport = (StackPane) root.getCenter();
            StackPane frame = (StackPane) viewport.getChildren().get(0);
            Canvas input = (Canvas) frame.getChildren().get(3);
            if (viewport.getWidth() > scene.getWidth() || viewport.getHeight() > scene.getHeight()) {
                throw new AssertionError("Drawing viewport must fit within the window: "
                    + viewport.getWidth() + " x " + viewport.getHeight());
            }
            VBox tools = (VBox) ((VBox) root.getLeft()).getChildren().get(1);
            ((Button) tools.getChildren().get(3)).fire();
            pan(viewport, 10000, 10000);
            assertVisible(viewport, input, 0, 0, "top-left");
            pan(viewport, -10000, 0);
            assertVisible(viewport, input, 4000, 0, "top-right");
            pan(viewport, 10000, -10000);
            assertVisible(viewport, input, 0, 4000, "bottom-left");
            pan(viewport, -10000, -10000);
            assertVisible(viewport, input, 4000, 4000, "bottom-right");

            var handField = AppShell.class.getDeclaredField("handTool");
            handField.setAccessible(true);
            HandTool hand = (HandTool) handField.get(app);
            for (int i = 0; i < 7; i++) {
                hand.zoomAt(1);
            }
            pan(viewport, 30000, 30000);
            assertVisible(viewport, input, 0, 0, "zoomed top-left");
            pan(viewport, -30000, -30000);
            assertVisible(viewport, input, 4000, 4000, "zoomed bottom-right");
            for (int i = 0; i < 35; i++) {
                hand.zoomAt(-1);
            }
            assertVisible(viewport, input, 0, 0, "zoomed-out top-left");
            assertVisible(viewport, input, 4000, 4000, "zoomed-out bottom-right");
        } finally {
            stage.close();
        }
    }

    private static void pan(StackPane viewport, double dx, double dy) {
        Event.fireEvent(viewport, new MouseEvent(viewport, viewport, MouseEvent.MOUSE_PRESSED, 0, 0, 0, 0,
            MouseButton.PRIMARY, 1, false, false, false, false,
            true, false, false, false, false, true, null));
        Event.fireEvent(viewport, new MouseEvent(viewport, viewport, MouseEvent.MOUSE_DRAGGED, dx, dy, dx, dy,
            MouseButton.PRIMARY, 1, false, false, false, false,
            true, false, false, false, false, true, null));
    }

    private static void assertVisible(StackPane viewport, Canvas canvas, double x, double y, String corner) {
        var viewportBounds = viewport.localToScene(viewport.getBoundsInLocal());
        var point = canvas.localToScene(x, y);
        if (point.getX() < viewportBounds.getMinX() - 5 || point.getX() > viewportBounds.getMaxX() + 5
                || point.getY() < viewportBounds.getMinY() - 5 || point.getY() > viewportBounds.getMaxY() + 5) {
            throw new AssertionError(corner + " canvas corner is outside the viewport: " + point
                + ", viewport " + viewportBounds);
        }
    }

    private static void testSmallCanvasZoom() throws Exception {
        Stage stage = new Stage();
        try {
            AppShell app = newApp();
            app.start(stage);
            Scene scene = stage.getScene();
            BorderPane root = (BorderPane) scene.getRoot();
            VBox sidebar = (VBox) root.getLeft();
            VBox tools = (VBox) sidebar.getChildren().get(1);
            Button brush = (Button) tools.getChildren().get(0);
            Button eraser = (Button) tools.getChildren().get(1);
            Slider size = (Slider) ((VBox) sidebar.getChildren().get(2)).getChildren().get(3);
            Slider feather = (Slider) ((VBox) sidebar.getChildren().get(3)).getChildren().get(4);
            VBox properties = (VBox) ((ScrollPane) root.getRight()).getContent();
            ((TextField) properties.getChildren().get(2)).setText("64");
            ((TextField) properties.getChildren().get(4)).setText("64");
            ((Button) properties.getChildren().get(5)).fire();
            StackPane frame = (StackPane) ((StackPane) root.getCenter()).getChildren().get(0);
            StackPane layerPane = (StackPane) frame.getChildren().get(0);
            Canvas input = (Canvas) frame.getChildren().get(3);
            Canvas layer = (Canvas) layerPane.getChildren().get(0);
            size.setValue(1);
            feather.setValue(0);
            brush.fire();
            press(input, 32, 32);
            expect(pixel(layer, 32, 32), 0xff000000, "hard brush pixel on 64x64 canvas");
            expect(pixel(layer, 31, 32), 0, "hard brush has no source fringe");
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            PixelZoomView preview = (PixelZoomView) frame.getChildren().get(1);
            preview.setOutputScale(1.25, 1.25);
            if (!preview.isVisible()) {
                throw new AssertionError("Display scaling should enable the pixel preview at 100% zoom");
            }
            preview.setOutputScale(stage.getOutputScaleX(), stage.getOutputScaleY());

            var handField = AppShell.class.getDeclaredField("handTool");
            handField.setAccessible(true);
            HandTool hand = (HandTool) handField.get(app);
            for (int i = 0; i < 20; i++) {
                hand.zoomAt(1);
            }
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            int background = scenePixel(scene, input, 28.5, 32.5);
            expect(scenePixel(scene, input, 32.5, 32.5), 0xff000000, "zoomed pixel remains opaque");
            expect(scenePixel(scene, input, 31.5, 32.5), background, "zoom does not blur into adjacent pixel");
            expect(scenePixel(scene, input, 33.5, 32.5), background, "zoom does not blur the opposite edge");

            preview.setOutputScale(1.25, 1.25);
            SnapshotParameters highDpi = new SnapshotParameters();
            highDpi.setTransform(new Scale(1.25, 1.25));
            var highDpiImage = scene.getRoot().snapshot(highDpi, null);
            var center = input.localToScene(32.5, 32.5);
            var adjacent = input.localToScene(31.5, 32.5);
            var empty = input.localToScene(28.5, 32.5);
            int adjacentColor = highDpiImage.getPixelReader().getArgb(
                (int) (adjacent.getX() * 1.25), (int) (adjacent.getY() * 1.25));
            int emptyColor = highDpiImage.getPixelReader().getArgb(
                (int) (empty.getX() * 1.25), (int) (empty.getY() * 1.25));
            expect(highDpiImage.getPixelReader().getArgb((int) (center.getX() * 1.25),
                (int) (center.getY() * 1.25)), 0xff000000, "high-DPI pixel remains opaque");
            expect(adjacentColor, emptyColor, "high-DPI zoom does not blur into adjacent pixel");
            preview.setOutputScale(stage.getOutputScaleX(), stage.getOutputScaleY());

            press(input, 36, 32);
            expect(scenePixel(scene, input, 36.5, 32.5), 0xff000000, "zoom preview updates while drawing");
            brush.fire();
            eraser.fire();
            press(input, 36, 32);
            expect(scenePixel(scene, input, 36.5, 32.5), background, "zoom preview updates after erasing");
            eraser.fire();
            HBox layerActions = (HBox) properties.getChildren().get(10);
            ((Button) layerActions.getChildren().get(0)).fire();
            @SuppressWarnings("unchecked")
            ListView<Layer> layerList = (ListView<Layer>) properties.getChildren().get(9);
            Layer top = layerList.getSelectionModel().getSelectedItem();
            ColorPicker picker = (ColorPicker) ((VBox) sidebar.getChildren().get(2)).getChildren().get(1);
            picker.setValue(Color.color(1, 0, 0, 0.5));
            brush.fire();
            press(input, 32, 32);
            expect(scenePixel(scene, input, 32.5, 32.5), 0xff800000,
                "zoom preview composites the translucent top layer");
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            CheckBox visibility = findVisibility(layerList, top.getName());
            visibility.fire();
            expect(scenePixel(scene, input, 32.5, 32.5), 0xff000000, "zoom preview hides a layer");
            brush.fire();
            ((Button) tools.getChildren().get(4)).fire();
            press(input, 32, 32);
            if (!Color.BLACK.equals(picker.getValue())) {
                throw new AssertionError("Eyedropper must sample visible layers while zoomed");
            }
            for (int i = 0; i < 7; i++) {
                hand.zoomAt(-1);
                expect(scenePixel(scene, input, 32.5, 32.5), 0xff000000,
                    "fractional zoom keeps the pixel center sharp");
            }
            layerList.getSelectionModel().select(layerList.getItems().get(1));
            ((Button) tools.getChildren().get(4)).fire();
            ((Button) tools.getChildren().get(5)).fire();
            var selectionField = AppShell.class.getDeclaredField("selectionTool");
            selectionField.setAccessible(true);
            SelectionTool selection = (SelectionTool) selectionField.get(app);
            selection.setSelectionVariant(SelectionTool.SelectionVariant.RECTANGLE);
            selection.pressed(20, 20);
            selection.dragged(44, 44);
            selection.released(44, 44);
            selection.pressed(32, 32);
            selection.dragged(36, 32);
            selection.released(36, 32);
            Event.fireEvent(scene, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
                false, false, false, false));
            expect(pixel(layer, 36, 32), 0xff000000, "selection commits to the source layer");
            expect(scenePixel(scene, input, 36.5, 32.5), 0xff000000, "zoom preview updates after selection commit");
            ((TextField) properties.getChildren().get(2)).setText("513");
            ((TextField) properties.getChildren().get(4)).setText("513");
            ((Button) properties.getChildren().get(5)).fire();
            if (preview.isVisible() || layerPane.getOpacity() != 1) {
                throw new AssertionError("Oversized previews should use the normal layer view");
            }
            ((TextField) properties.getChildren().get(2)).setText("64");
            ((TextField) properties.getChildren().get(4)).setText("64");
            ((Button) properties.getChildren().get(5)).fire();
            if (!preview.isVisible() || layerPane.getOpacity() != 0) {
                throw new AssertionError("Returning to a small canvas should restore the pixel preview");
            }
            for (int i = 0; i < 20; i++) {
                hand.zoomAt(-1);
            }
            if (layerPane.getOpacity() != 1) {
                throw new AssertionError("Zooming out must restore the normal layer view");
            }
            expect(pixel(layer, 36, 32), 0xff000000, "zoom must not alter document pixels");
        } finally {
            stage.close();
        }
    }

    private static int scenePixel(Scene scene, Canvas input, double x, double y) {
        var point = input.localToScene(x, y);
        return scene.snapshot(null).getPixelReader().getArgb((int) Math.floor(point.getX()),
            (int) Math.floor(point.getY()));
    }

    private static void testResizeAndLimits() {
        Layers layers = new Layers(3, 3);
        Layer bottom = layers.getLayers().get(0);
        bottom.getCanvas().getGraphicsContext2D().getPixelWriter().setColor(0, 0, Color.RED);
        bottom.getCanvas().getGraphicsContext2D().getPixelWriter().setColor(2, 2, Color.BLUE);
        Layer top = layers.add();
        top.getCanvas().getGraphicsContext2D().getPixelWriter().setColor(1, 1, Color.color(0, 1, 0, 0.5));
        top.getCanvas().setVisible(false);

        layers.resize(2, 2);
        expect(pixel(bottom.getCanvas(), 0, 0), 0xffff0000, "resize keeps top-left pixel");
        expect(pixel(top.getCanvas(), 1, 1), 0x8000ff00, "resize preserves hidden layer alpha");
        if (top.getCanvas().isVisible()) {
            throw new AssertionError("Resizing must not show a hidden layer");
        }
        layers.resize(4, 4);
        expect(pixel(bottom.getCanvas(), 2, 2), 0, "cropped pixels do not return on expansion");
        expect(pixel(bottom.getCanvas(), 3, 3), 0, "expanded area is transparent");
        expect(pixel(top.getCanvas(), 1, 1), 0x8000ff00, "hidden layer survives expansion");

        for (int[] invalid : new int[][] {{0, 1}, {1, 0}, {Layers.MAX_DIMENSION + 1, 1}, {1, Layers.MAX_DIMENSION + 1}}) {
            try {
                layers.resize(invalid[0], invalid[1]);
                throw new AssertionError("Invalid size accepted");
            } catch (IllegalArgumentException expected) {
                if (layers.getWidth() != 4 || layers.getHeight() != 4) {
                    throw new AssertionError("Invalid resize changed the document");
                }
            }
        }
        layers.remove(top);
        layers.remove(bottom);
        layers.resize(Layers.MAX_DIMENSION, Layers.MAX_DIMENSION);
        if (layers.getWidth() != Layers.MAX_DIMENSION) {
            throw new AssertionError("Maximum size should be accepted");
        }
        Layers wide = new Layers(Layers.MAX_DIMENSION, 1);
        wide.getLayers().get(0).getCanvas().getGraphicsContext2D().getPixelWriter()
            .setColor(Layers.MAX_DIMENSION - 1, 0, Color.RED);
        expect(pixel(wide.getLayers().get(0).getCanvas(), Layers.MAX_DIMENSION - 1, 0),
            0xffff0000, "maximum dimension retains addressable pixels");
    }

    private static void testLayerControlsAndTools() throws Exception {
        Stage stage = new Stage();
        try {
            newApp().start(stage);
            Scene scene = stage.getScene();
            BorderPane root = (BorderPane) scene.getRoot();
            VBox tools = (VBox) ((VBox) root.getLeft()).getChildren().get(1);
            Button brush = (Button) tools.getChildren().get(0);
            Button eraser = (Button) tools.getChildren().get(1);
            Button fill = (Button) tools.getChildren().get(2);
            Button pickerTool = (Button) tools.getChildren().get(4);
            VBox sharedSettings = (VBox) ((VBox) root.getLeft()).getChildren().get(2);
            ColorPicker colorPicker = (ColorPicker) sharedSettings.getChildren().get(1);
            StackPane frame = (StackPane) ((StackPane) root.getCenter()).getChildren().get(0);
            StackPane layerPane = (StackPane) frame.getChildren().get(0);
            Canvas input = (Canvas) frame.getChildren().get(3);
            VBox panel = (VBox) ((ScrollPane) root.getRight()).getContent();
            TextField width = (TextField) panel.getChildren().get(2);
            TextField height = (TextField) panel.getChildren().get(4);
            Button apply = (Button) panel.getChildren().get(5);
            Label error = (Label) panel.getChildren().get(6);
            @SuppressWarnings("unchecked")
            ListView<Layer> list = (ListView<Layer>) panel.getChildren().get(9);
            HBox actions = (HBox) panel.getChildren().get(10);
            Button add = (Button) actions.getChildren().get(0);
            Button delete = (Button) actions.getChildren().get(1);
            Button rename = (Button) actions.getChildren().get(2);
            HBox order = (HBox) panel.getChildren().get(11);
            Button down = (Button) order.getChildren().get(1);

            Layer bottom = list.getItems().get(0);
            bottom.getCanvas().getGraphicsContext2D().getPixelWriter().setColor(10, 10, Color.RED);
            brush.fire();
            add.fire();
            Layer top = list.getSelectionModel().getSelectedItem();
            press(input, 10, 10);
            expect(pixel(top.getCanvas(), 10, 10), 0xff000000, "brush targets new layer");
            expect(pixel(bottom.getCanvas(), 10, 10), 0xffff0000, "brush leaves lower layer intact");
            expect(pixel(layerPane, 10, 10), 0xff000000, "top layer composites above lower layer");

            down.fire();
            if (list.getItems().get(1) != top || list.getSelectionModel().getSelectedItem() != top) {
                throw new AssertionError("Reordering must keep the active layer selected");
            }
            expect(pixel(layerPane, 10, 10), 0xffff0000, "reordered layer composites underneath");
            eraser.fire();
            press(input, 10, 10);
            expect(pixel(top.getCanvas(), 10, 10), 0, "eraser targets selected layer");
            expect(pixel(bottom.getCanvas(), 10, 10), 0xffff0000, "eraser leaves other layers intact");
            eraser.fire();
            pickerTool.fire();
            press(input, 10, 10);
            if (!Color.RED.equals(colorPicker.getValue())) {
                throw new AssertionError("Eyedropper must sample visible composited layers: " + colorPicker.getValue());
            }
            pickerTool.fire();
            colorPicker.setValue(Color.BLACK);

            Platform.runLater(() -> {
                for (Window window : Window.getWindows()) {
                    if (window.getScene() != null && window.getScene().getRoot() instanceof DialogPane dialog) {
                        ((TextField) dialog.lookup(".text-field")).setText("Sketch");
                        ((Button) dialog.lookupButton(ButtonType.OK)).fire();
                        return;
                    }
                }
                throw new AssertionError("Rename dialog not found");
            });
            rename.fire();
            if (!top.getName().equals("Sketch")) {
                throw new AssertionError("Rename should update the selected layer");
            }

            scene.getRoot().applyCss();
            scene.getRoot().layout();
            CheckBox visibility = findVisibility(list, top.getName());
            visibility.fire();
            brush.fire();
            press(input, 12, 12);
            expect(pixel(top.getCanvas(), 12, 12), 0, "hidden layer cannot be edited");
            visibility.fire();
            press(input, 12, 12);
            expect(pixel(top.getCanvas(), 12, 12), 0xff000000, "visible layer can be edited again");

            width.setText("0");
            height.setText("20");
            apply.fire();
            if (error.getText().isEmpty() || input.getWidth() != 1060) {
                throw new AssertionError("Invalid UI size should be rejected visibly");
            }
            width.setText("20");
            apply.fire();
            if (!error.getText().isEmpty() || input.getWidth() != 20 || input.getHeight() != 20) {
                throw new AssertionError("Valid UI size should update the input canvas");
            }
            expect(pixel(top.getCanvas(), 12, 12), 0xff000000, "resize preserves selected layer pixels");
            expect(pixel(bottom.getCanvas(), 10, 10), 0xffff0000, "resize preserves other layer pixels");
            list.getSelectionModel().select(bottom);
            fill.fire();
            press(input, 0, 0);
            expect(pixel(bottom.getCanvas(), 0, 0), 0xff000000, "fill targets selected layer");
            expect(pixel(top.getCanvas(), 0, 0), 0, "fill leaves other layers intact");
            list.getSelectionModel().select(top);
            fill.fire();
            brush.fire();

            delete.fire();
            respondToConfirmation(ButtonType.CANCEL);
            delete.fire();
            if (list.getItems().size() != 1) {
                throw new AssertionError("Cancel should retain last layer");
            }
            respondToConfirmation(ButtonType.OK);
            delete.fire();
            if (!list.getItems().isEmpty()) {
                throw new AssertionError("Confirmed deletion should allow zero layers");
            }
            press(input, 5, 5);
            add.fire();
            if (list.getItems().size() != 1 || list.getSelectionModel().getSelectedItem() == null) {
                throw new AssertionError("Adding after last deletion should select the new layer");
            }
            press(input, 5, 5);
            expect(pixel(list.getItems().get(0).getCanvas(), 5, 5), 0xff000000,
                "drawing resumes after adding a layer");
        } finally {
            stage.close();
        }
    }

    private static void testSelectionAcrossLayers() throws Exception {
        Stage stage = new Stage();
        try {
            AppShell app = newApp();
            app.start(stage);
            Scene scene = stage.getScene();
            BorderPane root = (BorderPane) scene.getRoot();
            VBox panel = (VBox) ((ScrollPane) root.getRight()).getContent();
            ((TextField) panel.getChildren().get(2)).setText("64");
            ((TextField) panel.getChildren().get(4)).setText("64");
            ((Button) panel.getChildren().get(5)).fire();
            root.applyCss();
            root.layout();
            @SuppressWarnings("unchecked")
            ListView<Layer> list = (ListView<Layer>) panel.getChildren().get(9);
            HBox actions = (HBox) panel.getChildren().get(10);
            Button add = (Button) actions.getChildren().get(0);
            Button delete = (Button) actions.getChildren().get(1);
            Button down = (Button) ((HBox) panel.getChildren().get(11)).getChildren().get(1);
            Canvas input = (Canvas) ((StackPane) ((StackPane) root.getCenter()).getChildren().get(0))
                .getChildren().get(3);
            Layer source = list.getItems().get(0);
            source.getCanvas().getGraphicsContext2D().setFill(Color.RED);
            source.getCanvas().getGraphicsContext2D().fillRect(20, 20, 8, 8);
            add.fire();
            Layer destination = list.getSelectionModel().getSelectedItem();
            list.getSelectionModel().select(source);
            ((Button) ((VBox) ((VBox) root.getLeft()).getChildren().get(1)).getChildren().get(5)).fire();
            var selectionField = AppShell.class.getDeclaredField("selectionTool");
            selectionField.setAccessible(true);
            SelectionTool selection = (SelectionTool) selectionField.get(app);
            selection.setSelectionVariant(SelectionTool.SelectionVariant.RECTANGLE);
            drag(input, 10, 10, 50, 50);
            list.getSelectionModel().select(destination);
            if (!selection.hasSelection() || !selection.hasPendingChanges()) {
                throw new AssertionError("Selecting a destination must keep the selection editable and pending");
            }
            list.getSelectionModel().clearSelection();
            if (list.getSelectionModel().getSelectedItem() != destination
                    || list.getSelectionModel().getSelectedIndex() != list.getItems().indexOf(destination)
                    || !selection.hasSelection()) {
                throw new AssertionError("Clearing the list selection must retain the active selection and layer");
            }
            down.fire();
            if (!selection.hasSelection() || list.getSelectionModel().getSelectedItem() != destination) {
                throw new AssertionError("Reordering must retain the selection and destination");
            }
            if (selection.getSelectionWidth() != 40 || selection.getSelectionHeight() != 40) {
                throw new AssertionError("Unexpected initial selection bounds: "
                    + selection.getSelectionWidth() + " x " + selection.getSelectionHeight());
            }
            drag(input, 30, 30, 35, 35);
            if (selection.getSelectionX() != 15 || selection.getSelectionY() != 15) {
                throw new AssertionError("Selection did not move: x=" + selection.getSelectionX()
                    + ", y=" + selection.getSelectionY());
            }
            drag(input, 55, 55, 63, 63);
            if (selection.getSelectionX() != 15 || selection.getSelectionWidth() != 48) {
                throw new AssertionError("Selection must remain movable and resizable after changing layers: x="
                    + selection.getSelectionX() + ", width=" + selection.getSelectionWidth());
            }
            list.requestFocus();
            Event.fireEvent(list, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
                false, false, false, false));
            if (selection.hasSelection()) {
                throw new AssertionError("Enter must commit the selection while the layer list has focus");
            }
            expect(pixel(source.getCanvas(), 20, 20), 0, "transfer clears the original layer");
            expect(pixel(destination.getCanvas(), 28, 28), 0xffff0000, "transfer draws on the destination");

            drag(input, 15, 15, 55, 55);
            list.getSelectionModel().select(source);
            list.getSelectionModel().select(destination);
            if (!selection.hasSelection() || selection.hasPendingChanges()) {
                throw new AssertionError("Returning to the source without moving must not create a pending edit");
            }
            list.getSelectionModel().select(source);
            Event.fireEvent(list, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE,
                false, false, false, false));
            if (selection.hasSelection()) {
                throw new AssertionError("Escape must cancel the selection while the layer list has focus");
            }
            expect(pixel(destination.getCanvas(), 28, 28), 0xffff0000, "cancel preserves the source pixels");
            expect(pixel(source.getCanvas(), 28, 28), 0, "cancel does not draw on the destination");

            list.getSelectionModel().select(destination);
            drag(input, 15, 15, 55, 55);
            list.getSelectionModel().select(source);
            root.applyCss();
            root.layout();
            CheckBox sourceVisibility = findVisibility(list, destination.getName());
            sourceVisibility.fire();
            if (destination.getCanvas().isVisible() || !selection.hasSelection()) {
                throw new AssertionError("Hiding the source must retain the selection");
            }
            respondToConfirmation(ButtonType.OK);
            list.getSelectionModel().select(destination);
            if (list.getSelectionModel().getSelectedItem() != source
                    || list.getSelectionModel().getSelectedIndex() != list.getItems().indexOf(source)
                    || !selection.hasSelection()) {
                throw new AssertionError("A hidden destination must be rejected without losing the selection");
            }
            root.applyCss();
            root.layout();
            CheckBox hiddenVisibility = findVisibility(list, destination.getName());
            boolean[] unexpectedDialog = { false };
            Platform.runLater(() -> {
                for (Window window : Window.getWindows()) {
                    if (window.getScene() != null && window.getScene().getRoot() instanceof DialogPane dialog) {
                        unexpectedDialog[0] = true;
                        ((Button) dialog.lookupButton(ButtonType.OK)).fire();
                        break;
                    }
                }
            });
            click(hiddenVisibility);
            Object eventDrain = new Object();
            Platform.runLater(() -> Platform.exitNestedEventLoop(eventDrain, null));
            Platform.enterNestedEventLoop(eventDrain);
            if (unexpectedDialog[0] || !destination.getCanvas().isVisible()
                    || list.getSelectionModel().getSelectedItem() != source || !selection.hasSelection()) {
                throw new AssertionError("The hidden layer checkbox must be usable without selecting that layer: dialog="
                    + unexpectedDialog[0] + ", visible=" + destination.getCanvas().isVisible()
                    + ", selected=" + list.getSelectionModel().getSelectedItem() + ", source=" + source
                    + ", selection=" + selection.hasSelection());
            }
            hiddenVisibility.fire();
            respondToConfirmation(ButtonType.OK);
            findVisibility(list, source.getName()).fire();
            if (!source.getCanvas().isVisible() || !selection.hasSelection()) {
                throw new AssertionError("The active destination cannot be hidden during a selection");
            }
            list.requestFocus();
            Event.fireEvent(list, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
                false, false, false, false));
            expect(pixel(destination.getCanvas(), 28, 28), 0, "hidden source is cleared on transfer");
            expect(pixel(source.getCanvas(), 28, 28), 0xffff0000, "hidden source is copied on transfer");

            drag(input, 15, 15, 55, 55);
            add.fire();
            Layer added = list.getSelectionModel().getSelectedItem();
            if (!selection.hasSelection() || !selection.hasPendingChanges() || added == source) {
                throw new AssertionError("Adding a layer must retain the selection and select the new destination");
            }
            respondToConfirmation(ButtonType.CANCEL);
            delete.fire();
            if (list.getSelectionModel().getSelectedItem() != added || !selection.hasSelection()) {
                throw new AssertionError("Cancelling deletion must retain the pending selection");
            }
            respondToConfirmation(ButtonType.OK);
            delete.fire();
            if (selection.hasSelection() || list.getItems().contains(added)) {
                throw new AssertionError("Confirmed deletion must discard the selection and remove the destination");
            }
            expect(pixel(source.getCanvas(), 28, 28), 0xffff0000, "deleting destination leaves source intact");

            drag(input, 15, 15, 55, 55);
            findVisibility(list, destination.getName()).fire();
            list.getSelectionModel().select(destination);
            press(input, 2, 2);
            expect(pixel(source.getCanvas(), 28, 28), 0, "clicking outside clears the transfer source");
            expect(pixel(destination.getCanvas(), 28, 28), 0xffff0000,
                "clicking outside commits to the destination");

            drag(input, 15, 15, 55, 55);
            list.getSelectionModel().select(source);
            Button select = (Button) ((VBox) ((VBox) root.getLeft()).getChildren().get(1)).getChildren().get(5);
            select.fire();
            expect(pixel(destination.getCanvas(), 28, 28), 0, "switching tools commits the transfer source");
            expect(pixel(source.getCanvas(), 28, 28), 0xffff0000,
                "switching tools commits the transfer destination");

            select.fire();
            drag(input, 15, 15, 55, 55);
            list.getSelectionModel().select(destination);
            ((TextField) panel.getChildren().get(2)).setText("32");
            ((TextField) panel.getChildren().get(4)).setText("32");
            ((Button) panel.getChildren().get(5)).fire();
            expect(pixel(source.getCanvas(), 28, 28), 0, "resizing commits the transfer source");
            expect(pixel(destination.getCanvas(), 28, 28), 0xffff0000,
                "resizing commits the transfer destination before clipping");
        } finally {
            stage.close();
        }
    }

    private static void testLassoTransfer() {
        Canvas source = new Canvas(64, 64);
        Canvas destination = new Canvas(64, 64);
        Canvas overlay = new Canvas(64, 64);
        source.getGraphicsContext2D().getPixelWriter().setColor(15, 15, Color.color(1, 0, 0, 0.5));
        source.getGraphicsContext2D().getPixelWriter().setColor(42, 42, Color.GREEN);
        destination.getGraphicsContext2D().getPixelWriter().setColor(15, 15, Color.BLUE);
        SelectionTool selection = new SelectionTool(overlay.getGraphicsContext2D(), source, 64, 64);
        selection.pressed(10, 10);
        selection.dragged(50, 10);
        selection.dragged(10, 50);
        selection.released(10, 10);
        selection.setImageCanvas(destination);
        if (!selection.commit()) {
            throw new AssertionError("An unmoved selection must transfer to the new layer");
        }
        expect(pixel(source, 15, 15), 0, "lasso clears selected source pixels");
        expect(pixel(source, 42, 42), 0xff008000, "lasso preserves pixels outside its path");
        expect(pixel(destination, 15, 15), 0xff80007f, "transferred alpha composites over destination");

        Canvas filled = new Canvas(64, 64);
        filled.getGraphicsContext2D().setFill(Color.RED);
        filled.getGraphicsContext2D().fillRect(0, 0, 64, 64);
        SelectionTool rectangleLasso = new SelectionTool(new Canvas(64, 64).getGraphicsContext2D(), filled, 64, 64);
        rectangleLasso.pressed(10, 10);
        rectangleLasso.dragged(50, 10);
        rectangleLasso.dragged(50, 50);
        rectangleLasso.dragged(10, 50);
        rectangleLasso.released(10, 10);
        rectangleLasso.setImageCanvas(new Canvas(64, 64));
        rectangleLasso.commit();
        expect(pixel(filled, 20, 20), 0, "full-bounds lasso clears selected pixels");
        expect(pixel(filled, 55, 55), 0xffff0000, "full-bounds lasso preserves surrounding pixels");
    }

    private static CheckBox findVisibility(ListView<Layer> list, String name) {
        for (var node : list.lookupAll(".list-cell")) {
            ListCell<?> cell = (ListCell<?>) node;
            if (cell.getGraphic() instanceof HBox row
                    && ((Label) row.getChildren().get(1)).getText().equals(name)) {
                return (CheckBox) row.getChildren().get(0);
            }
        }
        throw new AssertionError("Layer visibility control not found: " + name);
    }

    private static void respondToConfirmation(ButtonType response) {
        Platform.runLater(() -> {
            for (Window window : Window.getWindows()) {
                if (window.getScene() != null && window.getScene().getRoot() instanceof DialogPane dialog) {
                    ((Button) dialog.lookupButton(response)).fire();
                    return;
                }

            }
            throw new AssertionError("Confirmation dialog not found");
        });
    }

    private static AppShell newApp() throws Exception {
        AppShell app = new AppShell();
        var field = AppShell.class.getDeclaredField("hotkeys");
        field.setAccessible(true);
        field.set(app, new HotKeys(java.nio.file.Path.of(System.getProperty("java.io.tmpdir"),
            "paint-test-" + java.util.UUID.randomUUID() + ".properties")));
        return app;
    }

    private static void press(Canvas canvas, double x, double y) {
        var scenePoint = canvas.localToScene(x, y);
        PickResult pick = new PickResult(canvas, scenePoint.getX(), scenePoint.getY());
        Event.fireEvent(canvas, new MouseEvent(canvas, canvas, MouseEvent.MOUSE_PRESSED, x, y, x, y,
            MouseButton.PRIMARY, 1, false, false, false, false,
            true, false, false, false, false, true, pick));
        Event.fireEvent(canvas, new MouseEvent(canvas, canvas, MouseEvent.MOUSE_RELEASED, x, y, x, y,
            MouseButton.PRIMARY, 1, false, false, false, false,
            false, false, false, false, false, true, pick));
    }

    private static void drag(Canvas canvas, double x1, double y1, double x2, double y2) {
        mouse(canvas, MouseEvent.MOUSE_PRESSED, x1, y1, true);
        mouse(canvas, MouseEvent.MOUSE_DRAGGED, x2, y2, true);
        mouse(canvas, MouseEvent.MOUSE_RELEASED, x2, y2, false);
    }

    private static void mouse(Canvas canvas, javafx.event.EventType<MouseEvent> type,
            double x, double y, boolean down) {
        var scenePoint = canvas.localToScene(x, y);
        PickResult pick = new PickResult(canvas, new javafx.geometry.Point3D(x, y, 0), 1);
        Event.fireEvent(canvas, new MouseEvent(type, scenePoint.getX(), scenePoint.getY(),
            scenePoint.getX(), scenePoint.getY(),
            MouseButton.PRIMARY, 1, false, false, false, false,
            down, false, false, false, false, true, pick));
    }

    private static void click(CheckBox checkbox) {
        double x = checkbox.getWidth() / 2;
        double y = checkbox.getHeight() / 2;
        var point = checkbox.localToScene(x, y);
        PickResult pick = new PickResult(checkbox, new javafx.geometry.Point3D(x, y, 0), 1);
        for (var type : java.util.List.of(MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED)) {
            Event.fireEvent(checkbox, new MouseEvent(type, point.getX(), point.getY(), point.getX(), point.getY(),
                MouseButton.PRIMARY, 1, false, false, false, false,
                type == MouseEvent.MOUSE_PRESSED, false, false, false, false, true, pick));
        }
    }

    private static int pixel(javafx.scene.Node node, int x, int y) {
        SnapshotParameters parameters = new SnapshotParameters();
        parameters.setFill(Color.TRANSPARENT);
        boolean visible = node.isVisible();
        try {
            node.setVisible(true);
            return node.snapshot(parameters, null).getPixelReader().getArgb(x, y);
        } finally {
            node.setVisible(visible);
        }
    }

    private static void expect(int actual, int expected, String message) {
        if (actual != expected) {
            throw new AssertionError(message + ": expected " + Integer.toHexString(expected)
                + ", got " + Integer.toHexString(actual));
        }
    }
}
