import java.util.concurrent.FutureTask;

import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Slider;
import javafx.scene.image.PixelReader;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import myPaint.AppShell;
import myPaint.controls.MouseListener;
import myPaint.userTools.BrushTool;
import myPaint.userTools.BucketTool;
import myPaint.userTools.EraserTool;
import myPaint.userTools.EyedropperTool;
import myPaint.userTools.HandTool;
import myPaint.userTools.SelectionTool;
import myPaint.utils.ToolSettings;
import myPaint.utils.ToolType;

public class BucketToolTest {
	public static void main(String[] args) throws Exception {
		Platform.startup(() -> {});
		try {
			FutureTask<Void> tests = new FutureTask<>(() -> {
				testConnectedPixelsAndAlpha();
				testTransparentReplacementAndBounds();
				testLargeRegion();
				testMouseFillUsesCurrentSharedColor();
				testSharedSettingsInSidebar();
				return null;
			});
			Platform.runLater(tests);
			tests.get();
			System.out.println("BucketTool tests passed.");
		} finally {
			Platform.exit();
		}
	}

	private static PixelReader pixels(Canvas canvas) {
		SnapshotParameters params = new SnapshotParameters();
		params.setFill(Color.TRANSPARENT);
		return canvas.snapshot(params, null).getPixelReader();
	}

	private static void expect(int actual, int expected, String message) {
		if (actual != expected) {
			throw new AssertionError(message + ": expected " + Integer.toHexString(expected)
					+ ", got " + Integer.toHexString(actual));
		}
	}

	private static void testConnectedPixelsAndAlpha() {
		Canvas canvas = new Canvas(3, 3);
		var writer = canvas.getGraphicsContext2D().getPixelWriter();
		for (int y = 0; y < 3; y++) {
			for (int x = 0; x < 3; x++) {
				writer.setColor(x, y, Color.BLUE);
			}
		}
		writer.setColor(0, 0, Color.RED);
		writer.setColor(1, 0, Color.RED);
		writer.setColor(2, 1, Color.RED);
		writer.setColor(0, 1, Color.color(1, 0, 0, 0.5));

		new BucketTool(canvas).fill(0.5, 0.5, Color.color(0, 1, 0, 0.5));
		PixelReader result = pixels(canvas);
		expect(result.getArgb(0, 0), 0x8000ff00, "replacement RGBA");
		expect(result.getArgb(1, 0), 0x8000ff00, "adjacent pixel");
		expect(result.getArgb(2, 1), 0xffff0000, "diagonal-only pixel");
		expect(result.getArgb(0, 1), 0x80ff0000, "different alpha");
		expect(result.getArgb(2, 0), 0xff0000ff, "boundary");
	}

	private static void testTransparentReplacementAndBounds() {
		Canvas canvas = new Canvas(3, 1);
		var writer = canvas.getGraphicsContext2D().getPixelWriter();
		writer.setColor(0, 0, Color.RED);
		writer.setColor(1, 0, Color.RED);
		writer.setColor(2, 0, Color.BLUE);
		BucketTool bucket = new BucketTool(canvas);
		bucket.fill(-1, 0, Color.GREEN);
		bucket.fill(3, 0, Color.GREEN);
		bucket.fill(0, 0, Color.TRANSPARENT);
		PixelReader result = pixels(canvas);
		expect(result.getArgb(0, 0), 0, "transparent replacement");
		expect(result.getArgb(1, 0), 0, "connected transparent replacement");
		expect(result.getArgb(2, 0), 0xff0000ff, "unaffected pixel");
		bucket.fill(0, 0, Color.TRANSPARENT);
		bucket.fill(0, 0, Color.RED);
		result = pixels(canvas);
		expect(result.getArgb(1, 0), 0xffff0000, "fill transparent region");
	}

	private static void testLargeRegion() {
		Canvas canvas = new Canvas(1060, 740);
		new BucketTool(canvas).fill(0, 0, Color.RED);
		expect(pixels(canvas).getArgb(1059, 739), 0xffff0000, "large connected region");
	}

	private static void testMouseFillUsesCurrentSharedColor() {
		Canvas canvas = new Canvas(20, 20);
		Canvas overlay = new Canvas(20, 20);
		StackPane viewport = new StackPane();
		BrushTool brush = new BrushTool(canvas.getGraphicsContext2D());
		EraserTool eraser = new EraserTool(canvas);
		SelectionTool selection = new SelectionTool(overlay.getGraphicsContext2D(), canvas, 20, 20);
		ToolSettings settings = new ToolSettings();
		MouseListener listener = new MouseListener(brush, new HandTool(canvas, viewport, 20, 20),
				selection, eraser, new EyedropperTool(canvas), new BucketTool(canvas), settings);
		listener.register(canvas, viewport);
		listener.setActiveTool(ToolType.FILL);
		settings.colorProperty().set(Color.BLUE);
		MouseEvent press = new MouseEvent(MouseEvent.MOUSE_PRESSED, 5, 5, 5, 5,
				MouseButton.PRIMARY, 1, false, false, false, false,
				true, false, false, false, false, true, null);
		Event.fireEvent(canvas, press);
		expect(pixels(canvas).getArgb(5, 5), 0xff0000ff, "mouse fill selected color");
	}

	private static void testSharedSettingsInSidebar() throws Exception {
		AppShell app = new AppShell();
		var infoMethod = AppShell.class.getDeclaredMethod("createInfoBar");
		var sidebarMethod = AppShell.class.getDeclaredMethod("createToolSidebar");
		var drawingMethod = AppShell.class.getDeclaredMethod("createDrawingArea");
		infoMethod.setAccessible(true);
		sidebarMethod.setAccessible(true);
		drawingMethod.setAccessible(true);
		infoMethod.invoke(app);
		VBox sidebar = (VBox) sidebarMethod.invoke(app);
		StackPane drawing = (StackPane) drawingMethod.invoke(app);
		StackPane frame = (StackPane) drawing.getChildren().get(0);
		Canvas canvas = (Canvas) frame.getChildren().get(0);
		VBox buttons = (VBox) sidebar.getChildren().get(1);
		VBox settings = (VBox) sidebar.getChildren().get(2);
		ColorPicker picker = (ColorPicker) settings.getChildren().get(1);
		Slider size = (Slider) settings.getChildren().get(3);
		Button fill = (Button) buttons.getChildren().get(2);
		Button eyedropper = (Button) buttons.getChildren().get(4);
		Button eraser = (Button) buttons.getChildren().get(1);

		if (!Color.BLACK.equals(picker.getValue()) || !settings.isVisible()) {
			throw new AssertionError("Shared settings should be visible with the initial color");
		}
		size.setValue(12);
		if (canvas.getGraphicsContext2D().getLineWidth() != 12) {
			throw new AssertionError("Shared size should update the brush");
		}
		picker.setValue(Color.BLUE);
		fill.fire();
		press(canvas, 20, 20);
		expect(pixels(canvas).getArgb(20, 20), 0xff0000ff, "sidebar color used for fill");
		fill.fire();

		canvas.getGraphicsContext2D().getPixelWriter().setColor(30, 30, Color.color(1, 0, 0, 0.5));
		eyedropper.fire();
		press(canvas, 30, 30);
		if (Math.abs(picker.getValue().getOpacity() - 0.5) > 0.01) {
			throw new AssertionError("Eyedropper should update shared color including alpha");
		}
		eyedropper.fire();

		eraser.fire();
		press(canvas, 50, 50);
		expect(pixels(canvas).getArgb(55, 50), 0, "shared size used for eraser");
		expect(pixels(canvas).getArgb(57, 50), 0xff0000ff, "eraser respects shared size");
		if (!settings.isVisible()) {
			throw new AssertionError("Shared settings should remain visible while a tool is selected");
		}
	}

	private static void press(Canvas canvas, double x, double y) {
		Event.fireEvent(canvas, new MouseEvent(MouseEvent.MOUSE_PRESSED, x, y, x, y,
				MouseButton.PRIMARY, 1, false, false, false, false,
				true, false, false, false, false, true, null));
	}
}
