package mods.flammpfeil.slashblade.registry.combo.motion;

import jp.nyatla.nymmd.MmdException;
import jp.nyatla.nymmd.MmdVmdMotion_BasicClass;
import jp.nyatla.nymmd.types.MotionData;
import mods.flammpfeil.slashblade.SlashBlade;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;

import javax.annotation.Nullable;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 双端通用的动画根骨骼位移（Root Motion）数据解析与缓存管理器。
 * <p>
 * 物理服务端与客户端共享同一套纯 Java VMD 解析器（{@link MmdVmdMotion_BasicClass}），
 * 不依赖任何 {@code net.minecraft.client.**} 类：
 * <ul>
 *     <li>在物理服务端或客户端未注入资源提供器时，直接通过 NeoForge {@link ModList} 定位各模组 JAR/目录内的
 *     {@code assets/<namespace>/<path>} 流；</li>
 *     <li>在物理客户端启动及资源包重载时，可额外绑定客户端 {@code ResourceManager} 流提供器以支持材质/资源包覆盖。</li>
 * </ul>
 */
public class RootMotionManager {
    /**
     * 默认玩家全身动画 VMD 资源位置（当 {@link RootMotionSettings#motionLoc()} 未显式指定时使用）。
     */
    public static final ResourceLocation DEFAULT_PLAYER_MOTION = SlashBlade.prefix("model/pa/player_motion.vmd");
    
    private static final class SingletonHolder {
        private static final RootMotionManager INSTANCE = new RootMotionManager();
    }
    
    /**
     * 获取全局单例。
     *
     * @return {@link RootMotionManager} 单例
     */
    public static RootMotionManager getInstance() {
        return SingletonHolder.INSTANCE;
    }
    
    /**
     * 按 VMD 资源位置缓存的骨骼位移轨道映射表：{@code vmdLocation -> (boneName -> RootMotionTrack)}。
     */
    protected final Map<ResourceLocation, Map<String, RootMotionTrack>> vmdTrackCache = new ConcurrentHashMap<>();
    
    /**
     * 可选的优先资源输入流打开器（客户端可注入 {@code ResourceManager} 以支持外部资源包覆盖）。
     */
    @Nullable
    protected volatile Function<ResourceLocation, InputStream> overrideStreamOpener = null;
    
    /**
     * 构造管理器实例。
     */
    protected RootMotionManager() {
    }
    
    /**
     * 设置可选的资源流覆盖提供器（例如客户端资源管理器），并清空现有缓存。
     *
     * @param opener 输入流提供函数；无覆盖资源时可返回 {@code null}
     */
    public void setOverrideStreamOpener(@Nullable Function<ResourceLocation, InputStream> opener) {
        this.overrideStreamOpener = opener;
        this.reload();
    }
    
    /**
     * 清空所有已缓存的根骨骼位移轨道（在资源包重载等时机调用）。
     */
    public void reload() {
        this.vmdTrackCache.clear();
    }
    
    /**
     * 获取指定配置对应的根骨骼位移轨道。
     *
     * @param settings 根位移配置
     * @return 对应的 {@link RootMotionTrack}；若资源不存在或不含目标骨骼则返回 {@link RootMotionTrack#EMPTY}
     */
    public RootMotionTrack getTrack(RootMotionSettings settings) {
        ResourceLocation loc = settings.motionLoc() != null ? settings.motionLoc() : DEFAULT_PLAYER_MOTION;
        return this.getTrack(loc, settings.boneName());
    }
    
    /**
     * 获取指定 VMD 资源中特定骨骼的位移轨道。
     *
     * @param vmdLoc   VMD 资源位置
     * @param boneName 骨骼名称（如 {@code "body"}）
     * @return 对应的 {@link RootMotionTrack}；未命中时返回 {@link RootMotionTrack#EMPTY}
     */
    public RootMotionTrack getTrack(ResourceLocation vmdLoc, String boneName) {
        Map<String, RootMotionTrack> boneMap = this.vmdTrackCache.computeIfAbsent(vmdLoc, this::loadVmdTracks);
        return boneMap.getOrDefault(boneName, RootMotionTrack.EMPTY);
    }
    
    /**
     * 解析单个 VMD 文件内的全部骨骼位移轨道。
     *
     * @param vmdLoc VMD 资源位置
     * @return 不可变的 {@code boneName -> RootMotionTrack} 映射表
     */
    protected Map<String, RootMotionTrack> loadVmdTracks(ResourceLocation vmdLoc) {
        try (InputStream stream = this.openAssetStream(vmdLoc)) {
            if (stream == null) {
                SlashBlade.LOGGER.warn("Root motion VMD resource not found: {}", vmdLoc);
                return Collections.emptyMap();
            }
            MmdVmdMotion_BasicClass vmd = new MmdVmdMotion_BasicClass(stream);
            MotionData[] motionArray = vmd.refMotionDataArray();
            if (motionArray == null || motionArray.length == 0) {
                return Collections.emptyMap();
            }
            float maxFrame = vmd.getMaxFrame();
            return Arrays.stream(motionArray)
                .filter(md -> md != null && md.szBoneName != null && md.ulNumKeyFrames > 0)
                .collect(Collectors.toUnmodifiableMap(
                    md -> md.szBoneName,
                    md -> RootMotionTrack.fromMotionData(md, maxFrame),
                    (a, b) -> b
                ));
        } catch (IOException | MmdException | RuntimeException e) {
            SlashBlade.LOGGER.warn("Failed to parse root motion VMD {}: {}", vmdLoc, e.getMessage(), e);
            return Collections.emptyMap();
        }
    }
    
    /**
     * 打开双端安全的资源输入流：优先尝试可选的覆盖提供器，回退扫描已加载模组容器与类路径。
     *
     * @param loc 资源位置
     * @return 缓冲后的输入流；未找到时返回 {@code null}
     * @throws IOException IO 读取异常
     */
    @Nullable
    protected InputStream openAssetStream(ResourceLocation loc) throws IOException {
        Function<ResourceLocation, InputStream> opener = this.overrideStreamOpener;
        if (opener != null) {
            InputStream overridden = opener.apply(loc);
            if (overridden != null) {
                return new BufferedInputStream(overridden);
            }
        }
        
        String relPath = "assets/" + loc.getNamespace() + "/" + loc.getPath();
        ModList modList = ModList.get();
        if (modList != null) {
            IModFileInfo directInfo = modList.getModFileById(loc.getNamespace());
            if (directInfo != null) {
                Path candidate = directInfo.getFile().findResource(relPath);
                if (Files.isRegularFile(candidate)) {
                    return new BufferedInputStream(Files.newInputStream(candidate));
                }
            }
            for (IModFileInfo fileInfo : modList.getModFiles()) {
                Path candidate = fileInfo.getFile().findResource(relPath);
                if (Files.isRegularFile(candidate)) {
                    return new BufferedInputStream(Files.newInputStream(candidate));
                }
            }
        }
        
        InputStream cpStream = SlashBlade.class.getClassLoader().getResourceAsStream(relPath);
        return cpStream != null ? new BufferedInputStream(cpStream) : null;
    }
}
