package a_silly_cat.dragon_golems;

import a_silly_cat.dragon_golems.content.config.DragonBodyConfig;
import a_silly_cat.dragon_golems.content.config.DragonGolemConfig;
import a_silly_cat.dragon_golems.dragon.DragonDebug;
import a_silly_cat.dragon_golems.dragon.DragonGolemItems;
import a_silly_cat.dragon_golems.init.ModCreativeTabs;
import a_silly_cat.dragon_golems.network.DragonNetwork;
import com.mojang.logging.LogUtils;
import dev.xkmc.l2core.serial.config.ConfigTypeEntry;
import dev.xkmc.modulargolems.init.ModularGolems;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * 巨龙傀儡在 1.21.1 / NeoForge 上的主类。
 *
 * <p>当前是<b>第一批移植</b>：配置 + 数据包身体主题表已经接上；
 * 实体 / 部件 / 物品 / AI 会在后续批次逐步加（见 README 的移植顺序与
 * {@code docs/PORT-SURVEY.md}）。装配台与装备槽的适配明确暂缓。
 */
@Mod(Dragon_golems.MODID)
public final class Dragon_golems {

    public static final String MODID = "dragon_golems";
    public static final Logger LOGGER = LogUtils.getLogger();

    /**
     * "身体主题表"的类型登记：数据包 {@code data/<命名空间>/modulargolems_config/dragon_bodies/*.json}。
     *
     * <p>故意挂在本家的 {@link ModularGolems#HANDLER} 上，而不是自己新开一条：
     * 数据包目录与本家材料配置同构，重载与客户端同步直接复用本家那条通道。
     */
    public static final ConfigTypeEntry<DragonBodyConfig> BODIES =
            new ConfigTypeEntry<>(ModularGolems.HANDLER, "dragon_bodies", DragonBodyConfig.class);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    public Dragon_golems(IEventBus modBus, ModContainer container) {
        // TOML 配置：config/l2_configs/dragon_golems-common.toml（和傀儡装配的配置同目录）。
        // 1.21.1 / NeoForge：配置注册必须用当前 mod 的 ModContainer，构造函数参数已经给好了。
        DragonGolemConfig.init(container);

        // 实体 / 傀儡种类 / 五个部件 / 成品 / 胚料 / 龙弹（龙甲与创造栏暂缓）。
        // DragonGolemItems 里会 new L2Registrate(MODID)，靠"类被加载"这件事挂事件，
        // 所以必须在 mod 构造阶段调用一次，且要在任何注册事件之前。
        DragonGolemItems.register();

        // 骑手指令 / 升降 / 自由飞行三个包（l2serial 的 PacketHandler）。
        DragonNetwork.register();

        // 自己的创造栏（龙甲暂缓，目前只有胚料 / 五个部件 / 成品）。
        ModCreativeTabs.register(modBus);

        // 数据包重载后打一行身体主题表的合并结果（排查用，见 DragonDebug.CONFIG）。
        ModularGolems.HANDLER.addAfterReloadListener(Dragon_golems::logBodies);

        // TODO(下一批)：ModCreativeTabs（等龙甲重新设计）、DragonNetwork / DragonRiderKeys（骑乘）
    }

    /** 重载完打一行"表里到底读到了什么"，整合包作者加完 json 就能在日志里确认。 */
    private static void logBodies() {
        if (!DragonDebug.CONFIG) {
            return;
        }
        DragonBodyConfig cfg = DragonBodyConfig.get();
        LOGGER.info("[dragon_bodies] 合并完成，共 {} 条：{}",
                cfg == null ? 0 : cfg.bodies.size(), cfg == null ? "（表不可用）" : cfg.describe());
    }
}
