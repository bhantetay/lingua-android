package org.lingua.reader;
public final class ReaderPaletteTest {
    public static void main(String[] args) {
        int[] legacy={0xff1b2b23,0xffe8efe5,0xff465b4b,0xffdfedc9,0xff27654f,0xffa7d5ba,0xff87c8ae,0xff287652,0xff9ac5ad,0xff316b53,0xffb2b8b0,0xff666c66,0xff376a59,0xff202421,0xfff1f3ef};
        for(int c:legacy)if(!ReaderPalette.greenTint(c))throw new AssertionError("missed "+Integer.toHexString(c));
        int[] keep={Design.LIGHT_BG,Design.DARK_BG,Design.DARK_SURFACE,Design.LIGHT_ACCENT,Design.DARK_ACCENT,0xff354a65,0xffdce7f4,0xff986111,0xfff6d37a,0xff28241f,0xfff4ecd9,0xff222c34,0xffe5edf1,0xffffffff,0xff000000,0xffaa3333};
        for(int c:keep)if(ReaderPalette.greenTint(c))throw new AssertionError("removed "+Integer.toHexString(c));
        System.out.println("Reader palette: "+(legacy.length+keep.length)+" migration cases passed");
    }
}
