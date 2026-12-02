package net.hulan.ivr.mixin;

import mtr.data.TrainClient;
import mtr.render.RenderTrains;
import net.hulan.ivr.utils.TrainRenderSkipState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Set;
import java.util.function.Consumer;

@Mixin(RenderTrains.class)
public abstract class RenderTrainsLoopOptimizeForgeMixin {

    /**
     * MTR 3.2.2/3.6.3: the second Set.forEach in render() is the train translucent
     * pass (TRAINS). MTR 3.6.6.x replaced that second forEach with a manual
     * TRAINS.iterator() and moved LIFTS.forEach into slot 1, so blindly casting the
     * elements to TrainClient crashes as soon as a lift is synchronized.
     *
     * Keep the redirect for the older layout, but make it type-safe: on 3.6.6.x this
     * invocation now sees LiftClient elements and simply forwards them unchanged.
     */
    @Redirect(method = "render(Lmtr/entity/EntitySeat;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/Set;forEach(Ljava/util/function/Consumer;)V", ordinal = 1), remap = false)
    private static void ivr$renderVisibleTranslucentTrainPass(Set<?> vehicles, Consumer<Object> action) {
        for (Object vehicle : vehicles) {
            if (!(vehicle instanceof TrainClient train)) {
                // 3.6.6.x's slot 1 is LIFTS, not trains; never intercept elevators.
                action.accept(vehicle);
                continue;
            }
            if (!(train instanceof TrainRenderSkipState state) || !state.ivr$skipDistantCars()) {
                action.accept(train);
            }
        }
    }

    /**
     * MTR 3.6.6.x performs the translucent train pass with an explicit
     * TrainClient.renderTranslucent() call instead of a second TRAINS.forEach.
     * Redirect that call so the distant-car optimisation still works on the new
     * layout. require = 0 keeps the mixin valid on 3.2.2/3.6.3, where this exact
     * call site does not exist (their pass is handled by the redirect above).
     */
    @Redirect(method = "render(Lmtr/entity/EntitySeat;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V",
            at = @At(value = "INVOKE", target = "Lmtr/data/TrainClient;renderTranslucent()V"),
            require = 0, remap = false)
    private static void ivr$skipDistantTranslucent(TrainClient train) {
        if (!(train instanceof TrainRenderSkipState state) || !state.ivr$skipDistantCars()) {
            train.renderTranslucent();
        }
    }
}
