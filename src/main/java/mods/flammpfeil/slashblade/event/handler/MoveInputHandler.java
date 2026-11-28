package mods.flammpfeil.slashblade.event.handler;

import mods.flammpfeil.slashblade.capability.inputstate.IInputState;
import mods.flammpfeil.slashblade.client.SlashBladeKeyMappings;
import mods.flammpfeil.slashblade.event.client.MoveInputEvent;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.network.MoveCommandMessage;
import mods.flammpfeil.slashblade.network.NetworkManager;
import mods.flammpfeil.slashblade.util.EnumSetConverter;
import mods.flammpfeil.slashblade.util.InputCommand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.EnumSet;

@Mod.EventBusSubscriber(value = Dist.CLIENT)
public class MoveInputHandler {

    public static final Capability<IInputState> INPUT_STATE = CapabilityManager.get(new CapabilityToken<>() {
    });

    public static final String LAST_CHANGE_TIME = "SB_LAST_CHANGE_TIME";

    public static boolean checkFlag(int data, int flags) {
        return (data & flags) == flags;
    }

    /**
     * 采集客户端当前原始输入命令集（不含任何瞬时脉冲标志）。
     * <p>
     * 抽成公共方法，使 {@code LeftClickInputHandler} 在触发左键连招时能拿到与常规同步一致的快照，
     * 避免两处各自维护一套键位判定。
     */
    @OnlyIn(Dist.CLIENT)
    public static EnumSet<InputCommand> collectRawCommands(LocalPlayer player) {
        EnumSet<InputCommand> commands = EnumSet.noneOf(InputCommand.class);

        if (player.input.up) {
            commands.add(InputCommand.FORWARD);
        }
        if (player.input.down) {
            commands.add(InputCommand.BACK);
        }
        if (player.input.left) {
            commands.add(InputCommand.LEFT);
        }
        if (player.input.right) {
            commands.add(InputCommand.RIGHT);
        }

        if (player.input.shiftKeyDown) {
            commands.add(InputCommand.SNEAK);
        }

        if (player.input.jumping) {
            commands.add(InputCommand.JUMP);
        }

        final Minecraft minecraftInstance = Minecraft.getInstance();

        if (SlashBladeKeyMappings.KEY_SPECIAL_MOVE.isDown()) {
            commands.add(InputCommand.SPRINT);
        }

        if (minecraftInstance.options.keyUse.isDown()) {
            commands.add(InputCommand.R_DOWN);
        }
        if (minecraftInstance.options.keyAttack.isDown()) {
            commands.add(InputCommand.L_DOWN);
        }

        if (SlashBladeKeyMappings.KEY_SUMMON_BLADE.isDown()) {
            commands.add(InputCommand.M_DOWN);
        }

        return commands;
    }

    @SuppressWarnings("resource")
    @OnlyIn(Dist.CLIENT)
    @SubscribeEvent()
    public static void onPlayerPostTick(ClientTickEvent event) {

        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }

        if (player.getMainHandItem().isEmpty() || !player.getMainHandItem().getCapability(ItemSlashBlade.BLADESTATE).isPresent()) {
            return;
        }

        EnumSet<InputCommand> commands = collectRawCommands(player);

        // 发包前发布，监听者可改写或取消本次命令集同步
        MoveInputEvent moveInputEvent = new MoveInputEvent(player, commands, event);
        MinecraftForge.EVENT_BUS.post(moveInputEvent);
        if (moveInputEvent.isCanceled()) {
            return;
        }
        commands = moveInputEvent.getNewCommands();

        EnumSet<InputCommand> old = player.getCapability(INPUT_STATE).map(IInputState::getCommands)
                .orElseGet(() -> EnumSet.noneOf(InputCommand.class));

        Level worldIn = player.getCommandSenderWorld();

        long currentTime = worldIn.getGameTime();
        boolean doSend = !old.equals(commands);

        if (doSend) {
            EnumSet<InputCommand> newCommands = commands;
            player.getCapability(INPUT_STATE).ifPresent((state) -> {
                newCommands.forEach(c -> {
                    if (!old.contains(c)) {
                        state.getLastPressTimes().put(c, currentTime);
                    }
                });

                state.getCommands().clear();
                state.getCommands().addAll(newCommands);
            });
            MoveCommandMessage msg = new MoveCommandMessage();
            msg.command = EnumSetConverter.convertToInt(newCommands);
            NetworkManager.INSTANCE.sendToServer(msg);
        }
    }
}
