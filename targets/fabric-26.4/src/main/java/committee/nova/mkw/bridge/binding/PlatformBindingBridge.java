package committee.nova.mkw.bridge.binding;

import com.mojang.blaze3d.platform.InputConstants;
import committee.nova.mkw.keybinding.KeyModifier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PlatformBindingBridge implements BindingAccessBridge<KeyMapping, InputConstants.Key, KeyModifier>, BindingMutationBridge<KeyMapping, InputConstants.Key, KeyModifier> {
    @Override
    public List<KeyMapping> getAllBindings() {
        return Arrays.asList(Minecraft.getInstance().options.keyMappings);
    }

    @Override
    public List<String> getCategories() {
        return getAllBindings().stream()
                .map(KeyMapping::getCategory)
                .distinct()
                .map(category -> category.label().getString())
                .sorted()
                .toList();
    }

    @Override
    public Map<InputConstants.Key, Integer> getBindingCountsByKey() {
        HashMap<InputConstants.Key, Integer> map = new HashMap<>();
        for (KeyMapping binding : getAllBindings()) {
            map.merge(getKey(binding), 1, Integer::sum);
        }
        return Collections.unmodifiableMap(map);
    }

    @Override
    public InputConstants.Key getKey(KeyMapping binding) {
        return InputConstants.getKey(binding.saveString());
    }

    @Override
    public KeyModifier getModifier(KeyMapping binding) {
        return KeyModifier.NONE;
    }

    @Override
    public boolean isUnbound(KeyMapping binding) {
        return binding.isUnbound();
    }

    @Override
    public void setModifierAndKey(KeyMapping binding, KeyModifier modifier, InputConstants.Key key) {
        binding.setKey(key);
    }

    @Override
    public void resetToDefault(KeyMapping binding) {
        binding.setKey(binding.getDefaultKey());
    }

    @Override
    public void refreshMappings() {
        KeyMapping.resetMapping();
    }
}
