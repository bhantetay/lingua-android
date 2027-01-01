package org.lingua.reader;

import static java.lang.Math.*;

/** Geocentric phase for an instant. North up, waxing illuminated on the right.
 * Short periodic series in the lunar arguments (Meeus, Astronomical Algorithms,
 * chapters 25 and 47). A visual estimate, not a rise/set or eclipse prediction. */
final class LunarPhase {
    static final LunarPhase FULL=new LunarPhase(PI,1);
    static LunarPhase waning(double fraction){return new LunarPhase(2*PI-acos(1-2*fraction),fraction);}
    final double angle,lit;
    private LunarPhase(double angle,double lit){this.angle=angle;this.lit=lit;}
    private static double rad(double degrees){return toRadians(degrees%360);}
    static LunarPhase at(long millis){
        double t=(millis/86400000.0-10957.5+69.0/86400)/36525;
        double d=rad(297.85019+445267.111404*t-.001882*t*t);
        double m=rad(357.52911+35999.05029*t-.000154*t*t);
        double p=rad(134.96340+477198.867506*t+.008741*t*t);
        double f=rad(93.27210+483202.017523*t-.003654*t*t);
        double sun=(1.91460-.00482*t)*sin(m)+.01999*sin(2*m)+.00029*sin(3*m);
        double moon=6.28877*sin(p)+1.27403*sin(2*d-p)+.65831*sin(2*d)+.21362*sin(2*p)
            -.18512*sin(m)-.11433*sin(2*f)+.05879*sin(2*d-2*p)+.05707*sin(2*d-m-p)
            +.05332*sin(2*d+p)+.04576*sin(2*d-m)-.04092*sin(m-p)-.03472*sin(d)
            -.03038*sin(m+p)+.01533*sin(2*d-2*f)-.01253*sin(p+2*f)+.01098*sin(p-2*f)
            +.01068*sin(4*d-p)+.01003*sin(3*p)+.00855*sin(4*d-2*p)-.00789*sin(2*d+m-p)
            -.00677*sin(2*d+m)-.00516*sin(d-p)+.00499*sin(d+m)+.00404*sin(2*d-m+p);
        double angle=(d+rad(moon-sun)+4*PI)%(2*PI);
        double latitude=rad(5.128*sin(f)+.281*sin(p+f)+.278*sin(p-f)+.173*sin(2*d-f));
        // Illumination also depends on latitude and the finite Sun distance.
        double cosElongation=cos(angle)*cos(latitude);
        double ratio=(385001-20905*cos(p)-3699*cos(2*d-p)-2956*cos(2*d))/(149598000*(1-.0167*cos(m)));
        double phaseCos=(ratio-cosElongation)/sqrt(1+ratio*ratio-2*ratio*cosElongation);
        return new LunarPhase(angle,(1+phaseCos)*.5);
    }
    String name(){
        double degrees=toDegrees(angle);
        if(degrees<6||degrees>=354)return "New moon";
        if(degrees<84)return "Waxing crescent";
        if(degrees<96)return "First quarter";
        if(degrees<174)return "Waxing gibbous";
        if(degrees<186)return "Full moon";
        if(degrees<264)return "Waning gibbous";
        if(degrees<276)return "Last quarter";
        return "Waning crescent";
    }
}
