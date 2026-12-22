package org.lingua.reader;

public final class CoverPaletteTest {
    public static void main(String[] args){
        int neutral=CoverPalette.sample(new int[]{0xff000000,0xffeeeeee,0xffffffff,0xff22262d,0x0000ff00});
        assert neutral==360360;
        assert CoverPalette.sample(new int[]{0xffff0001,0xffff0100,0xff003aff})==225;
        assert CoverPalette.sample(new int[]{0xff00ff00})/1000==120;
        assert CoverPalette.sample(new int[]{0xff0000ff})/1000==240;
        int checks=0;
        for(int h=0;h<=360;h+=5)for(int h2=0;h2<=360;h2+=15)for(boolean night:new boolean[]{false,true}){
            CoverPalette p=new CoverPalette(h*1000+h2,night);
            for(int bg:new int[]{p.background,p.surface,p.highlight}){
                assert CoverPalette.contrast(bg,p.text)>=8;
                for(int c:new int[]{p.translation,p.buttons,p.saved,p.learned})assert CoverPalette.contrast(bg,c)>=4.6;
                checks+=5;
            }
        }
        System.out.println("Cover themes: "+checks+" contrast checks passed");
    }
}
