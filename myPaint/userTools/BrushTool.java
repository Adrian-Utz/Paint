package myPaint.userTools;

import java.util.ArrayList;
import java.util.List;

import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelFormat;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/*
This class keeps track of the brush tool.
Current Features:
- Simple drawing
- Adjustable brush color
- Adjustable brush size
- Round and square brush variants with adjustable feathering
- Palette management

Planned Features:
- Palette creator

Written by: AJ Utz
Written on: 8/13/2026
Last Update: 12/23/2026
*/
public class BrushTool {

	private static final double DEFAULT_SIZE = 4.0;

	public enum BrushVariant {
		ROUND,
		SQUARE
	}

	private GraphicsContext context;
	private Color currentColor;
	private double currentSize;
	private BrushVariant currentVariant;
	private final List<Color> palette;
	private double feather = 1.0;
	private int[] strokePixels;
	private float[] strokeCoverage;
	private int canvasWidth;
	private int canvasHeight;

	//Set the brush's current parameters
	public BrushTool(GraphicsContext context) {
		this.context = context;
		this.currentColor = Color.BLACK;
		this.currentSize = DEFAULT_SIZE;
		this.currentVariant = BrushVariant.ROUND;
		this.palette = new ArrayList<>();
		this.palette.add(currentColor);
		applyBrushStyle();
	}

	public void setContext(GraphicsContext context) {
		endStroke();
		this.context = java.util.Objects.requireNonNull(context, "context");
		applyBrushStyle();
	}

	public void setColor(Color color) {
		if (color == null) {
			return;
		}
		this.currentColor = color;
		addColorToPalette(color);
		applyBrushStyle();
	}

	public void setBrushSize(double size) {
		this.currentSize = Math.max(1.0, size);
		applyBrushStyle();
	}

	public void setBrushVariant(BrushVariant variant) {
		if (variant == null) {
			return;
		}
		this.currentVariant = variant;
		applyBrushStyle();
	}

	public void addColorToPalette(Color color) {
		if (color == null || palette.contains(color)) {
			return;
		}
		palette.add(color);
	}

	public List<Color> getPalette() {
		return new ArrayList<>(palette);
	}

	public Color getCurrentColor() {
		return currentColor;
	}

	public double getBrushSize() {
		return currentSize;
	}

	public BrushVariant getBrushVariant() {
		return currentVariant;
	}

	public void setFeather(double feather) {
		if (!Double.isFinite(feather) || feather < 0 || feather > 20) {
			throw new IllegalArgumentException("Feather must be between 0 and 20 pixels.");
		}
		this.feather = feather;
	}

	private void applyBrushStyle() {
		context.setStroke(currentColor);
		context.setFill(currentColor);
		context.setLineWidth(currentSize);
		context.setLineCap(currentVariant == BrushVariant.SQUARE ? StrokeLineCap.SQUARE : StrokeLineCap.ROUND);
		context.setLineJoin(StrokeLineJoin.ROUND);
	}

	public void startStroke(double x, double y) {
		Canvas canvas = context.getCanvas();
		canvasWidth = (int) Math.ceil(canvas.getWidth());
		canvasHeight = (int) Math.ceil(canvas.getHeight());
		strokePixels = new int[Math.multiplyExact(canvasWidth, canvasHeight)];
		strokeCoverage = new float[strokePixels.length];
		SnapshotParameters parameters = new SnapshotParameters();
		parameters.setFill(Color.TRANSPARENT);
		canvas.snapshot(parameters, null).getPixelReader().getPixels(0, 0, canvasWidth, canvasHeight,
				PixelFormat.getIntArgbInstance(), strokePixels, 0, canvasWidth);
		drawTo(x, y, x, y);
	}

	public void drawTo(double startX, double startY, double endX, double endY) {
		if (strokePixels == null) {
			startStroke(startX, startY);
		}
		double offset = ((int) Math.ceil(currentSize)) % 2 == 0 ? 0 : 0.5;
		startX = Math.floor(startX) + offset;
		startY = Math.floor(startY) + offset;
		endX = Math.floor(endX) + offset;
		endY = Math.floor(endY) + offset;
		double radius = currentSize / 2.0;
		double extent = radius + feather;
		int left = (int) Math.max(0, Math.floor(Math.min(startX, endX) - extent));
		int right = (int) Math.min((double)canvasWidth - 1, Math.ceil(Math.max(startX, endX) + extent));
		int top = (int) Math.max(0, Math.floor(Math.min(startY, endY) - extent));
		int bottom = (int) Math.min((double)canvasHeight - 1, Math.ceil(Math.max(startY, endY) + extent));
		for (int y = top; y <= bottom; y++) {
			for (int x = left; x <= right; x++) {
				double distance = distanceToStroke(x + 0.5, y + 0.5, startX, startY, endX, endY);
				double coverage = distance <= radius ? 1 : feather == 0 ? 0
						: Math.max(0, 1 - (distance - radius) / feather);
				int index = y * canvasWidth + x;
				if (coverage <= strokeCoverage[index]) {
					continue;
				}
				strokeCoverage[index] = (float) coverage;
				Color result = coverage >= 1 ? currentColor
						: blendOver(currentColor, coverage, strokePixels[index]);
				context.getPixelWriter().setColor(x, y, result);
			}
		}
	}

	public void endStroke() {
		strokePixels = null;
		strokeCoverage = null;
	}

	private double distanceToStroke(double x, double y, double x1, double y1, double x2, double y2) {
		// Returns how far the feather can reach from the initial stroke.
		double dx = x2 - x1;
		double dy = y2 - y1;
		if (currentVariant == BrushVariant.ROUND) {
			double lengthSquared = dx * dx + dy * dy;
			double t = lengthSquared == 0 ? 0
					: Math.clamp(((x - x1) * dx + (y - y1) * dy) / lengthSquared, 0, 1);
			return Math.hypot(x - x1 - t * dx, y - y1 - t * dy);
		}
		double ax = x - x1;
		double ay = y - y1;
		double best = Math.min(Math.max(Math.abs(ax), Math.abs(ay)),
				Math.max(Math.abs(ax - dx), Math.abs(ay - dy)));
		best = squareDistanceAtCandidate(best, ax, ay, dx, dy, ax, dx);
		best = squareDistanceAtCandidate(best, ax, ay, dx, dy, ay, dy);
		best = squareDistanceAtCandidate(best, ax, ay, dx, dy, ax - ay, dx - dy);
		best = squareDistanceAtCandidate(best, ax, ay, dx, dy, ax + ay, dx + dy);
		return best;
	}

	private double squareDistanceAtCandidate(double best, double ax, double ay, double dx, double dy,
			double numerator, double denominator) {
		if (denominator == 0) {
			return best;
		}
		double t = Math.clamp(numerator / denominator, 0, 1);
		return Math.min(best, Math.max(Math.abs(ax - t * dx), Math.abs(ay - t * dy)));
	}

	private Color blendOver(Color foreground, double coverage, int background) {
		// Blend the feather with the current pixel
		double bgAlpha = ((background >>> 24) & 255) / 255.0;
		double fgAlpha = foreground.getOpacity() * coverage;
		double alpha = fgAlpha + bgAlpha * (1 - fgAlpha);
		if (alpha == 0) {
			return Color.TRANSPARENT;
		}
		double factor = bgAlpha * (1 - fgAlpha);
		return new Color(
				(foreground.getRed() * fgAlpha + ((background >>> 16) & 255) / 255.0 * factor) / alpha,
				(foreground.getGreen() * fgAlpha + ((background >>> 8) & 255) / 255.0 * factor) / alpha,
				(foreground.getBlue() * fgAlpha + (background & 255) / 255.0 * factor) / alpha,
				alpha);
	}
}
