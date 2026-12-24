package myPaint;

import myPaint.controls.MouseListener;
import myPaint.controls.HotkeySettingsDialog;
import myPaint.userTools.BrushTool;
import myPaint.userTools.BucketTool;
import myPaint.userTools.EraserTool;
import myPaint.userTools.EyedropperTool;
import myPaint.userTools.HandTool;
import myPaint.userTools.SelectionTool;
import myPaint.userTools.ImagePlacement;
import myPaint.utils.ToolType;
import myPaint.utils.ToolSettings;
import myPaint.utils.VersionNumber;
import myPaint.utils.Layers;
import myPaint.utils.Layers.Layer;
import myPaint.utils.PixelZoomView;
import myPaint.utils.ProjectIO;
import myPaint.utils.HotKeys;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.input.DragEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.input.ScrollEvent;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Region;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/*
This is the Shell for the paint program. It contains:
- Start: Method to create all UI elements and borders. Call methods in here to see them in the UI.
- createInfoBox: Creates a bar at the top and tells the user info like canvas size.
- createToolSidebar: Creates the sidebar where all the brushes, erasers, and other tools reside.
- selectTool: Each button has a enum in the tooltype file. It will automatically disable any tools untill the button is pressed.
- createDrawingArea: Creates a canvas with the specified width and height. 

Written by: AJ Utz
Written on: 8/13/2026
Last Update: 12/24/2026
*/
public class AppShell extends Application {

    private static final int CANVAS_WIDTH = 1060;
    private static final int CANVAS_HEIGHT = 740;
    private static final String SMALL_LABEL_STYLE = "-fx-font-size: 11px; -fx-text-fill: #374151;";
    private static final String SQUARE_LABEL = "Square";
    private static final String FREE_SELECTION_LABEL = "Free";
    private static final String RECT_SELECTION_LABLE = "Rectangle";

    private Stage primaryStage;
    private BrushTool brushTool;
    private EraserTool eraserTool;
    private EyedropperTool eyedropperTool;
    private final ToolSettings toolSettings = new ToolSettings();
    private SelectionTool selectionTool;
    private MouseListener mouseListener;
    private Label toolStatus;
    private Label canvasStatus;
    private Layers layers = new Layers(CANVAS_WIDTH, CANVAS_HEIGHT);
    private Layer activeLayer = layers.getLayers().get(0);
    private ListView<Layer> layerList;
    private StackPane layerPane;
    private Canvas inputCanvas;
    private Canvas selectionCanvas;
    private HandTool handTool;
    private BucketTool bucketTool;
    private PixelZoomView pixelZoomView;
    private boolean updatingLayers;
    private boolean dirty;
    private Path projectPath;
    private TextField canvasWidthField;
    private TextField canvasHeightField;
    private Region drawingViewport;
    private StackPane canvasFrame;
    private Region toolSidebar;
    private Region propertiesPanel;
    private HBox placementControls;
    private ImagePlacement placement;
    private HotKeys hotkeys;
    private final EnumSet<KeyCode> heldShortcutKeys = EnumSet.noneOf(KeyCode.class);
    private ToolType activeTool = ToolType.NONE;
    private final Map<ToolType, Button> toolButtons = new EnumMap<>(ToolType.class);
    private final Map<ToolType, VBox> settingsPanels = new EnumMap<>(ToolType.class);

    // Here the UI elements are created and added to the scene. The scene is then set to the stage and is shown.
    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        IOException shortcutLoadError = null;
        if (hotkeys == null) {
            try {
                hotkeys = HotKeys.load(HotKeys.defaultPath());
            } catch (IOException ex) {
                hotkeys = new HotKeys(HotKeys.defaultPath());
                shortcutLoadError = ex;
            }
        }
        BorderPane root = new BorderPane();
        root.setTop(createInfoBar());
        toolSidebar = createToolSidebar();
        root.setLeft(toolSidebar);
        root.setCenter(createDrawingArea());
        propertiesPanel = createPropertiesPanel();
        root.setRight(propertiesPanel);

        Scene scene = new Scene(root, 1200, 800);
        scene.setFill(Color.web("#00000000"));
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (placement == null && selectionTool.hasSelection()
                    && isWithin(scene.getFocusOwner(), layerList)) {
                if (event.getCode() == KeyCode.ENTER) {
                    commitSelection();
                    event.consume();
                    return;
                } else if (event.getCode() == KeyCode.ESCAPE) {
                    selectionTool.cancel();
                    event.consume();
                    return;
                }
            }
            if (placement != null || !canUseToolShortcuts(scene.getFocusOwner(), event)) {
                return;
            }
            ToolType tool = hotkeys.matchingTool(event);
            if (tool != null) {
                if (heldShortcutKeys.add(event.getCode())) {
                    selectTool(tool);
                }
                event.consume();
            }
        });
        scene.addEventFilter(KeyEvent.KEY_RELEASED, event -> heldShortcutKeys.remove(event.getCode()));
        primaryStage.focusedProperty().addListener((obs, oldValue, focused) -> {
            if (!focused) {
                heldShortcutKeys.clear();
            }
        });
        //This code should get moved to the keyboard listener file
        scene.setOnKeyPressed(event -> {
            if (selectionTool == null || scene.getFocusOwner() instanceof TextInputControl) {
                return;
            }
            if (event.getCode() == KeyCode.ENTER && placement != null) {
                commitPlacement();
                event.consume();
            } else if (event.getCode() == KeyCode.ESCAPE && placement != null) {
                cancelPlacement();
                event.consume();
            } else if (event.getCode() == KeyCode.ENTER) {
                commitSelection();
            } else if (event.getCode() == KeyCode.ESCAPE) {
                selectionTool.cancel();
            }
        });

        updateTitle();
        primaryStage.setScene(scene);
        primaryStage.setOnCloseRequest(event -> {
            if (!confirmDiscard()) {
                event.consume();
            }
        });
        scene.setOnDragOver(this::dragOver);
        scene.setOnDragDropped(this::dragDropped);
        primaryStage.outputScaleXProperty().addListener((obs, oldValue, value) ->
            pixelZoomView.setOutputScale(value.doubleValue(), primaryStage.getOutputScaleY()));
        primaryStage.outputScaleYProperty().addListener((obs, oldValue, value) ->
            pixelZoomView.setOutputScale(primaryStage.getOutputScaleX(), value.doubleValue()));
        pixelZoomView.setOutputScale(primaryStage.getOutputScaleX(), primaryStage.getOutputScaleY());
        primaryStage.show();
        if (shortcutLoadError != null) {
            Alert alert = new Alert(Alert.AlertType.ERROR,
                "Could not load tool shortcuts: " + shortcutLoadError.getMessage()
                    + "\nDefaults are active. Change or reset shortcuts to replace the saved settings.",
                ButtonType.OK);
            alert.initOwner(primaryStage);
            alert.show();
        }
    }

    private boolean isWithin(Node node, Node ancestor) {
        for (; node != null; node = node.getParent()) {
            if (node == ancestor) {
                return true;
            }
        }
        return false;
    }

    private boolean canUseToolShortcuts(Node focus, KeyEvent event) {
        boolean navigationKey = event.getCode().isNavigationKey() || event.getCode() == KeyCode.SPACE;
        for (Node node = focus; node != null; node = node.getParent()) {
            if (node instanceof TextInputControl
                    || (node instanceof ComboBoxBase<?> combo && (combo.isShowing() || navigationKey))
                    || (node instanceof MenuButton menu && menu.isShowing())
                    || ((node instanceof ListView<?> || node instanceof Slider) && navigationKey)
                    || (node instanceof ButtonBase && event.getCode() == KeyCode.SPACE)) {
                return false;
            }
        }
        return true;
    }

    // This method creates the top bar that displays information about the application, such as the canvas size and the current tool selected.
    private HBox createInfoBar() {
        HBox bar = new HBox(16);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(10, 18, 10, 18));
        bar.setStyle(
            "-fx-background-color: #335555; " +
            "-fx-border-color: #374151; " +
            "-fx-border-width: 0 0 1 0;"
        );

        Label appTitle = new Label("Paint App");
        appTitle.setStyle("-fx-text-fill: white; -fx-font-size: 18px; -fx-font-weight: bold;");

        canvasStatus = new Label("Canvas: " + CANVAS_WIDTH + " x " + CANVAS_HEIGHT);
        canvasStatus.setStyle("-fx-text-fill: #d1d5db; -fx-font-size: 13px;");

        toolStatus = new Label("Tool: None");
        toolStatus.setStyle("-fx-text-fill: #93c5fd; -fx-font-size: 13px; -fx-font-weight: bold;");

        Label status = new Label("Ready");
        status.setStyle("-fx-text-fill: #86efac; -fx-font-size: 13px; -fx-font-weight: bold;");

        HBox spacer = new HBox();
        HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);

        MenuItem open = new MenuItem("Open...");
        open.setOnAction(event -> chooseOpen());
        MenuItem importImage = new MenuItem("Import PNG...");
        importImage.setOnAction(event -> chooseImport());
        MenuItem save = new MenuItem("Save");
        save.setOnAction(event -> saveProject(false));
        MenuItem saveAs = new MenuItem("Save As...");
        saveAs.setOnAction(event -> saveProject(true));
        MenuItem export = new MenuItem("Export PNG...");
        export.setOnAction(event -> exportPng());
        MenuButton fileMenu = new MenuButton("File", null, open, importImage, save, saveAs, export);
        MenuItem shortcuts = new MenuItem("Tool Shortcuts...");
        shortcuts.setOnAction(event -> new HotkeySettingsDialog(hotkeys, this::toolDisplayName).show(primaryStage));
        MenuButton settingsMenu = new MenuButton("Settings", null, shortcuts);
        settingsMenu.setId("settings-menu");
        Button place = new Button("Place");
        place.setOnAction(event -> commitPlacement());
        Button cancel = new Button("Cancel");
        cancel.setOnAction(event -> cancelPlacement());
        Label placementHelp = new Label("Drag image / handles; scroll to zoom; Enter to place");
        placementHelp.setStyle("-fx-text-fill: white;");
        placementControls = new HBox(6, placementHelp, place, cancel);
        placementControls.setAlignment(Pos.CENTER_LEFT);
        placementControls.setVisible(false);
        placementControls.setManaged(false);
        bar.getChildren().addAll(appTitle, fileMenu, settingsMenu, canvasStatus, toolStatus, placementControls, spacer, status);
        return bar;
    }
    
    // This method creates the sidebar that contains all the tools available for the user to use, such as brushes, erasers, and fill tools.
    private VBox createToolSidebar() {
        VBox sidebar = new VBox(12);
        sidebar.setPadding(new Insets(16, 12, 16, 12));
        sidebar.setPrefWidth(170);
        sidebar.setStyle(
            "-fx-background-color: #e5e7eb; " +
            "-fx-border-color: #cbd5e1; " +
            "-fx-border-width: 0 1 0 0;"
        );

        Label toolsTitle = new Label("Tools");
        toolsTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #111827;");

        VBox toolButtonGroup = new VBox(8);
        toolButtonGroup.setFillWidth(true);

        // Create buttons for each tool type and add them to the sidebar
        for (ToolType tool : ToolType.values()) {
            if (tool == ToolType.NONE) {
                continue;
            }

            Button button = new Button(toolDisplayName(tool));
            button.setMaxWidth(Double.MAX_VALUE);
            button.setAlignment(Pos.CENTER_LEFT);
            setDefaultButtonStyle(button);
            button.setOnAction(event -> selectTool(tool));

            toolButtons.put(tool, button);
            toolButtonGroup.getChildren().add(button);
        }

        VBox brushSettingsPanel = createBrushSettingsPanel();
        settingsPanels.put(ToolType.BRUSH, brushSettingsPanel);
        hideAllSettings();

        VBox selectionSettingsPanel = createSelectionToolPanel();
        settingsPanels.put(ToolType.SELECT, selectionSettingsPanel);
        hideAllSettings();

        VBox fillSettingsPanel = createFillSettingsPanel();
        settingsPanels.put(ToolType.FILL, fillSettingsPanel);
        hideAllSettings();

        VBox sharedSettingsPanel = createSharedSettingsPanel();
        sidebar.getChildren().addAll(toolsTitle, toolButtonGroup, sharedSettingsPanel,
            brushSettingsPanel, selectionSettingsPanel, fillSettingsPanel);
        return sidebar;
    }

    private VBox createBrushSettingsPanel() {
        VBox panel = new VBox(10);
        panel.setPadding(new Insets(10));
        panel.setStyle(
            "-fx-background-color: #f3f4f6; " +
            "-fx-border-color: #d1d5db; " +
            "-fx-border-radius: 8; " +
            "-fx-background-radius: 8;"
        );

        Label settingsTitle = new Label("Brush Settings");
        settingsTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: #111827;");

        Label variantLabel = new Label("Variant");
        variantLabel.setStyle(SMALL_LABEL_STYLE);

        ComboBox<String> variantBox = new ComboBox<>(
            FXCollections.observableArrayList("Round", SQUARE_LABEL)
        );
        variantBox.setValue("Round");
        variantBox.setOnAction(event -> {
            if (brushTool == null) {
                return;
            }
            String selected = variantBox.getValue();
            switch (selected) {
                case SQUARE_LABEL:
                    brushTool.setBrushVariant(BrushTool.BrushVariant.SQUARE);
                    break;
                default:
                    brushTool.setBrushVariant(BrushTool.BrushVariant.ROUND);
                    break;
            }
        });

        Label featherLabel = new Label("Feather (px)");
        featherLabel.setStyle(SMALL_LABEL_STYLE);
        Slider featherSlider = new Slider(0, 20, toolSettings.featherProperty().get());
        featherSlider.setShowTickLabels(true);
        featherSlider.setMajorTickUnit(10);
        featherSlider.valueProperty().bindBidirectional(toolSettings.featherProperty());

        panel.getChildren().addAll(settingsTitle, variantLabel, variantBox, featherLabel, featherSlider);
        return panel;
    }

    private VBox createFillSettingsPanel() {
        VBox panel = new VBox(10);
        panel.setPadding(new Insets(10));
        panel.setStyle(
            "-fx-background-color: #f3f4f6; " +
            "-fx-border-color: #d1d5db; " +
            "-fx-border-radius: 8; " +
            "-fx-background-radius: 8;"
        );
        CheckBox edgeAware = new CheckBox("Edge-aware");
        edgeAware.selectedProperty().bindBidirectional(toolSettings.edgeAwareProperty());
        Label toleranceLabel = new Label("Tolerance (%)");
        toleranceLabel.setStyle(SMALL_LABEL_STYLE);
        Slider tolerance = new Slider(0, 100, toolSettings.fillToleranceProperty().get());
        tolerance.setShowTickLabels(true);
        tolerance.setMajorTickUnit(25);
        tolerance.valueProperty().bindBidirectional(toolSettings.fillToleranceProperty());
        tolerance.disableProperty().bind(edgeAware.selectedProperty().not());
        panel.getChildren().addAll(edgeAware, toleranceLabel, tolerance);
        return panel;
    }

    private VBox createSharedSettingsPanel() {
        VBox panel = new VBox(10);
        panel.setPadding(new Insets(10));
        panel.setStyle(
            "-fx-background-color: #f3f4f6; " +
            "-fx-border-color: #d1d5db; " +
            "-fx-border-radius: 8; " +
            "-fx-background-radius: 8;"
        );

        Label settingsTitle = new Label("Color and Size");
        settingsTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: #111827;");

        ColorPicker colorPicker = new ColorPicker();
        colorPicker.valueProperty().bindBidirectional(toolSettings.colorProperty());
        colorPicker.setOnAction(event -> {
            Platform.runLater(() -> {
                if (primaryStage != null) {
                    primaryStage.toFront();
                    primaryStage.requestFocus();
                }
            });
        });

        Label sizeLabel = new Label("Brush / Eraser Size");
        sizeLabel.setStyle(SMALL_LABEL_STYLE);

        Slider sizeSlider = new Slider(1, 50, toolSettings.sizeProperty().get());
        sizeSlider.setPrefWidth(120);
        sizeSlider.setShowTickLabels(false);
        sizeSlider.setMajorTickUnit(10);
        sizeSlider.setMinorTickCount(0);
        sizeSlider.valueProperty().bindBidirectional(toolSettings.sizeProperty());

        panel.getChildren().addAll(settingsTitle, colorPicker, sizeLabel, sizeSlider);
        return panel;
    }

    private VBox createSelectionToolPanel(){
        VBox panel = new VBox(10);
        panel.setPadding(new Insets(10));
        panel.setStyle(
            "-fx-background-color: #f3f4f6; " +
            "-fx-border-color: #d1d5db; " +
            "-fx-border-radius: 8; " +
            "-fx-background-radius: 8;"
        );

        Label variantLabel = new Label("Variant");
        variantLabel.setStyle(SMALL_LABEL_STYLE);

        ComboBox<String> variantBox = new ComboBox<>(
            FXCollections.observableArrayList(FREE_SELECTION_LABEL, RECT_SELECTION_LABLE)
        );
        variantBox.setValue(FREE_SELECTION_LABEL);
        variantBox.setOnAction(event -> {
            if (selectionTool == null) {
                return;
            }
            SelectionTool.SelectionVariant variant = FREE_SELECTION_LABEL.equals(variantBox.getValue())
                ? SelectionTool.SelectionVariant.FREE
                : SelectionTool.SelectionVariant.RECTANGLE;
            selectionTool.setSelectionVariant(variant);
        });

        panel.getChildren().addAll(variantLabel, variantBox);
        return panel;
    }

    //Shared method handles button behavior. Only one button active at a time, info bar shows enum name.
    private void selectTool(ToolType tool) {
        if (selectionTool != null) {
            commitSelection();
            selectionTool.cancel();
        }
        if (eyedropperTool != null) {
            eyedropperTool.hidePreview();
        }
        if (activeTool == tool) {
            activeTool = ToolType.NONE;
            mouseListener.setActiveTool(activeTool);
            toolStatus.setText("Tool: None");
            showAllToolButtons();
            hideAllSettings();
            return;
        }

        activeTool = tool;
        mouseListener.setActiveTool(activeTool);
        toolStatus.setText("Tool: " + activeTool.name());

        showOnlySelectedTool(tool);
        showSettingsForTool(tool);
    }

    // This method updates the visibility and style of the tool buttons in the sidebar, showing only the button for the selected tool and hiding the others.
    private void showOnlySelectedTool(ToolType selectedTool) {
        for (Map.Entry<ToolType, Button> entry : toolButtons.entrySet()) {
            Button button = entry.getValue();
            boolean selected = entry.getKey() == selectedTool;
            button.setVisible(selected);
            button.setManaged(selected);
            if (selected) {
                setActiveButtonStyle(button);
            } else {
                setDefaultButtonStyle(button);
            }
        }
    }

    // This method resets the visibility and style of all tool buttons in the sidebar, making them all visible and applying the default style.
    private void showAllToolButtons() {
        for (Button button : toolButtons.values()) {
            button.setVisible(true);
            button.setManaged(true);
            setDefaultButtonStyle(button);
        }
    }

    // This method updates the visibility of the settings panel for the selected tool, showing only the relevant settings and hiding others.
    private void showSettingsForTool(ToolType tool) {
        hideAllSettings();
        VBox toolSettings = settingsPanels.get(tool);
        if (toolSettings != null) {
            toolSettings.setVisible(true);
            toolSettings.setManaged(true);
        }
    }

    // This method hides all settings panels in the sidebar, making them invisible and unmanaged.
    private void hideAllSettings() {
        for (VBox settingsPanel : settingsPanels.values()) {
            settingsPanel.setVisible(false);
            settingsPanel.setManaged(false);
        }
    }

    private String toolDisplayName(ToolType tool) {
        switch (tool) {
            case BRUSH: return "Brush";
            case ERASER: return "Eraser";
            case FILL: return "Fill";
            case HAND: return "Hand";
            case PICKER: return "Picker";
            case SELECT: return "Select";
            default: return tool.name();
        }
    }

    private void setActiveButtonStyle(Button button) {
        button.setStyle(
            "-fx-background-color: #bfdbfe; " +
            "-fx-text-fill: #1e3a8a; " +
            "-fx-border-color: #60a5fa; " +
            "-fx-border-radius: 6; " +
            "-fx-background-radius: 6;"
        );
    }

    private void setDefaultButtonStyle(Button button) {
        button.setStyle(
            "-fx-background-color: #ffffff; " +
            "-fx-text-fill: #111827; " +
            "-fx-border-color: #d1d5db; " +
            "-fx-border-radius: 6; " +
            "-fx-background-radius: 6;"
        );
    }

    private ScrollPane createPropertiesPanel() {
        VBox panel = new VBox(10);
        panel.setPadding(new Insets(16, 12, 16, 12));
        panel.setPrefWidth(220);
        panel.setStyle("-fx-background-color: #e5e7eb; -fx-border-color: #cbd5e1; -fx-border-width: 0 0 0 1;");

        Label title = new Label("Canvas Properties");
        title.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
        TextField widthField = new TextField(Integer.toString(layers.getWidth()));
        TextField heightField = new TextField(Integer.toString(layers.getHeight()));
        canvasWidthField = widthField;
        canvasHeightField = heightField;
        widthField.setPrefColumnCount(5);
        heightField.setPrefColumnCount(5);
        Label sizeError = new Label();
        sizeError.setWrapText(true);
        sizeError.setStyle("-fx-text-fill: #b91c1c;");
        Button applySize = new Button("Apply Size");
        applySize.setOnAction(event -> {
            try {
                int width = Integer.parseInt(widthField.getText().trim());
                int height = Integer.parseInt(heightField.getText().trim());
                resizeCanvas(width, height);
                widthField.setText(Integer.toString(width));
                heightField.setText(Integer.toString(height));
                sizeError.setText("");
            } catch (NumberFormatException ex) {
                sizeError.setText("Enter whole numbers for width and height.");
            } catch (IllegalArgumentException ex) {
                sizeError.setText(ex.getMessage());
            }
        });

        Label layersTitle = new Label("Layers (top first)");
        layersTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
        Label layerHelp = new Label("Select a visible layer to draw. Hidden layers cannot be edited.");
        layerHelp.setWrapText(true);
        layerList = new ListView<>();
        layerList.setPrefHeight(220);
        layerList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Layer layer, boolean empty) {
                super.updateItem(layer, empty);
                if (empty || layer == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                CheckBox visible = new CheckBox();
                visible.setSelected(layer.getCanvas().isVisible());
                visible.setAccessibleText("Show " + layer.getName());
                visible.setOnAction(event -> {
                    if (layer == activeLayer && !visible.isSelected() && selectionTool.hasSelection()) {
                        visible.setSelected(true);
                        showLayerSelectionMessage("The destination layer must remain visible while editing a selection.");
                        return;
                    }
                    if (layer == activeLayer && !selectionTool.hasSelection()) {
                        stopEditing();
                    }
                    layer.getCanvas().setVisible(visible.isSelected());
                    pixelZoomView.refresh();
                    markDirty();
                });
                Label name = new Label(layer.getName());
                setGraphic(new HBox(8, visible, name));
                setText(null);
            }
        });
        layerList.getSelectionModel().selectedItemProperty().addListener((obs, previous, selected) -> {
            if (!updatingLayers) {
                if (selected == null && activeLayer != null && layers.getLayers().contains(activeLayer)) {
                    restoreLayerSelection();
                    return;
                }
                if (selected != null && !selected.getCanvas().isVisible() && selectionTool.hasSelection()) {
                    restoreLayerSelection();
                    showLayerSelectionMessage("Show the destination layer before selecting it.");
                    return;
                }
                selectLayer(selected);
            }
        });

        Button add = new Button("Add");
        add.setOnAction(event -> {
            if (!canAddLayer()) {
                return;
            }
            activeLayer = layers.add();
            updateLayers();
            markDirty();
        });
        Button delete = new Button("Delete");
        delete.setOnAction(event -> deleteLayer());
        Button rename = new Button("Rename");
        rename.setOnAction(event -> renameLayer());
        Button up = new Button("Up");
        up.setOnAction(event -> moveLayer(-1));
        Button down = new Button("Down");
        down.setOnAction(event -> moveLayer(1));
        panel.getChildren().addAll(title, new Label("Width (px)"), widthField,
            new Label("Height (px)"), heightField, applySize, sizeError,
            layersTitle, layerHelp, layerList, new HBox(5, add, delete, rename), new HBox(5, up, down));

        ScrollPane scroll = new ScrollPane(panel);
        scroll.setFitToWidth(true);
        scroll.setPrefWidth(240);
        updateLayers();
        return scroll;
    }

    private void stopEditing() {
        brushTool.endStroke();
        selectionTool.cancel();
        eyedropperTool.hidePreview();
    }

    private void selectLayer(Layer layer) {
        brushTool.endStroke();
        eyedropperTool.hidePreview();
        activeLayer = layer;
        if (layer != null) {
            Canvas canvas = layer.getCanvas();
            brushTool.setContext(canvas.getGraphicsContext2D());
            eraserTool.setSelectedLayer(canvas);
            bucketTool.setCanvas(canvas);
            selectionTool.setImageCanvas(canvas);
        }
    }

    private void restoreLayerSelection() {
        updatingLayers = true;
        try {
            layerList.getSelectionModel().select(activeLayer);
        } finally {
            updatingLayers = false;
        }
    }

    private void showLayerSelectionMessage(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        alert.initOwner(primaryStage);
        alert.showAndWait();
    }

    private void updateLayers() {
        List<Canvas> canvases = new ArrayList<>();
        for (Layer layer : layers.getLayers()) {
            canvases.add(layer.getCanvas());
        }
        Collections.reverse(canvases);
        layerPane.getChildren().setAll(canvases);
        pixelZoomView.refresh();
        updatingLayers = true;
        try {
            layerList.getItems().setAll(layers.getLayers());
            layerList.getSelectionModel().select(activeLayer);
        } finally {
            updatingLayers = false;
        }
        selectLayer(activeLayer);
    }

    private void deleteLayer() {
        if (activeLayer == null) {
            return;
        }
        boolean lastLayer = layers.getLayers().size() == 1;
        if (lastLayer || selectionTool.hasPendingChanges()) {
            String message = lastLayer
                ? "Delete the last layer? The document will have no layers."
                : "Delete the selected layer?";
            if (selectionTool.hasPendingChanges()) {
                message += "\nThe pending selection will be cancelled.";
            }
            Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                message, ButtonType.CANCEL, ButtonType.OK);
            confirmation.initOwner(primaryStage);
            if (confirmation.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
                return;
            }
        }
        stopEditing();
        int index = layers.getLayers().indexOf(activeLayer);
        layers.remove(activeLayer);
        activeLayer = layers.getLayers().isEmpty() ? null
            : layers.getLayers().get(Math.min(index, layers.getLayers().size() - 1));
        updateLayers();
        markDirty();
    }

    private void renameLayer() {
        if (activeLayer == null) {
            return;
        }
        TextInputDialog dialog = new TextInputDialog(activeLayer.getName());
        dialog.initOwner(primaryStage);
        dialog.setTitle("Rename Layer");
        dialog.setHeaderText("Enter a name for the layer.");
        dialog.showAndWait().ifPresent(name -> {
            if (name.isBlank()) {
                Alert error = new Alert(Alert.AlertType.ERROR, "Layer name cannot be blank.", ButtonType.OK);
                error.initOwner(primaryStage);
                error.showAndWait();
                return;
            }
            if (!activeLayer.getName().equals(name.trim())) {
                activeLayer.setName(name);
                layerList.refresh();
                markDirty();
            }
        });
    }

    private void moveLayer(int direction) {
        if (activeLayer == null) {
            return;
        }
        int index = layers.getLayers().indexOf(activeLayer) + direction;
        if (index >= 0 && index < layers.getLayers().size()) {
            layers.move(activeLayer, index);
            updateLayers();
            markDirty();
        }
    }

    private void resizeCanvas(int width, int height) {
        if (width < 1 || height < 1 || width > Layers.MAX_DIMENSION || height > Layers.MAX_DIMENSION) {
            throw new IllegalArgumentException("Width and height must be between 1 and "
                + Layers.MAX_DIMENSION + " pixels.");
        }
        if (width == layers.getWidth() && height == layers.getHeight()) {
            return;
        }
        finishPendingEdits();
        stopEditing();
        layers.resize(width, height);
        updateCanvasSize(width, height);
        markDirty();
    }

    private void updateCanvasSize(int width, int height) {
        layerPane.setMinSize(width, height);
        layerPane.setPrefSize(width, height);
        layerPane.setMaxSize(width, height);
        layerPane.resize(width, height);
        layerPane.layout();
        inputCanvas.setWidth(width);
        inputCanvas.setHeight(height);
        selectionCanvas.setWidth(width);
        selectionCanvas.setHeight(height);
        selectionTool.setCanvasSize(width, height);
        handTool.setContentSize(width, height);
        canvasStatus.setText("Canvas: " + width + " x " + height);
        pixelZoomView.refresh();
    }

    private void updateTitle() {
        if (primaryStage != null) {
            String name = projectPath == null ? "Untitled" : projectPath.getFileName().toString();
            primaryStage.setTitle((dirty || placement != null ? "* " : "") + name
                + " - Paint Studio v" + VersionNumber.VERSION_NUMBER);
        }
    }

    private void markDirty() {
        dirty = true;
        updateTitle();
    }

    private FileChooser chooser(String title, String description, String... extensions) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(description, extensions));
        return chooser;
    }

    private void chooseOpen() {
        File file = chooser("Open image or project", "Paint projects and PNG images",
            "*.paint", "*.png").showOpenDialog(primaryStage);
        if (file != null) {
            openDocument(file.toPath());
        }
    }

    private void chooseImport() {
        File file = chooser("Import PNG", "PNG image", "*.png").showOpenDialog(primaryStage);
        if (file != null) {
            askImport(file.toPath());
        }
    }

    private void askImport(Path path) {
        ButtonType open = new ButtonType("Open as document");
        ButtonType place = new ButtonType("Place on canvas");
        Alert choice = new Alert(Alert.AlertType.CONFIRMATION,
            "Open the PNG as a document or place it on the current canvas?", open, place, ButtonType.CANCEL);
        choice.initOwner(primaryStage);
        ButtonType result = choice.showAndWait().orElse(ButtonType.CANCEL);
        if (result == open) {
            openDocument(path);
        } else if (result == place) {
            try {
                WritableImage image = ProjectIO.readPng(path, false);
                beginPlacement(image);
            } catch (IOException ex) {
                showFileError("Could not import PNG", ex);
            }
        }
    }

    private void openDocument(Path path) {
        if (!confirmDiscard()) {
            return;
        }
        try {
            Layers opened;
            boolean project = path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".paint");
            if (project) {
                opened = ProjectIO.loadProject(path);
            } else {
                WritableImage image = ProjectIO.readPng(path, true);
                opened = new Layers((int) image.getWidth(), (int) image.getHeight());
                opened.getLayers().get(0).getCanvas().getGraphicsContext2D().drawImage(image, 0, 0);
            }
            cancelPlacement();
            stopEditing();
            layers = opened;
            activeLayer = layers.getLayers().isEmpty() ? null : layers.getLayers().get(0);
            updateLayers();
            updateCanvasSize(layers.getWidth(), layers.getHeight());
            canvasWidthField.setText(Integer.toString(layers.getWidth()));
            canvasHeightField.setText(Integer.toString(layers.getHeight()));
            projectPath = project ? path : null;
            dirty = false;
            updateTitle();
        } catch (IOException ex) {
            showFileError("Could not open file", ex);
        }
    }

    private boolean saveProject(boolean saveAs) {
        Path target = projectPath;
        if (saveAs || target == null) {
            FileChooser chooser = chooser("Save project", "Paint project", "*.paint");
            if (projectPath != null) {
                chooser.setInitialFileName(projectPath.getFileName().toString());
            }
            File file = chooser.showSaveDialog(primaryStage);
            if (file == null) {
                return false;
            }
            target = withExtension(file.toPath(), ".paint");
            if (!target.equals(file.toPath()) && !confirmOverwrite(target)) {
                return false;
            }
        }
        finishPendingEdits();
        try {
            ProjectIO.saveProject(target, layers);
            projectPath = target;
            dirty = false;
            updateTitle();
            return true;
        } catch (IOException ex) {
            showFileError("Could not save project", ex);
            return false;
        }
    }

    private void exportPng() {
        File file = chooser("Export PNG", "PNG image", "*.png").showSaveDialog(primaryStage);
        if (file == null) {
            return;
        }
        Path target = withExtension(file.toPath(), ".png");
        if (!target.equals(file.toPath()) && !confirmOverwrite(target)) {
            return;
        }
        finishPendingEdits();
        try {
            ProjectIO.exportPng(target, layers);
        } catch (IOException ex) {
            showFileError("Could not export PNG", ex);
        }
    }

    private static Path withExtension(Path path, String extension) {
        return path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(extension)
            ? path : path.resolveSibling(path.getFileName() + extension);
    }

    private boolean confirmOverwrite(Path path) {
        if (!Files.exists(path)) {
            return true;
        }
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION,
            "Replace " + path.getFileName() + "?", ButtonType.CANCEL, ButtonType.OK);
        alert.initOwner(primaryStage);
        return alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private boolean confirmDiscard() {
        if (!dirty && placement == null && !selectionTool.hasPendingChanges()) {
            return true;
        }
        ButtonType save = new ButtonType("Save", ButtonBar.ButtonData.YES);
        ButtonType discard = new ButtonType("Discard", ButtonBar.ButtonData.NO);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION,
            "Save changes before closing the current document?", save, discard, ButtonType.CANCEL);
        alert.initOwner(primaryStage);
        ButtonType result = alert.showAndWait().orElse(ButtonType.CANCEL);
        if (result == save) {
            return saveProject(false);
        }
        return result == discard;
    }

    private void finishPendingEdits() {
        if (placement != null) {
            commitPlacement();
        }
        commitSelection();
    }

    private void commitSelection() {
        if (selectionTool.commit()) {
            markDirty();
            pixelZoomView.refresh();
        }
    }

    private void beginPlacement(WritableImage image) {
        if (placement != null) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION,
                "Place or cancel the current image before importing another.", ButtonType.OK);
            alert.initOwner(primaryStage);
            alert.showAndWait();
            return;
        }
        if (!canAddLayer()) {
            return;
        }
        finishPendingEdits();
        stopEditing();
        placement = new ImagePlacement(drawingViewport, inputCanvas, image);
        canvasFrame.getChildren().add(placement.getOverlay());
        placementControls.setManaged(true);
        placementControls.setVisible(true);
        toolSidebar.setDisable(true);
        propertiesPanel.setDisable(true);
        updateTitle();
    }

    private void commitPlacement() {
        if (placement == null) {
            return;
        }
        int index = activeLayer == null ? 0 : layers.getLayers().indexOf(activeLayer);
        Layer layer = layers.add();
        layers.move(layer, index);
        placement.drawTo(layer.getCanvas());
        cancelPlacement();
        activeLayer = layer;
        updateLayers();
        markDirty();
    }

    private void cancelPlacement() {
        if (placement == null) {
            return;
        }
        placement.close();
        canvasFrame.getChildren().remove(placement.getOverlay());
        placement = null;
        placementControls.setManaged(false);
        placementControls.setVisible(false);
        toolSidebar.setDisable(false);
        propertiesPanel.setDisable(false);
        updateTitle();
    }

    private void dragOver(DragEvent event) {
        if (event.getDragboard().hasFiles()) {
            event.acceptTransferModes(TransferMode.COPY);
        }
        event.consume();
    }

    private void dragDropped(DragEvent event) {
        List<File> files = event.getDragboard().getFiles();
        boolean accepted = files.size() == 1;
        if (!accepted) {
            showFileError("Could not import files", new IOException("Drop one PNG or project at a time."));
        } else {
            Path path = files.get(0).toPath();
            String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
            if (name.endsWith(".paint")) {
                openDocument(path);
            } else if (name.endsWith(".png")) {
                askImport(path);
            } else {
                accepted = false;
                showFileError("Could not import file", new IOException("Only PNG and .paint files are supported."));
            }
        }
        event.setDropCompleted(accepted);
        event.consume();
    }

    private void showFileError(String message, IOException ex) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message + ": " + ex.getMessage(), ButtonType.OK);
        alert.initOwner(primaryStage);
        alert.showAndWait();
    }

    private boolean canAddLayer() {
        if (layers.getLayers().size() < Layers.MAX_LAYERS) {
            return true;
        }
        Alert alert = new Alert(Alert.AlertType.ERROR,
            "A document can contain at most " + Layers.MAX_LAYERS + " layers.", ButtonType.OK);
        alert.initOwner(primaryStage);
        alert.showAndWait();
        return false;
    }

    // The input canvas stays above all layers, so tools always receive canvas-local coordinates.
    private StackPane createDrawingArea() {
        StackPane drawingArea = new StackPane();
        drawingViewport = drawingArea;
        drawingArea.setMinSize(0, 0);
        //drawingArea.setPadding(new Insets(20));
        drawingArea.setStyle("-fx-background-color: #00000000;");
        drawingArea.addEventFilter(ScrollEvent.SCROLL, event -> {
            if (placement != null) {
                handTool.zoomAt(event.getDeltaY());
                placement.updateScale();
                event.consume();
            }
        });

        Canvas canvas = activeLayer.getCanvas();
        GraphicsContext context = canvas.getGraphicsContext2D();
        context.clearRect(0, 0, CANVAS_WIDTH, CANVAS_HEIGHT);
        brushTool = new BrushTool(context);
        eraserTool = new EraserTool(context, canvas);
        brushTool.setColor(toolSettings.colorProperty().get());
        brushTool.setBrushSize(toolSettings.sizeProperty().get());
        brushTool.setFeather(toolSettings.featherProperty().get());
        eraserTool.setEraserSize(toolSettings.sizeProperty().get());
        toolSettings.colorProperty().addListener((obs, oldColor, color) -> brushTool.setColor(color));
        toolSettings.featherProperty().addListener((obs, oldFeather, feather) ->
            brushTool.setFeather(feather.doubleValue()));
        toolSettings.sizeProperty().addListener((obs, oldSize, size) -> {
            brushTool.setBrushSize(size.doubleValue());
            eraserTool.setEraserSize(size.doubleValue());
        });

        selectionCanvas = new Canvas(CANVAS_WIDTH, CANVAS_HEIGHT);
        selectionCanvas.setMouseTransparent(true);
        selectionTool = new SelectionTool(selectionCanvas.getGraphicsContext2D(), canvas, CANVAS_WIDTH, CANVAS_HEIGHT);

        Canvas eyedropperPreview = new Canvas();
        eyedropperPreview.setMouseTransparent(true);
        eyedropperPreview.setVisible(false);
        eyedropperPreview.setManaged(false);
        inputCanvas = new Canvas(CANVAS_WIDTH, CANVAS_HEIGHT);
        inputCanvas.setPickOnBounds(true);
        eyedropperTool = new EyedropperTool(inputCanvas, brushTool, eyedropperPreview);
        eyedropperTool.setColorConsumer(toolSettings.colorProperty()::set);

        layerPane = new StackPane(canvas);
        layerPane.setMinSize(CANVAS_WIDTH, CANVAS_HEIGHT);
        layerPane.setPrefSize(CANVAS_WIDTH, CANVAS_HEIGHT);
        layerPane.setMaxSize(CANVAS_WIDTH, CANVAS_HEIGHT);
        layerPane.resize(CANVAS_WIDTH, CANVAS_HEIGHT);
        eyedropperTool.setSampleNode(layerPane);
        pixelZoomView = new PixelZoomView(layerPane);
        eyedropperTool.setSnapshotSupplier(pixelZoomView::snapshotSource);
        canvasFrame = new StackPane(layerPane, pixelZoomView, selectionCanvas, inputCanvas, eyedropperPreview);
        //canvasFrame.setPadding(new Insets(10));
        canvasFrame.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        canvasFrame.setStyle(
            "-fx-background-color: #00000000; " +
            "-fx-border-color: #cbd5e1; " +
            "-fx-border-width: 2; " +
            "-fx-background-radius: 10; "
        );

        Rectangle viewportClip = new Rectangle();
        viewportClip.widthProperty().bind(drawingArea.widthProperty());
        viewportClip.heightProperty().bind(drawingArea.heightProperty());
        drawingArea.setClip(viewportClip);

        handTool = new HandTool(canvasFrame, drawingArea, CANVAS_WIDTH, CANVAS_HEIGHT);
        handTool.setZoomListener(pixelZoomView::setZoom);
        bucketTool = new BucketTool(canvas);
        bucketTool.setEdgeAware(toolSettings.edgeAwareProperty().get());
        bucketTool.setTolerance(toolSettings.fillToleranceProperty().get());
        toolSettings.edgeAwareProperty().addListener((obs, oldValue, enabled) -> bucketTool.setEdgeAware(enabled));
        toolSettings.fillToleranceProperty().addListener((obs, oldValue, value) ->
            bucketTool.setTolerance(value.doubleValue()));
        mouseListener = new MouseListener(brushTool, handTool, selectionTool, eraserTool, eyedropperTool,
            bucketTool, toolSettings);
        mouseListener.setCanEdit(() -> activeLayer != null && activeLayer.getCanvas().isVisible());
        mouseListener.setOnCanvasChanged(() -> {
            pixelZoomView.refresh();
            markDirty();
        });
        mouseListener.register(inputCanvas, drawingArea);

        drawingArea.getChildren().add(canvasFrame);
        return drawingArea;
    }

    public static void main(String[] args) {
        launch(args);
    }
}