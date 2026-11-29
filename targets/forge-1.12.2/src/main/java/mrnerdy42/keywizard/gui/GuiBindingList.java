package mrnerdy42.keywizard.gui;

import java.util.Arrays;
import committee.nova.mkw.core.gui.PixelKeyboardStyle;
import committee.nova.mkw.core.binding.BindingSearchParser;
import committee.nova.mkw.core.binding.BindingSearchQuery;

import mrnerdy42.keywizard.util.KeybindUtils;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.client.GuiScrollingList;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public class GuiBindingList extends GuiScrollingList {

	private GuiKeyWizard parent;
	private KeyBinding[] bindings;

	private String searchText;
	private String selectedCategory;

	private KeyBinding selectedKeybind;
	private int selectedKeybindId;
	private static final String CATEGORY_PREFIX = "key.categories.";
	private static final int BORDER = 4;
	private static final int SCROLLBAR_WIDTH = 6;
	private static final int SCROLLBAR_GAP = 5;
	private static final int CONTENT_PADDING = 3;
	private float scrollDistance;
	private boolean wasMouseDown;
	private boolean scrolling;

	public GuiBindingList(GuiKeyWizard parent, int left, int bottom, int width, int height, int entryHeight) {
		     //Minecraft client, int width, int height, int top, int bottom, int left, int entryHeight, int screenWidth, int screenHeight
		super(parent.getClient(), width, height, bottom - height, bottom, left, entryHeight, parent.width, parent.height);

		this.parent = parent;
		this.bindings = KeybindUtils.getVisibleBindings();
		this.searchText = "";
		this.selectedCategory = "categories.all";
		if (this.bindings.length > 0) {
			this.selectKeybind(0);
		} else {
			this.clearSelection();
		}
	}

	@Override
	protected int getSize() {
		return bindings.length;
	}

	@Override
	protected void elementClicked(int index, boolean doubleClick) {
		this.selectKeybind(index);
	}

	@Override
	protected boolean isSelected(int index) {
		return this.selectedKeybindId == index;
	}

	@Override
	protected void drawBackground() {
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		if (!parent.getCategoryListExtended()) {
            this.handleClick(mouseX, mouseY);
        }
		this.applyScrollLimits();

        Gui.drawRect(this.left, this.top, this.left + this.listWidth, this.bottom, PixelKeyboardStyle.LIST_SURFACE);

		double scaleX = this.parent.getClient().displayWidth / (double) this.parent.width;
		double scaleY = this.parent.getClient().displayHeight / (double) this.parent.height;
		GL11.glEnable(GL11.GL_SCISSOR_TEST);
		GL11.glScissor((int) (this.left * scaleX), (int) ((this.parent.height - this.bottom) * scaleY),
				(int) (this.listWidth * scaleX), (int) ((this.bottom - this.top) * scaleY));

		Tessellator tess = Tessellator.getInstance();
		int entryRight = this.getContentRight();
		int baseY = this.top + BORDER - (int) this.scrollDistance;
		for (int slotIdx = 0; slotIdx < this.bindings.length; slotIdx++) {
			int slotTop = baseY + slotIdx * this.slotHeight;
			int slotBuffer = this.slotHeight - BORDER;
			if (slotTop <= this.bottom && slotTop + slotBuffer >= this.top) {
				if (this.isSelected(slotIdx) || (!parent.getCategoryListExtended() && mouseX >= this.left && mouseX < entryRight && mouseY >= slotTop && mouseY < slotTop + slotBuffer)) {
					Gui.drawRect(this.left, slotTop - 2, entryRight, slotTop + slotBuffer + 2, PixelKeyboardStyle.PANEL_FOOT);
					Gui.drawRect(this.left + 1, slotTop - 1, entryRight - 1, slotTop + slotBuffer + 1, PixelKeyboardStyle.LIST_SELECTED);
				}
				this.drawSlot(slotIdx, entryRight, slotTop, slotBuffer, tess);
			}
		}

		GL11.glDisable(GL11.GL_SCISSOR_TEST);
		this.drawScrollBar();
	}

	@Override
	public void handleMouseInput(int mouseX, int mouseY) {
		this.handleMouseInput(mouseX, mouseY, Mouse.getEventDWheel());
	}

	public void handleMouseInput(int mouseX, int mouseY, int scroll) {
		if (scroll == 0 || mouseX < this.left || mouseX >= this.left + this.listWidth || mouseY < this.top || mouseY > this.bottom) {
			return;
		}
		this.scrollByWheel(scroll);
	}

	public void handleMouseInput(int scroll) {
		if (scroll == 0) {
			return;
		}
		this.scrollByWheel(scroll);
	}

	private void scrollByWheel(int scroll) {
		int wheelSteps = Math.max(1, Math.abs(scroll) / 120);
		float direction = scroll > 0 ? -1.0F : 1.0F;
		this.scrollDistance += direction * wheelSteps * this.slotHeight * 3.0F;
		this.applyScrollLimits();
	}

	@Override
	protected void drawSlot(int slotIdx, int entryRight, int slotTop, int slotBuffer, Tessellator tess) {
		FontRenderer fontRender = this.parent.getFontRenderer();
		KeyBinding currentBinding = this.bindings[slotIdx];

		fontRender.drawString(fontRender.trimStringToWidth(I18n.format(currentBinding.getKeyDescription()), entryRight - this.left - 6), this.left + 3, slotTop, PixelKeyboardStyle.INK);

		int keyColor = getBindingColor(currentBinding);
		fontRender.drawString(fontRender.trimStringToWidth(currentBinding.getDisplayName(), entryRight - this.left - 6), this.left + 3, slotTop + fontRender.FONT_HEIGHT + 2, keyColor);

		String categoryLabel = getCategoryDisplayLabel(currentBinding);
		int contentRight = entryRight - CONTENT_PADDING;
		int maxLabelWidth = contentRight - (this.left + CONTENT_PADDING);
		if (!categoryLabel.isEmpty() && maxLabelWidth > 0) {
			String clipped = fontRender.trimStringToWidth(categoryLabel, maxLabelWidth);
			int labelWidth = fontRender.getStringWidth(clipped);
			int labelX = contentRight - labelWidth;
			int labelY = slotTop + fontRender.FONT_HEIGHT * 2 + 3;
			fontRender.drawString(clipped, labelX, labelY, PixelKeyboardStyle.PANEL_FOOT);
		}
	}

    void restoreFrom(GuiBindingList previous) {
        updateList();
        for (int i = 0; i < bindings.length; i++) {
            if (bindings[i] == previous.selectedKeybind) {
                selectKeybind(i);
                break;
            }
        }
        scrollDistance = previous.scrollDistance;
        applyScrollLimits();
    }

	protected void updateList(){
		if ( !this.searchText.equals(this.parent.getSearchText()) || !this.selectedCategory.equals(this.parent.getSelectedCategory()) ) {
			this.searchText = this.parent.getSearchText();
			this.selectedCategory = this.parent.getSelectedCategory();
			BindingSearchQuery query = BindingSearchParser.parseLegacy(this.searchText, GuiKeyWizard.KEY_FILTER_PREFIX);
			KeyBinding[] bindingsNew = bindingsByCategory(query.keyFilter() ? "categories.all" : this.selectedCategory);
			if (query.hasKeyNameFilter()) {
				bindingsNew = filterBindingsByKey(bindingsNew, query.keyNameFilter());
			}
			if (query.hasTextTerms()) {
				bindingsNew = Arrays.stream(bindingsNew)
						.filter(binding -> query.matchesName(I18n.format(binding.getKeyDescription())))
						.toArray(KeyBinding[]::new);
			}

			this.bindings = bindingsNew;
            this.scrollDistance = 0;

			if (this.bindings.length != 0) {
				this.selectKeybind(0);
			} else {
				this.clearSelection();
			}
		}
	}

	private void clearSelection() {
		this.selectedKeybindId = -1;
		this.selectedKeybind = null;
		this.parent.setSelectedKeybind(null);
	}

	private void selectKeybind(int id){
		this.selectedKeybindId = id;
		this.selectedKeybind = this.bindings[id];
		this.parent.setSelectedKeybind(this.selectedKeybind);
	}

	private int getBindingColor(KeyBinding binding) {
		if (binding.getKeyCode() == 0) {
			return 0xFF555555;
		}
		int conflicts = KeybindUtils.getNumConficts(binding);
		if (conflicts > 0) {
			return 0xFFAA212B;
		}
		return 0xFF087343;
	}

	private String getCategoryDisplayLabel(KeyBinding binding) {
		String category = binding.getKeyCategory();
		String translatedCategory = I18n.format(category);
		if (!category.startsWith(CATEGORY_PREFIX)) {
			return translatedCategory;
		}
		String categoryPath = category.substring(CATEGORY_PREFIX.length());
		if (categoryPath.isEmpty()) {
			return translatedCategory;
		}
		String modId = categoryPath.split("\\.")[0];
		String modName = Loader.instance().getIndexedModList().get(modId) == null ? null : Loader.instance().getIndexedModList().get(modId).getName();
		return modName == null ? translatedCategory : modName + " / " + translatedCategory;
	}

	private KeyBinding[] bindingsByCategory(String category) {
		KeyBinding[] bindings = KeybindUtils.getVisibleBindings();

		switch (category) {
		case "categories.all":
			return bindings;
		case "categories.conflicts":
			return Arrays.stream(bindings).filter(binding -> KeybindUtils.getNumConficts(binding) >= 1 && binding.getKeyCode() != 0).toArray(KeyBinding[]::new);
		case "categories.unbound":
			return Arrays.stream(bindings).filter(binding -> binding.getKeyCode() == 0).toArray(KeyBinding[]::new);
		case "categories.ctrl":
			return Arrays.stream(bindings).filter(binding -> binding.getKeyModifier() == KeyModifier.CONTROL).toArray(KeyBinding[]::new);
		case "categories.alt":
			return Arrays.stream(bindings).filter(binding -> binding.getKeyModifier() == KeyModifier.ALT).toArray(KeyBinding[]::new);
		case "categories.shift":
			return Arrays.stream(bindings).filter(binding -> binding.getKeyModifier() == KeyModifier.SHIFT).toArray(KeyBinding[]::new);
		case "categories.none":
			return Arrays.stream(bindings).filter(binding -> binding.getKeyModifier() == KeyModifier.NONE && binding.getKeyCode() != 0).toArray(KeyBinding[]::new);
		default:
			return Arrays.stream(bindings).filter(binding -> binding.getKeyCategory().equals(category)).toArray(KeyBinding[]::new);
		}
	}

	private KeyBinding[] filterBindingsByKey(KeyBinding[] bindings, String keyName) {
		KeyBinding[] filtered = {};
		filtered = Arrays.stream(bindings).filter(binding -> binding.getDisplayName().toLowerCase().contains(keyName.toLowerCase())).toArray(KeyBinding[]::new);
		return filtered;
	}

	public KeyBinding getSelectedKeybind(){
		return this.selectedKeybind;
	}

	private void handleClick(int mouseX, int mouseY) {
		boolean mouseDown = Mouse.isButtonDown(0);
		if (!mouseDown) {
			this.scrolling = false;
		} else if (!this.wasMouseDown && mouseX >= this.getScrollBarLeft() && mouseX <= this.getScrollBarRight()
				&& mouseY >= this.top && mouseY <= this.bottom && this.hasScrollbar()) {
			this.scrolling = true;
		}

		if (this.scrolling) {
			this.scrollToMouse(mouseY);
		} else if (mouseDown && !this.wasMouseDown && mouseX >= this.left && mouseX <= this.getContentRight()
				&& mouseY >= this.top && mouseY <= this.bottom) {
			int mouseListY = mouseY - this.top + (int) this.scrollDistance - BORDER;
			int slotIndex = mouseListY / this.slotHeight;
			if (slotIndex >= 0 && mouseListY >= 0 && slotIndex < this.bindings.length) {
				this.elementClicked(slotIndex, false);
			}
		}
		this.wasMouseDown = mouseDown;
	}

	private void applyScrollLimits() {
		int maxScroll = this.getSize() * this.slotHeight - (this.bottom - this.top - BORDER);
		if (maxScroll < 0) {
			maxScroll = 0;
		}
		if (this.scrollDistance < 0.0F) {
			this.scrollDistance = 0.0F;
		}
		if (this.scrollDistance > maxScroll) {
			this.scrollDistance = maxScroll;
		}
	}

	private int getContentRight() {
		return this.left + this.listWidth - SCROLLBAR_WIDTH - SCROLLBAR_GAP;
	}

	private int getScrollBarLeft() {
		return this.left + this.listWidth - SCROLLBAR_WIDTH;
	}

	private int getScrollBarRight() {
		return this.left + this.listWidth;
	}

	private boolean hasScrollbar() {
		return this.getSize() * this.slotHeight + BORDER > this.bottom - this.top;
	}

	private void scrollToMouse(int mouseY) {
		int viewHeight = this.bottom - this.top;
		int contentHeight = this.getSize() * this.slotHeight;
		int extraHeight = contentHeight + BORDER - viewHeight;
		if (extraHeight <= 0) {
			this.scrollDistance = 0.0F;
			return;
		}

		int barHeight = viewHeight * viewHeight / contentHeight;
		if (barHeight < 32) {
			barHeight = 32;
		}
		if (barHeight > viewHeight - BORDER * 2) {
			barHeight = viewHeight - BORDER * 2;
		}

		float scrollRange = viewHeight - barHeight;
		if (scrollRange <= 0.0F) {
			this.scrollDistance = 0.0F;
		} else {
			this.scrollDistance = (mouseY - this.top - barHeight / 2.0F) * extraHeight / scrollRange;
		}
		this.applyScrollLimits();
	}
	private void drawScrollBar() {
		int viewHeight = this.bottom - this.top;
		int contentHeight = this.getSize() * this.slotHeight;
		int extraHeight = contentHeight + BORDER - viewHeight;
		if (extraHeight <= 0) {
			return;
		}

		int scrollBarRight = this.getScrollBarRight();
		int scrollBarLeft = this.getScrollBarLeft();
		int barHeight = viewHeight * viewHeight / contentHeight;
		if (barHeight < 32) {
			barHeight = 32;
		}
		if (barHeight > viewHeight - BORDER * 2) {
			barHeight = viewHeight - BORDER * 2;
		}

		int barTop = (int) this.scrollDistance * (viewHeight - barHeight) / extraHeight + this.top;
		if (barTop < this.top) {
			barTop = this.top;
		}
		Gui.drawRect(scrollBarLeft, this.top, scrollBarRight, this.bottom, 0xFF000000);
		Gui.drawRect(scrollBarLeft, barTop, scrollBarRight, barTop + barHeight, 0xFF808080);
		Gui.drawRect(scrollBarLeft, barTop, scrollBarRight - 1, barTop + barHeight - 1, 0xFFC0C0C0);
	}

}
