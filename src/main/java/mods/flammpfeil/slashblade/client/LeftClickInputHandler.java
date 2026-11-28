package mods.flammpfeil.slashblade.client;

import com.mojang.blaze3d.platform.InputConstants;
import mods.flammpfeil.slashblade.capability.slashblade.BladeStateAccess;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.event.handler.MoveInputHandler;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.network.LeftClickComboMessage;
import mods.flammpfeil.slashblade.util.InputCommand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.EnumSet;

/**
 * 原生左键连招客户端输入处理器：
 * <ul>
 *     <li>对启用了 {@code leftClickCombo} 的拔刀剑，接管 {@code keyAttack} 的点击脉冲（含挥空、对准方块、对准实体及右键蓄力期间），</li>
 *     <li>消除原版挥空 {@code missTime = 10} 冷却与 {@code isUsingItem()} 吞左键点击限制，</li>
 *     <li>拦截左键对方块的挖掘触发，统一通过 {@link LeftClickComboMessage} 向服务端派发 {@link InputCommand#L_CLICK} 连招脉冲。</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public final class LeftClickInputHandler {
    private static final LeftClickInputHandler INSTANCE = new LeftClickInputHandler();
    
    private LeftClickInputHandler() {
    }
    
    public static LeftClickInputHandler getInstance() {
        return INSTANCE;
    }
    
    public void register() {
        NeoForge.EVENT_BUS.register(this);
    }
    
    @SubscribeEvent
    public void onMouseButtonPost(InputEvent.MouseButton.Post event) {
        if (event.getAction() != InputConstants.PRESS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || !mc.mouseHandler.isMouseGrabbed()) {
            return;
        }
        if (mc.options.keyAttack.isActiveAndMatches(InputConstants.Type.MOUSE.getOrCreate(event.getButton()))) {
            trySendLeftClickCombo(mc);
        }
    }
    
    @SubscribeEvent
    public void onKeyInput(InputEvent.Key event) {
        if (event.getAction() != InputConstants.PRESS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) {
            return;
        }
        if (mc.options.keyAttack.isActiveAndMatches(InputConstants.getKey(event.getKey(), event.getScanCode()))) {
            trySendLeftClickCombo(mc);
        }
    }
    
    @SubscribeEvent
    public void onInteractionKeyTriggered(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator()) {
            return;
        }
        if (isLeftClickComboActive(player)) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }
    
    private static boolean isLeftClickComboActive(LocalPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty() || !(stack.getItem() instanceof ItemSlashBlade)) {
            return false;
        }
        return BladeStateAccess.of(stack)
            .map(state -> state.acceptsLeftClickCombo(player))
            .orElse(false);
    }
    
    private static void trySendLeftClickCombo(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty() || !(stack.getItem() instanceof ItemSlashBlade)) {
            return;
        }
        ISlashBladeState state = BladeStateAccess.of(stack).orElse(null);
        if (state == null || !state.acceptsLeftClickCombo(player) || state.onClick()) {
            return;
        }
        EnumSet<InputCommand> commands = MoveInputHandler.collectRawCommands(player);
        PacketDistributor.sendToServer(new LeftClickComboMessage(commands));
    }
}
