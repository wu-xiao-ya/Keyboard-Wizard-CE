package committee.nova.mkw.core.layout;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WizardScreenLayoutTest {
    @Test
    void styleRoundTripsAndIsLocalToAnInstance(@TempDir Path root) throws Exception {
        Path config = root.resolve("first/config");
        assertEquals(InterfaceStyle.CLASSIC, InterfaceStyle.load(config));
        InterfaceStyle.ADAPTIVE.save(config);
        assertEquals(InterfaceStyle.ADAPTIVE, InterfaceStyle.load(config));
        assertEquals(InterfaceStyle.CLASSIC, InterfaceStyle.load(root.resolve("second/config")));
        InterfaceStyle.load(config).next().save(config);
        assertEquals(InterfaceStyle.CLASSIC, InterfaceStyle.load(config));
        Files.write(config.resolve("keyboard-wizard-ce-interface.txt"), new byte[] {0});
        assertEquals(InterfaceStyle.CLASSIC, InterfaceStyle.load(config));
    }

    @Test
    void controlsAndKeysFitAtBothGuiScalesIncludingTheWrapBoundaries() {
        for (int width = 320; width <= 1000; width++) {
            for (InterfaceStyle style : InterfaceStyle.values()) {
                for (boolean modifier : new boolean[]{true, false}) {
                    WizardScreenLayout layout = WizardScreenLayout.calculate(style, width, 240, 200, 180, 64, 105, modifier);
                    List<WizardScreenLayout.Rect> controls = new ArrayList<>(Arrays.asList(
                            layout.bindingList(), layout.searchBar(), layout.categorySelector(), layout.mainLayoutButton(),
                            layout.numpadLayoutButton(), layout.auxiliaryLayoutButton(), layout.mouseMinusButton(),
                            layout.mouseKey(), layout.mousePlusButton(), layout.keyboard(), layout.resetButton(),
                            layout.clearButton(), layout.resetAllButton(), layout.styleButton(), layout.helpButton(),
                            layout.screenToggleButton()));
                    if (modifier) controls.add(layout.modifierButton());
                    for (int i = 0; i < controls.size(); i++) {
                        WizardScreenLayout.Rect rect = controls.get(i);
                        assertTrue(rect.width() > 0 && rect.height() > 0 && rect.x() >= 0 && rect.y() >= 0);
                        assertTrue(rect.right() <= width && rect.bottom() <= 240);
                        for (int j = i + 1; j < controls.size(); j++) {
                            assertFalse(rect.overlaps(controls.get(j)), style + " at " + width + ": " + i + "/" + j);
                        }
                    }
                }
            }
        }
        for (List<KeyPlacement> keys : Arrays.asList(KeyboardLayoutGeometry.standard(150, 40),
                KeyboardLayoutGeometry.numpad(150, 40), KeyboardLayoutGeometry.auxiliary(150, 40))) {
            for (KeyPlacement key : keys) {
                assertTrue(key.width() > 0 && key.height() > 0);
                assertTrue(key.x() >= 0 && key.x() + key.width() <= 150.01F);
                assertTrue(key.y() >= 0 && key.y() + key.height() <= 40.01F);
            }
        }
    }

    @Test
    void bothBackgroundsCoverTheWholeViewportWithOpaquePixels() {
        for (InterfaceStyle style : InterfaceStyle.values()) {
            int width = 395;
            int height = 275;
            int[] pixels = new int[width * height];
            WizardScreenLayout layout = WizardScreenLayout.calculate(style, width, height, 90, 80, 54, 86, false);
            layout.drawBackground((left, top, right, bottom, color) -> {
                for (int y = top; y < bottom; y++) {
                    Arrays.fill(pixels, y * width + left, y * width + right, color);
                }
            });
            for (int pixel : pixels) {
                assertEquals(255, pixel >>> 24, style.name());
            }
        }
    }

    @Test
    void theTwoStylesHaveDistinctHeadersAndAStationarySwitch() {
        for (int width : new int[]{320, 400, 600, 1000}) {
            WizardScreenLayout classic = WizardScreenLayout.calculate(InterfaceStyle.CLASSIC, width, 300, 126, 88, 48, 80, false);
            WizardScreenLayout adaptive = WizardScreenLayout.calculate(InterfaceStyle.ADAPTIVE, width, 300, 126, 88, 48, 80, false);
            assertEquals(classic.styleButton().x(), adaptive.styleButton().x());
            assertEquals(classic.styleButton().y(), adaptive.styleButton().y());
            assertTrue(classic.searchBar().bottom() <= classic.bindingList().y());
            assertTrue(adaptive.searchBar().y() >= adaptive.bindingList().bottom());
            assertTrue(classic.mainLayoutButton().y() > classic.categorySelector().y());
            assertEquals(adaptive.mainLayoutButton().y(), adaptive.categorySelector().y());
            assertEquals(classic.categorySelector().x(), classic.mouseMinusButton().x());
            assertEquals(classic.categorySelector().right(), classic.mousePlusButton().right());
            if (width == 1000) {
                assertEquals(adaptive.categorySelector().y(), adaptive.mouseKey().y());
            } else if (width == 320) {
                assertTrue(adaptive.auxiliaryLayoutButton().y() > adaptive.mainLayoutButton().y());
                assertTrue(adaptive.mouseKey().y() > adaptive.auxiliaryLayoutButton().y());
                assertTrue(adaptive.resetButton().y() < adaptive.styleButton().y());
            }
        }
    }
}
