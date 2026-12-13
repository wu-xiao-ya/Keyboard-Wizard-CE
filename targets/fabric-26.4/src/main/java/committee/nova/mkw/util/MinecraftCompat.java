package committee.nova.mkw.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public final class MinecraftCompat {
    private MinecraftCompat() {
    }

    public static Screen getScreen(Minecraft minecraft) {
        return minecraft == null ? null : minecraft.gui.screen();
    }

    public static void setScreen(Minecraft minecraft, Screen screen) {
        if (minecraft != null) {
            minecraft.gui.setScreen(screen);
        }
    }
}
