package a_silly_cat.dragon_golems.network;

import a_silly_cat.dragon_golems.Dragon_golems;
import dev.xkmc.l2serial.network.PacketHandler;
import dev.xkmc.l2serial.network.SimplePacketBase;
import net.minecraft.network.codec.StreamCodec;

/**
 * 本 mod 的网络通道（1.21.1 / NeoForge 版）。
 *
 * <p>1.20.1 用的是 Forge 的 {@code SimpleChannel}，那套在 NeoForge 21.1 里已经不存在；
 * 这里沿用 l2serial 3.x 的 {@link PacketHandler}：每个包给一个 {@code StreamCodec}，
 * 方向用 {@code NetDir} 声明，构造 {@code PacketHandler} 时它自己挂到
 * {@code RegisterPayloadHandlersEvent} 上。
 *
 * <p>三个包都是客户端 → 服务端：
 * <ul>
 *   <li>{@link DragonSkillPacket}：骑手按 R/G/V（附带瞄准点、目标实体 id）；</li>
 *   <li>{@link DragonRideInputPacket}：升降键状态；</li>
 *   <li>{@link DragonFreeFlightPacket}：自由飞行（穿墙）开关。</li>
 * </ul>
 */
public final class DragonNetwork {

    /** 协议版本：改包体时一起加。 */
    private static final int VERSION = 1;

    public static final PacketHandler HANDLER = new PacketHandler(Dragon_golems.MODID, VERSION,
            h -> h.create(DragonSkillPacket.class,
                    StreamCodec.of((buf, p) -> p.write(buf), DragonSkillPacket::new),
                    PacketHandler.NetDir.PLAY_TO_SERVER),
            h -> h.create(DragonRideInputPacket.class,
                    StreamCodec.of((buf, p) -> p.write(buf), DragonRideInputPacket::new),
                    PacketHandler.NetDir.PLAY_TO_SERVER),
            h -> h.create(DragonFreeFlightPacket.class,
                    StreamCodec.of((buf, p) -> p.write(buf), DragonFreeFlightPacket::new),
                    PacketHandler.NetDir.PLAY_TO_SERVER));

    private DragonNetwork() {
    }

    /** 由 {@code Dragon_golems} 的构造函数调用（两端都要）。 */
    public static void register() {
        // 通道在类初始化时（HANDLER 构造）已经挂好事件；这里只负责触发类加载。
    }

    /** 客户端 → 服务端。 */
    public static void toServer(SimplePacketBase packet) {
        HANDLER.toServer(packet);
    }
}
