package mods.flammpfeil.slashblade.event.client;

import mods.flammpfeil.slashblade.event.BladeMotionEvent;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 把服务端决定的连招运行时状态同步到客户端刀状态上。
 * <p>
 * 客户端渲染用的时间基准是「客户端预测」的 tick，一旦服务端通过
 * {@link BladeMotionEvent} 定案（真正的连招段与 startTime），这里就覆盖本地推测值，
 * 并清掉「本 tick 已处理」标记，避免下一 tick 被防重复逻辑跳过。
 */
@OnlyIn(Dist.CLIENT)
public final class BladeRuntimeSyncer {

    private static final class SingletonHolder {
        private static final BladeRuntimeSyncer INSTANCE = new BladeRuntimeSyncer();
    }

    public static BladeRuntimeSyncer getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private BladeRuntimeSyncer() {
    }

    public void register() {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onBladeMotion(BladeMotionEvent event) {
        if (!(event.getEntity().getMainHandItem().getItem() instanceof ItemSlashBlade)) {
            return;
        }

        event.getEntity().getMainHandItem().getCapability(ItemSlashBlade.BLADESTATE).ifPresent(state -> {
            state.setComboSeq(event.getCombo());
            state.setLastActionTime(event.getActionTime());
            event.getEntity().getPersistentData().remove(ComboState.LAST_PROCESSED_TICK_KEY);
        });
    }
}
