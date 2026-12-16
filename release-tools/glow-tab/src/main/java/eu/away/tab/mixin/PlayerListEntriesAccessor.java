package eu.away.tab.mixin;

import java.util.List;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PlayerListHud.class)
public interface PlayerListEntriesAccessor {
    @Invoker("collectPlayerEntries")
    List<PlayerListEntry> glowTabEntries();
}
