package mods.flammpfeil.slashblade.event.client;

import mods.flammpfeil.slashblade.client.renderer.entity.SlashEffectRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.fml.event.IModBusEvent;

/**
 * 模组总线事件：让扩展注册自己的斩击特效渲染消费者。
 * <p>
 * 由 {@code ClientHandler} 在 {@code FMLClientSetupEvent} 里投递。
 */
@OnlyIn(Dist.CLIENT)
public class SlashEffectRenderConsumerInitEvent extends Event implements IModBusEvent {

    public SlashEffectRenderConsumerInitEvent() {
    }

    public void register(ResourceLocation id, SlashEffectRenderer.SlashEffectRenderConsumer consumer) {
        SlashEffectRenderConsumerRegistry.register(id, consumer);
    }
}
