package a_silly_cat.dragon_golems.init;

import a_silly_cat.dragon_golems.Dragon_golems;
import a_silly_cat.dragon_golems.dragon.DragonArmorItem;
import a_silly_cat.dragon_golems.dragon.DragonGolemEntity;
import a_silly_cat.dragon_golems.dragon.DragonGolemItems;
import a_silly_cat.dragon_golems.dragon.DragonGolemPartType;
import com.tterrag.registrate.util.entry.ItemEntry;
import dev.xkmc.modulargolems.content.config.GolemMaterialConfig;
import dev.xkmc.modulargolems.content.item.golem.GolemPart;
import dev.xkmc.modulargolems.init.data.MGTagGen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * 创造栏（我们自己的那一页）：<b>按部件分段</b>——每个部件 = 裸体 + 该部件可用的材料变体。
 *
 * <p>1.21.1 版本的改动只有两处：{@code RegistryObject} → {@code DeferredHolder}，
 * 以及搬过来的这一批<b>暂时没有龙甲</b>（龙甲物品等装备槽重新设计后再加回来）。
 */
public final class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Dragon_golems.MODID);

    /** 铸得进龙部件、而且我们画了贴图的五种材料。段内顺序就是创造栏里的排列顺序。 */
    static final List<ResourceLocation> SUPPORTED_MATERIALS = List.of(
            ResourceLocation.fromNamespaceAndPath("modulargolems", "copper"),
            ResourceLocation.fromNamespaceAndPath("modulargolems", "gold"),
            ResourceLocation.fromNamespaceAndPath("modulargolems", "iron"),
            ResourceLocation.fromNamespaceAndPath("modulargolems", "netherite"),
            ResourceLocation.fromNamespaceAndPath("modulargolems", "sculk"));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = CREATIVE_TABS.register(
            Dragon_golems.MODID,
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + Dragon_golems.MODID))
                    .icon(() -> new ItemStack(DragonGolemItems.BODY.get()))
                    .displayItems((parameters, output) -> {
                        // 先收集，再按 ItemStack.matches 去重后统一 accept：
                        // 1.21.1 的 Output.accept 对重复条目会直接抛异常（不是忽略）。
                        List<ItemStack> items = new ArrayList<>();
                        // 胚料
                        items.add(new ItemStack(DragonGolemItems.TEMPLATE.get()));
                        // 五个部件，一段一个部件：裸体 + 可用材料变体
                        for (ItemEntry<GolemPart<DragonGolemEntity, DragonGolemPartType>> entry : parts()) {
                            GolemPart<DragonGolemEntity, DragonGolemPartType> part = entry.get();
                            items.add(new ItemStack(part));
                            for (ResourceLocation material : usableMaterials(m -> GolemMaterialConfig.mayApply(part, m))) {
                                items.add(GolemPart.setMaterial(new ItemStack(part), material));
                            }
                        }
                        // 成品：裸体 + 每种可用材料一支"五个部件同材料"的龙
                        var holder = DragonGolemItems.HOLDER.get();
                        items.add(new ItemStack(holder));
                        for (ResourceLocation material : usableMaterials(m -> GolemMaterialConfig.mayApply(holder, m))) {
                            items.add(holder.withUniformMaterial(material));
                        }
                        // 龙铠：四件 × 三档材质
                        for (var armor : DragonGolemItems.ARMOR_ITEMS) {
                            items.add(new ItemStack(armor.get()));
                        }
                        List<ItemStack> seen = new ArrayList<>();
                        for (ItemStack stack : items) {
                            boolean duplicate = false;
                            for (ItemStack prev : seen) {
                                if (ItemStack.matches(prev, stack)) {
                                    duplicate = true;
                                    break;
                                }
                            }
                            if (!duplicate) {
                                seen.add(stack);
                                output.accept(stack);
                            }
                        }
                    })
                    .build());

    /** 五个部件，顺序 = {@link DragonGolemPartType} 的枚举顺序。 */
    static List<ItemEntry<GolemPart<DragonGolemEntity, DragonGolemPartType>>> parts() {
        return List.of(DragonGolemItems.WINGS, DragonGolemItems.HEAD, DragonGolemItems.BODY,
                DragonGolemItems.TAIL, DragonGolemItems.LEG);
    }

    /**
     * {@link #SUPPORTED_MATERIALS} 里"这个部件真的能用"的那些。
     *
     * <p>三条过滤和本家 JEI 插件生成铁砧页时用的是同一套：
     * 材料有铸造物品、不在 {@code modulargolems:special_crafting_material} 里、{@code mayApply} 认可。
     */
    static List<ResourceLocation> usableMaterials(Predicate<ResourceLocation> applies) {
        GolemMaterialConfig config = GolemMaterialConfig.get();
        List<ResourceLocation> ans = new ArrayList<>();
        for (ResourceLocation material : SUPPORTED_MATERIALS) {
            Ingredient ingredient = config.getCraftIngredient(material);
            if (ingredient.isEmpty()) continue;
            boolean special = false;
            for (ItemStack stack : ingredient.getItems()) {
                if (stack.is(MGTagGen.SPECIAL_CRAFT)) {
                    special = true;
                    break;
                }
            }
            if (special) continue;
            if (!applies.test(material)) continue;
            ans.add(material);
        }
        return ans;
    }

    private ModCreativeTabs() {
    }

    public static void register(IEventBus modEventBus) {
        CREATIVE_TABS.register(modEventBus);
    }
}
