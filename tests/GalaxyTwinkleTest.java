package org.lingua.reader;

public class GalaxyTwinkleTest {
    private static Galaxy shelf(int seed,int value,int height){
        Galaxy g=new Galaxy(seed,seed+42);
        g.layout(360,height);
        if(height>300){
            for(int y=95;y<height;y+=235){
                g.area(18,y,166,y+190,1,Atmosphere.BOOK);
                g.area(195,y,340,y+190,2,Atmosphere.BOOK);
            }
        }else g.area(54,33,290,119,1,Atmosphere.BLOCK);
        g.twinkle(value);
        g.settle(45,.94f);
        return g;
    }
    private static int glints(Galaxy g){
        int n=0;
        for(int i=0;i<g.size();i++){
            Galaxy.Star s=g.star(i);
            assert s.shine>=0&&s.shine<=1;
            if(s.gap<2)assert s.shine==0;
            if(s.glint>.24f){assert s.gap>=3;n++;}
        }
        return n;
    }
    public static void main(String[] args){
        int early=0,preview=0;
        for(int seed=0;seed<32;seed++){
            Galaxy a=shelf(seed,60,756),b=shelf(seed,100,756),c=shelf(seed,0,756),small=shelf(seed,60,152);
            int seen=0,sample=0;
            float normal=0,high=0;
            for(int frame=0;frame<50;frame++){
                a.step(.1f);b.step(.1f);c.step(.1f);small.step(.1f);
                seen+=glints(a);sample+=glints(small);
                assert glints(c)==0;
                for(int j=0;j<a.size();j++){
                    Galaxy.Star s=a.star(j),bright=b.star(j),steady=c.star(j);
                    assert s.x==steady.x&&s.y==steady.y&&s.x==bright.x&&s.y==bright.y;
                    normal+=s.glint;high+=bright.glint;
                    assert steady.glint==0&&steady.breath==1;
                    if(steady.gap>=6)assert Math.abs(steady.shine-(.48+.58*.45)*(.34+.66*.94)*s.light)<.00001;
                }
            }
            if(seen>0)early++;
            if(sample>0)preview++;
            assert normal>0&&high>normal*1.5f;
        }
        assert early==32&&preview>=30;
        Galaxy g=shelf(57,100,756);
        int lulls=0,bursts=0,rare=0;
        for(int i=0;i<2400;i++){
            g.step(.1f);
            int n=glints(g);
            if(n==0)lulls++;
            if(n>=2)bursts++;
            for(int j=0;j<g.size();j++)if(g.star(j).glint>1.2f)rare++;
        }
        assert lulls>80&&bursts>80&&rare>0&&rare<100;
        g.sheltered=true;
        g.meteorIn=0;
        g.settle(45,.94f);
        for(int i=0;i<1600;i++){
            g.step(.1f);assert g.meteorAge<0;
            for(int j=0;j<g.size();j++)assert g.star(j).glint<1.2f;
        }
        g.twinkle(0);g.settle(45,.94f);
        for(int j=0;j<g.size();j++)assert g.star(j).glint==0;
        System.out.println("First five seconds, shelf "+early+"/32, preview "+preview+"/32. Pauses, glints, reading and independent intensity passed");
    }
}
