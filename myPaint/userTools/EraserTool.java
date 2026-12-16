package myPaint.userTools;

import java.util.ArrayList;
import java.util.List;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;

/*
The Eraser tool should work as follows:
- Remove any edits the user made within the eraser's bounds.
- Respect layers. Only erase something if it is on the selected layer

Written by: AJ Utz
Written on: 8/13/2026
Last Update: 12/15/2026
*/
public class EraserTool {

	private static final double DEFAULT_SIZE = 20.0;

	private GraphicsContext context;
	private final List<Canvas> layers = new ArrayList<>();
	private int selectedLayer = 0;
	private double currentSize = DEFAULT_SIZE;

	public EraserTool() {
	}

	public EraserTool(GraphicsContext context) {
		setContext(context);
	}

	public EraserTool(Canvas selectedLayer) {
		setSelectedLayer(selectedLayer);
	}

	public EraserTool(GraphicsContext context, Canvas selectedLayer) {
		setContext(context);
		setSelectedLayer(selectedLayer);
	}

	public void setContext(GraphicsContext context) {
		this.context = context;
	}

	public void setEraserSize(double size) {
		this.currentSize = Math.max(1.0, size);
	}

	public void setSize(double size) {
		setEraserSize(size);
	}

	public double getEraserSize() {
		return currentSize;
	}

	public double getSize() {
		return currentSize;
	}

	public void setSelectedLayer(Canvas layer) {
		layers.clear();
		if (layer != null) {
			layers.add(layer);
			selectedLayer = 0;
			this.context = layer.getGraphicsContext2D();
		}
	}

	public void setLayers(List<Canvas> layers, int selectedLayer) {
		this.layers.clear();
		if (layers != null) {
			this.layers.addAll(layers);
		}
		setSelectedLayerIndex(selectedLayer);
	}

	public void setSelectedLayerIndex(int layerIndex) {
		if (layers.isEmpty()) {
			selectedLayer = 0;
			return;
		}
		selectedLayer = Math.clamp(layerIndex, 0, layers.size() - 1);
		context = layers.get(selectedLayer).getGraphicsContext2D();
	}

	public int getSelectedLayerIndex() {
		return selectedLayer;
	}

	public void startErase(double x, double y) {
		eraseAt(x, y);
	}

	public void eraseTo(double startX, double startY, double endX, double endY) {
		if (context == null) {
			return;
		}

		double dx = endX - startX;
		double dy = endY - startY;
		int steps = Math.max(1, (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy))));
		for (int i = 0; i <= steps; i++) {
			double t = (double) i / steps;
			eraseAt(startX + dx * t, startY + dy * t);
		}
	}

	public void erase(double x, double y) {
		eraseAt(x, y);
	}

	public void eraseAt(double x, double y) {
		if (context == null) {
			return;
		}
		double size = Math.max(1.0, currentSize);
		context.clearRect(x - size / 2.0, y - size / 2.0, size, size);
	}
}
