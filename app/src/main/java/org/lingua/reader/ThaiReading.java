package org.lingua.reader;

import java.io.*;
import java.text.Normalizer;
import java.util.*;

/** Conservative pronunciation transcription. No spelling-to-sound guesses. */
final class ThaiReading {
    static final String SOURCE="https://github.com/PyThaiNLP/thai-g2p-wiktionary-corpus";
    static final String DOWNLOAD="https://raw.githubusercontent.com/PyThaiNLP/thai-g2p-wiktionary-corpus/main/wiktionary-23-7-2022-clean.tsv";
    static final String LICENSE="https://creativecommons.org/licenses/by-sa/3.0/";
    static final String[] TONES={"Mid ˧","Low ˨˩","Falling ˥˩","High ˦˥","Rising ˩˩˦"};
    static final String[] MARKS={"\u0304","\u0300","\u0302","\u0301","\u030c"};
    static final String CODES="MLFHR";
    static final class Reading {
        final String roman,tones,ipa,manual;
        Reading(String r,String t,String i,String m){roman=r;tones=t;ipa=i;manual=m;}
    }
    static String key(String s){return Normalizer.normalize(s.trim(),Normalizer.Form.NFC);}
    static boolean thai(String s){return s.codePoints().anyMatch(c->c>=0x0e01&&c<=0x0e5b);}
    static String mark(String s,int tone){for(int i=0;i<s.length();i++)if("aeiouɔɛəʉ".indexOf(s.charAt(i))>=0)return Normalizer.normalize(s.substring(0,i+1)+MARKS[tone]+s.substring(i+1),Normalizer.Form.NFC);return "";}
    static Reading manual(String input){if(input==null||input.trim().isEmpty())return null;StringJoiner roman=new StringJoiner(" · "),tones=new StringJoiner(" · "),raw=new StringJoiner(" ");for(String part:input.trim().split("\\s+")){int n=part.lastIndexOf(':');if(n<1||n!=part.length()-2)return null;String syl=part.substring(0,n).toLowerCase(Locale.ROOT);int t=CODES.indexOf(Character.toUpperCase(part.charAt(n+1)));if(t<0||!syl.matches("[a-zɔɛəʉ'’]+"))return null;String marked=mark(syl,t);if(marked.isEmpty())return null;roman.add(marked);tones.add(TONES[t]);raw.add(syl+":"+CODES.charAt(t));}return new Reading(roman.toString(),tones.toString(),"",raw.toString());}
    static int tone(String t){switch(t){case "˧":return 0;case "˨˩":return 1;case "˥˩":case "˧˥˩":return 2;case "˦˥":return 3;case "˩˩˦":case "˩˦":case "˨˩˦":return 4;default:return -1;}}
    static String phoneme(String p){switch(p){case "pʰ":return "ph";case "tʰ":return "th";case "kʰ":return "kh";case "t͡ɕʰ":case "tɕʰ":return "ch";case "t͡ɕ":case "tɕ":case "c":return "j";case "cʰ":return "ch";case "j":return "y";case "w":return "w";case "ŋ":return "ng";case "ɯ":case "ɨ":return "ʉ";case "ɤ":case "ə":return "ə";case "ʔ":return "'";case "ɡ":return "g";case "ɐ":return "a";case "ɾ":return "r";default:if(p.length()==1&&"ptkmnrlfswhbdaeiouɔɛ".contains(p))return p;return null;}}
    // WikiPron combines vowel length, glides and the final glottal stop in one token.
    // Keep the latter in IPA, but use the short vowel without an apostrophe in learner text.
    static String phone(String p){
        p=p.replace("\u031a","").replace("\u032f","");
        String single=phoneme(p);
        if(single!=null)return single;
        if(p.isEmpty()||p.length()>6)return null;
        StringBuilder out=new StringBuilder();
        for(int i=0;i<p.length();i++){
            char c=p.charAt(i);
            if(c=='ː'){
                if(i==0||"aeiouɔɛɯɤɨə".indexOf(p.charAt(i-1))<0)return null;
                out.append(out.charAt(out.length()-1));
            }else if(c=='ʔ'&&i>0&&i==p.length()-1){
                break;
            }else{
                String piece=phoneme(String.valueOf(c));
                if(piece==null)return null;
                out.append(piece);
            }
        }
        return out.toString();
    }
    static String alternatives(List<Reading> readings){
        LinkedHashSet<String> forms=new LinkedHashSet<>();
        for(Reading r:readings)forms.add(r.roman);
        return String.join(" / ",forms);
    }
    // Only join complete known pieces. Avoid chopping a base letter away from its marks.
    static String compound(String word,Map<String,List<Reading>> lexicon){
        if(word.length()>300||word.isEmpty())return "";
        String[] best=new String[word.length()+1];
        int[] parts=new int[best.length];
        best[word.length()]="";
        for(int i=word.length()-1;i>=0;i--){
            char c=word.charAt(i);
            if(Character.isWhitespace(c)){best[i]=best[i+1];parts[i]=parts[i+1];continue;}
            if(Character.getType(c)==Character.NON_SPACING_MARK)continue;
            for(int end=Math.min(word.length(),i+32);end>i;end--){
                if(best[end]==null||best[i]!=null&&parts[i]<=parts[end]+1)continue;
                String piece=word.substring(i,end);
                List<Reading> refs=lexicon.get(piece);
                Reading r=refs==null?starter(piece):refs.size()==1?refs.get(0):null;
                if(r==null)continue;
                best[i]=r.roman+(best[end].isEmpty()?"":" · "+best[end]);
                parts[i]=parts[end]+1;
            }
        }
        return best[0]==null?"":best[0];
    }
    static Reading ipa(String input){StringBuilder syl=new StringBuilder(),raw=new StringBuilder();StringJoiner roman=new StringJoiner(" · "),tones=new StringJoiner(" · "),manual=new StringJoiner(" ");boolean justTone=false;for(String p:input.trim().split("\\s+")){if(p.equals(".")){if(syl.length()!=0||!justTone)return null;justTone=false;raw.append('.');continue;}int t=tone(p);if(t>=0){if(syl.length()==0)return null;String s=syl.toString();String marked=mark(s,t);if(marked.isEmpty())return null;roman.add(marked);tones.add(TONES[t]);manual.add(s+":"+CODES.charAt(t));raw.append(p);syl.setLength(0);justTone=true;continue;}if(justTone){raw.append('.');justTone=false;}String v=phone(p);if(v==null)return null;syl.append(v);raw.append(p);}if(syl.length()!=0||roman.length()==0)return null;return new Reading(roman.toString(),tones.toString(),raw.toString().replaceAll("\\.$",""),manual.toString());}
    static Map<String,List<Reading>> parse(Reader reader)throws IOException{Map<String,List<Reading>> out=new HashMap<>();BufferedReader r=new BufferedReader(reader);String line;int count=0;while((line=r.readLine())!=null){if(++count>150000)throw new IOException("Dictionary too large");if(line.length()>2048)continue;String[] fields=line.split("\\t",-1);if(fields.length!=2)continue;String word=key(fields[0]);if(word.length()>100||!thai(word))continue;Reading reading=ipa(fields[1]);if(reading==null)continue;List<Reading> list=out.computeIfAbsent(word,k->new ArrayList<>());boolean duplicate=false;for(Reading old:list)if(old.manual.equals(reading.manual))duplicate=true;if(!duplicate&&list.size()<12)list.add(reading);}return out;}
    private static final Map<String,Reading> STARTER=new HashMap<>();
    static {String[][] entries={
        {"จะ","ja:L"},{"ทุก","thuk:H"},{"เช้า","chaw:H"},{"ฉัน","chan:R"},{"ตื่น","tʉʉn:L"},{"เดิน","dəən:M"},{"สวน","suan:R"},{"อากาศ","aa:M kaat:L"},{"เย็น","yen:M"},{"สบาย","sa:L baay:M"},{"นก","nok:H"},{"ร้อง","rɔɔng:H"},{"บ้าน","baan:F"},{"ดื่ม","dʉʉm:L"},{"น้ำ","naam:H"},{"แก้ว","kɛɛw:F"},{"อ่าน","aan:L"},{"หนังสือ","nang:R sʉʉ:R"},{"วันนี้","wan:M nii:H"},{"ภาษาไทย","phaa:M saa:R thay:M"},{"คำศัพท์","kham:M sap:L"},{"ความหมาย","khwaam:M maay:R"},{"เรียน","rian:M"},{"ทบทวน","thop:H thuan:M"},{"วัน","wan:M"},{"ทุกวัน","thuk:H wan:M"},{"มั่นใจ","man:F jay:M"},{"เดินเล่น","dəən:M len:F"},{"หน้าต่าง","naa:F taang:L"},{"เรื่องสั้น","rʉang:F san:F"},{"อยาก","yaak:L"},{"เข้าใจ","khaw:F jay:M"},{"เลือก","lʉak:F"},{"ใหม่","may:L"},{"กลับ","klap:L"},{"พบ","phop:H"},{"จด","jot:L"},{"ทีละนิด","thii:M la:H nit:H"},{"ความสุข","khwaam:M suk:L"},{"ความสงบ","khwaam:M sa:L ngop:L"},{"จิตใจ","jit:L jay:M"},{"สติ","sa:L ti:L"},{"สมาธิ","sa:L maa:M thi:H"},{"ปัญญา","pan:M yaa:M"},{"พระพุทธเจ้า","phra:H phut:H tha:H jaw:F"},{"ทำสมาธิ","tham:M sa:L maa:M thi:H"},{"เจริญสติ","ja:L rəən:M sa:L ti:L"},{"ทุกเช้า","thuk:H chaw:H"},{"ขอบคุณ","khɔɔp:L khun:M"},{"ไม่เป็นไร","may:F pen:M ray:M"},{"การฝึก","kaan:M fʉk:L"}};for(String[] a:entries){Reading r=manual(a[1]);if(r!=null)STARTER.put(a[0],r);}}
    static Reading starter(String word){return STARTER.get(key(word));}
}
