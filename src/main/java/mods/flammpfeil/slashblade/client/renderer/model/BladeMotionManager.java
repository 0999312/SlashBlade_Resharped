package mods.flammpfeil.slashblade.client.renderer.model;

import jp.nyatla.nymmd.MmdException;
import jp.nyatla.nymmd.MmdVmdMotionMc;
import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.init.DefaultResources;
import mods.flammpfeil.slashblade.registry.combo.motion.RootMotionManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import javax.annotation.Nullable;

/**
 * 刀身 VMD 运动管理器（单例）。
 * <p>
 * 只负责「资源定位 → {@link MmdVmdMotionMc}」的解析；缓存与线程模型由
 * {@link AbstractBladeMotionManager} 统一处理。
 */
public class BladeMotionManager extends AbstractBladeMotionManager<MmdVmdMotionMc> {

    private static final class SingletonHolder {
        private static final BladeMotionManager instance = new BladeMotionManager();
    }

    public static BladeMotionManager getInstance() {
        return SingletonHolder.instance;
    }

    private BladeMotionManager() {
        super();
    }

    @Override
    @Nullable
    protected MmdVmdMotionMc loadMotion(ResourceLocation key) throws Exception {
        return new MmdVmdMotionMc(key);
    }

    @Override
    @Nullable
    protected MmdVmdMotionMc loadDefaultMotion() {
        try {
            return new MmdVmdMotionMc(DefaultResources.ExMotionLocation);
        } catch (Exception e) {
            SlashBlade.LOGGER.warn("Failed to load default blade motion: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 纹理图集重建（资源重载）后重新解析运动。
     * <p>
     * 1.20.1 没有 NeoForge 的 {@code TextureAtlasStitchedEvent}，等价物是
     * {@link TextureStitchEvent.Post}；根运动（{@link RootMotionManager}）同样依赖
     * 客户端资源管理器，一并重载，避免两边状态错位。
     */
    @SubscribeEvent
    public void onTextureStitched(TextureStitchEvent.Post event) {
        this.reload();
        RootMotionManager.getInstance().reload();
    }
}
