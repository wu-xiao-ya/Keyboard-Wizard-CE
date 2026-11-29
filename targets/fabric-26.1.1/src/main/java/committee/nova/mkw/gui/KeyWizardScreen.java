package committee.nova.mkw.gui;

import com.mojang.blaze3d.platform.InputConstants;
import committee.nova.mkw.core.gui.PixelKeyboardStyle;
import committee.nova.mkw.core.gui.PixelKeyboardStyle.KeyState;
import committee.nova.mkw.core.layout.InterfaceStyle;
import committee.nova.mkw.core.layout.WizardScreenLayout;
import committee.nova.mkw.core.layout.WizardScreenLayout.Rect;
import committee.nova.mkw.keybinding.KeyModifier;
import committee.nova.mkw.util.KeyBindingUtil;
import committee.nova.mkw.util.MinecraftCompat;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.List;
import org.lwjgl.glfw.GLFW;

public class KeyWizardScreen extends OptionsSubScreen {
    private static final int SEARCH_MAX_LENGTH = 256;
    private static final int TOGGLE_MARGIN = 3;
    private static final List<Component> HELP_TOOLTIP = List.of(
            Component.translatable("gui.keyboard_wizard_ce.help.title"),
            Component.translatable("gui.keyboard_wizard_ce.help.select"),
            Component.translatable("gui.keyboard_wizard_ce.help.middle_click"),
            Component.translatable("gui.keyboard_wizard_ce.help.colors"),
            Component.translatable("gui.keyboard_wizard_ce.help.search")
    );

    private final int[] mouseCodes = {
            GLFW.GLFW_MOUSE_BUTTON_1, GLFW.GLFW_MOUSE_BUTTON_2, GLFW.GLFW_MOUSE_BUTTON_3,
            GLFW.GLFW_MOUSE_BUTTON_4, GLFW.GLFW_MOUSE_BUTTON_5, GLFW.GLFW_MOUSE_BUTTON_6,
            GLFW.GLFW_MOUSE_BUTTON_7, GLFW.GLFW_MOUSE_BUTTON_8
    };
    private int mouseCodeIndex = 0;

    private InterfaceStyle style = InterfaceStyle.load(FabricLoader.getInstance().getConfigDir());
    private WizardScreenLayout layout;
    private KeyboardWidget keyboard;
    private KeyboardWidget mouseButton;
    private KeyBindingListWidget bindingList;
    private CategorySelectorWidget categorySelector;
    private EditBox searchBar;
    private KeyboardLayout keyboardLayout = KeyboardLayout.MAIN;
    private float keyboardAnchorX;
    private float keyboardAnchorY;
    private float keyboardWidth;
    private float keyboardHeight;
    private Button mainLayoutButton;
    private Button numpadLayoutButton;
    private Button auxiliaryLayoutButton;
    public static final String KEY_FILTER_PREFIX = "#key#";

    public KeyWizardScreen(Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable("screen.keyboard_wizard_ce.title"));
    }

    @Override
    protected void init() {
        int maxBindingNameWidth = 0;
        if (this.minecraft == null) return;
        for (KeyMapping k : this.minecraft.options.keyMappings) {
            int w = this.font.width(Component.translatable(k.getName()));
            if (w > maxBindingNameWidth) maxBindingNameWidth = w;
        }

        int maxCategoryWidth = 0;
        for (String s : KeyBindingUtil.getCategories()) {
            int w = this.font.width(Component.translatable(s));
            if (w > maxCategoryWidth) maxCategoryWidth = w;
        }

        KeyBindingListWidget previousBindings = this.bindingList;
        CategorySelectorWidget previousCategory = this.categorySelector;
        int tabWidth = Math.max(this.font.width(KeyboardLayout.MAIN.getDisplayName()), Math.max(
                this.font.width(KeyboardLayout.NUMPAD.getDisplayName()), this.font.width(KeyboardLayout.AUXILIARY.getDisplayName())));
        int styleWidth = Math.max(this.font.width(Component.translatable(InterfaceStyle.CLASSIC.translationKey())),
                this.font.width(Component.translatable(InterfaceStyle.ADAPTIVE.translationKey())));
        this.layout = WizardScreenLayout.calculate(this.style, this.width, this.height,
                maxBindingNameWidth, maxCategoryWidth, tabWidth, styleWidth, false);
        Rect bindings = layout.bindingList();
        this.bindingList = new KeyBindingListWidget(this, bindings.y(), bindings.x(), bindings.width(), bindings.height(),
                this.font.lineHeight * 3 + 10);
        Rect keyboardBounds = layout.keyboard();
        this.keyboardAnchorX = keyboardBounds.x();
        this.keyboardAnchorY = keyboardBounds.y();
        this.keyboardWidth = keyboardBounds.width();
        this.keyboardHeight = keyboardBounds.height();
        this.keyboard = KeyboardWidgetBuilder.keyboard(this, this.keyboardLayout, this.keyboardAnchorX, this.keyboardAnchorY, this.keyboardWidth, this.keyboardHeight);

        Rect category = layout.categorySelector();
        this.categorySelector = new CategorySelectorWidget(this, category.x(), category.y(), category.width(), category.height());
        this.mainLayoutButton = createLayoutButton(KeyboardLayout.MAIN, layout.mainLayoutButton());
        this.numpadLayoutButton = createLayoutButton(KeyboardLayout.NUMPAD, layout.numpadLayoutButton());
        this.auxiliaryLayoutButton = createLayoutButton(KeyboardLayout.AUXILIARY, layout.auxiliaryLayoutButton());
        updateLayoutButtons();

        Rect toggle = layout.screenToggleButton();
        Button screenToggleButton = new ScreenToggleButton(toggle.x(), toggle.y(), toggle.width(),
                Component.translatable("options.controls"),
                btn -> MinecraftCompat.setScreen(this.minecraft, new ControlsScreen(this.lastScreen, this.options)));
        Rect help = layout.helpButton();
        Button helpButton = new HelpButton(help.x(), help.y());
        Rect search = layout.searchBar();
        if (this.searchBar == null) {
            this.searchBar = PixelWidgets.searchBox(this.font, search.x(), search.y(), search.width(),
                    Component.translatable("gui.keyboard_wizard_ce.search"));
            this.searchBar.setMaxLength(SEARCH_MAX_LENGTH);
        } else {
            this.searchBar.setX(search.x() + 4);
            this.searchBar.setY(search.y() + 4);
            this.searchBar.setWidth(Math.max(1, search.width() - 8));
        }
        Rect mouse = layout.mouseKey();
        this.mouseButton = KeyboardWidgetBuilder.singleKeyKeyboard(this, mouse.x(), mouse.y(), mouse.width(), mouse.height(), mouseCodes[mouseCodeIndex], InputConstants.Type.MOUSE);

        Rect mousePlusBounds = layout.mousePlusButton();
        Button mousePlus = PixelWidgets.button(mousePlusBounds.x(), mousePlusBounds.y(), mousePlusBounds.width(), mousePlusBounds.height(), Component.literal("+"), b -> {
            this.mouseCodeIndex++;
            if (this.mouseCodeIndex >= this.mouseCodes.length) this.mouseCodeIndex = 0;
            this.removeWidget(this.mouseButton);
            this.mouseButton = KeyboardWidgetBuilder.singleKeyKeyboard(this, mouse.x(), mouse.y(), mouse.width(), mouse.height(), mouseCodes[mouseCodeIndex], InputConstants.Type.MOUSE);
            this.addRenderableWidget(this.mouseButton);
        });

        Rect mouseMinusBounds = layout.mouseMinusButton();
        Button mouseMinus = PixelWidgets.button(mouseMinusBounds.x(), mouseMinusBounds.y(), mouseMinusBounds.width(), mouseMinusBounds.height(), Component.literal("-"), b -> {
            this.mouseCodeIndex--;
            if (this.mouseCodeIndex < 0) this.mouseCodeIndex = this.mouseCodes.length - 1;
            this.removeWidget(this.mouseButton);
            this.mouseButton = KeyboardWidgetBuilder.singleKeyKeyboard(this, mouse.x(), mouse.y(), mouse.width(), mouse.height(), mouseCodes[mouseCodeIndex], InputConstants.Type.MOUSE);
            this.addRenderableWidget(this.mouseButton);
        });

        Rect resetBindingBounds = layout.resetButton();
        Button resetBinding = PixelWidgets.button(resetBindingBounds.x(), resetBindingBounds.y(), resetBindingBounds.width(), resetBindingBounds.height(), Component.translatable("controls.reset"), b -> {
            KeyMapping selectedBinding = this.getSelectedKeyMapping();
            if (selectedBinding == null) return;
            KeyBindingUtil.resetToDefault(selectedBinding);
            KeyBindingUtil.refreshMappings();
            refreshBindingList();
        });

        Rect clearBindingBounds = layout.clearButton();
        Button clearBinding = PixelWidgets.button(clearBindingBounds.x(), clearBindingBounds.y(), clearBindingBounds.width(), clearBindingBounds.height(), Component.translatable("gui.clear"), b -> {
            KeyMapping selectedBinding = this.getSelectedKeyMapping();
            if (selectedBinding == null) return;
            KeyBindingUtil.setModifierAndKey(selectedBinding, KeyModifier.NONE, InputConstants.UNKNOWN);
            KeyBindingUtil.refreshMappings();
            refreshBindingList();
        });

        Rect resetAllBounds = layout.resetAllButton();
        Button resetAll = PixelWidgets.button(resetAllBounds.x(), resetAllBounds.y(), resetAllBounds.width(), resetAllBounds.height(), Component.translatable("controls.resetAll"), b -> {
            final Screen current = MinecraftCompat.getScreen(this.minecraft);
            MinecraftCompat.setScreen(this.minecraft, new ResetAllConfirmScreen(confirm -> {
                if (confirm) {
                    for (KeyMapping k : this.options.keyMappings) KeyBindingUtil.resetToDefault(k);
                    KeyBindingUtil.refreshMappings();
                    refreshBindingList();
                }
                MinecraftCompat.setScreen(this.minecraft, current);
            }));
        });

        if (previousBindings != null) {
            this.categorySelector.extended = previousCategory.extended;
            this.categorySelector.selectCategory(previousCategory.getSelectedCategory());
            this.bindingList.restoreFrom(previousBindings);
        }

        this.addRenderableWidget(this.bindingList);
        this.addRenderableWidget(this.keyboard);
        this.addRenderableWidget(this.categorySelector);
        this.addWidget(this.categorySelector.getCategoryList());
        this.addRenderableWidget(this.mainLayoutButton);
        this.addRenderableWidget(this.numpadLayoutButton);
        this.addRenderableWidget(this.auxiliaryLayoutButton);
        this.addRenderableWidget(helpButton);
        Rect styleBounds = layout.styleButton();
        this.addRenderableWidget(PixelWidgets.button(styleBounds.x(), styleBounds.y(), styleBounds.width(), styleBounds.height(),
                Component.translatable(this.style.translationKey()), button -> {
                    this.style = this.style.next();
                    this.style.save(FabricLoader.getInstance().getConfigDir());
                    this.rebuildWidgets();
                }));
        this.addRenderableWidget(screenToggleButton);
        this.addRenderableWidget(this.searchBar);
        this.addRenderableWidget(this.mouseButton);
        this.addRenderableWidget(mousePlus);
        this.addRenderableWidget(mouseMinus);
        this.addRenderableWidget(resetBinding);
        this.addRenderableWidget(clearBinding);
        this.addRenderableWidget(resetAll);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.layout.drawBackground(graphics::fill);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        // The dropdown overlays the keyboard even after the keyboard widget is replaced.
        if (this.getCategorySelectorExtended()) {
            graphics.nextStratum();
            this.categorySelector.getCategoryList().extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
        PixelWidgets.showTooltip(graphics, this.font, this.categorySelector.tooltipLines(), mouseX, mouseY);
    }

    @Override
    protected void addOptions() {
    }

    @Override
    protected void repositionElements() {
        this.rebuildWidgets();
    }

    public static Button createScreenToggleButton(int x, int y, Button.OnPress onPress) {
        return new ScreenToggleButton(x, y, 20,
                Component.translatable("screen.keyboard_wizard_ce.title"), onPress);
    }

    public static Button createControlsEntryButton(ControlsScreen controlsScreen, Button.OnPress onPress) {
        Button button = new ControlsEntryButton(onPress);
        updateControlsEntryBounds(button, controlsScreen);
        return button;
    }

    public static void layoutControlsEntryButton(ControlsScreen controlsScreen) {
        for (GuiEventListener child : controlsScreen.children()) {
            if (child instanceof ControlsEntryButton button) {
                updateControlsEntryBounds(button, controlsScreen);
                return;
            }
        }
    }

    private static void updateControlsEntryBounds(Button button, ControlsScreen screen) {
        double scale = Minecraft.getInstance().getWindow().getGuiScale();
        int size = Math.clamp((int) Math.round(36 - 2 * scale), 24, 34);
        button.setRectangle(size, size, screen.width - size - TOGGLE_MARGIN, screen.height - size - TOGGLE_MARGIN);
    }

    private Button createLayoutButton(KeyboardLayout layout, Rect bounds) {
        return PixelWidgets.button(bounds.x(), bounds.y(), bounds.width(), bounds.height(), layout.getDisplayName(), b -> setKeyboardLayout(layout));
    }

    private void setKeyboardLayout(KeyboardLayout layout) {
        if (this.keyboardLayout == layout) return;
        this.keyboardLayout = layout;
        this.removeWidget(this.keyboard);
        this.keyboard = KeyboardWidgetBuilder.keyboard(this, this.keyboardLayout, this.keyboardAnchorX, this.keyboardAnchorY, this.keyboardWidth, this.keyboardHeight);
        this.addRenderableWidget(this.keyboard);
        updateLayoutButtons();
    }

    private void updateLayoutButtons() {
        if (this.mainLayoutButton != null) this.mainLayoutButton.active = this.keyboardLayout != KeyboardLayout.MAIN;
        if (this.numpadLayoutButton != null) this.numpadLayoutButton.active = this.keyboardLayout != KeyboardLayout.NUMPAD;
        if (this.auxiliaryLayoutButton != null) this.auxiliaryLayoutButton.active = this.keyboardLayout != KeyboardLayout.AUXILIARY;
    }

    @Override
    public void tick() {
        for (GuiEventListener e : this.children()) {
            if (e instanceof TickableElement tickable) {
                tickable.tick();
            }
        }
    }

    public void refreshBindingList() {
        this.bindingList.refreshSelectedBinding();
    }

    @Nullable
    public KeyMapping getSelectedKeyMapping() {
        return this.bindingList.getSelectedKeyMapping();
    }

    public boolean getCategorySelectorExtended() {
        return this.categorySelector.extended;
    }

    public String getSelectedCategory() {
        return this.categorySelector.getSelectedCategory();
    }

    public String getFilterText() {
        return this.searchBar.getValue();
    }

    public void setSearchText(String s) {
        this.searchBar.setMaxLength(Math.max(SEARCH_MAX_LENGTH, s.length()));
        this.searchBar.setValue(s);
    }

    public void setSearchTextForKey(InputConstants.Key key) {
        this.setSearchText(KEY_FILTER_PREFIX + "<" + key.getDisplayName().getString() + ">");
    }

    private static class ScreenToggleButton extends Button {
        private ScreenToggleButton(int x, int y, int size, Component label, Button.OnPress onPress) {
            super(x, y, size, size, label, onPress, DEFAULT_NARRATION);
            this.setTooltip(Tooltip.create(label));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            PixelKeyboardStyle.drawKeycap(graphics::fill, this.getX(), this.getY(), this.getWidth(), this.getHeight(),
                    KeyState.UNASSIGNED, this.isHoveredOrFocused());
            PixelKeyboardStyle.drawKeyboardIcon(graphics::fill, this.getX(), this.getY(), this.getWidth(), this.getHeight());
        }
    }

    private static final class ControlsEntryButton extends ScreenToggleButton {
        private ControlsEntryButton(Button.OnPress onPress) {
            super(0, 0, 0, Component.translatable("screen.keyboard_wizard_ce.title"), onPress);
        }
    }

    private static class HelpButton extends Button {
        private HelpButton(int x, int y) {
            super(x, y, 20, 20, Component.literal("?"), button -> {}, DEFAULT_NARRATION);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            PixelWidgets.drawButton(graphics, this.getMessage(), this.getX(), this.getY(), this.getWidth(),
                    this.getHeight(), KeyState.UNASSIGNED, this.isHoveredOrFocused(), false);
            if (this.isHoveredOrFocused()) {
                PixelWidgets.showTooltip(graphics, Minecraft.getInstance().font, HELP_TOOLTIP, mouseX, mouseY);
            }
        }
    }
}
