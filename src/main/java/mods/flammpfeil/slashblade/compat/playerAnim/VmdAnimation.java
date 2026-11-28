package mods.flammpfeil.slashblade.compat.playerAnim;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.core.util.Vec3f;
import jp.nyatla.nymmd.MmdException;
import jp.nyatla.nymmd.MmdMotionPlayerGL2;
import jp.nyatla.nymmd.MmdPmdModelMc;
import jp.nyatla.nymmd.MmdVmdMotionMc;
import jp.nyatla.nymmd.core.PmdBone;
import jp.nyatla.nymmd.types.MmdVector3;
import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.client.renderer.model.BladeMotionManager;
import mods.flammpfeil.slashblade.registry.combo.motion.RootMotionApplier;
import mods.flammpfeil.slashblade.registry.combo.motion.RootMotionManager;
import mods.flammpfeil.slashblade.registry.combo.motion.RootMotionSettings;
import mods.flammpfeil.slashblade.registry.combo.motion.RootMotionTrack;
import mods.flammpfeil.slashblade.util.TimeValueHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * MMD（VMD/PMD）驱动的玩家动画实现。
 * <p>
 * 继承 {@link PlayerAnimationBase} 以获得与格式无关的播放状态机（倍速、区间、循环、采样缓存、
 * 四肢/躯干/头部混合开关、根骨骼位移配置与克隆模板）；本类只负责把 {@code body} 等骨骼的
 * 关键帧姿态换算成 playeranimator 需要的位移/欧拉角，并从 {@code body} 位移中扣掉已经被
 * {@link RootMotionApplier} 提取到实体世界坐标的那一部分。
 */
public class VmdAnimation extends PlayerAnimationBase {
    @Nullable
    static final MmdPmdModelMc alex;

    @Nullable
    static final MmdMotionPlayerGL2 motionPlayer;

    static {
        MmdPmdModelMc tmpAlex = null;
        try {
            tmpAlex = new MmdPmdModelMc(new ResourceLocation(SlashBlade.MODID, "model/pa/alex.pmd"));
        } catch (IOException | MmdException e) {
            SlashBlade.LOGGER.warn(e);
        }
        alex = tmpAlex;

        MmdMotionPlayerGL2 tmpMp = null;
        if (alex != null) {
            tmpMp = new MmdMotionPlayerGL2();
            try {
                tmpMp.setPmd(alex);
            } catch (MmdException e) {
                SlashBlade.LOGGER.warn(e);
            }
        }
        motionPlayer = tmpMp;
    }

    /**
     * 渲染层（经过 {@code LivingEntityRenderer} {@code 0.9375} 缩放后）1 个 VMD 坐标单位对应的世界格数：
     * {@code (2.0 / 16.0) * 0.9375 = 0.1171875}。
     */
    private static final double BODY_VMD_TO_SETUP_SCALE = RootMotionSettings.VMD_TO_BLOCK_SCALE;

    /**
     * MMD {@code alex.pmd} / {@code bladeholder.pmd} 颈部 {@code body} 轴心（{@code 12.0 VMD = 1.40625}）
     * 与 {@code PlayerRendererMixin} 腰部旋转中心（{@code Y = 0.70}）在 {@code setupRotations} 空间的力臂差。
     */
    private static final double BODY_PIVOT_LEVER_ARM = 12.0D * BODY_VMD_TO_SETUP_SCALE - 0.70D;

    static private Map<String, String> initNamemap() {
        Map<String, String> map = Maps.newHashMap();
        map.put("leftArm", "left arm");
        map.put("rightArm", "right arm");
        map.put("leftLeg", "left leg");
        map.put("rightLeg", "right leg");
        return map;
    }

    static final Map<String, String> nameMap = initNamemap();

    static final List<String> arms = Lists.newArrayList("leftArm", "rightArm");
    static final List<String> legs = Lists.newArrayList("leftLeg", "rightLeg");

    private final Vector3d rmBaseBuf = new Vector3d();
    private final Vector3d rmPrevBuf = new Vector3d();
    private final Vector3d rmCurrBuf = new Vector3d();
    private final Vector3d rmOutBuf = new Vector3d();
    private final Vector3d rmWindowBuf = new Vector3d();

    /**
     * 是否已经成功向 {@link MmdMotionPlayerGL2} 注入过 VMD（1.20.1 的 nymmd 没有 {@code hasVmdMotion()} 查询）。
     */
    private boolean hasVmd = false;

    public VmdAnimation(ResourceLocation loc, double start, double end, boolean loop) {
        super(loc, start, end, loop);
    }

    @Override
    public VmdAnimation getClone() {
        return (VmdAnimation) super.getClone();
    }

    @Override
    protected VmdAnimation createClone() {
        return new VmdAnimation(this.loc, this.start, this.end, this.loop);
    }

    @Override
    public Vec3f get3DTransform(String modelName, TransformType type, float tickDelta,
                                Vec3f value0) {
        this.setupAnim(tickDelta);

        float finalizeScale = 2.0F;

        if (motionPlayer == null) {
            return value0;
        }

        String boneName = modelName;
        if (nameMap.containsKey(modelName)) {
            boneName = nameMap.get(modelName);
        }

        PmdBone bone = motionPlayer.getBoneByName(boneName);

        if (bone != null) {
            switch (type) {
                case POSITION: {
                    MmdVector3 org = bone.m_vec3Position;
                    if ("body".equals(modelName)) {
                        double vx = org.x;
                        double vy = org.y;
                        double vz = org.z;
                        if (this.computeExtractedRootMotionVmd(tickDelta, this.rmOutBuf)) {
                            vx -= this.rmOutBuf.x;
                            vy -= this.rmOutBuf.y;
                            vz -= this.rmOutBuf.z;
                        }
                        // 在 setupRotations 空间中：后续 LivingEntityRenderer 会乘 S(-0.9375, -0.9375, +0.9375)，
                        // 故 X 轴需取反以与部件/刀模同向，同时补偿 MMD 颈部轴心到 PlayerRendererMixin 腰部轴心的旋转位移差。
                        Quaterniond qt = new Quaterniond(
                            bone.m_vec4Rotate.x,
                            bone.m_vec4Rotate.y,
                            bone.m_vec4Rotate.z,
                            bone.m_vec4Rotate.w
                        );
                        Vector3d rotEuler = QuaternionToEulerZYX(qt);
                        double sa = Math.sin(rotEuler.x);
                        double ca = Math.cos(rotEuler.x);
                        double sb = Math.sin(-rotEuler.y);
                        double cb = Math.cos(-rotEuler.y);
                        double sc = Math.sin(-rotEuler.z);
                        double cc = Math.cos(-rotEuler.z);
                        double pivotCompX = -BODY_PIVOT_LEVER_ARM * (sa * sb * cc - ca * sc);
                        double pivotCompY = BODY_PIVOT_LEVER_ARM * (1.0D - (sa * sb * sc + ca * cc));
                        double pivotCompZ = -BODY_PIVOT_LEVER_ARM * (sa * cb);
                        float tx = (float) (-vx * BODY_VMD_TO_SETUP_SCALE + pivotCompX) + value0.getX();
                        float ty = (float) (vy * BODY_VMD_TO_SETUP_SCALE + pivotCompY) + value0.getY();
                        float tz = (float) (vz * BODY_VMD_TO_SETUP_SCALE + pivotCompZ) + value0.getZ();
                        return new Vec3f(tx, ty, tz);
                    } else {
                        Vector3f tmp = new Vector3f(org.x, org.y, org.z).mul(1.0F, -1.0F, 1.0F).mul(finalizeScale);
                        Vec3f basePivot = this.resolvePositionBase(modelName, value0);
                        return new Vec3f(
                            tmp.x + basePivot.getX(),
                            tmp.y + basePivot.getY(),
                            tmp.z + basePivot.getZ()
                        );
                    }
                }
                case ROTATION: {
                    Quaterniond qt = new Quaterniond(
                        bone.m_vec4Rotate.x,
                        bone.m_vec4Rotate.y,
                        bone.m_vec4Rotate.z,
                        bone.m_vec4Rotate.w
                    );
                    Vector3d tmp = QuaternionToEulerZYX(qt);

                    if ("body".equals(modelName)) {
                        tmp = tmp.mul(1, -1, -1);
                    } else {
                        tmp = tmp.mul(-1, 1, -1);
                    }

                    if (this.shouldBlendRotation(modelName)) {
                        tmp.add(value0.getX(), value0.getY(), value0.getZ());
                    }
                    return new Vec3f((float) tmp.x, (float) tmp.y, (float) tmp.z);
                }
                default:
                    break;
            }
        }

        return value0;
    }

    /**
     * 判断指定部件在 {@link TransformType#ROTATION} 上是否叠加原版 {@code HumanoidModel.setupAnim} 的旋转量。
     */
    protected boolean shouldBlendRotation(String modelName) {
        if ("torso".equals(modelName)) {
            return this.blendTorso;
        }
        if ("head".equals(modelName)) {
            return this.blendHead;
        }
        if (!this.blendArms && arms.contains(modelName)) {
            return false;
        }
        return this.blendLegs || !legs.contains(modelName);
    }

    /**
     * 获取指定部件在 {@link TransformType#POSITION} 上的基准轴心坐标（像素单位）。
     * <p>
     * 当对应部位关闭原版混合时，使用 {@code PlayerModelMixin.setDefaultPivot()} 定义的纯净默认轴心，
     * 防止原版潜行（{@code crouching}）或左键挥刀（{@code setupAttackAnimation}）污染躯干与肩髋位置。
     */
    protected Vec3f resolvePositionBase(String modelName, Vec3f fallback) {
        return switch (modelName) {
            case "torso" -> this.blendTorso ? fallback : Vec3f.ZERO;
            case "head" -> this.blendHead ? fallback : Vec3f.ZERO;
            case "rightArm" -> this.blendArms ? fallback : new Vec3f(-5.0F, 2.0F, 0.0F);
            case "leftArm" -> this.blendArms ? fallback : new Vec3f(5.0F, 2.0F, 0.0F);
            case "rightLeg" -> this.blendLegs ? fallback : new Vec3f(-1.9F, 12.0F, 0.1F);
            case "leftLeg" -> this.blendLegs ? fallback : new Vec3f(1.9F, 12.0F, 0.1F);
            default -> fallback;
        };
    }

    /**
     * 计算当前渲染子帧下已被 {@link RootMotionApplier} 提取到实体世界坐标 {@code lerp(pt, xo, x)} 中的
     * VMD {@code body} 位移量，供渲染层精确抵消，保证跨子状态切换与任意子帧零跳变。
     *
     * @param tickDelta 渲染子帧插值因子 [0, 1]（未乘倍速）
     * @param dest      写入要从 {@code bone.m_vec3Position} 中减去的 VMD 位移
     * @return 若存在需抵消的根骨骼位移则返回 {@code true}
     */
    protected boolean computeExtractedRootMotionVmd(float tickDelta, Vector3d dest) {
        RootMotionSettings rm = this.rootMotionSettings;
        if (!rm.hasActiveAxis()) {
            return false;
        }
        ResourceLocation trackLoc = rm.motionLoc() != null ? rm.motionLoc() : this.loc;
        RootMotionTrack track = RootMotionManager.getInstance().getTrack(trackLoc, rm.boneName());
        if (track.isEmpty()) {
            return false;
        }

        double pt = Mth.clamp(tickDelta, 0.0F, 1.0F);
        LivingEntity bound = this.getBoundEntity();
        if (bound != null && RootMotionApplier.getInstance().getClientSampledFrameWindow(bound, this.rmWindowBuf)) {
            double originFrame = this.rmWindowBuf.x;
            double prevFrame = this.rmWindowBuf.y;
            double currFrame = this.rmWindowBuf.z;
            this.latchedVisualOriginFrame = originFrame;
            if (this.loop && currFrame < prevFrame) {
                track.sampleVmdPosition(originFrame, this.rmBaseBuf);
                track.sampleVmdPosition(currFrame, this.rmCurrBuf);
                this.rmCurrBuf.sub(this.rmBaseBuf, dest);
            } else {
                track.sampleVmdPosition(originFrame, this.rmBaseBuf);
                track.sampleVmdPosition(prevFrame, this.rmPrevBuf);
                track.sampleVmdPosition(currFrame, this.rmCurrBuf);
                this.rmPrevBuf.sub(this.rmBaseBuf);
                this.rmCurrBuf.sub(this.rmBaseBuf);
                this.rmPrevBuf.lerp(this.rmCurrBuf, pt, dest);
            }
        } else {
            double startFrame = rm.resolveStartFrame(this.start);
            double originFrame = !Double.isNaN(this.latchedVisualOriginFrame)
                ? this.latchedVisualOriginFrame
                : rm.resolveVisualOriginFrame(startFrame);
            double endFrame = rm.resolveEndFrame(this.end);
            double clipSpanFrames = Math.abs(endFrame - startFrame);
            double currAnimTicks = Math.max(0.0D, this.currentTick);
            double prevAnimTicks = Math.max(0.0D, currAnimTicks - this.speed);
            computeInterpolatedExtractedBodyVmd(
                track,
                originFrame,
                startFrame,
                clipSpanFrames,
                this.loop,
                prevAnimTicks,
                currAnimTicks,
                pt,
                this.rmBaseBuf,
                this.rmPrevBuf,
                this.rmCurrBuf,
                dest
            );
        }

        dest.set(
            rm.applyX() ? dest.x : 0.0D,
            rm.applyY() ? dest.y : 0.0D,
            rm.applyZ() ? dest.z : 0.0D
        );
        return true;
    }

    /**
     * 计算当前渲染子帧下实体物理线性插值 {@code lerp(partialTicks, prevTick, currTick)} 对应的已提取 VMD 位移。
     */
    public static void computeInterpolatedExtractedBodyVmd(
        RootMotionTrack track,
        double startFrame,
        double clipSpanFrames,
        boolean loop,
        double prevAnimTicks,
        double currAnimTicks,
        double partialTicks,
        Vector3d baseScratch,
        Vector3d prevScratch,
        Vector3d currScratch,
        Vector3d dest
    ) {
        computeInterpolatedExtractedBodyVmd(
            track,
            startFrame,
            startFrame,
            clipSpanFrames,
            loop,
            prevAnimTicks,
            currAnimTicks,
            partialTicks,
            baseScratch,
            prevScratch,
            currScratch,
            dest
        );
    }

    /**
     * 计算指定视觉基准帧 {@code originFrame} 下当前渲染子帧对应的已提取 VMD 位移。
     */
    public static void computeInterpolatedExtractedBodyVmd(
        RootMotionTrack track,
        double originFrame,
        double startFrame,
        double clipSpanFrames,
        boolean loop,
        double prevAnimTicks,
        double currAnimTicks,
        double partialTicks,
        Vector3d baseScratch,
        Vector3d prevScratch,
        Vector3d currScratch,
        Vector3d dest
    ) {
        track.sampleVmdPosition(originFrame, baseScratch);
        double prevFrame = RootMotionApplier.resolveSampleFrame(
            startFrame,
            clipSpanFrames,
            track.getMaxVmdFrame(),
            prevAnimTicks,
            loop
        );
        double currFrame = RootMotionApplier.resolveSampleFrame(
            startFrame,
            clipSpanFrames,
            track.getMaxVmdFrame(),
            currAnimTicks,
            loop
        );
        if (loop && currFrame < prevFrame) {
            track.sampleVmdPosition(currFrame, currScratch);
            currScratch.sub(baseScratch, dest);
            return;
        }
        track.sampleVmdPosition(prevFrame, prevScratch);
        track.sampleVmdPosition(currFrame, currScratch);
        prevScratch.sub(baseScratch);
        currScratch.sub(baseScratch);
        prevScratch.lerp(currScratch, Mth.clamp(partialTicks, 0.0D, 1.0D), dest);
    }

    /**
     * 推进 MMD 骨骼姿态。
     * <p>
     * 对 VMD 数据做防护：{@code maxFrame} 非法（NaN/负值/0）时按 0 处理，时间戳统一钳制在
     * {@code [0, eofTime]} 区间内，避免非法关键帧导致骨骼矩阵出现 NaN 而污染整条渲染链。
     */
    @Override
    protected void updateAnimation(float tickDelta) {
        if (motionPlayer == null) {
            return;
        }

        MmdMotionPlayerGL2 mmp = motionPlayer;

        double eofTime = 0.0D;
        MmdVmdMotionMc motion = BladeMotionManager.getInstance().getMotion(this.loc);
        if (motion != null) {
            try {
                mmp.setVmd(motion);
                this.hasVmd = true;
                double maxFrame = motion.getMaxFrame();
                if (Double.isFinite(maxFrame) && maxFrame > 0.0D) {
                    eofTime = TimeValueHelper.getMSecFromFrames((float) maxFrame);
                }
            } catch (Exception e) {
                SlashBlade.LOGGER.warn(e);
            }
        } else if (!this.hasVmd) {
            return;
        }

        double animTicks = this.currentTick + (double) tickDelta;
        if (!Double.isFinite(animTicks)) {
            animTicks = 0.0D;
        }
        animTicks = Math.max(0.0D, animTicks);

        double time = TimeValueHelper.getMSecFromTicks((float) animTicks);
        if (!this.loop) {
            double clipSpanMs = TimeValueHelper.getMSecFromFrames((float) Math.abs(this.end - this.start));
            if (Double.isFinite(clipSpanMs) && clipSpanMs > 0.0D) {
                time = Math.min(clipSpanMs, time);
            }
        }
        if (eofTime > 0.0D) {
            time = Math.min(eofTime, time);
        }
        time = Math.max(0.0D, time);
        time = TimeValueHelper.getMSecFromFrames((float) this.start) + time;

        try {
            mmp.updateMotionBones((float) time);
        } catch (MmdException e) {
            SlashBlade.LOGGER.warn(e);
        }
    }

    /**
     * 将四元数换算为 ZYX 顺序欧拉角（弧度）。
     *
     * @param qt 四元数
     * @return ZYX 欧拉角
     */
    Vector3d QuaternionToEulerZYX(Quaterniond qt) {
        Vector3d tmp = new Vector3d();

        double lenSq = qt.lengthSquared();
        if (!Double.isFinite(lenSq) || lenSq <= 1.0e-12D) {
            return tmp;
        }
        Quaterniond normalizedQt = qt.normalize();

        double wx = normalizedQt.w * normalizedQt.x;
        double wy = normalizedQt.w * normalizedQt.y;
        double wz = normalizedQt.w * normalizedQt.z;
        double xx = normalizedQt.x * normalizedQt.x;
        double xy = normalizedQt.x * normalizedQt.y;
        double xz = normalizedQt.x * normalizedQt.z;
        double yy = normalizedQt.y * normalizedQt.y;
        double yz = normalizedQt.y * normalizedQt.z;
        double zz = normalizedQt.z * normalizedQt.z;

        double m00 = 1.0 - 2.0 * (yy + zz);
        double m01 = 2.0 * (xy + wz);
        double m02 = 2.0 * (xz - wy);
        double m12 = 2.0 * (yz + wx);
        double m22 = 1.0 - 2.0 * (xx + yy);

        tmp.z = Math.atan2(m01, m00);
        tmp.y = Math.asin(Mth.clamp(-m02, -1.0D, 1.0D));
        tmp.x = Math.atan2(m12, m22);

        return tmp;
    }
}
