package myPaint.controls;

import java.util.function.BooleanSupplier;
import myPaint.userTools.BrushTool;
import myPaint.userTools.BucketTool;
import myPaint.userTools.EraserTool;
import myPaint.userTools.EyedropperTool;
import myPaint.userTools.HandTool;
import myPaint.userTools.SelectionTool;
import myPaint.utils.ToolType;
import myPaint.utils.ToolSettings;

import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Region;

/*
Seperated the Brush and Hand events. The brush uses canvas-local coords, hand uses scene coords from a fixed viewpoint.

Written by: AJ Utz
Written on: 8/13/2026
Last Update: 12/23/2026
*/

public class MouseListener {

	private final BrushTool brushTool;
	private final HandTool handTool;
	private final SelectionTool selectionTool;
	private EraserTool eraserTool;
	private EyedropperTool eyedropperTool;
	private BucketTool bucketTool;
	private ToolSettings toolSettings;
	private ToolType activeTool = ToolType.NONE;
	private double lastX;
	private double lastY;
	private BooleanSupplier canEdit = () -> true;
	private Runnable onCanvasChanged = () -> {};

	public void setCanEdit(BooleanSupplier canEdit) {
		this.canEdit = java.util.Objects.requireNonNull(canEdit, "canEdit");
	}

	public void setOnCanvasChanged(Runnable onCanvasChanged) {
		this.onCanvasChanged = java.util.Objects.requireNonNull(onCanvasChanged, "onCanvasChanged");
	}

	public MouseListener(BrushTool brushTool, HandTool handTool, SelectionTool selectionTool) {
		this.brushTool = brushTool;
		this.handTool = handTool;
		this.selectionTool= selectionTool;
	}

	public MouseListener(BrushTool brushTool, HandTool handTool, SelectionTool selectionTool,
			EraserTool eraserTool, EyedropperTool eyedropperTool) {
		this(brushTool, handTool, selectionTool);
		this.eraserTool = eraserTool;
		this.eyedropperTool = eyedropperTool;
	}

	public MouseListener(BrushTool brushTool, HandTool handTool, SelectionTool selectionTool,
			EraserTool eraserTool, EyedropperTool eyedropperTool, BucketTool bucketTool,
			ToolSettings toolSettings) {
		this(brushTool, handTool, selectionTool, eraserTool, eyedropperTool);
		this.bucketTool = bucketTool;
		this.toolSettings = toolSettings;
	}

	// Registers the mouse event handlers for the canvas and viewport
	public void register(Canvas canvas, Region viewport) {
		canvas.addEventHandler(MouseEvent.MOUSE_PRESSED, this::onCanvasPressed);
		canvas.addEventHandler(MouseEvent.MOUSE_DRAGGED, this::onCanvasDragged);
		canvas.addEventHandler(MouseEvent.MOUSE_RELEASED, this::onCanvasReleased);
		canvas.addEventHandler(MouseEvent.MOUSE_MOVED, this::onCanvasMoved);
		canvas.addEventHandler(MouseEvent.MOUSE_EXITED, this::onCanvasExited);
		viewport.addEventHandler(MouseEvent.MOUSE_PRESSED, this::onViewportPressed);
		viewport.addEventHandler(MouseEvent.MOUSE_DRAGGED, this::onViewportDragged);
		viewport.addEventHandler(ScrollEvent.SCROLL, this::onScroll);
	}

	public void setActiveTool(ToolType activeTool) {
		if (this.activeTool == ToolType.BRUSH && activeTool != ToolType.BRUSH) {
			brushTool.endStroke();
		}
		this.activeTool = activeTool;
	}

	
	private void onCanvasPressed(MouseEvent event) {
		if (activeTool != ToolType.PICKER && !canEdit.getAsBoolean()) {
			return;
		}
		// If the active tool is the brush and the primary mouse button is pressed, start a new stroke
		if (activeTool == ToolType.BRUSH && event.getButton() == MouseButton.PRIMARY) {
			lastX = event.getX();
			lastY = event.getY();
			brushTool.startStroke(lastX, lastY);
			onCanvasChanged.run();
		} else if (activeTool == ToolType.SELECT && event.getButton() == MouseButton.PRIMARY) {
			if (selectionTool.pressed(event.getX(), event.getY())) {
				onCanvasChanged.run();
			}
		} else if (activeTool == ToolType.ERASER && event.getButton() == MouseButton.PRIMARY && eraserTool != null) {
			lastX = event.getX();
			lastY = event.getY();
			eraserTool.startErase(lastX, lastY);
			onCanvasChanged.run();
		} else if (activeTool == ToolType.PICKER && event.getButton() == MouseButton.PRIMARY && eyedropperTool != null) {
			eyedropperTool.pickColor(event.getX(), event.getY());
		} else if (activeTool == ToolType.FILL && event.getButton() == MouseButton.PRIMARY && bucketTool != null) {
			bucketTool.fill(event.getX(), event.getY(), toolSettings.colorProperty().get());
			onCanvasChanged.run();
		}
	}

	private void onCanvasDragged(MouseEvent event) {
		if (!event.isPrimaryButtonDown() || !canEdit.getAsBoolean()) {
			return;
		}

		double currentX = event.getX();
		double currentY = event.getY();
		if (activeTool == ToolType.BRUSH) {
			brushTool.drawTo(lastX, lastY, currentX, currentY);
			onCanvasChanged.run();
			lastX = currentX;
			lastY = currentY;
		} else if (activeTool == ToolType.SELECT) {
			selectionTool.dragged(currentX, currentY);
		} else if (activeTool == ToolType.ERASER && eraserTool != null) {
			eraserTool.eraseTo(lastX, lastY, currentX, currentY);
			onCanvasChanged.run();
			lastX = currentX;
			lastY = currentY;
		}
	}

	private void onCanvasReleased(MouseEvent event) {
		if (!canEdit.getAsBoolean()) {
			return;
		}
		if (activeTool == ToolType.BRUSH && event.getButton() == MouseButton.PRIMARY) {
			brushTool.endStroke();
		} else if (activeTool == ToolType.SELECT && event.getButton() == MouseButton.PRIMARY) {
			selectionTool.released(event.getX(), event.getY());
		}
	}

	// Shows resize/move cursors over the selection and the default cursor for other tools
	private void onCanvasMoved(MouseEvent event) {
		Canvas canvas = (Canvas) event.getSource();
		if (activeTool == ToolType.SELECT) {
			canvas.setCursor(selectionTool.cursorAt(event.getX(), event.getY()));
		} else if (activeTool == ToolType.PICKER) {
			canvas.setCursor(Cursor.CROSSHAIR);
			if (eyedropperTool != null) {
				eyedropperTool.updatePreview(event.getX(), event.getY());
			}
		} else if (activeTool == ToolType.ERASER) {
			canvas.setCursor(Cursor.HAND);
		} else {
			canvas.setCursor(Cursor.DEFAULT);
		}
	}

	private void onCanvasExited(MouseEvent event) {
		if (eyedropperTool != null) {
			eyedropperTool.hidePreview();
		}
	}

	private void onViewportPressed(MouseEvent event) {
		// If the active tool is the hand tool and the primary mouse button is pressed, start panning
		if (activeTool == ToolType.HAND && event.getButton() == MouseButton.PRIMARY) {
			handTool.startPan(event.getSceneX(), event.getSceneY());
		}
	}

	private void onViewportDragged(MouseEvent event) {
		//If the active tool is the hand tool and the primary mouse button is pressed, pan to the new position
		if (activeTool == ToolType.HAND && event.isPrimaryButtonDown()) {
			handTool.panTo(event.getSceneX(), event.getSceneY());
		}
	}

	private void onScroll(ScrollEvent event) {
		// If the active tool is the hand tool, zoom in or out based on the scroll amount
		if (activeTool == ToolType.HAND) {
			handTool.zoomAt(event.getDeltaY());
		}
	}
}
