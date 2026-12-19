package dev.alphasucks.aea.backpack;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** Applies {@code aea-backpacks.mixins.json} only when Sophisticated Backpacks is installed, without loading its classes. */
public final class BackpackMixinPlugin implements IMixinConfigPlugin {
    private static final String MARKER = "net/p3pp3rf1y/sophisticatedbackpacks/backpack/BackpackItem.class";
    private boolean present;

    @Override
    public void onLoad(String mixinPackage) {
        present = BackpackMixinPlugin.class.getClassLoader().getResource(MARKER) != null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return present;
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
