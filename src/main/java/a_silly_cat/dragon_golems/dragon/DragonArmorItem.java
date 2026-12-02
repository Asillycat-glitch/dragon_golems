package a_silly_cat.dragon_golems.dragon;

import a_silly_cat.dragon_golems.Dragon_golems;
import dev.xkmc.modulargolems.content.item.equipments.GolemEquipmentItem;
import dev.xkmc.modulargolems.content.item.equipments.GolemModelItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * 一件龙铠：龙头 / 龙身 / 四肢 / 龙尾 × 铁 / 钻石 / 下界合金。
 *
 * <p>本家的 {@link GolemEquipmentItem} 已经处理好了"这个物品属于哪个 {@link EquipmentSlot}、
 * 对哪些实体生效（{@link #isFor}）、属性怎么报"这三件事；这里按本家金属傀儡那套
 * <b>多护甲</b>的写法再实现 {@link GolemModelItem}：
 * <ul>
 *   <li>类型供应商指向龙的实体类型（{@link DragonGolemItems#ENTITY}）；</li>
 *   <li>按槽位塞护甲/韧性/击退抗性；</li>
 *   <li>{@link #getModelPath()}：这件甲要画护甲模型里的哪几链甲片；</li>
 *   <li>{@link #getModelTexture(LivingEntity)}：这件甲自己的 512×512 图集。</li>
 * </ul>
 *
 * <p>1.21.1 的改动：物品属性从 {@code ImmutableMultimap} 换成数据组件
 * {@link ItemAttributeModifiers}，{@code AttributeModifier} 的 id 从 UUID 换成 {@link ResourceLocation}，
 * {@code Operation.ADDITION} 改名 {@code ADD_VALUE}。
 */
public class DragonArmorItem extends GolemEquipmentItem implements GolemModelItem {

    /** 四件甲各自的护甲模型路径（注册在 {@code DragonArmorModel} 的静态块里）。 */
    public static final ResourceLocation PATH_HEAD = Dragon_golems.id("dragon_armor/head");
    public static final ResourceLocation PATH_BODY = Dragon_golems.id("dragon_armor/body");
    public static final ResourceLocation PATH_LIMBS = Dragon_golems.id("dragon_armor/limbs");
    public static final ResourceLocation PATH_TAIL = Dragon_golems.id("dragon_armor/tail");

    private final DragonArmorMaterial material;
    private final ResourceLocation armorTexture;
    private final ResourceLocation modelPath;

    public DragonArmorItem(Properties properties, EquipmentSlot slot, DragonArmorMaterial material,
                           ResourceLocation modelPath) {
        super(properties, slot, () -> DragonGolemItems.ENTITY.get(),
                builder -> addArmorModifiers(builder, slot, material));
        this.material = material;
        this.armorTexture = material.texture();
        this.modelPath = modelPath;
    }

    @Override
    public ResourceLocation getModelPath() {
        return this.modelPath;
    }

    @Override
    public ResourceLocation getModelTexture(LivingEntity entity) {
        return this.armorTexture;
    }

    public DragonArmorMaterial material() {
        return this.material;
    }

    /** 渲染层用的整龙图集（随物品的材质走，不随槽位走）。 */
    public ResourceLocation armorTexture() {
        return this.armorTexture;
    }

    private static void addArmorModifiers(ItemAttributeModifiers.Builder builder,
                                          EquipmentSlot slot, DragonArmorMaterial material) {
        EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(slot);
        double armor = material.armorFor(slot);
        if (armor > 0.0D) {
            builder.add(Attributes.ARMOR, modifier(slot, "armor", armor), group);
        }
        if (material.toughness() > 0.0D) {
            builder.add(Attributes.ARMOR_TOUGHNESS, modifier(slot, "toughness", material.toughness()), group);
        }
        if (material.knockbackResistance() > 0.0D) {
            builder.add(Attributes.KNOCKBACK_RESISTANCE,
                    modifier(slot, "knockback", material.knockbackResistance()), group);
        }
    }

    /** 固定 id = {@code dragon_golems:armor/<kind>/<slot>}，同一件甲重复装备不会叠加。 */
    private static AttributeModifier modifier(EquipmentSlot slot, String kind, double amount) {
        ResourceLocation id = Dragon_golems.id("armor/" + kind + "/" + slot.getName());
        return new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE);
    }
}
