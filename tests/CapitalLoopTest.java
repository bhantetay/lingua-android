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
                a.layout(147,138);
                a.area(67,55,81,72,33,CAPITAL_O);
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
        System.out.println("Capital O turns, departure, cooldown, scrolling and quiet reading passed");
    }
}
