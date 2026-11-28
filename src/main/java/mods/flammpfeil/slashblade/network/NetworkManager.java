package mods.flammpfeil.slashblade.network;

import mods.flammpfeil.slashblade.SlashBlade;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class NetworkManager {

    /** 2: MotionBroadcastMessage 增加 actionTime 字段，与 1.9.66 的线格式不兼容。 */
    private static final String PROTOCOL_VERSION = "2";

    public static final SimpleChannel INSTANCE = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SlashBlade.MODID, "main"), () -> PROTOCOL_VERSION, PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals);

    public static void register() {
        int id = 0;
        INSTANCE.registerMessage(id++, MoveCommandMessage.class, MoveCommandMessage::encode, MoveCommandMessage::decode,
                MoveCommandMessage::handle);

        INSTANCE.registerMessage(id++, RankSyncMessage.class, RankSyncMessage::encode, RankSyncMessage::decode,
                RankSyncMessage::handle);

        INSTANCE.registerMessage(id++, MotionBroadcastMessage.class, MotionBroadcastMessage::encode,
                MotionBroadcastMessage::decode, MotionBroadcastMessage::handle);

        INSTANCE.registerMessage(id++, LeftClickComboMessage.class, LeftClickComboMessage::encode,
                LeftClickComboMessage::decode, LeftClickComboMessage::handle);
    }

}
