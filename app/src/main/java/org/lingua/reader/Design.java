package org.lingua.reader;

/** Shared native design tokens. All geometry is dp; all type sizes are sp. */
final class Design {
    private Design() {}
    static final int X1=4, X2=8, X3=12, X4=16, X5=20, X6=24, X8=32;
    static final int INSET=20, TOUCH=48, ROW=50, RADIUS=10, GROUP=14, SHEET=24;
    static final int CAPTION=12, LABEL=13, BODY=15, EMPHASIS=16, SECTION=17, TITLE=25, NAV=11;
    static final int THAI=21, READING=19, TRANSLATION=15, WORD=24;
    static final int LIGHT_BG=0xfff5f5f4, LIGHT_SURFACE=0xffffffff, LIGHT_INK=0xff202421,
        LIGHT_MUTED=0xff626963, LIGHT_ACCENT=0xff285f4c, LIGHT_TINT=0xffe9f0ec, LIGHT_LINE=0xffe0e3df;
    static final int DARK_BG=0xff161817, DARK_SURFACE=0xff202421, DARK_INK=0xfff1f3ef,
        DARK_MUTED=0xffb0b8b0, DARK_ACCENT=0xffa7d5ba, DARK_TINT=0xff2c3b32, DARK_LINE=0xff383f39;
}
