package mods.flammpfeil.slashblade.capability.slashblade;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.common.util.LazyOptional;

public class CapabilitySlashBlade {
    public static final Capability<ISlashBladeState> BLADESTATE = CapabilityManager.get(new CapabilityToken<>() {
    });

    /**
     * 物品栈 → 刀状态的统一获取入口。
     * <p>
     * 等价于 1.21.1 的 {@code BladeStateAccess.of(ItemStack)}：1.20.1 用 Capability 而非数据组件承载状态，
     * 非刀物品返回 {@link LazyOptional#empty()}。
     *
     * @param stack 物品栈
     * @return 刀状态，可能为空
     */
    public static LazyOptional<ISlashBladeState> get(ItemStack stack) {
        return stack.getCapability(BLADESTATE);
    }

    /**
     * 物品是否为不可毁刀（不消耗耐久）。
     * <p>
     * 判定顺序：物品 {@code Unbreakable} 标签 → 状态层 {@link ISlashBladeState#isIndestructible()}
     * （最大耐久 {@code <= 0} 或负耐久哨兵）。
     *
     * @param stack 物品栈
     * @return {@code true} 表示不可毁
     */
    public static boolean isIndestructible(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getTag() != null && stack.getTag().getBoolean("Unbreakable")) {
            return true;
        }
        return get(stack).map(ISlashBladeState::isIndestructible).orElse(false);
    }

    public static void register(RegisterCapabilitiesEvent event) {
        event.register(ISlashBladeState.class);
    }
}
