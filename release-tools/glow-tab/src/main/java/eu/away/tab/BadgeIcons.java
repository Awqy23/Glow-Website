package eu.away.tab;

import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class BadgeIcons {
    private static final StyleSpriteSource FONT = new StyleSpriteSource.Font(Identifier.of("glow_tab", "badges"));
    private static final int FIRST_GLYPH = 0xE100;
    private static final int STILL_PREMIUM = 1;
    private static final int FOUNDER = 9;
    private static final int STILL_PREMIUM_FOUNDER = 10;

    private static final int OWNER = 18;

    private BadgeIcons() {
    }

    public static Text icon(GlowTab.Badge badge) {
        long step = Math.floorMod(System.nanoTime() / 95_000_000L, 36L);
        int glint = step >= 1 && step <= 7 ? (int) step : 0;
        int offset = switch (badge) {
            case OWNER -> OWNER;
            case STANDARD -> 0;
            case PREMIUM -> STILL_PREMIUM + glint;
            case OG -> FOUNDER;
            case PREMIUM_OG -> STILL_PREMIUM_FOUNDER + glint;
        };
        return Text.literal(Character.toString(FIRST_GLYPH + offset))
            .styled(style -> style.withFont(FONT).withColor(0xFFFFFF));
    }
}
