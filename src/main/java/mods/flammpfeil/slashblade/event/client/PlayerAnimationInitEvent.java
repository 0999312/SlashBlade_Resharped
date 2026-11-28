package mods.flammpfeil.slashblade.event.client;

import dev.kosmx.playerAnim.api.layered.IAnimation;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.fml.event.IModBusEvent;

import java.util.Map;
import java.util.function.Supplier;

/**
 * 模组总线事件：让扩展为自己的连招段注册 playerAnimator 动画。
 * <p>
 * 由 {@code PlayerAnimationOverrider#initAnimations()} 在首次构建默认动画表后投递，
 * 扩展收到事件后调用 {@link #register(ResourceLocation, Supplier)} 追加或覆盖条目。
 */
@OnlyIn(Dist.CLIENT)
public class PlayerAnimationInitEvent extends Event implements IModBusEvent {

    private final Map<ResourceLocation, Supplier<IAnimation>> animationMap;

    public PlayerAnimationInitEvent(Map<ResourceLocation, Supplier<IAnimation>> animationMap) {
        this.animationMap = animationMap;
    }

    public void register(ResourceLocation comboStateId, Supplier<IAnimation> factory) {
        this.animationMap.put(comboStateId, factory);
    }
}
