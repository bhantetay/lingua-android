package org.lingua.reader;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.util.*;
import static java.lang.Math.*;

/** A window facing the sun's path. Coordinates are public time-zone reference
 * points, never the reader's location. NOAA fractional-year approximation:
 * https://gml.noaa.gov/grad/solcalc/solareqns.PDF */
final class LibrarySun {
    static final class Point {
        final double latitude,longitude;
        Point(double lat,double lon){latitude=lat;longitude=lon;}
    }
    static Map<String,Point> zones(InputStream input)throws IOException{
        Map<String,Point> table=new HashMap<>();
        try(BufferedReader rows=new BufferedReader(new InputStreamReader(input,StandardCharsets.US_ASCII))){
            for(String line;(line=rows.readLine())!=null;){
                if(line.startsWith("#"))continue;
                String[] parts=line.split(" ");
                table.put(parts[0],new Point(Double.parseDouble(parts[1]),Double.parseDouble(parts[2])));
            }
        }
        return table;
    }

    float day,warmth,source,slope;
    LibrarySun(){}
    void blend(LibrarySun a,LibrarySun b,float t){
        day=a.day+(b.day-a.day)*t;
        warmth=a.warmth+(b.warmth-a.warmth)*t;
        source=a.source+(b.source-a.source)*t;
        slope=a.slope+(b.slope-a.slope)*t;
    }
    float distance(LibrarySun next){
        return max(abs(next.day-day),max(day,next.day)*max(abs(warmth-next.warmth),
            max(abs(source-next.source),abs(slope-next.slope))));
    }
    LibrarySun(ZonedDateTime now,Point point){
        double offset=now.getOffset().getTotalSeconds()/60.0;
        // Fixed offsets have no latitude. Use an equatorial day on their meridian.
        double lat=point==null?0:toRadians(point.latitude);
        double lon=point==null?offset/4:point.longitude;
        double minute=now.toLocalTime().toSecondOfDay()/60.0;
        double year=2*PI*(now.getDayOfYear()-1+minute/1440-.5)/now.toLocalDate().lengthOfYear();
        double correction=229.18*(.000075+.001868*cos(year)-.032077*sin(year)
                -.014615*cos(2*year)-.040849*sin(2*year));
        double decl=.006918-.399912*cos(year)+.070257*sin(year)-.006758*cos(2*year)
                +.000907*sin(2*year)-.002697*cos(3*year)+.00148*sin(3*year);
        double angle=toRadians((minute+correction+4*lon-offset)/4-180);
        double altitude=sin(lat)*sin(decl)+cos(lat)*cos(decl)*cos(angle);
        double west=sin(angle)*cos(decl);
        // Direct sunlight begins above the horizon. Keep the lamps through twilight.
        day=(float)ValleyLight.rise(0,.16,altitude);
        warmth=(float)ValleyLight.rise(.68,.04,altitude);
        source=.5f+.57f*(float)west;
        slope=-(float)(west*(1.13-.61*max(0,altitude)));
    }
    float light(float u,float v){
        return day*beam(u-source-slope*v,v)+(1-day)*Lamplight.light(u,v);
    }
    // Bands of light separated by window bars, softening toward the floor.
    static float beam(float distance,float v){
        float t=distance/(.30f+.17f*v);
        // A broad penumbra and three panes. Keep the mask transparent at its edges.
        float rays=.32f*Lamplight.soft(t*.72f)+.62f*Lamplight.soft((t+.17f)*1.98f)
            +.46f*Lamplight.soft((t-.47f)*3.1f)+.30f*Lamplight.soft((t+.72f)*4.3f);
        return rays*Lamplight.soft((v-.09f)*.71f);
    }
}
