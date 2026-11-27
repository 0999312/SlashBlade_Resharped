package mods.flammpfeil.slashblade.event.client;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Maps;
import mods.flammpfeil.slashblade.client.renderer.entity.SlashEffectRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.Map;

@OnlyIn(Dist.CLIENT)
public final class SlashEffectRenderConsumerRegistry {
    private static final Map<ResourceLocation, SlashEffectRenderer.SlashEffectRenderConsumer> CONSUMERS = Maps.newConcurrentMap();
    
    public static void register(ResourceLocation id, SlashEffectRenderer.SlashEffectRenderConsumer consumer) {
        CONSUMERS.put(id, consumer);
    }
    
    @Nullable
    public static SlashEffectRenderer.SlashEffectRenderConsumer get(ResourceLocation id) {
        return CONSUMERS.get(id);
    }
    
    public static SlashEffectRenderer.SlashEffectRenderConsumer getOrDefault(ResourceLocation id) {
        return CONSUMERS.getOrDefault(id, SlashEffectRenderer.SlashEffectRenderConsumer.DEFAULT);
    }
    
    public static Map<ResourceLocation, SlashEffectRenderer.SlashEffectRenderConsumer> getEntries() {
        return ImmutableMap.copyOf(CONSUMERS);
    }
}
