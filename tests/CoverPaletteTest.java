package org.lingua.reader;

import java.util.*;

public final class CoverPaletteTest {
    public static void main(String[] args){
        int[] image=new int[CoverPalette.W*CoverPalette.H];
        Arrays.fill(image,0,image.length/3,0xff5599dd);
        Arrays.fill(image,image.length/3,image.length*2/3,0xfffdfdfd);
        Arrays.fill(image,image.length*2/3,image.length,0xff4b834a);
        CoverPalette.Art landscape=new CoverPalette.Art(image);
        assert (landscape.sky&255)>(landscape.sky>>16&255);
        assert (landscape.base>>8&255)>(landscape.base&255);
        assert PictureMatch.viewerControl(true,71,54,2);
        assert !PictureMatch.viewerControl(false,71,54,2);
        assert !PictureMatch.viewerControl(true,71,250,2);
        assert PictureMatch.matches(image,image.clone());
        assert PictureMatch.matches(new int[]{0x103045,0x123456},new int[]{0x113244,0x123455});
        assert !PictureMatch.matches(new int[]{0xff0000},new int[]{0x00ff00});
        assert !PictureMatch.matches(new int[]{0,0xffffff},new int[]{0xffffff,0});
        Random rand=new Random(12);
        int checks=0;
        for(int i=0;i<24;i++){
            if(i>0)for(int k=0;k<image.length;k++)image[k]=i==1?0xffffffff:i==2?0xff000000:rand.nextInt();
            CoverPalette.Art art=new CoverPalette.Art(image);
            for(boolean night:new boolean[]{false,true}){
                CoverPalette previous=null;
                for(int level=0;level<3;level++){
                    CoverPalette p=new CoverPalette(art,night,level);
                    if(previous!=null&&i==0)assert !Arrays.equals(previous.page,p.page);
                    previous=p;
                    for(int[] plane:new int[][]{p.page,p.header,{p.highlight,p.surface,p.background}}){
                        for(int bg:plane){
                            assert CoverPalette.contrast(bg,p.text)>=8;
                            for(int c:new int[]{p.translation,p.buttons,p.saved,p.learned})assert CoverPalette.contrast(bg,c)>=4.6;
                            checks+=5;
                        }
                    }
                }
            }
        }
        System.out.println("Image matching, cover regions and "+checks+" contrast checks passed");
    }
}
