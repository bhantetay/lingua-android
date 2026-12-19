package org.lingua.reader;

import java.text.Normalizer;

/** Display only. Never use the simplified spelling as a stored pronunciation. */
final class LearnerReading {
    private LearnerReading(){}

    static String display(String word,String reading){
        if(!ThaiReading.thai(word)||reading.isEmpty()||reading.length()>2000)return reading;
        String s=Normalizer.normalize(reading.trim(),Normalizer.Form.NFD);
        boolean wrapped=(s.startsWith("/")&&s.endsWith("/"))||(s.startsWith("[")&&s.endsWith("]"));
        if(wrapped&&s.length()>2)s=s.substring(1,s.length()-1).trim();
        boolean ipa=wrapped||s.matches(".*[ŋɕːʰʔɯɤ˥˦˧˨˩].*");
        if(ipa){
            // IPA j is a y sound. Protect the learner j in unwrapped romanisations.
            s=s.replace("j","y").replace("͡","").replace("tɕʰ","ch").replace("tɕ","j")
                .replace("ɕ","ch").replace("ʰ","h").replace("ŋ","ng").replace("ɡ","g")
                .replace("ʔ","").replace("̚","").replace("̯","").replace("ˈ","").replace("ˌ","")
                .replace('ɯ','ʉ').replace('ɨ','ʉ').replace('ɤ','ə').replace('.','-');
            StringBuilder out=new StringBuilder();
            for(int i=0;i<s.length();i++){
                char c=s.charAt(i);
                if(c=='ː'||c==':'){
                    int k=i-1;
                    while(k>=0&&Character.getType(s.charAt(k))==Character.NON_SPACING_MARK)k--;
                    if(k<0||"aeiouɔɛəʉ".indexOf(s.charAt(k))<0)return reading;
                    out.append(s.charAt(k));
                }else if("˥˦˧˨˩".indexOf(c)>=0){
                    int start=i;
                    while(i+1<s.length()&&"˥˦˧˨˩".indexOf(s.charAt(i+1))>=0)i++;
                    int tone=ThaiReading.tone(s.substring(start,i+1));
                    if(tone<0)return reading;
                    int v=out.length()-1;
                    while(v>=0&&Character.isLetter(out.charAt(v)))v--;
                    while(++v<out.length()&&"aeiouɔɛəʉ".indexOf(out.charAt(v))<0){}
                    if(v==out.length())return reading;
                    if(tone!=0)out.insert(v+1,ThaiReading.MARKS[tone]);
                }else out.append(c);
            }
            s=out.toString().replaceAll("([ao][̀́̂̌]?)(a|o)y","$1$2i");
        }
        // Place the tone on the first vowel of each learner spelling.
        StringBuilder plain=new StringBuilder();
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            int vowel="ɔɛʉə".indexOf(c);
            if(vowel<0){if(c!='\u0304')plain.append(c);continue;}
            char first="aauo".charAt(vowel);
            plain.append(first);
            if(i+1<s.length()&&Character.getType(s.charAt(i+1))==Character.NON_SPACING_MARK){
                char mark=s.charAt(++i);
                if(mark!='\u0304')plain.append(mark);
            }
            if(i+1<s.length()&&s.charAt(i+1)==c){plain.append(first);i++;}
            plain.append("weee".charAt(vowel));
        }
        String result=Normalizer.normalize(plain,Normalizer.Form.NFC).trim();
        return result.isEmpty()?reading:result;
    }

    static String search(String text){
        return Normalizer.normalize(text,Normalizer.Form.NFD).replaceAll("[\\p{M}]","");
    }
}
