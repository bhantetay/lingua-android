package org.lingua.reader;

/** One-time migration from the old green reader design; no Android dependencies. */
final class ReaderPalette {
    private ReaderPalette() {}
    static final String[] ROLES={"Background","Text","Translation","Saved words","Buttons","Highlighting","Learned words"};
    static boolean greenTint(int color) {
        int r=(color>>>16)&255,g=(color>>>8)&255,b=color&255;
        // Includes the old subdued green/grey surfaces as well as saturated green accents.
        return g-r>=2 && g-b>=2;
    }
}
