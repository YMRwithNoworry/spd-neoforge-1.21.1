package com.example.spd.client;

import com.example.spd.Spd;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/** 原生手册：本地 Markdown、章节导航、链接和滚动，无额外框架依赖。 */
public final class SpdGuidebookScreen extends Screen {
    private static final List<String> CHAPTERS = List.of("index", "guide/index", "guide/mobs", "guide/items", "guide/biomes", "guide/mechanics");
    private static final Pattern INLINE = Pattern.compile("\\*\\*(.+?)\\*\\*|\\[([^\\]]+)\\]\\(([^)]+)\\)");
    private final List<FormattedCharSequence> lines = new ArrayList<>();
    private String chapter = "index";
    private int scroll;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    private int textX;
    private int textY;
    private int textWidth;
    private int visibleLines;

    public SpdGuidebookScreen() { super(Component.translatable("item.spd.guidebook")); }
    public static void open() { Minecraft.getInstance().setScreen(new SpdGuidebookScreen()); }

    @Override protected void init() {
        panelWidth = Math.min(680, width - 16);
        panelHeight = Math.min(420, height - 16);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        textX = left + 130;
        textY = top + 36;
        textWidth = Math.max(40, panelWidth - 146);
        visibleLines = Math.max(1, (panelHeight - 58) / 12);
        for (int index = 0; index < CHAPTERS.size(); index++) {
            String path = CHAPTERS.get(index);
            String label = heading(readChapter(path));
            addRenderableWidget(Button.builder(Component.literal(label), button -> selectChapter(path))
                    .bounds(left + 10, top + 44 + index * 24, 108, 20).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
                .bounds(left + 10, top + panelHeight - 30, 108, 20).build());
        loadChapter();
    }
    public void selectChapter(String path) {
        if (!CHAPTERS.contains(path)) return;
        chapter = path;
        scroll = 0;
        loadChapter();
    }
    public int lineCount() { return lines.size(); }
    public String selectedChapter() { return chapter; }

    private String readChapter(String path) {
        String language = minecraft.getLanguageManager().getSelected();
        for (String candidate : List.of(language, "en_us")) {
            ResourceLocation resource = new ResourceLocation(Spd.MOD_ID, "ageratum/" + candidate + "/" + path + ".md");
            var found = minecraft.getResourceManager().getResource(resource);
            if (found.isEmpty()) continue;
            try (var reader = found.get().openAsReader()) {
                StringBuilder text = new StringBuilder();
                char[] buffer = new char[4096];
                int count;
                while ((count = reader.read(buffer)) >= 0) text.append(buffer, 0, count);
                String body = text.toString().replace("\r\n", "\n");
                if (body.startsWith("---\n")) {
                    int end = body.indexOf("\n---", 4);
                    if (end >= 0) body = body.substring(end + 4).stripLeading();
                }
                return body;
            } catch (IOException exception) {
                Spd.LOGGER.warn("Cannot read guidebook chapter {}", resource, exception);
            }
        }
        return "# " + title.getString();
    }
    private static String heading(String body) {
        return body.lines().filter(line -> line.startsWith("# ")).map(line -> line.substring(2)).findFirst().orElse("SPD");
    }
    private void loadChapter() {
        lines.clear();
        for (String raw : readChapter(chapter).split("\n", -1)) {
            // 图片资源在原版目录中并不齐全；目录顶部使用已存在的书本物品图标。
            if (raw.startsWith("![") || raw.startsWith(":::") || raw.matches("[| :\\-]+")) continue;
            boolean heading = raw.startsWith("#");
            String text = heading ? raw.replaceFirst("^#+\\s*", "") : raw;
            if (text.startsWith("- ")) text = "• " + text.substring(2);
            MutableComponent component = Component.empty();
            var matcher = INLINE.matcher(text);
            int offset = 0;
            while (matcher.find()) {
                component.append(Component.literal(text.substring(offset, matcher.start())));
                if (matcher.group(1) != null) {
                    component.append(Component.literal(matcher.group(1)).withStyle(style -> style.withBold(true)));
                } else {
                    String target = resolveLink(matcher.group(3));
                    component.append(Component.literal(matcher.group(2)).withStyle(style -> style.withColor(0xD56C79)
                            .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE, target))));
                }
                offset = matcher.end();
            }
            component.append(Component.literal(text.substring(offset)));
            if (heading) component.withStyle(style -> style.withBold(true).withColor(0xF0BCC3));
            if (text.isBlank()) lines.add(FormattedCharSequence.EMPTY);
            else lines.addAll(font.split(component, textWidth));
        }
        scroll = Math.min(scroll, Math.max(0, lines.size() - visibleLines));
    }
    private String resolveLink(String target) {
        if (CHAPTERS.contains(target)) return target;
        String relative = chapter.contains("/") ? chapter.substring(0, chapter.lastIndexOf('/') + 1) + target : target;
        return relative.endsWith(".md") ? relative.substring(0, relative.length() - 3) : relative;
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xFF17171B);
        graphics.fill(left + 123, top + 30, left + panelWidth - 8, top + panelHeight - 22, 0xFF242127);
        graphics.drawString(font, title, left + 12, top + 12, 0xF0BCC3, false);
        graphics.renderItem(Spd.GUIDEBOOK.get().getDefaultInstance(), left + 103, top + 8);
        graphics.enableScissor(textX, textY, textX + textWidth, textY + visibleLines * 12);
        for (int index = scroll; index < Math.min(lines.size(), scroll + visibleLines); index++) {
            graphics.drawString(font, lines.get(index), textX, textY + (index - scroll) * 12, 0xE4DEE4, false);
        }
        graphics.disableScissor();
        graphics.drawString(font, (scroll + 1) + " / " + Math.max(1, lines.size()), textX, top + panelHeight - 15, 0xA29BA5, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        scroll = Math.max(0, Math.min(Math.max(0, lines.size() - visibleLines), scroll - (int) Math.signum(delta) * 3));
        return true;
    }
    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && mouseX >= textX && mouseX < textX + textWidth && mouseY >= textY && mouseY < textY + visibleLines * 12) {
            int index = scroll + (int) ((mouseY - textY) / 12);
            if (index < lines.size()) {
                Style style = font.getSplitter().componentStyleAtWidth(lines.get(index), (int) (mouseX - textX));
                if (style != null && style.getClickEvent() != null) {
                    selectChapter(style.getClickEvent().getValue());
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
    @Override public boolean isPauseScreen() { return false; }
}
