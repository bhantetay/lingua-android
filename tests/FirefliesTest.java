package org.lingua.reader;

public class FirefliesTest {
    private static void layout(Fireflies s,String id,int top,int intensity,boolean fast){
        s.layout(360,540);
        s.area(20,top,172,top+216,id);
        s.area(124,top,172,top+48,null);
        s.area(20,top+222,172,top+296,null);
        s.settle(intensity,fast);
    }
    public static void main(String[] args){
        Fireflies s=new Fireflies(712);
        layout(s,"one",30,45,false);
        assert s.size()==5;
        Fireflies.Fly resting=s.get(0);
        assert "one".equals(resting.perch)&&resting.y==28&&!resting.flying();
        layout(s,"one",26,45,false);
        assert resting.y==24;
        layout(s,"another",26,45,false);
        assert resting.perch==null&&resting.flying()&&resting.y==24;
        assert s.clearance(50,35,true)<0&&s.clearance(50,35,false)>0;
        assert s.clearance(160,50,false)<0&&s.clearance(32,256,false)<0;
        float x=resting.x,y=resting.y;
        s.step(120);
        assert Math.hypot(resting.x-x,resting.y-y)<3;
        s.settle(0,false);assert s.size()==0;
        s.settle(100,false);assert s.size()==8;
        layout(s,"another",10,100,true);
        assert s.get(0).perch==null;
        s.layout(20,20);s.settle(45,false);assert s.size()==0;
        s.layout(390,460);s.area(0,0,390,460,null);s.settle(100,false);assert s.size()==0;
        // A fling puts a stationary light farther from the sides than one normal flight.
        s.layout(360,540);s.settle(1,false);
        Fireflies.Fly hidden=s.get(0);hidden.x=180;hidden.y=255;hidden.wait=0;
        s.layout(360,540);s.area(60,80,300,430,"wide");s.settle(1,true);
        for(int i=0;i<60;i++)s.step(.04f);
        assert hidden.flying()&&s.clearance(hidden.toX,hidden.toY,true)>0;
        for(long seed=1;seed<=10;seed++){
            Fireflies a=new Fireflies(seed),b=new Fireflies(seed);
            layout(a,"one",34,45,false);layout(b,"one",34,45,false);
            int flights=0,perches=0;
            for(int i=0;i<3600;i++){
                a.step(1/30f);b.step(1/30f);
                for(int j=0;j<a.size();j++){
                    Fireflies.Fly f=a.get(j),t=b.get(j);
                    assert f.x==t.x&&f.y==t.y&&f.shine==t.shine;
                    assert Float.isFinite(f.x)&&Float.isFinite(f.y)&&f.shine>0;
                    if(f.flying())flights++;
                    else if(f.perch!=null){
                        perches++;
                        assert f.y==32&&f.x>20&&f.x<124;
                    }
                }
            }
            assert flights>0&&perches>0;
        }
        System.out.println("Firefly replay, perches, scroll, recycled books, safe space and intensity passed");
    }
}
