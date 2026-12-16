package myPaint.utils;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.paint.Color;

public class ToolSettings {
	private final ObjectProperty<Color> color = new SimpleObjectProperty<>(Color.BLACK);
	private final DoubleProperty size = new SimpleDoubleProperty(4.0);

	public ObjectProperty<Color> colorProperty() {
		return color;
	}

	public DoubleProperty sizeProperty() {
		return size;
	}
}
