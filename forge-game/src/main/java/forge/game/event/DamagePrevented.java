package forge.game.event;

import forge.game.player.PlayerView;

/** Local rules event for damage actually prevented by an effect this player controlled. */
public record DamagePrevented(PlayerView controller, int amount) implements Event {
}
