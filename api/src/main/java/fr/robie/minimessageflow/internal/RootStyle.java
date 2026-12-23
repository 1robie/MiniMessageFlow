package fr.robie.minimessageflow.internal;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.Style;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

/**
 * What a template sets on the root of its renders: a style over the root's own ({@code Template.style}) and one
 * under it ({@code Template.defaultStyle}). The order they were given in does not matter.
 * <p>
 * Internal: not part of the public API.
 *
 * @param over  set over the root's own style
 * @param under what the root's own style, and {@code over}, leave unset
 */
@ApiStatus.Internal
public record RootStyle(@NotNull Style over, @NotNull Style under) {

    public static final RootStyle NONE = new RootStyle(Style.empty(), Style.empty());

    public @NotNull RootStyle withOver(@NotNull Style style) {
        return style.isEmpty() ? this : new RootStyle(this.over.merge(style), this.under);
    }

    /**
     * With a default style added; as with {@link #withOver}, the last one given wins.
     */
    public @NotNull RootStyle withUnder(@NotNull Style style) {
        return style.isEmpty() ? this : new RootStyle(this.over, this.under.merge(style));
    }

    public boolean isEmpty() {
        return this.over.isEmpty() && this.under.isEmpty();
    }

    public @NotNull Component apply(@NotNull Component rendered) {
        Style style = rendered.style();
        if (!this.over.isEmpty()) {
            style = style.merge(this.over);
        }
        if (!this.under.isEmpty()) {
            style = style.merge(this.under, Style.Merge.Strategy.IF_ABSENT_ON_TARGET);
        }
        return rendered.style(style);
    }
}
