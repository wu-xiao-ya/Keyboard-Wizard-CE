package committee.nova.mkw.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;

import committee.nova.mkw.core.layout.InterfaceStyle;
import committee.nova.mkw.core.layout.WizardScreenLayout;
import committee.nova.mkw.core.layout.WizardScreenLayout.Rect;
import net.minecraftforge.fml.loading.FMLPaths;
import committee.nova.mkw.util.KeyBindingUtil;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.OptionsSubScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.controls.ControlsScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraftforge.client.settings.KeyModifier;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public class KeyWizardScreen extends OptionsSubScreen {
    private static final List<Component> HELP_TOOLTIP =
            List.of(
                    new TranslatableComponent("gui.keyboard_wizard_ce.help.title"),
                    new TranslatableComponent("gui.keyboard_wizard_ce.help.select"),
                    new TranslatableComponent("gui.keyboard_wizard_ce.help.middle_click"),
                    new TranslatableComponent("gui.keyboard_wizard_ce.help.colors"),
                    new TranslatableComponent("gui.keyboard_wizard_ce.help.search"));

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
    private Button mousePlus;
    private Button mouseMinus;
    private KeyBindingListWidget bindingList;
    private CategorySelectorWidget categorySelector;
    private Button screenToggleButton;
    private Button helpButton;
    private EditBox searchBar;
    private Button resetBinding;
    private Button resetAll;
    private Button clearBinding;
    private Button mainLayoutButton;
    private Button numpadLayoutButton;
    private Button auxiliaryLayoutButton;
    private KeyboardLayout keyboardLayout = KeyboardLayout.MAIN;
    private InterfaceStyle style = InterfaceStyle.load(FMLPaths.CONFIGDIR.get());
    private WizardScreenLayout layout;
    private boolean rebuildRequested;
    public static final String KEY_FILTER_PREFIX = "#key#";

    @SuppressWarnings("resource")
    public KeyWizardScreen(Screen parent) {
        super(
                parent,
                Minecraft.getInstance().options,
                new TranslatableComponent("screen.keyboard_wizard_ce.title"));
    }

    @Override
    protected void init() {
        String previousSearch = this.searchBar == null ? "" : this.searchBar.getValue();
        CategorySelectorWidget previousCategory = this.categorySelector;
        KeyBindingListWidget previousList = this.bindingList;

        int maxBindingNameWidth = 0;
        if (this.minecraft == null) return;
        for (KeyMapping k : KeyBindingUtil.getVisibleBindings()) {
            int w = this.font.width(new TranslatableComponent(k.getName()));
            if (w > maxBindingNameWidth) maxBindingNameWidth = w;
        }

        int maxCategoryWidth = 0;
        for (String s : KeyBindingUtil.getCategoriesWithDynamics()) {
            int w = this.font.width(new TranslatableComponent(s));
            if (w > maxCategoryWidth) maxCategoryWidth = w;
        }

        int maxTabWidth = 0;
        for (KeyboardLayout page : KeyboardLayout.values()) {
            maxTabWidth = Math.max(maxTabWidth, this.font.width(page.getDisplayName()));
        }
        int maxStyleWidth = 0;
        for (InterfaceStyle choice : InterfaceStyle.values()) {
            maxStyleWidth = Math.max(maxStyleWidth, this.font.width(I18n.get(choice.translationKey())));
        }
        this.layout = WizardScreenLayout.calculate(style, width, height, maxBindingNameWidth,
                maxCategoryWidth, maxTabWidth, maxStyleWidth, false);
        Rect list = layout.bindingList();
        this.bindingList = new KeyBindingListWidget(this, list.y(), list.x(), list.width(),
                list.height(), this.font.lineHeight * 3 + 10);
        this.keyboard = createKeyboard();
        Rect category = layout.categorySelector();
        this.categorySelector = new CategorySelectorWidget(this, category.x(), category.y(),
                category.width(), category.height());
        if (previousCategory != null) this.categorySelector.restoreFrom(previousCategory);
        this.mainLayoutButton = createLayoutButton(KeyboardLayout.MAIN, layout.mainLayoutButton());
        this.numpadLayoutButton = createLayoutButton(KeyboardLayout.NUMPAD, layout.numpadLayoutButton());
        this.auxiliaryLayoutButton = createLayoutButton(KeyboardLayout.AUXILIARY, layout.auxiliaryLayoutButton());
        updateLayoutButtons();
        this.screenToggleButton =
                new PixelWidgets.IconButton(
                        layout.screenToggleButton().x(), layout.screenToggleButton().y(),
                        new TranslatableComponent("options.controls"),
                        (btn) ->
                                this.minecraft.setScreen(
                                        new ControlsScreen(this.lastScreen, this.options)));
        this.helpButton =
                new PixelWidgets.PixelButton(
                        layout.helpButton().x(), layout.helpButton().y(),
                        layout.helpButton().width(), layout.helpButton().height(), new TextComponent("?"), b -> {});
        Rect styleBounds = layout.styleButton();
        Button styleButton = new PixelWidgets.PixelButton(styleBounds.x(), styleBounds.y(), styleBounds.width(),
                styleBounds.height(), new TranslatableComponent(style.translationKey()), b -> {
                    style = style.next();
                    style.save(FMLPaths.CONFIGDIR.get());
                    rebuildRequested = true;
                });
        Rect search = layout.searchBar();
        this.searchBar =
                new PixelWidgets.PixelSearch(
                        this.font, search.x() + 3, search.y() + 3, search.width() - 6, search.height() - 6, TextComponent.EMPTY);
        this.searchBar.setMaxLength(256);
        this.searchBar.setValue(previousSearch);
        if (previousList != null) this.bindingList.restoreFrom(previousList);
        this.mouseButton = createMouseButton();
        Rect plus = layout.mousePlusButton();
        this.mousePlus = new PixelWidgets.PixelButton(plus.x(), plus.y(), plus.width(), plus.height(),
                new TextComponent("+"), b -> cycleMouse(1));
        Rect minus = layout.mouseMinusButton();
        this.mouseMinus = new PixelWidgets.PixelButton(minus.x(), minus.y(), minus.width(), minus.height(),
                new TextComponent("-"), b -> cycleMouse(-1));
        this.resetBinding =
                new PixelWidgets.PixelButton(
                        layout.resetButton().x(), layout.resetButton().y(),
                        layout.resetButton().width(), layout.resetButton().height(),
                        new TranslatableComponent("controls.reset"),
                        b -> {
                            KeyMapping selectedBinding = this.getSelectedKeyMapping();
                            if (selectedBinding == null) return;
                            KeyBindingUtil.resetToDefault(selectedBinding);
                            KeyBindingUtil.refreshMappings();
                        });
        this.clearBinding =
                new PixelWidgets.PixelButton(
                        layout.clearButton().x(), layout.clearButton().y(),
                        layout.clearButton().width(), layout.clearButton().height(),
                        new TranslatableComponent("gui.clear"),
                        b -> {
                            KeyMapping selectedBinding = this.getSelectedKeyMapping();
                            if (selectedBinding == null) return;
                            KeyBindingUtil.setModifierAndKey(
                                    selectedBinding, KeyModifier.NONE, InputConstants.UNKNOWN);
                            KeyBindingUtil.refreshMappings();
                        });
        this.resetAll =
                new PixelWidgets.PixelButton(
                        layout.resetAllButton().x(), layout.resetAllButton().y(),
                        layout.resetAllButton().width(), layout.resetAllButton().height(),
                        new TranslatableComponent("controls.resetAll"),
                        b -> {
                            final Screen current = minecraft.screen;
                            minecraft.setScreen(
                                    new ResetAllConfirmScreen(
                                            y -> {
                                                if (y) {
                                                    for (KeyMapping binding :
                                                            KeyBindingUtil.getVisibleBindings()) {
                                                        KeyBindingUtil.resetToDefault(binding);
                                                    }
                                                    KeyBindingUtil.refreshMappings();
                                                }
                                                minecraft.setScreen(current);
                                            }));
                        });
        this.addRenderableWidget(this.bindingList);
        this.addRenderableWidget(this.keyboard);
        this.addRenderableWidget(this.categorySelector);
        this.addWidget(this.categorySelector.getCategoryList());
        this.addRenderableWidget(this.mainLayoutButton);
        this.addRenderableWidget(this.numpadLayoutButton);
        this.addRenderableWidget(this.auxiliaryLayoutButton);
        this.addRenderableWidget(this.screenToggleButton);
        this.addRenderableWidget(this.helpButton);
        this.addRenderableWidget(styleButton);
        this.addRenderableWidget(this.searchBar);
        this.addRenderableWidget(this.mouseButton);
        this.addRenderableWidget(this.mousePlus);
        this.addRenderableWidget(this.mouseMinus);
        this.addRenderableWidget(this.resetBinding);
        this.addRenderableWidget(this.clearBinding);
        this.addRenderableWidget(this.resetAll);
    }

    @Override
    public void render(PoseStack poseStack, int mouseX, int mouseY, float delta) {
        layout.drawBackground(PixelWidgets.painter(poseStack));
        super.render(poseStack, mouseX, mouseY, delta);
        this.categorySelector.renderDropdown(poseStack, mouseX, mouseY, delta);
        if (this.helpButton != null && this.helpButton.isHoveredOrFocused()) {
            this.renderComponentTooltip(poseStack, HELP_TOOLTIP, mouseX, mouseY);
        }
    }

    @Override
    public void tick() {
        if (rebuildRequested) {
            rebuildRequested = false;
            this.resize(this.minecraft, this.width, this.height);
        }
        for (GuiEventListener e : this.children()) {
            if (e instanceof TickableElement) {
                ((TickableElement) e).tick();
            }
        }
    }

    private Button createLayoutButton(KeyboardLayout page, Rect bounds) {
        return new PixelWidgets.PixelButton(bounds.x(), bounds.y(), bounds.width(), bounds.height(),
                page.getDisplayName(), b -> setKeyboardLayout(page));
    }

    private KeyboardWidget createKeyboard() {
        Rect bounds = layout.keyboard();
        return KeyboardWidgetBuilder.keyboard(this, keyboardLayout, bounds.x(), bounds.y(),
                bounds.width(), bounds.height());
    }

    private KeyboardWidget createMouseButton() {
        Rect bounds = layout.mouseKey();
        return KeyboardWidgetBuilder.singleKeyKeyboard(this, bounds.x(), bounds.y(),
                bounds.width(), bounds.height(), mouseCodes[mouseCodeIndex], InputConstants.Type.MOUSE);
    }

    private void cycleMouse(int step) {
        mouseCodeIndex = Math.floorMod(mouseCodeIndex + step, mouseCodes.length);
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
        if (this.mainLayoutButton != null)
            this.mainLayoutButton.active = this.keyboardLayout != KeyboardLayout.MAIN;
        if (this.numpadLayoutButton != null)
            this.numpadLayoutButton.active = this.keyboardLayout != KeyboardLayout.NUMPAD;
        if (this.auxiliaryLayoutButton != null)
            this.auxiliaryLayoutButton.active = this.keyboardLayout != KeyboardLayout.AUXILIARY;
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
        this.searchBar.setMaxLength(256);
        this.searchBar.setValue(s);
    }

    public void setSearchTextForKey(InputConstants.Key key) {
        Component keyName = key.getDisplayName();
        String searchKey;
        if (keyName instanceof TranslatableComponent translatable) {
            searchKey = I18n.get(translatable.getKey());
        } else {
            searchKey = keyName.getString();
        }
        this.setSearchText(KEY_FILTER_PREFIX + "<" + searchKey + ">");
    }

    public static Button createScreenToggleButton(int x, int y, Button.OnPress press) {
        return new PixelWidgets.IconButton(
                x, y, new TranslatableComponent("options.controls"), press);
    }
}
