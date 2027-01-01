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
import forge.adventure.champion.SoulforgeRecap;
import forge.adventure.player.AdventurePlayer;
import forge.adventure.scene.SoulforgeIndex.Filter;
import forge.adventure.util.Current;
import forge.adventure.util.KeyBinding;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.gui.GuiBase;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import static forge.adventure.scene.SoulforgeSkin.*;

/** Adventure's deck-specific card workshop. A preview never enters the player's collection. */
public final class SoulforgeScene extends UIScene {
    private enum Mode { BROWSE, RENAME, PURCHASE, DECKS, CARD, FIND, GUIDE, REPLACE, PROGRESS }
    private enum Kind { NORMAL, GOLDEN, SLOT, MODIFIER, TOGGLE, INVISIBLE, RESULT, REPORT }
    private enum Tab { BATTLE, TRACKED, COMPLETION }
    private static final int RECAP_PAGE = 6;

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
    private SoulforgeStatus status;
    private SoulforgeStatus.Counts counts;
    private float toolsRight;
    private SoulforgeIndex index;
    private Tab tab;
    private SoulforgeRecap recap;
    private boolean fromHud;
    private boolean spellStats;
    private String statsSlot;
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
    private Runnable pendingChange;
    private String removalNotice;
    private InvocationModifier matchingModifier;
    private boolean matchingRank;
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
        instance.fromHud = false;
        instance.recap = null;
        instance.statsSlot = null;
        instance.spellStats = false;
        instance.selected = null;
        instance.spellView = null;
        instance.modifier = null;
        instance.spellFocus = null;
        instance.modifierWeb = null;
        instance.pendingChange = null;
        instance.matchingModifier = null;
        instance.slot = Slot.Body;
        instance.debug = false;
        instance.map.reset();
        return instance;
    }

    public static void showRecap(SoulforgeRecap battle) {
        var scene = forDeck(Current.player().getSelectedDeckIndex(), null);
        scene.mode = Mode.PROGRESS;
        scene.tab = Tab.BATTLE;
        scene.fromHud = true;
        scene.recap = battle;
        scene.page = 0;
        Forge.switchScene(scene);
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
        status = new SoulforgeStatus(progress);
        counts = spellView == null ? status.champion : status.invocation;
        DeckSection section = Soulforge.placement(deck(), spellView == null ? ChampionCard.class : InvocationCard.class);
        placement = section == null ? "Add from Collection" : switch (section) {
            case Commander -> "In command zone";
            case Main -> "In main deck";
            case Sideboard -> "In sideboard";
            default -> section.name();
        };
        if (spellView != null) {
            invocation = new InvocationPanel(forge.invocation(deck()), spellView, progress, modifier, modifierWeb, debug, alternateRank);
            // Keep the map viewport steady when selecting a part with a compatibility warning.
            detail = portrait ? 217 : 202;
            float mapHeight = height - top - TOOLS - FOOTER - detail;
            if (modifierWeb != null) {
                map.updateModifiers(left, top + TOOLS, width - left, mapHeight, modifierWeb, (InvocationModifier) spellFocus,
                        progress, invocation.equipped, spellView, debug);
            } else {
                map.updateCores(left, top + TOOLS, width - left, mapHeight, (InvocationCore) spellFocus,
                        progress, invocation.equipped, debug);
            }
            int size = modifierWeb != null ? InvocationModifier.parts(modifierWeb).size() : InvocationCore.values().length;
            countLabel = invocation.owned + " / " + size;
            mastery = invocation.mastery;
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
        var parts = ChampionPart.in(slot);
        for (ChampionPart part : parts) {
            if (progress.unlocked(part)) owned++;
        }
        countLabel = owned + " / " + parts.size();
        requirements = SoulforgePreview.requirements(skin, selected, progress, width - left);
        detail = selected == null ? 0 : portrait ? 214 : 188;
        if (requirements != null) detail += requirements.extraHeight();
        map.update(left, top + TOOLS, width - left, height - top - TOOLS - FOOTER - detail, slot, selected,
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

    private SoulforgePart selection() {
        return invocation == null ? selected : spellFocus;
    }

    private void buildToolbar() {
        float y = top + 8;
        control("find", "Find", "search", Kind.NORMAL, width - 292, y, 86, 40, () -> openIndex(Filter.ALL));
        icon("minus", "minus", width - 196, y, 40, () -> zoom(.8f));
        icon("plus", "plus", width - 101, y, 40, () -> zoom(1.25f));
        icon("fit", "fit", width - 52, y, 40, map::fit);
        toolsRight = width - 300;
        if (counts.ready > 0) {
            toolsRight -= 113;
            control("ready", counts.ready + " ready", "ready", Kind.NORMAL, toolsRight, y, 105, 40,
                    () -> openIndex(Filter.READY));
        }
        if (counts.unread > 0) {
            toolsRight -= 102;
            control("new", counts.unread + " new", "spark", Kind.NORMAL, toolsRight, y, 94, 40,
                    () -> openIndex(Filter.NEW));
        }
        float footer = height - detail - FOOTER + 5;
        float right = width - 12;
        if (selection() != null) {
            icon("web", "close", right - 36, footer, 36, this::unfocus);
            control("locate", "Locate", "fit", Kind.NORMAL, right - 150, footer, 106, 36, this::locate);
            right -= 158;
        }
        control("progress", "Progress", "web", Kind.NORMAL, left + 12, footer, 130, 36,
                () -> showProgress(Tab.BATTLE));
        if (progress.tracked() != null) {
            var tracked = progress.isTracked(selection()) ? selection() : progress.tracked();
            String message = "Tracked " + progress.trackedGoals().size() + "/" + ChampionProgress.TRACK_LIMIT
                    + "  ·  " + tracked.label() + "  ·  " + progress.trackedProgress(tracked);
            control("goal", message, "star", Kind.NORMAL, left + 150, footer, right - left - 150, 36,
                    () -> showProgress(Tab.TRACKED));
        }
    }

    private void buildControls() {
        buildToolbar();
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
        float sy = portrait ? HEADER + 12 : cardY + cardH + 24;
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
        if (selected != null) {
            if (progress.visible(selected) && !progress.mastered(selected)) {
                String label = progress.isTracked(selected) ? "Untrack" : "Track";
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
            var part = invocation.equipped.part(slot);
            Runnable open = () -> openWeb(slot);
            control(slot.name(), slot.name(), null, Kind.MODIFIER, x, y, w - button - 4, button, open);
            icon("toggle" + slot, part == null ? "plus" : "minus", x + w - button, y, button,
                    part == null ? open : removalAction(part));
        }
        control("edit", placement, "deck", Kind.NORMAL, x, y + step, w, button, this::editDeck);
        if (invocation.chooseModifier) {
            String filter = modifierWeb == InvocationModifier.Slot.Flourish ? "In color" : "Fits spell";
            control("fits", filter, "search", Kind.NORMAL, width - 184, height - detail + 10,
                    164, 40, () -> openIndex(Filter.SLOT));
            return;
        }
        if (progress.visible(invocation.selected) && !progress.mastered(invocation.selected)) {
            String label = progress.isTracked(invocation.selected) ? "Untrack" : "Track";
            control("track", label, "star", Kind.NORMAL, width - 319, height - detail + 10, 126, 40, this::toggleTrack);
        }
        control("mastery", "Mastered", "master", Kind.TOGGLE, width - 184, height - detail + 10,
                164, 40, this::toggleSpellMastery);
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
            action("empty", "Needs an effect", ax, ay, 179, 46, false, null);
        } else if (spellView.equals(invocation.equipped)) {
            if (modifier == null) action("equipped", "Equipped", ax, ay, 179, 46, false, null);
            else {
                Runnable remove = removalAction(modifier);
                action("remove", remove == null ? "Needs an effect" : "Unequip", ax, ay, 179, 46, false, remove);
            }
        } else if (equipped.name().equalsIgnoreCase(spellView.name())) {
            action("renameSpell", "Choose a new name", ax, ay, 179, 46, true, () -> modal(Mode.RENAME));
        } else {
            action("equip", "Equip part", ax, ay, 179, 46, true, () -> changeSpell(spellView, modifierWeb));
        }
    }

    private Runnable removalAction(InvocationModifier part) {
        var next = invocation.equipped.without(part);
        return progress.canEquip(next) ? () -> changeSpell(next, part.slot) : null;
    }

    private void changeSpell(InvocationBuild next, InvocationModifier.Slot edited) {
        var removed = InvocationPanel.displaced(invocation.equipped, next, edited);
        if (removed.isEmpty()) {
            applySpell(next);
        } else {
            pendingChange = () -> applySpell(next);
            removalNotice = "This change also unequips " + String.join(" and ", removed)
                    + " from this deck. You can equip those parts again on a compatible spell.";
            modal(Mode.REPLACE);
        }
    }

    private void applySpell(InvocationBuild next) {
        if (!player().equipInvocation(deck(), next)) return;
        var match = matchingModifier;
        boolean returnToModifier = match != null && next.equals(spellView) && next.fits(match);
        loadSpell(true);
        modal(Mode.BROWSE);
        // Find Cores is a two-step flow. The modifier still needs its own Equip action.
        if (returnToModifier) previewModifier(match, matchingRank);
    }

    private void loadSpell(boolean spell) {
        spellFocus = null;
        matchingModifier = null;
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
        modifierWeb = web;
        loadSpell(true);
        rebuild();
    }

    private void chooseCore(InvocationCore core) {
        chooseCore(core, false);
    }

    private void chooseCore(InvocationCore core, boolean showUpgrade) {
        if (!debug && !progress.visible(core)) return;
        var base = invocation.equipped;
        boolean rank = showUpgrade || (base.core() == core ? base.mastered() : progress.mastered(core));
        progress.markSeen(core);
        matchingModifier = null;
        modifier = null;
        modifierWeb = null;
        spellFocus = core;
        spellView = InvocationPanel.preview(base, core, rank);
        modal(Mode.BROWSE);
    }

    private void selectModifier(InvocationModifier part, boolean upgrade) {
        boolean applied = invocation.equipped.has(part) ? invocation.equipped.usesMastery(part) : progress.mastered(part);
        previewModifier(part, upgrade || applied);
    }

    private void previewModifier(InvocationModifier part, boolean rank) {
        if (!debug && !progress.visible(part)) return;
        progress.markSeen(part);
        matchingModifier = null;
        modifier = part;
        modifierWeb = part.slot;
        spellFocus = part;
        alternateRank = rank;
        spellView = InvocationPanel.preview(invocation.equipped, part, rank);
        modal(Mode.BROWSE);
    }

    private void timing(boolean instant) {
        if (!spellView.supports(instant) || instant == spellView.instant()) return;
        // A timing change on the equipped card takes effect immediately. A preview stays a preview.
        var change = spellView.withSpeed(instant);
        if (spellView.equals(invocation.equipped) && !player().equipInvocation(deck(), change)) return;
        spellView = change;
        rebuild();
    }

    private void toggleSpellMastery() {
        if (invocation.chooseModifier) return;
        if (spellFocus == null) spellFocus = invocation.selected;
        if (!invocation.compatible) alternateRank = !alternateRank;
        else {
            var change = InvocationPanel.preview(invocation.equipped, invocation.selected, !mastery);
            spellView = change.supports(spellView.instant()) ? change.withSpeed(spellView.instant()) : change;
        }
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
        if (spellView != null) loadSpell(true);
        rebuild();
    }

    private void locate() {
        map.locate(selection());
    }

    private void equip(ChampionBuild build) {
        if (Soulforge.displacesCommander(deck(), build.card())) {
            pendingChange = () -> {
                player().equipChampion(deck(), build);
                modal(Mode.BROWSE);
            };
            removalNotice = "Your Champion will no longer qualify as a commander. Move it to the main deck and choose a new commander in the deck editor.";
            modal(Mode.REPLACE);
            return;
        }
        if (player().equipChampion(deck(), build)) rebuild();
    }

    private void toggleTrack() {
        SoulforgePart part = invocation == null ? selected : invocation.chooseModifier ? null : invocation.selected;
        if (progress.isTracked(part)) progress.untrack(part);
        else if (part == null || progress.trackedGoals().size() == ChampionProgress.TRACK_LIMIT) {
            showProgress(Tab.TRACKED);
            return;
        } else progress.track(part);
        rebuild();
    }

    private void modal(Mode next) {
        mode = next;
        if (next != Mode.REPLACE) pendingChange = null;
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
                modifierWeb != null ? invocation.equipped.core() : null, modifierWeb, invocation == null ? null : invocation.equipped);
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
        if (mode == Mode.PROGRESS) {
            fromHud = false;
            switchCard(part instanceof InvocationPart);
        }
        boolean upgrade = progress.unlocked(part) && progress.ready(part);
        if (part instanceof InvocationCore core) {
            InvocationModifier match = mode == Mode.FIND ? index.previewPart() : null;
            boolean rank = mastery;
            chooseCore(core, match == null && upgrade);
            if (match != null) {
                if (spellView.equals(invocation.equipped)) previewModifier(match, rank);
                else {
                    matchingModifier = match;
                    matchingRank = rank;
                }
            }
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
        float tabWidth = (w - 36) / 3;
        for (Filter filter : Filter.values()) {
            String label = switch (filter) {
                case SLOT -> index.groupLabel();
                case ALL -> invocation == null ? "All slots" : "All " + index.title();
                case OWNED -> "Unlocked";
                case NEW -> "New  " + counts.unread;
                case READY -> "Ready  " + counts.ready;
                case NEAR -> "Almost There";
            };
            action(filter.name(), label, x + 18 + tabWidth * (filter.ordinal() % 3), y + 115 + 44 * (filter.ordinal() / 3), tabWidth - 3, 40,
                    index.filter == filter, () -> { index.filter = filter; search(); });
        }
        int row = 0;
        for (SoulforgeIndex.Row match : index.page(page)) {
            SoulforgePart part = match.part();
            controls.add(new Control("result" + row, part.label(), part.icon(), Kind.RESULT, x + 18, y + 210 + row * 62,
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
                index.search(field.getText());
                page = 0;
                rebuild();
            });
        }
    }

    private boolean canMarkAllSeen() {
        return index.filter == Filter.NEW && counts.unread > 0 && field.getText().isBlank();
    }

    private void showProgress(Tab next) {
        if (mode != Mode.PROGRESS) {
            recap = progress.lastBattle();
            spellStats = invocation != null;
            statsSlot = null;
        }
        tab = next;
        page = 0;
        modal(Mode.PROGRESS);
    }

    private int lastRecapPage() {
        return Math.max(0, (recap.advances().size() - 1) / RECAP_PAGE);
    }

    private void buildProgress(float x, float y, float w) {
        icon("close", "close", x + w - 50, y + 8, 40, this::back);
        float stride = (w - 36) / 3;
        List<SoulforgePart> goals = progress.trackedGoals();
        for (Tab item : Tab.values()) {
            String label = switch (item) {
                case BATTLE -> "Last battle";
                case TRACKED -> "Tracked  " + goals.size() + " / " + ChampionProgress.TRACK_LIMIT;
                case COMPLETION -> "Completion";
            };
            action(item.name(), label, x + 18 + item.ordinal() * stride, y + 57, stride - 4, 44,
                    tab == item, () -> showProgress(item));
        }
        if (tab == Tab.COMPLETION) {
            float half = (w - 40) / 2;
            for (boolean spell : List.of(false, true)) {
                String name = spell ? "Invocation" : "Champion";
                action("stats" + name, name, x + 18 + (spell ? half + 4 : 0), y + 112, half, 40,
                        spellStats == spell, () -> { spellStats = spell; statsSlot = null; rebuild(); });
            }
            int row = 0;
            for (String group : SoulforgeReport.groups(spellStats)) {
                control("statsSlot" + row, group, null, Kind.INVISIBLE, x + 18, y + 190 + row * 36, w - 36, 36,
                        () -> { statsSlot = group.equals(statsSlot) ? null : group; rebuild(); });
                row++;
            }
            return;
        }
        boolean pinned = tab == Tab.TRACKED;
        int first = pinned ? 0 : page * RECAP_PAGE;
        int size = pinned ? goals.size() : recap.advances().size();
        for (int i = first; i < Math.min(first + RECAP_PAGE, size); i++) {
            var row = pinned ? SoulforgeReport.goal(progress, goals.get(i)) : SoulforgeReport.advance(recap.advances().get(i));
            float ry = y + 151 + (i - first) * (pinned ? 96 : 82);
            float rh = pinned ? 88 : 76;
            SoulforgePart part = row.part();
            controls.add(new Control("entry" + i, part.label(), part.icon(), Kind.REPORT,
                    x + 18, ry, w - (pinned ? 124 : 36), rh, () -> openResult(part), row));
            if (pinned) {
                action("untrack" + i, "Untrack", x + w - 100, ry, 82, rh, false,
                        () -> { progress.untrack(part); rebuild(); });
            }
        }
        if (!pinned && lastRecapPage() > 0) {
            icon("previous", "left", x + 18, y + 650, 42, page > 0 ? () -> { page--; rebuild(); } : null);
            icon("next", "right", x + w - 60, y + 650, 42, page < lastRecapPage() ? () -> { page++; rebuild(); } : null);
        }
    }

    private void paintProgress(SoulforgeSkin g, float x, float y, float w) {
        if (tab == Tab.COMPLETION) {
            SoulforgeReport.completion(g, status, spellStats, statsSlot, x + 18, y, w - 36);
            return;
        }
        boolean pinned = tab == Tab.TRACKED;
        boolean empty = pinned ? progress.tracked() == null : recap.advances().isEmpty();
        String summary = pinned ? progress.trackedGoals().size() == ChampionProgress.TRACK_LIMIT
                ? "All five slots are full. Untrack a goal to make room." : "Goals are shared across decks and both workshops."
                : (recap.games() > 1 ? recap.wins() + " / " + recap.games() + " games won  ·  " : "") + recap.summary();
        if (!empty || pinned) g.text(summary, x + 20, y + 102, w - 40, 48, 16, PAPER, Align.left);
        if (empty) {
            g.icon(pinned ? "star" : "web", x + w / 2, y + 293, 62, GOLD, 1);
            String title = pinned ? "No tracked goals" : recap.games() == 0 ? "No battles yet" : "No goals advanced";
            g.heading(title, x + 20, y + 335, w - 40, 45, 21, CREAM, Align.center);
            String hint = pinned ? "Select a discovered part and choose Track to follow it here."
                    : "Win games that meet a part’s requirements to see progress here.";
            g.text(hint, x + 20, y + 386, w - 40, 35, 15, FAINT, Align.center);
        } else {
            String footer = !pinned && lastRecapPage() > 0 ? "Page " + (page + 1) + " / " + (lastRecapPage() + 1) + "  ·  " : "";
            g.text(footer + "Select a part to view it in the workshop.", x + 65, y + 650, w - 130, 42, 14, FAINT, Align.center);
        }
    }

    private void buildDialog() {
        dialogW = Math.min(width - 42, mode == Mode.PROGRESS ? 748 : mode == Mode.FIND || mode == Mode.GUIDE ? 660 : 522);
        boolean comparing = comparison != null && !previewOnly;
        dialogH = switch (mode) {
            case DECKS -> 113 + 52 * Math.min(8, decks.size());
            case CARD -> Math.min(height - 36, comparing && portrait ? 1452 : 734);
            case FIND -> 702;
            case PROGRESS -> 706;
            case GUIDE -> 618;
            default -> 218;
        };
        if (comparing && !portrait) dialogW = Math.min(width - 42, 1032);
        dialogX = (width - dialogW) / 2;
        dialogY = (height - dialogH) / 2;
        if ((mode == Mode.RENAME || mode == Mode.FIND) && GuiBase.isMobile()) dialogY = 32;
        float x = dialogX, y = dialogY, w = dialogW;
        if (mode == Mode.PROGRESS) {
            buildProgress(x, y, w);
        } else if (mode == Mode.FIND) {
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
            action("accept", mode == Mode.RENAME ? "Save name" : mode == Mode.REPLACE ? "Apply change" : "Spend shards", x + w / 2 + 7, y + 154,
                    w / 2 - 33, 44, true, this::accept);
        }
    }

    private String equippedName() {
        return invocation == null ? equipped.name() : invocation.equipped.name();
    }

    private void accept() {
        if (mode == Mode.REPLACE) {
            pendingChange.run();
            return;
        }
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
            } else if (!player().equipChampion(deck(), equipped.renamed(value))) {
                error = "Your Invocation already has that name.";
                return;
            }
        } else if (mode == Mode.PURCHASE && invocation != null) {
            var part = invocation.selected;
            boolean rank = progress.unlocked(part);
            if (progress.purchase(player(), part, rank)) {
                if (invocation.compatible) spellView = InvocationPanel.preview(invocation.equipped, part, rank);
                else alternateRank = rank;
            }
        } else if (mode == Mode.PURCHASE) {
            boolean rank = progress.unlocked(selected);
            if (progress.purchase(player(), selected, rank)) {
                mastery = rank;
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

        paintToolbar(g);
        legend(g);
        String caption = invocation == null ? preview.slotCostLabel() : invocation.spellMagnitude;
        g.text(caption, cardX, cardY + cardH, cardW, portrait ? 20 : 24, 12, PAPER, Align.center);
        if (invocation != null) {
            invocation.details(g, left, height - detail, width - left, detail);
        } else if (selected != null) {
            SoulforgePreview.detail(g, selected, progress, mastery, equipped, requirements,
                    left, height - detail, width - left, detail);
        }
        if (debug) debugLabel(g);
        if (mode != Mode.BROWSE) paintDialog(g);
        for (Control control : controls) drawControl(g, control);
        g.end();
    }

    private void paintToolbar(SoulforgeSkin g) {
        g.fill(left, top, width - left, TOOLS, PANEL);
        g.fill(left, top + TOOLS - 1, width - left, 1, BORDER);
        float x = left + 14, room = toolsRight - x - 8;
        String title = invocation == null ? slot.name() : modifierWeb == null ? "Cores" : modifierWeb.title();
        String count = countLabel + (spellFocus != null && room < 195 ? "" : " unlocked");
        if (spellFocus != null) count = "Depth " + spellFocus.depth() + "  ·  " + count;
        if (invocation != null && modifierWeb != null && room > 370) {
            count += "  ·  " + invocation.fitCount + (modifierWeb == InvocationModifier.Slot.Flourish
                    ? " in color" : " fit " + spellView.core().label());
        }
        float titleW = g.measure(title, 21, true) + 15;
        if (room < titleW + g.measure(count, 12, false)) {
            g.heading(title, x, top + 4, room, 26, 18, GOLD, Align.left);
            g.text(count, x, top + 28, room, 22, 12, FAINT, Align.left);
        } else {
            g.heading(title, x, top, titleW, TOOLS, 21, GOLD, Align.left);
            g.text(count, x + titleW, top, room - titleW, TOOLS, 12, FAINT, Align.left);
        }
        g.text(map.zoomPercent() + "%", width - 156, top, 55, TOOLS, 13, CREAM, Align.center);
    }

    private void debugLabel(SoulforgeSkin g) {
        g.fill(left + 8, map.y + 8, 156, 25, INK, .92f);
        g.text("DEBUG  ·  ALL PARTS", left + 8, map.y + 8, 156, 25, 11, ICE, Align.center);
    }

    private void legend(SoulforgeSkin g) {
        float y = height - detail - FOOTER, x = left + 154;
        g.fill(left, y, width - left, FOOTER, PANEL);
        g.fill(left, y, width - left, 1, BORDER);
        if (progress.tracked() != null) return;
        x = mark(g, x, y, "check", "Equipped", MINT);
        if (map.crowns) x = mark(g, x, y, "master", "Mastered", GOLD);
        x = mark(g, x, y, "ready", "Ready", ICE);
        x = mark(g, x, y, "locked", "Locked", FAINT);
        if (selection() == null || width - x > 235) x = mark(g, x, y, "spark", "New", MINT);
        if (selection() != null || width - x < 235) return;
        String hint = GuiBase.isMobile() ? "Drag to pan  ·  Pinch to zoom" : "Drag to pan  ·  Scroll to zoom";
        g.text(hint, x, y, width - x - 15, FOOTER, 12, FAINT, Align.right);
    }

    private static float mark(SoulforgeSkin g, float x, float y, String icon, String label, int rgb) {
        g.icon(icon, x + 10, y + FOOTER / 2, 19, rgb, 1);
        float w = g.measure(label, 12, false) + 2;
        g.text(label, x + 24, y, w, FOOTER, 12, FAINT, Align.left);
        return x + 34 + w;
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
        boolean current = c.kind == Kind.MODIFIER && c.id.equals(modifierWeb == null ? "Core" : modifierWeb.name())
                || c.kind == Kind.SLOT && c.id.equals(slot.name())
                || c.id.equals("track") && progress.isTracked(invocation == null ? selected : invocation.selected);
        float cx = c.x + c.w / 2, cy = c.y + c.h / 2;
        int edge = active ? ICE : current || gold ? GOLD : BORDER;
        int fg = !enabled ? FAINT : gold ? DARK : current ? GOLD : CREAM;
        int fill = current ? 0x533e29 : gold ? GOLD : active ? 0x2b3b56 : enabled ? PANEL : INK;
        g.box(c.x, c.y, c.w, c.h, fill, edge);
        if (gold) g.sprite("brass", c.x + 2, c.y + 2, c.w - 4, c.h - 4, WHITE, active ? .6f : 1);
        else if (enabled) g.sprite("gradient", c.x + 2, c.y + 2, c.w - 4, c.h - 4, WHITE, active ? .1f : .05f);

        if (c.kind == Kind.REPORT) {
            SoulforgeReport.drawRow(g, c.result, c.x, c.y, c.w, c.h, progress.isTracked(c.result.part()));
        } else if (c.kind == Kind.RESULT) {
            SoulforgePart part = c.result.part();
            int color = tint(part.color());
            g.icon(c.icon, c.x + 28, cy, 34, color, 1);
            String label = c.label + "  ·  " + part.stage();
            g.heading(label, c.x + 55, c.y + 3, c.w - 290, 27, 16, color, Align.left);
            g.text(SoulforgeIndex.group(part), c.x + c.w - 227, c.y + 3, 72, 27, 12, FAINT, Align.left);
            g.text(c.result.status(), c.x + c.w - 158, c.y + 3, 143, 27, 12,
                    progress.ready(part) ? ICE : progress.mastered(part) ? GOLD : PAPER, Align.right);
            if (index.filter == Filter.NEAR) {
                g.paragraph(c.result.effect(), c.x + 55, c.y + 30, c.w - 70, 25, 12, PAPER, false);
            } else {
                g.text(c.result.effect(), c.x + 55, c.y + 31, c.w - 70, 23, 12, FAINT, Align.left);
            }
        } else if (c.kind == Kind.MODIFIER || c.kind == Kind.SLOT) {
            drawSlot(g, c, current);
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
                if (c.id.equals("goal") && g.measure(c.label, 13, false) > c.w - inset) {
                    g.paragraph(c.label, c.x + 41, c.y + 4, c.w - inset, c.h - 7, 12, fg, false);
                } else {
                    g.text(c.label, c.x + 41, c.y, c.w - inset, c.h, 14, fg, Align.left);
                }
                if (c.id.equals("decks") || c.id.equals("edit") || c.id.equals("goal"))
                    g.icon("right", c.x + c.w - 14, cy, 13, GOLD, 1);
            }
        } else {
            int pending = c.id.equals("champion") ? status.champion.pending
                    : c.id.equals("invocation") ? status.invocation.pending : 0;
            float badgeW = pending == 0 ? 0 : pending < 100 ? 24 : 30;
            g.text(c.label, c.x + 6, c.y, c.w - 12 - badgeW, c.h, 14, fg, Align.center);
            if (pending > 0) {
                float x = c.x + c.w - badgeW - 4;
                g.box(x, cy - 11, badgeW, 22, DARK, MINT);
                g.text(Integer.toString(pending), x, cy - 11, badgeW, 22, 12, MINT, Align.center);
            }
        }
    }

    private void drawSlot(SoulforgeSkin g, Control c, boolean current) {
        SoulforgePart part;
        boolean mastered;
        if (c.kind == Kind.SLOT) {
            var pick = equipped.get(Slot.valueOf(c.id));
            part = pick == null ? null : pick.part();
            mastered = pick != null && pick.mastered();
        } else {
            var spell = invocation.equipped;
            var pick = c.id.equals("Core") ? spell.core() : spell.part(InvocationModifier.Slot.valueOf(c.id));
            part = pick;
            mastered = pick != null && spell.usesMastery(pick);
        }
        var markers = status.slot(c.id);
        float cy = c.y + c.h / 2, right = c.x + c.w - 9;
        if (markers.ready > 0) {
            g.icon("ready", right - 9, cy, 18, ICE, 1);
            right -= 21;
        }
        if (markers.unread > 0) {
            g.icon("spark", right - 9, cy, 18, MINT, 1);
            right -= 21;
        }
        if (mastered) {
            g.icon("master", right - 9, cy, 18, GOLD, 1);
            right -= 21;
        }
        int color = part == null ? PAPER : MINT;
        String icon = c.kind == Kind.SLOT ? c.icon : part == null ? "web" : part.icon();
        g.icon(icon, c.x + 22, cy, Math.min(31, c.h - 4), color, 1);
        float textW = right - c.x - 43;
        if (part == null) {
            g.text(c.label, c.x + 43, c.y, textW - 54, c.h, 14, current ? GOLD : PAPER, Align.left);
            g.text("Empty", right - 52, c.y, 52, c.h, 12, FAINT, Align.right);
            return;
        }
        String label = c.label + "  ·  " + part.stage();
        g.text(label, c.x + 43, c.y + 1, textW, c.h * .46f, Math.min(11, c.h * .29f), current ? GOLD : FAINT, Align.left);
        g.heading(part.label(), c.x + 43, c.y + c.h * .43f, textW, c.h * .51f,
                Math.min(16, c.h * .38f), color, Align.left);
        g.fill(c.x + 2, c.y + 3, 3, c.h - 6, color);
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
            case PROGRESS -> "Soulforge progress";
            case DECKS -> "Choose a deck";
            case RENAME -> invocation == null ? "Name your Champion" : "Name your Invocation";
            case FIND -> index.match != null && index.filter == Filter.SLOT
                    ? index.title() + " for " + index.match.label()
                    : debug ? "Find parts  ·  Debug" : "Find discovered parts";
            case REPLACE -> invocation == null ? "Move Champion to main deck?" : "Unequip incompatible parts?";
            case GUIDE -> invocation == null ? "Building a Champion" : "Building an Invocation";
            default -> invocation != null ? (progress.unlocked(invocation.selected) ? "Master " : "Unlock ") + invocation.selected.label()
                    : (progress.unlocked(selected) ? "Master " : "Unlock ") + selected.name();
        };
        g.heading(heading, x + 26, y + 6, w - 65, 45, 22, GOLD, Align.left);
        if (mode == Mode.PROGRESS) {
            paintProgress(g, x, y, w);
        } else if (mode == Mode.GUIDE) {
            guide(g, x, y, w);
        } else if (mode == Mode.FIND) {
            if (index.size() == 0) {
                g.text("No matching parts", x + 20, y + 278, w - 40, 50, 17, PAPER, Align.center);
                g.text(index.filter == Filter.NEAR ? "Started goals with 1–5 wins left appear here." : "Try another search or filter.",
                        x + 20, y + 323, w - 40, 28, 13, FAINT, Align.center);
            }
            g.text(index.size() + " results  ·  Page " + (page + 1) + " / " + (index.lastPage() + 1),
                    x + 60, y + dialogH - 52, w - (canMarkAllSeen() ? 285 : 120), 40, 13, FAINT, Align.center);
        } else if (mode == Mode.REPLACE) {
            g.paragraph(removalNotice, x + 26, y + 65, w - 52, 77, 15, PAPER, false);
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
                    "Tap a Core to see its connections. Each qualifying win advances eligible goals once. Open Progress to review the last battle and up to five tracked goals.");
            guideRow(g, x, y + 166, w, "web", "Shape, Catalyst and Flourish",
                    "Shapes change the Core. Catalysts change power, payment or reuse. A Flourish adds one effect per cast or copy. Green rings show matches.");
            guideRow(g, x, y + 266, w, "deck", "Add your Invocation",
                    "Equip one part at a time. Selecting another part clears the preview. Add your spell from Collection. You can play one Invocation per deck.");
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
                "Unlock all prerequisites first. Each qualifying win counts once. Open Progress to see your last battle, five tracked goals and completion by color.");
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
            if (mode == Mode.DECKS || mode == Mode.FIND || mode == Mode.PROGRESS && tab == Tab.BATTLE) {
                int last = mode == Mode.PROGRESS ? lastRecapPage() : mode == Mode.FIND ? index.lastPage() : (decks.size() - 1) / 8;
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
            dragging = mode == Mode.BROWSE && map.contains(x, topY);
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
                    back();
            } else {
                SoulforgeMap.Spot hit = map.hit(x, topY);
                if (hit != null && hit.part != selection()) focus(hit.part);
                else if (selection() != null && map.contains(x, topY)) unfocus();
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
        if (mode == Mode.PROGRESS && tab == Tab.BATTLE
                && (KeyBinding.ScrollDown.isPressed(key) || KeyBinding.ScrollUp.isPressed(key))) {
            page = MathUtils.clamp(page + (KeyBinding.ScrollDown.isPressed(key) ? 1 : -1), 0, lastRecapPage());
            rebuild();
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
            else if (mode == Mode.PURCHASE || mode == Mode.REPLACE) accept();
            else if (mode != Mode.BROWSE) back();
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
        } else if (key == Input.Keys.P) {
            showProgress(Tab.BATTLE);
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
                openWeb(keySlot);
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
        if (mode == Mode.PROGRESS && fromHud) Forge.switchToLast();
        else if (mode != Mode.BROWSE) modal(Mode.BROWSE);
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
