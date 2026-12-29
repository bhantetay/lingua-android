package org.lingua.reader;

import static org.lingua.reader.AtmospherePalette.*;

public final class AtmospherePaletteTest {
    static double channel(int argb){
        double x=(argb&255)/255.0;
        return x<=.04045?x/12.92:Math.pow((x+.055)/1.055,2.4);
    }
    static double light(int c){
        return .2126*channel(c>>16)+.7152*channel(c>>8)+.0722*channel(c);
    }
    public static void main(String[] args){
        double min=100,minBody=100;
        for(AtmospherePalette p:new AtmospherePalette[]{GROVE,AMBER,FERN,GALAXY,STARLIGHT,LIBRARY,MOONLIGHT}){
            assert p.role("Background")==p.background&&p.role("Text")==p.text;
            assert p.role("Translation")==p.translation&&p.role("Highlighting")==p.highlight;
            assert p.role("Learned words")==p.learned&&p.role("Saved words")==p.saved;
            assert p.role("Buttons")==p.buttons;
            for(int page:new int[]{p.background,p.surface,p.highlight}){
                for(int ink:new int[]{p.text,p.translation,p.saved,p.learned,p.buttons}){
                    double ratio=(light(ink)+.05)/(light(page)+.05);
                    min=Math.min(min,ratio);
                    if(ink==p.text)minBody=Math.min(minBody,ratio);
                    assert ratio>=4.5:Integer.toHexString(ink)+" on "+Integer.toHexString(page)+" = "+ratio;
                }
            }
        }
        // Upper bound on the soft highlights of the full-strength reader sky.
        double sky=light(0xff464662);
        assert (light(GALAXY.translation)+.05)/(sky+.05)>=4.5;
        assert (light(GALAXY.text)+.05)/(sky+.05)>=7;
        assert minBody>=7:minBody;
        System.out.printf("Seven reading palettes with minimum contrast %.2f for all roles and %.2f for text%n",min,minBody);
    }
}
