package myPaint.utils;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;

import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;

public class HotKeys {
    private final Path path;
    private final EnumMap<ToolType, KeyCodeCombination> bindings;

    public HotKeys(Path path) {
        this.path = path;
        this.bindings = defaults();
    }

    public static Path defaultPath() {
        return Path.of(System.getProperty("user.home"), ".paint-studio", "hotkeys.properties");
    }

    public static HotKeys load(Path path) throws IOException {
        HotKeys hotkeys = new HotKeys(path);
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
        } catch (NoSuchFileException ex) {
            return hotkeys;
        } catch (IllegalArgumentException ex) {
            throw new IOException("Shortcut settings are malformed.", ex);
        }
        EnumMap<ToolType, KeyCodeCombination> loaded = new EnumMap<>(ToolType.class);
        for (ToolType tool : ToolType.values()) {
            if (tool == ToolType.NONE) {
                continue;
            }
            String value = properties.getProperty(tool.name());
            if (value == null) {
                throw new IOException("Shortcut settings are missing " + tool.name() + ".");
            }
            try {
                String[] parts = value.split(":", -1);
                if (parts.length != 2) {
                    throw new IllegalArgumentException("Invalid shortcut encoding.");
                }
                int flags = Integer.parseInt(parts[1]);
                if (flags < 0 || flags > 15) {
                    throw new IllegalArgumentException("Invalid shortcut modifiers.");
                }
                KeyCodeCombination combination = combination(KeyCode.valueOf(parts[0]), flags);
                validate(tool, combination, loaded);
                loaded.put(tool, combination);
            } catch (IllegalArgumentException ex) {
                throw new IOException("Invalid shortcut for " + tool.name() + ": " + ex.getMessage(), ex);
            }
        }
        hotkeys.bindings.clear();
        hotkeys.bindings.putAll(loaded);
        return hotkeys;
    }

    public KeyCodeCombination get(ToolType tool) {
        KeyCodeCombination combination = bindings.get(tool);
        if (combination == null) {
            throw new IllegalArgumentException("Not a selectable tool: " + tool);
        }
        return combination;
    }

    public ToolType matchingTool(KeyEvent event) {
        for (Map.Entry<ToolType, KeyCodeCombination> entry : bindings.entrySet()) {
            if (entry.getValue().match(event)) {
                return entry.getKey();
            }
        }
        return null;
    }

    public static KeyCodeCombination fromEvent(KeyEvent event) {
        int flags = (event.isShiftDown() ? 1 : 0)
            | (event.isControlDown() ? 2 : 0)
            | (event.isAltDown() ? 4 : 0)
            | (event.isMetaDown() ? 8 : 0);
        return combination(event.getCode(), flags);
    }

    public void assign(ToolType tool, KeyCodeCombination combination) throws IOException {
        if (!bindings.containsKey(tool)) {
            throw new IllegalArgumentException("Not a selectable tool: " + tool);
        }
        validate(tool, combination, bindings);
        EnumMap<ToolType, KeyCodeCombination> updated = new EnumMap<>(bindings);
        updated.put(tool, combination);
        save(updated);
        bindings.put(tool, combination);
    }

    public void reset() throws IOException {
        EnumMap<ToolType, KeyCodeCombination> updated = defaults();
        save(updated);
        bindings.clear();
        bindings.putAll(updated);
    }

    private static EnumMap<ToolType, KeyCodeCombination> defaults() {
        EnumMap<ToolType, KeyCodeCombination> result = new EnumMap<>(ToolType.class);
        result.put(ToolType.BRUSH, combination(KeyCode.B, 0));
        result.put(ToolType.ERASER, combination(KeyCode.E, 0));
        result.put(ToolType.FILL, combination(KeyCode.F, 0));
        result.put(ToolType.HAND, combination(KeyCode.H, 0));
        result.put(ToolType.PICKER, combination(KeyCode.I, 0));
        result.put(ToolType.SELECT, combination(KeyCode.M, 0));
        return result;
    }

    private static KeyCodeCombination combination(KeyCode code, int flags) {
        return new KeyCodeCombination(code,
            (flags & 1) != 0 ? KeyCombination.ModifierValue.DOWN : KeyCombination.ModifierValue.UP,
            (flags & 2) != 0 ? KeyCombination.ModifierValue.DOWN : KeyCombination.ModifierValue.UP,
            (flags & 4) != 0 ? KeyCombination.ModifierValue.DOWN : KeyCombination.ModifierValue.UP,
            (flags & 8) != 0 ? KeyCombination.ModifierValue.DOWN : KeyCombination.ModifierValue.UP,
            KeyCombination.ModifierValue.UP);
    }

    private static void validate(ToolType tool, KeyCodeCombination combination,
            Map<ToolType, KeyCodeCombination> current) {
        if (combination == null) {
            throw new IllegalArgumentException("A key is required.");
        }
        KeyCode key = combination.getCode();
        var up = KeyCombination.ModifierValue.UP;
        var down = KeyCombination.ModifierValue.DOWN;
        if ((combination.getShift() != up && combination.getShift() != down)
                || (combination.getControl() != up && combination.getControl() != down)
                || (combination.getAlt() != up && combination.getAlt() != down)
                || combination.getMeta() != up || combination.getShortcut() != up) {
            throw new IllegalArgumentException("System and unspecified modifiers are reserved.");
        }
        boolean control = combination.getControl() == down;
        boolean alt = combination.getAlt() == down;
        boolean shift = combination.getShift() == down;
        if (key.isModifierKey() || key == KeyCode.UNDEFINED || key == KeyCode.ENTER
                || key == KeyCode.ESCAPE || key == KeyCode.TAB || key == KeyCode.F10
                || key == KeyCode.PRINTSCREEN || key == KeyCode.CONTEXT_MENU
                || key == KeyCode.WINDOWS || key == KeyCode.ALT_GRAPH
                || (alt && (key == KeyCode.F4 || key == KeyCode.SPACE))
                || (control && alt && key == KeyCode.DELETE)
                || (control && !alt && (key == KeyCode.O || key == KeyCode.E) && !shift)
                || (control && !alt && key == KeyCode.S)) {
            throw new IllegalArgumentException("This key combination is reserved.");
        }
        for (Map.Entry<ToolType, KeyCodeCombination> entry : current.entrySet()) {
            if (entry.getKey() != tool && entry.getValue().equals(combination)) {
                throw new IllegalArgumentException("Already assigned to " + displayName(entry.getKey()) + ".");
            }
        }
    }

    private static String displayName(ToolType tool) {
        String name = tool.name().toLowerCase(java.util.Locale.ROOT);
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private void save(Map<ToolType, KeyCodeCombination> updated) throws IOException {
        Properties properties = new Properties();
        for (Map.Entry<ToolType, KeyCodeCombination> entry : updated.entrySet()) {
            KeyCodeCombination combination = entry.getValue();
            int flags = (combination.getShift() == KeyCombination.ModifierValue.DOWN ? 1 : 0)
                | (combination.getControl() == KeyCombination.ModifierValue.DOWN ? 2 : 0)
                | (combination.getAlt() == KeyCombination.ModifierValue.DOWN ? 4 : 0)
                | (combination.getMeta() == KeyCombination.ModifierValue.DOWN ? 8 : 0);
            properties.setProperty(entry.getKey().name(), combination.getCode().name() + ":" + flags);
        }
        Path absolute = path.toAbsolutePath();
        Files.createDirectories(absolute.getParent());
        Path temporary = Files.createTempFile(absolute.getParent(), ".hotkeys-", ".tmp");
        try {
            try (OutputStream output = Files.newOutputStream(temporary)) {
                properties.store(output, "Paint Studio tool shortcuts");
            }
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
