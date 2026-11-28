package mods.flammpfeil.slashblade.client.renderer.model;

import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import mods.flammpfeil.slashblade.SlashBlade;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.concurrent.Executors;

/**
 * 运动文件（VMD 等）管理器骨架。
 * <p>
 * 与 1.21.1 对齐的三点：
 * <ol>
 *     <li>缓存有界（{@link #MAX_CACHE_SIZE} 条），避免玩家反复换刀时无限制堆积模型；</li>
 *     <li>加载走固定 1 个 2 线程池异步预热，不占用渲染线程；</li>
 *     <li>默认运动在 reload 时才替换，且仅当新值非 null 才覆盖，避免资源重载失败后渲染直接黑掉。</li>
 * </ol>
 *
 * @param <T> 运动对象类型
 */
public abstract class AbstractBladeMotionManager<T> {

    /** 缓存条目上限。 */
    protected static final int MAX_CACHE_SIZE = 64;
    /** 运动文件加载线程数。 */
    protected static final int LOAD_THREADS = 2;

    @Nullable
    protected T defaultMotion;
    protected LoadingCache<ResourceLocation, T> cache;

    /**
     * 注意：构造期会调用 {@link #loadDefaultMotion()}（动态分派）。子类实现里**不得**访问
     * 自己尚未初始化的实例字段，否则读到的是 null。
     */
    protected AbstractBladeMotionManager() {
        this.defaultMotion = loadDefaultMotion();

        CacheLoader<ResourceLocation, T> loader = new CacheLoader<>() {
            @Override
            public T load(ResourceLocation key) {
                try {
                    T motion = loadMotion(key);
                    if (motion != null) {
                        return motion;
                    }
                } catch (Exception e) {
                    SlashBlade.LOGGER.warn("Failed to load blade motion {}: {}", key, e.getMessage());
                }
                return defaultMotion;
            }
        };

        this.cache = CacheBuilder.newBuilder()
                .maximumSize(MAX_CACHE_SIZE)
                .build(CacheLoader.asyncReloading(loader, Executors.newFixedThreadPool(LOAD_THREADS)));
    }

    /**
     * 解析单个运动文件。
     *
     * @throws Exception 解析失败（由调用方记录并回退默认运动）
     */
    @Nullable
    protected abstract T loadMotion(ResourceLocation key) throws Exception;

    /** 解析默认运动（{@code combostate/motion.vmd}）。 */
    @Nullable
    protected abstract T loadDefaultMotion();

    /** 资源重载：清空缓存，并尝试重建默认运动。 */
    public void reload() {
        this.cache.invalidateAll();
        T reloaded = loadDefaultMotion();
        if (reloaded != null) {
            this.defaultMotion = reloaded;
        }
    }

    /** 取运动；未注册或解析失败时回退默认运动。 */
    @Nullable
    public T getMotion(@Nullable ResourceLocation key) {
        if (key == null) {
            return defaultMotion;
        }
        try {
            T motion = this.cache.get(key);
            return motion != null ? motion : defaultMotion;
        } catch (Exception e) {
            return defaultMotion;
        }
    }
}
