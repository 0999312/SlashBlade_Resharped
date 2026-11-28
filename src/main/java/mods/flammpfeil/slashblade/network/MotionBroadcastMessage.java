package mods.flammpfeil.slashblade.network;

import mods.flammpfeil.slashblade.event.BladeMotionEvent;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

public class MotionBroadcastMessage {
    public UUID playerId;
    public String combo;
    /**
     * 服务端定案该连招段时的 gameTime。客户端渲染与根运动都靠它计算「已进入该段多久」，
     * 若丢失（旧版只有 2 参事件）会让 elapsed 变成全游戏时长，动画与位移直接跳空。
     */
    public long actionTime;

    public MotionBroadcastMessage() {
    }

    public MotionBroadcastMessage(UUID playerId, String combo, long actionTime) {
        this.playerId = playerId;
        this.combo = combo;
        this.actionTime = actionTime;
    }

    static public MotionBroadcastMessage decode(FriendlyByteBuf buf) {
        MotionBroadcastMessage msg = new MotionBroadcastMessage();
        msg.playerId = buf.readUUID();
        msg.combo = buf.readUtf();
        msg.actionTime = buf.readLong();
        return msg;
    }

    static public void encode(MotionBroadcastMessage msg, FriendlyByteBuf buf) {
        buf.writeUUID(msg.playerId);
        buf.writeUtf(msg.combo);
        buf.writeLong(msg.actionTime);
    }

    /** DistExecutor 只能返回单参数的函数式接口，故这里自定义三参接口。 */
    @FunctionalInterface
    private interface ClientPointHandler {
        void accept(UUID playerId, String combo, long actionTime);
    }

    static public void handle(MotionBroadcastMessage msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().setPacketHandled(true);

        if (ctx.get().getDirection() != NetworkDirection.PLAY_TO_CLIENT) {
            return;
        }

        ClientPointHandler handler = DistExecutor.callWhenOn(Dist.CLIENT,
                () -> () -> MotionBroadcastMessage::setPoint);

        if (handler != null) {
            ctx.get().enqueueWork(() -> handler.accept(msg.playerId, msg.combo, msg.actionTime));
        }

    }

    @OnlyIn(Dist.CLIENT)
    static public void setPoint(UUID playerId, String combo, long actionTime) {
        Player target = null;
        if (Minecraft.getInstance().level != null) {
            target = Minecraft.getInstance().level.getPlayerByUUID(playerId);
        }

        if (target == null) {
            return;
        }
        if (!(target instanceof AbstractClientPlayer)) {
            return;
        }

        ResourceLocation state = ResourceLocation.tryParse(combo);
        if (state == null || !ComboStateRegistry.REGISTRY.get().containsKey(state)) {
            return;
        }

        MinecraftForge.EVENT_BUS.post(new BladeMotionEvent(target, state, actionTime));
    }
}