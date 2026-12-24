import java.util.concurrent.FutureTask;

import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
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
				testEdgeAwareFill();
				testBrushFeather();
				testFeatheredShapeFill();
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

	private static void testEdgeAwareFill() {
		Canvas canvas = new Canvas(5, 1);
		var writer = canvas.getGraphicsContext2D().getPixelWriter();
		writer.setColor(1, 0, Color.color(0, 0, 0, 0.1));
		writer.setColor(2, 0, Color.color(0, 0, 0, 0.2));
		writer.setColor(3, 0, Color.BLACK);
		BucketTool bucket = new BucketTool(canvas);
		bucket.setEdgeAware(true);
		bucket.setTolerance(25);
		bucket.fill(0, 0, Color.BLUE);
		PixelReader result = pixels(canvas);
		expect(result.getArgb(0, 0), 0xff0000ff, "edge fill interior");
		expect(result.getArgb(1, 0), 0xff0000e5, "first transparent edge");
		expect(result.getArgb(2, 0), 0xff0000cc, "connected transparent edge");
		expect(result.getArgb(3, 0), 0xff000000, "strong outline remains");
		expect(result.getArgb(4, 0), 0, "region beyond outline remains");

		Canvas flattened = new Canvas(3, 1);
		var flatWriter = flattened.getGraphicsContext2D().getPixelWriter();
		flatWriter.setColor(0, 0, Color.WHITE);
		flatWriter.setColor(1, 0, Color.rgb(192, 192, 192));
		flatWriter.setColor(2, 0, Color.BLACK);
		BucketTool flatBucket = new BucketTool(flattened);
		flatBucket.setEdgeAware(true);
		flatBucket.setTolerance(20);
		flatBucket.fill(0, 0, Color.BLUE);
		expect(pixels(flattened).getArgb(1, 0), 0xffc0c0c0, "edge above tolerance");
		flatBucket.setTolerance(30);
		flatWriter.setColor(0, 0, Color.WHITE);
		flatWriter.setColor(1, 0, Color.rgb(192, 192, 192));
		flatBucket.fill(0, 0, Color.BLUE);
		expect(pixels(flattened).getArgb(1, 0), 0xff0000c0, "flattened edge recolored");
		expect(pixels(flattened).getArgb(2, 0), 0xff000000, "flattened outline remains");

		Canvas translucent = new Canvas(2, 1);
		translucent.getGraphicsContext2D().getPixelWriter().setColor(1, 0, Color.color(0, 0, 0, 0.25));
		BucketTool translucentBucket = new BucketTool(translucent);
		translucentBucket.setEdgeAware(true);
		translucentBucket.setTolerance(30);
		translucentBucket.fill(0, 0, Color.color(0, 0, 1, 0.5));
		expect(pixels(translucent).getArgb(1, 0), 0xa0000099, "edge over translucent fill");
	}

	private static void testBrushFeather() {
		Canvas canvas = new Canvas(30, 20);
		BrushTool brush = new BrushTool(canvas.getGraphicsContext2D());
		brush.setBrushSize(3);
		brush.setFeather(0);
		brush.setColor(Color.color(1, 0, 0, 0.5));
		canvas.getGraphicsContext2D().getPixelWriter().setColor(5, 5, Color.BLUE);
		brush.startStroke(5, 5);
		brush.drawTo(5, 5, 20, 5);
		brush.endStroke();
		PixelReader result = pixels(canvas);
		for (int x = 5; x <= 20; x++) {
			expect(result.getArgb(x, 5), 0x80ff0000, "hard stroke RGBA and continuity");
		}

		expect(result.getArgb(5, 3), 0, "zero feather has no soft fringe");

		brush.setBrushVariant(BrushTool.BrushVariant.SQUARE);
		brush.setBrushSize(1);
		brush.setColor(Color.RED);
		brush.setFeather(2);
		brush.startStroke(10, 12);
		brush.drawTo(10, 12, 10, 12);
		brush.endStroke();
		result = pixels(canvas);
		expect(result.getArgb(10, 12), 0xffff0000, "feather core");
		expect(result.getArgb(11, 12), 0xbfff0000, "inner feather");
		expect(result.getArgb(12, 12), 0x40ff0000, "outer feather");
		expect(result.getArgb(13, 12), 0, "outside feather");

		Canvas diagonal = new Canvas(25, 25);
		BrushTool square = new BrushTool(diagonal.getGraphicsContext2D());
		square.setBrushVariant(BrushTool.BrushVariant.SQUARE);
		square.setBrushSize(1);
		square.setFeather(0);
		square.startStroke(2, 2);
		square.drawTo(2, 2, 20, 20);
		square.endStroke();
		for (int x = 2; x <= 20; x++) {
			expect(pixels(diagonal).getArgb(x, x), 0xff000000, "square diagonal has no gaps");
		}
	}

	private static void testFeatheredShapeFill() {
		Canvas canvas = new Canvas(30, 30);
		BrushTool brush = new BrushTool(canvas.getGraphicsContext2D());
		brush.setBrushVariant(BrushTool.BrushVariant.SQUARE);
		brush.setBrushSize(1);
		brush.setFeather(2);
		brush.startStroke(5, 5);
		brush.drawTo(5, 5, 24, 5);
		brush.drawTo(24, 5, 24, 24);
		brush.drawTo(24, 24, 5, 24);
		brush.drawTo(5, 24, 5, 5);
		brush.endStroke();
		BucketTool bucket = new BucketTool(canvas);
		bucket.setEdgeAware(true);
		bucket.setTolerance(80);
		bucket.fill(15, 15, Color.BLUE);
		PixelReader result = pixels(canvas);
		expect(result.getArgb(15, 15), 0xff0000ff, "shape interior");
		expect(result.getArgb(15, 7), 0xff0000bf, "fill reaches outer feather");
		expect(result.getArgb(15, 6), 0xff000040, "fill reaches inner feather");
		expect(result.getArgb(15, 5), 0xff000000, "shape outline remains");
		expect(result.getArgb(15, 2), 0, "fill stays inside shape");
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
		StackPane layerPane = (StackPane) frame.getChildren().get(0);
		Canvas canvas = (Canvas) layerPane.getChildren().get(0);
		Canvas input = (Canvas) frame.getChildren().get(3);
		layerPane.resize(canvas.getWidth(), canvas.getHeight());
		layerPane.layout();
		VBox buttons = (VBox) sidebar.getChildren().get(1);
		VBox settings = (VBox) sidebar.getChildren().get(2);
		ColorPicker picker = (ColorPicker) settings.getChildren().get(1);
		Slider size = (Slider) settings.getChildren().get(3);
		Button fill = (Button) buttons.getChildren().get(2);
		Button eyedropper = (Button) buttons.getChildren().get(4);
		Button eraser = (Button) buttons.getChildren().get(1);
		Button brushButton = (Button) buttons.getChildren().get(0);
		VBox brushSettings = (VBox) sidebar.getChildren().get(3);
		VBox fillSettings = (VBox) sidebar.getChildren().get(5);
		Slider feather = (Slider) brushSettings.getChildren().get(4);
		CheckBox edgeAware = (CheckBox) fillSettings.getChildren().get(0);
		Slider tolerance = (Slider) fillSettings.getChildren().get(2);

		if (!Color.BLACK.equals(picker.getValue()) || !settings.isVisible()) {
			throw new AssertionError("Shared settings should be visible with the initial color");
		}
		size.setValue(12);
		if (canvas.getGraphicsContext2D().getLineWidth() != 12) {
			throw new AssertionError("Shared size should update the brush");
		}
		picker.setValue(Color.BLUE);
		fill.fire();
		press(input, 20, 20);
		expect(pixels(canvas).getArgb(20, 20), 0xff0000ff, "sidebar color used for fill");
		fill.fire();

		canvas.getGraphicsContext2D().getPixelWriter().setColor(30, 30, Color.color(1, 0, 0, 0.5));
		eyedropper.fire();
		press(input, 30, 30);
		if (Math.abs(picker.getValue().getOpacity() - 0.5) > 0.01) {
			throw new AssertionError("Eyedropper should update shared color including alpha");
		}
		eyedropper.fire();

		eraser.fire();
		press(input, 50, 50);
		expect(pixels(canvas).getArgb(55, 50), 0, "shared size used for eraser");
		expect(pixels(canvas).getArgb(57, 50), 0xff0000ff, "eraser respects shared size");
		if (!settings.isVisible()) {
			throw new AssertionError("Shared settings should remain visible while a tool is selected");
		}
		eraser.fire();
		brushButton.fire();
		feather.setValue(0);
		size.setValue(1);
		picker.setValue(Color.RED);
		press(input, 100, 100);
		expect(pixels(canvas).getArgb(100, 100), 0xffff0000, "feather slider sets hard brush");
		expect(pixels(canvas).getArgb(101, 100), 0xff0000ff, "hard brush has no fringe");
		brushButton.fire();
		fill.fire();
		if (!tolerance.isDisabled()) {
			throw new AssertionError("Tolerance should be disabled in exact mode");
		}
		edgeAware.setSelected(true);
		tolerance.setValue(30);
		if (tolerance.isDisabled()) {
			throw new AssertionError("Tolerance should be available in edge-aware mode");
		}
		canvas.getGraphicsContext2D().getPixelWriter().setColor(150, 150, Color.TRANSPARENT);
		canvas.getGraphicsContext2D().getPixelWriter().setColor(151, 150, Color.color(0, 0, 0, 0.25));
		press(input, 150, 150);
		expect(pixels(canvas).getArgb(151, 150), 0xffbf0000, "edge-aware controls affect bucket");
	}

	private static void press(Canvas canvas, double x, double y) {
		Event.fireEvent(canvas, new MouseEvent(MouseEvent.MOUSE_PRESSED, x, y, x, y,
				MouseButton.PRIMARY, 1, false, false, false, false,
				true, false, false, false, false, true, null));
	}
}
