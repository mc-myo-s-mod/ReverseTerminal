package me.myogoo.reverseterminal;

/** Operations refer to storage entries or slots of the open menu. */
public enum RTAction {
    TAKE_STACK, TAKE_ONE, TAKE_HALF, QUICK_TAKE, PUT_ALL, PUT_ONE, OPEN_CRAFT_AMOUNT, FILL, DRAIN, OPEN_CRAFTING_STATUS,
    PUT_PLAYER_SLOT, SET_MINIMIZED, SET_VIEW,
    // Keep existing request ordinals stable. Only send this to servers advertising support.
    TAKE_OR_CRAFT
}
