# 1.20.1-1.9.67

本次为 1.9.66 回迁版本的修复更新，重点是锁定崩溃、第一人称渲染与连招抬升。

新增 / Added:
>1. 连招状态广播携带动作时间戳，客户端动画与根运动会话不再瞬间过期；网络协议版本升至 2。
2. 连招点击动作在客户端同步预测执行，抬升类动作（上挑斩、跃升斩）重新有位移。
3. 幻影剑的锁定目标增加有效性校验（存活、同维度、40 格内、可攻击），过期锁定不再把剑引向错误方向。
4. 开发环境依赖改为 CurseForge 上公开可拉取的 Accelerated Rendering 1.0.10.1。

>1. Combo state broadcasts now carry the action timestamp, so client animation and root-motion sessions no longer expire instantly; network protocol bumped to 2.
2. Combo click actions are now predicted on the client, restoring the movement of rising attacks (upper slash, rising star).
3. Summoned swords validate the locked target (alive, same dimension, within 40 blocks, attackable) before homing on it.
4. The dev dependency now uses the publicly fetchable Accelerated Rendering 1.0.10.1 from CurseForge.

修复 / Fixed:
>1. 潜行锁定视角时的每帧空指针崩溃（`getCapability().map()` 在目标为空时抛 `Optional.of(null)`）。
2. 第一人称渲染错位：1.20.1 的手部姿态已是相机空间，去掉多余的朝向旋转后刀回到手边。
3. 动画初始化时通过 `FMLJavaModLoadingContext` 投递模组总线事件的空指针，`playeranimator` 动画注入恢复正常。
4. 五个物品模型的 `overrides` 使用了非法字符串谓词，导致模型加载失败（与原版一致的修复方式：直接移除）。
5. 幻影剑目标点与生成点重合时方向退化为零向量。

>1. Fixed a per-frame null-pointer crash when holding a blade while sneaking to lock on (`getCapability().map()` throwing `Optional.of(null)` on an empty target).
2. Fixed first-person blade misalignment: 1.20.1 already renders the hand in camera space, so the extra yaw rotation was removed.
3. Fixed the null-pointer when posting mod-bus events through `FMLJavaModLoadingContext` during animation init, restoring `playeranimator` injection.
4. Fixed five item models failing to load because their `overrides` used a non-numeric string predicate.
5. Fixed summoned swords degenerating to a zero vector when the target coincides with the spawn point.

# 1.20.1-1.9.66

本次将 1.21.1 分支的功能整体回迁至 1.20.1（Forge 47.4.0 + Capability 体系），并保留 1.20.1 独有的突破动画配方展示。

新增 / Added:
>1. 根运动（Root Motion）：VMD 动画可驱动实体的世界位置，支持循环位移、连续子状态桥接与晚到会话游标处理。
2. 刀姿态空间（Blade Pose Space）与旋转关键帧：渲染层按姿态空间解析动画，刀身、副手与第一人称渲染统一为一套层级。
3. 左键连招：攻击键判定改用 `isActiveAndMatches` + `InputConstants`，键位重绑定后依然生效；挥空、对准方块、右键蓄力期间均可触发连招脉冲。
4. 「不毁」拔刀剑：最大耐久 <= 0 或当前耐久 < 0 视为无耐久，旧存档的负数耐久自动识别并往返保留。
5. `RenderDefinition.first_person_offset`：第一人称下刀渲染位置的偏移。
6. `EntitySlashEffect` 支持自定义渲染器与 `DamageSource`，斩击伤害链路全链路透传伤害来源。
7. JEI：新增斩击奥义（SA）、特殊效果（SE）、妖刀描述、实体掉落四个配方分类。
8. 三个进度触发器：连招状态、斩击奥义、特殊效果生效。
9. 可攻击实体白名单标签与防误伤宠物机制。
10. 妖刀描述数据（`blade_desc` JSON）与客户端资源重载。
11. 命中范围改用 `ForgeMod.ENTITY_REACH` 属性驱动，刀光判定随攻击距离属性同步。

>1. Root Motion: VMD animation can now drive the entity's world position, with looping motion, continuous sub-state bridging, and late-session cursor handling.
2. Blade pose space plus rotation keyframes: render layers resolve animation through pose space, unifying blade, off-hand, and first-person rendering under one hierarchy.
3. Left-click combo: attack-key detection now uses `isActiveAndMatches` with `InputConstants`, so combos survive key rebinding; clicks fire the combo pulse on air swings, block hits, and while charging with the use key.
4. "Indestructible" blades: max damage <= 0 or damage < 0 means no durability; negative values in old saves are detected and round-trip preserved.
5. `RenderDefinition.first_person_offset` offsets first-person blade rendering.
6. `EntitySlashEffect` accepts a custom renderer and `DamageSource`; slash damage now threads the damage source through the whole chain.
7. JEI: four new recipe categories for slash arts (SA), special effects (SE), blade descriptions, and entity drops.
8. Three advancement triggers: combo state, slash arts, and special effect activation.
9. Attackable entity whitelist tag and pet-friendly damage protection.
10. Blade description data (`blade_desc` JSON) with client-side resource reload.
11. Hit range is now driven by the `ForgeMod.ENTITY_REACH` attribute, so slash size follows attack reach.

修复 / Fixed:
>1. 根运动循环位移重复补差、同一 tick 内重复消费位移、短循环被重播。
2. VMD 解析缺少关键帧数量校验导致的短读与超大数组分配崩溃。
3. 判切空中收招动画拆分为独立片段；旧扩展仅覆写 AIR 整段动画时自动撤下默认收招片段。
4. 刀 ID 解析短 key 越界、OBJ 面索引越界、精炼空状态 `orElseThrow` 等崩溃点。
5. `RenderType` 缓存无上限增长改为 256 条 LRU；MMD 读取不再吞异常，文件流正确关闭。
6. 守卫类技能判定改用 `equals`、反弹投射物方向修正、灵魂疾行读取主手附魔。

>1. Root motion loop deltas no longer double-compensate, motion is no longer consumed twice within one tick, and short loops no longer replay.
2. VMD parsing validates keyframe counts, preventing short reads and oversized array allocations.
3. Judgement Cut air recovery is split into its own clip; when an older extension overrides the whole AIR clip, the default recovery clip is withdrawn for compatibility.
4. Fixed crash points: blade-id short key parsing, OBJ face index bounds, and refine empty-state `orElseThrow`.
5. The `RenderType` cache is now a 256-entry LRU; MMD reading no longer swallows exceptions and closes its stream.
6. Guard checks use `equals`, reflected projectile direction is corrected, and Soul Speed reads the main hand's enchantment.

# 1.20.1-1.1.24
Merged PR \#83:  
>1.去除了幻影刃类SA的异常多次挥刀伤害（改为一次并上调伤害与ComboA单次伤害一致）
2.为所有SA添加了评分等级伤害增幅，并下调了除虚无刀界外的SA的数值。
3.反弹的投射物会受到重力影响，但增加了初始速度并增加了精准度。（用于修复#55）
4.上调极限锁定距离为40（原12，但在LockOnManager.java中本身瞄准索敌的极限距离是40格）
>
   
>1.removed the abnormal multiple swing damage of the Phantom Blade class SAs (replaced with one and adjusted the damage upwards to match the Combo A single damage)
2.Added scoring level damage increases to all SAs and adjusted values downward for SAs other than Void Blade.
3.bounced projectiles are affected by gravity, but increased initial speed and increased accuracy. (Used to fix \#55)
4.adjusted limit lock distance upwards to 40 (was 12, but in LockOnManager.java itself the limit distance for aiming a solo enemy is 40 blocks)


# 1.20.1-1.1.23
Merged PR \#81:  
>1.修复在攻击时有其他代码同时调用玩家攻击属性时，伤害异常的BUG。  
2.修复配置文件命名错误的bug。  
3.增强受击音效反馈。  
4.修复Give指令/FTB任务给予玩家拔刀会掉落两把刀的BUG  
5.修复幻影剑特殊情况下无法释放且无法使用传送门的BUG  
>
   
>1.Fix wrong damage when some codes try to use player's Attributes.  
2.Fix config file's file name.
3.Improve hit sounds.
4.Fix the bug that drop 2 blades when using give command or FTB request.
5.Fix the bug that summon blade arts can't be used in some case.
>

Fix the advancements' display, now display correct key.
