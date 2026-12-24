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
Last Update: 12/23/2026
*/
public class BucketTool {
	private Canvas canvas;
	private boolean edgeAware;
	private double tolerance = 25;

	public BucketTool(Canvas canvas) {
		this.canvas = Objects.requireNonNull(canvas, "canvas");
	}

	public void setCanvas(Canvas canvas) {
		this.canvas = Objects.requireNonNull(canvas, "canvas");
	}

	public void setEdgeAware(boolean edgeAware) {
		this.edgeAware = edgeAware;
	}

	public void setTolerance(double tolerance) {
		if (!Double.isFinite(tolerance) || tolerance < 0 || tolerance > 100) {
			throw new IllegalArgumentException("Tolerance must be between 0 and 100 percent.");
		}
		this.tolerance = tolerance;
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
		boolean[] visited = new boolean[pixels.length];
		int head = 0;
		int tail = 0;
		queue[tail++] = start;
		visited[start] = true;
		while (head < tail) {
			int index = queue[head++];
			int column = index % width;
			if (column > 0 && !visited[index - 1] && matches(pixels[index - 1], targetArgb)) {
				visited[index - 1] = true;
				queue[tail++] = index - 1;
			}
			if (column + 1 < width && !visited[index + 1] && matches(pixels[index + 1], targetArgb)) {
				visited[index + 1] = true;
				queue[tail++] = index + 1;
			}
			if (index >= width && !visited[index - width] && matches(pixels[index - width], targetArgb)) {
				visited[index - width] = true;
				queue[tail++] = index - width;
			}
			if (index < pixels.length - width && !visited[index + width] && matches(pixels[index + width], targetArgb)) {
				visited[index + width] = true;
				queue[tail++] = index + width;
			}
		}
		for (int i = 0; i < tail; i++) {
			int index = queue[i];
			if (pixels[index] == targetArgb) {
				pixels[index] = replacementArgb;
			} else {
				pixels[index] = blendEdge(pixels[index], targetArgb, replacementArgb);
			}
		}
		canvas.getGraphicsContext2D().getPixelWriter().setPixels(0, 0, width, height,
				PixelFormat.getIntArgbInstance(), pixels, 0, width);
	}

	private boolean matches(int pixel, int target) {
		if (pixel == target) {
			return true;
		}
		if (!edgeAware) {
			return false;
		}
		int alpha = pixel >>> 24;
		int targetAlpha = target >>> 24;
		int difference = Math.abs(alpha - targetAlpha);
		for (int shift = 0; shift <= 16; shift += 8) {
			int channel = ((pixel >>> shift) & 255) * alpha / 255;
			int targetChannel = ((target >>> shift) & 255) * targetAlpha / 255;
			difference = Math.max(difference, Math.abs(channel - targetChannel));
		}
		return difference <= tolerance * 255 / 100;
	}

	private int blendEdge(int pixel, int target, int fill) {
		double edgeAlpha = (pixel >>> 24) / 255.0;
		double[] edge = { ((pixel >>> 16) & 255) / 255.0,
				((pixel >>> 8) & 255) / 255.0, (pixel & 255) / 255.0 };
		if ((target >>> 24) == 255 && (pixel >>> 24) == 255) {
			// A flattened edge has no stored coverage; estimate it from its difference from the background.
			double[] background = { ((target >>> 16) & 255) / 255.0,
					((target >>> 8) & 255) / 255.0, (target & 255) / 255.0 };
			edgeAlpha = 0;
			for (int i = 0; i < 3; i++) {
				double delta = edge[i] - background[i];
				double range = delta < 0 ? background[i] : 1 - background[i];
				if (range > 0) {
					edgeAlpha = Math.max(edgeAlpha, Math.abs(delta) / range);
				}
			}
			if (edgeAlpha > 0) {
				for (int i = 0; i < 3; i++) {
					edge[i] = Math.clamp(background[i] + (edge[i] - background[i]) / edgeAlpha, 0, 1);
				}
			}
		}
		double fillAlpha = (fill >>> 24) / 255.0;
		double alpha = edgeAlpha + fillAlpha * (1 - edgeAlpha);
		if (alpha == 0) {
			return 0;
		}
		int result = (int) Math.round(alpha * 255) << 24;
		for (int i = 0; i < 3; i++) {
			int shift = 16 - i * 8;
			double fillChannel = ((fill >>> shift) & 255) / 255.0;
			double channel = (edge[i] * edgeAlpha + fillChannel * fillAlpha * (1 - edgeAlpha)) / alpha;
			result |= (int) Math.round(Math.clamp(channel, 0, 1) * 255) << shift;
		}
		return result;
	}
}
