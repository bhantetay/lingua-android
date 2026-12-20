package org.lingua.reader;

import java.util.*;

/** Offsets belong to the exact utterance. Curves are teaching contours, never measured pitch. */
final class ToneFlow {
    static final String[] NAMES={"Mid","Low","Falling","High","Rising"};
    static final class Word {
        final int start,end;
        final String text,reading;
        final int[] tones;
        Word(String text,int start,int end,ThaiReading.Reading ref){
            this.text=text;this.start=start;this.end=end;
            reading=ref==null?"":LearnerReading.display(text,ref.roman).replace(" · ","-");
            String[] names=ref==null?new String[]{""}:ref.tones.split(" · ");
            tones=new int[names.length];
            for(int i=0;i<tones.length;i++)tones[i]=Arrays.asList(ThaiReading.TONES).indexOf(names[i]);
        }
    }
    final List<Word> words=new ArrayList<>();
    final int length;
    ToneFlow(String text,List<int[]> ranges,java.util.function.Function<String,ThaiReading.Reading> lookup){
        this(text,ranges,lookup,(word,start)->lookup.apply(word));
    }
    ToneFlow(String text,List<int[]> ranges,java.util.function.Function<String,ThaiReading.Reading> lookup,
             java.util.function.BiFunction<String,Integer,ThaiReading.Reading> contextual){
        length=text.length();
        for(int[] r:ranges){
            String token=text.substring(r[0],r[1]);
            if(!token.codePoints().anyMatch(Character::isLetterOrDigit))continue;
            ThaiReading.Reading ref=contextual.apply(token,r[0]);
            if(ref==null&&token.endsWith("ๆ")){
                String base=token.substring(0,token.length()-1).trim();
                if(base.isEmpty()&&!words.isEmpty())ref=lookup.apply(words.get(words.size()-1).text);
                else if(!base.isEmpty()){
                    ThaiReading.Reading part=lookup.apply(base);
                    if(part!=null)ref=new ThaiReading.Reading(part.roman.isEmpty()?"":part.roman+" "+part.roman,
                            part.tones+" · "+part.tones,"","");
                }
            }
            words.add(new Word(token,r[0],r[1],ref));
        }
    }
    // Keep the reader's compound intact unless every component has a single known reading.
    // Splitting for playback never changes saved boundaries or the text passed to speech.
    static List<int[]> components(String text,List<int[]> ranges,List<Integer> boundaries,
            java.util.function.Predicate<String> unknown,java.util.function.Predicate<String> known){
        List<int[]> out=new ArrayList<>();
        for(int[] range:ranges){
            int a=Collections.binarySearch(boundaries,range[0]),b=Collections.binarySearch(boundaries,range[1]);
            if(a>=0&&b>a+1&&unknown.test(text.substring(range[0],range[1]))){
                int j=a;
                while(j<b&&known.test(text.substring(boundaries.get(j),boundaries.get(j+1))))j++;
                if(j==b){
                    for(int k=a;k<b;k++)out.add(new int[]{boundaries.get(k),boundaries.get(k+1)});
                    continue;
                }
            }
            out.add(range);
        }
        return out;
    }
    // Keep navigation at sentence granularity. Only the synthesis queue sees these cuts.
    int chunkEnd(int start,float rate,boolean firstChunk){
        int target=Math.max(24,Math.round((firstChunk?55:118)*rate));
        if(length-start<=target*1.3)return length;
        int cut=length;
        for(Word w:words){
            if(w.start<=start)continue;
            if(w.start>start+target&&cut!=length)break;
            cut=w.start;
            if(cut>=start+target)break;
        }
        return cut;
    }
    // Estimated time is used only between speech-engine boundaries or without callbacks.
    private long anchor;
    private int first,limit;
    private float speed;
    boolean timed;
    void begin(long now,float rate,int offset){
        begin(now,rate,offset,length);
    }
    void begin(long now,float rate,int offset,int end){
        timed=false;anchor=now;first=0;limit=words.size();speed=rate;
        while(limit>0&&words.get(limit-1).start>=end)limit--;
        while(first+1<limit&&words.get(first).end<=offset)first++;
    }
    void range(long now,int start,int end){
        if(start<0||end<=start||end>length)return;
        int a=first;
        while(a<words.size()&&words.get(a).end<=start)a++;
        if(a==words.size()||words.get(a).start>=end)return;
        int b=a+1;
        while(b<words.size()&&words.get(b).start<end)b++;
        if(timed&&first==a&&limit==b)return;
        first=a;limit=b;anchor=now;timed=true;
    }
    float position(long now){
        if(limit==0)return 0;
        float elapsed=Math.max(0,now-anchor)*speed;
        for(int i=first;i<limit;i++){
            Word w=words.get(i);
            float duration=w.tones[0]<0?Math.min(660,165+36*w.text.length()):250*w.tones.length;
            if(elapsed<duration)return i+elapsed/duration;
            elapsed-=duration;
        }
        return limit-.001f;
    }
    // Smooth the gaps between word callbacks without delaying the reader's text highlight.
    static float follow(float from,float to,long millis){
        if(to<=from)return from;
        float interval=Math.min(34,Math.max(0,millis));
        return from+(to-from)*(1-(float)Math.exp(-interval/42f));
    }
    // Use the same continuous curve for the line and marker, including across unequal widths.
    static float contour(int before,int tone,int after,float t){
        final float margin=.17f;
        if(t<margin&&before!=-2)return join(before,tone,.5f+.5f*t/margin);
        if(t>1-margin&&after!=-2)return join(tone,after,.5f+.5f*(t-1)/margin);
        float start=before==-2?0:margin,end=after==-2?1:1-margin;
        float u=(t-start)/(end-start);
        return height(tone,u*u*(3-2*u));
    }
    private static float join(int left,int right,float t){
        float a=height(left,1),b=height(right,0);
        return a+(b-a)*t*t*(3-2*t);
    }
    static float height(int tone,float t){
        switch(tone){
            case 1:return .41f-.31f*t;
            case 2:return .8f+.32f*t-1.04f*t*t;
            case 3:return .56f+.37f*t*t;
            case 4:return .12f+1.55f*(t-.31f)*(t-.31f);
            default:return .5f;
        }
    }
}
