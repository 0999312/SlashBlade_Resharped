package mods.flammpfeil.slashblade.compat.jei.data;

import mods.flammpfeil.slashblade.SlashBlade;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 注册 JEI 相关客户端资源监听器（1.20.1 走 RegisterClientReloadListenersEvent）。
 *
 * @author yiran1457
 */
@Mod.EventBusSubscriber(modid = SlashBlade.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ClientReloadHandler {
    @SubscribeEvent
    public static void registerResourceLoaders(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new SpecialBladeDescListener());
        event.registerReloadListener(new ShowEntityListener());
    }
}
