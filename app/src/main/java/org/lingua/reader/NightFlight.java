package org.lingua.reader;

import java.util.Random;
import static java.lang.Math.*;

/** A rare crossing high above the far bank. Time counts only on open, moving skies. */
final class NightFlight {
    private final Random random;
    private double wait,elapsed,duration;
    private float start,end,bend,beats,glide;
    boolean flying;
    float direction,x,y,wing,bank,opacity;
    NightFlight(long seed){
        random=new Random(seed);
        wait=Encounter.Window.OWL.waitTime(random);
    }
    void step(float seconds){
        if(!flying){
            wait-=seconds;
            if(wait>0)return;
            begin();
        }
        elapsed+=seconds;
        if(elapsed>=duration){
            flying=false;opacity=0;
            wait=900+random.nextDouble()*2700;
            return;
        }
        double u=elapsed/duration;
        double lift=sin(PI*u);
        // Two short bursts of wing beats with a long, slightly banking glide.
        double flaps=1-ValleyLight.rise(.12,.28,u)+ValleyLight.rise(.70,.80,u)*(1-ValleyLight.rise(.87,.98,u));
        double beat=elapsed*beats*2*PI;
        wing=(float)(.17+.07*cos(5*u)+flaps*(.64*sin(beat)+.11*sin(beat*2)));
        bank=(float)(.12*sin(PI*2*u)+.07*glide*lift);
        x=(float)(.5+direction*(u-.5)*1.16);
        y=(float)(start+(end-start)*u+bend*lift+.004*flaps*cos(beat));
        opacity=(float)(ValleyLight.rise(.04,.17,u)*(1-ValleyLight.rise(.83,.97,u)));
    }
    private void begin(){
        flying=true;elapsed=0;duration=10+random.nextDouble()*5;
        direction=random.nextBoolean()?1:-1;
        start=.29f+random.nextFloat()*.115f;end=.27f+random.nextFloat()*.14f;
        bend=random.nextFloat()*.09f-.05f;
        beats=1.45f+random.nextFloat()*.54f;glide=random.nextFloat()*2-1;
    }
}
