package a_silly_cat.dragon_golems.content.config;

import a_silly_cat.dragon_golems.Dragon_golems;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

import java.lang.reflect.Field;

/**
 * <b>内置版的 AttributeFix（只放宽"最大生命"这一条上限），默认开。</b>
 *
 * <p>为什么需要它、为什么只放宽最大生命、为什么用反射而不是 mixin：见 1.20.1 分支的同名类。
 *
 * <p>1.21.1 的改动只有两处：
 * <ul>
 *   <li>{@code Attributes.MAX_HEALTH} 现在是 {@code Holder<Attribute>}，要先 {@code .value()} 才能
 *       做 {@code instanceof RangedAttribute}；</li>
 *   <li>事件注解/包名换成 NeoForge 的 {@code @EventBusSubscriber(bus = Bus.MOD)}。</li>
 * </ul>
 */
@EventBusSubscriber(modid = Dragon_golems.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class DragonAttributeFix {

    /** 开发环境（official 映射）下的字段名。 */
    private static final String FIELD_OFFICIAL = "maxValue";
    /** 生产环境（SRG）下的字段名（老版本 NeoForge 仍可能用到）。 */
    private static final String FIELD_SRG = "f_22308_";

    private DragonAttributeFix() {
    }

    /**
     * 配置刚读进来时应用一次（{@code ModConfigEvent} 是唯一能保证"配置已经可读"的时机；
     * 在 {@code @Mod} 构造函数里读配置会抛"config not loaded"）。
     */
    @SubscribeEvent
    public static void onConfig(ModConfigEvent event) {
        if (event.getConfig().getSpec() == DragonGolemConfig.COMMON_SPEC) {
            apply();
        }
    }

    /** 兜底：配置文件本来就存在、且事件顺序有变时也能应用上。 */
    @SubscribeEvent
    public static void onSetup(FMLCommonSetupEvent event) {
        apply();
    }

    /** 把最大生命的上限抬到配置值（默认压根不做，除非 {@code attributes.maxHealthCapFix = true}）。 */
    public static void apply() {
        if (!DragonGolemConfig.maxHealthCapFix()) {
            return;
        }
        if (!(Attributes.MAX_HEALTH.value() instanceof RangedAttribute health)) {
            return;
        }
        double target = DragonGolemConfig.maxHealthCap();
        if (health.getMaxValue() >= target) {
            // 已经够大（比如装了 AttributeFix，或者别的 mod 抬过了）→ 不动
            return;
        }
        for (String name : new String[]{FIELD_OFFICIAL, FIELD_SRG}) {
            try {
                Field field = RangedAttribute.class.getDeclaredField(name);
                field.setAccessible(true);
                field.set(health, target);
                if (health.getMaxValue() >= target) {
                    Dragon_golems.LOGGER.info("[attr] 最大生命上限已放宽到 {}（内置属性修复，字段 {}）", target, name);
                    return;
                }
            } catch (Throwable ignored) {
                // 换个名字再试；两个都不行就在下面打一行警告
            }
        }
        Dragon_golems.LOGGER.warn("[attr] 内置属性修复没能生效：找不到 RangedAttribute 的上限字段，"
                + "请改用 AttributeFix 模组，或把 attributes.maxHealthCapFix 关掉");
    }
}
