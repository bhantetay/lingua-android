package org.lingua.reader;

/** Editorial design system. Geometry in dp; typography in sp. */
final class Design {
    private Design() {}
    static final int X1=4, X2=8, X3=12, X4=16, X5=20, X6=24, X8=32;
    static final int INSET=20, TOUCH=48, ROW=48, RADIUS=6, GROUP=0, SHEET=16;
    static final int CAPTION=11, LABEL=13, BODY=14, EMPHASIS=15, SECTION=16, TITLE=24, NAV=11;
    static final int THAI=20, READING=18, TRANSLATION=14, WORD=20;
    static final int LIGHT_BG=0xfff9f8f5, LIGHT_SURFACE=0xfffdfcf9, LIGHT_INK=0xff222326,
        LIGHT_MUTED=0xff656971, LIGHT_ACCENT=0xff345989, LIGHT_TINT=0xffe7edf5, LIGHT_LINE=0xffdededc;
    static final int DARK_BG=0xff15171a, DARK_SURFACE=0xff1d2024, DARK_INK=0xffeae9e6,
        DARK_MUTED=0xffa6abb3, DARK_ACCENT=0xffa4c4ef, DARK_TINT=0xff2b3544, DARK_LINE=0xff34383f;
}
