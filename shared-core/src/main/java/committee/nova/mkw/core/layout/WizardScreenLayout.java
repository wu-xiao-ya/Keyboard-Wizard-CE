package committee.nova.mkw.core.layout;

import committee.nova.mkw.core.gui.PixelKeyboardStyle;

/** Positions in Minecraft GUI units, shared by the Java 8 through Java 25 clients. */
public final class WizardScreenLayout {
    private static final int MARGIN = 8;
    private static final int GAP = 4;
    private static final int HEIGHT = 20;
    private static final int ROW = HEIGHT + 6;

    public static final class Rect {
        private final int x, y, width, height;

        public Rect(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        public int x() { return x; }
        public int y() { return y; }
        public int width() { return width; }
        public int height() { return height; }
        public int right() { return x + width; }
        public int bottom() { return y + height; }
        public boolean overlaps(Rect other) {
            return x < other.right() && right() > other.x && y < other.bottom() && bottom() > other.y;
        }
    }

    private final InterfaceStyle style;
    private final int width, height;
    private final Rect bindingList, searchBar, category, main, numpad, auxiliary;
    private final Rect mouseMinus, mouseKey, mousePlus, keyboard;
    private final Rect reset, clear, resetAll, help, screenToggle, styleButton, modifier;

    public static WizardScreenLayout calculate(InterfaceStyle style, int width, int height,
            int maxBindingTextWidth, int maxCategoryTextWidth, int maxTabLabelWidth,
            int maxStyleLabelWidth, boolean hasModifier) {
        return new WizardScreenLayout(style, width, height, maxBindingTextWidth,
                maxCategoryTextWidth, maxTabLabelWidth, maxStyleLabelWidth, hasModifier);
    }

    private WizardScreenLayout(InterfaceStyle style, int width, int height, int bindingTextWidth,
            int categoryTextWidth, int tabTextWidth, int styleTextWidth, boolean hasModifier) {
        this.style = style;
        this.width = width;
        this.height = height;
        boolean classic = style == InterfaceStyle.CLASSIC;
        int right = width - MARGIN;
        int footerY = height - HEIGHT - MARGIN;
        int sidebarWidth = classic ? clamp(width / 3, 96, 240) - 4
                : clamp(bindingTextWidth + 20, 76, Math.max(105, width / 5));
        int contentX = sidebarWidth + 20;
        int contentWidth = right - contentX;
        int top = classic ? 10 : 7;
        searchBar = button(MARGIN, classic ? top : footerY, sidebarWidth);
        int listTop = classic ? searchBar.bottom() + GAP : MARGIN;
        int listBottom = classic ? height - MARGIN : searchBar.y() - GAP;
        bindingList = new Rect(MARGIN, listTop, sidebarWidth, listBottom - listTop);

        int mouseX, mouseY, mouseWidth;
        if (classic) {
            category = button(contentX, top, contentWidth);
            int tabWidth = (contentWidth - 4) / 3;
            main = button(contentX, top + 24, tabWidth);
            numpad = button(main.right() + 2, main.y(), tabWidth);
            auxiliary = button(numpad.right() + 2, main.y(), right - numpad.right() - 2);
            mouseX = contentX;
            mouseY = top + 48;
            mouseWidth = contentWidth;
        } else {
            // Reserve enough room for two tabs even at the largest GUI scale.
            int categoryWidth = Math.min(clamp(categoryTextWidth + 32, 110, Math.min(170, width / 4)),
                    Math.max(48, contentWidth - 8 - 2 * 40 - GAP));
            category = button(contentX, top, categoryWidth);
            int tabsX = category.right() + 8;
            int tabsAvailable = right - tabsX;
            int preferredWidth = Math.max(74, tabTextWidth + 24);
            boolean wrap = tabsAvailable < 3 * preferredWidth + 2 * GAP;
            int tabWidth = wrap ? Math.min(preferredWidth, (tabsAvailable - GAP) / 2) : preferredWidth;
            main = button(tabsX, top, tabWidth);
            numpad = button(main.right() + GAP, top, tabWidth);
            auxiliary = button(wrap ? tabsX : numpad.right() + GAP, wrap ? top + ROW : top, tabWidth);
            mouseWidth = Math.min(contentWidth, 138);
            mouseX = right - mouseWidth;
            mouseY = top;
            if (wrap || mouseX < auxiliary.right() + 8) {
                mouseY += ROW;
                // Keep the second row clear when the group would run into the auxiliary tab.
                if (mouseX < auxiliary.right() + 8) mouseY += ROW;
            }
        }
        int mouseSideWidth = classic ? 20 : 25;
        int mouseGap = classic ? 2 : GAP;
        mouseMinus = button(mouseX, mouseY, mouseSideWidth);
        mouseKey = button(mouseMinus.right() + mouseGap, mouseY, mouseWidth - 2 * (mouseSideWidth + mouseGap));
        mousePlus = button(mouseKey.right() + mouseGap, mouseY, mouseSideWidth);

        // Anchor these three controls independently of the style and sidebar width.
        screenToggle = button(right - HEIGHT, footerY, HEIGHT);
        help = button(screenToggle.x() - GAP - HEIGHT, footerY, HEIGHT);
        int styleWidth = clamp(styleTextWidth + 12, 76, Math.max(76, width / 3));
        styleButton = button(help.x() - GAP - styleWidth, footerY, styleWidth);

        int actionWidth = Math.min(180, contentWidth);
        int actionsY = contentX + actionWidth + GAP <= styleButton.x() ? footerY : footerY - ROW;
        int smallActionWidth = (actionWidth - 2 * GAP) * 3 / 10;
        reset = button(contentX, actionsY, smallActionWidth);
        clear = button(reset.right() + GAP, actionsY, smallActionWidth);
        resetAll = button(clear.right() + GAP, actionsY, contentX + actionWidth - clear.right() - GAP);
        modifier = hasModifier ? button(contentX, actionsY - ROW, contentWidth)
                : new Rect(contentX, actionsY, 0, 0);

        int keyboardTop = mousePlus.bottom() + MARGIN;
        int keyboardBottom = modifier.y() - MARGIN;
        int availableHeight = Math.max(1, keyboardBottom - keyboardTop);
        int keyboardHeight = classic ? availableHeight : Math.min(180, availableHeight);
        int inset = classic ? 6 : 0;
        keyboard = new Rect(contentX + inset, keyboardTop + (availableHeight - keyboardHeight) / 2,
                contentWidth - 2 * inset, keyboardHeight);
    }

    private static Rect button(int x, int y, int width) {
        return new Rect(x, y, width, HEIGHT);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }

    public static int calculateCategoryListHeight(int itemCount, int itemHeight, int screenHeight, int categoryBottom) {
        return Math.max(itemHeight + 4, Math.min(320, Math.min(itemCount * itemHeight + 10,
                screenHeight - categoryBottom - 34)));
    }

    public void drawBackground(PixelKeyboardStyle.RectangleRenderer draw) {
        if (style == InterfaceStyle.CLASSIC) {
            draw.fill(0, 0, width, height, PixelKeyboardStyle.INK);
            int split = category.x() - 4;
            PixelKeyboardStyle.drawPanel(draw, 4, 4, split - 8, height - 8);
            PixelKeyboardStyle.drawPanel(draw, split, 4, width - split - 4, height - 8);
        } else {
            PixelKeyboardStyle.drawPanel(draw, 0, 0, width, height);
        }
    }

    public Rect bindingList() { return bindingList; }
    public Rect searchBar() { return searchBar; }
    public Rect categorySelector() { return category; }
    public Rect mainLayoutButton() { return main; }
    public Rect numpadLayoutButton() { return numpad; }
    public Rect auxiliaryLayoutButton() { return auxiliary; }
    public Rect mouseMinusButton() { return mouseMinus; }
    public Rect mouseKey() { return mouseKey; }
    public Rect mousePlusButton() { return mousePlus; }
    public Rect keyboard() { return keyboard; }
    public Rect resetButton() { return reset; }
    public Rect clearButton() { return clear; }
    public Rect resetAllButton() { return resetAll; }
    public Rect helpButton() { return help; }
    public Rect screenToggleButton() { return screenToggle; }
    public Rect styleButton() { return styleButton; }
    public Rect modifierButton() { return modifier; }
}
