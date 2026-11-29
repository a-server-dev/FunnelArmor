package dev.emerald.funnel;

/**
 * Pure interaction routing for the Aerial controller. A cancelled vanilla
 * right-click-air event is still a valid controller input; the Paper listener
 * therefore must not use ignoreCancelled=true.
 */
final class AerialInputRouting {
    private AerialInputRouting() {}
    enum Intent { NONE, RIFLE_TOGGLE, RIFLE_FIRE }

    static Intent route(boolean mainController, boolean sneaking, boolean rifleMode) {
        if (!mainController) return Intent.NONE;
        if (sneaking) return Intent.RIFLE_TOGGLE;
        return rifleMode ? Intent.RIFLE_FIRE : Intent.NONE;
    }
}
