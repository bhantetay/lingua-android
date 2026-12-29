package org.lingua.reader;

import java.util.Random;

/** A clock for incidental movements. Ticks use foreground scene time only.
 * Each population keeps its own clock, independent of its ordinary motion. */
final class Encounter {
    // The description and the simulation must use the same distribution.
    // The first opportunity is conditional on a suitable, unobstructed shelf.
    enum Window {
        DUET(75,390),METEOR(45,140),PAIR(80,500),EDDY(60,240),
        OWL(90,3000){
            // Keep the distant sightings spread across the original 51½ minutes.
            // Only the early portion gets more weight.
            @Override int percent(int level){return 5;}
            @Override float waitTime(Random random){
                if(random.nextInt(100)<percent(100))return earliest+random.nextFloat()*(120-earliest);
                return 120+random.nextFloat()*(earliest+spread-120);
            }
        };
        final int earliest,spread;
        Window(int earliest,int spread){this.earliest=earliest;this.spread=spread;}
        float waitTime(Random random){return earliest+random.nextFloat()*spread;}
        float rate(int level){return this==METEOR?level/60f:1;}
        int percent(int level){
            float chance=(120*rate(level)-earliest)/spread;
            return Math.round(100*Atmosphere.clip(chance,0,1));
        }
    }
    private final Random random;
    private float remaining;
    private final float duration;
    float age=-1;

    Encounter(long seed,float duration,Window window){
        random=new Random(seed^0x654d347ac15L);
        this.duration=duration;
        remaining=window.waitTime(random);
    }
    int pick(int n){return random.nextInt(n);}
    boolean active(){return age>=0;}
    void cancel(){age=-1;}
    boolean starts(float dt,boolean eligible){
        if(!eligible){cancel();return false;}
        if(active()){
            age+=dt;
            if(age>=duration)cancel();
        }else if((remaining-=dt)<=0){
            remaining=240+random.nextFloat()*720;
            age=0;return true;
        }
        return false;
    }
    // One rounded rise and fall. Offset the reply without starting a loop.
    float pulse(float offset,float length){
        float t=(age-offset)/length;
        if(t<=0||t>=1)return 0;
        float q=4*t*(1-t);
        return q*q;
    }
}
