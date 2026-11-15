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
