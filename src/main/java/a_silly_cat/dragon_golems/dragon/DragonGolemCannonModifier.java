package a_silly_cat.dragon_golems.dragon;

import dev.xkmc.modulargolems.content.core.GolemType;
import dev.xkmc.modulargolems.content.core.StatFilterType;
import dev.xkmc.modulargolems.content.entity.common.AbstractGolemEntity;
import dev.xkmc.modulargolems.content.modifier.base.GolemModifier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;

/**
 * 「傀儡炮击」升级：让龙的<b>傀儡乘客变成炮弹</b>。
 *
 * <h2>它做了什么 / 没做什么</h2>
 * 这个类只负责三件事：
 * <ol>
 *   <li><b>能不能装</b>：{@link #fitsOn} 只认龙（{@link DragonGolemItems#TYPE}）。本家
 *       {@code UpgradeItem.fitsOn} 会把不相干的升级从升级台上剔掉，所以这里的判定就是
 *       全模组唯一的"这条升级能不能装到龙身上"闸门；</li>
 *   <li><b>升级台的说明</b>：{@link #getTooltip} / {@link #getDetail}（名字 + 三行描述）；</li>
 *   <li><b>每 tick 推一次炮击流程</b>：{@link #onAiStep}。本家
 *       {@code AbstractGolemEntity.aiStep} 里这段只在<b>服务端</b>跑（外面套着
 *       {@code !level().isClientSide}），所以这里不用再判端。</li>
 * </ol>
 * 真正的"挑弹药 / 解算弹道 / 落地结算"全在 {@link DragonGolemCannon}，这个类只当挂点。
 *
 * <h2>为什么用 {@code onAiStep} 而不是在 {@code DragonGolemEntity.aiStep} 里写死</h2>
 * 那样的话"有升级才开炮"就变成实体自己查表；挂在这里之后，<b>升级没装 = 这段代码根本不跑</b>，
 * 龙的 tick 里一行都不用改，也不会因为升级被卸下来而留下"还在冷却"之类的残留状态
 * （冷却本身记在龙身上，见 {@link DragonGolemEntity#cannonCooldown()}）。
 *
 * <h2>代价（写在描述里，实现见 mixin）</h2>
 * 装了这条升级之后，背上的傀儡<b>不再攻击</b>（它们从"炮台"变成"炮弹"，见
 * {@code GolemPassengerNoAttackMixin}）。这是刻意的取舍，不是 bug。
 */
public class DragonGolemCannonModifier extends GolemModifier {

    /**
     * 只允许一级：这条升级是"有 / 没有"的开关，叠级没有意义
     * （本家 {@code GolemModifier.maxLevel} 同时决定升级台能不能再塞一份）。
     */
    public DragonGolemCannonModifier() {
        super(StatFilterType.ATTACK, 1);
    }

    /**
     * 只有龙能装。
     *
     * <p>本家 {@code RideUpgrade} 是唯一一个写死 {@code fitsOn} 的升级（只认狗），我们
     * 给龙开了一扇门（{@code RideUpgradeMixin}）；这一条反过来 —— 只对龙开，别的傀儡
     * （金属 / 人形 / 狗）在升级台上看不到它。理由是整套机制都建立在
     * "{@code DragonGolemEntity} 的座位 / 乘客管线"上，其它种类的傀儡没有"背 6 个乘客"这件事。
     */
    @Override
    public boolean fitsOn(GolemType<?, ?> type) {
        return type == DragonGolemItems.TYPE.get();
    }

    /**
     * 升级台上的小标题。语言键写死在这里而不是让 {@code NamedEntry} 去推：
     * 本家那套是按注册表路径拼 {@code "modifier.modulargolems.<id>"}，而我们是另一个 modid，
     * 手写一份可读性更好，也不怕上游改拼法。
     */
    @Override
    public Component getTooltip(int lv) {
        return Component.translatable("modifier.dragon_golems.golem_cannon")
                .withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    /**
     * 按住 Shift 展开的三行细节：第一行是用户给的原话，后两行解释机制与代价。
     */
    @Override
    public List<MutableComponent> getDetail(int lv) {
        return List.of(
                Component.translatable("modifier.dragon_golems.golem_cannon.desc")
                        .withStyle(ChatFormatting.GREEN),
                Component.translatable("modifier.dragon_golems.golem_cannon.desc2")
                        .withStyle(ChatFormatting.GRAY),
                Component.translatable("modifier.dragon_golems.golem_cannon.desc3")
                        .withStyle(ChatFormatting.GRAY));
    }

    /**
     * 每 tick 在服务端推一次炮击流程（挑弹药 → 解算 → 记录飞行体）。
     *
     * <p>即使这条龙正在俯冲 / 喷息也照常跑：炮击是"背上的乘客在干活"，和龙自己的招式
     * 不抢 MOVE（它不经过 goalSelector），所以不需要和那几个 goal 协商优先级。
     */
    @Override
    public void onAiStep(AbstractGolemEntity<?, ?> golem, int lv) {
        if (golem instanceof DragonGolemEntity dragon) {
            DragonGolemCannon.tickDragon(dragon);
        }
    }
}
