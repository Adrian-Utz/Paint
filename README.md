# Overview  
The purpose of this project is to do the following.  
1. Allow the user to draw with a red, green, blue, alpha schema. (rgba)
2. Allow the user to import images and edit them.
3. Allow the user to seperate different elements by adding layers.
  
**Latest Version**: v0.0.3  
**Written by**: AJ Utz  
**Written on**: 8/11/2026  
**Last Update**: 12/18/2026  

## Features

### Implemented
- RGBA Color selection.
- Bucket fill defaults to exact RGBA matching. Enable edge-aware fill and adjust tolerance to include and blend connected similar pixels; high tolerance can cross weak boundaries. Flattened edge colors are estimated and may not always reconstruct exactly.
- Round and square brushes support 0–20 px of feathering outside the brush size (1 px by default). Zero feather replaces each touched pixel with the selected RGBA.
- Color and brush/eraser size are shared settings available for every tool.
- Zoom in and out, movement with the mouse.
- When magnifying small canvases (up to 262,144 pixels), the view uses
  nearest-neighbor pixels if the zoomed preview fits within 2048 × 2048
  display pixels, including display scaling.
  Larger previews retain the normal JavaFX rendering. Zoom never changes
  the image pixels.
- Rectangular marquee selection with free-size and square variants.
- Layers can be added, selected, renamed, reordered, hidden, and deleted. The layer list is ordered from top to bottom; drawing, filling, erasing, and selections affect the selected visible layer. The eyedropper samples the visible composite. Deleting the last layer requires confirmation; add a layer to resume drawing if none remain.
- To move selected pixels to another layer, select a visible destination layer,
  then drag or resize the selection and press Enter, click outside it, or switch
  tools. Escape cancels the selection without changing either layer. Hidden
  destinations must be shown first; deleting the destination asks before
  cancelling a pending edit. Saving or resizing also commits pending selections.
- The Canvas Properties panel changes width and height from 1 to 4096 pixels. Resizing anchors artwork at the top-left without scaling; shrinking permanently clips pixels outside the new bounds, and expanding adds transparent space. Memory use increases with canvas size and the number of layers.
- **File > Open** opens PNG images at their original dimensions or reopens
  `.paint` projects. **Import PNG** and drag-and-drop let you open an image or
  place it on the current canvas. Drag the image or corner handles, use the
  mouse wheel to zoom, then press Enter or **Place**; Escape or **Cancel**
  discards the placement. Placement creates a new layer above the selected
  layer and clips content outside the canvas.
- **Save** and **Save As** write editable ZIP-based `.paint` projects,
  preserving canvas size, layer order, names, visibility, and pixels. Up to 256
  layers are supported per document. Opening another document or closing with
  unsaved changes prompts to save, discard, or cancel.
- **Export PNG** flattens visible layers at canvas size and preserves
  transparency. PNGs opened as documents are limited to 4096 pixels per side;
  placed PNGs may be up to 32768 pixels per side and 32 Mi pixels. Placed
  images exceeding 4096 pixels on either side initially fit the canvas.
- Tool shortcuts default to **B** (Brush), **E** (Eraser), **F** (Fill),
  **H** (Hand), **I** (Picker), and **M** (Select). Pressing the active tool's
  shortcut toggles it off. Use **Settings > Tool Shortcuts** to record a key
  with optional Ctrl, Shift, or Alt modifiers, or reset all defaults. Changes
  save immediately to `.paint-studio\hotkeys.properties` in the user's home
  directory. Conflicts are rejected and identify the other tool.
- Enter, Escape, Tab, F10, Print Screen, the context-menu and Windows/Meta keys,
  Windows/Meta combinations, Alt+F4, Alt+Space, Ctrl+Alt+Delete, Ctrl+O,
  Ctrl+S, Ctrl+Shift+S, and Ctrl+E are reserved. Escape cancels recording.
  Shortcuts do not fire while typing in text fields, during image placement,
  or when they would interfere with control navigation.

### Planned

## Dependencies

This project uses JavaFX Controls and currently targets Java 25. JavaFX is not
included in the JDK, so install a JDK and download a JavaFX SDK separately.

### Set up JavaFX on Windows

1. Install a JDK 25 or newer.
2. Download the JavaFX SDK for your operating system and architecture from
   [Gluon's JavaFX downloads](https://gluonhq.com/products/javafx/), then extract
   it. Use an SDK version compatible with your JDK.
3. In PowerShell, set `$fx` to the SDK's `lib` directory. For example, if the
   SDK is extracted under your user `Tools` folder:

   ```powershell
   $fx = "$env:USERPROFILE\Tools\javafx-sdk-26.0.2\lib"
   ```

   Check that the path contains `javafx.controls.jar`:

   ```powershell
   Test-Path "$fx\javafx.controls.jar"
   ```

   This should print `True`. If not, update `$fx` to the correct `lib` folder.

### Compile and run from source

From the project root, compile the Java files and launch the application:

```powershell
New-Item -ItemType Directory -Force out | Out-Null
javac --release 25 --module-path $fx --add-modules javafx.controls -d out (Get-ChildItem -Recurse myPaint -Filter *.java).FullName
java --module-path $fx --add-modules javafx.controls -cp out myPaint.MainClass
```

`--module-path` points Java to the JavaFX SDK, and `--add-modules javafx.controls`
enables the controls module (which also brings in the graphics and base modules).

To run the application tests after compiling:

```powershell
javac --release 25 --module-path $fx --add-modules javafx.controls -cp out -d out tests\BucketToolTest.java tests\LayersTest.java tests\ProjectIOTest.java tests\FileWorkflowTest.java tests\HotKeysTest.java
java --module-path $fx --add-modules javafx.controls -cp out BucketToolTest
java --module-path $fx --add-modules javafx.controls -cp out LayersTest
java --module-path $fx --add-modules javafx.controls -cp out ProjectIOTest
java --module-path $fx --add-modules javafx.controls -cp out FileWorkflowTest
java --module-path $fx --add-modules javafx.controls -cp out HotKeysTest
```

### Create and run an application JAR

On Windows, build a JAR that includes JavaFX and its Windows native libraries:

```powershell
$fx = "Path\To\javafx-sdk-version\lib"
powershell -NoProfile -ExecutionPolicy Bypass -File .\build-jar.ps1 -JavaFxLib $fx
```

The script replaces `Paint.jar` in the project root. Double-click it, or run:

```powershell
java -jar Paint.jar
```

The target computer needs a compatible Java runtime (Java 25 or newer, depending on the JavaFX SDK used). Windows must associate `.jar` files with that runtime.
The bundled native libraries match the operating system and architecture of the SDK used to build the JAR.
