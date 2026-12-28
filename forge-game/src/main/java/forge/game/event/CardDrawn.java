package forge.game.event;

import forge.game.player.PlayerView;

/** Local rules event for a completed draw. A library-to-hand move alone can also be a search. */
public record CardDrawn(PlayerView player) implements Event {
}
