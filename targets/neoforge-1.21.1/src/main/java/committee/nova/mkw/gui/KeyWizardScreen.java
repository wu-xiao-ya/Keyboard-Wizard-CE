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
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public class KeyWizardScreen extends OptionsSubScreen {
    private static final int SEARCH_MAX_LENGTH = 256;
    private static final List<Component> HELP_TOOLTIP = List.of(
            Component.translatable("gui.keyboard_wizard_ce.help.title"),
            Component.translatable("gui.keyboard_wizard_ce.help.select"),
            Component.translatable("gui.keyboard_wizard_ce.help.middle_click"),
            Component.translatable("gui.keyboard_wizard_ce.help.colors"),
            Component.translatable("gui.keyboard_wizard_ce.help.search")
    );

    private final int[] mouseCodes = {
            GLFW.GLFW_MOUSE_BUTTON_1,
            GLFW.GLFW_MOUSE_BUTTON_2,
            GLFW.GLFW_MOUSE_BUTTON_3,
            GLFW.GLFW_MOUSE_BUTTON_4,
            GLFW.GLFW_MOUSE_BUTTON_5,
            GLFW.GLFW_MOUSE_BUTTON_6,
            GLFW.GLFW_MOUSE_BUTTON_7,
            GLFW.GLFW_MOUSE_BUTTON_8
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
    private Button helpButton;
    public static final String KEY_FILTER_PREFIX = "#key#";

    public KeyWizardScreen(Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable("screen.keyboard_wizard_ce.title"));
    }

    public static Button createControlsEntryButton(ControlsScreen controlsScreen) {
        return new ControlsEntryButton(controlsScreen);
    }

    public static void layoutControlsEntryButton(ControlsScreen controlsScreen) {
        for (GuiEventListener child : controlsScreen.children()) {
            if (child instanceof ControlsEntryButton entry) {
                entry.updateBounds(controlsScreen);
                return;
            }
        }
    }

    private static final class ControlsEntryButton extends ScreenToggleButton {
        private static final int MARGIN = 3;

        private ControlsEntryButton(ControlsScreen controlsScreen) {
            super(0, 0, 0, Component.translatable("screen.keyboard_wizard_ce.title"),
                    button -> Minecraft.getInstance().setScreen(new KeyWizardScreen(controlsScreen)));
            this.setTooltip(Tooltip.create(this.getMessage()));
            this.updateBounds(controlsScreen);
        }

        private void updateBounds(ControlsScreen controlsScreen) {
            double scale = Minecraft.getInstance().getWindow().getGuiScale();
            int size = Math.clamp((int) Math.round(36 - 2 * scale), 24, 34);
            int x = controlsScreen.width - size - MARGIN;
            int y = controlsScreen.height - size - MARGIN;
            if (this.getWidth() != size || this.getHeight() != size || this.getX() != x || this.getY() != y) {
                this.setRectangle(size, size, x, y);
            }
        }
    }

    @Override
    protected void init() {
        String search = this.searchBar == null ? "" : this.searchBar.getValue();
        String category = this.categorySelector == null ? null : this.categorySelector.getSelectedCategory();
        KeyMapping selected = this.bindingList == null ? null : this.bindingList.getSelectedKeyMapping();
        double scroll = this.bindingList == null ? 0 : this.bindingList.getScrollAmount();
        boolean expanded = this.categorySelector != null && this.categorySelector.extended;
        double categoryScroll = this.categorySelector == null ? 0 : this.categorySelector.getCategoryList().getScrollAmount();

        int maxBindingNameWidth = 0;
        if (this.minecraft == null) return;
        for (KeyMapping k : this.minecraft.options.keyMappings) {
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
        Button screenToggleButton = createScreenToggleButton(toggle.x(), toggle.y(),
                b -> this.minecraft.setScreen(new ControlsScreen(this.lastScreen, this.options)));
        screenToggleButton.setRectangle(toggle.width(), toggle.height(), toggle.x(), toggle.y());
        Rect help = this.screenLayout.helpButton();
        this.helpButton = button(help, Component.literal("?"), b -> {});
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
        });

        Button clearBinding = button(this.screenLayout.clearButton(), Component.translatable("gui.clear"), b -> this.clearBinding(this.getSelectedKeyMapping()));

        Button resetAll = button(this.screenLayout.resetAllButton(), Component.translatable("controls.resetAll"), b -> {
            final Screen current = this.minecraft.screen;
            this.minecraft.setScreen(new ResetAllConfirmScreen(confirm -> {
                if (confirm) {
                    for (KeyMapping k : this.options.keyMappings) KeyBindingUtil.resetToDefault(k);
                    KeyBindingUtil.refreshMappings();
                }
                this.minecraft.setScreen(current);
            }));
        });

        this.addRenderableWidget(this.bindingList);
        this.addRenderableWidget(this.keyboard);
        this.addRenderableWidget(this.categorySelector);
        this.addRenderableWidget(this.categorySelector.getCategoryList());
        this.addRenderableWidget(this.mainLayoutButton);
        this.addRenderableWidget(this.numpadLayoutButton);
        this.addRenderableWidget(this.auxiliaryLayoutButton);
        this.addRenderableWidget(this.helpButton);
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
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.screenLayout.drawBackground(graphics::fill);
        List<Component> buttonTooltip = List.of();
        for (Renderable renderable : this.renderables) {
            if (renderable == this.categorySelector.getCategoryList()) continue;
            renderable.render(graphics, mouseX, mouseY, partialTick);
            if (renderable instanceof Button button && button.isHovered()
                    && this.font.width(button.getMessage()) > PixelWidgets.labelWidth(button.getWidth())) {
                buttonTooltip = List.of(button.getMessage());
            }
        }
        this.categorySelector.getCategoryList().render(graphics, mouseX, mouseY, partialTick);
        List<Component> tooltip = this.categorySelector.tooltipLines();
        if (!this.getCategorySelectorExtended() && tooltip.isEmpty()) {
            if (this.helpButton.isHoveredOrFocused()) {
                tooltip = HELP_TOOLTIP;
            } else if (!buttonTooltip.isEmpty()) {
                tooltip = buttonTooltip;
            } else {
                tooltip = this.mouseButton.tooltipLines();
                if (tooltip.isEmpty()) tooltip = this.keyboard.tooltipLines();
                if (tooltip.isEmpty()) tooltip = this.bindingList.tooltipLines();
            }
        }
        PixelWidgets.renderTooltip(graphics, this.font, tooltip, mouseX, mouseY);
    }

    @Override
    protected void addOptions() {
    }

    public static Button createScreenToggleButton(int x, int y, Button.OnPress onPress) {
        return new ScreenToggleButton(x, y, 20, Component.translatable("options.controls"), onPress);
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
                mouseCodes[this.mouseCodeIndex], InputConstants.Type.MOUSE);
    }

    private void cycleMouseButton(int direction) {
        this.mouseCodeIndex = Math.floorMod(this.mouseCodeIndex + direction, mouseCodes.length);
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

    @Nullable
    public KeyMapping getSelectedKeyMapping() {
        return this.bindingList.getSelectedKeyMapping();
    }

    void clearBinding(@Nullable KeyMapping binding) {
        if (binding == null) return;
        KeyBindingUtil.setModifierAndKey(binding, KeyModifier.NONE, InputConstants.UNKNOWN);
        KeyBindingUtil.refreshMappings();
        this.bindingList.refreshAfterClear();
        this.keyboard.tick();
        this.mouseButton.tick();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && this.getCategorySelectorExtended()) {
            return this.categorySelector.mouseClicked(mouseX, mouseY, button);
        }
        return super.mouseClicked(mouseX, mouseY, button);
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
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            PixelKeyboardStyle.drawKeycap(graphics::fill, this.getX(), this.getY(), this.getWidth(), this.getHeight(),
                    KeyState.UNASSIGNED, this.isHoveredOrFocused());
            PixelKeyboardStyle.drawKeyboardIcon(graphics::fill, this.getX(), this.getY(),
                    this.getWidth(), this.getHeight());
        }
    }
}
