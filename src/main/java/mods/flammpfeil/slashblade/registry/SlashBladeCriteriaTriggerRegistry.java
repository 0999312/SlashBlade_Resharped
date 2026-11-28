package mods.flammpfeil.slashblade.registry;

import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.advancement.trigger.ComboStateTrigger;
import mods.flammpfeil.slashblade.advancement.trigger.DoSlashArtsTrigger;
import mods.flammpfeil.slashblade.advancement.trigger.SpecialEffectEffectiveTrigger;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

import java.util.function.Supplier;

/**
 * 1.20.1 的 CriterionTrigger 不是 Forge 注册表对象，只能用 {@link CriteriaTriggers#register(CriterionTrigger)} 注册。
 * 为与 1.21.1（DeferredHolder）的调用形态保持一致，这里用 {@link TriggerHolder} 暴露 {@code .get()}。
 */
@Mod.EventBusSubscriber(modid = SlashBlade.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class SlashBladeCriteriaTriggerRegistry {

    public static final TriggerHolder<ComboStateTrigger> COMBO_STATE = new TriggerHolder<>(new ComboStateTrigger());
    public static final TriggerHolder<DoSlashArtsTrigger> DO_SLASH_ARTS = new TriggerHolder<>(new DoSlashArtsTrigger());
    public static final TriggerHolder<SpecialEffectEffectiveTrigger> SPECIAL_EFFECT_EFFECTIVE =
            new TriggerHolder<>(new SpecialEffectEffectiveTrigger());

    private static boolean registered = false;

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(SlashBladeCriteriaTriggerRegistry::register);
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;

        CriteriaTriggers.register(COMBO_STATE.get());
        CriteriaTriggers.register(DO_SLASH_ARTS.get());
        CriteriaTriggers.register(SPECIAL_EFFECT_EFFECTIVE.get());
    }

    public static class TriggerHolder<T extends CriterionTrigger<?>> implements Supplier<T> {
        private final T trigger;

        private TriggerHolder(T trigger) {
            this.trigger = trigger;
        }

        @Override
        public T get() {
            return this.trigger;
        }
    }
}
