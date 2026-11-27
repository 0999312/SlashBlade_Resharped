package mods.flammpfeil.slashblade.network;

import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.capability.inputstate.CapabilityInputState;
import mods.flammpfeil.slashblade.capability.inputstate.IInputState;
import mods.flammpfeil.slashblade.capability.slashblade.BladeStateAccess;
import mods.flammpfeil.slashblade.event.handler.InputCommandEvent;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.util.InputCommand;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.EnumSet;
import java.util.Objects;

/**
 * 客户端左键连招脉冲负载（C2S）：当启用了 {@code leftClickCombo} 的拔刀剑触发左键点击（含挥空、对准方块、对准实体及右键蓄力期间）时，
 * 向服务端同步最新输入集合并派发一次瞬时 {@link InputCommand#L_CLICK} 连招脉冲。
 *
 * @param command 触发左键瞬间客户端当前的输入集合快照（不含瞬时脉冲标志）
 */
public record LeftClickComboMessage(EnumSet<InputCommand> command) implements CustomPacketPayload {
    public static final Type<LeftClickComboMessage> TYPE = new Type<>(SlashBlade.prefix("left_click_combo"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LeftClickComboMessage> STREAM_CODEC = CustomPacketPayload
        .codec(LeftClickComboMessage::write, LeftClickComboMessage::new);
    
    private LeftClickComboMessage(RegistryFriendlyByteBuf buf) {
        this(buf.readEnumSet(InputCommand.class));
    }
    
    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeEnumSet(this.command, InputCommand.class);
    }
    
    @Override
    public Type<LeftClickComboMessage> type() {
        return TYPE;
    }
    
    public static void handle(LeftClickComboMessage msg, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer sender) || sender.isSpectator()) {
            return;
        }
        
        ItemStack stack = sender.getItemInHand(InteractionHand.MAIN_HAND);
        if (stack.isEmpty() || !(stack.getItem() instanceof ItemSlashBlade)) {
            return;
        }
        
        BladeStateAccess.of(stack).ifPresent(bladeState -> {
            if (!bladeState.acceptsLeftClickCombo(sender) || bladeState.onClick()) {
                return;
            }
            
            IInputState inputState = sender.getData(CapabilityInputState.INPUT_STATE.get());
            EnumSet<InputCommand> old = inputState.getCommands().clone();
            EnumSet<InputCommand> sanitized = msg.command().clone();
            sanitized.remove(InputCommand.L_CLICK);
            sanitized.remove(InputCommand.R_CLICK);
            
            if (!old.equals(sanitized)) {
                inputState.getCommands().clear();
                inputState.getCommands().addAll(sanitized);
                EnumSet<InputCommand> current = inputState.getCommands().clone();
                long currentTime = sender.level().getGameTime();
                current.stream()
                    .filter(cmd -> !old.contains(cmd))
                    .forEach(cmd -> inputState.getLastPressTimes().put(cmd, currentTime));
                InputCommandEvent.onInputChange(sender, inputState, old, current);
            }
            
            ItemSlashBlade.fireClickCommandPulse(sender, inputState, InputCommand.L_CLICK);
            
            inputState.getCommands().add(InputCommand.L_CLICK);
            try {
                ResourceLocation combo = bladeState.progressCombo(sender);
                if (!Objects.equals(combo, ComboStateRegistry.NONE.getId())) {
                    sender.swing(InteractionHand.MAIN_HAND, true);
                }
            } finally {
                inputState.getCommands().remove(InputCommand.L_CLICK);
            }
        });
    }
}
