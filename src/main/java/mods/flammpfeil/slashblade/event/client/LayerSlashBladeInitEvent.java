package mods.flammpfeil.slashblade.event.client;

import mods.flammpfeil.slashblade.client.renderer.layers.LayerSlashBlade;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.fml.event.IModBusEvent;

import java.util.function.Function;

/**
 * 模组总线事件：让扩展注册自己的刀身渲染层。
 * <p>
 * 在 {@code FMLClientSetupEvent} 里由 {@code ClientHandler} 发出（1.20.1 没有
 * {@code SlashBlade.MOD_EVENT_BUS} 字段，改用 {@code FMLJavaModLoadingContext} 的 mod bus）。
 */
public class LayerSlashBladeInitEvent extends Event implements IModBusEvent {

    public LayerSlashBladeInitEvent() {
    }

    /**
     * @param comboRoot 该层负责的连招根
     * @param factory   用父渲染器构造该层的工厂
     */
    public void register(ResourceLocation comboRoot,
            Function<RenderLayerParent<? extends LivingEntity, ? extends EntityModel<? extends LivingEntity>>, LayerSlashBlade<? extends LivingEntity, ? extends EntityModel<? extends LivingEntity>>> factory) {
        LayerSlashBladeRegistry.register(comboRoot, factory);
    }
}
