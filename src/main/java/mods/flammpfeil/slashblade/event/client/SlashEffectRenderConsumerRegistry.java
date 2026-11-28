package mods.flammpfeil.slashblade.event.client;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Maps;
import mods.flammpfeil.slashblade.client.renderer.entity.SlashEffectRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.Map;

/**
 * 斩击特效渲染消费者注册表。
 * <p>
 * 1.21.1 由 {@code EntitySlashEffect#getRenderConsumerId()} 指定 id；1.20.1 的实体侧
 * 没有这个字段（本分片不改 {@code entity} 包），改由
 * {@link SlashEffectRenderer#getRenderConsumerId} 按实体类型解析，子类渲染器可覆写。
 */
@OnlyIn(Dist.CLIENT)
public final class SlashEffectRenderConsumerRegistry {

    private static final Map<ResourceLocation, SlashEffectRenderer.SlashEffectRenderConsumer> CONSUMERS = Maps
            .newConcurrentMap();

    private SlashEffectRenderConsumerRegistry() {
    }

    public static void register(ResourceLocation id, SlashEffectRenderer.SlashEffectRenderConsumer consumer) {
        CONSUMERS.put(id, consumer);
    }

    @Nullable
    public static SlashEffectRenderer.SlashEffectRenderConsumer get(@Nullable ResourceLocation id) {
        if (id == null) {
            return null;
        }
        return CONSUMERS.get(id);
    }

    public static SlashEffectRenderer.SlashEffectRenderConsumer getOrDefault(@Nullable ResourceLocation id) {
        return CONSUMERS.getOrDefault(id, SlashEffectRenderer.SlashEffectRenderConsumer.DEFAULT);
    }

    public static Map<ResourceLocation, SlashEffectRenderer.SlashEffectRenderConsumer> getEntries() {
        return ImmutableMap.copyOf(CONSUMERS);
    }
}
