package mods.flammpfeil.slashblade.registry.combo.motion;

import jp.nyatla.nymmd.types.BoneKeyFrame;
import jp.nyatla.nymmd.types.MotionData;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;

/**
 * 预解析的单个骨骼（如 {@code "body"}）VMD 位移关键帧轨道。
 * <p>
 * 纯双端安全数据对象，不引用任何客户端渲染类或 OpenGL 资源；
 * 支持任意浮点帧号的二分查找与分段线性插值（与 {@link MotionData} 插值语义严格一致），
 * 用于服务端/客户端每 tick 物理位移差分计算以及客户端渲染帧的子 tick 非线性残差抵消。
 */
public class RootMotionTrack {
    /**
     * 空轨道常量：任意帧采样均返回零向量。
     */
    public static final RootMotionTrack EMPTY = new RootMotionTrack(
        new float[]{0.0F},
        new float[]{0.0F},
        new float[]{0.0F},
        new float[]{0.0F},
        0.0F
    );

    /**
     * 单调递增的关键帧帧号数组。
     */
    protected final float[] frameNos;

    /**
     * 对应关键帧的 VMD X 轴坐标数组。
     */
    protected final float[] posX;

    /**
     * 对应关键帧的 VMD Y 轴坐标数组。
     */
    protected final float[] posY;

    /**
     * 对应关键帧的 VMD Z 轴坐标数组。
     */
    protected final float[] posZ;

    /**
     * 所属 VMD 文件的最大帧号（用于与 {@code VmdAnimation} 的 {@code eofTime} 截断规则对齐）。
     */
    protected final float maxVmdFrame;

    /**
     * 构造关键帧位移轨道。
     *
     * @param frameNos    单调递增的帧号数组
     * @param posX        X 坐标数组
     * @param posY        Y 坐标数组
     * @param posZ        Z 坐标数组
     * @param maxVmdFrame 所属 VMD 文件的最大帧号
     */
    public RootMotionTrack(float[] frameNos, float[] posX, float[] posY, float[] posZ, float maxVmdFrame) {
        this.frameNos = frameNos;
        this.posX = posX;
        this.posY = posY;
        this.posZ = posZ;
        this.maxVmdFrame = maxVmdFrame;
    }

    /**
     * 从 NyMmd {@link MotionData} 提取不可变位移轨道。
     *
     * @param motionData  指定骨骼的原始 VMD 动画数据
     * @param maxVmdFrame 所属 VMD 文件的最大帧号
     * @return 提取后的轻量级位移轨道
     */
    public static RootMotionTrack fromMotionData(MotionData motionData, float maxVmdFrame) {
        int count = motionData.ulNumKeyFrames;
        BoneKeyFrame[] keys = motionData.pKeyFrames;
        if (count <= 0 || keys == null || keys.length == 0) {
            return EMPTY;
        }
        // VMD 数据防护（PR#220 教训 4）：只接纳帧号有限的关键帧，负帧号钳制到 0；
        // 关键帧数与数组长度不一致时以较小者为准，杜绝越界读。
        int n = Math.min(count, keys.length);
        List<Integer> valid = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            BoneKeyFrame kf = keys[i];
            if (kf == null || kf.vec3Position == null || !Float.isFinite(kf.fFrameNo)) {
                continue;
            }
            valid.add(i);
        }
        if (valid.isEmpty()) {
            return EMPTY;
        }
        valid.sort((a, b) -> Float.compare(keys[a].fFrameNo, keys[b].fFrameNo));

        int m = valid.size();
        float[] frames = new float[m];
        float[] xs = new float[m];
        float[] ys = new float[m];
        float[] zs = new float[m];
        for (int i = 0; i < m; i++) {
            BoneKeyFrame kf = keys[valid.get(i)];
            // 钳制后的帧号仍保持单调不减，二分查找前提不被破坏。
            frames[i] = Math.max(0.0F, kf.fFrameNo);
            xs[i] = kf.vec3Position.x;
            ys[i] = kf.vec3Position.y;
            zs[i] = kf.vec3Position.z;
        }
        return new RootMotionTrack(frames, xs, ys, zs, Math.max(maxVmdFrame, frames[m - 1]));
    }

    /**
     * 判断当前轨道是否为空（不含有效位移数据）。
     *
     * @return 为空或全零单帧时返回 {@code true}
     */
    public boolean isEmpty() {
        return this.equals(EMPTY) || this.frameNos.length == 0;
    }

    /**
     * 获取所属 VMD 文件的最大帧号。
     *
     * @return 最大帧号
     */
    public float getMaxVmdFrame() {
        return this.maxVmdFrame;
    }

    /**
     * 在给定浮点帧号处对 VMD 原始骨骼坐标进行分段线性插值，并写入复用缓冲区（零堆分配）。
     *
     * @param frame 待采样的 VMD 浮点帧号
     * @param dest  输出向量（写入 VMD 原始坐标系下的 {@code x, y, z}）
     * @return {@code dest} 自身
     */
    public Vector3d sampleVmdPosition(double frame, Vector3d dest) {
        int n = this.frameNos.length;
        if (n == 0) {
            return dest.set(0.0D, 0.0D, 0.0D);
        }
        if (!Double.isFinite(frame)) {
            // 非法采样帧（NaN/Inf）退化为首帧，避免 NaN 传播到实体坐标。
            return dest.set(this.posX[0], this.posY[0], this.posZ[0]);
        }
        if (n == 1 || frame <= (double) this.frameNos[0]) {
            return dest.set(this.posX[0], this.posY[0], this.posZ[0]);
        }
        float f = (float) frame;
        if (f >= this.frameNos[n - 1]) {
            return dest.set(this.posX[n - 1], this.posY[n - 1], this.posZ[n - 1]);
        }

        int low = 0;
        int high = n - 1;
        while (low + 1 < high) {
            int mid = (low + high) >>> 1;
            if (this.frameNos[mid] <= f) {
                low = mid;
            } else {
                high = mid;
            }
        }

        float t0 = this.frameNos[low];
        float t1 = this.frameNos[high];
        double span = t1 - t0;
        if (span <= 1.0e-7D) {
            return dest.set(this.posX[high], this.posY[high], this.posZ[high]);
        }
        double alpha = ((double) f - (double) t0) / span;
        double x = (double) this.posX[low] + ((double) this.posX[high] - (double) this.posX[low]) * alpha;
        double y = (double) this.posY[low] + ((double) this.posY[high] - (double) this.posY[low]) * alpha;
        double z = (double) this.posZ[low] + ((double) this.posZ[high] - (double) this.posZ[low]) * alpha;
        return dest.set(x, y, z);
    }

    /**
     * 计算区间 {@code [frame0, frame1]} 在 VMD 原始坐标系下的增量位移，并转换为实体局部方块位移。
     * <p>
     * 坐标轴映射遵循 {@code VmdAnimation} 的真实渲染几何关系：
     * <ul>
     *     <li>{@code +dx_vmd} → 角色左侧（{@code localLeft = +VMD_TO_BLOCK_SCALE * dx}）</li>
     *     <li>{@code +dy_vmd} → 世界向上（{@code localUp = +VMD_TO_BLOCK_SCALE * dy}）</li>
     *     <li>{@code -dz_vmd} → 角色正前方（{@code localForward = -VMD_TO_BLOCK_SCALE * dz}）</li>
     * </ul>
     *
     * @param frame0   区间起始帧号
     * @param frame1   区间结束帧号
     * @param settings 根位移轴开关与缩放配置
     * @return 实体局部坐标系下的位移向量 {@code (localLeft, localUp, localForward)}（单位：方块）
     */
    public Vec3 sampleLocalBlockDelta(double frame0, double frame1, RootMotionSettings settings) {
        if (this.isEmpty() || !settings.hasActiveAxis()) {
            return Vec3.ZERO;
        }
        Vector3d p0 = this.sampleVmdPosition(frame0, new Vector3d());
        Vector3d p1 = this.sampleVmdPosition(frame1, new Vector3d());
        double unitScale = RootMotionSettings.VMD_TO_BLOCK_SCALE * (double) settings.scale();

        double dLeft = settings.applyX() ? (p1.x - p0.x) * unitScale : 0.0D;
        double dUp = settings.applyY() ? (p1.y - p0.y) * unitScale : 0.0D;
        double dForward = settings.applyZ() ? -(p1.z - p0.z) * unitScale : 0.0D;
        return new Vec3(dLeft, dUp, dForward);
    }

    /**
     * 将实体局部坐标系下的位移 {@code (localLeft, localUp, localForward)} 按水平偏航角旋转至 Minecraft 世界坐标系。
     * <p>
     * 在 Minecraft 世界坐标中，偏航角 {@code yawDeg} 对应的正前方单位向量为
     * {@code (-sin(yaw), 0, cos(yaw))}，正左方单位向量为 {@code (cos(yaw), 0, sin(yaw))}。
     *
     * @param localDelta 实体局部增量 {@code (localLeft, localUp, localForward)}
     * @param yawDeg     水平偏航角（角度制）
     * @return 世界坐标系下的位移向量 {@code (dx, dy, dz)}
     */
    public static Vec3 rotateLocalToWorld(Vec3 localDelta, float yawDeg) {
        if (localDelta.lengthSqr() <= 1.0e-12D) {
            return Vec3.ZERO;
        }
        double rad = Math.toRadians(yawDeg);
        double sin = Math.sin(rad);
        double cos = Math.cos(rad);
        double left = localDelta.x;
        double up = localDelta.y;
        double forward = localDelta.z;

        double worldX = forward * (-sin) + left * cos;
        double worldZ = forward * cos + left * sin;
        return new Vec3(worldX, up, worldZ);
    }
}
