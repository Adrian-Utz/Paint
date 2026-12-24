package myPaint.utils;

import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;

/*
Renders a bounded, nearest-neighbor preview without changing document pixels.

Written by: AJ Utz
Written on: 12/23/2026
Last Update: 12/23/2026
*/
public class PixelZoomView extends Canvas {
    private static final long MAX_SOURCE_PIXELS = 512L * 512;
    private static final long MAX_PREVIEW_PIXELS = 2048L * 2048;
    private static final int MAX_PREVIEW_DIMENSION = 2048;

    private final Region source;
    private double zoom = 1;
    private double outputScaleX = 1;
    private double outputScaleY = 1;
    private boolean previewActive;

    public PixelZoomView(Region source) {
        this.source = source;
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
        layoutXProperty().bind(source.layoutXProperty().add(
            source.widthProperty().subtract(widthProperty()).divide(2)));
        layoutYProperty().bind(source.layoutYProperty().add(
            source.heightProperty().subtract(heightProperty()).divide(2)));
    }

    public void setZoom(double zoom) {
        //Set the zoom range
        this.zoom = zoom;
        refresh();
    }

    public void setOutputScale(double scaleX, double scaleY) {
        outputScaleX = scaleX;
        outputScaleY = scaleY;
        refresh();
    }

    public WritableImage snapshotSource() {
        double opacity = source.getOpacity();
        try {
            // The preview hides the source in the scene, but sampling still needs the actual layers.
            source.setOpacity(1);
            SnapshotParameters parameters = new SnapshotParameters();
            parameters.setFill(Color.TRANSPARENT);
            return source.snapshot(parameters, null);
        } finally {
            source.setOpacity(opacity);
        }
    }

    public void refresh() {
        //Refresh the preview
        int width = (int) source.getWidth();
        int height = (int) source.getHeight();
        int previewWidth = (int) Math.ceil(width * zoom * outputScaleX);
        int previewHeight = (int) Math.ceil(height * zoom * outputScaleY);
        //Decide whether to generate a preview image 
        boolean usePreview = (zoom * outputScaleX > 1 || zoom * outputScaleY > 1) && width > 0 && height > 0
            && (long) width * height <= MAX_SOURCE_PIXELS
            && previewWidth <= MAX_PREVIEW_DIMENSION && previewHeight <= MAX_PREVIEW_DIMENSION
            && (long) previewWidth * previewHeight <= MAX_PREVIEW_PIXELS;
        //Safeguard against a OutOfMemoryError
        if (!usePreview) {
            if (previewActive) {
                source.setOpacity(1);
                setVisible(false);
                previewActive = false;
            }
            return;
        }

        WritableImage image = snapshotSource();
        if (getWidth() != previewWidth) {
            setWidth(previewWidth);
        }
        if (getHeight() != previewHeight) {
            setHeight(previewHeight);
        }
        // Cancel the frame and display scaling so the preview is rendered at device-pixel size.
        setScaleX(1 / (zoom * outputScaleX));
        setScaleY(1 / (zoom * outputScaleY));
        var graphics = getGraphicsContext2D();
        graphics.clearRect(0, 0, previewWidth, previewHeight);
        graphics.setImageSmoothing(false);
        graphics.drawImage(image, 0, 0, width * zoom * outputScaleX, height * zoom * outputScaleY);
        source.setOpacity(0);
        setVisible(true);
        previewActive = true;
    }
}
