package mods.flammpfeil.slashblade.registry;

import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.registry.combo.motion.RootMotionApplier;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * 与版本无关的「注册期装配」入口。
 * <p>
 * 1.20.1 的实体类型 / capability / 属性注册已由 {@link SlashBlade} 内嵌的 {@code RegistryEvents}
 * 与各 {@code DeferredRegister} 完成，这里只承担 1.21.1 在 {@code SlashBlade#setup} 中做、
 * 而 1.20.1 主类未覆盖的运行时注册：把 {@link RootMotionApplier} 挂到 Forge 事件总线。
 * 类以 {@code @Mod.EventBusSubscriber(bus = MOD)} 声明，保证双端在 common setup 阶段被强制加载。
 */
@Mod.EventBusSubscriber(modid = SlashBlade.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class RegistryEvents {
    private RegistryEvents() {
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> RootMotionApplier.getInstance().register());
    }
}
