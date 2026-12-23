package fr.robie.minimessageflow;

import fr.robie.minimessageflow.internal.RootStyle;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TemplateStyleTest {

    private static final Style NOT_ITALIC = Style.style(TextDecoration.ITALIC.withState(false));
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    @Test
    @DisplayName("The root gets the style; the text keeps its own styles over it")
    void rootStyle() {
        MiniMessageFlow flow = MiniMessageFlow.create();
        Template template = flow.compile("<red>Sword %level% <italic>rare").style(NOT_ITALIC);
        Component rendered = template.render(Placeholder.of("level", "3"));
        assertEquals(TextDecoration.State.FALSE, rendered.decoration(TextDecoration.ITALIC));
        assertEquals("Sword 3 rare", PLAIN.serialize(rendered));
        Component italicPart = rendered.children().stream().filter(c -> PLAIN.serialize(c).equals("rare")).findFirst()
                .orElseGet(() -> rendered.children().getLast());
        assertNotEquals(TextDecoration.State.FALSE, italicPart.decoration(TextDecoration.ITALIC));
    }

    @Test
    @DisplayName("A static template is styled once; an empty style gives the template back")
    void staticAndEmpty() {
        MiniMessageFlow flow = MiniMessageFlow.create();
        Template fixed = flow.compile("<gold>Shop").style(NOT_ITALIC);
        assertTrue(fixed.isStatic());
        assertSame(fixed.render(), fixed.render());
        Template plain = flow.compile("x");
        assertSame(plain, plain.style(Style.empty()));
    }

    @Test
    @DisplayName("With remembered renders, unchanged values give the same styled instance, per values")
    void identity() {
        MiniMessageFlow flow = MiniMessageFlow.create();
        Template template = flow.compile("<gray>Coins: %coins%").style(NOT_ITALIC);
        Values steve = flow.newValues().rememberRenders(true).set("coins", 10);
        Values alex = flow.newValues().rememberRenders(true).set("coins", 20);
        Component steveFirst = template.render(steve, null);
        Component alexFirst = template.render(alex, null);
        assertSame(steveFirst, template.render(steve, null));
        assertSame(alexFirst, template.render(alex, null));
        steve.set("coins", 11);
        Component changed = template.render(steve, null);
        assertNotSame(steveFirst, changed);
        assertEquals("Coins: 11", PLAIN.serialize(changed));
        assertEquals(TextDecoration.State.FALSE, changed.decoration(TextDecoration.ITALIC));
    }

    @Test
    @DisplayName("TemplateList.style: every line, and a value with breaks gives styled lines")
    void list() {
        MiniMessageFlow flow = MiniMessageFlow.create();
        TemplateList lore = flow.compileList(List.of("<gray>%desc%", "&oquote"))
                .style(line -> line.source().contains("&o") ? Style.style(TextDecoration.ITALIC.withState(true)) : NOT_ITALIC);
        List<Component> lines = lore.render(Placeholder.of("desc", "a\nb"), null);
        assertEquals(List.of("a", "b", "quote"), lines.stream().map(PLAIN::serialize).toList());
        assertEquals(TextDecoration.State.FALSE, lines.get(0).decoration(TextDecoration.ITALIC));
        assertEquals(TextDecoration.State.FALSE, lines.get(1).decoration(TextDecoration.ITALIC));
        assertEquals(TextDecoration.State.TRUE, lines.get(2).decoration(TextDecoration.ITALIC));
        assertEquals(NamedTextColor.GRAY, colour(lines.get(1)));
    }

    private static MiniMessageFlow flow(boolean nativeCompiler) {
        return MiniMessageFlow.builder().nativeCompiler(nativeCompiler).build();
    }

    /**
     * Each run of text of a component with the italic state it is shown in, as {@code text=STATE}.
     */
    private static List<String> italics(Component component) {
        List<String> runs = new ArrayList<>();
        collect(component, TextDecoration.State.NOT_SET, runs);
        return runs;
    }

    private static void collect(Component component, TextDecoration.State parent, List<String> runs) {
        TextDecoration.State own = component.decoration(TextDecoration.ITALIC);
        TextDecoration.State state = own == TextDecoration.State.NOT_SET ? parent : own;
        if (component instanceof TextComponent text && !text.content().isEmpty()) {
            runs.add(text.content() + "=" + state.name());
        }
        for (Component child : component.children()) {
            collect(child, state, runs);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("defaultStyle: only what asks for italic is, a part of the text or all of it")
    void defaultStyle(boolean nativeCompiler) {
        MiniMessageFlow flow = flow(nativeCompiler);
        assertEquals(List.of("plain=FALSE"), italics(flow.compile("plain").defaultStyle(NOT_ITALIC).render()));
        assertEquals(List.of("a =FALSE", "b=TRUE", " c=FALSE"), italics(flow.compile("a <i>b</i> c").defaultStyle(NOT_ITALIC).render()));
        assertEquals(List.of("a =FALSE", "b=TRUE", " c=FALSE"), italics(flow.compile("a &ob&r c").defaultStyle(NOT_ITALIC).render()));
        assertEquals(List.of("all=TRUE"), italics(flow.compile("&oall").defaultStyle(NOT_ITALIC).render()));
        assertEquals(List.of("all=TRUE"), italics(flow.compile("<gray><i>all").defaultStyle(NOT_ITALIC).render()));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("defaultStyle: right whatever the values, an empty one before an italic text too")
    void defaultStyleValues(boolean nativeCompiler) {
        Template template = flow(nativeCompiler).compile("%prefix%&otext").defaultStyle(NOT_ITALIC);
        assertEquals(List.of("text=TRUE"), italics(template.render(Placeholder.of("prefix", ""))));
        assertEquals(List.of("P=FALSE", "text=TRUE"), italics(template.render(Placeholder.of("prefix", "P"))));
    }

    @Test
    @DisplayName("defaultStyle: a placeholder inside another one, and a template that is not an instance's")
    void defaultStyleOtherTemplates() {
        MiniMessageFlow flow = MiniMessageFlow.create();
        assertEquals(TextDecoration.State.FALSE, flow.compile("%a_%b%_c%").defaultStyle(NOT_ITALIC).render().decoration(TextDecoration.ITALIC));
        Template own = StyledTemplate.of(flow.compile("<i>all"), RootStyle.NONE.withUnder(NOT_ITALIC));
        assertEquals(List.of("all=TRUE"), italics(own.render()));
        assertEquals(List.of("all=FALSE"), italics(own.style(NOT_ITALIC).render()));
    }

    @Test
    @DisplayName("style wins over defaultStyle in any order; an empty default gives the template back")
    void defaultStyleOrder() {
        Template template = MiniMessageFlow.create().compile("text");
        Style red = Style.style(NamedTextColor.RED);
        Style blue = Style.style(NamedTextColor.BLUE);
        assertEquals(NamedTextColor.RED, template.style(red).defaultStyle(blue).render().color());
        assertEquals(NamedTextColor.RED, template.defaultStyle(blue).style(red).render().color());
        assertSame(template, template.defaultStyle(Style.empty()));
    }

    @Test
    @DisplayName("TemplateList.defaultStyle: every line, also those a value's breaks make")
    void defaultStyleList() {
        TemplateList lore = MiniMessageFlow.create().compileList(List.of("%desc%", "&oquote", "<i>%desc%")).defaultStyle(NOT_ITALIC);
        List<Component> lines = lore.render(Placeholder.of("desc", "a\nb"), null);
        assertEquals(List.of("a=FALSE", "b=FALSE", "quote=TRUE", "a=TRUE", "b=TRUE"),
                lines.stream().flatMap(line -> italics(line).stream()).toList());
    }

    private static net.kyori.adventure.text.format.TextColor colour(Component component) {
        if (component.color() != null) return component.color();
        for (Component child : component.children()) {
            if (child.color() != null) return child.color();
        }
        return null;
    }
}
