package dev.alphasucks.aea.dummy;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** Applies {@code aea-dummy.mixins.json} only when MmmMmmMmmMmm is installed, without loading any of its classes. */
public final class DummyMixinPlugin implements IMixinConfigPlugin {
    private static final String MARKER = "net/mehvahdjukaar/dummmmmmy/common/TargetDummyEntity.class";
    private boolean present;

    @Override
    public void onLoad(String mixinPackage) {
        present = DummyMixinPlugin.class.getClassLoader().getResource(MARKER) != null;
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
