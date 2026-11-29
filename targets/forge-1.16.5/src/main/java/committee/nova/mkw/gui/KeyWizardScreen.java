package committee.nova.mkw.gui;

import com.mojang.blaze3d.matrix.MatrixStack;

import committee.nova.mkw.core.layout.InterfaceStyle;
import committee.nova.mkw.core.layout.WizardScreenLayout;
import committee.nova.mkw.core.layout.WizardScreenLayout.Rect;
import net.minecraftforge.fml.loading.FMLPaths;
import committee.nova.mkw.util.KeyBindingUtil;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.IGuiEventListener;
import net.minecraft.client.gui.screen.ControlsScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.SettingsScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.Widget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.util.InputMappings;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.client.settings.KeyModifier;

import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.List;

public class KeyWizardScreen extends SettingsScreen {
    private static final List<ITextComponent> HELP_TOOLTIP =
            Arrays.asList(
                    new TranslationTextComponent("gui.keyboard_wizard_ce.help.title"),
                    new TranslationTextComponent("gui.keyboard_wizard_ce.help.select"),
                    new TranslationTextComponent("gui.keyboard_wizard_ce.help.middle_click"),
                    new TranslationTextComponent("gui.keyboard_wizard_ce.help.colors"),
                    new TranslationTextComponent("gui.keyboard_wizard_ce.help.search"));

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
    private TextFieldWidget searchBar;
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
                new TranslationTextComponent("screen.keyboard_wizard_ce.title"));
    }

    @Override
    protected void init() {
        String previousSearch = this.searchBar == null ? "" : this.searchBar.getValue();
        CategorySelectorWidget previousCategory = this.categorySelector;
        KeyBindingListWidget previousList = this.bindingList;

        int maxBindingNameWidth = 0;
        if (this.minecraft == null) return;
        for (KeyBinding binding : KeyBindingUtil.getVisibleBindings()) {
            int w = this.font.width(new TranslationTextComponent(binding.getName()));
            if (w > maxBindingNameWidth) {
                maxBindingNameWidth = w;
            }
        }

        int maxCategoryWidth = 0;
        for (String category : KeyBindingUtil.getCategoriesWithDynamics()) {
            int w = this.font.width(new TranslationTextComponent(category));
            if (w > maxCategoryWidth) {
                maxCategoryWidth = w;
            }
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
                createScreenToggleButton(
                        layout.screenToggleButton().x(), layout.screenToggleButton().y(),
                        button ->
                                this.minecraft.setScreen(
                                        new ControlsScreen(this.lastScreen, this.options)));
        this.helpButton =
                new PixelWidgets.PixelButton(
                        layout.helpButton().x(), layout.helpButton().y(),
                        layout.helpButton().width(), layout.helpButton().height(),
                        new StringTextComponent("?"),
                        button -> {});
        Rect styleBounds = layout.styleButton();
        Button styleButton = new PixelWidgets.PixelButton(styleBounds.x(), styleBounds.y(), styleBounds.width(),
                styleBounds.height(), new TranslationTextComponent(style.translationKey()), b -> {
                    style = style.next();
                    style.save(FMLPaths.CONFIGDIR.get());
                    rebuildRequested = true;
                });
        Rect search = layout.searchBar();
        this.searchBar =
                new PixelWidgets.PixelSearch(
                        this.font, search.x() + 3, search.y() + 3, search.width() - 6, search.height() - 6,
                        StringTextComponent.EMPTY);
        this.searchBar.setMaxLength(256);
        this.searchBar.setValue(previousSearch);
        if (previousList != null) this.bindingList.restoreFrom(previousList);
        this.mouseButton = createMouseButton();
        Rect plus = layout.mousePlusButton();
        this.mousePlus = new PixelWidgets.PixelButton(plus.x(), plus.y(), plus.width(), plus.height(),
                new StringTextComponent("+"), b -> cycleMouse(1));
        Rect minus = layout.mouseMinusButton();
        this.mouseMinus = new PixelWidgets.PixelButton(minus.x(), minus.y(), minus.width(), minus.height(),
                new StringTextComponent("-"), b -> cycleMouse(-1));
        this.resetBinding =
                new PixelWidgets.PixelButton(
                        layout.resetButton().x(), layout.resetButton().y(),
                        layout.resetButton().width(), layout.resetButton().height(),
                        new TranslationTextComponent("controls.reset"),
                        button -> {
                            KeyBinding selectedBinding = this.getSelectedKeyMapping();
                            if (selectedBinding == null) return;
                            KeyBindingUtil.resetToDefault(selectedBinding);
                            KeyBindingUtil.refreshMappings();
                        });
        this.clearBinding =
                new PixelWidgets.PixelButton(
                        layout.clearButton().x(), layout.clearButton().y(),
                        layout.clearButton().width(), layout.clearButton().height(),
                        new TranslationTextComponent("gui.clear"),
                        button -> {
                            KeyBinding selectedBinding = this.getSelectedKeyMapping();
                            if (selectedBinding == null) return;
                            KeyBindingUtil.setModifierAndKey(
                                    selectedBinding, KeyModifier.NONE, InputMappings.UNKNOWN);
                            KeyBindingUtil.refreshMappings();
                        });
        this.resetAll =
                new PixelWidgets.PixelButton(
                        layout.resetAllButton().x(), layout.resetAllButton().y(),
                        layout.resetAllButton().width(), layout.resetAllButton().height(),
                        new TranslationTextComponent("controls.resetAll"),
                        button -> {
                            final Screen current = this.minecraft.screen;
                            this.minecraft.setScreen(
                                    new ResetAllConfirmScreen(
                                            confirmed -> {
                                                if (confirmed) {
                                                    for (KeyBinding binding :
                                                            KeyBindingUtil.getVisibleBindings()) {
                                                        KeyBindingUtil.resetToDefault(binding);
                                                    }
                                                    KeyBindingUtil.refreshMappings();
                                                }
                                                this.minecraft.setScreen(current);
                                            }));
                        });

        this.addWidget(this.bindingList);
        this.addButton(this.keyboard);
        this.addButton(this.categorySelector);
        this.addWidget(this.categorySelector.getCategoryList());
        this.addButton(this.mainLayoutButton);
        this.addButton(this.numpadLayoutButton);
        this.addButton(this.auxiliaryLayoutButton);
        this.addButton(this.screenToggleButton);
        this.addButton(this.helpButton);
        this.addButton(styleButton);
        this.addButton(this.searchBar);
        this.addButton(this.mouseButton);
        this.addButton(this.mousePlus);
        this.addButton(this.mouseMinus);
        this.addButton(this.resetBinding);
        this.addButton(this.clearBinding);
        this.addButton(this.resetAll);
    }

    @Override
    public void render(MatrixStack matrixStack, int mouseX, int mouseY, float partialTicks) {
        layout.drawBackground(PixelWidgets.painter(matrixStack));
        if (this.bindingList != null) {
            this.bindingList.render(matrixStack, mouseX, mouseY, partialTicks);
        }
        super.render(matrixStack, mouseX, mouseY, partialTicks);
        this.categorySelector.renderDropdown(matrixStack, mouseX, mouseY, partialTicks);
        if (this.helpButton != null && this.helpButton.isHovered()) {
            this.renderComponentTooltip(matrixStack, HELP_TOOLTIP, mouseX, mouseY);
        }
    }

    @Override
    public void tick() {
        if (rebuildRequested) {
            rebuildRequested = false;
            this.resize(this.minecraft, this.width, this.height);
        }
        for (IGuiEventListener listener : this.children()) {
            if (listener instanceof TickableElement) {
                ((TickableElement) listener).tick();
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
                bounds.width(), bounds.height(), mouseCodes[mouseCodeIndex], InputMappings.Type.MOUSE);
    }

    private void cycleMouse(int step) {
        mouseCodeIndex = Math.floorMod(mouseCodeIndex + step, mouseCodes.length);
        this.removeChild(this.mouseButton);
        this.mouseButton = createMouseButton();
        this.addButton(this.mouseButton);
    }

    private void setKeyboardLayout(KeyboardLayout layout) {
        if (this.keyboardLayout == layout) return;
        this.keyboardLayout = layout;
        removeChild(this.keyboard);
        this.keyboard = createKeyboard();
        this.addButton(this.keyboard);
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

    public KeyBinding getSelectedKeyMapping() {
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

    public void setSearchText(String text) {
        this.searchBar.setMaxLength(256);
        this.searchBar.setValue(text);
    }

    public void setSearchTextForKey(InputMappings.Input key) {
        ITextComponent keyName = key.getDisplayName();
        String searchKey = I18n.get(keyName.getString());
        if (searchKey.equals(keyName.getString())) {
            searchKey = keyName.getString();
        }
        this.setSearchText(KEY_FILTER_PREFIX + "<" + searchKey + ">");
    }

    private void removeChild(Widget widget) {
        this.buttons.remove(widget);
        this.children.remove(widget);
    }

    public static Button createScreenToggleButton(int x, int y, Button.IPressable press) {
        return new PixelWidgets.IconButton(
                x, y, new TranslationTextComponent("options.controls"), press);
    }
}
