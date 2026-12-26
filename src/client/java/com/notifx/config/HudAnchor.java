package com.notifx.config;

/**
 * Screen anchor for the alert banner stack. Offsets are applied on top of the anchor.
 */
public enum HudAnchor {
    TOP_LEFT,
    TOP_CENTER,
    TOP_RIGHT,
    MIDDLE_LEFT,
    MIDDLE_CENTER,
    MIDDLE_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_CENTER,
    BOTTOM_RIGHT;

    private static final float EDGE_MARGIN = 4.0F;
    /** Top anchors sit flush against the screen edge so the Dynamic Island leaves no space above. */
    private static final float TOP_MARGIN = 0.0F;

    public float anchorX(int screenWidth, float stackWidth) {
        return switch (this) {
            case TOP_LEFT, MIDDLE_LEFT, BOTTOM_LEFT -> EDGE_MARGIN;
            case TOP_CENTER, MIDDLE_CENTER, BOTTOM_CENTER -> (screenWidth - stackWidth) / 2.0F;
            case TOP_RIGHT, MIDDLE_RIGHT, BOTTOM_RIGHT -> screenWidth - stackWidth - EDGE_MARGIN;
        };
    }

    public float anchorY(int screenHeight, float stackHeight) {
        return switch (this) {
            case TOP_LEFT, TOP_CENTER, TOP_RIGHT -> TOP_MARGIN;
            case MIDDLE_LEFT, MIDDLE_CENTER, MIDDLE_RIGHT -> (screenHeight - stackHeight) / 2.0F;
            case BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT -> screenHeight - stackHeight - EDGE_MARGIN;
        };
    }
}
