package myPaint.utils;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.paint.Color;

public class ToolSettings {
	private final ObjectProperty<Color> color = new SimpleObjectProperty<>(Color.BLACK);
	private final DoubleProperty size = new SimpleDoubleProperty(4.0);
	private final DoubleProperty feather = new SimpleDoubleProperty(1.0);
	private final BooleanProperty edgeAware = new SimpleBooleanProperty(false);
	private final DoubleProperty fillTolerance = new SimpleDoubleProperty(25.0);

	public ObjectProperty<Color> colorProperty() {
		return color;
	}

	public DoubleProperty sizeProperty() {
		return size;
	}

	public DoubleProperty featherProperty() {
		return feather;
	}

	public BooleanProperty edgeAwareProperty() {
		return edgeAware;
	}

	public DoubleProperty fillToleranceProperty() {
		return fillTolerance;
	}
}
