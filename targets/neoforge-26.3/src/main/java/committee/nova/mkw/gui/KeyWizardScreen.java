package committee.nova.mkw.gui;

import com.mojang.blaze3d.platform.InputConstants;
import committee.nova.mkw.core.gui.PixelKeyboardStyle;
import committee.nova.mkw.core.gui.PixelKeyboardStyle.KeyState;
import committee.nova.mkw.core.layout.InterfaceStyle;
import committee.nova.mkw.core.layout.WizardScreenLayout;
import committee.nova.mkw.core.layout.WizardScreenLayout.Rect;
import committee.nova.mkw.util.KeyBindingUtil;
import net.neoforged.fml.loading.FMLPaths;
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
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.jspecify.annotations.Nullable;

import java.util.List;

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

    private static final int[] MOUSE_CODES = {
            InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOUSE_BUTTON_RIGHT, InputConstants.MOUSE_BUTTON_MIDDLE,
            InputConstants.MOUSE_BUTTON_4, InputConstants.MOUSE_BUTTON_5, InputConstants.MOUSE_BUTTON_6,
            InputConstants.MOUSE_BUTTON_7, InputConstants.MOUSE_BUTTON_8
    };
    private int mouseCodeIndex = 0;

    private KeyboardWidget keyboard;
    private KeyboardWidget mouseButton;
    private KeyBindingListWidget bindingList;
    private CategorySelectorWidget categorySelector;
    private EditBox searchBar;
    private KeyboardLayout keyboardLayout = KeyboardLayout.MAIN;
    private InterfaceStyle interfaceStyle = InterfaceStyle.load(FMLPaths.CONFIGDIR.get());
    private WizardScreenLayout screenLayout;
    private Button mainLayoutButton;
    private Button numpadLayoutButton;
    private Button auxiliaryLayoutButton;
    public static final String KEY_FILTER_PREFIX = "#key#";

    public KeyWizardScreen(Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable("screen.keyboard_wizard_ce.title"));
    }

    @Override
    protected void init() {
        String search = this.searchBar == null ? "" : this.searchBar.getValue();
        String category = this.categorySelector == null ? null : this.categorySelector.getSelectedCategory();
        KeyMapping selected = this.bindingList == null ? null : this.bindingList.getSelectedKeyMapping();
        double scroll = this.bindingList == null ? 0 : this.bindingList.scrollAmount();
        boolean expanded = this.categorySelector != null && this.categorySelector.extended;
        double categoryScroll = this.categorySelector == null ? 0 : this.categorySelector.getCategoryList().scrollAmount();

        int maxBindingNameWidth = 0;
        if (this.minecraft == null) return;
        for (KeyMapping k : KeyBindingUtil.getAllBindings()) {
            int w = this.font.width(Component.translatable(k.getName()));
            if (w > maxBindingNameWidth) maxBindingNameWidth = w;
        }

        int maxCategoryWidth = 0;
        for (String s : KeyBindingUtil.getCategoriesWithDynamics()) {
            int w = this.font.width(Component.translatable(s));
            if (w > maxCategoryWidth) maxCategoryWidth = w;
        }
        int maxTabWidth = 0;
        for (KeyboardLayout tab : KeyboardLayout.values()) {
            maxTabWidth = Math.max(maxTabWidth, this.font.width(tab.getDisplayName()));
        }
        int maxStyleWidth = 0;
        for (InterfaceStyle style : InterfaceStyle.values()) {
            maxStyleWidth = Math.max(maxStyleWidth, this.font.width(Component.translatable(style.translationKey())));
        }
        this.screenLayout = WizardScreenLayout.calculate(this.interfaceStyle, this.width, this.height,
                maxBindingNameWidth, maxCategoryWidth, maxTabWidth, maxStyleWidth, false);

        Rect list = this.screenLayout.bindingList();
        this.bindingList = new KeyBindingListWidget(this, list.y(), list.x(), list.width(), list.height(),
                this.font.lineHeight * 3 + 10);
        this.keyboard = createKeyboard();
        Rect selector = this.screenLayout.categorySelector();
        this.categorySelector = new CategorySelectorWidget(this, selector.x(), selector.y(), selector.width(), selector.height());
        this.mainLayoutButton = createLayoutButton(KeyboardLayout.MAIN, this.screenLayout.mainLayoutButton());
        this.numpadLayoutButton = createLayoutButton(KeyboardLayout.NUMPAD, this.screenLayout.numpadLayoutButton());
        this.auxiliaryLayoutButton = createLayoutButton(KeyboardLayout.AUXILIARY, this.screenLayout.auxiliaryLayoutButton());
        updateLayoutButtons();

        Rect toggle = this.screenLayout.screenToggleButton();
        Button screenToggleButton = new ScreenToggleButton(toggle.x(), toggle.y(), toggle.width(), Component.translatable("options.controls"),
                b -> this.minecraft.setScreenAndShow(new ControlsScreen(this.lastScreen, this.options)));
        screenToggleButton.setRectangle(toggle.width(), toggle.height(), toggle.x(), toggle.y());
        Rect help = this.screenLayout.helpButton();
        Button helpButton = new HelpButton(help.x(), help.y());
        helpButton.setRectangle(help.width(), help.height(), help.x(), help.y());
        Button styleButton = button(this.screenLayout.styleButton(), Component.translatable(this.interfaceStyle.translationKey()), b -> {
            this.interfaceStyle = this.interfaceStyle.next();
            this.interfaceStyle.save(FMLPaths.CONFIGDIR.get());
            this.rebuildWidgets();
        });
        Rect searchBounds = this.screenLayout.searchBar();
        this.searchBar = PixelWidgets.searchBox(this.font, searchBounds.x(), searchBounds.y(), searchBounds.width(),
                Component.translatable("gui.keyboard_wizard_ce.search"));
        this.setSearchText(search);
        this.mouseButton = createMouseButton();
        Button mousePlus = button(this.screenLayout.mousePlusButton(), Component.literal("+"), b -> cycleMouseButton(1));
        Button mouseMinus = button(this.screenLayout.mouseMinusButton(), Component.literal("-"), b -> cycleMouseButton(-1));

        Button resetBinding = button(this.screenLayout.resetButton(), Component.translatable("controls.reset"), b -> {
            KeyMapping selectedBinding = this.getSelectedKeyMapping();
            if (selectedBinding == null) return;
            KeyBindingUtil.resetToDefault(selectedBinding);
            KeyBindingUtil.refreshMappings();
            refreshBindingList();
        });

        Button clearBinding = button(this.screenLayout.clearButton(), Component.translatable("gui.clear"), b -> {
            KeyMapping selectedBinding = this.getSelectedKeyMapping();
            if (selectedBinding == null) return;
            KeyBindingUtil.setModifierAndKey(selectedBinding, KeyModifier.NONE, InputConstants.UNKNOWN);
            KeyBindingUtil.refreshMappings();
            refreshBindingList();
        });

        Button resetAll = button(this.screenLayout.resetAllButton(), Component.translatable("controls.resetAll"), b -> {
            final Screen current = this.minecraft.gui.screen();
            this.minecraft.setScreenAndShow(new ResetAllConfirmScreen(confirm -> {
                if (confirm) {
                    for (KeyMapping k : KeyBindingUtil.getAllBindings()) KeyBindingUtil.resetToDefault(k);
                    KeyBindingUtil.refreshMappings();
                    refreshBindingList();
                }
                this.minecraft.setScreenAndShow(current);
            }));
        });

        this.addRenderableWidget(this.bindingList);
        this.addRenderableWidget(this.keyboard);
        this.addRenderableWidget(this.categorySelector);
        this.addWidget(this.categorySelector.getCategoryList());
        this.addRenderableWidget(this.mainLayoutButton);
        this.addRenderableWidget(this.numpadLayoutButton);
        this.addRenderableWidget(this.auxiliaryLayoutButton);
        this.addRenderableWidget(helpButton);
        this.addRenderableWidget(screenToggleButton);
        this.addRenderableWidget(styleButton);
        this.addRenderableWidget(this.searchBar);
        this.addRenderableWidget(this.mouseButton);
        this.addRenderableWidget(mousePlus);
        this.addRenderableWidget(mouseMinus);
        this.addRenderableWidget(resetBinding);
        this.addRenderableWidget(clearBinding);
        this.addRenderableWidget(resetAll);

        if (category != null) {
            this.categorySelector.selectCategory(category);
            this.categorySelector.extended = expanded;
            this.categorySelector.tick();
            this.categorySelector.getCategoryList().setScrollAmount(categoryScroll);
            this.bindingList.restoreSelection(selected, scroll);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.screenLayout.drawBackground(graphics::fill);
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

    @Override
    protected void repositionElements() {
        this.rebuildWidgets();
    }

    private static Button button(Rect rect, Component label, Button.OnPress onPress) {
        return PixelWidgets.button(rect.x(), rect.y(), rect.width(), rect.height(), label, onPress);
    }

    private Button createLayoutButton(KeyboardLayout layout, Rect rect) {
        return button(rect, layout.getDisplayName(), b -> setKeyboardLayout(layout));
    }

    private KeyboardWidget createKeyboard() {
        Rect bounds = this.screenLayout.keyboard();
        return KeyboardWidgetBuilder.keyboard(this, this.keyboardLayout, bounds.x(), bounds.y(), bounds.width(), bounds.height());
    }

    private KeyboardWidget createMouseButton() {
        Rect bounds = this.screenLayout.mouseKey();
        return KeyboardWidgetBuilder.singleKeyKeyboard(this, bounds.x(), bounds.y(), bounds.width(), bounds.height(),
                MOUSE_CODES[this.mouseCodeIndex], InputConstants.Type.MOUSE);
    }

    private void cycleMouseButton(int direction) {
        this.mouseCodeIndex = Math.floorMod(this.mouseCodeIndex + direction, MOUSE_CODES.length);
        this.removeWidget(this.mouseButton);
        this.mouseButton = createMouseButton();
        this.addRenderableWidget(this.mouseButton);
    }

    private void setKeyboardLayout(KeyboardLayout layout) {
        if (this.keyboardLayout == layout) return;
        this.keyboardLayout = layout;
        this.removeWidget(this.keyboard);
        this.keyboard = createKeyboard();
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
