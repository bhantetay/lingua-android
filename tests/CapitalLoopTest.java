package org.lingua.reader;

import static org.lingua.reader.Fireflies.*;
import static java.lang.Math.*;

public class CapitalLoopTest {
    private static Fireflies setup(int kind,float focus){
        Fireflies f=new Fireflies(927);
        f.layout(147,138);
        f.area(67,58,81,75,33,kind);
        f.settle(72,focus);
        return f;
    }
    private static Fly orbit(Fireflies f){
        for(int j=0;j<f.size();j++)if(f.get(j).circling)return f.get(j);
        return null;
    }
    public static void main(String[] args){
        Fireflies a=setup(CAPITAL_O,1),plain=setup(TEXT,1),quiet=setup(CAPITAL_O,.25f);
        int starts=0;
        float prior=-300;
        for(int n=0;n<40000;n++){
            a.step(.04f);plain.step(.04f);quiet.step(.04f);
            assert orbit(plain)==null&&orbit(quiet)==null;
            Fly f=orbit(a);
            if(f==null)continue;
            float now=n*.04f;
            assert now-prior>100;prior=now;
            assert f.turns==2||f.turns==3;
            int passes=0;
            starts++;
            if(starts==3){
                float phase=f.elapsed,direction=f.direction,x=f.x,y=f.y;
                float priorOffset=0;
                for(float dy:new float[]{-3,-18,-46,15,36,4,0}){
                    a.disturb(0,0,147,138,dy-priorOffset,false);
                    a.layout(147,138);a.area(67,58+dy,81,75+dy,33,CAPITAL_O);
                    a.settle(72,1);
                    assert f.circling&&f.turns>0&&f.elapsed==phase&&f.direction==direction;
                    assert abs(f.y-(y+dy))<.001f&&abs(f.x-x)<.001f;
                    priorOffset=dy;
                }
                // A new binding at the same coordinates cannot inherit this orbit.
                a.layout(147,138);
                a.area(67,58,81,75,34,CAPITAL_O);
                a.settle(72,1);
                assert !f.circling&&f.turns==0;
                break;
            }
            int turns=f.turns;
            while(f.circling){
                double before=f.x;
                a.step(.04f);n++;
                if(f.y>75&&(before-74)*(f.x-74)<=0)passes++;
                assert hypot(f.x-74,f.y-66.5)>9;
                assert a.clearance(f.x,f.y)>2.2f:"Light hidden by the corners of its own letter";
            }
            assert passes==turns;
            assert f.flying()&&f.perch==0&&f.turns==0;
        }
        assert starts==3;
        int left=0,right=0;
        for(int seed=0;seed<28;seed++){
            Fireflies s=new Fireflies(seed);
            s.layout(180,144);
            s.area(57,64,70,80,2,CAPITAL_O);s.area(110,64,123,80,3,CAPITAL_O);
            s.settle(100,1);
            Fly f=null;
            for(int j=0;j<18000&&(f=orbit(s))==null;j++)s.step(.05f);
            assert f!=null;
            if(f.perch==2)left++;else if(f.perch==3)right++;
            s.layout(180,144);
            if(seed%2==0){
                s.area(57,64,70,80,2,CAPITAL_O);s.area(110,64,123,80,3,CAPITAL_O);
                s.panel(59,17);
            }
            s.settle(100,1);
            assert !f.circling&&f.turns==0;
        }
        assert left>4&&right>4;
        System.out.println("Capital O scroll, exit, panel, rebind and choices passed ("+left+" left, "+right+" right)");
    }
}
