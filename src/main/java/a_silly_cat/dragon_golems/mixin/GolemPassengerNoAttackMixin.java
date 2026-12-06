package a_silly_cat.dragon_golems.mixin;

import a_silly_cat.dragon_golems.dragon.DragonGolemEntity;
import dev.xkmc.modulargolems.content.entity.common.AbstractGolemEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 「傀儡炮击」的代价：<b>乘坐期间傀儡不能攻击</b>。
 *
 * <h2>为什么拦 {@code canAttack}</h2>
 * 本家 {@code AbstractGolemEntity#canAttack(LivingEntity)} 是<b>全模组唯一</b>一个
 * "这只傀儡能不能打那个人"的出口：
 * <pre>
 * setTarget(target) { if (target != null &amp;&amp; !canAttack(target)) return; ... }   // 索敌
 * canAttack(target) { ... !isAlliedTo(target) &amp;&amp; canAttackType(...) &amp;&amp; super.canAttack(...) }
 * </pre>
 * 所以在这里返回 false，等于把索敌、TargetManager、命令手杖的目标、受伤反击全部堵死；
 * 手上那个"已经挂着的目标"由 {@code DragonGolemCannon.disarmPassengers} 每 tick 清一次。
 *
 * <p><b>不拦 {@code canAttackType}</b>：本家里它只被 {@code canAttack} 和狗的子类用到，
 * 拦 {@code canAttack} 已经完全覆盖；再从类型那一层拦一刀，等于让"敌对傀儡"这层身份也没了，
 * 没必要冒这个副作用。
 *
 * <p><b>只在"装着炮击升级的龙"背上生效</b>（{@code cannonDisarmsPassengers()}）：
 * 没装升级的龙，背上的傀儡照旧是炮台 —— 这是原有玩法的默认状态，不能被这条改掉。
 *
 * <p>{@code require = 0}：和另外几个 mixin 同一个理由 —— 这是"关一扇门"，
 * 不是功能本体。本家哪天不覆写 {@code canAttack} 了，我们要的是这扇门悄悄失效（退回
 * "傀儡在背上照样开火"），而不是启动崩。
 */
@Mixin(AbstractGolemEntity.class)
public class GolemPassengerNoAttackMixin {

	/**
	 * <b>方法名要写两个候选</b>（{@code canAttack} 与 {@code m_6779_}）：
	 *
	 * <p>{@code canAttack(LivingEntity)} 是<b>覆写了原版 {@code LivingEntity#canAttack}</b> 的方法，
	 * 所以本家 jar 在 reobf 之后它叫 {@code m_6779_}（SRG），而开发环境（fg.deobf + 官方名映射）
	 * 里它叫 {@code canAttack}。只写其中一个，另一半环境会"找不到注入点"。
	 *
	 * <p>为什么不走 refmap：{@code dragon_golems.refmap.json} 那条是给<b>原版</b>成员用的
	 * （{@code Player#wantsToStopRiding} → {@code m_36342_}）。这里的目标是本家自己的类，
	 * refmap 的 srg→mcp 表里没有它的条目，开发环境反而会对不上。两个候选名一次覆盖两边，
	 * 不依赖任何外部映射表。
	 */
	@Inject(method = {"canAttack", "m_6779_"}, at = @At("HEAD"), cancellable = true, require = 0)
	private void dragonGolems$noAttackWhileRidingCannonDragon(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
		Entity self = (Entity) (Object) this;
		if (self.getVehicle() instanceof DragonGolemEntity dragon && dragon.cannonDisarmsPassengers()) {
			cir.setReturnValue(false);
		}
	}

}
