package org.lingua.reader;

public class StarlightTest {
    static Starlight sky(int motion,int level,int twinkle,float focus){
        Starlight s=new Starlight(53277,motion);
        s.layout(360,750);s.viewport(24,720);
        s.twinkle(twinkle);s.settle(level,focus);
        return s;
    }
    public static void main(String[] args){
        Starlight plain=sky(13,45,0,.94f),s=sky(13,45,65,.94f),bright=sky(13,45,100,.94f);
        Starlight another=sky(91,45,65,.94f);
        assert s.size()>100&&s.size()<200&&plain.delay()==0;
        assert sky(13,1,65,.94f).size()<s.size()&&sky(13,100,65,.94f).size()>s.size();
        int changes=0,distinct=0,quiet=0,longest=0;
        float maxLoss=0;
        for(int frame=0;frame<1600;frame++){
            float dt=.125f;
            s.step(dt);bright.step(dt);another.step(dt);
            int fading=0;
            for(int i=0;i<s.size();i++){
                Starlight.Point a=s.point(i),b=plain.point(i),c=bright.point(i),d=another.point(i);
                assert a.x==b.x&&a.y==b.y&&a.x==d.x&&a.y==d.y;
                assert a.alpha>=0&&a.alpha<=b.alpha&&c.alpha<=a.alpha;
                assert a.radius>0&&a.radius<=b.radius&&c.radius<=a.radius;
                if(a.alpha!=d.alpha)distinct++;
                if(a.alpha<b.alpha-.001f){
                    assert a.radius<b.radius;
                    fading++;changes++;
                    maxLoss=Math.max(maxLoss,b.alpha-a.alpha);
                }
                if(a.gap<=1)assert a.alpha==0;
            }
            assert fading<10;
            if(fading==0)longest=Math.max(longest,++quiet);else quiet=0;
            if(frame==40)assert changes>0;
        }
        assert longest>75&&distinct>60&&maxLoss>.15f;
        s.twinkle(0);s.settle(45,.94f);assert s.delay()==0;
        for(int i=0;i<s.size();i++)assert s.point(i).alpha==plain.point(i).alpha;
        // A scrolling surface occludes stars, but cannot carry them with it.
        s.layout(360,750);s.viewport(24,720);
        s.area(16,60,170,410,17,Atmosphere.BOOK);
        s.area(185,80,330,138,18,Atmosphere.TEXT);
        s.disturb(0,24,360,720,-217,false);
        s.settle(45,.94f);
        int protectedCount=0;
        for(int i=0;i<s.size();i++){
            Starlight.Point a=s.point(i),b=plain.point(i);
            assert a.x==b.x&&a.y==b.y;
            if(a.gap<=0){protectedCount++;assert a.alpha==0;}
            else if(a.alpha>0)assert a.radius<a.gap;
        }
        assert protectedCount>12;
        s.layout(360,750);s.area(0,0,360,750,12,Atmosphere.BLOCK);
        s.twinkle(65);s.settle(45,.94f);
        for(int i=0;i<120;i++)s.step(.12f);
        for(int i=0;i<s.size();i++)assert s.point(i).alpha==0;
        Starlight reader=sky(11,45,65,.25f);
        for(int i=0;i<260;i++)reader.step(.1f);
        assert reader.delay()==0;
        reader.disturb(0,24,360,720,12,false);assert reader.delay()>0;
        reader.settle(45,.04f);assert reader.delay()==0;
        reader.settle(0,.94f);assert reader.size()==0&&reader.delay()==0;
        System.out.println("Starlight fixed positions, fades, quiet intervals, occlusion, level and reading passed");
    }
}
