package cn.mfn233.rdsprint.mixin;

import cn.mfn233.rdsprint.RdSprintMod;
import com.mojang.rubydung.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * rd-132211 的 Player.tick() 每 tick 直接轮询键盘并算好移动参数：
 *
 * <pre>
 * moveRelative(xInput, zInput, onGround ? 0.02F : 0.005F);
 * </pre>
 *
 * 所以这里只做两件事：
 * <ol>
 *   <li>在 tick 开头更新疾跑状态（读键盘、判双击）；</li>
 *   <li>把 moveRelative 的第三个参数（每 tick 加速度）按倍数放大。</li>
 * </ol>
 *
 * <p>刻意不动 {@code moveRelative} 内部：本版本常见的 MovementHacks 就是在
 * {@code moveRelative} 的 HEAD 上 ModifyVariable，改那里会和它撞车。</p>
 */
@Mixin(value = Player.class, remap = false)
public abstract class PlayerMixin {

    /** Player 的站立标记（public 字段），用来禁止空中起跑。 */
    @Shadow
    public boolean onGround;

    @Inject(method = "tick", at = @At("HEAD"))
    private void rdsprint$updateSprintState(CallbackInfo ci) {
        RdSprintMod.markHookActive();
        RdSprintMod.updateSprintState(this.onGround);
    }

    @ModifyArg(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lcom/mojang/rubydung/Player;moveRelative(FFF)V"),
            index = 2)
    private float rdsprint$applySprintSpeed(float speed) {
        return RdSprintMod.modifySpeed(speed);
    }
}
