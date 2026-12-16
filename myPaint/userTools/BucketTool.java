package myPaint.userTools;

import java.util.Objects;

import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/*
Behavior for the Bucket tool
- Replace the connected, edge-adjacent pixels matching the clicked pixel's RGBA.

Written by: AJ Utz
Written on: 8/13/2026
Last Update: 9/9/2026
*/
public class BucketTool {
	private final Canvas canvas;

	public BucketTool(Canvas canvas) {
		this.canvas = Objects.requireNonNull(canvas, "canvas");
	}

	public void fill(double x, double y, Color color) {
		Objects.requireNonNull(color, "color");
		int width = (int) Math.ceil(canvas.getWidth());
		int height = (int) Math.ceil(canvas.getHeight());
		if (!Double.isFinite(x) || !Double.isFinite(y)
				|| x < 0 || y < 0 || x >= canvas.getWidth() || y >= canvas.getHeight()) {
			return;
		}

		SnapshotParameters parameters = new SnapshotParameters();
		parameters.setFill(Color.TRANSPARENT);
		WritableImage image = canvas.snapshot(parameters, null);
		int[] pixels = new int[Math.multiplyExact(width, height)];
		image.getPixelReader().getPixels(0, 0, width, height,
				PixelFormat.getIntArgbInstance(), pixels, 0, width);

		WritableImage replacement = new WritableImage(1, 1);
		replacement.getPixelWriter().setColor(0, 0, color);
		int replacementArgb = replacement.getPixelReader().getArgb(0, 0);
		int start = (int) y * width + (int) x;
		int targetArgb = pixels[start];
		if (targetArgb == replacementArgb) {
			return;
		}

		int[] queue = new int[pixels.length];
		int head = 0;
		int tail = 0;
		queue[tail++] = start;
		pixels[start] = replacementArgb;
		while (head < tail) {
			int index = queue[head++];
			int column = index % width;
			if (column > 0 && pixels[index - 1] == targetArgb) {
				pixels[index - 1] = replacementArgb;
				queue[tail++] = index - 1;
			}
			if (column + 1 < width && pixels[index + 1] == targetArgb) {
				pixels[index + 1] = replacementArgb;
				queue[tail++] = index + 1;
			}
			if (index >= width && pixels[index - width] == targetArgb) {
				pixels[index - width] = replacementArgb;
				queue[tail++] = index - width;
			}
			if (index < pixels.length - width && pixels[index + width] == targetArgb) {
				pixels[index + width] = replacementArgb;
				queue[tail++] = index + width;
			}
		}
		canvas.getGraphicsContext2D().getPixelWriter().setPixels(0, 0, width, height,
				PixelFormat.getIntArgbInstance(), pixels, 0, width);
	}
}
