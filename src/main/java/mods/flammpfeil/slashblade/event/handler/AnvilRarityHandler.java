package mods.flammpfeil.slashblade.event.handler;

import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 1.21.1 中刀稀有度存放在 {@code DataComponents.RARITY} 上，需要在铁砧产物生成后手动刷新。
 * 1.20.1 的稀有度由 {@link ItemSlashBlade#getRarity(net.minecraft.world.item.ItemStack)} 动态计算，
 * 不存放在 ItemStack 上，因此这里无需改写产物；保留同名入口以维持与其他版本一致的注册形态。
 */
public class AnvilRarityHandler {
    private static final class SingletonHolder {
        private static final AnvilRarityHandler instance = new AnvilRarityHandler();
    }

    public static AnvilRarityHandler getInstance() {
        return SingletonHolder.instance;
    }

    private AnvilRarityHandler() {
    }

    public void register() {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onAnvilUpdate(AnvilUpdateEvent event) {
        if (!(event.getOutput().getItem() instanceof ItemSlashBlade)) {
            return;
        }

        // 1.20.1：稀有度由 ItemSlashBlade#getRarity(ItemStack) 动态计算，无 ItemStack 级稀有度可写。
    }
}
