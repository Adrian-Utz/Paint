package myPaint.userTools;

import java.util.function.Consumer;
import java.util.function.Supplier;

import javafx.scene.SnapshotParameters;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/*
The Eyedropper tool should act as follows:
- Select the RGBA values the user selects.
- When hovering over the canvas a preview containing a zoomed in view of the canvas and the exact pixel the user is hovering over should be shown to let the user know which color they are selecting
- Once selected switch to that color immediately.

Written by: AJ Utz
Written on: 8/13/2026
Last Update: 12/23/2026
*/
public class EyedropperTool {

	private static final int PREVIEW_SAMPLE_SIZE = 9;
	private static final int PREVIEW_CELL_SIZE = 12;
	private static final double PREVIEW_OFFSET = 14.0;

	private Canvas sourceCanvas;
	private Node sampleNode;
	private Supplier<WritableImage> snapshotSupplier;
	private BrushTool brushTool;
	private Consumer<Color> colorConsumer;
	private Canvas previewCanvas;
	private Color selectedColor = Color.BLACK;

	public EyedropperTool() {
	}

	public EyedropperTool(Canvas sourceCanvas) {
		setSourceCanvas(sourceCanvas);
	}

	public EyedropperTool(Canvas sourceCanvas, BrushTool brushTool) {
		setSourceCanvas(sourceCanvas);
		this.brushTool = brushTool;
	}

	public EyedropperTool(Canvas sourceCanvas, BrushTool brushTool, Canvas previewCanvas) {
		setSourceCanvas(sourceCanvas);
		this.brushTool = brushTool;
		setPreviewCanvas(previewCanvas);
	}

	public void setSourceCanvas(Canvas sourceCanvas) {
		this.sourceCanvas = sourceCanvas;
		this.sampleNode = sourceCanvas;
	}

	public void setSampleNode(Node sampleNode) {
		this.sampleNode = java.util.Objects.requireNonNull(sampleNode, "sampleNode");
	}

	public void setSnapshotSupplier(Supplier<WritableImage> snapshotSupplier) {
		this.snapshotSupplier = java.util.Objects.requireNonNull(snapshotSupplier, "snapshotSupplier");
	}

	public void setBrushTool(BrushTool brushTool) {
		this.brushTool = brushTool;
	}

	public void setPreviewCanvas(Canvas previewCanvas) {
		this.previewCanvas = previewCanvas;
		if (previewCanvas != null) {
			previewCanvas.setWidth((double)PREVIEW_SAMPLE_SIZE * PREVIEW_CELL_SIZE);
			previewCanvas.setHeight((double)PREVIEW_SAMPLE_SIZE * PREVIEW_CELL_SIZE);
			previewCanvas.setMouseTransparent(true);
			previewCanvas.setManaged(false);
		}
	}

	public void setColorConsumer(Consumer<Color> colorConsumer) {
		this.colorConsumer = colorConsumer;
	}

	public Color getSelectedColor() {
		return selectedColor;
	}

	public Color pickColor(double x, double y) {
		if (sourceCanvas == null) {
			return selectedColor;
		}
		PixelReader reader = snapshotPixels();

		int px = (int) Math.clamp(Math.floor(x), 0, sourceCanvas.getWidth() - 1);
		int py = (int) Math.clamp(Math.floor(y), 0, sourceCanvas.getHeight() - 1);
		selectedColor = reader.getColor(px, py);
		if (brushTool != null) {
			brushTool.setColor(selectedColor);
		}
		if (colorConsumer != null) {
			colorConsumer.accept(selectedColor);
		}
		return selectedColor;
	}

	public void updatePreview(double x, double y) {
		if (previewCanvas == null || sourceCanvas == null) {
			return;
		}

		PixelReader reader = snapshotPixels();
		GraphicsContext preview = previewCanvas.getGraphicsContext2D();
		preview.clearRect(0, 0, previewCanvas.getWidth(), previewCanvas.getHeight());

		int centerX = (int) Math.floor(x);
		int centerY = (int) Math.floor(y);
		int startX = centerX - PREVIEW_SAMPLE_SIZE / 2;
		int startY = centerY - PREVIEW_SAMPLE_SIZE / 2;

		for (int py = 0; py < PREVIEW_SAMPLE_SIZE; py++) {
			for (int px = 0; px < PREVIEW_SAMPLE_SIZE; px++) {
				int sourceX = Math.clamp((long)startX + px, 0, (int) sourceCanvas.getWidth() - 1);
				int sourceY = Math.clamp((long)startY + py, 0, (int) sourceCanvas.getHeight() - 1);
				preview.setFill(reader.getColor(sourceX, sourceY));
				preview.fillRect((double)px * PREVIEW_CELL_SIZE, (double)py * PREVIEW_CELL_SIZE,
					PREVIEW_CELL_SIZE, PREVIEW_CELL_SIZE);
			}
		}

		int exactX = PREVIEW_SAMPLE_SIZE / 2 * PREVIEW_CELL_SIZE;
		int exactY = PREVIEW_SAMPLE_SIZE / 2 * PREVIEW_CELL_SIZE;
		preview.setStroke(Color.WHITE);
		preview.setLineWidth(3);
		preview.strokeRect(exactX + 1.5, exactY + 1.5,
			(double)PREVIEW_CELL_SIZE - 3, (double)PREVIEW_CELL_SIZE - 3);
		preview.setStroke(Color.BLACK);
		preview.setLineWidth(1);
		preview.strokeRect(exactX + 0.5, exactY + 0.5,
			(double)PREVIEW_CELL_SIZE - 1, (double)PREVIEW_CELL_SIZE - 1);

		double previewWidth = previewCanvas.getWidth();
		double previewHeight = previewCanvas.getHeight();
		double rightX = x + PREVIEW_OFFSET;
		double bottomY = y + PREVIEW_OFFSET;
		double layoutX = rightX + previewWidth <= sourceCanvas.getWidth()
			? rightX
			: x - PREVIEW_OFFSET - previewWidth;
		double layoutY = bottomY + previewHeight <= sourceCanvas.getHeight()
			? bottomY
			: y - PREVIEW_OFFSET - previewHeight;
		previewCanvas.setLayoutX(Math.clamp(layoutX, 0, sourceCanvas.getWidth() - previewWidth));
		previewCanvas.setLayoutY(Math.clamp(layoutY, 0, sourceCanvas.getHeight() - previewHeight));
		previewCanvas.setVisible(true);
	}

	public void hidePreview() {
		if (previewCanvas != null) {
			previewCanvas.setVisible(false);
		}
	}

	private PixelReader snapshotPixels() {
		if (snapshotSupplier != null) {
			return snapshotSupplier.get().getPixelReader();
		}
		SnapshotParameters parameters = new SnapshotParameters();
		parameters.setFill(Color.TRANSPARENT);
		return sampleNode.snapshot(parameters, null).getPixelReader();
	}
}
