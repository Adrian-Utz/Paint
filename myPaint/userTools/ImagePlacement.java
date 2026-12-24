package myPaint.userTools;

import javafx.event.EventHandler;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import myPaint.utils.Layers;

/*
Contains behavior for placing images into new layers.

Written by: AJ Utz
Written on: 12/24/2026
Last Update: 12/24/2026
*/

public class ImagePlacement {
    private final Region viewport;
    private final Canvas input;
    private final Group overlay = new Group();
    private final ImageView view;
    private final Rectangle border = new Rectangle();
    private final Rectangle[] handles = new Rectangle[4];
    private double x;
    private double y;
    private double width;
    private double height;
    private double startX;
    private double startY;
    private double left;
    private double top;
    private double right;
    private double bottom;
    private int handle = -1;
    private boolean moving;
    private final EventHandler<MouseEvent> pressed = this::pressed;
    private final EventHandler<MouseEvent> dragged = this::dragged;
    private final EventHandler<MouseEvent> released = this::released;

    public ImagePlacement(Region viewport, Canvas input, Image image) {
        this.viewport = viewport;
        this.input = input;
        view = new ImageView(image);
        width = image.getWidth();
        height = image.getHeight();
        if (width > Layers.MAX_DIMENSION || height > Layers.MAX_DIMENSION) {
            double scale = Math.min(input.getWidth() / width, input.getHeight() / height);
            width *= scale;
            height *= scale;
        }
        x = (input.getWidth() - width) / 2;
        y = (input.getHeight() - height) / 2;
        overlay.setManaged(false);
        overlay.setMouseTransparent(true);
        overlay.layoutXProperty().bind(input.layoutXProperty());
        overlay.layoutYProperty().bind(input.layoutYProperty());
        border.setFill(Color.TRANSPARENT);
        border.setStroke(Color.DODGERBLUE);
        overlay.getChildren().addAll(view, border);
        for (int i = 0; i < handles.length; i++) {
            handles[i] = new Rectangle(8, 8, Color.WHITE);
            handles[i].setStroke(Color.DODGERBLUE);
            overlay.getChildren().add(handles[i]);
        }
        redraw();
        viewport.addEventFilter(MouseEvent.MOUSE_PRESSED, pressed);
        viewport.addEventFilter(MouseEvent.MOUSE_DRAGGED, dragged);
        viewport.addEventFilter(MouseEvent.MOUSE_RELEASED, released);
    }

    public Group getOverlay() {
        return overlay;
    }

    public void drawTo(Canvas canvas) {
        canvas.getGraphicsContext2D().drawImage(view.getImage(), x, y, width, height);
    }

    public void close() {
        viewport.removeEventFilter(MouseEvent.MOUSE_PRESSED, pressed);
        viewport.removeEventFilter(MouseEvent.MOUSE_DRAGGED, dragged);
        viewport.removeEventFilter(MouseEvent.MOUSE_RELEASED, released);
    }

    public void updateScale() {
        redraw();
    }

    private double screenScale() {
        return Math.abs(input.getLocalToSceneTransform().getMxx());
    }

    private void pressed(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            event.consume();
            return;
        }
        var point = input.sceneToLocal(event.getSceneX(), event.getSceneY());
        startX = point.getX();
        startY = point.getY();
        left = x;
        top = y;
        right = x + width;
        bottom = y + height;
        handle = -1;
        double radius = Math.min(8 / screenScale(),
            Math.min(width, height) / 3);
        double[] hx = {left, right, right, left};
        double[] hy = {top, top, bottom, bottom};
        for (int i = 0; i < handles.length; i++) {
            if (Math.abs(startX - hx[i]) <= radius && Math.abs(startY - hy[i]) <= radius) {
                handle = i;
                break;
            }
        }
        moving = handle < 0 && startX >= left && startX <= right && startY >= top && startY <= bottom;
        event.consume();
    }

    private void dragged(MouseEvent event) {
        if (event.isPrimaryButtonDown()) {
            var point = input.sceneToLocal(event.getSceneX(), event.getSceneY());
            double dx = point.getX() - startX;
            double dy = point.getY() - startY;
            if (moving) {
                x = left + dx;
                y = top + dy;
            } else if (handle >= 0) {
                double newLeft = handle == 0 || handle == 3 ? Math.min(left + dx, right - 1) : left;
                double newRight = handle == 1 || handle == 2 ? Math.max(right + dx, left + 1) : right;
                double newTop = handle == 0 || handle == 1 ? Math.min(top + dy, bottom - 1) : top;
                double newBottom = handle == 2 || handle == 3 ? Math.max(bottom + dy, top + 1) : bottom;
                x = newLeft;
                y = newTop;
                width = newRight - newLeft;
                height = newBottom - newTop;
            }
            redraw();
        }
        event.consume();
    }

    private void released(MouseEvent event) {
        moving = false;
        handle = -1;
        event.consume();
    }

    private void redraw() {
        view.setX(x);
        view.setY(y);
        view.setFitWidth(width);
        view.setFitHeight(height);
        border.setX(x);
        border.setY(y);
        border.setWidth(width);
        border.setHeight(height);
        double[] hx = {x, x + width, x + width, x};
        double[] hy = {y, y, y + height, y + height};
        double size = Math.min(8 / screenScale(), Math.min(width, height) / 3);
        border.setStrokeWidth(1 / screenScale());
        for (int i = 0; i < handles.length; i++) {
            handles[i].setStrokeWidth(1 / screenScale());
            handles[i].setWidth(size);
            handles[i].setHeight(size);
            handles[i].setX(hx[i] - size / 2);
            handles[i].setY(hy[i] - size / 2);
        }
    }
}
