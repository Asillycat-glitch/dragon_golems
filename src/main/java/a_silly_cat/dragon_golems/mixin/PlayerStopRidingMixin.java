package a_silly_cat.dragon_golems.mixin;

import a_silly_cat.dragon_golems.dragon.DragonGolemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 骑着龙、手里拿着本家「万能手杖」时，屏蔽原版 Shift 下车。
 *
 * <h2>为什么需要它</h2>
 * 原版 {@code Player.baseTick} 每 tick 都问一次 {@code wantsToStopRiding()}，
 * 而它直接返回 {@code isShiftKeyDown()}；只要玩家按着 Shift，人就立刻从龙背上掉下去。
 * 万能手杖的轮盘/模式切换需要按 Shift 类组合键（以及切模式时整件物品会被换成
 * {@code omnipotent_wand_command / _retrieval / _summon / _rider / _squad} 之一），
 * 在龙背上按 Shift 就会先下车，根本来不及切模式。
 *
 * <p>这里只拦两件事同时成立的情况：
 * <ol>
 *   <li>玩家正骑着<b>龙</b>（骑别的坐骑不碰）；</li>
 *   <li>主手或副手拿着<b>万能手杖</b>（{@link DragonGolemEntity#isOmnipotentWand}）。</li>
 * </ol>
 * 其余情况原样返回，Shift 仍然是正常下车键；想下车就先把主/副手切到别的物品。
 *
 * <p>两头都要挂：客户端不满足 {@code wantsToStopRiding} 只是不发下车，
 * 服务端 {@code ServerPlayer} 的 {@code baseTick} 也会独立问一次并 {@code stopRiding}，
 * 所以这是 common mixin，不是 client-only。
 *
 * <p><b>1.21.1 不需要 refmap</b>：NeoForge 1.21.1 运行时用 Mojang official 名
 * （已核对过本家 3.2.1 的字节码，没有任何 {@code m_XXXXX_} 引用），
 * {@code wantsToStopRiding} 就是运行时方法名；1.20.1 那份要配 refmap 是因为那边是 SRG。
 */
@Mixin(Player.class)
public class PlayerStopRidingMixin {

	@Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
	private void dragonGolems$keepRidingWithOmnipotentWand(CallbackInfoReturnable<Boolean> cir) {
		Player self = (Player) (Object) this;
		if (!(self.getVehicle() instanceof DragonGolemEntity)) {
			return;
		}
		if (DragonGolemEntity.isOmnipotentWand(self.getMainHandItem())
				|| DragonGolemEntity.isOmnipotentWand(self.getOffhandItem())) {
			cir.setReturnValue(false);
		}
	}

}
