package org.lingua.reader;

import java.util.*;

/** Original handwriting centre lines in a 100-unit practice square. Each string is one pen-down.
 * See PERSONAL-DICTIONARY.md for the teaching references. Never animate a font outline. */
final class LetterGuides {
    private LetterGuides(){}
    private static final String ARCH=" L28 55 Q28 45 39 42 L22 37 C32 15 74 16 74 45 L74 79";
    private static final String LEFT="M25 35 C34 35 34 21 25 21 C15 21 15 35 25 35";
    private static final String LEFT_IN="M33 28 C33 38 19 38 19 28 C19 18 33 18 33 28";
    private static final String LOOP="M28 22 C37 22 37 34 28 34 C18 34 18 22 28 22 Q40 22 47 35";
    private static final String BODY="M47 35 C8 31 10 78 47 78";
    static String[] strokes(String glyph){
        String path;
        switch(glyph){
            case "ก":path="M28 79"+ARCH;break;
            case "ถ":path="M28 72 C28 82 42 82 42 72 C42 62 28 62 28 72"+ARCH;break;
            case "ภ":path="M28 72 C28 82 14 82 14 72 C14 62 28 62 28 72"+ARCH;break;
            case "บ":case "ป":path=LEFT+" L25 70 Q25 79 35 79 L65 79 Q75 79 75 70 L75 "+(glyph.equals("ป")?"6":"21");break;
            case "พ":case "ฟ":path="M21 35 C12 35 12 21 21 21 C30 21 30 35 21 35 L25 79 L51 26 L77 79 L82 "+(glyph.equals("ฟ")?"6":"21");break;
            case "ผ":case "ฝ":path=LEFT_IN+" L33 79 L55 52 L76 79 L76 "+(glyph.equals("ฝ")?"6":"21");break;
            case "ง":path="M68 35 C59 35 59 21 68 21 C77 21 77 35 68 35 L68 79 L29 42";break;
            case "ว":path="M71 72 C71 81 57 81 57 72 C57 62 71 62 71 72 L71 42 C71 15 35 15 26 32";break;
            case "ข":path="M21 35 C30 35 30 21 21 21 C12 21 12 36 22 35 Q31 34 39 21 C41 37 29 39 29 50 L29 66 Q29 79 45 79 L56 79 Q73 79 73 66 L73 21";break;
            case "ค":path="M48 53 C39 53 39 39 48 39 C57 39 57 53 48 53 Q34 54 29 79 L25 47 C21 13 75 13 75 44 L75 79";break;
            case "ท":path=LEFT+" L25 79 L50 33 C56 15 75 18 75 34 L75 79";break;
            case "ร":path="M60 72 C60 81 46 81 46 72 C46 63 60 63 60 72 L60 48 Q60 41 31 42 C32 13 54 33 69 21";break;
            case "ර":path="M70 18 L42 32 C10 45 28 89 59 77 C85 67 75 27 46 31";break;
            case "ල":path="M30 42 L57 42 C29 42 56 72 72 51 C90 24 44 7 26 33 C5 63 46 97 76 68";break;
            case "ම":path="M54 47 C54 36 70 36 70 47 C70 58 54 58 54 47 Q54 54 60 54 C55 67 38 58 45 49 C51 37 26 38 25 51 C21 82 74 91 80 53 C86 18 37 3 23 35";break;
            case "ව":path="M53 47 C30 37 32 71 56 60 C71 53 77 69 56 76 C19 87 8 37 37 23 C51 16 67 20 75 30";break;
            case "ප":return new String[]{LOOP,
                "M47 35 C5 30 9 78 48 78 C91 78 86 34 53 35 Q77 12 76 41"};
            case "ද":return new String[]{LOOP,BODY+" Q64 78 73 67 Q68 85 48 87 Q29 88 29 73"};
            case "න":return new String[]{LOOP,BODY+" Q69 78 75 62","M68 88 L68 22 Q90 35 68 46"};
            case "ක":return new String[]{LOOP,"M47 35 C5 32 16 88 46 70 C62 59 46 47 39 59 C39 20 84 23 84 53 Q83 80 55 76"};
            case "ග":return new String[]{"M49 30 C23 11 1 56 28 72 C53 87 75 45 44 51 C43 19 86 14 89 48 Q91 81 59 76"};
            case "අ":return new String[]{"M22 34 C31 34 31 21 22 21 C11 21 11 34 22 34 Q29 34 22 21 C100 31 49 104 17 65",
                "M14 72 C42 -17 124 31 84 69 Q76 77 62 76"};
            default:return new String[0];
        }
        return new String[]{path};
    }

    // Use the current script's cards so each comparison keeps its own pronunciation and notes.
    static List<Alphabet.Card> similar(Alphabet.Card card,List<Alphabet.Card> lesson){
        List<Alphabet.Card> matches=new ArrayList<>();
        for(String set:new String[]{"ก ถ ภ","ข ฃ ช ซ","ค ฅ ด ต","บ ป ษ","พ ฟ ผ ฝ","ฎ ฏ","น ม","จ ฉ","ว ร","อ ฮ","ล ส","ท ห","ศ ค","ญ ณ",
                "กิ กี กึ กือ","กุ กู","เก แก","ใก ไก","กา ก่า ก้า ก๊า ก๋า","กะ กา","อ อา","อิ อี","อุ อู",
                "අ ආ ඇ ඈ","ඉ ඊ","උ ඌ","එ ඒ ඓ","ඔ ඕ ඖ","ක ග","ල ළ","බ ඹ","ප ඵ","ත ථ","න ණ","ව ච","ද ඳ","ඩ ඬ","ස ශ ෂ",
                "ක කා කැ කෑ","කි කී","කු කූ","කෙ කේ","කො කෝ","a ā","i ī","u ū","ta ṭa","tha ṭha","da ḍa","na ṇa","la ḷa","अ आ","इ ई","उ ऊ","ब व","ट ठ","द ध"}){
            List<String> group=Arrays.asList(set.split(" "));
            if(!group.contains(card.glyph))continue;
            for(Alphabet.Card other:lesson)
                if(!other.glyph.equals(card.glyph)&&group.contains(other.glyph)&&!matches.contains(other))matches.add(other);
        }
        return matches;
    }
}
