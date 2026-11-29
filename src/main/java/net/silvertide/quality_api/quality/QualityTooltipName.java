package net.silvertide.quality_api.quality;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.silvertide.quality_api.Config;
import net.silvertide.quality_api.QualityAPI;

public final class QualityTooltipName {
    private static final ResourceLocation STAR_FONT = QualityAPI.id("stars");
    private static final String FILLED_STAR = "\uE000";
    private static final String EMPTY_STAR = "\uE001";

    private QualityTooltipName() {}

    public static Component of(Component tierName, Quality quality) {
        boolean clientConfigLoaded = Config.CLIENT_SPEC.isLoaded();
        return of(tierName, quality,
                clientConfigLoaded ? Config.QUALITY_TOOLTIP_STYLE.get() : Config.TooltipStyle.BOTH,
                clientConfigLoaded && Config.SHOW_EMPTY_STARS.get());
    }

    public static Component of(Component tierName, Quality quality, Config.TooltipStyle style, boolean showEmptyStars) {
        Snapshot snapshot = Snapshot.current();
        int filledStars = snapshot.starsFor(quality.level());
        if (style == Config.TooltipStyle.TEXT || filledStars == 0) return tierName;
        int emptyStars = showEmptyStars ? snapshot.starsInTotal() - filledStars : 0;
        MutableComponent stars = Component.literal(FILLED_STAR.repeat(filledStars))
                .withStyle(Style.EMPTY.withFont(STAR_FONT).withColor(quality.color()));
        if (emptyStars > 0) stars.append(Component.literal(EMPTY_STAR.repeat(emptyStars)).withStyle(ChatFormatting.GRAY));
        if (style == Config.TooltipStyle.SYMBOLS) return Component.empty().append(stars);
        return tierName.copy().append(" ").append(stars);
    }
}
