package mods.flammpfeil.slashblade.network;

import mods.flammpfeil.slashblade.capability.inputstate.CapabilityInputState;
import mods.flammpfeil.slashblade.capability.inputstate.IInputState;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.event.handler.InputCommandEvent;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.util.EnumSetConverter;
import mods.flammpfeil.slashblade.util.InputCommand;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.EnumSet;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * 客户端左键连招脉冲负载（C2S）：当启用了 {@code leftClickCombo} 的拔刀剑触发左键点击
 * （含挥空、对准方块、对准实体及右键蓄力期间）时，向服务端同步最新输入集合并派发一次瞬时
 * {@link InputCommand#L_CLICK} 连招脉冲。
 * <p>
 * 载荷为触发左键瞬间客户端当前的输入集合快照（不含瞬时脉冲标志）。
 */
public class LeftClickComboMessage {
    /** 输入集合的位掩码形式（与 1.20.1 现有 {@link MoveCommandMessage} 保持一致的线格式） */
    public int command;

    public LeftClickComboMessage() {
    }

    public LeftClickComboMessage(EnumSet<InputCommand> command) {
        this.command = EnumSetConverter.convertToInt(command);
    }

    public EnumSet<InputCommand> getCommands() {
        return EnumSetConverter.convertToEnumSet(InputCommand.class, this.command);
    }

    static public LeftClickComboMessage decode(FriendlyByteBuf buf) {
        LeftClickComboMessage msg = new LeftClickComboMessage();
        msg.command = buf.readInt();
        return msg;
    }

    static public void encode(LeftClickComboMessage msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.command);
    }

    static public void handle(LeftClickComboMessage msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer sender = ctx.get().getSender();
            if (sender == null || sender.isSpectator()) {
                return;
            }

            ItemStack stack = sender.getItemInHand(InteractionHand.MAIN_HAND);
            if (stack.isEmpty() || !(stack.getItem() instanceof ItemSlashBlade)) {
                return;
            }

            ISlashBladeState bladeState = stack.getCapability(ItemSlashBlade.BLADESTATE).orElse(null);
            if (bladeState == null || !bladeState.acceptsLeftClickCombo(sender) || bladeState.onClick()) {
                return;
            }

            sender.getCapability(CapabilityInputState.INPUT_STATE).ifPresent((inputState) -> {
                EnumSet<InputCommand> old = inputState.getCommands().clone();
                EnumSet<InputCommand> sanitized = msg.getCommands();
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

                // 瞬时脉冲：不修改真实命令集，只向监听者派发「按下 → 松开」两次事件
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
        });
        ctx.get().setPacketHandled(true);
    }
}
