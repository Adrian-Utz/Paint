import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.FutureTask;

import javax.imageio.ImageIO;

import javafx.application.Platform;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import myPaint.utils.Layers;
import myPaint.utils.ProjectIO;

public class ProjectIOTest {
    public static void main(String[] args) throws Exception {
        Platform.startup(() -> {});
        try {
            FutureTask<Void> task = new FutureTask<>(() -> {
                testRoundTrip();
                return null;
            });
            Platform.runLater(task);
            task.get();
            System.out.println("Project IO tests passed.");
        } finally {
            Platform.exit();
        }
    }

    private static void testRoundTrip() throws Exception {
        Path dir = Files.createTempDirectory("paint-project-test-");
        Path project = dir.resolve("image.paint");
        Path exported = dir.resolve("image.png");
        Path invalid = dir.resolve("invalid.png");
        Path large = dir.resolve("large.png");
        try {
            Layers layers = new Layers(4, 3);
            Layers.Layer bottom = layers.getLayers().get(0);
            bottom.setName("Background");
            bottom.getCanvas().getGraphicsContext2D().getPixelWriter().setColor(0, 0, Color.BLUE);
            Layers.Layer top = layers.add();
            top.setName("Ink");
            top.getCanvas().getGraphicsContext2D().getPixelWriter().setColor(0, 0, Color.color(1, 0, 0, 0.5));
            top.getCanvas().getGraphicsContext2D().getPixelWriter().setColor(1, 1, Color.color(0, 1, 0, 0.5));
            Layers.Layer hidden = layers.add();
            hidden.setName("Hidden");
            hidden.getCanvas().getGraphicsContext2D().getPixelWriter().setColor(2, 1, Color.RED);
            hidden.getCanvas().setVisible(false);

            ProjectIO.saveProject(project, layers);
            Layers restored = ProjectIO.loadProject(project);
            if (restored.getWidth() != 4 || restored.getHeight() != 3 || restored.getLayers().size() != 3
                    || !restored.getLayers().get(0).getName().equals("Hidden")
                    || restored.getLayers().get(0).getCanvas().isVisible()
                    || !restored.getLayers().get(1).getName().equals("Ink")) {
                throw new AssertionError("Project layer metadata did not round-trip");
            }
            expect(pixel(restored.getLayers().get(0).getCanvas(), 2, 1), 0xffff0000, "hidden layer pixels");
            expect(pixel(restored.getLayers().get(1).getCanvas(), 1, 1), 0x8000ff00, "layer alpha");
            expect(pixel(restored.getLayers().get(2).getCanvas(), 0, 0), 0xff0000ff, "layer order");
            if (hidden.getCanvas().isVisible()) {
                throw new AssertionError("Saving must not change visibility");
            }

            ProjectIO.exportPng(exported, restored);
            WritableImage png = ProjectIO.readPng(exported, true);
            if (png.getWidth() != 4 || png.getHeight() != 3) {
                throw new AssertionError("Export must use the full canvas dimensions");
            }
            expect(png.getPixelReader().getArgb(0, 0), 0xff80007f, "flattened layer order");
            expect(png.getPixelReader().getArgb(1, 1), 0x8000ff00, "export alpha");
            expect(png.getPixelReader().getArgb(2, 1), 0, "hidden layer omitted");
            expect(png.getPixelReader().getArgb(3, 2), 0, "transparent background");

            for (Layers.Layer layer : java.util.List.copyOf(restored.getLayers())) {
                restored.remove(layer);
            }
            ProjectIO.saveProject(project, restored);
            if (!ProjectIO.loadProject(project).getLayers().isEmpty()) {
                throw new AssertionError("Empty documents must round-trip");
            }
            ProjectIO.exportPng(exported, restored);
            expect(ProjectIO.readPng(exported, true).getPixelReader().getArgb(0, 0), 0,
                "empty document export");

            Files.writeString(invalid, "not a PNG");
            expectFailure(() -> ProjectIO.readPng(invalid, true), "invalid PNG");
            expectFailure(() -> ProjectIO.loadProject(invalid), "invalid project");
            BufferedImage oversized = new BufferedImage(4097, 1, BufferedImage.TYPE_INT_ARGB);
            if (!ImageIO.write(oversized, "png", large.toFile())) {
                throw new AssertionError("PNG encoder missing");
            }
            expectFailure(() -> ProjectIO.readPng(large, true), "oversized opened PNG");
            if (ProjectIO.readPng(large, false).getWidth() != 4097) {
                throw new AssertionError("Oversized placed PNG should be accepted");
            }

            byte[] original = Files.readAllBytes(project);
            Layers full = new Layers(1, 1);
            for (int i = 1; i < Layers.MAX_LAYERS; i++) {
                full.add();
            }
            try {
                full.add();
                throw new AssertionError("Layer limit should be enforced before saving");
            } catch (IllegalStateException expected) {
                if (full.getLayers().size() != Layers.MAX_LAYERS) {
                    throw new AssertionError("Rejected layer must not alter the document");
                }
            }
            Layers badName = new Layers(1, 1);
            badName.getLayers().get(0).setName("x".repeat(70000));
            expectFailure(() -> ProjectIO.saveProject(project, badName), "oversized layer name");
            if (!java.util.Arrays.equals(original, Files.readAllBytes(project))) {
                throw new AssertionError("Encoding failure must not overwrite the project");
            }
        } finally {
            Files.deleteIfExists(project);
            Files.deleteIfExists(exported);
            Files.deleteIfExists(invalid);
            Files.deleteIfExists(large);
            Files.deleteIfExists(dir);
        }
    }

    private static int pixel(Canvas canvas, int x, int y) {
        boolean visible = canvas.isVisible();
        try {
            canvas.setVisible(true);
            SnapshotParameters parameters = new SnapshotParameters();
            parameters.setFill(Color.TRANSPARENT);
            return canvas.snapshot(parameters, null).getPixelReader().getArgb(x, y);
        } finally {
            canvas.setVisible(visible);
        }
    }

    private static void expect(int actual, int expected, String message) {
        if (actual != expected) {
            throw new AssertionError(message + ": expected " + Integer.toHexString(expected)
                + ", got " + Integer.toHexString(actual));
        }
    }

    private static void expectFailure(IOAction action, String message) throws Exception {
        try {
            action.run();
        } catch (IOException expected) {
            return;
        }
        throw new AssertionError("Expected failure for " + message);
    }

    private interface IOAction {
        void run() throws Exception;
    }
}
