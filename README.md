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
- Rectangular marquee selection with free-size and square variants.

### Planned
- **Free-Form Selection**: You can select a specific part, without using the default rectangle.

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

To run the bucket and shared-settings tests after compiling:

```powershell
javac --release 25 --module-path $fx --add-modules javafx.controls -cp out -d out tests\BucketToolTest.java
java --module-path $fx --add-modules javafx.controls -cp out BucketToolTest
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

## File Orientation

## UI Design
**Base UI**

## 