package org.lingua.reader;

/** A self-contained rehearsal. Only the screen and sample index can leave it. */
final class ReadingTour {
    static final String KEY="tour:reading1";
    static final int CLOSED=-1;
    static final int LANGUAGE=0,PASTE=1,WORD=2,SAVE=3,COPY=4,REPLY=5,REVIEW=6,CARD=7,ANSWER=8,END=9;
    private static final int[] CHAPTER={1,2,3,3,4,4,4,5,5,6};
    static final class Passage {
        final String language,thai,sentence,word,meaning;
        Passage(String language,String thai,String sentence,String word,String meaning){
            this.language=language;this.thai=thai;this.sentence=sentence;this.word=word;this.meaning=meaning;
        }
    }
    static final Passage[] SAMPLES={
        new Passage("Thai","ไทย","คืนนี้พระจันทร์สว่าง","พระจันทร์","moon"),
        new Passage("French","ฝรั่งเศส","La lune brille ce soir.","lune","moon"),
        new Passage("Sinhala","สิงหล","හඳ පායයි.","හඳ","moon"),
        new Passage("Pāli","บาลี","Cando bhāsati.","Cando","moon")
    };
    private int step,language;
    static boolean valid(int code){
        return code>=0&&code<CHAPTER.length*SAMPLES.length;
    }
    static int launch(boolean launcher,boolean fresh,int progress){
        if(!launcher)return CLOSED;
        if(valid(progress))return progress;
        return fresh&&progress==Integer.MIN_VALUE?0:CLOSED;
    }
    ReadingTour(int code){
        if(valid(code)){step=code%CHAPTER.length;language=code/CHAPTER.length;}
    }
    int page(){return step;}
    int chapter(){return CHAPTER[step];}
    int progress(){return language*CHAPTER.length+step;}
    Passage passage(){return SAMPLES[language];}
    void choose(int sample){
        if(step==LANGUAGE&&sample>=0&&sample<SAMPLES.length)language=sample;
    }
    boolean next(){
        if(step==END)return false;
        step++;return true;
    }
    boolean back(){
        if(step==LANGUAGE)return false;
        step--;return true;
    }
}
