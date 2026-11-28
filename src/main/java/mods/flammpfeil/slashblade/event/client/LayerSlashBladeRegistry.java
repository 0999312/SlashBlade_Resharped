package mods.flammpfeil.slashblade.event.client;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Maps;
import mods.flammpfeil.slashblade.client.renderer.layers.LayerSlashBlade;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.function.Function;

/**
 * 连招根（comboRoot）→ 刀身渲染层工厂 的注册表。
 * <p>
 * {@code LayerMainBlade#initAsMainLayer()} 会把这里所有条目实例化并绑定到主层上，
 * 之后渲染时按 {@code ISlashBladeState#getComboRoot()} 分派。
 */
public final class LayerSlashBladeRegistry {

    private static final Map<ResourceLocation, Function<RenderLayerParent<? extends LivingEntity, ? extends EntityModel<? extends LivingEntity>>, LayerSlashBlade<? extends LivingEntity, ? extends EntityModel<? extends LivingEntity>>>> LAYERS = Maps
            .newHashMap();

    private LayerSlashBladeRegistry() {
    }

    public static void register(ResourceLocation comboRoot,
            Function<RenderLayerParent<? extends LivingEntity, ? extends EntityModel<? extends LivingEntity>>, LayerSlashBlade<? extends LivingEntity, ? extends EntityModel<? extends LivingEntity>>> factory) {
        LAYERS.put(comboRoot, factory);
    }

    public static Map<ResourceLocation, Function<RenderLayerParent<? extends LivingEntity, ? extends EntityModel<? extends LivingEntity>>, LayerSlashBlade<? extends LivingEntity, ? extends EntityModel<? extends LivingEntity>>>> getEntries() {
        return ImmutableMap.copyOf(LAYERS);
    }

    public static boolean isEmpty() {
        return LAYERS.isEmpty();
    }
}
