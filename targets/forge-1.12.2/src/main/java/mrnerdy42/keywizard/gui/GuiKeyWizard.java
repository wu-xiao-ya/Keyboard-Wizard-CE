package mrnerdy42.keywizard.gui;

import static org.lwjgl.input.Keyboard.*;

import committee.nova.mkw.core.binding.DynamicBindingCategories;
import committee.nova.mkw.core.gui.PixelKeyboardStyle;
import committee.nova.mkw.core.layout.InterfaceStyle;
import committee.nova.mkw.core.layout.WizardScreenLayout;
import committee.nova.mkw.core.layout.WizardScreenLayout.Rect;
import net.minecraftforge.fml.common.Loader;
import static org.lwjgl.input.Mouse.getButtonName;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.lwjgl.input.Mouse;

import mrnerdy42.keywizard.KeyWizardConfig;
import mrnerdy42.keywizard.util.KeybindUtils;
import mrnerdy42.keywizard.util.KeyboardFactory;
import mrnerdy42.keywizard.util.KeyboardLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.GuiYesNo;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.fml.client.config.GuiUtils;

public class GuiKeyWizard extends GuiScreen {

	public static final String KEY_FILTER_PREFIX = "#key#";
	private static final int RESET_ALL_DIALOG_ID = 0;

	public KeyboardLayout layout = KeyWizardConfig.layout;

	protected GuiKeyboard keyboard;

	private final GuiScreen parentScreen;

    private KeyboardLayout[] pages = {KeyWizardConfig.layout, KeyboardLayout.NUMPAD, KeyboardLayout.AUXILIARY};
    private int pageNum = 0;
	private int mouse = 0;
	private int maxMouse = KeyWizardConfig.maxMouseButtons - 1;
	private KeyBinding selectedKeybind;
	private KeyModifier activeModifier = KeyModifier.NONE;
	private String selectedCategory = "categories.all";
	private String searchText = "";
    private InterfaceStyle style = InterfaceStyle.load(Loader.instance().getConfigDir().toPath());
    private WizardScreenLayout screenLayout;
    private GuiButton buttonStyle;
    private boolean rebuildRequested;


	private GuiCategorySelector categoryList;
	private GuiTextField searchBar;
	private GuiBindingList bindingList;
	private GuiButton buttonLayoutMain;
	private GuiButton buttonLayoutNumpad;
	private GuiButton buttonLayoutAux;
	private GuiButton buttonReset;
	private GuiButton buttonClear;
	private GuiButton buttonResetAll;
	private GuiButton buttonToggle;
	private GuiButton buttonActiveModifier;
	private GuiButton buttonMouse;
	private GuiButton buttonMousePlus;
	private GuiButton buttonMouseMinus;
	private GuiButton buttonHelp;



	public GuiKeyWizard(Minecraft mcIn, GuiScreen parentScreen) {
		this.mc = mcIn;
		this.parentScreen = parentScreen;
	}

	@Override
	public void initGui() {

        this.buttonList.clear();
        GuiBindingList previousList = this.bindingList;
        GuiCategorySelector previousCategory = this.categoryList;
        if (this.searchBar != null) this.searchText = this.searchBar.getText();
        if (previousCategory != null) this.selectedCategory = previousCategory.getSelctedCategory();
        ArrayList<String> categories = DynamicBindingCategories.withLegacyDynamicCategories(KeybindUtils.getCategories());
        int bindingWidth = 0;
        for (KeyBinding binding : KeybindUtils.getVisibleBindings()) {
            bindingWidth = Math.max(bindingWidth, fontRenderer.getStringWidth(I18n.format(binding.getKeyDescription())));
        }
        int categoryWidth = 0;
        for (String category : categories) {
            categoryWidth = Math.max(categoryWidth, fontRenderer.getStringWidth(I18n.format(category)));
        }
        int tabWidth = Math.max(fontRenderer.getStringWidth(I18n.format("gui.layout.main")), Math.max(
                fontRenderer.getStringWidth(I18n.format("gui.layout.numpad")),
                fontRenderer.getStringWidth(I18n.format("gui.layout.auxiliary"))));
        int styleWidth = 0;
        for (InterfaceStyle choice : InterfaceStyle.values()) {
            styleWidth = Math.max(styleWidth, fontRenderer.getStringWidth(I18n.format(choice.translationKey())));
        }
        screenLayout = WizardScreenLayout.calculate(style, width, height, bindingWidth, categoryWidth,
                tabWidth, styleWidth, true);
        Rect list = screenLayout.bindingList();
        this.bindingList = new GuiBindingList(this, list.x(), list.bottom(), list.width(), list.height(),
                fontRenderer.FONT_HEIGHT * 3 + 12);
        Rect search = screenLayout.searchBar();
        this.searchBar = new GuiTextField(0, this.fontRenderer, search.x() + 4,
                search.y() + (search.height() - fontRenderer.FONT_HEIGHT) / 2, search.width() - 8, fontRenderer.FONT_HEIGHT);
        this.searchBar.setEnableBackgroundDrawing(false);
        this.searchBar.setTextColor(PixelKeyboardStyle.INK);
        this.searchBar.setText(this.searchText);
        this.searchBar.setFocused(true);
        this.searchBar.setCanLoseFocus(false);
        Rect category = screenLayout.categorySelector();
        this.categoryList = new GuiCategorySelector(this, category.x(), category.y(), category.width(), categories);
        if (previousCategory != null) this.categoryList.restoreFrom(previousCategory);
        this.selectedCategory = this.categoryList.getSelctedCategory();
        if (previousList != null) this.bindingList.restoreFrom(previousList);
        this.buttonLayoutMain = button(0, screenLayout.mainLayoutButton(), I18n.format("gui.layout.main"));
        this.buttonLayoutNumpad = button(0, screenLayout.numpadLayoutButton(), I18n.format("gui.layout.numpad"));
        this.buttonLayoutAux = button(0, screenLayout.auxiliaryLayoutButton(), I18n.format("gui.layout.auxiliary"));
        this.keyboard = createKeyboard();
        this.buttonReset = button(0, screenLayout.resetButton(), I18n.format("gui.resetBinding"));
        this.buttonClear = button(0, screenLayout.clearButton(), I18n.format("gui.clearBinding"));
        this.buttonResetAll = button(0, screenLayout.resetAllButton(), I18n.format("gui.resetAll"));
        this.buttonHelp = button(2, screenLayout.helpButton(), "?");
        this.buttonStyle = button(4, screenLayout.styleButton(), I18n.format(style.translationKey()));
        Rect toggle = screenLayout.screenToggleButton();
        this.buttonToggle = new TexturedToggleButton(3, toggle.x(), toggle.y(), "gui.done");
        this.buttonActiveModifier = button(1, screenLayout.modifierButton(),
                I18n.format("gui.activeModifier") + ": " + activeModifier.toString());
        this.buttonMouseMinus = button(0, screenLayout.mouseMinusButton(), "-");
        this.buttonMouse = button(0, screenLayout.mouseKey(), I18n.format("gui.mouse") + ": " + getButtonName(this.mouse));
        this.buttonMousePlus = button(0, screenLayout.mousePlusButton(), "+");

		this.buttonList.add(this.buttonLayoutMain);
		this.buttonList.add(this.buttonLayoutNumpad);
		this.buttonList.add(this.buttonLayoutAux);
		this.buttonList.add(this.buttonReset);
		this.buttonList.add(this.buttonClear);
		this.buttonList.add(this.buttonResetAll);
		this.buttonList.add(this.buttonHelp);
		this.buttonList.add(this.buttonStyle);
		this.buttonList.add(this.buttonToggle);
		this.buttonList.add(this.buttonActiveModifier);
		this.buttonList.add(this.buttonMouse);
		this.buttonList.add(this.buttonMousePlus);
		this.buttonList.add(this.buttonMouseMinus);

		this.updateLayoutButtons();
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();

        screenLayout.drawBackground(Gui::drawRect);
        Rect search = screenLayout.searchBar();
        drawRect(search.x(), search.y(), search.right(), search.bottom(), PixelKeyboardStyle.BORDER);
        drawRect(search.x() + 1, search.y() + 1, search.right() - 1, search.bottom() - 1, PixelKeyboardStyle.LIST_SELECTED);

		super.drawScreen(mouseX, mouseY, partialTicks);
		this.bindingList.drawScreen(mouseX, mouseY, partialTicks);
		this.searchBar.drawTextBox();

		this.keyboard.draw(this.mc, mouseX, mouseY, partialTicks);
		this.categoryList.drawButton(this.mc, mouseX, mouseY, partialTicks);

		if (this.buttonHelp != null && mouseX >= this.buttonHelp.x && mouseX < this.buttonHelp.x + this.buttonHelp.width
				&& mouseY >= this.buttonHelp.y && mouseY < this.buttonHelp.y + this.buttonHelp.height) {
			List<String> tooltip = new ArrayList<String>();
			tooltip.add(I18n.format("gui.help.tooltip.1"));
			tooltip.add(I18n.format("gui.help.tooltip.2"));
			tooltip.add(I18n.format("gui.help.tooltip.3"));
			tooltip.add(I18n.format("gui.help.tooltip.4"));
			tooltip.add(I18n.format("gui.help.tooltip.5"));
			GuiUtils.drawHoveringText(tooltip, mouseX, mouseY, this.width, this.height, -1, this.fontRenderer);
		}
	}

    @Override
    public void onGuiClosed() {
        this.mc.gameSettings.saveOptions();
        super.onGuiClosed();
    }

	@Override
	public void updateScreen() {
	    super.updateScreen();
        if (rebuildRequested) {
            rebuildRequested = false;
            initGui();
        }
	    this.searchBar.updateCursorCounter();
	    if ( this.buttonReset != null )
			this.buttonReset.enabled = this.selectedKeybind != null && !this.selectedKeybind.isSetToDefaultValue();
		if ( this.buttonClear != null ) {
			this.buttonClear.enabled = this.selectedKeybind != null && !(this.selectedKeybind.getKeyCode() == 0);
		}

	    if ( this.categoryList != null )
	    	this.selectedCategory = this.categoryList.getSelctedCategory();

	    if ( !this.searchBar.getText().equals(this.searchText) ) {
	    	this.searchText = this.searchBar.getText();
	    }

	    if (this.activeModifier != null) {
	    	switch (this.activeModifier.toString()) {
	    	case "CONTROL":
	    		this.keyboard.disableKey(KEY_LCONTROL);
	    		this.keyboard.disableKey(KEY_RCONTROL);

	    		this.keyboard.enableKey(KEY_LMENU);
	    		this.keyboard.enableKey(KEY_RMENU);
	    		this.keyboard.enableKey(KEY_LSHIFT);
	    		this.keyboard.enableKey(KEY_RSHIFT);
	    		break;
	    	case "ALT":
	    		this.keyboard.disableKey(KEY_LMENU);
	    		this.keyboard.disableKey(KEY_RMENU);

	    		this.keyboard.enableKey(KEY_LCONTROL);
	    		this.keyboard.enableKey(KEY_RCONTROL);
	    		this.keyboard.enableKey(KEY_LSHIFT);
	    		this.keyboard.enableKey(KEY_RSHIFT);
	    		break;
	    	case "SHIFT":
	    		this.keyboard.disableKey(KEY_LSHIFT);
	    		this.keyboard.disableKey(KEY_RSHIFT);

	    		this.keyboard.enableKey(KEY_LCONTROL);
	    		this.keyboard.enableKey(KEY_RCONTROL);
	    		this.keyboard.enableKey(KEY_LMENU);
	    		this.keyboard.enableKey(KEY_RMENU);
	    		break;
	    	case "NONE" :
	    		this.keyboard.enableKey(KEY_LCONTROL);
	    		this.keyboard.enableKey(KEY_RCONTROL);
	    		this.keyboard.enableKey(KEY_LMENU);
	    		this.keyboard.enableKey(KEY_RMENU);
	    		this.keyboard.enableKey(KEY_LSHIFT);
	    		this.keyboard.enableKey(KEY_RSHIFT);
	    	}
	    }

	    switch (KeybindUtils.getNumBindings(-100 + this.mouse, this.activeModifier)) {
	    case 0:
	    	this.buttonMouse.displayString = I18n.format("gui.mouse") + ": " + getButtonName(this.mouse);
	    	break;
	    case 1:
	    	this.buttonMouse.displayString = I18n.format("gui.mouse") + ": " + TextFormatting.GREEN + getButtonName(this.mouse);
	    	break;
	    default:
	    	this.buttonMouse.displayString = I18n.format("gui.mouse") + ": " + TextFormatting.RED + getButtonName(this.mouse);
	    	break;
	    }

		this.bindingList.updateList();
		if (this.buttonMouse != null) {
			this.buttonMouse.enabled = this.selectedKeybind != null;
		}
	}

	@Override
	protected void actionPerformed(GuiButton button) {

		if (!this.categoryList.getExtended()) {
			if (button == this.buttonStyle) {
                style = style.next();
                style.save(Loader.instance().getConfigDir().toPath());
                rebuildRequested = true;
                return;
            }
            if (button == this.buttonReset) {
				if (this.selectedKeybind == null) {
					return;
				}
				this.selectedKeybind.setToDefault();
				KeyBinding.resetKeyBindingArrayAndHash();
				this.buttonReset.enabled = !selectedKeybind.isSetToDefaultValue();
				return;
			}

			if (button == this.buttonClear) {
				if (this.selectedKeybind == null) {
					return;
				}
				this.selectedKeybind.setKeyModifierAndCode(KeyModifier.NONE, 0);
				KeyBinding.resetKeyBindingArrayAndHash();
				this.buttonClear.enabled = this.selectedKeybind.getKeyCode() != 0;
			}

			if (button == this.buttonResetAll) {
				this.mc.displayGuiScreen(new GuiYesNo(this, I18n.format("gui.confirm.resetAll"), "", RESET_ALL_DIALOG_ID));
				return;
			}

			if (button == this.buttonToggle) {
				if (this.parentScreen != null)
					this.mc.displayGuiScreen(this.parentScreen);
				else
					this.mc.displayGuiScreen((GuiScreen)null);
			}

			if (button == this.buttonActiveModifier) {
				this.changeActiveModifier();
			}

			if (button == this.buttonLayoutMain) {
				this.setLayout(0);
			}

			if (button == this.buttonLayoutNumpad) {
				this.setLayout(1);
			}

			if (button == this.buttonLayoutAux) {
				this.setLayout(2);
			}

			if (button == this.buttonMouse) {
				this.selectedKeybind.setKeyModifierAndCode(this.activeModifier, -100 + this.mouse);
				mc.gameSettings.setOptionKeyBinding(this.selectedKeybind, -100 + this.mouse);
				KeyBinding.resetKeyBindingArrayAndHash();
			}

			if (button == this.buttonMousePlus) {
				if(this.mouse >= this.maxMouse) {
					this.mouse = 0;
				} else {
					this.mouse++;
				}
			}

			if (button == this.buttonMouseMinus) {
				if(this.mouse <= 0) {
					this.mouse = this.maxMouse;
				} else {
					this.mouse--;
				}
			}

		if (this.buttonReset != null) {
			this.buttonReset.enabled = this.selectedKeybind != null && !this.selectedKeybind.isSetToDefaultValue();
		}
		}
	}

	@Override
	public void confirmClicked(boolean result, int id) {
		if (id == RESET_ALL_DIALOG_ID) {
			if (result) {
				for (KeyBinding binding : KeybindUtils.getVisibleBindings()) {
					binding.setToDefault();
				}
				KeyBinding.resetKeyBindingArrayAndHash();
			}
			this.mc.displayGuiScreen(this);
		}
	}

    private GuiButton button(int id, Rect bounds, String label) {
        return PixelWidgets.button(id, bounds.x(), bounds.y(), bounds.width(), bounds.height(), label);
    }

    private GuiKeyboard createKeyboard() {
        Rect bounds = screenLayout.keyboard();
        return KeyboardFactory.makeKeyboard(pages[pageNum], this, bounds.x(), bounds.y(), bounds.width(), bounds.height());
    }

	/** Switch the visible keyboard layout and refresh the layout buttons. */
	private void setLayout(int index) {
		this.pageNum = index;
		this.keyboard = createKeyboard();
		this.updateLayoutButtons();
	}

	/** Disable the button for the layout that is currently shown so it reads as selected. */
	private void updateLayoutButtons() {
		if (this.buttonLayoutMain != null)
			this.buttonLayoutMain.enabled = this.pageNum != 0;
		if (this.buttonLayoutNumpad != null)
			this.buttonLayoutNumpad.enabled = this.pageNum != 1;
		if (this.buttonLayoutAux != null)
			this.buttonLayoutAux.enabled = this.pageNum != 2;
	}


    @Override
	public void handleMouseInput() throws IOException {
		int mouseX = Mouse.getEventX() * this.width / this.mc.displayWidth;
		int mouseY = this.height - Mouse.getEventY() * this.height / this.mc.displayHeight - 1;
		int scroll = Mouse.getEventDWheel();

		if (scroll != 0) {
			if (this.categoryList.getExtended()) {
				this.categoryList.handleMouseInput(mouseX, mouseY, scroll);
			} else {
				this.bindingList.handleMouseInput(mouseX, mouseY, scroll);
			}
			return;
		}

		super.handleMouseInput();
	}

	@Override
	protected void mouseClicked(int x, int y, int button) throws IOException {
	    super.mouseClicked(x, y, button);
	    this.searchBar.mouseClicked(x, y, button);
	    boolean categoryWasOpen = this.categoryList.getExtended();
        this.categoryList.mouseClicked(this.mc, x, y, button);
        if (!categoryWasOpen) this.keyboard.mouseClicked(mc, x, y, button);
	}

	@Override
	protected void keyTyped(char c, int keyCode) throws IOException {
	    super.keyTyped(c, keyCode);
	    this.searchBar.textboxKeyTyped(c, keyCode);
	}

	/** Change the active modifier */
	private void changeActiveModifier() {

		if (this.activeModifier == KeyModifier.NONE) {
			this.activeModifier = KeyModifier.ALT;
		} else if (this.activeModifier == KeyModifier.ALT) {
			this.activeModifier = KeyModifier.CONTROL;
		} else if (this.activeModifier == KeyModifier.CONTROL) {
			this.activeModifier = KeyModifier.SHIFT;
		} else {
			this.activeModifier = KeyModifier.NONE;
		}

		this.buttonActiveModifier.displayString = I18n.format("gui.activeModifier" )+ ": " + activeModifier.toString();
	}

    public Minecraft getClient() {
		return this.mc;
	}

	public FontRenderer getFontRenderer() {
		return this.fontRenderer;
	}

	public String getSearchText() {
		return this.searchText;
	}

	public void setSearchText(String s) {
		this.searchText = s;
		this.searchBar.setText(s);
	}

	public void setSearchTextForKey(int keyCode) {
		String keyName = getKeyName(keyCode);
		this.setSearchText(KEY_FILTER_PREFIX + "<" + keyName + ">");
	}

	public String getSelectedCategory() {
		return this.selectedCategory;
	}

	public KeyModifier getActiveModifier() {
		return this.activeModifier;
	}

	public KeyBinding getSelectedKeybind() {
		return this.selectedKeybind;
	}

	protected void setSelectedKeybind(KeyBinding binding){
    	this.selectedKeybind = binding;
    }

	public boolean getCategoryListExtended() {
		return this.categoryList.getExtended();
	}
}
