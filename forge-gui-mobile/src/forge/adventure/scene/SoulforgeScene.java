package forge.adventure.scene;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import forge.Forge;
import forge.StaticData;
import forge.adventure.champion.ChampionBuild;
import forge.adventure.champion.ChampionCard;
import forge.adventure.champion.ChampionPart;
import forge.adventure.champion.ChampionPart.Slot;
import forge.adventure.champion.ChampionProgress;
import forge.adventure.champion.InvocationBuild;
import forge.adventure.champion.InvocationCard;
import forge.adventure.champion.InvocationCore;
import forge.adventure.champion.InvocationModifier;
import forge.adventure.champion.InvocationPart;
import forge.adventure.champion.Soulforge;
import forge.adventure.champion.SoulforgePart;
import forge.adventure.player.AdventurePlayer;
import forge.adventure.scene.SoulforgeIndex.Filter;
import forge.adventure.util.Current;
import forge.adventure.util.KeyBinding;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.gui.GuiBase;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;

import static forge.adventure.scene.SoulforgeSkin.*;

/** Adventure's deck-specific card workshop. A preview never enters the player's collection. */
public final class SoulforgeScene extends UIScene {
    private enum Mode { BROWSE, RENAME, PURCHASE, DECKS, CARD, FIND, GUIDE }
    private enum Kind { NORMAL, GOLDEN, SLOT, MODIFIER, TOGGLE, INVISIBLE, RESULT }

    private record Control(String id, String label, String icon, Kind kind, float x, float y, float w, float h,
                           Runnable action, SoulforgeIndex.Row result) {
        boolean contains(float px, float py) {
            return px >= x && px <= x + w && py >= y && py <= y + h;
        }
    }

    private static final float HEADER = 66, TOOLS = 56, FOOTER = 46;
    private static SoulforgeScene instance;
    private final SoulforgeSkin skin = new SoulforgeSkin();
    private final SoulforgeMap map = new SoulforgeMap();
    private final List<Control> controls = new ArrayList<>();
    private final Actor surface;
    private final Pointer pointer = new Pointer();
    private final int[] ready = new int[Slot.values().length];
    private int readyCount;
    private SoulforgeIndex index;
    private IntConsumer returnToGallery;
    private int deckIndex, page;
    private List<Integer> decks;
    private Mode mode = Mode.BROWSE;
    private Slot slot = Slot.Body;
    private ChampionPart selected;
    private boolean mastery, debug, portrait;
    private ChampionBuild equipped;
    private InvocationBuild spellView;
    private InvocationPart spellFocus;
    private InvocationModifier.Slot modifierWeb;
    private boolean alternateRank;
    private InvocationBuild beforeLockedModifier;
    private InvocationModifier modifier;
    private InvocationPanel invocation;
    private SoulforgePreview preview, comparison;
    private SoulforgePreview.Requirements requirements;
    private boolean previewOnly;
    private ChampionProgress progress;
    private String countLabel, placement;
    private float width, height, left, top, detail, cardX, cardY, cardW, cardH;
    private float dialogX, dialogY, dialogW, dialogH;
    private TextField field;
    private String error = "";
    private Control hovered;
    private SoulforgeMap.Spot pointed;
    private boolean keyboard;
    private int keyboardIndex = -1;

    static SoulforgeScene forDeck(int index, IntConsumer onReturn) {
        if (instance == null) instance = new SoulforgeScene();
        instance.deckIndex = index;
        instance.returnToGallery = onReturn;
        instance.mode = Mode.BROWSE;
        instance.selected = null;
        instance.spellView = null;
        instance.modifier = null;
        instance.spellFocus = null;
        instance.modifierWeb = null;
        instance.beforeLockedModifier = null;
        instance.slot = Slot.Body;
        instance.debug = false;
        instance.map.reset();
        return instance;
    }

    private SoulforgeScene() {
        super("ui/soulforge.json");
        surface = new Actor() {
            @Override
            public void draw(Batch batch, float parentAlpha) {
                paint(batch);
            }
        };
        surface.setName("soulforge");
        surface.addListener(pointer);
        ui.addActor(surface);
    }

    private AdventurePlayer player() {
        return Current.player();
    }

    private Deck deck() {
        return player().getDeck(deckIndex);
    }

    @Override
    public void enter() {
        super.enter();
        progress = player().getSoulforge().progress();
        decks = player().getVisibleDeckSlots();
        if (!decks.contains(deckIndex)) deckIndex = player().getSelectedDeckIndex();
        stage.setScrollFocus(surface);
        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    @Override
    public void resize(int screenW, int screenH) {
        if (screenW < 1 || screenH < 1) return;
        float aspect = screenW / (float) screenH;
        portrait = aspect < 1.12f;
        // Keep circles round on windows that don't have the Adventure plane's default aspect.
        width = portrait ? Math.max(660, 1080 * aspect) : Math.max(1040, 800 * aspect);
        height = width / aspect;
        stage.getViewport().setWorldSize(width, height);
        super.resize(screenW, screenH);
        ui.setSize(width, height);
        surface.setSize(width, height);
        left = portrait ? 0 : Math.min(width * .297f, 343);
        top = HEADER + (portrait ? 258 : 0);
        cardW = portrait ? 159 : Math.min(left - 26, (height - HEADER - 301) / 1.41f);
        cardH = cardW * 1.41f;
        cardX = portrait ? 14 : (left - cardW) / 2;
        cardY = HEADER + 13;
        map.reset();
        if (progress != null) rebuild();
    }

    private void rebuild() {
        controls.clear();
        hovered = null;
        pointed = null;
        keyboardIndex = -1;
        keyboard = false;
        Soulforge forge = player().getSoulforge();
        equipped = forge.build(deck());
        DeckSection section = Soulforge.placement(deck(), spellView == null ? ChampionCard.class : InvocationCard.class);
        placement = section == null ? "Add from Collection" : section == DeckSection.Main ? "In main deck" : "In sideboard";
        if (spellView != null) {
            invocation = new InvocationPanel(forge.invocation(deck()), spellView, progress, modifier, modifierWeb, debug);
            detail = (portrait ? 217 : 202) + (invocation.showModifier ? 45 : modifier == null ? 0 : 27);
            float mapHeight = height - top - TOOLS - detail;
            if (modifierWeb != null) {
                map.updateModifiers(left, top + TOOLS, width - left, mapHeight, modifierWeb, (InvocationModifier) spellFocus,
                        progress, invocation.equipped, spellView, debug);
            } else {
                map.updateCores(left, top + TOOLS, width - left, mapHeight, (InvocationCore) spellFocus,
                        progress, invocation.equipped, debug);
            }
            readyCount = invocation.ready;
            int size = modifierWeb != null ? InvocationModifier.parts(modifierWeb).size() : InvocationCore.values().length;
            countLabel = invocation.owned + " / " + size + " unlocked";
            mastery = invocation.compatible ? spellView.usesMastery(invocation.selected) : alternateRank;
            preview = invocation.preview;
            comparison = mode == Mode.CARD && !spellView.equals(invocation.equipped)
                    ? new SoulforgePreview(invocation.equipped.card(), false) : null;
        } else {
            invocation = null;
            rebuildChampion();
        }
        if (mode == Mode.BROWSE) buildControls();
        else buildDialog();
    }

    private void rebuildChampion() {
        ChampionBuild view = selected == null ? equipped : equipped.with(selected, mastery);
        preview = new SoulforgePreview(view, !view.equals(equipped));
        comparison = mode == Mode.CARD && !view.equals(equipped) ? new SoulforgePreview(equipped, false) : null;
        int owned = 0;
        int total = 0;
        readyCount = 0;
        Arrays.fill(ready, 0);
        for (ChampionPart part : ChampionPart.all()) {
            if (progress.ready(part)) {
                readyCount++;
                ready[part.slot().ordinal()]++;
            }
            if (part.slot() == slot) {
                total++;
                if (progress.unlocked(part)) owned++;
            }
        }
        countLabel = owned + " / " + total + " unlocked";
        requirements = SoulforgePreview.requirements(skin, selected, progress, width - left);
        detail = selected == null ? FOOTER : portrait ? 214 : 188;
        if (requirements != null) detail += requirements.extraHeight();
        map.update(left, top + TOOLS, width - left, height - top - TOOLS - detail, slot, selected,
                progress, equipped.get(slot), debug);
    }

    private void control(String id, String label, String icon, Kind kind, float x, float y, float w, float h, Runnable action) {
        controls.add(new Control(id, label, icon, kind, x, y, w, h, action, null));
    }

    private void action(String id, String label, float x, float y, float w, float h, boolean gold, Runnable task) {
        control(id, label, null, gold ? Kind.GOLDEN : Kind.NORMAL, x, y, w, h, task);
    }

    private void icon(String id, String symbol, float x, float y, float size, Runnable task) {
        control(id, "", symbol, Kind.NORMAL, x, y, size, size, task);
    }

    private void buildControls() {
        icon("back", "back", 12, 12, 42, this::back);
        float chooser = Math.min(266, width * .256f);
        float tabs = tabStart();
        action("champion", "Champion", tabs, 12, 114, 42, invocation == null, () -> switchCard(false));
        action("invocation", "Invocation", tabs + 117, 12, 114, 42, invocation != null, () -> switchCard(true));
        action("guide", "?", tabs + 240, 12, 42, 42, false, () -> modal(Mode.GUIDE));
        control("decks", deck().getName(), "deck", Kind.NORMAL, width - chooser - 142, 12, chooser, 42, () -> {
            page = decks.indexOf(deckIndex) / 8;
            modal(Mode.DECKS);
        });
        control("rename", "", "", Kind.INVISIBLE, cardX, cardY, cardW, cardW * .15f, () -> modal(Mode.RENAME));
        control("card", "", "", Kind.INVISIBLE, cardX, cardY + cardW * .15f, cardW,
                cardH - cardW * .15f, () -> modal(Mode.CARD));
        float x = portrait ? 190 : 13;
        float w = portrait ? width - 206 : left - 26;
        float sy = portrait ? HEADER + 12 : cardY + cardH + (invocation == null ? 24 : 12);
        if (invocation != null) {
            buildSpellControls(x, sy, w);
            return;
        }
        float step = portrait ? 39 : Math.min(58, (height - sy - 44) / 5);
        for (Slot key : Slot.values()) {
            control(key.name(), key.name(), key.name(), Kind.SLOT, x, sy, w, step - 5, () -> chooseSlot(key));
            sy += step;
        }
        control("edit", placement, "deck", Kind.NORMAL, x, sy + 1, w, portrait ? 36 : 35, this::editDeck);
        control("find", "Find", "search", Kind.NORMAL, width - (selected == null ? 300 : 107), top + 8, 94, 40,
                () -> openIndex(Filter.ALL));
        if (selected == null) {
            icon("minus", "minus", width - 196, top + 8, 40, () -> zoom(.8f));
            icon("plus", "plus", width - 101, top + 8, 40, () -> zoom(1.25f));
            icon("fit", "fit", width - 52, top + 8, 40, map::fit);
            float right = width - 13;
            if (readyCount > 0) {
                control("ready", readyCount + " ready", "ready", Kind.NORMAL, right - 130, height - 41, 130, 36,
                        () -> openIndex(Filter.READY));
                right -= 138;
            }
            if (progress.newCount(invocation != null) > 0) {
                control("new", progress.newCount(invocation != null) + " new", "spark", Kind.NORMAL, right - 115, height - 41, 115, 36,
                        () -> openIndex(Filter.NEW));
                right -= 123;
            }
            SoulforgePart tracked = progress.tracked();
            if (tracked instanceof ChampionPart) {
                String message = tracked.name() + "  ·  " + progress.trackedProgress();
                if (progress.available(tracked) && !progress.ready(tracked)) {
                    message += "  ·  " + progress.objective(tracked).description;
                }
                control("goal", message, "star", Kind.NORMAL, left + 13, height - 41,
                        right - left - 13, 36, () -> openResult(tracked));
            }
        } else {
            control("web", "Back to web", "back", Kind.NORMAL, left + 13, top + 8, 153, 40, this::unfocus);
            if (width - left < 765) icon("locate", "fit", width - 155, top + 8, 40, this::locate);
            else control("locate", "Locate", "fit", Kind.NORMAL, width - 233, top + 8, 118, 40, this::locate);
            if (progress.visible(selected) && !progress.mastered(selected)) {
                String label = progress.tracked() == selected ? "Tracking" : "Track";
                control("track", label, "star", Kind.NORMAL, width - 319, height - detail + 14, 126, 40,
                        this::toggleTrack);
            }
            control("mastery", "Mastered", "master", Kind.TOGGLE, width - 184, height - detail + 14,
                    164, 40, () -> { mastery = !mastery; rebuild(); });
            boolean unlocked = progress.unlocked(selected);
            boolean ownedTier = unlocked && (!mastery || progress.mastered(selected));
            boolean used = equipped.get(slot) != null && equipped.get(slot).part() == selected
                    && equipped.get(slot).mastered() == mastery;
            float ax = width - 191, ay = height - 66;
            if (ownedTier) {
                if (used) {
                    action("remove", slot == Slot.Body ? "Equipped" : "Unequip", ax, ay, 170, 46, false,
                            slot == Slot.Body ? null : () -> equip(equipped.without(slot)));
                } else {
                    action("equip", "Equip part", ax, ay, 170, 46, true, () -> equip(equipped.with(selected, mastery)));
                }
            } else {
                int price = progress.price(selected);
                String label = unlocked ? "Master" : "Unlock";
                if (price > 0) label += " · " + price + " shards";
                else if (!unlocked) label = "Auto-unlock";
                if (progress.ready(selected) && player().getShards() < price) {
                    label = "Need " + (price - player().getShards()) + " more shards";
                }
                boolean mayBuy = progress.ready(selected) && player().getShards() >= price;
                action("purchase", label, ax, ay, 170, 46, true, mayBuy ? () -> modal(Mode.PURCHASE) : null);
            }
        }
    }

    private float tabStart() {
        return Math.min(349, width - Math.min(266, width * .256f) - 431);
    }

    private float spellGoalWidth(float right) {
        float space = right - left - 122; // preserve the Cores heading and the button gap
        return progress.tracked() instanceof InvocationPart && space >= 125 ? Math.min(space, 256) : 0;
    }

    private void buildSpellControls(float x, float y, float w) {
        float step = Math.min(51, ((portrait ? top : height) - y - 8) / 6);
        float button = step - 5;
        float speed = (w - 5) / 2;
        boolean slow = spellView.supports(false), fast = spellView.supports(true);
        action("sorcery", slow ? "Sorcery   " + spellView.cost(false) : "Sorcery  —", x, y, speed, button,
                !spellView.instant(), slow ? () -> timing(false) : null);
        action("instant", fast ? "Instant   " + spellView.cost(true) : "Instant  —", x + speed + 5, y, speed, button,
                spellView.instant(), fast ? () -> timing(true) : null);
        y += step;
        control("Core", "Core", "spark", Kind.MODIFIER, x, y, w, button, () -> openWeb(null));
        for (var slot : InvocationModifier.Slot.values()) {
            y += step;
            var part = spellView.part(slot);
            Runnable open = () -> openWeb(slot);
            control(slot.name(), slot.name(), null, Kind.MODIFIER, x, y, w - button - 4, button, open);
            icon("toggle" + slot, part == null ? "plus" : "minus", x + w - button, y, button,
                    part == null ? open : () -> removeModifier(part));
        }
        control("edit", placement, "deck", Kind.NORMAL, x, y + step, w, button, this::editDeck);
        control("find", "Find", "search", Kind.NORMAL, width - (spellFocus == null ? 300 : 107), top + 8, 94, 40,
                () -> openIndex(Filter.ALL));
        if (spellFocus == null) {
            icon("minus", "minus", width - 196, top + 8, 40, () -> zoom(.8f));
            icon("plus", "plus", width - 101, top + 8, 40, () -> zoom(1.25f));
            icon("fit", "fit", width - 52, top + 8, 40, map::fit);
            float right = width - 307;
            if (readyCount > 0) {
                control("ready", readyCount + " ready", "ready", Kind.NORMAL, right - 128, top + 8, 128, 40,
                        () -> openIndex(Filter.READY));
                right -= 134;
            }
            int fresh = progress.newCount(true);
            if (fresh > 0) {
                control("new", fresh + " new", "spark", Kind.NORMAL, right - 111, top + 8, 111, 40,
                        () -> openIndex(Filter.NEW));
                right -= 117;
            }
            float goalWidth = spellGoalWidth(right);
            if (goalWidth > 0) {
                SoulforgePart tracked = progress.tracked();
                String message = tracked.label();
                if (goalWidth >= 204) message += "  ·  " + progress.trackedProgress();
                control("goal", message, "star", Kind.NORMAL, right - goalWidth, top + 8, goalWidth, 40,
                        () -> openResult(tracked));
            }
        } else {
            control("web", "Back to web", "back", Kind.NORMAL, left + 13, top + 8, 153, 40, this::unfocus);
            control("locate", "Locate", "fit", Kind.NORMAL, width - 233, top + 8, 118, 40, this::locate);
        }
        if (invocation.chooseModifier) {
            String filter = modifierWeb == InvocationModifier.Slot.Flourish ? "In color" : "Fits spell";
            control("fits", filter, "search", Kind.NORMAL, width - 184, height - detail + 10,
                    164, 40, () -> openIndex(Filter.SLOT));
        } else {
            if (progress.visible(invocation.selected) && !progress.mastered(invocation.selected)) {
                String label = progress.tracked() == invocation.selected ? "Tracking" : "Track";
                control("track", label, "star", Kind.NORMAL, width - 319, height - detail + 10, 126, 40, this::toggleTrack);
            }
            control("mastery", "Mastered", "master", Kind.TOGGLE, width - 184, height - detail + 10,
                    164, 40, this::toggleSpellMastery);
        }
        boolean owned = progress.unlocked(invocation.selected);
        boolean locked = !owned || mastery && !progress.mastered(invocation.selected);
        if (invocation.showModifier && invocation.hasMatches && (invocation.compatible || locked)) {
            control("matches", "Find Cores", "search", Kind.NORMAL, width - 164, height - detail + 54,
                    144, 35, () -> openMatches(modifier));
        }
        float ax = width - 200, ay = height - 66;
        if (locked) {
            int cost = progress.price(invocation.selected);
            boolean funded = player().getShards() >= cost;
            String label = cost == 0 ? "Auto-unlock" : (owned ? "Master" : "Unlock") + " · " + cost + " shards";
            if (!funded && progress.ready(invocation.selected)) label = "Need " + (cost - player().getShards()) + " more shards";
            action("purchase", label, ax, ay, 179, 46, true, progress.ready(invocation.selected) && funded
                    ? () -> modal(Mode.PURCHASE) : null);
        } else if (!invocation.compatible) {
            action("other", invocation.hasMatches ? "Find Cores" : "No matching Core", ax, ay, 179, 46, false,
                    invocation.hasMatches ? () -> openMatches(modifier) : null);
        } else if (!progress.canEquip(spellView)) {
            if (spellView.hasEffect()) {
                action("core", "View Core", ax, ay, 179, 46, false, () -> chooseCore(spellView.core()));
            } else {
                action("empty", "Needs an effect", ax, ay, 179, 46, false, null);
            }
        } else if (spellView.equals(invocation.equipped)) {
            action("equipped", "Equipped", ax, ay, 179, 46, false, null);
        } else if (equipped.name().equalsIgnoreCase(spellView.name())) {
            action("renameSpell", "Choose a new name", ax, ay, 179, 46, true, () -> modal(Mode.RENAME));
        } else {
            action("equip", "Equip Invocation", ax, ay, 179, 46, true, () -> {
                if (player().equipInvocation(deck(), spellView)) rebuild();
            });
        }
    }

    private void loadSpell(boolean spell) {
        spellFocus = null;
        beforeLockedModifier = null;
        // Keep the web when changing decks, but always load the new deck's equipped parts.
        if (!spell) modifierWeb = null;
        spellView = spell ? player().getSoulforge().invocation(deck()) : null;
        modifier = modifierWeb != null ? spellView.part(modifierWeb) : null;
    }

    private void switchCard(boolean spell) {
        if (spell == (invocation != null)) return;
        selected = null;
        loadSpell(spell);
        map.reset();
        rebuild();
    }

    private void openWeb(InvocationModifier.Slot web) {
        leaveSpellPart();
        spellFocus = null;
        modifierWeb = web;
        if (web != null) modifier = spellView.part(web);
        rebuild();
    }

    // Locked previews must not remove an equipped modifier or silently switch its speed.
    private void leaveSpellPart() {
        if (beforeLockedModifier != null) {
            spellView = beforeLockedModifier;
            beforeLockedModifier = null;
        } else if (mastery && invocation.compatible && !progress.mastered(invocation.selected)) {
            spellView = modifier == null ? spellView.withCore(spellView.core(), false) : spellView.with(modifier, false);
        }
        modifier = null;
    }

    private void chooseCore(InvocationCore core) {
        chooseCore(core, false);
    }

    private void chooseCore(InvocationCore core, boolean showUpgrade) {
        if (!debug && !progress.visible(core)) return;
        leaveSpellPart();
        progress.markSeen(core);
        modifierWeb = null;
        spellFocus = core;
        if (core != spellView.core()) {
            boolean rank = core == invocation.equipped.core() ? invocation.equipped.mastered() : progress.mastered(core);
            spellView = spellView.withCore(core, rank);
        }
        if (showUpgrade) spellView = spellView.withCore(core, true);
        modal(Mode.BROWSE);
    }

    private void selectModifier(InvocationModifier part, boolean upgrade) {
        boolean applied = spellView.has(part) ? spellView.usesMastery(part)
                : invocation.equipped.has(part) ? invocation.equipped.usesMastery(part) : progress.mastered(part);
        previewModifier(part, upgrade || applied);
    }

    private void previewModifier(InvocationModifier part, boolean rank) {
        if (!debug && !progress.visible(part)) return;
        leaveSpellPart();
        progress.markSeen(part);
        modifier = part;
        modifierWeb = part.slot;
        spellFocus = part;
        alternateRank = rank;
        if (spellView.fits(part)) {
            if (!progress.unlocked(part)) beforeLockedModifier = spellView;
            spellView = spellView.with(part, rank);
        }
        modal(Mode.BROWSE);
    }

    private void removeModifier(InvocationModifier part) {
        leaveSpellPart();
        spellFocus = null;
        spellView = spellView.without(part);
        // The minus button is available on every slot, including slots outside the open web.
        if (modifierWeb != null) modifier = spellView.part(modifierWeb);
        rebuild();
    }

    private void timing(boolean instant) {
        if (!spellView.supports(instant)) return;
        spellView = spellView.withSpeed(instant);
        rebuild();
    }

    private void toggleSpellMastery() {
        if (invocation.chooseModifier) return;
        if (!invocation.compatible) alternateRank = !alternateRank;
        else spellView = modifier == null ? spellView.withCore(spellView.core(), !mastery) : spellView.with(modifier, !mastery);
        rebuild();
    }

    private void editDeck() {
        TextureRegion background = Forge.lastPreview == null ? getUIBackground() : new TextureRegion(Forge.lastPreview);
        DeckEditScene editor = DeckEditScene.getInstance(background);
        AdventureDeckEditor cards = editor.loadDeck(deck());
        if (Forge.switchScene(editor)) cards.selectForgedCard(invocation == null ? ChampionCard.class : InvocationCard.class);
    }

    private void zoom(float factor) {
        map.zoom(factor, map.x + map.width / 2, map.y + map.height / 2);
    }

    private void chooseSlot(Slot key) {
        slot = key;
        selected = null;
        rebuild();
    }

    void showEquippedCard(boolean spell) {
        loadSpell(spell);
        selected = null;
        if (spell) modal(Mode.BROWSE);
        else select(equipped.get(Slot.Body).part(), false);
    }

    private void focus(SoulforgePart part) {
        if (part instanceof InvocationCore core) chooseCore(core);
        else if (part instanceof InvocationModifier mod) selectModifier(mod, false);
        else if (part != selected) select((ChampionPart) part, false);
    }

    private void unfocus() {
        selected = null;
        spellFocus = null;
        if (spellView != null) {
            leaveSpellPart();
            if (!debug && !progress.visible(spellView.core())) spellView = invocation.equipped;
            if (modifierWeb != null) modifier = spellView.part(modifierWeb);
        }
        rebuild();
    }

    private void locate() {
        SoulforgePart part = invocation == null ? selected : spellFocus;
        unfocus();
        map.locate(part);
    }

    private void equip(ChampionBuild build) {
        if (player().equipChampion(deck(), build)) rebuild();
    }

    private void toggleTrack() {
        if (invocation != null && invocation.chooseModifier) {
            if (progress.tracked() instanceof InvocationPart tracked) openResult(tracked);
            return;
        }
        SoulforgePart part = invocation == null ? selected : invocation.selected;
        if (part == null) {
            if (progress.tracked() instanceof ChampionPart target) openResult(target);
            return;
        }
        progress.track(progress.tracked() == part ? null : part);
        rebuild();
    }

    private void modal(Mode next) {
        mode = next;
        previewOnly = false;
        error = "";
        if (field != null) {
            stage.setKeyboardFocus(null);
            Gdx.input.setOnscreenKeyboardVisible(false);
            field.remove();
            field = null;
        }
        if (mode != Mode.FIND) index = null;
        rebuild();
    }

    private void openIndex(Filter filter) {
        index = new SoulforgeIndex(progress, spellView == null ? slot : null, debug, filter,
                modifierWeb != null ? spellView.core() : null, modifierWeb, spellView);
        index.search("");
        page = 0;
        modal(Mode.FIND);
    }

    private void openMatches(InvocationModifier part) {
        index = new SoulforgeIndex(progress, null, debug, Filter.SLOT, part, null);
        index.search("");
        page = 0;
        modal(Mode.FIND);
    }

    private void search() {
        index.search(field.getText());
        page = 0;
        controls.clear();
        keyboardIndex = -1;
        keyboard = false;
        hovered = null;
        buildDialog();
    }

    private void openResult(SoulforgePart part) {
        boolean upgrade = progress.unlocked(part) && progress.ready(part);
        if (part instanceof InvocationCore core) {
            InvocationModifier match = mode == Mode.FIND ? index.previewPart() : null;
            boolean rank = mastery;
            chooseCore(core, match == null && upgrade);
            if (match != null) previewModifier(match, rank);
        } else if (part instanceof InvocationModifier mod) selectModifier(mod, upgrade);
        else select((ChampionPart) part, upgrade);
    }

    private void select(ChampionPart part, boolean showUpgrade) {
        slot = part.slot();
        selected = part;
        progress.markSeen(part);
        ChampionBuild.Pick pick = equipped.get(slot);
        mastery = showUpgrade || (pick != null && pick.part() == part ? pick.mastered() : progress.mastered(part));
        modal(Mode.BROWSE);
    }

    private void textInput(boolean rename, float x, float y, float w) {
        if (field == null) {
            field = skin.input(rename ? equippedName() : "");
            field.setMaxLength(rename ? 28 : 64);
            field.setName(rename ? "championName" : "findPart");
            if (!rename) {
                field.setMessageText("Search by name, color, effect or battle goal");
                field.setProgrammaticChangeEvents(true);
                field.addListener(new ChangeListener() {
                    @Override
                    public void changed(ChangeEvent event, Actor actor) {
                        search();
                    }
                });
            }
            ui.addActor(field);
            stage.setKeyboardFocus(field);
            if (rename) {
                field.selectAll();
                if (GuiBase.isMobile()) field.getOnscreenKeyboard().show(field);
            }
        }
        field.setBounds(x, height - y - 48, w, 48);
    }

    private void buildIndex(float x, float y, float w) {
        textInput(false, x + 18, y + 58, w - 36);
        icon("close", "close", x + w - 50, y + 8, 40, () -> modal(Mode.BROWSE));
        float tabWidth = (w - 36) / Filter.values().length;
        for (Filter filter : Filter.values()) {
            String label = switch (filter) {
                case SLOT -> index.groupLabel();
                case ALL -> invocation == null ? "All slots" : "All " + index.title();
                case OWNED -> "Unlocked";
                case NEW -> "New  " + progress.newCount(invocation != null);
                case READY -> "Ready  " + readyCount;
            };
            action(filter.name(), label, x + 18 + tabWidth * filter.ordinal(), y + 115, tabWidth - 3, 40,
                    index.filter == filter, () -> { index.filter = filter; search(); });
        }
        int row = 0;
        for (SoulforgeIndex.Row match : index.page(page)) {
            SoulforgePart part = match.part();
            controls.add(new Control("result" + row, part.label(), part.icon(), Kind.RESULT, x + 18, y + 166 + row * 62,
                    w - 36, 58, () -> openResult(part), match));
            row++;
        }
        icon("previous", "left", x + 16, y + dialogH - 52, 40, page > 0 ? () -> { page--; rebuild(); } : null);
        icon("next", "right", x + w - 56, y + dialogH - 52, 40,
                page < index.lastPage() ? () -> { page++; rebuild(); } : null);
        if (canMarkAllSeen()) {
            action("seen", "Mark all seen", x + w - 220, y + dialogH - 52, 150, 40, false, () -> {
                progress.markAllSeen(invocation != null);
                index.filter = Filter.ALL;
                search();
            });
        }
    }

    private boolean canMarkAllSeen() {
        return index.filter == Filter.NEW && progress.newCount(invocation != null) > 0 && field.getText().isBlank();
    }

    private void buildDialog() {
        dialogW = Math.min(width - 42, mode == Mode.FIND || mode == Mode.GUIDE ? 660 : 522);
        boolean comparing = comparison != null && !previewOnly;
        dialogH = switch (mode) {
            case DECKS -> 113 + 52 * Math.min(8, decks.size());
            case CARD -> Math.min(height - 36, comparing && portrait ? 1452 : 734);
            case FIND -> 658;
            case GUIDE -> 618;
            default -> 218;
        };
        if (comparing && !portrait) dialogW = Math.min(width - 42, 1032);
        dialogX = (width - dialogW) / 2;
        dialogY = (height - dialogH) / 2;
        if ((mode == Mode.RENAME || mode == Mode.FIND) && GuiBase.isMobile()) dialogY = 32;
        float x = dialogX, y = dialogY, w = dialogW;
        if (mode == Mode.FIND) {
            buildIndex(x, y, w);
        } else if (mode == Mode.GUIDE) {
            icon("close", "close", x + w - 50, y + 8, 40, () -> modal(Mode.BROWSE));
            float half = (w - 60) / 2;
            action("stars", "Starfield  ·  " + (map.stars ? "On" : "Off"), x + 26, y + dialogH - 65,
                    half, 42, false, () -> { map.stars = !map.stars; rebuild(); });
            action("crowns", "Mastery crowns  ·  " + (map.crowns ? "On" : "Off"), x + w / 2 + 4, y + dialogH - 65,
                    half, 42, false, () -> { map.crowns = !map.crowns; rebuild(); });
        } else if (mode == Mode.CARD) {
            icon("close", "close", x + w - 54, y + 10, 42, () -> modal(Mode.BROWSE));
            if (comparison != null) {
                action("compare", comparing ? "Enlarge" : "Compare", x + 6, y + 10, 108, 42, false, () -> {
                    previewOnly = !previewOnly;
                    rebuild();
                });
            }
        } else if (mode == Mode.DECKS) {
            icon("close", "close", x + w - 50, y + 8, 40, () -> modal(Mode.BROWSE));
            for (int i = page * 8; i < Math.min(decks.size(), (page + 1) * 8); i++) {
                int index = decks.get(i);
                String label = player().getDeck(index).getName();
                if (index == player().getSelectedDeckIndex()) label += "  ·  Active";
                action("deck" + index, label, x + 18, y + 56 + i % 8 * 52, w - 36, 46, index == deckIndex, () -> {
                    deckIndex = index;
                    loadSpell(invocation != null);
                    modal(Mode.BROWSE);
                });
            }
            if (decks.size() > 8) {
                icon("previous", "left", x + 16, y + dialogH - 51, 40, page > 0 ? () -> { page--; rebuild(); } : null);
                icon("next", "right", x + w - 56, y + dialogH - 51, 40,
                        (page + 1) * 8 < decks.size() ? () -> { page++; rebuild(); } : null);
            }
        } else {
            if (mode == Mode.RENAME) {
                textInput(true, x + 26, y + 60, w - 52);
            }
            action("cancel", "Cancel", x + 26, y + 154, w / 2 - 33, 44, false, () -> modal(Mode.BROWSE));
            action("accept", mode == Mode.RENAME ? "Save name" : "Spend shards", x + w / 2 + 7, y + 154,
                    w / 2 - 33, 44, true, this::accept);
        }
    }

    private String equippedName() {
        return invocation == null ? equipped.name() : invocation.equipped.name();
    }

    private void accept() {
        if (mode == Mode.RENAME) {
            String value = field.getText().trim();
            if (!ChampionBuild.validName(value)) {
                error = "Start with a letter or number. Use up to 28 characters.";
                return;
            }
            if (StaticData.instance() != null && (StaticData.instance().getCommonCards().contains(value)
                    || StaticData.instance().getVariantCards().contains(value))) {
                error = "That name already belongs to a printed card.";
                return;
            }
            if (invocation != null) {
                if (!player().equipInvocation(deck(), invocation.equipped.renamed(value))) {
                    error = "Your Champion already has that name.";
                    return;
                }
                spellView = spellView.renamed(value);
                if (beforeLockedModifier != null) beforeLockedModifier = beforeLockedModifier.renamed(value);
            } else if (!player().equipChampion(deck(), equipped.renamed(value))) {
                error = "Your Invocation already has that name.";
                return;
            }
        } else if (mode == Mode.PURCHASE && invocation != null) {
            var part = invocation.selected;
            boolean rank = progress.unlocked(part);
            if (progress.purchase(player(), part, rank)) {
                beforeLockedModifier = null;
                if (part instanceof InvocationCore core) spellView = spellView.withCore(core, rank);
                else if (invocation.compatible) spellView = spellView.with(modifier, rank);
                else alternateRank = rank;
                map.reset();
            }
        } else if (mode == Mode.PURCHASE) {
            boolean rank = progress.unlocked(selected);
            if (progress.purchase(player(), selected, rank)) {
                mastery = rank;
                map.reset();
            }
        }
        modal(Mode.BROWSE);
    }

    private void paint(Batch batch) {
        SoulforgeSkin g = skin;
        g.begin(batch, height);
        g.fill(0, 0, width, height, INK);
        batch.flush();
        if (surface.clipBegin(map.x, height - map.y - map.height, map.width, map.height)) {
            map.draw(g, pointed);
            batch.flush();
            surface.clipEnd();
        }
        g.fill(0, 0, width, HEADER, PANEL);
        g.sprite("gradient", 0, 0, width, HEADER, LIT, .85f);
        g.fill(0, HEADER - 2, width, 2, 0x987649);
        float tabs = tabStart();
        if (tabs >= 117) g.icon("anvil", 88, 34, 48, GOLD, 1);
        if (tabs >= 241) g.heading("SOULFORGE", 121, 0, tabs - 136, HEADER, 26, GOLD, Align.left);
        g.icon("halo", width - 113, 33, 56, ICE, .38f);
        g.icon("shard", width - 113, 33, 30, ICE, 1);
        g.text(Integer.toString(player().getShards()), width - 92, 10, 87, 29, 18, CREAM, Align.left);
        g.text("Shards", width - 92, 35, 87, 20, 11, FAINT, Align.left);

        if (portrait) {
            g.fill(0, HEADER, width, top - HEADER, PANEL);
            g.fill(0, top - 1, width, 1, BORDER);
        } else {
            g.sprite("gradient", 0, HEADER, left, height - HEADER, PANEL, 1);
            g.fill(left - 1, HEADER, 1, height - HEADER, BORDER);
        }
        preview.draw(g, cardX, cardY, cardW, cardH, true);

        if (invocation != null) {
            paintInvocation(g);
        } else {
            paintChampion(g);
        }
        if (mode != Mode.BROWSE) paintDialog(g);
        for (Control control : controls) drawControl(g, control);
        g.end();
    }

    private void paintInvocation(SoulforgeSkin g) {
        g.fill(left, top, width - left, TOOLS, PANEL);
        g.fill(left, top + TOOLS - 1, width - left, 1, BORDER);
        float x = left + (spellFocus == null ? 16 : 182);
        float right = spellFocus == null ? width - 315 - (readyCount > 0 ? 134 : 0)
                - (progress.newCount(true) > 0 ? 117 : 0) : width - 240;
        if (spellFocus == null) right -= spellGoalWidth(right + 8);
        boolean flourish = modifierWeb == InvocationModifier.Slot.Flourish;
        float titleW = modifierWeb == null ? 98 : 126;
        float titleSize = 22;
        String title = modifierWeb == null ? "Cores" : modifierWeb.title();
        if (spellFocus != null) {
            title = "Depth " + spellFocus.depth() + " · " + spellFocus.stage();
            titleSize = 17;
            titleW = g.measure(title, titleSize, true) + 19;
        }
        g.heading(title, x, top, Math.min(titleW - 8, right - x), TOOLS, titleSize, GOLD, Align.left);
        if (right - x > titleW + 117) g.text(countLabel, x + titleW, top, 117, TOOLS, 12, FAINT, Align.left);
        if (spellFocus == null) g.text(map.zoomPercent() + "%", width - 156, top, 55, TOOLS, 13, CREAM, Align.center);
        if (modifierWeb != null && right - x > titleW + 238) {
            String fit = flourish ? " in color"
                    : (invocation.fitCount == 1 ? " fits " : " fit ") + spellView.core().label();
            g.text(invocation.fitCount + fit, x + titleW + 126, top, right - x - titleW - 126, TOOLS, 13, MINT, Align.left);
        }
        invocation.details(g, left, height - detail, width - left, detail, mastery);
        if (debug) debugLabel(g);
    }

    private void paintChampion(SoulforgeSkin g) {
        g.text(preview.slotCostLabel(), cardX, cardY + cardH, cardW, portrait ? 20 : 24, 12, PAPER, Align.center);
        float titleX = left + (selected == null ? 16 : 190);
        g.fill(left, top, width - left, TOOLS, PANEL);
        g.fill(left, top + TOOLS - 1, width - left, 1, BORDER);
        g.icon(slot.name(), titleX + 16, top + 28, 31, GOLD, 1);
        String label = slot.name();
        g.heading(label, titleX + 41, top, 124, TOOLS, 23, GOLD, Align.left);
        float countX = titleX + 51 + Math.min(124, g.measure(label, 23, true));
        float controlsX = width - (selected == null ? 300 : width - left < 765 ? 155 : 233);
        g.text(countLabel, countX, top + 1, Math.min(153, controlsX - countX - 5), TOOLS, 12, FAINT, Align.left);
        if (selected == null) {
            g.text(map.zoomPercent() + "%", width - 156, top, 55, TOOLS, 13, CREAM, Align.center);
            legend(g);
        } else {
            SoulforgePreview.detail(g, selected, progress, mastery, equipped, requirements, left, height - detail, width - left, detail);
        }
        if (debug) debugLabel(g);
    }

    private void debugLabel(SoulforgeSkin g) {
        g.fill(left + 8, map.y + 8, 156, 25, INK, .92f);
        g.text("DEBUG  ·  ALL PARTS", left + 8, map.y + 8, 156, 25, 11, ICE, Align.center);
    }

    private void legend(SoulforgeSkin g) {
        float y = height - FOOTER, x = left + 17;
        g.fill(left, y, width - left, FOOTER, PANEL);
        g.fill(left, y, width - left, 1, BORDER);
        if (progress.tracked() instanceof ChampionPart) return;
        x = mark(g, x, y, "check", "Equipped", MINT);
        if (map.crowns) x = mark(g, x, y, "master", "Mastered", GOLD);
        x = mark(g, x, y, "ready", "Ready", ICE);
        x = mark(g, x, y, "locked", "Locked", FAINT);
        if (readyCount > 0 || progress.newCount(invocation != null) > 0) return;
        String hint = GuiBase.isMobile() ? "Drag to pan  ·  Pinch to zoom" : "Drag to pan  ·  Scroll to zoom";
        g.text(hint, x, y, width - x - 15, FOOTER, 12, FAINT, Align.right);
    }

    private static float mark(SoulforgeSkin g, float x, float y, String icon, String label, int rgb) {
        g.icon(icon, x + 10, y + FOOTER / 2, 19, rgb, 1);
        float w = g.measure(label, 12, false) + 2;
        g.text(label, x + 24, y, w, FOOTER, 12, FAINT, Align.left);
        return x + 40 + w;
    }

    private void drawControl(SoulforgeSkin g, Control c) {
        boolean active = c == hovered;
        if (c.kind == Kind.INVISIBLE) {
            if (active && keyboard) {
                g.fill(c.x, c.y, c.w, c.h, MINT, .2f);
                g.fill(c.x, c.y + c.h - 3, c.w, 3, MINT);
            }
            return;
        }
        boolean enabled = c.action != null;
        boolean gold = c.kind == Kind.GOLDEN && enabled;
        boolean current = c.kind == Kind.MODIFIER && c.id.equals(modifier == null
                ? (modifierWeb == null ? "Core" : modifierWeb.name()) : modifier.slot.name())
                || c.kind == Kind.SLOT && c.id.equals(slot.name())
                || c.id.equals("track") && progress.tracked() == (invocation == null ? selected : invocation.selected);
        float cx = c.x + c.w / 2, cy = c.y + c.h / 2;
        int edge = active ? ICE : current || gold ? GOLD : BORDER;
        int fg = !enabled ? FAINT : gold ? DARK : current ? GOLD : CREAM;
        int fill = current ? 0x533e29 : gold ? GOLD : active ? 0x2b3b56 : enabled ? PANEL : INK;
        g.box(c.x, c.y, c.w, c.h, fill, edge);
        if (gold) g.sprite("brass", c.x + 2, c.y + 2, c.w - 4, c.h - 4, WHITE, active ? .6f : 1);
        else if (enabled) g.sprite("gradient", c.x + 2, c.y + 2, c.w - 4, c.h - 4, WHITE, active ? .1f : .05f);

        if (c.kind == Kind.RESULT) {
            SoulforgePart part = c.result.part();
            int color = tint(part.color());
            g.icon(c.icon, c.x + 28, cy, 34, color, 1);
            String label = part instanceof InvocationPart spell ? c.label + "  ·  " + spell.stage() : c.label;
            g.heading(label, c.x + 55, c.y + 3, c.w - 290, 27, 16, color, Align.left);
            g.text(SoulforgeIndex.group(part), c.x + c.w - 227, c.y + 3, 72, 27, 12, FAINT, Align.left);
            g.text(c.result.status(), c.x + c.w - 158, c.y + 3, 143, 27, 12,
                    progress.ready(part) ? ICE : progress.mastered(part) ? GOLD : PAPER, Align.right);
            g.text(c.result.effect(), c.x + 55, c.y + 31, c.w - 70, 23, 12, FAINT, Align.left);
        } else if (c.kind == Kind.MODIFIER) {
            invocation.drawPart(g, c.id.equals("Core") ? null : InvocationModifier.Slot.valueOf(c.id), c.x, c.y, c.w, c.h);
        } else if (c.kind == Kind.SLOT) {
            Slot key = Slot.valueOf(c.id);
            ChampionBuild.Pick pick = equipped.get(key);
            g.icon(c.icon, c.x + 23, cy, Math.min(32, c.h - 5), GOLD, 1);
            g.text(c.label, c.x + 45, c.y, 70, c.h, 14, fg, Align.left);
            if (ready[key.ordinal()] > 0) g.icon("ready", c.x + 119, cy, 16, ICE, 1);
            String name = pick == null ? "Empty" : pick.part().name();
            float nameW = c.w - 134;
            if (pick != null && pick.mastered()) {
                nameW -= 20;
                g.icon("master", c.x + c.w - Math.min(nameW, g.measure(name, 16, true)) - 28, cy, 18, GOLD, 1);
            }
            g.heading(name, c.x + c.w - nameW - 13, c.y, nameW, c.h, 16, pick == null ? DIM : PAPER, Align.right);
            if (current) g.icon("diamond", c.x + c.w - 1, cy, 16, GOLD, 1);
        } else if (c.kind == Kind.TOGGLE) {
            g.icon("master", c.x + 18, cy, 20, mastery ? GOLD : FAINT, 1);
            g.text(c.label, c.x + 34, c.y, 77, c.h, 13, mastery ? GOLD : FAINT, Align.left);
            g.box(c.x + 114, cy - 11, 39, 22, mastery ? 0x7a5927 : INK, mastery ? GOLD : BORDER);
            g.icon("disc", c.x + (mastery ? 142 : 125), cy, 16, mastery ? GOLD : CREAM, 1);
        } else if (c.icon != null) {
            if (c.label.isEmpty()) {
                g.icon(c.icon, cx, cy, c.h * .53f, fg, 1);
            } else {
                g.icon(c.icon, c.x + 22, cy, 22, c.id.equals("ready") ? ICE : c.id.equals("new") ? MINT : GOLD, 1);
                float inset = c.id.equals("new") || c.id.equals("ready") ? 48 : 58;
                g.text(c.label, c.x + 41, c.y, c.w - inset, c.h, 14, fg, Align.left);
                if (c.id.equals("decks") || c.id.equals("edit") || c.id.equals("goal"))
                    g.icon("right", c.x + c.w - 14, cy, 13, GOLD, 1);
            }
        } else {
            g.text(c.label, c.x + 8, c.y, c.w - 16, c.h, 14, fg, Align.center);
        }
    }

    private void paintDialog(SoulforgeSkin g) {
        g.fill(0, 0, width, height, INK, .85f);
        float x = dialogX, y = dialogY, w = dialogW;
        if (mode == Mode.CARD) {
            if (comparison == null) {
                float h = dialogH - 70, cw = h / 1.41f;
                preview.draw(g, (width - cw) / 2, y + 62, cw, h, false);
                g.heading(equippedName(), x + 56, y, w - 112, 35, 20, CREAM, Align.center);
                g.text(placement, x + 56, y + 34, w - 112, 24, 12, GOLD, Align.center);
            } else {
                drawComparison(g);
            }
            return;
        }
        g.box(x, y, w, dialogH, PANEL, GOLD);
        String heading = switch (mode) {
            case DECKS -> "Choose a deck";
            case RENAME -> invocation == null ? "Name your Champion" : "Name your Invocation";
            case FIND -> index.match != null && index.filter == Filter.SLOT
                    ? index.title() + " for " + index.match.label()
                    : debug ? "Find parts  ·  Debug" : "Find discovered parts";
            case GUIDE -> invocation == null ? "Building a Champion" : "Building an Invocation";
            default -> invocation != null ? (progress.unlocked(invocation.selected) ? "Master " : "Unlock ") + invocation.selected.label()
                    : (progress.unlocked(selected) ? "Master " : "Unlock ") + selected.name();
        };
        g.heading(heading, x + 26, y + 6, w - 65, 45, 22, GOLD, Align.left);
        if (mode == Mode.GUIDE) {
            guide(g, x, y, w);
        } else if (mode == Mode.FIND) {
            if (index.size() == 0) {
                g.text("No matching parts", x + 20, y + 278, w - 40, 50, 17, PAPER, Align.center);
                g.text("Try another search or filter.", x + 20, y + 323, w - 40, 28, 13, FAINT, Align.center);
            }
            g.text(index.size() + " results  ·  Page " + (page + 1) + " / " + (index.lastPage() + 1),
                    x + 60, y + dialogH - 52, w - (canMarkAllSeen() ? 285 : 120), 40, 13, FAINT, Align.center);
        } else if (mode == Mode.PURCHASE) {
            int price = progress.price(invocation == null ? selected : invocation.selected);
            g.paragraph("Spend " + price + " shards for all decks? You will have " + (player().getShards() - price)
                    + " shards left. You can equip this part for free.", x + 26, y + 69, w - 52, 75, 15, PAPER, false);
        } else if (mode == Mode.RENAME) {
            g.text(error.isEmpty() ? "This name applies to the selected deck." : error, x + 26, y + 113, w - 52,
                    28, 12, error.isEmpty() ? FAINT : 0xffaa8a, Align.left);
        } else if (mode == Mode.DECKS) {
            g.text("Editing a build keeps your active deck unchanged.", x + 61, y + dialogH - 51, w - 122,
                    40, 12, FAINT, Align.center);
        }
    }

    /** Both cards come from the same deck. Only the selected slot changes in the preview. */
    private void drawComparison(SoulforgeSkin g) {
        boolean stacked = portrait && !previewOnly;
        float h = (dialogH - 64) / (stacked ? 2 : 1) - 45;
        float w = h / 1.41f, x = (width - w) / 2, y = dialogY + 60;
        g.heading((invocation == null ? slot.name() : "Invocation") + (previewOnly ? " preview" : " comparison"), dialogX + 118, dialogY + 8, dialogW - 236,
                44, 21, CREAM, Align.center);
        if (!previewOnly) {
            ChampionBuild.Pick pick = equipped.get(slot);
            String before = invocation != null ? InvocationPanel.label(invocation.equipped)
                    : pick == null ? "Empty" : pick.part().name() + (pick.mastered() ? " (mastered)" : "");
            float left = stacked ? x : x - w / 2 - 17;
            g.text("Equipped  ·  " + before, left, y, w, 35, 15, GOLD, Align.center);
            comparison.draw(g, left, y + 36, w, h, false);
            if (stacked) y += h + 45;
            else x += w / 2 + 17;
        }
        String after = invocation != null ? InvocationPanel.label(spellView)
                : selected.name() + (mastery ? " (mastered)" : "");
        g.text((previewOnly ? "" : "Preview  ·  ") + after, x, y, w, 35, 15, MINT, Align.center);
        preview.draw(g, x, y + 36, w, h, false);
    }

    private Control controlAt(float x, float y) {
        for (Control c : controls) if (c.contains(x, y)) return c;
        return null;
    }

    private void guide(SoulforgeSkin g, float x, float y, float w) {
        if (invocation != null) {
            guideRow(g, x, y + 66, w, "spark", "Choose a Core",
                    "Tap a Core to see its connections. Drag or zoom on the full web. Unlock every required Core before earning progress in duels.");
            guideRow(g, x, y + 166, w, "web", "Shape, Catalyst and Flourish",
                    "Shapes change the Core. Catalysts change power, payment or reuse. A Flourish adds one effect per cast or copy. Green rings show matches.");
            guideRow(g, x, y + 266, w, "deck", "Add your Invocation",
                    "Equip sets the spell for this deck. Add it from Collection just like your Champion. You can play one of each.");
            guideRow(g, x, y + 366, w, "master", "Master each part",
                    "Toggle Mastered to try the upgrade. Apply all changes to Magnitude (M), then round down. Unlocks and mastery are shared by all decks.");
            guideRow(g, x, y + 466, w, "pen", "Make it yours",
                    "Tap the name to rename or the art to compare. Use 1–5 for starters, 6–8 for parts, I for speed, M for mastery and C to compare.");
            return;
        }
        guideRow(g, x, y + 66, w, "Body", "Build for this deck",
                "Tap the art to compare. Equip applies to this deck. The second and fourth add-ons each cost {1}. −{1} +{R} adds red and removes one generic mana if possible.");
        guideRow(g, x, y + 166, w, "deck", "Add one copy",
                "Open the deck editor from the card panel and add your Champion from Collection. Select the card name to rename it.");
        guideRow(g, x, y + 266, w, "web", "Discover new branches",
                "Start near the center. Arrows lead to upgrades. Select a part to see every connection. The white circle holds colorless and five-color parts.");
        guideRow(g, x, y + 366, w, "star", "Earn parts in battle",
                "Unlock every prerequisite to start a goal. Track it to see progress after battle. Changing decks keeps your progress.");
        guideRow(g, x, y + 466, w, "master", "Master an ability",
                "Toggle Mastered to compare effects. Spend shards once to use either version in any deck.");
    }

    private static void guideRow(SoulforgeSkin g, float x, float y, float w, String icon, String label, String text) {
        g.icon(icon, x + 45, y + 17, 32, GOLD, 1);
        g.heading(label, x + 77, y, w - 106, 31, 17, CREAM, Align.left);
        g.paragraph(text, x + 77, y + 35, w - 106, 52, 13, PAPER, false);
    }

    private final class Pointer extends InputListener {
        private float startX, startY, px, py, secondX, secondY, pinch;
        private boolean moved, dragging;
        private Control down;

        @Override
        public boolean mouseMoved(InputEvent event, float x, float y) {
            keyboard = false;
            hovered = controlAt(x, height - y);
            pointed = mode == Mode.BROWSE ? map.hit(x, height - y) : null;
            return true;
        }

        @Override
        public boolean scrolled(InputEvent event, float x, float y, float amountX, float amountY) {
            if (mode == Mode.DECKS || mode == Mode.FIND) {
                int last = mode == Mode.FIND ? index.lastPage() : (decks.size() - 1) / 8;
                page = MathUtils.clamp(page + (int) Math.signum(amountY), 0, last);
                rebuild();
            } else if (mode == Mode.BROWSE && map.contains(x, height - y)) {
                map.zoom((float) Math.pow(1.17, -amountY), x, height - y);
                pointed = map.hit(x, height - y);
            }
            return true;
        }

        @Override
        public boolean touchDown(InputEvent event, float x, float y, int index, int button) {
            float topY = height - y;
            if (button == Input.Buttons.RIGHT) {
                back();
                return false;
            }
            if (index == 1 && dragging) {
                secondX = x;
                secondY = topY;
                pinch = Math.max(1, (float) Math.hypot(px - x, py - topY));
                moved = true;
                return true;
            }
            if (index != 0) return false;
            keyboard = false;
            startX = px = x;
            startY = py = topY;
            moved = false;
            pinch = 0;
            down = hovered = controlAt(x, topY);
            dragging = mode == Mode.BROWSE && spellFocus == null && selected == null && map.contains(x, topY);
            return true;
        }

        @Override
        public void touchDragged(InputEvent event, float x, float y, int index) {
            float topY = height - y;
            if (pinch > 0) {
                if (index == 1) {
                    secondX = x;
                    secondY = topY;
                } else {
                    px = x;
                    py = topY;
                }
                float distance = Math.max(1, (float) Math.hypot(px - secondX, py - secondY));
                map.zoom(distance / pinch, (px + secondX) / 2, (py + secondY) / 2);
                pinch = distance;
                pointed = null;
            } else if (index == 0) {
                moved |= Math.hypot(x - startX, topY - startY) > 7;
                if (dragging && moved) {
                    map.pan(x - px, topY - py);
                    pointed = null;
                }
                px = x;
                py = topY;
            }
        }

        @Override
        public void touchUp(InputEvent event, float x, float y, int index, int button) {
            pinch = 0;
            if (index != 0) return;
            dragging = false;
            float topY = height - y;
            if (moved) return;
            if (down != null) {
                if (down.contains(x, topY) && down.action != null) down.action.run();
            } else if (mode != Mode.BROWSE) {
                if (mode == Mode.CARD || x < dialogX || topY < dialogY || x > dialogX + dialogW || topY > dialogY + dialogH)
                    modal(Mode.BROWSE);
            } else {
                SoulforgeMap.Spot hit = map.hit(x, topY);
                if (hit != null) focus(hit.part);
            }
            down = null;
        }
    }

    private void nextControl(int step) {
        keyboard = true;
        pointed = null;
        if (keyboardIndex < 0 && step < 0) keyboardIndex = 0;
        for (int i = 0; i < controls.size(); i++) {
            keyboardIndex = Math.floorMod(keyboardIndex + step, controls.size());
            Control c = controls.get(keyboardIndex);
            if (c.action != null) {
                hovered = c;
                return;
            }
        }
    }

    private void stepResult(int direction) {
        if (index.size() == 0) return;
        int position = 0;
        if (keyboard && hovered != null && hovered.kind == Kind.RESULT) {
            position = index.page(page).indexOf(hovered.result) + direction;
            if (position < 0 || position >= index.page(page).size()) {
                if (page + direction < 0 || page + direction > index.lastPage()) return;
                page += direction;
                rebuild();
                position = direction > 0 ? 0 : index.page(page).size() - 1;
            }
        } else if (direction < 0) {
            position = index.page(page).size() - 1;
        }
        SoulforgeIndex.Row result = index.page(page).get(position);
        for (Control c : controls) {
            if (c.result == result) {
                keyboard = true;
                keyboardIndex = controls.indexOf(c);
                hovered = c;
                return;
            }
        }
    }

    @Override
    public boolean keyPressed(int key) {
        if (KeyBinding.Back.isPressed(key)) return back();
        if (mode == Mode.RENAME) {
            if (KeyBinding.Use.isPressed(key)) accept();
            return true;
        }
        if (mode == Mode.FIND) {
            if (KeyBinding.Use.isPressed(key)) {
                if (keyboard && hovered != null && hovered.action != null) hovered.action.run();
                else if (index.size() > 0) openResult(index.page(page).get(0).part());
            } else if (key == Input.Keys.DOWN || key == Input.Keys.UP) {
                stepResult(key == Input.Keys.UP ? -1 : 1);
            } else if (key == Input.Keys.TAB || key == Input.Keys.BUTTON_Y) {
                nextControl(Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) ? -1 : 1);
            } else if (KeyBinding.ScrollDown.isPressed(key) || KeyBinding.ScrollUp.isPressed(key)) {
                page = MathUtils.clamp(page + (KeyBinding.ScrollDown.isPressed(key) ? 1 : -1), 0, index.lastPage());
                rebuild();
            }
            return true;
        }
        if (key == Input.Keys.TAB || key == Input.Keys.BUTTON_Y) {
            nextControl(Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) ? -1 : 1);
            return true;
        }
        if (KeyBinding.Use.isPressed(key) || key == Input.Keys.SPACE) {
            if (hovered != null && hovered.action != null) hovered.action.run();
            else if (mode == Mode.PURCHASE) accept();
            else if (mode != Mode.BROWSE) modal(Mode.BROWSE);
            else if (pointed != null && pointed.part != selected && pointed.part != spellFocus) focus(pointed.part);
            else if (invocation != null) primaryAction();
            else if (selected != null) primaryAction();
            else if (equipped.get(slot) != null) focus(equipped.get(slot).part());
            return true;
        }
        int dx = KeyBinding.Right.isPressed(key) ? 1 : KeyBinding.Left.isPressed(key) ? -1 : 0;
        int dy = KeyBinding.Down.isPressed(key) ? 1 : KeyBinding.Up.isPressed(key) ? -1 : 0;
        if (mode != Mode.BROWSE) {
            if (dx != 0 || dy != 0) nextControl(dx == 0 ? dy : dx);
            return true;
        }
        if (key == Input.Keys.F && (Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT) || Gdx.input.isKeyPressed(Input.Keys.CONTROL_RIGHT))) {
            openIndex(Filter.ALL);
        } else if (key == Input.Keys.C) {
            modal(Mode.CARD);
        } else if (key == Input.Keys.H) {
            modal(Mode.GUIDE);
        } else if (key == Input.Keys.T) {
            toggleTrack();
        } else if (key == Input.Keys.GRAVE) {
            debug = !debug;
            map.reset();
            unfocus();
        } else if (dx != 0 || dy != 0) {
            keyboard = true;
            hovered = null;
            if (pointed == null) pointed = map.spot(invocation == null ? selected : spellFocus);
            pointed = map.navigate(pointed, dx, dy);
        } else if (key == Input.Keys.EQUALS || key == Input.Keys.PLUS) zoom(1.25f);
        else if (key == Input.Keys.MINUS) zoom(.8f);
        else if (key == Input.Keys.F && (selected != null || spellFocus != null)) locate();
        else if (key == Input.Keys.F || key == Input.Keys.NUM_0) map.fit();
        else if (invocation != null) {
            if (key == Input.Keys.I) timing(!spellView.instant());
            else if (key == Input.Keys.M) toggleSpellMastery();
            else if (key >= Input.Keys.NUM_6 && key <= Input.Keys.NUM_8) {
                var keySlot = InvocationModifier.Slot.values()[key - Input.Keys.NUM_6];
                var part = spellView.part(keySlot);
                if (modifierWeb == keySlot && part != null && modifier == part) removeModifier(part);
                else openWeb(keySlot);
            } else if (key >= Input.Keys.NUM_1 && key <= Input.Keys.NUM_5) chooseCore(InvocationCore.STARTERS.get(key - Input.Keys.NUM_1));
            else if (KeyBinding.Equip.isPressed(key)) primaryAction();
        } else if (KeyBinding.ScrollDown.isPressed(key) || KeyBinding.ScrollUp.isPressed(key)) {
            int step = KeyBinding.ScrollDown.isPressed(key) ? 1 : -1;
            chooseSlot(Slot.values()[Math.floorMod(slot.ordinal() + step, Slot.values().length)]);
        } else if (key == Input.Keys.M && selected != null) {
            mastery = !mastery;
            rebuild();
        } else if (KeyBinding.Equip.isPressed(key) && selected != null) {
            primaryAction();
        } else if (key >= Input.Keys.NUM_1 && key <= Input.Keys.NUM_5) chooseSlot(Slot.values()[key - Input.Keys.NUM_1]);
        return true;
    }

    private void primaryAction() {
        for (Control control : controls) {
            if (control.action != null && (control.id.equals("equip") || control.id.equals("remove") || control.id.equals("purchase")
                    || control.id.equals("other"))) {
                control.action.run();
                return;
            }
        }
    }

    @Override
    public boolean back() {
        if (mode != Mode.BROWSE) modal(Mode.BROWSE);
        else if (selected != null || spellFocus != null) unfocus();
        else if (modifierWeb != null || modifier != null) openWeb(null);
        else {
            if (returnToGallery != null) returnToGallery.accept(deckIndex);
            Forge.switchToLast();
        }
        return true;
    }

    @Override
    public void dispose() {
        skin.dispose();
        super.dispose();
        instance = null;
    }
}
