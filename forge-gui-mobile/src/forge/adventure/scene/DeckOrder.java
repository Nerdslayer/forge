package forge.adventure.scene;

import forge.adventure.player.AdventurePlayer;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Edits a permutation of visible slots. No game state changes until Done. */
final class DeckOrder {
    private final List<Integer> original;
    private record Move(int from, int to) {}
    private final Deque<Move> undo = new ArrayDeque<>();
    private final List<Integer> slots;

    DeckOrder(List<Integer> visible) {
        original = List.copyOf(visible);
        slots = new ArrayList<>(visible);
    }

    List<Integer> slots() {
        return slots;
    }

    void move(int from, int to) {
        if (from != to) {
            undo.push(new Move(from, to));
            slots.add(to, slots.remove(from));
        }
    }

    boolean canUndo() {
        return !undo.isEmpty();
    }

    int undo() {
        Move move = undo.pop();
        slots.add(move.from(), slots.remove(move.to()));
        return move.from();
    }

    int commit(AdventurePlayer player, int previewSlot) {
        player.reorderDecks(slots);
        return original.get(slots.indexOf(previewSlot));
    }
}
