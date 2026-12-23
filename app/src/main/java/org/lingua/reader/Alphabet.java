package org.lingua.reader;

import java.util.*;

/** Local script lessons. The unit is a written form, which may span several code points. */
final class Alphabet {
    static final String[] SCRIPTS={"Roman","Sinhala","Thai","Devanagari"};
    static final class Card {
        final String group,glyph,answer,note,voice,example;
        String letterName="",nameVoice="",syllable="";
        int tone=-1;
        Card(String group,String glyph,String answer,String note,String voice,String example){
            this.group=group;this.glyph=glyph;this.answer=answer;this.note=note;this.voice=voice;this.example=example;
        }
        String id(){return group+"/"+glyph;}
        boolean audible(){return !voice.isEmpty();}
    }
    final LinkedHashMap<String,List<Card>> groups=new LinkedHashMap<>();
    final String code;
    String group;
    Alphabet(String language,int script){
        code=language;
        if(language.equals("th"))thai();
        if(language.equals("si"))sinhala();
        if(language.equals("pi"))pali(script);
    }
    Card add(String g,String r,String note,String voice,String example){
        Card c=new Card(group,g,r,note,voice,example);
        groups.computeIfAbsent(group,k->new ArrayList<>()).add(c);return c;
    }
    private void series(String name,String forms,String answers,String note){
        group=name;
        String[] gs=forms.split(" "),rs=answers.split(" ");
        if(gs.length!=rs.length)throw new IllegalStateException(name);
        for(int i=0;i<gs.length;i++)add(gs[i],rs[i],note,gs[i],"");
    }
    /** A consonant's initial sound is the recall target. The traditional name is a separate recording prompt. */
    static String cue(String sound){
        switch(sound){
            case "g":return "Like the k in sky, with no puff of air.";
            case "kh":return "Like the k in key, with a puff of air.";
            case "ng":return "Start with the sound at the end of sing.";
            case "j":return "Like the start of jam, without voicing.";
            case "ch":return "Like the ch in chair.";
            case "dt":return "Like the t in stay, with no puff of air.";
            case "th":return "Like the t in tea, with a puff of air.";
            case "bp":return "Like the p in spin, with no puff of air.";
            case "ph":return "Like the p in pin, with a puff of air.";
            case "r":return "A light tap or roll of the tongue.";
            case "Vowel carrier":return "Begins a vowel with a brief catch in the throat.";
            default:return "Like the first sound in "+new String[]{"sun","yes","day","no","bat","fun","moon","leaf","we","hat"}["sydnbfmlwh".indexOf(sound)]+".";
        }
    }
    private void thai(){
        group="Consonants";
        String letters="กขฃคฅฆงจฉชซฌญฎฏฐฑฒณดตถทธนบปผฝพฟภมยรลวศษสหฬอฮ";
        String[] names=("ไก่ ไข่ ขวด ควาย คน ระฆัง งู จาน ฉิ่ง ช้าง โซ่ เฌอ หญิง ชฎา ปฏัก ฐาน มณโฑ ผู้เฒ่า เณร เด็ก เต่า ถุง ทหาร ธง หนู ใบไม้ ปลา ผึ้ง ฝา พาน ฟัน สำเภา ม้า ยักษ์ เรือ ลิง แหวน ศาลา ฤๅษี เสือ หีบ จุฬา อ่าง นกฮูก").split(" ");
        String[] sounds=("g k k k k k ng j ch ch s ch y d dt th th th n d dt th th th n b bp ph f ph f ph m y r l w s s s h l aw h").split(" ");
        String[] reads=("gài khài khùat khwaai khon rá-khang nguu jaan chìng cháang sôo choe yǐng chá-daa bpà-dtàk thǎan mon-thoo phûu-thâo neen dèk dtào thǔng thá-hǎan thong nǔu bai-máai bplaa phûeng fǎa phaan fan sǎm-phao máa yák ruea ling wǎaen sǎa-laa rue-sǐi sǔea hìip jù-laa àang nók-hûuk").split(" ");
        String[] en="chicken egg bottle buffalo person bell snake plate cymbals elephant chain tree woman headdress goad base Montho elder novice child turtle bag soldier flag mouse leaf fish bee lid tray tooth junk horse giant boat monkey ring pavilion hermit tiger chest kite basin owl".split(" ");
        List<Card> classes=new ArrayList<>();
        for(int i=0;i<letters.length();i++){
            String g=letters.substring(i,i+1);
            String cl="กจฎฏดตบปอ".contains(g)?"Middle":"ขฃฉฐถผฝศษสห".contains(g)?"High":"Low";
            String sound=sounds[i].equals("k")?"kh":sounds[i];
            String name=(cl.equals("High")?sound+"ǎaw":g.equals("อ")?"aaw":sound+"aaw")+" "+reads[i];
            String voice=(g.equals("ฃ")?"ข":g.equals("ฅ")?"ค":g)+"อ "+names[i];
            String initial=g.equals("อ")?"Vowel carrier":sound;
            String base=g.equals("ฃ")?"ข":g.equals("ฅ")?"ค":g;
            String spoken=base+"า";
            String note=cue(initial);
            if("ฃฅ".contains(g))note+="\nObsolete spelling. Listen to the same sound with "+base+".";
            if(g.equals("ฑ"))note+="\nAlso pronounced d in some words.";
            Card c=add(g,initial,note,spoken,names[i]+"  ·  "+reads[i]+"  ·  "+en[i]);
            c.letterName=name;c.nameVoice=voice;
            c.syllable=spoken+"  ·  "+(g.equals("อ")?"aa":sound+(cl.equals("High")?"ǎa":"aa"));
            classes.add(new Card("Consonant classes",g,cl,"Consonant class for tone rules",voice,""));
        }
        series("Vowels","กะ กา กิ กี กึ กือ กุ กู เกะ เก แกะ แก โกะ โก เกาะ กอ เกอะ เกอ เกียะ เกีย เกือะ เกือ กัวะ กัว กำ ใก ไก เกา",
            "gà gaa gì gii gùe guee gù guu gè gee gàe gaae gò goo gàw gaaw gòe goee gìa giaa gùea gueaa gùa guaa gam gai gai gao",
            "Read the whole syllable with ก as the base.");
        group="Vowels";
        for(String s:new String[]{"ฤ rue","ฤๅ ruee","ฦ lue","ฦๅ luee"}){
            String[] p=s.split(" ");add(p[0],p[1],p[0].equals("ฤ")?"Can also read ri or roe depending on the word.":"Rare or historical vowel form.","","");
        }
        groups.put("Consonant classes",classes);
        group="Tone marks";
        String[] syllables={"กา","ก่า","ก้า","ก๊า","ก๋า"},read={"gaa","gàa","gâa","gáa","gǎa"};
        String[] marks={"Unmarked","Mai ek","Mai tho","Mai tri","Mai chattawa"};
        for(int i=0;i<5;i++)add(syllables[i],read[i],marks[i]+" · Middle class, long vowel",syllables[i],"").tone=i;
        group="Tone rules";
        String[] rules={"กา gaa 0 Middle, live","ขา khǎa 4 High, live","คา khaa 0 Low, live","กัด gàt 1 Middle, stopped","ขัด khàt 1 High, stopped","คัด khát 3 Low, stopped, short vowel","คาด khâat 2 Low, stopped, long vowel","ก่า gàa 1 Middle with mai ek","ข่า khàa 1 High with mai ek","ค่า khâa 2 Low with mai ek","ก้า gâa 2 Middle with mai tho","ข้า khâa 2 High with mai tho","ค้า kháa 3 Low with mai tho"};
        for(String line:rules){
            String[] p=line.split(" ",4);add(p[0],p[1],p[3],p[0],"").tone=Integer.parseInt(p[2]);
        }
        group="Final consonants";
        for(String line:new String[]{"นก nók k กขคฆ","ปิด bpìt t จชซฎฏฐฑฒดตถทธศษส","รูป rûup p บปพฟภ","ทาง thaang ng ง","คน khon n ญณนรลฬ","ลม lom m ม","ขาย khǎai y ย","ขาว khǎao w ว"}){
            String[] p=line.split(" ");add(p[0],p[1],"Final sound  "+p[2]+"\nLetters with this ending  "+p[3],p[0],"");
        }
        group="Vowels in closed syllables";
        for(String line:new String[]{"กัน gan","กิน gin","กุน gun","เกม geem","เก็บ gèp","แข็ง khǎeng","คน khon","เดิน dooen","กวน guaan","เงิน ngoen"}){
            String[] p=line.split(" ");add(p[0],p[1],"Notice the vowel before a final consonant.",p[0],"");
        }
        group="Special marks";
        for(String line:new String[]{"ๆ|mai yamok|Repeat the preceding word or phrase.|ดี ๆ|dii dii","์|thanthakhat|Marks silent letters.|จันทร์|jan","็|mai taikhu|Shortens a vowel.|เด็ก|dèk","ฯ|paiyannoi|Indicates an abbreviation.|กรุงเทพฯ|grung thêep","ฯลฯ|paiyanyai|And so on.","ฺ|phinthu|Suppresses the inherent vowel in Pāli.","ํ|nikkhahit|Nasal sign, also used in Pāli.","๏|fong man|Traditional text opening.","๚|angkhankhu|Traditional section ending.","๛|khomut|Traditional text ending.","฿|baht|Currency symbol.","ๅ|lakkhangyao|Lengthens the preceding ฤ or ฦ."}){
            String[] p=line.split("[|]");add(p[0],p[1],p[2],p.length>3?p[3]:"",p.length>3?p[3]+"  ·  "+p[4]:"");
        }
        numbers("๐๑๒๓๔๕๖๗๘๙","sǔun nùeng sǎawng sǎam sìi hâa hòk jèt bpàaet gâao","ศูนย์ หนึ่ง สอง สาม สี่ ห้า หก เจ็ด แปด เก้า");
        series("Reading practice","กา มา หา ดู ดี ไป ไก่ บ้าน น้ำ ข้าว ภาษา","gaa maa hǎa duu dii bpai gài bâan náam khâao phaa-sǎa","Read the syllables together.");
    }
    private void numbers(String letters,String readings,String names){
        group="Numbers";
        for(int i=0;i<10;i++)add(letters.substring(i,i+1),readings.split(" ")[i],"Digit "+i,names.split(" ")[i],"");
    }
    private void sinhala(){
        series("Vowels","අ ආ ඇ ඈ ඉ ඊ උ ඌ එ ඒ ඓ ඔ ඕ ඖ","a ā æ ǣ i ī u ū e ē ai o ō au","Independent vowel · a line above a vowel marks length.");
        group="Consonants";
        String letters="කඛගඝඞඟචඡජඣඤඥඦටඨඩඪණඬතථදධනඳපඵබභමඹයරලවශෂසහළෆ";
        String[] names="ka kha ga gha ṅa n̆ga cha chha ja jha ña jña n̆ja ṭa ṭha ḍa ḍha ṇa n̆ḍa ta tha da dha na n̆da pa pha ba bha ma m̆ba ya ra la va śa ṣa sa ha ḷa fa".split(" ");
        for(int i=0;i<letters.length();i++){
            String g=letters.substring(i,i+1);
            String note="ඞඦඣඪ".contains(g)?"Rare in everyday writing.":"ඛඝඡඨථධඵභ".contains(g)?"Aspirated spelling · often sounds like its plain partner in modern speech.":"ඟඬඳඹ".contains(g)?"Begin with a brief nasal sound.":"ෆ".equals(g)?"Often used in borrowed words.":"Includes an inherent vowel. The vowel can change in speech.";
            add(g,names[i],note,g,"");
        }
        series("Vowel changes","ක කා කැ කෑ කි කී කු කූ කෙ කේ කෛ කො කෝ කෞ කෘ ක්","ka kā kæ kǣ ki kī ku kū ke kē kai ko kō kau kṛ k","Watch how the sign changes ක.");
        group="Signs";
        add("ක්","k","Al-lakuna removes the inherent vowel.","ක්","");
        add("කං","kaṃ","Anusvaraya adds a nasal ending.","කං","");
        add("කඃ","kaḥ","Visargaya · rare breath ending.","","");
        add("ඁ","candrabindu","Rare nasal sign.","","");
        add("෴","kunddaliya","Historical sentence ending.","","");
        series("Conjuncts","ක්‍ර ක්‍ය ර්‍ක ක්ෂ ශ්‍රී","kra kya rka kṣa śrī","Two consonants share a syllable. Look for the reduced form.");
        group="Rare vowels";
        String[] readings={"ṛ","ṝ","ḷ","ḹ","kṝ","kḷ","kḹ"};
        int n=0;
        for(String v:"ඍ ඎ ඏ ඐ කෲ කෟ කෳ".split(" "))add(v,readings[n++],"Vocalic spelling · mainly encountered in learned or historical writing.","","");
        numbers("෦෧෨෩෪෫෬෭෮෯","binduva eka deka tuna hatara paha haya hata aṭa navaya","බින්දුව එක දෙක තුන හතර පහ හය හත අට නවය");
        group="Historical numerals";
        int value=0;
        for(String name:"eka deka tuna hatara paha haya hata aṭa navaya dahaya vissa tiha hataliha panaha hæṭa hættǣva asūva anūva siya dahasa".split(" ")){
            int number=value<9?value+1:value<18?(value-8)*10:value==18?100:1000;
            add(new String(Character.toChars(0x111e1+value++)),name,"Historical Sinhala number  ·  "+number,"","");
        }
        series("Reading practice","අම්මා අත ගස මල ගෙදර පොත","ammā ata gasa mala gedara pota","Read the syllables together.");
    }
    private void pali(int script){
        String[] roman="a ā i ī u ū e o ka kha ga gha ṅa ca cha ja jha ña ṭa ṭha ḍa ḍha ṇa ta tha da dha na pa pha ba bha ma ya ra la va sa ha ḷa aṃ".split(" ");
        String[][] forms={roman,
          "අ ආ ඉ ඊ උ ඌ ඒ ඕ ක ඛ ග ඝ ඞ ච ඡ ජ ඣ ඤ ට ඨ ඩ ඪ ණ ත ථ ද ධ න ප ඵ බ භ ම ය ර ල ව ස හ ළ අං".split(" "),
          "อ อา อิ อี อุ อู เอ โอ ก ข ค ฆ ง จ ฉ ช ฌ ญ ฏ ฐ ฑ ฒ ณ ต ถ ท ธ น ป ผ พ ภ ม ย ร ล ว ส ห ฬ อํ".split(" "),
          "अ आ इ ई उ ऊ ए ओ क ख ग घ ङ च छ ज झ ञ ट ठ ड ढ ण त थ द ध न प फ ब भ म य र ल व स ह ळ अं".split(" ")};
        String[] rows={"Back of the mouth","Palatal","Retroflex","Dental","Lips"};
        String[] guide="short-a long-a short-i long-i short-u long-u e o k kh g gh ng ch chh j jh ny ṭ ṭh ḍ ḍh ṇ t th d dh n p ph b bh m y r l v s h ḷ nasal".split(" ");
        for(int i=0;i<roman.length;i++){
            group=i<8?"Vowels":"Consonants";
            String note=i<8?"Vowel":i<33?rows[(i-8)/5]:i==40?"Niggahīta · nasal ending":"Consonant";
            if(roman[i].length()>2)note+=" · aspirated";
            String g=forms[script][i];
            add(g,script==0?guide[i].replace('-',' ')+(i>=8&&i<40?" + a":""):roman[i],note,forms[1][i],script==0?"":roman[i]);
        }
        String[][] words={{"buddha","dhamma","saṅgha","sati","mettā","dukkha","nibbāna"},
          {"බුද්ධ","ධම්ම","සඞ්ඝ","සති","මෙත්තා","දුක්ඛ","නිබ්බාන"},
          {"พุทฺธ","ธมฺม","สงฺฆ","สติ","เมตฺตา","ทุกฺข","นิพฺพาน"},
          {"बुद्ध","धम्म","सङ्घ","सति","मेत्ता","दुक्ख","निब्बान"}};
        String[] meanings={"Awakened one","Teaching","Community","Mindfulness","Goodwill","Suffering","Extinguishment"};
        group="Reading practice";
        for(int i=0;i<meanings.length;i++)add(words[script][i],script==0?meanings[i]:words[0][i],script==0?words[0][i]:meanings[i],words[1][i],"");
    }
    static boolean readable(String word,String known){
        if(word.length()>32||word.isEmpty())return false;
        boolean letter=false;
        for(int i=0;i<word.length();i++){
            char ch=word.charAt(i);
            if(known.indexOf(ch)<0)return false;
            if(Character.isLetter(ch))letter=true;
        }
        return letter;
    }
    List<Card> all(){
        List<Card> out=new ArrayList<>();
        for(List<Card> part:groups.values())out.addAll(part);
        return out;
    }
    /** One next action per script. Store stable form IDs rather than positional indices. */
    static final class Session {
        final List<Card> cards;
        final int mode,pos,correct;
        Session(List<Card> cards,int mode,int pos,int correct){
            this.cards=cards;this.mode=mode;this.pos=pos;this.correct=correct;
        }
        String encode(){
            StringBuilder out=new StringBuilder(mode+","+pos+","+correct);
            for(Card c:cards)out.append('\n').append(c.id());
            return out.toString();
        }
        String chapter(){return mode==4?"Learn all":mode==3?"Review":cards.get(0).group;}
    }
    Session entire(int order){
        List<Card> deck=all();
        if(order==2)Collections.shuffle(deck);
        else if(order==0){
            deck.clear();
            for(List<Card> lesson:groups.values()){
                List<Card> ordered=new ArrayList<>(lesson);
                recommendedOrder(ordered);deck.addAll(ordered);
            }
        }
        return new Session(deck,4,0,0);
    }
    Session resume(String saved){
        if(saved.isEmpty()||saved.length()>32768)return null;
        String[] rows=saved.split("\n");
        if(rows.length<2||rows.length>512)return null;
        String[] fields=rows[0].split(",");
        if(fields.length!=3)return null;
        try{
            int mode=Integer.parseInt(fields[0]),pos=Integer.parseInt(fields[1]),correct=Integer.parseInt(fields[2]);
            if(mode<0||mode>4||mode!=4&&rows.length>11||pos<0||pos>=rows.length-1||correct<0||correct>pos)return null;
            Map<String,Card> byId=new HashMap<>();
            for(Card c:all())byId.put(c.id(),c);
            List<Card> cards=new ArrayList<>();
            for(int i=1;i<rows.length;i++){
                Card c=byId.remove(rows[i]);
                if(c==null||mode==1&&!c.audible()||mode<3&&!cards.isEmpty()&&!cards.get(0).group.equals(c.group))return null;
                cards.add(c);
            }
            if(mode==4&&!byId.isEmpty())return null;
            return new Session(cards,mode,pos,correct);
        }catch(NumberFormatException invalid){return null;}
    }
    Session recommend(java.util.function.Function<Card,ReviewSchedule.State> state,long now,int order){
        List<Card> review=plan(all(),state,now,order,true);
        if(!review.isEmpty())return new Session(review,3,0,0);
        for(List<Card> lesson:groups.values()){
            for(Card c:lesson)if(state.apply(c).reviews==0)return new Session(plan(lesson,state,now,order,false),0,0,0);
        }
        return null;
    }
    static void recommendedOrder(List<Card> fresh){
        fresh.sort(Comparator.comparingInt(c->c.note.startsWith("Rare")||c.note.contains("Obsolete")?2:
            "กมานดคตปยรකගමනල".contains(c.glyph)?0:1));
    }
    // Keep review sessions small. Mix at most two familiar cards with new material.
    static List<Card> plan(List<Card> source,java.util.function.Function<Card,ReviewSchedule.State> state,long now,int order,boolean review){
        ArrayList<Card> due=new ArrayList<>(),fresh=new ArrayList<>(),later=new ArrayList<>();
        for(Card c:source){
            ReviewSchedule.State s=state.apply(c);
            if(s.reviews==0)fresh.add(c);
            else if(s.due<=now)due.add(c);
            else later.add(c);
        }
        due.sort(Comparator.comparingLong(c->state.apply(c).due));
        if(review)return new ArrayList<>(due.subList(0,Math.min(10,due.size())));
        if(order==2)Collections.shuffle(fresh);
        if(order==0)recommendedOrder(fresh);
        int n=Math.min(5,fresh.size());
        ArrayList<Card> out=new ArrayList<>(fresh.subList(0,n));
        out.addAll(due.subList(0,Math.min(due.size(),n==0?5:2)));
        if(out.isEmpty()){Collections.shuffle(later);out.addAll(later.subList(0,Math.min(5,later.size())));}
        if(order==2)Collections.shuffle(out);
        return out;
    }
}
