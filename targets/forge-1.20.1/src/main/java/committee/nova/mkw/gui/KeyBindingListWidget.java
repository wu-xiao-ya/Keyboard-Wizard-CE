package committee.nova.mkw.gui;

import com.mojang.blaze3d.platform.InputConstants;

import committee.nova.mkw.core.binding.BindingSearchParser;
import committee.nova.mkw.core.binding.BindingSearchQuery;
import committee.nova.mkw.util.KeyBindingUtil;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.fml.ModList;

import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Map;

public class KeyBindingListWidget extends FreeFormListWidget<KeyBindingListWidget.BindingEntry>
        implements TickableElement {
    public KeyWizardScreen keyWizardScreen;
    private String currentFilterText = "";
    private String currentCategory = KeyBindingUtil.DYNAMIC_CATEGORY_ALL;

    public KeyBindingListWidget(
            KeyWizardScreen keyWizardScreen,
            int top,
            int left,
            int width,
            int height,
            int itemHeight) {
        super(Minecraft.getInstance(), top, left, width, height, itemHeight);
        this.keyWizardScreen = keyWizardScreen;

        for (KeyMapping k : KeyBindingUtil.getVisibleBindings()) {
            this.addEntry(new BindingEntry(k));
        }
        if (!this.children().isEmpty()) {
            this.setSelected(this.children().get(0));
        }
    }

    @Nullable
    public KeyMapping getSelectedKeyMapping() {
        if (this.getSelected() == null) {
            return null;
        }
        return ((BindingEntry) this.getSelected()).keyBinding;
    }

    void restoreFrom(KeyBindingListWidget previous) {
        updateList();
        KeyMapping selected = previous.getSelectedKeyMapping();
        for (FreeFormListWidget<BindingEntry>.Entry entry : children()) {
            if (((BindingEntry) entry).keyBinding == selected) {
                setSelected(entry);
                break;
            }
        }
        setScrollAmount(previous.getScrollAmount());
    }

    private void updateList() {
        boolean filterUpdate = !this.currentFilterText.equals(this.keyWizardScreen.getFilterText());
        boolean categoryUpdate =
                !this.currentCategory.equals(this.keyWizardScreen.getSelectedCategory());

        if (categoryUpdate || filterUpdate) {
            if (categoryUpdate) {
                this.currentCategory = this.keyWizardScreen.getSelectedCategory();
            }

            this.currentFilterText = this.keyWizardScreen.getFilterText();
            BindingSearchQuery searchQuery =
                    BindingSearchParser.parse(
                            this.currentFilterText, KeyWizardScreen.KEY_FILTER_PREFIX);
            KeyMapping[] bindings =
                    getBindingsByCategory(
                            searchQuery.keyFilter()
                                    ? KeyBindingUtil.DYNAMIC_CATEGORY_ALL
                                    : this.currentCategory);
            bindings = filterBindings(bindings, searchQuery);

            this.children().clear();
            if (bindings.length > 0) {
                for (KeyMapping k : bindings) {
                    this.addEntry(new BindingEntry(k));
                }
                if (!this.children().isEmpty()) {
                    this.setSelected(this.children().get(0));
                }
            } else {
                this.setSelected(null);
            }
            this.setScrollAmount(0);
        }
    }

    private KeyMapping[] filterBindings(KeyMapping[] bindings, BindingSearchQuery searchQuery) {
        KeyMapping[] bindingsFiltered = bindings;

        if (searchQuery.hasKeyNameFilter()) {
            bindingsFiltered = filterBindingsByKey(bindingsFiltered, searchQuery.keyNameFilter());
        }

        if (searchQuery.hasTextTerms()) {
            bindingsFiltered =
                    Arrays.stream(bindingsFiltered)
                            .filter(binding -> searchQuery.matchesName(I18n.get(binding.getName())))
                            .toArray(KeyMapping[]::new);
        }

        return bindingsFiltered;
    }

    private KeyMapping[] filterBindingsByKey(KeyMapping[] bindings, String keyName) {
        return Arrays.stream(bindings)
                .filter(
                        b -> {
                            Component t = b.getKey().getDisplayName();
                            if (t.getContents() instanceof TranslatableContents contents) {
                                return I18n.get(contents.getKey()).equalsIgnoreCase(keyName);
                            } else {
                                return t.getString().equalsIgnoreCase(keyName);
                            }
                        })
                .toArray(KeyMapping[]::new);
    }

    private KeyMapping[] getBindingsByCategory(String category) {
        KeyMapping[] bindings = KeyBindingUtil.getVisibleBindings();
        switch (category) {
            case KeyBindingUtil.DYNAMIC_CATEGORY_ALL:
                return bindings;
            case KeyBindingUtil.DYNAMIC_CATEGORY_CONFLICTS:
                Map<InputConstants.Key, Integer> bindingCounts =
                        KeyBindingUtil.getBindingCountsByKey();
                return Arrays.stream(bindings)
                        .filter(
                                b ->
                                        bindingCounts.get(KeyBindingUtil.getKey(b)) > 1
                                                && KeyBindingUtil.getKey(b).getValue()
                                                        != InputConstants.UNKNOWN.getValue())
                        .toArray(KeyMapping[]::new);
            case KeyBindingUtil.DYNAMIC_CATEGORY_UNBOUND:
                return Arrays.stream(bindings)
                        .filter(KeyBindingUtil::isUnbound)
                        .toArray(KeyMapping[]::new);
            case KeyBindingUtil.DYNAMIC_CATEGORY_CTRL:
                return Arrays.stream(bindings)
                        .filter(
                                k ->
                                        KeyBindingUtil.getModifier(k)
                                                .equals(
                                                        net.minecraftforge.client.settings
                                                                .KeyModifier.CONTROL))
                        .toArray(KeyMapping[]::new);
            case KeyBindingUtil.DYNAMIC_CATEGORY_ALT:
                return Arrays.stream(bindings)
                        .filter(
                                k ->
                                        KeyBindingUtil.getModifier(k)
                                                .equals(
                                                        net.minecraftforge.client.settings
                                                                .KeyModifier.ALT))
                        .toArray(KeyMapping[]::new);
            case KeyBindingUtil.DYNAMIC_CATEGORY_SHIFT:
                return Arrays.stream(bindings)
                        .filter(
                                k ->
                                        KeyBindingUtil.getModifier(k)
                                                .equals(
                                                        net.minecraftforge.client.settings
                                                                .KeyModifier.SHIFT))
                        .toArray(KeyMapping[]::new);
            case KeyBindingUtil.DYNAMIC_CATEGORY_NONE:
                return Arrays.stream(bindings)
                        .filter(
                                k ->
                                        KeyBindingUtil.getModifier(k)
                                                .equals(
                                                        net.minecraftforge.client.settings
                                                                .KeyModifier.NONE))
                        .toArray(KeyMapping[]::new);
            default:
                return Arrays.stream(bindings)
                        .filter(b -> b.getCategory().equals(category))
                        .toArray(KeyMapping[]::new);
        }
    }

    @Override
    public void tick() {
        updateList();
    }

    public class BindingEntry extends FreeFormListWidget<KeyBindingListWidget.BindingEntry>.Entry {

        private static final String CATEGORY_PREFIX = "key.categories.";
        private static final int CATEGORY_RIGHT_PADDING = 4;
        private static final int CATEGORY_BOTTOM_PADDING = 3;
        private final KeyMapping keyBinding;

        public BindingEntry(KeyMapping keyBinding) {
            this.keyBinding = keyBinding;
        }

        @Override
        public void render(
                GuiGraphics ctx,
                int index,
                int y,
                int x,
                int entryWidth,
                int entryHeight,
                int mouseX,
                int mouseY,
                boolean hovered,
                float tickDelta) {
            ctx.drawString(
                    minecraft.font,
                    Component.translatable(this.keyBinding.getName()),
                    x,
                    y,
                    0xFF202020);
            int color = 0xFF999999;
            ctx.drawString(
                    minecraft.font,
                    this.keyBinding.getTranslatedKeyMessage(),
                    x,
                    y + minecraft.font.lineHeight + 5,
                    color);
            String categoryLabel = getCategoryDisplayLabel(this.keyBinding);
            int maxCategoryWidth = entryWidth - CATEGORY_RIGHT_PADDING * 2;
            if (maxCategoryWidth > 0 && !categoryLabel.isEmpty()) {
                String clippedCategoryLabel =
                        minecraft.font.plainSubstrByWidth(categoryLabel, maxCategoryWidth);
                int categoryX =
                        x
                                + entryWidth
                                - CATEGORY_RIGHT_PADDING
                                - minecraft.font.width(clippedCategoryLabel);
                int categoryY =
                        y + entryHeight - minecraft.font.lineHeight - CATEGORY_BOTTOM_PADDING;
                ctx.drawString(
                        minecraft.font, clippedCategoryLabel, categoryX, categoryY, 0xFF7F7F7F);
            }
        }

        private String getCategoryDisplayLabel(KeyMapping keyBinding) {
            String category = keyBinding.getCategory();
            String translatedCategory = Component.translatable(category).getString();
            if (!category.startsWith(CATEGORY_PREFIX)) {
                return translatedCategory;
            }

            String categoryPath = category.substring(CATEGORY_PREFIX.length());
            if (categoryPath.isEmpty()) {
                return translatedCategory;
            }

            String modId = categoryPath.split("\\.")[0];
            return ModList.get()
                    .getModContainerById(modId)
                    .map(mod -> mod.getModInfo().getDisplayName() + " / " + translatedCategory)
                    .orElse(translatedCategory);
        }
    }
}
