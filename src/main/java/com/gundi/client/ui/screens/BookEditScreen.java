package com.gundi.client.ui.screens;

import com.gundi.client.ui.components.Button;
import com.gundi.client.ui.components.Panel;
import com.gundi.client.ui.components.TextField;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.UiScreen;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import net.minecraft.client.gui.screen.ingame.BookScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.WrittenBookContentComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.BookUpdateC2SPacket;
import net.minecraft.text.RawFilteredPair;
import net.minecraft.util.Hand;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Changes a written book's title and author (the button on the book screen): a small card with two fields and Done. */
public class BookEditScreen extends UiScreen {
    private static final double WIDTH = 240, PAD = 12, HEADER_H = 34, LABEL_H = 14, GAP = 8;

    private final ItemStack book;
    private final Hand hand;

    public BookEditScreen(ItemStack book, Hand hand) {
        super("Edit title & author");
        this.book = book;
        this.hand = hand;
    }

    @Override
    protected void build(Component root) {
        WrittenBookContentComponent content = book.get(DataComponentTypes.WRITTEN_BOOK_CONTENT);
        TextField title = new TextField(content.title().get(client.shouldFilterText()));
        TextField author = new TextField(content.author());
        title.placeholder = "Title";
        author.placeholder = "Author";
        Button done = new Button("Done", () -> save(title.getText(), author.getText()));
        done.primary = true;
        title.onCommit = text -> author.requestFocus();
        author.onCommit = text -> done.action.run();

        root.add(new Card(title, author, done));
        title.requestFocus();
    }

    private void save(String title, String author) {
        WrittenBookContentComponent old = book.get(DataComponentTypes.WRITTEN_BOOK_CONTENT);
        book.set(DataComponentTypes.WRITTEN_BOOK_CONTENT, new WrittenBookContentComponent(RawFilteredPair.of(title), author, old.generation(), old.pages(), old.resolved()));

        BookScreen.Contents contents = new BookScreen.Contents(book.get(DataComponentTypes.WRITTEN_BOOK_CONTENT).getPages(client.shouldFilterText()));
        List<String> pages = new ArrayList<>(contents.getPageCount());
        for (int i = 0; i < contents.getPageCount(); i++) pages.add(contents.getPage(i).getString());

        client.getNetworkHandler().sendPacket(new BookUpdateC2SPacket(hand == Hand.MAIN_HAND ? client.player.getInventory().getSelectedSlot() : 40, pages, Optional.of(title)));
        close();
    }

    /** The centered glass card. */
    private class Card extends Panel {
        private final TextField title, author;
        private final Button done;

        Card(TextField title, TextField author, Button done) {
            this.title = add(title);
            this.author = add(author);
            this.done = add(done);
        }

        @Override
        public void layout() {
            UiScreen screen = screen();
            double h = HEADER_H + (LABEL_H + TextField.HEIGHT + GAP) * 2 + done.height + PAD;
            if (screen != null) bounds((screen.uiWidth() - WIDTH) / 2, (screen.uiHeight() - h) / 2, WIDTH, h);

            double cy = y + HEADER_H + LABEL_H;
            title.bounds(x + PAD, cy, width - PAD * 2, TextField.HEIGHT);
            cy += TextField.HEIGHT + GAP + LABEL_H;
            author.bounds(x + PAD, cy, width - PAD * 2, TextField.HEIGHT);
            cy += TextField.HEIGHT + GAP;
            done.bounds(x + PAD, cy, width - PAD * 2, done.height);
            super.layout();
        }

        @Override
        protected void draw(UiRenderer r) {
            super.draw(r);
            Theme t = theme();
            double lh = r.lineHeight(t.titleSize, UiFontWeight.SEMIBOLD);
            r.text("Edit title & author", x + PAD, y + (HEADER_H - lh) / 2, t.titleSize, UiFontWeight.SEMIBOLD, t.text);
            r.rect(x + PAD, y + HEADER_H - 1, width - PAD * 2, 1, 0, t.border);

            double sh = r.lineHeight(t.badgeSize, UiFontWeight.MEDIUM);
            r.text("Title", x + PAD + 1, title.y - LABEL_H + (LABEL_H - sh) / 2, t.badgeSize, UiFontWeight.MEDIUM, t.textDim);
            r.text("Author", x + PAD + 1, author.y - LABEL_H + (LABEL_H - sh) / 2, t.badgeSize, UiFontWeight.MEDIUM, t.textDim);
        }
    }
}
