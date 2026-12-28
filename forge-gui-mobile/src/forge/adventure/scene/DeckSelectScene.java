package forge.adventure.scene;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.DragListener;
import com.badlogic.gdx.utils.Align;
import forge.Forge;
import forge.adventure.player.AdventurePlayer;
import forge.adventure.stage.GameHUD;
import forge.adventure.util.Config;
import forge.adventure.util.Controls;
import forge.adventure.util.Current;
import forge.adventure.util.KeyBinding;
import forge.deck.Deck;
import forge.deck.DeckFormat;
import forge.gui.GuiBase;
import forge.item.PaperCard;
import forge.util.CardTranslation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

import static forge.adventure.scene.DeckGalleryStyle.*;

public class DeckSelectScene extends UIScene {
    private static DeckSelectScene instance;
    private final boolean portrait = !Forge.isLandscapeMode();
    private final boolean compact = portrait || GuiBase.isMobile();
    private final int cols = portrait ? 2 : 3;
    private final int rows = compact && !portrait ? 2 : 3;
    private final int perPage = rows * cols;
    private final int control = compact ? 32 : 23;
    private final int width = getIntendedWidth();
    private final int height = getIntendedHeight();
    private final int libraryWidth = portrait ? width : width - 132;
    private final Table root = new Table();
    private List<Integer> slots;
    private int preview;
    private int page;
    private int moving = -1;
    private DeckOrder order;
    private boolean returningFromEditor;
    private Table overlay;
    private Runnable submit;
    private Runnable previousPage;
    private Runnable nextPage;

    public static DeckSelectScene instance() {
        if (instance == null)
            instance = new DeckSelectScene();
        return instance;
    }

    public DeckSelectScene() {
        super(Forge.isLandscapeMode() ? "ui/deck_selector.json" : "ui/deck_selector_portrait.json");
        // A plane may still ship the legacy selector with its own fixed buttons.
        ui.clearChildren();
        if (screenImage != null)
            ui.addActor(screenImage);
        ui.selectActors.clear();
        place(ui, root, 0, 0, width, height);
    }

    private static String tr(String key, Object... args) {
        return Forge.getLocalizer().getMessage(key, args);
    }

    private static AdventurePlayer player() {
        return Current.player();
    }

    private static int minimum() {
        return player().isCommanderMode() ? DeckFormat.Commander.getMainRange().getMinimum()
                : Config.instance().getConfigData().minDeckSize;
    }

    private static int sizeOf(Deck deck) {
        return deck.getMain().countAll() + (player().isCommanderMode() ? Math.max(0, deck.getCommanders().size() - 1) : 0);
    }

    @Override
    public void enter() {
        super.enter();
        // The gallery is built in code, so UIActor cannot anchor it on the scaled canvas.
        root.setPosition(ui.getWidth() / 2, ui.getHeight() / 2, Align.center);
        GameHUD.getInstance().updateBGM();
        player().refreshDeckColorIdentity();
        order = null;
        moving = -1;
        browse(returningFromEditor ? preview : player().getSelectedDeckIndex());
        returningFromEditor = false;
    }

    private void browse(int slot) {
        slots = player().getVisibleDeckSlots();
        preview = slots.contains(slot) ? slot : player().getSelectedDeckIndex();
        page = slots.indexOf(preview) / perPage;
        rebuild();
    }

    private void rebuild() {
        resetInput();
        root.clearChildren();
        overlay = null;
        Table base = panel(root, 0, 0, width, height, DARK, BRASS);
        int header = control + 9 + (portrait && order == null ? control + 4 : 0);
        header(panel(base, 0, 0, width, header, GREEN, BRASS));
        int libraryHeight = height - header - (portrait ? 68 : 0);
        Table library = place(base, new Table(), 0, header, libraryWidth, libraryHeight);
        int pages = (slots.size() + perPage - 1) / perPage;
        int gridHeight = libraryHeight;
        if (pages > 1) {
            gridHeight -= control + 1;
            pager(library, libraryWidth / 2, gridHeight - 2, page, pages, p -> {
                page = p;
                rebuild();
            });
        }
        int gap = 5;
        int tileW = (libraryWidth - (cols + 1) * gap) / cols;
        int tileH = (gridHeight - (rows + 1) * gap) / rows;
        for (int i = 0; i < perPage && page * perPage + i < slots.size(); i++) {
            int x = gap + i % cols * (tileW + gap);
            int y = gap + i / cols * (tileH + gap);
            tile(library, page * perPage + i, x, y, tileW, tileH);
        }
        Table details = portrait ? panel(base, 0, height - 68, width, 68, PANEL, BRASS)
                : panel(base, libraryWidth, header, width - libraryWidth, height - header, PANEL, BRASS);
        if (order == null)
            details(details);
        else
            moveControls(details);
    }

    private void header(Table bar) {
        int y = 4;
        boolean single = player().hasModifierRule(rule -> rule.singleDeck);
        action(bar, tr(order == null ? "lblBack" : "lblCancel"), 5, y, 44, false, this::back);
        String title = tr(order == null ? "lblDecks" : "lblAdventureReorder");
        Label heading = text(bar, title, 55, 0, order == null ? 68 : 107, control + 9, GOLD, Align.left);
        heading.setFontScale(1.5f);
        if (order == null) {
            action(bar, "Soulforge", portrait ? 5 : 184, portrait ? control + 8 : y, portrait ? width - 10 : 129,
                    true, this::openSoulforge);
        } else if (!portrait) {
            panel(bar, 184, (int) bar.getHeight() / 2, 129, 1, BRASS, null);
            panel(bar, 246, (int) bar.getHeight() / 2 - 2, 5, 5, GOLD, GREEN);
        }
        if (order != null) {
            action(bar, tr("lblDone"), width - 62, y, 57, true, () -> finishOrder(true));
        } else if (!single) {
            text(bar, slots.size() + "/" + player().getMaxDeckCount(), portrait ? 111 : 128, 0, 44, control + 9, MUTED, Align.left);
            int addWidth = portrait ? 34 : 76;
            action(bar, tr("lblAdventureReorder"), width - addWidth - 77, y, 68, false,
                    slots.size() < 2 ? null : this::startOrder);
            action(bar, portrait ? "+" : "+ " + tr("lblNewDeck"), width - addWidth - 5, y, addWidth, true,
                    slots.size() >= player().getMaxDeckCount() ? null : () -> nameDialog(NameAction.NEW));
        }
    }

    private void tile(Table library, int index, int x, int y, int w, int h) {
        int slot = slots.get(index);
        Deck deck = player().getDeck(slot);
        boolean picked = order == null ? preview == slot : index == moving;
        Button tile = place(library, new DeckTile(index, picked), x, y, w, h);
        addToSelectable(tile);
        int inset = picked ? 2 : 1;
        int artHeight = h - 29;
        art(tile, player().getDeckCover(slot), inset, inset, w - 2 * inset, artHeight - inset, false);
        text(tile, deck.getName(), 5, artHeight, w - 10, 14, picked ? GOLD : PAPER, Align.left);
        stats(tile, deck, 5, artHeight + 14, w - 10);
        if (order != null)
            badge(tile, Integer.toString(index + 1), 3, 23, picked ? GOLD : DARK, picked ? INK : PAPER);
        if (slot == player().getSelectedDeckIndex())
            badge(tile, tr("lblAdventureDeckInUse"), order == null ? 3 : w - 44, 41, ACTIVE, PAPER);
        if (picked && order == null)
            place(tile, new CheckMark(), w - 16, 3, 13, 13).setTouchable(Touchable.disabled);
        ClickListener tap = onClick(tile, () -> choose(index));
        if (order != null)
            enableDrag(tile, index, tap);
    }

    private static final class DeckTile extends Button {
        final int position;

        DeckTile(int position, boolean selected) {
            super(style(false, selected));
            this.position = position;
            setName("deck-" + position);
        }
    }

    private static void badge(Button tile, String label, int x, int width, Color fill, Color color) {
        Table badge = panel(tile, x, 3, width, 13, fill, GOLD);
        text(badge, label, 1, 0, width - 2, 13, color, Align.center);
        badge.setTouchable(Touchable.disabled);
    }

    private static void stats(Table parent, Deck deck, int x, int y, int w) {
        int count = sizeOf(deck);
        boolean shortDeck = count < minimum();
        mana(parent, AdventurePlayer.getDeckColorIdentity(deck), x, y + 1, 10);
        String number = shortDeck ? "! " + count + "/" + minimum() : tr("lblNAffectedCards", count);
        text(parent, number, x + 54, y, w - 54, 12, shortDeck ? WARNING : MUTED, Align.right);
    }

    private static void art(Table parent, PaperCard card, int x, int y, int w, int h, boolean full) {
        Table frame = panel(parent, x, y, w, h, DARK, null);
        frame.setTouchable(Touchable.disabled);
        String fallback = card == null ? tr("lblEmptyDeck") : CardTranslation.getTranslatedName(card.getName());
        text(frame, fallback, 3, 0, w - 6, h, MUTED, Align.center);
        place(frame, new Cover(card, full), 0, 0, w, h);
    }

    private void choose(int index) {
        if (order == null) {
            preview = slots.get(index);
            rebuild();
        } else if (moving < 0) {
            moving = index;
            rebuild();
        } else {
            move(moving, index);
        }
    }

    private void details(Table panel) {
        Deck deck = player().getDeck(preview);
        PaperCard cover = player().getDeckCover(preview);
        boolean active = preview == player().getSelectedDeckIndex();
        int w = (int) panel.getWidth(), h = (int) panel.getHeight();
        text(panel, deck.getName(), 7, 4, portrait ? w - 124 : w - 14, 17, PAPER, portrait ? Align.left : Align.center);
        stats(panel, deck, portrait ? w - 113 : 9, portrait ? 7 : 21, portrait ? 106 : w - 18);
        int bottom = h - control - 6;
        int useY = portrait ? bottom : bottom - control - 4;
        int coverY = portrait ? bottom : useY - control - 3;
        if (!portrait) {
            int artH = coverY - 39;
            int artW = Math.round(artH * .715f);
            art(panel, cover, (w - artW) / 2, 37, artW, artH, true);
        }
        action(panel, tr(portrait ? "lblAdventureCover" : "lblAdventureChangeCover"),
                portrait ? 150 : 7, coverY, portrait ? 69 : w - 14, false, cover == null ? null : this::coverDialog);
        action(panel, tr(active ? "lblAdventureDeckInUse" : "lblAdventureUseDeck"), 7, useY,
                portrait ? 78 : w - 14, !active, active ? null : this::activate);
        action(panel, tr(portrait ? "lblEdit" : "lblAdventureDeckEdit"), portrait ? 90 : 7, bottom,
                portrait ? 55 : w - 18 - control, false, this::edit);
        action(panel, "...", w - 7 - control, bottom, control, false, this::more);
    }

    private void activate() {
        Deck deck = player().getDeck(preview);
        Runnable use = () -> {
            player().setSelectedDeckSlot(preview);
            browse(preview);
        };
        if (sizeOf(deck) < minimum())
            confirm(tr("lblAdventureShortDeck", deck.getName(), sizeOf(deck), minimum()), tr("lblAdventureUseDeck"), false, use);
        else
            use.run();
    }

    void openSoulforge() {
        returningFromEditor = true;
        Forge.switchScene(SoulforgeScene.forDeck(preview, index -> preview = index));
    }

    private void edit() {
        TextureRegion background = Forge.lastPreview == null ? getUIBackground() : new TextureRegion(Forge.lastPreview);
        DeckEditScene editor = DeckEditScene.getInstance(background);
        editor.loadDeck(player().getDeck(preview));
        returningFromEditor = true;
        Forge.switchScene(editor);
    }

    private void startOrder() {
        order = new DeckOrder(slots);
        slots = order.slots();
        moving = -1;
        rebuild();
    }

    private void move(int from, int to) {
        order.move(from, to);
        page = to / perPage;
        moving = -1;
        rebuild();
    }

    private void finishOrder(boolean save) {
        if (save)
            preview = order.commit(player(), preview);
        order = null;
        moving = -1;
        browse(preview);
    }

    private void moveControls(Table panel) {
        int w = (int) panel.getWidth(), h = (int) panel.getHeight();
        boolean picked = moving >= 0;
        int bottom = h - control - 6;
        int y = portrait ? 6 : bottom - control - 43;
        if (picked) {
            int slot = slots.get(moving);
            if (!portrait)
                art(panel, player().getDeckCover(slot), 34, 7, w - 68, y - 12, true);
            text(panel, player().getDeck(slot).getName(), 6, y, portrait ? 120 : w - 12, 16, GOLD, Align.center);
        }
        text(panel, tr(picked ? "lblAdventureMoveHere" : "lblAdventureMoveDeck"), portrait && picked ? 132 : 6,
                portrait ? y : y + 17, portrait && picked ? w - 138 : w - 12, 16, PAPER, Align.center);
        if (picked)
            action(panel, tr("lblAdventureMoveTo"), 7, portrait ? bottom : bottom - control - 5,
                    portrait ? 123 : w - 14, true, this::positionDialog);
        action(panel, tr("lblUndo"), portrait && picked ? 136 : 7, bottom,
                portrait && picked ? w - 143 : w - 14, false, !order.canUndo() ? null : () -> {
                    page = order.undo() / perPage;
                    moving = -1;
                    rebuild();
                });
    }

    private void enableDrag(Button tile, int from, ClickListener tap) {
        tile.addListener(new DragListener() {
            private Table ghost;
            private final Vector2 cursor = new Vector2();

            @Override
            public void dragStart(InputEvent event, float x, float y, int pointer) {
                tap.cancel();
                ghost = panel(root, 0, 0, tile.getWidth(), tile.getHeight(), PANEL, GOLD);
                ghost.setTouchable(Touchable.disabled);
                int slot = slots.get(from);
                art(ghost, player().getDeckCover(slot), 2, 2, (int) tile.getWidth() - 4, (int) tile.getHeight() - 19, false);
                text(ghost, player().getDeck(slot).getName(), 3, tile.getHeight() - 17, tile.getWidth() - 6, 16, GOLD, Align.center);
            }

            @Override
            public void drag(InputEvent event, float x, float y, int pointer) {
                root.stageToLocalCoordinates(cursor.set(event.getStageX(), event.getStageY()));
                ghost.setPosition(cursor.x, cursor.y, Align.center);
            }

            @Override
            public void dragStop(InputEvent event, float x, float y, int pointer) {
                ghost.remove();
                if (event.isTouchFocusCancel() || order == null || tile.getStage() != stage)
                    return;
                Actor target = stage.hit(event.getStageX(), event.getStageY(), true);
                if (target instanceof DeckTile destination)
                    move(from, destination.position);
            }
        });
    }

    private void more() {
        int slot = preview;
        Deck target = player().getDeck(slot);
        boolean active = slot == player().getSelectedDeckIndex();
        boolean locked = player().hasModifierRule(rule -> rule.lockDeckCards);
        boolean single = player().hasModifierRule(rule -> rule.singleDeck);
        boolean canCopy = !single && !player().isEmptyDeck(slot) && slots.size() < player().getMaxDeckCount();
        int step = control + 4;
        Table menu = modal(220, 40 + 4 * step + (active || locked ? 19 : 0));
        text(menu, target.getName(), 9, 6, 202, 18, GOLD, Align.center);
        action(menu, tr("lblRename"), 9, 29, 202, false, () -> nameDialog(NameAction.RENAME));
        action(menu, tr("lblCopy"), 9, 29 + step, 202, false, canCopy ? () -> nameDialog(NameAction.COPY) : null);
        action(menu, tr("lblDelete"), 9, 29 + 2 * step, 202, false, active || locked || single ? null : () ->
                confirm(tr("lblAdventureDeleteDeck", target.getName()), tr("lblDelete"), true, () -> {
                    if (slot == preview && slot < player().getDeckCount() && player().getDeck(slot) == target)
                        player().deleteDeck(slot);
                    browse(player().getSelectedDeckIndex());
                }));
        if (active || locked)
            text(menu, tr(locked ? "lblDeckCardsLocked" : "lblAdventureSwitchBeforeDelete"),
                    6, 29 + 3 * step, 208, 18, MUTED, Align.center);
        action(menu, tr("lblCancel"), 9, (int) menu.getHeight() - control - 9, 202, false, this::rebuild);
    }

    private enum NameAction { NEW, RENAME, COPY }

    private void nameDialog(NameAction type) {
        String name = player().getDeck(preview).getName();
        String initial = switch (type) {
            case NEW -> "";
            case RENAME -> name;
            case COPY -> name + " (" + tr("lblCopy") + ")";
        };
        String title = tr(switch (type) {
            case NEW -> "lblNewDeck";
            case RENAME -> "lblRenameDeck";
            case COPY -> "lblCopy";
        });
        inputDialog(title, initial, false, value -> {
            if (value.isBlank())
                return false;
            if (type == NameAction.RENAME) {
                player().renameDeck(preview, value);
                browse(preview);
            } else {
                int slot = player().createDeck(value, type == NameAction.COPY ? preview : null);
                if (slot < 0)
                    return false;
                browse(slot);
            }
            return true;
        });
    }

    private void positionDialog() {
        inputDialog(tr("lblAdventureMoveTo") + " (1 - " + slots.size() + ")", Integer.toString(moving + 1), true, value -> {
            if (value.isEmpty())
                return false;
            int position = Integer.parseInt(value);
            if (position < 1 || position > slots.size())
                return false;
            move(moving, position - 1);
            return true;
        });
    }

    private void inputDialog(String title, String initial, boolean numeric, Predicate<String> accept) {
        Table box = modal(232, 94 + control);
        if (GuiBase.isMobile())
            box.setY(height - box.getHeight() - 5);
        text(box, title, 8, 5, 216, 18, GOLD, Align.center);
        TextField input = place(box, Controls.newTextField(initial), 10, 27, 212, 32);
        if (numeric) {
            input.setTextFieldFilter(new TextField.TextFieldFilter.DigitsOnlyFilter());
            input.setMaxLength(3);
            input.setKeyboardType(Input.OnscreenKeyboardType.NumberPad);
        }
        addToSelectable(input);
        Label error = text(box, "", 10, 61, 212, 18, WARNING, Align.center);
        submit = () -> {
            if (!accept.test(input.getText().trim())) {
                error.setText(numeric ? title : tr("lblAdventureDeckNameRequired"));
                stage.setKeyboardFocus(input);
                input.selectAll();
            }
        };
        action(box, tr("lblCancel"), 10, 83, 103, false, this::rebuild);
        action(box, tr(numeric ? "lblMove" : "lblOK"), 119, 83, 103, true, submit);
        stage.setKeyboardFocus(input);
        input.selectAll();
        if (GuiBase.isMobile())
            input.getOnscreenKeyboard().show(input);
    }

    private void confirm(String question, String positive, boolean destructive, Runnable run) {
        int w = Math.min(width - 20, 310);
        Table box = modal(w, 94 + control);
        Label prompt = text(box, question, 10, 7, w - 20, 70, PAPER, Align.center);
        prompt.setEllipsis(false);
        prompt.setWrap(true);
        Button cancel = action(box, tr("lblCancel"), 9, 83, w / 2 - 12, false, this::rebuild);
        Button accept = action(box, positive, w / 2 + 3, 83, w / 2 - 12, true, () -> {
            rebuild();
            run.run();
        });
        if (destructive) {
            // Keep confirmation below the original Delete target, even after the double-tap interval.
            box.moveBy(0, -control - 8);
            stage.setKeyboardFocus(cancel);
            accept.setTouchable(Touchable.disabled);
            accept.getColor().a = .5f;
            accept.addAction(Actions.delay(.35f, Actions.run(() -> {
                accept.setTouchable(Touchable.enabled);
                accept.getColor().a = 1f;
            })));
        }
    }

    private void coverDialog() {
        Deck deck = player().getDeck(preview);
        Map<String, PaperCard> choices = new LinkedHashMap<>();
        for (var section : deck)
            for (var entry : section.getValue()) {
                PaperCard card = entry.getKey();
                choices.putIfAbsent(card.getImageKey(false), card);
            }
        List<PaperCard> cards = new ArrayList<>(choices.values());
        cards.sort(Comparator.comparing(card -> CardTranslation.getTranslatedName(card.getName()), String.CASE_INSENSITIVE_ORDER));
        PaperCard chosen = choices.get(player().getDeckCover(preview).getImageKey(false));
        showCovers(cards, chosen, cards.indexOf(chosen) / coversPerPage());
    }

    private int coversPerPage() {
        return portrait ? 5 : compact ? 4 : 6;
    }

    private void showCovers(List<PaperCard> cards, PaperCard chosen, int current) {
        int count = coversPerPage();
        int pages = (cards.size() + count - 1) / count;
        int w = portrait ? width - 18 : 384;
        int h = portrait ? 441 : 252;
        Table box = modal(w, h);
        text(box, tr("lblAdventureChooseCover"), 8, 4, w - 16, 17, GOLD, Align.center);
        int artW = portrait ? 105 : 118;
        art(box, chosen, portrait ? (w - artW) / 2 : 11, 25, artW, portrait ? 147 : 166, true);
        int left = portrait ? 9 : 139;
        int top = portrait ? 180 : 24;
        int buttonW = w - left - 9;
        int step = portrait ? 36 : compact ? 37 : 25;
        for (int i = current * count; i < Math.min(cards.size(), (current + 1) * count); i++) {
            PaperCard card = cards.get(i);
            Button row = place(box, new Button(style(false, card == chosen)), left, top + i % count * step, buttonW, step - 2);
            row.setName("cover-" + i);
            addToSelectable(row);
            art(row, card, 2, 2, 40, step - 6, false);
            String print = card.getEdition() + " " + card.getArtIndex();
            text(row, CardTranslation.getTranslatedName(card.getName()), 46, 0, buttonW - 88, step - 2,
                    card == chosen ? GOLD : PAPER, Align.left);
            text(row, print, buttonW - 41, 0, 37, step - 2, MUTED, Align.right);
            onClick(row, () -> showCovers(cards, card, current));
        }
        if (pages > 1)
            pager(box, left + buttonW / 2, top + count * step, current, pages, p -> showCovers(cards, chosen, p));
        action(box, tr("lblCancel"), 9, h - control - 8, w / 2 - 12, false, this::rebuild);
        action(box, tr("lblAdventureSetCover"), w / 2 + 3, h - control - 8, w / 2 - 12, true, () -> {
            player().setDeckCover(preview, chosen);
            rebuild();
        });
    }

    private void pager(Table parent, int center, int y, int current, int pages, IntConsumer select) {
        previousPage = current > 0 ? () -> select.accept(current - 1) : null;
        nextPage = current + 1 < pages ? () -> select.accept(current + 1) : null;
        action(parent, "<", center - 64, y, 34, false, previousPage);
        text(parent, (current + 1) + " / " + pages, center - 28, y, 56, control, PAPER, Align.center);
        action(parent, ">", center + 30, y, 34, false, nextPage);
    }

    private Table modal(int w, int h) {
        resetInput();
        if (overlay != null)
            overlay.remove();
        overlay = panel(root, 0, 0, width, height, Color.valueOf("050a08d5"), null);
        overlay.setTouchable(Touchable.enabled);
        return panel(overlay, (width - w) / 2, (height - h) / 2, w, h, GREEN, GOLD);
    }

    private Button action(Table parent, String label, int x, int y, int w, boolean primary, Runnable task) {
        Button button = place(parent, new Button(style(primary, false)), x, y, w, control);
        button.setName(label);
        Color color = task == null ? MUTED : primary ? INK : PAPER;
        Label caption = text(button, label, 2, 0, w - 4, control, color, Align.center);
        if (caption.getPrefWidth() > w - 4)
            caption.setFontScale(Math.max(.75f, (w - 4) / caption.getPrefWidth()));
        if (task == null) {
            button.setDisabled(true);
            button.setTouchable(Touchable.disabled);
        } else {
            onClick(button, task);
            addToSelectable(button);
        }
        return button;
    }

    private ClickListener onClick(Button button, Runnable task) {
        ClickListener listener = new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                // Keyboard and controller presses fire directly on the actor, bypassing touch hit testing.
                if (event.isTouchFocusCancel() || !button.isTouchable() || button.getStage() != stage
                        || (overlay != null && !button.isDescendantOf(overlay)))
                    return;
                boolean keyboard = event.getPointer() == -1;
                String name = button.getName();
                task.run();
                if (keyboard && stage.getKeyboardFocus() == null) {
                    for (Selectable item : getPossibleSelection()) {
                        if (name != null && name.equals(item.actor.getName())) {
                            selectActor(item);
                            break;
                        }
                    }
                }
            }
        };
        button.addListener(listener);
        return listener;
    }

    private void resetInput() {
        // Removing a table alone leaves pressed children listening for the eventual release.
        stage.cancelTouchFocus();
        if (submit != null && GuiBase.isMobile())
            Gdx.input.setOnscreenKeyboardVisible(false);
        stage.setKeyboardFocus(null);
        clearSelectable();
        submit = null;
        previousPage = nextPage = null;
    }

    @Override
    public boolean keyPressed(int keycode) {
        if (KeyBinding.Back.isPressed(keycode))
            return back();
        if (!dialogs.isEmpty())
            return super.keyPressed(keycode);
        if (stage.getKeyboardFocus() instanceof TextField && submit != null) {
            if (keycode == Input.Keys.ENTER)
                submit.run();
            else if (keycode == Input.Keys.BUTTON_A || keycode == Input.Keys.DPAD_DOWN || keycode == Input.Keys.DPAD_UP)
                return super.keyPressed(keycode);
            return true;
        }
        if (KeyBinding.ScrollUp.isPressed(keycode) && previousPage != null)
            previousPage.run();
        else if (KeyBinding.ScrollDown.isPressed(keycode) && nextPage != null)
            nextPage.run();
        else
            return super.keyPressed(keycode);
        return true;
    }

    @Override
    public boolean back() {
        if (!dialogs.isEmpty())
            removeDialog();
        else if (overlay != null)
            rebuild();
        else if (order != null)
            finishOrder(false);
        else if (sizeOf(player().getSelectedDeck()) < minimum())
            confirm(tr("lblAdventureDeckSelectionWarning", minimum()), tr("lblContinue"), false, super::back);
        else
            return super.back();
        return true;
    }
}
