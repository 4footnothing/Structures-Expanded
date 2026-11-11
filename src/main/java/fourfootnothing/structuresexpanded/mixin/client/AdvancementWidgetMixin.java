package fourfootnothing.structuresexpanded.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.advancement.AdvancementLayout;
import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.client.screen.AdvancementLines;
import net.minecraft.advancement.PlacedAdvancement;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.advancement.AdvancementWidget;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.stat.Stats;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

// Our circular advancement tab (AdvancementLayout): straight lines from each advancement to its parent instead of vanilla's
// right-angled ones (those assume every child sits to the right). Black 3px outline pass, then the white 1px pass, like vanilla.
@Mixin(AdvancementWidget.class)
public abstract class AdvancementWidgetMixin {

    @Shadow
    @Final
    private PlacedAdvancement advancement;
    @Shadow
    private AdvancementWidget parent;
    @Shadow
    @Final
    private List<OrderedText> title;
    @Shadow
    @Final
    private int x;
    @Shadow
    @Final
    private int y;

    @Unique
    private boolean structuresexpanded$ours() {
        return advancement.getRoot().getAdvancementEntry().id().equals(AdvancementLayout.ROOT);
    }

    @Inject(method = "renderLines", at = @At("HEAD"))
    private void structuresexpanded$straightLine(DrawContext context, int originX, int originY, boolean border, CallbackInfo ci) {
        if (parent == null || !structuresexpanded$ours()) {
            return;
        }
        int x1 = originX + parent.getX() + 13, y1 = originY + parent.getY() + 13, x2 = originX + x + 13, y2 = originY + y + 13;
        int dx = x2 - x1, dy = y2 - y1, steps = Math.max(Math.abs(dx), Math.abs(dy));
        if (steps == 0) {
            return;
        }
        int pad = border ? 1 : 0;
        boolean wide = Math.abs(dx) >= Math.abs(dy);
        int runStart = 0;
        for (int i = 1; i <= steps + 1; i++) { // one rectangle per run of pixels on the same row (wide) or column (tall)
            int prev = wide ? y1 + Math.round(dy * (i - 1) / (float) steps) : x1 + Math.round(dx * (i - 1) / (float) steps);
            int next = i > steps ? Integer.MIN_VALUE : wide ? y1 + Math.round(dy * i / (float) steps) : x1 + Math.round(dx * i / (float) steps);
            if (next == prev) {
                continue;
            }
            int a = (wide ? x1 : y1) + Math.round((wide ? dx : dy) * runStart / (float) steps);
            int b = (wide ? x1 : y1) + Math.round((wide ? dx : dy) * (i - 1) / (float) steps);
            int low = Math.min(a, b), high = Math.max(a, b);
            if (wide) {
                AdvancementLines.add(high + 1 + pad, prev + 1 + pad, low - pad, prev - pad);
            } else {
                AdvancementLines.add(prev + 1 + pad, high + 1 + pad, prev - pad, low - pad);
            }
            runStart = i;
        }
    }

    // The whole tree's lines have been gathered once the root's call ends.
    @Inject(method = "renderLines", at = @At("TAIL"))
    private void structuresexpanded$drawLines(DrawContext context, int originX, int originY, boolean border, CallbackInfo ci) {
        if (parent == null && structuresexpanded$ours()) {
            AdvancementLines.draw(context, border ? 0xFF000000 : 0xFFFFFFFF);
        }
    }

    // Counting advancements (ProgressAdvancements) show the real count, e.g. 3,214/10,000, instead of their 10 steps.
    // The numbers are the player's statistics, asked for when the screen opens (AdvancementsScreenMixin).
    @ModifyExpressionValue(method = "drawTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/advancement/AdvancementProgress;getProgressBarFraction()Lnet/minecraft/text/Text;"))
    private Text structuresexpanded$countProgress(Text fraction) {
        ProgressAdvancements.Goal goal = ProgressAdvancements.goal(advancement.getAdvancementEntry().id());
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (goal == null || player == null) {
            return fraction;
        }
        long count = Math.min(player.getStatHandler().getStat(Stats.CUSTOM, goal.stat()) / goal.unit(), goal.total());
        return Text.literal(ProgressAdvancements.shortCount(count) + "/" + ProgressAdvancements.shortCount(goal.total()));
    }

    // ...and get room for it beside the title (vanilla sizes the box for "10/10"), but never past the 200 pixels the title bar
    // texture has (wider and the bar breaks up).
    @Inject(method = "getProgressWidth", at = @At("RETURN"), cancellable = true)
    private void structuresexpanded$countWidth(CallbackInfoReturnable<Integer> cir) {
        ProgressAdvancements.Goal goal = ProgressAdvancements.goal(advancement.getAdvancementEntry().id());
        if (goal != null) {
            TextRenderer text = MinecraftClient.getInstance().textRenderer;
            int titleWidth = Math.max(80, title.stream().mapToInt(text::getWidth).max().orElse(0));
            cir.setReturnValue(Math.min(structuresexpanded$countWidth(goal), 200 - 8 - 29 - titleWidth));
        }
    }

    // A long title wraps onto more lines so the count beside it still fits in the 200 pixels (else the count covers its end).
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/font/TextRenderer;wrapLines(Lnet/minecraft/text/StringVisitable;I)Ljava/util/List;"), index = 1)
    private int structuresexpanded$titleWrap(int width) {
        ProgressAdvancements.Goal goal = ProgressAdvancements.goal(advancement.getAdvancementEntry().id());
        return goal == null ? width : Math.min(width, 200 - 8 - 29 - structuresexpanded$countWidth(goal));
    }

    @Unique
    private static int structuresexpanded$countWidth(ProgressAdvancements.Goal goal) {
        String total = ProgressAdvancements.shortCount(goal.total());
        return MinecraftClient.getInstance().textRenderer.getWidth(total + "/" + total) + 8;
    }

    @WrapOperation(method = "renderLines", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawHorizontalLine(IIII)V"))
    private void structuresexpanded$noElbowH(DrawContext context, int x1, int x2, int y, int colour, Operation<Void> original) {
        if (!structuresexpanded$ours()) {
            original.call(context, x1, x2, y, colour);
        }
    }

    @WrapOperation(method = "renderLines", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawVerticalLine(IIII)V"))
    private void structuresexpanded$noElbowV(DrawContext context, int x, int y1, int y2, int colour, Operation<Void> original) {
        if (!structuresexpanded$ours()) {
            original.call(context, x, y1, y2, colour);
        }
    }
}
