# 2.2.3-1.21.1

修复 / Fixed:
>1. 客户端初始化事件 `LayerSlashBladeInitEvent`、`SlashEffectRenderConsumerInitEvent` 改经 `ModLoader.postEvent` 发布，`PlayerAnimationInitEvent` 同样改为跨模组事件总线发布；附属 NeoForge 模组在自身模组事件总线上注册的监听器现在都能收到这些事件。
>2. 在精炼台修复拔刀剑后，剩余损伤最低结算为 0。修复量超过当前损伤时不再产生负数耐久。
>3. `RootMotionSettings.Builder` 未显式设置 `backOffFromEdge` 时改按 `!applyY` 推导；启用纵向位移的自定义根运动不再默认执行平地边缘退避，`horizontal()` / `full3D()` 的默认值和显式覆盖保持不变。
>4. 根运动在悬崖边缘把位移完整裁剪掉时，启用 `applyY` 与 `airborneZeroGravity` 的腾空实体仍会在该 tick 正常抑制重力并刷新摔落保护。
>5. `SlashBladeIngredient` 按值实现 `equals` / `hashCode`，并保持多物品原料的稳定顺序；公开构造器与工厂现在校验空值、至少一件拔刀剑物品及武器类型，数据包解码遇到未知或非拔刀剑物品 id 时返回 codec 错误，而非延迟到物品列表读取时崩溃。
>
>1. Client init events `LayerSlashBladeInitEvent` and `SlashEffectRenderConsumerInitEvent` are now dispatched through `ModLoader.postEvent`, and `PlayerAnimationInitEvent` uses the same cross-mod event bus dispatch; listeners registered on add-on mods' own mod event buses now receive them.
>2. Refining a SlashBlade at an anvil now floors the remaining damage at 0, so a repair larger than the current damage no longer produces negative damage.
>3. When `RootMotionSettings.Builder` does not explicitly set `backOffFromEdge`, it is now derived from `!applyY`; custom root motion with vertical displacement no longer enables flat-ground edge back-off by default, while the `horizontal()` / `full3D()` defaults and explicit overrides are unchanged.
>4. When edge back-off clips a root-motion step to zero, an airborne entity with `applyY` and `airborneZeroGravity` enabled still suppresses gravity and refreshes fall protection for that tick.
>5. `SlashBladeIngredient` now implements value-based `equals` / `hashCode` and keeps a stable order for multi-item ingredients; its public constructor and factories validate null values, at least one SlashBlade item, and the item type, while datapack decoding reports unknown or non-SlashBlade item ids as codec errors instead of crashing later when items are listed.

# 2.2.2-1.21.1

修复 / Fixed:
>1. 根运动（Root Motion）循环位移：连续子状态桥接后不再重复补差；同一 tick 内的时间戳校正不再重复消费位移；循环圈数改用原始未取模进度之差计算，时间回退只重基、不重放；客户端首 tick 与 `getElapsedTime` 的 +1 预测下限对齐，避免短循环被重播。
>2. 晚到会话不再补偿整段历史位移，仅从上一 tick 建立游标。
>3. VMD 解析增加关键帧数量校验：表情段 23 字节 / 骨骼段 111 字节的记录数必须落在剩余字节可容纳范围内，避免短读与超大数组分配导致崩溃。
>4. 根运动 VMD 解析额外捕获 `RuntimeException` 并打印完整堆栈，损坏文件不再静默失败。
>5. 判切（Judgement Cut）空中收招动画：`JUDGEMENT_CUT_SLASH_AIR` 与 `JUDGEMENT_CUT_SHEATH_AIR` 拆分为独立片段；旧扩展仅覆写 AIR 整段动画时自动撤下默认收招片段，保持兼容。
>6. 左键连招判定改用 `isActiveAndMatches` + `InputConstants`，键位重绑定后左键连招不再失效。
>
>1. Root motion looping: no duplicate delta compensation after continuous sub-state bridging; timestamp correction within one tick no longer consumes motion twice; loop cycles now derive from raw (unwrapped) progress delta, and time rollback only rebases instead of replaying; the client first tick aligns with the `getElapsedTime` +1 prediction floor so short loops no longer replay.
>2. Late-arriving sessions no longer backfill full history; the cursor is established from the previous tick only.
>3. VMD parsing validates keyframe counts for face (23-byte records) and bone (111-byte records) sections against the remaining byte budget, preventing short reads and oversized array allocations.
>4. Root motion VMD parsing now catches `RuntimeException` and logs the full stack trace instead of failing silently.
>5. Judgement Cut air animation split into separate `JUDGEMENT_CUT_SLASH_AIR` and `JUDGEMENT_CUT_SHEATH_AIR` clips; when an older extension overrides only the whole AIR clip, the default sheath clip is withdrawn for compatibility.
>6. Left-click combo detection now uses `isActiveAndMatches` with `InputConstants`, so combos keep working after key rebinding.

# 2.2.1-1.21.1

Merged PR #218:
>1. 主手 / 第一人称渲染层改为延迟初始化：`LayerSlashBlade.initAsMainLayer()` 统一注册各 ComboRoot 绑定层，`setComboRoot` 支持链式调用，修复主手拔刀剑渲染层绑定错误。
>
>1. Main-hand / first-person render layers are now initialized lazily: `LayerSlashBlade.initAsMainLayer()` registers all ComboRoot layers, `setComboRoot` is chainable, fixing the main-hand blade layer binding.

新增 / Added:
>1. 支持「不毁」拔刀剑：最大耐久 <= 0 或当前耐久 < 0 视为无耐久；旧存档负数耐久 / 负数最大耐久自动识别，导出保留负数往返。不毁剑不消耗耐久、不被修复扣减、不被 SOULEATER 修补。
>
>1. "Indestructible" blades: max damage <= 0 or damage < 0 means no durability. Negative values in old saves are detected and round-trip preserved. Indestructible blades no longer lose durability, get repaired, or get patched by SOULEATER.

修复 / Fixed:
>1. 刀 ID 解析短 key 越界崩溃；2. getOnBroken 循环内重复写状态；3. 精炼空状态 orElseThrow 崩溃；4. 非火焰伤害不再查附魔注册表；5. 召唤剑与次元斩忽略传入药水效果；6. 模型加载失败日志；7. UnitCapacity 为 0 的等级计算兜底；8. MMD 读取吞异常与文件流未关闭；9. OBJ 面索引越界崩溃；10. RenderType 缓存无上限增长改为 256 LRU。
>
>1-10. Fixed blade-id parsing crash on short keys, duplicated state writes in getOnBroken, refine orElseThrow crash, fire-protection enchant lookup order, ignored potion effects in summoned sword / judgement cut, silent model load failure, UnitCapacity zero division, MMD swallowed exceptions and leaked stream, OBJ face index out of bounds, and unbounded RenderType cache (now 256-entry LRU).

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
