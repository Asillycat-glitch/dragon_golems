package a_silly_cat.dragon_golems;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * 1.21.1 / NeoForge 入口。
 *
 * <p>这个分支先保持"空 mod 能启动"：注册和内容移植按
 * README 的里程碑逐步加，避免一次搬太多导致无法定位启动错误。
 */
@Mod(Dragon_golems.MODID)
public final class Dragon_golems {

    public static final String MODID = "dragon_golems";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Dragon_golems(IEventBus modBus, ModContainer container) {
        LOGGER.info("Dragon Golems 1.21.1 skeleton loaded");
    }
}
