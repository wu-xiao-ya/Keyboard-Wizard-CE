package committee.nova.mkw.core.layout;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/** A client-instance preference independent of the physical keyboard layout. */
public enum InterfaceStyle {
    CLASSIC("classic"),
    ADAPTIVE("adaptive");

    private static final String FILE_NAME = "keyboard-wizard-ce-interface.txt";
    private static final Logger LOGGER = Logger.getLogger("Keyboard Wizard CE");
    private final String id;

    InterfaceStyle(String id) {
        this.id = id;
    }

    public String translationKey() {
        return "gui.keyboard_wizard_ce.style." + id;
    }

    public InterfaceStyle next() {
        return this == CLASSIC ? ADAPTIVE : CLASSIC;
    }

    public static InterfaceStyle load(Path configDirectory) {
        try {
            List<String> lines = Files.readAllLines(configDirectory.resolve(FILE_NAME), StandardCharsets.UTF_8);
            if (lines.size() == 1 && ADAPTIVE.id.equals(lines.get(0).trim())) {
                return ADAPTIVE;
            }
        } catch (NoSuchFileException ignored) {
            // A new instance starts in the classic layout.
        } catch (IOException failure) {
            LOGGER.log(Level.WARNING, "Cannot read Keyboard Wizard interface style", failure);
        }
        return CLASSIC;
    }

    public void save(Path configDirectory) {
        try {
            Files.createDirectories(configDirectory);
            Path target = configDirectory.resolve(FILE_NAME);
            Path temporary = Files.createTempFile(configDirectory, FILE_NAME, ".tmp");
            try {
                Files.write(temporary, Collections.singletonList(id), StandardCharsets.UTF_8);
                try {
                    Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException failure) {
            LOGGER.log(Level.WARNING, "Cannot save Keyboard Wizard interface style", failure);
        }
    }
}
