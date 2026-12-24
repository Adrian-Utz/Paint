package myPaint.utils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import javafx.geometry.Rectangle2D;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/*
Add different layers to the project

Written by: AJ Utz
Written on: 12/23/2026
Last Update: 12/23/2026
*/

public class Layers {
    public static final int MAX_DIMENSION = 4096;
    public static final int MAX_LAYERS = 256;

    public static class Layer {
        private String name;
        private final Canvas canvas;

        private Layer(String name, int width, int height) {
            this.name = name;
            canvas = new Canvas(width, height);
            canvas.setMouseTransparent(true);
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Layer name cannot be blank.");
            }
            this.name = name.trim();
        }

        public Canvas getCanvas() {
            return canvas;
        }
    }

    // The first layer is the topmost layer.
    private final List<Layer> layers = new ArrayList<>();
    private int width;
    private int height;
    private int nextLayerNumber = 1;

    public Layers(int width, int height) {
        validateDimensions(width, height);
        this.width = width;
        this.height = height;
        add();
    }

    public List<Layer> getLayers() {
        return Collections.unmodifiableList(layers);
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public Layer add() {
        if (layers.size() >= MAX_LAYERS) {
            throw new IllegalStateException("A document can contain at most " + MAX_LAYERS + " layers.");
        }
        Layer layer = new Layer("Layer " + nextLayerNumber++, width, height);
        layers.add(0, layer);
        return layer;
    }

    public void remove(Layer layer) {
        if (!layers.remove(Objects.requireNonNull(layer, "layer"))) {
            throw new IllegalArgumentException("Layer is not in this document.");
        }
    }

    public void move(Layer layer, int index) {
        int oldIndex = layers.indexOf(Objects.requireNonNull(layer, "layer"));
        if (oldIndex < 0 || index < 0 || index >= layers.size()) {
            throw new IllegalArgumentException("Invalid layer or position.");
        }
        layers.remove(oldIndex);
        layers.add(index, layer);
    }

    public void resize(int width, int height) {
        validateDimensions(width, height);
        if (this.width == width && this.height == height) {
            return;
        }
        int copyWidth = Math.min(this.width, width);
        int copyHeight = Math.min(this.height, height);
        List<WritableImage> images = new ArrayList<>();
        for (Layer layer : layers) {
            Canvas canvas = layer.canvas;
            SnapshotParameters parameters = new SnapshotParameters();
            parameters.setFill(Color.TRANSPARENT);
            parameters.setViewport(new Rectangle2D(0, 0, copyWidth, copyHeight));
            boolean visible = canvas.isVisible();
            try {
                canvas.setVisible(true);
                images.add(canvas.snapshot(parameters, new WritableImage(copyWidth, copyHeight)));
            } finally {
                canvas.setVisible(visible);
            }
        }
        for (int i = 0; i < layers.size(); i++) {
            Canvas canvas = layers.get(i).canvas;
            canvas.setWidth(width);
            canvas.setHeight(height);
            canvas.getGraphicsContext2D().clearRect(0, 0, width, height);
            canvas.getGraphicsContext2D().drawImage(images.get(i), 0, 0);
        }
        this.width = width;
        this.height = height;
    }

    private static void validateDimensions(int width, int height) {
        if (width < 1 || height < 1 || width > MAX_DIMENSION || height > MAX_DIMENSION) {
            throw new IllegalArgumentException("Width and height must be between 1 and "
                + MAX_DIMENSION + " pixels.");
        }
    }
}
