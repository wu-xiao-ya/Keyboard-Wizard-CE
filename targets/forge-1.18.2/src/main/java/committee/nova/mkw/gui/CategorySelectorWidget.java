package committee.nova.mkw.gui;

import com.mojang.blaze3d.vertex.PoseStack;

import committee.nova.mkw.util.KeyBindingUtil;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;

public class CategorySelectorWidget extends AbstractButton implements TickableElement {
    public KeyWizardScreen keyWizardScreen;
    public boolean extended = false;

    public BindingCategoryListWidget categoryList;

    public CategorySelectorWidget(
            KeyWizardScreen keyWizardScreen, int x, int y, int width, int height) {
        super(x, y, width, height, TextComponent.EMPTY);
        this.keyWizardScreen = keyWizardScreen;
        Minecraft c = Minecraft.getInstance();
        int listItemHeight = c.font.lineHeight + 7;
        int listHeight = KeyBindingUtil.getCategoriesWithDynamics().size() * listItemHeight + 10;
        int listBottom = this.y + this.height + listHeight;
        if (listBottom > this.keyWizardScreen.height) {
            listHeight = this.keyWizardScreen.height - this.y - this.height - 10;
        }
        this.categoryList =
                new BindingCategoryListWidget(
                        c, this.y + this.height, this.x, this.width, listHeight, listItemHeight);
        this.categoryList.visible = false;
        this.setMessage(new TranslatableComponent(this.getSelectedCategory()));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean listClicked = this.categoryList.mouseClicked(mouseX, mouseY, button);
        boolean thisClicked = super.mouseClicked(mouseX, mouseY, button);
        if (!(listClicked || thisClicked)) {
            this.extended = false;
        }
        return listClicked || thisClicked;
    }

    @Override
    public void updateNarration(NarrationElementOutput builder) {}

    @Override
    public void onPress() {
        this.playDownSound(Minecraft.getInstance().getSoundManager());
        this.extended = !this.extended;
    }

    @Override
    public void render(PoseStack poseStack, int mouseX, int mouseY, float delta) {
        PixelWidgets.key(
                poseStack,
                getMessage().getString(),
                this.x,
                this.y,
                getWidth(),
                getHeight(),
                0,
                isMouseOver(mouseX, mouseY));
    }

    void renderDropdown(PoseStack poseStack, int mouseX, int mouseY, float delta) {
        this.categoryList.render(poseStack, mouseX, mouseY, delta);
    }

    @Override
    public void tick() {
        this.setMessage(new TranslatableComponent(this.getSelectedCategory()));
        this.categoryList.visible = this.extended;
    }

    void restoreFrom(CategorySelectorWidget previous) {
        String selected = previous.getSelectedCategory();
        for (FreeFormListWidget<BindingCategoryListWidget.CategoryEntry>.Entry entry : categoryList.children()) {
            if (((BindingCategoryListWidget.CategoryEntry) entry).category.equals(selected)) {
                categoryList.setSelected(entry);
                break;
            }
        }
        categoryList.setScrollAmount(previous.categoryList.getScrollAmount());
        extended = previous.extended;
        tick();
    }

    public String getSelectedCategory() {
        if (this.categoryList.getSelected() == null) {
            return KeyBindingUtil.DYNAMIC_CATEGORY_ALL;
        }
        return ((BindingCategoryListWidget.CategoryEntry) this.categoryList.getSelected()).category;
    }

    public BindingCategoryListWidget getCategoryList() {
        return this.categoryList;
    }

    private static class BindingCategoryListWidget
            extends FreeFormListWidget<BindingCategoryListWidget.CategoryEntry> {

        public BindingCategoryListWidget(
                Minecraft client, int top, int left, int width, int height, int itemHeight) {
            super(client, top, left, width, height, itemHeight);

            for (String c : KeyBindingUtil.getCategoriesWithDynamics()) {
                this.addEntry(new CategoryEntry(c));
            }
            this.setSelected(this.children().get(0));
        }

        public class CategoryEntry
                extends FreeFormListWidget<BindingCategoryListWidget.CategoryEntry>.Entry {
            private final String category;

            public CategoryEntry(String category) {
                this.category = category;
            }

            @Override
            public void render(
                    PoseStack poseStack,
                    int index,
                    int y,
                    int x,
                    int entryWidth,
                    int entryHeight,
                    int mouseX,
                    int mouseY,
                    boolean hovered,
                    float tickDelta) {
                minecraft.font.draw(
                        poseStack,
                        new TranslatableComponent(this.category),
                        x + 3,
                        y + 2,
                        0xFF202020);
            }
        }
    }
}
