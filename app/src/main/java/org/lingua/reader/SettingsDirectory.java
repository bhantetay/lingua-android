package org.lingua.reader;

import java.text.Normalizer;
import java.util.*;
import java.util.function.Function;

/** Routes use stable page numbers and untranslated labels. No private values are indexed. */
final class SettingsDirectory {
    static final int ATMOSPHERE=1,READING=2,AUDIO=3,TRANSLATION=4,PANEL=5,ACTIONS=6,
        ABOUT=7,LANGUAGES=8,LEARNING=9,RESEARCH=10,STORAGE=11,TIMER=12;
    static final int[] HOME={LANGUAGES,ATMOSPHERE,READING,AUDIO,TRANSLATION,LEARNING,TIMER,RESEARCH,STORAGE,ABOUT};
    static final String[] TITLES={"Settings","Atmosphere","Reading","Audio","Translation","Word lookup","AI actions",
        "About & updates","Languages","Learning","Research & sync","Storage & backup","Study timer"};
    static final String[] ICONS={"settings","sliders-horizontal","book","headphones","languages","search","pencil",
        "info","book-marked","list-checks","notebook-pen","hard-drive","clock"};
    static boolean hasAlphabet(String language){return "th".equals(language)||"si".equals(language)||"pi".equals(language);}
    static int parent(int page){return page==PANEL||page==ACTIONS?TRANSLATION:0;}
    static final class Item {
        final int page;
        final String label,name,terms,section;
        Item(int page,String label,String aliases,Function<String,String> display){
            this.page=page;this.label=label;
            name=fold(display.apply(label));
            terms=name+" "+fold(label+" "+aliases);
            section=fold(display.apply(TITLES[page])+" "+TITLES[page]);
        }
    }
    private final List<Item> items=new ArrayList<>();
    private final Function<String,String> display;
    private void add(int page,String label,String aliases){items.add(new Item(page,label,aliases,display));}
    private void rows(int page,String... labels){for(String label:labels)add(page,label,"");}
    SettingsDirectory(Function<String,String> display,String language,boolean gemini,boolean setup,boolean legacyToken){
        this.display=display;
        boolean thai=language.equals("th");
        add(LANGUAGES,"Download dictionaries","offline installed import packs pali sinhala thai");
        add(LANGUAGES,"Personal dictionary","language pair switch add");
        rows(LANGUAGES,"Translation language","Interface language");
        if(thai)rows(LANGUAGES,"Region","Server");
        add(ATMOSPHERE,"Atmosphere","appearance follow between tabs catch up wings show wings แสดงปีก บินตามเมื่อเปลี่ยนแท็บ fireflies galaxy stars starlight moonlight breeze follow lunar phases full moon แสงจันทร์ สายลม ข้างขึ้นข้างแรม the old library lamplight oil lamps lamp brightness ตะเกียงน้ำมัน ความสว่างของตะเกียง sunlight sunbeam dust intensity parchment ห้องสมุดเก่า แสงโคมไฟ ละอองฝุ่น แสงดาว night sky meteor twinkle intensity ระยิบระยับ keep library intensity show in open books use library intensity in read แสดงเมื่อเปิดหนังสือ ใช้ความเข้มเท่าคลังหนังสือในแท็บอ่าน match text to atmosphere reading colours ปรับสีข้อความตามบรรยากาศ book styles ใช้ความเข้มเท่ากับคลังหนังสือ กาแล็กซี ดวงดาว stillness ambient intensity library while reading colour color amber classic green natural mix หิ่งห้อย ความเข้ม ขณะอ่าน สีเขียว");
        add(READING,"Reader appearance","typography fonts text size colours colors margins line spacing background cover");
        add(ATMOSPHERE,"Motion preview","animations");
        add(READING,"Reading mode","scrolling page by page");
        rows(READING,"Open last book on launch","Auto bookmark","Scroll with volume keys","Hide margin menus",
            "Paragraph dividers","Saved meanings in text","Bionic reading");
        if(thai){
            add(READING,"Word spacing","thai spaces boundaries separators bars");
            rows(READING,"Use dictionary suggestions","Romanisation","Reading line","Pronunciation dictionary");
        }
        add(READING,"Keep original paragraphs","original paragraph division line breaks import");
        add(AUDIO,"Choose voice","voices male female speech language");
        add(AUDIO,"Speech engine","synthesis application tts voices");
        add(AUDIO,"Pronunciation speed","word voice");
        rows(AUDIO,"System settings","Reading speed","Volume","Sequence, pauses & repeat",
            "Sleep timer","Paragraph pronunciation","Translation pronunciation","Auto-pronunciation");
        if(thai)rows(AUDIO,"Tone Flow speed","Tone Flow mode");
        add(TRANSLATION,"Translation accounts & keys","gemini api provider openrouter profiles own api keys");
        rows(TRANSLATION,"Translation speed","Free models only","Gemini on tap","Word lookup","AI actions",
            "Translation instead of original","Paragraph action","Paragraph service",
            "Automatic action","Automatic service","Request limits","Translator action","Translator service","Compare providers");
        add(TRANSLATION,"Show available translations","automatic translation parallel");
        if(gemini){
            if(setup)rows(TRANSLATION,"Set up Gemini");
            add(TRANSLATION,"Open Dictionary first","word action service");
        }else rows(TRANSLATION,"Word action","Word service");
        rows(PANEL,"Panel height","Show saved meanings first","Show AI shortcut");
        rows(ACTIONS,"Create action","Edit custom actions","Meaning review model");
        add(TIMER,"Study timer","countdown stopwatch duration keep running in background chime volume sound play in silent mode vibrate bicycle cameo");
        add(LEARNING,"Card style","practice flashcards listen first picture first");
        add(LEARNING,"Review batch size","schedule daily spaced repetition flashcards");
        add(LEARNING,"Suggest words to save","dictionary recommendations taps");
        rows(LEARNING,"Example readings","Learning progress");
        if(language.equals("pi"))add(LEARNING,"Script","alphabet pali");
        if(hasAlphabet(language))add(LEARNING,"Letter order","alphabet shuffle");
        add(RESEARCH,"Dictionary sync","google sheets spreadsheet automatic receive changes");
        add(RESEARCH,"Research prompts","chatgpt instructions standard");
        add(RESEARCH,"Scheduled AI research","background external assistant automation tinkerer recurring dot chatgpt tasks schedule spreadsheet");
        rows(RESEARCH,"Compare with dictionary","Results delivery");
        add(STORAGE,"Create backup","export library zip");
        add(STORAGE,"Import backup","restore merge recovery");
        add(STORAGE,"Manage storage","cache delete unnecessary files");
        rows(STORAGE,"Vocabulary import & export","Reset settings");
        add(STORAGE,"Text encoding","advanced utf txt import");
        add(ABOUT,"Check for updates","version github");
        rows(ABOUT,"Automatic update checks","Download updates automatically","Update notifications","What’s new",
            "Release page","Privacy policy","Usage analytics","Crash reports","Local diagnostics","Typography & icon credits");
        add(ABOUT,"Interactive tutorial","tutorial guide getting started walkthrough onboarding replay");
        add(ABOUT,"Help","getting started");
        if(legacyToken)rows(ABOUT,"Remove old update token");
    }
    private static String fold(String s){
        return Normalizer.normalize(s,Normalizer.Form.NFC).toLowerCase(Locale.ROOT)
            .replaceAll("[^\\p{L}\\p{M}\\p{N}]+"," ").trim();
    }
    List<Item> find(String text){
        String query=fold(text);
        List<Item> matches=new ArrayList<>();
        if(query.isEmpty())return matches;
        String[] words=query.split(" ");
        List<Item> category=new ArrayList<>();
        for(Item item:items){
            boolean all=true,direct=true;
            for(String word:words)if(!item.terms.contains(word)){
                direct=false;
                if(!item.section.contains(word)){all=false;break;}
            }
            if(all)(direct?matches:category).add(item);
        }
        if(matches.isEmpty())return category;
        matches.sort(Comparator.comparingInt(i->i.name.equals(query)?0:i.name.startsWith(query)?1:i.name.contains(query)?2:3));
        return matches;
    }
}
