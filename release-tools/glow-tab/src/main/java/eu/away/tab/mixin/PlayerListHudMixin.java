package eu.away.tab.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import eu.away.tab.GlowTab;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerListHud.class)
public abstract class PlayerListHudMixin {
    @Shadow
    public abstract Text getPlayerName(PlayerListEntry entry);

    @Unique
    private int glowTabRow;

    @Inject(method = "render", at = @At("HEAD"))
    private void glowTabStart(DrawContext context, int width, Scoreboard scoreboard,
                              ScoreboardObjective objective, CallbackInfo callback) {
        glowTabRow = 0;
    }

    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void glowTabBadge(PlayerListEntry entry, CallbackInfoReturnable<Text> callback) {
        Text name = callback.getReturnValue();
        GlowTab.Badge badge = GlowTab.badge(entry.getProfile().id());
        if (badge == null || name.getString().equals("???")) return;

        int gold = (int) Math.round(28 * (1 + Math.sin(System.nanoTime() / 360_000_000.0)));
        int color = badge.premium() ? 0xFFA827 + (gold << 8) + gold : 0xFFFFFF;
        var prefix = Text.empty().append(Text.literal("✦").styled(style -> style.withColor(color))).append(" ");
        if (badge.og()) {
            prefix.append(Text.literal("◆").styled(style -> style.withColor(0xBD92FF))).append(" ");
        }
        callback.setReturnValue(prefix.append(name));
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V", ordinal = 2))
    private void glowTabFriendRow(DrawContext context, int left, int top, int right, int bottom, int color,
                                  Operation<Void> draw, @Local(ordinal = 0) List<PlayerListEntry> entries) {
        PlayerListEntry entry = entries.get(glowTabRow++);
        boolean friend = GlowTab.isFriend(entry) && !getPlayerName(entry).getString().equals("???");
        draw.call(context, left, top, right, bottom, friend ? 0xA4277345 : color);
    }
}
