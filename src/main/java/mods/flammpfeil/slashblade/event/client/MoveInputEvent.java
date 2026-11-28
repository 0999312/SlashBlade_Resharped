package mods.flammpfeil.slashblade.event.client;

import mods.flammpfeil.slashblade.util.InputCommand;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.Cancelable;
import net.minecraftforge.eventbus.api.Event;

import java.util.EnumSet;

/**
 * 移动输入事件：由 {@code event.handler.MoveInputHandler} 在采集完原版移动键位、准备发包<b>之前</b>发布。
 * <p>
 * 监听者可以：
 * <ul>
 *     <li>调用 {@link #getNewCommands()} 就地改写命令集（返回的是可变实例），</li>
 *     <li>或调用 {@link #setNewCommands(EnumSet)} 整体替换命令集，</li>
 *     <li>或取消事件（{@code @Cancelable}），此时本次命令集不会同步到服务端。</li>
 * </ul>
 * 与 1.21.1 的对应关系：1.21.1 用 {@code ICancellableEvent} + {@code ClientTickEvent.Post}，
 * 1.20.1 无分布无关的 {@code Post} 子类，故沿用全局 {@code TickEvent.ClientTickEvent}（phase=END）。
 */
@Cancelable
@OnlyIn(Dist.CLIENT)
public class MoveInputEvent extends Event {
    private final LocalPlayer player;
    private final EnumSet<InputCommand> oldCommands;
    private EnumSet<InputCommand> newCommands;
    private final TickEvent.ClientTickEvent originalEvent;

    public MoveInputEvent(LocalPlayer player, EnumSet<InputCommand> oldCommands, TickEvent.ClientTickEvent originalEvent) {
        this.player = player;
        this.oldCommands = oldCommands;
        this.newCommands = oldCommands.clone();
        this.originalEvent = originalEvent;
    }

    public TickEvent.ClientTickEvent getOriginalEvent() {
        return originalEvent;
    }

    public EnumSet<InputCommand> getOldCommands() {
        return oldCommands.clone();
    }

    /**
     * @return 待发送的命令集本体（可变，可直接改写）
     */
    public EnumSet<InputCommand> getNewCommands() {
        return newCommands;
    }

    /**
     * 整体替换待发送的命令集（内部保存副本，避免监听者后续误改）。
     */
    public void setNewCommands(EnumSet<InputCommand> commands) {
        this.newCommands = commands.clone();
    }

    public LocalPlayer getPlayer() {
        return player;
    }
}
