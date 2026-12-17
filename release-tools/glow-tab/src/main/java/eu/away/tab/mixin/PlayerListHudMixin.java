package eu.away.tab.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import eu.away.tab.BadgeIcons;
import eu.away.tab.GlowTab;
import eu.away.tab.GlowNameStyle;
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
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerListHud.class)
public abstract class PlayerListHudMixin {
    @Shadow
    public abstract Text getPlayerName(PlayerListEntry entry);

    @Unique
    private int glowTabRow;

    @Unique
    private List<PlayerListEntry> glowTabEntries = List.of();

    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void glowTabStart(DrawContext context, int width, Scoreboard scoreboard,
                              ScoreboardObjective objective, CallbackInfo callback) {
        glowTabRow = 0;
        glowTabEntries = List.of();
    }

    @Inject(method = "collectPlayerEntries", at = @At("RETURN"), require = 0)
    private void glowTabRoster(CallbackInfoReturnable<List<PlayerListEntry>> callback) {
        glowTabEntries = callback.getReturnValue();
        GlowTab.setTabEntries(glowTabEntries);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/hud/PlayerListHud;getPlayerName(Lnet/minecraft/client/network/PlayerListEntry;)Lnet/minecraft/text/Text;"),
        require = 0)
    private Text glowTabBadge(PlayerListHud hud, PlayerListEntry entry, Operation<Text> original) {
        // Keep the label returned by Player Hider, including its anonymous placeholder.
        Text name = original.call(hud, entry);
        name = GlowNameStyle.apply(name, entry.getProfile().id(), entry.getProfile().name());
        GlowTab.Badge badge = GlowTab.badge(entry.getProfile().id());
        return badge == null ? name : Text.empty().append(BadgeIcons.icon(badge)).append(" ").append(name);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V", ordinal = 2), index = 4, require = 0)
    private int glowTabFriendRow(int color) {
        if (glowTabRow >= glowTabEntries.size()) return color;
        PlayerListEntry entry = glowTabEntries.get(glowTabRow++);
        return GlowTab.isFriend(entry) && !getPlayerName(entry).getString().equals("???") ? 0xA4277345 : color;
    }
}
