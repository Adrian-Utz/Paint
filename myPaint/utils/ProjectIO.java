package myPaint.utils;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/*
Responsible for project input and output.

Written by: AJ Utz
Written on: 12/24/2026
Last Update: 12/24/2026
*/

public final class ProjectIO {
    private static final int MAGIC = 0x504e5431;
    private static final long MAX_IMPORT_PIXELS = 32L * 1024 * 1024;
    private static final int MAX_IMPORT_DIMENSION = 32768;
    private static final int MAX_METADATA_BYTES = 1024 * 1024;

    private ProjectIO() {
    }

    public static WritableImage readPng(Path path, boolean openingDocument) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(path.toFile())) {
            if (input == null) {
                throw new IOException("Cannot read image file.");
            }
            return decodePng(input, openingDocument ? Layers.MAX_DIMENSION : MAX_IMPORT_DIMENSION,
                openingDocument ? (long) Layers.MAX_DIMENSION * Layers.MAX_DIMENSION : MAX_IMPORT_PIXELS);
        }
    }

    private static WritableImage decodePng(ImageInputStream input, int maxDimension, long maxPixels)
            throws IOException {
        var readers = ImageIO.getImageReaders(input);
        if (!readers.hasNext()) {
            throw new IOException("File is not a valid PNG image.");
        }
        ImageReader reader = readers.next();
        try {
            if (!"png".equalsIgnoreCase(reader.getFormatName())) {
                throw new IOException("Only PNG images are supported.");
            }
            reader.setInput(input, true, true);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if (width < 1 || height < 1 || width > maxDimension || height > maxDimension
                    || (long) width * height > maxPixels) {
                throw new IOException("Image dimensions exceed the supported limit.");
            }
            BufferedImage image = reader.read(0);
            if (image == null) {
                throw new IOException("PNG image could not be decoded.");
            }
            int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
            WritableImage result = new WritableImage(width, height);
            result.getPixelWriter().setPixels(0, 0, width, height,
                PixelFormat.getIntArgbInstance(), pixels, 0, width);
            return result;
        } finally {
            reader.dispose();
        }
    }

    public static void exportPng(Path path, Layers layers) throws IOException {
        Canvas composite = new Canvas(layers.getWidth(), layers.getHeight());
        for (int i = layers.getLayers().size() - 1; i >= 0; i--) {
            Canvas canvas = layers.getLayers().get(i).getCanvas();
            if (canvas.isVisible()) {
                composite.getGraphicsContext2D().drawImage(snapshot(canvas), 0, 0);
            }
        }
        BufferedImage image = toBufferedImage(snapshot(composite));
        writeAtomically(path, temporary -> writePng(temporary, image));
    }

    public static void saveProject(Path path, Layers layers) throws IOException {
        writeAtomically(path, temporary -> {
            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(temporary))) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                try (DataOutputStream data = new DataOutputStream(bytes)) {
                    data.writeInt(MAGIC);
                    data.writeInt(layers.getWidth());
                    data.writeInt(layers.getHeight());
                    data.writeInt(layers.getLayers().size());
                    for (Layers.Layer layer : layers.getLayers()) {
                        data.writeUTF(layer.getName());
                        data.writeBoolean(layer.getCanvas().isVisible());
                    }
                }
                if (bytes.size() > MAX_METADATA_BYTES) {
                    throw new IOException("Project metadata is too large.");
                }
                zip.putNextEntry(new ZipEntry("project.dat"));
                zip.write(bytes.toByteArray());
                zip.closeEntry();
                for (int i = 0; i < layers.getLayers().size(); i++) {
                    zip.putNextEntry(new ZipEntry("layers/" + i + ".png"));
                    if (!ImageIO.write(toBufferedImage(snapshot(layers.getLayers().get(i).getCanvas())), "png", zip)) {
                        throw new IOException("PNG encoder is unavailable.");
                    }
                    zip.closeEntry();
                }
            }
        });
    }

    public static Layers loadProject(Path path) throws IOException {
        try (ZipFile zip = new ZipFile(path.toFile())) {
            Set<String> names = new HashSet<>();
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                if (!names.add(entries.nextElement().getName())) {
                    throw new IOException("Project contains duplicate entries.");
                }
            }
            ZipEntry metadata = zip.getEntry("project.dat");
            if (metadata == null) {
                throw new IOException("Project metadata is missing.");
            }
            byte[] data;
            try (InputStream input = zip.getInputStream(metadata)) {
                data = input.readNBytes(MAX_METADATA_BYTES + 1);
            }
            if (data.length > MAX_METADATA_BYTES) {
                throw new IOException("Project metadata is too large.");
            }
            try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(data))) {
                if (input.readInt() != MAGIC) {
                    throw new IOException("Unsupported project format.");
                }
                int width = input.readInt();
                int height = input.readInt();
                int count = input.readInt();
                if (width < 1 || height < 1 || width > Layers.MAX_DIMENSION || height > Layers.MAX_DIMENSION
                        || count < 0 || count > Layers.MAX_LAYERS) {
                    throw new IOException("Invalid project dimensions or layer count.");
                }
                String[] layerNames = new String[count];
                boolean[] visibility = new boolean[count];
                for (int i = 0; i < count; i++) {
                    layerNames[i] = input.readUTF();
                    visibility[i] = input.readBoolean();
                    if (layerNames[i].isBlank()) {
                        throw new IOException("Project contains a blank layer name.");
                    }
                }
                if (input.read() != -1) {
                    throw new IOException("Project metadata contains unexpected data.");
                }
                Layers layers = new Layers(width, height);
                layers.remove(layers.getLayers().get(0));
                for (int i = count - 1; i >= 0; i--) {
                    ZipEntry entry = zip.getEntry("layers/" + i + ".png");
                    if (entry == null) {
                        throw new IOException("Project layer " + i + " is missing.");
                    }
                    WritableImage image;
                    try (InputStream stream = zip.getInputStream(entry);
                            ImageInputStream imageInput = ImageIO.createImageInputStream(stream)) {
                        if (imageInput == null) {
                            throw new IOException("Cannot read project layer " + i + ".");
                        }
                        image = decodePng(imageInput, Layers.MAX_DIMENSION,
                            (long) Layers.MAX_DIMENSION * Layers.MAX_DIMENSION);
                    }
                    if ((int) image.getWidth() != width || (int) image.getHeight() != height) {
                        throw new IOException("Project layer dimensions do not match the canvas.");
                    }
                    Layers.Layer layer = layers.add();
                    layer.setName(layerNames[i]);
                    layer.getCanvas().getGraphicsContext2D().drawImage(image, 0, 0);
                    layer.getCanvas().setVisible(visibility[i]);
                }
                return layers;
            }
        }
    }

    private static WritableImage snapshot(Canvas canvas) {
        SnapshotParameters parameters = new SnapshotParameters();
        parameters.setFill(Color.TRANSPARENT);
        boolean visible = canvas.isVisible();
        try {
            canvas.setVisible(true);
            return canvas.snapshot(parameters, null);
        } finally {
            canvas.setVisible(visible);
        }
    }

    private static BufferedImage toBufferedImage(WritableImage image) {
        int width = (int) image.getWidth();
        int height = (int) image.getHeight();
        int[] pixels = new int[Math.multiplyExact(width, height)];
        PixelReader reader = image.getPixelReader();
        reader.getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0, 0, width, height, pixels, 0, width);
        return result;
    }

    private static void writePng(Path path, BufferedImage image) throws IOException {
        if (!ImageIO.write(image, "png", path.toFile())) {
            throw new IOException("PNG encoder is unavailable.");
        }
    }

    private interface FileWriter {
        void write(Path path) throws IOException;
    }

    private static void writeAtomically(Path target, FileWriter writer) throws IOException {
        Path absolute = target.toAbsolutePath();
        Path temporary = Files.createTempFile(absolute.getParent(), ".paint-", ".tmp");
        try {
            writer.write(temporary);
            try {
                Files.move(temporary, absolute, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
