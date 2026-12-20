package org.lingua.reader;

import java.util.List;

/** Conservative Standard Thai fallback for a single regular syllable. No invented romanization. */
final class ThaiTone {
    static ThaiReading.Reading resolve(String word,List<ThaiReading.Reading> refs){
        if(!refs.isEmpty()){
            ThaiReading.Reading first=refs.get(0);
            for(ThaiReading.Reading r:refs)if(!first.tones.equals(r.tones))return null;
            return refs.size()==1?first:new ThaiReading.Reading("",first.tones,"","");
        }
        ThaiReading.Reading starter=ThaiReading.starter(word);
        if(starter!=null)return starter;
        int tone=regular(word);
        return tone<0?null:new ThaiReading.Reading("",ThaiReading.TONES[tone],"","");
    }
    static int regular(String word){
        if(word.length()<2||word.length()>7)return -1;
        int i="เแโใไ".indexOf(word.charAt(0))>=0?1:0;
        char initial=word.charAt(i++);
        boolean mid="กจฎฏดตบปอ".indexOf(initial)>=0,high="ขฃฉฐถผฝศษสห".indexOf(initial)>=0;
        if(!mid&&!high&&"คฅฆงชซฌญฑฒณทธนพฟภมยรลวฬฮ".indexOf(initial)<0)return -1;
        if(initial=='ห'&&i<word.length()&&"งญนมยรลว".indexOf(word.charAt(i))>=0)i++;
        String rest=word.substring(i);
        int mark=0;
        for(char c:rest.toCharArray())if(c>='่'&&c<='๋'){
            if(mark!=0)return -1;
            mark=c-'่'+1;
            rest=rest.replace(String.valueOf(c),"");
        }
        boolean low=!high&&!mid;
        String vowel="เแโใไ".indexOf(word.charAt(0))>=0?word.substring(0,1):"";
        boolean stop=false,finalSound=false;
        if(!rest.isEmpty()){
            char end=rest.charAt(rest.length()-1);
            stop="กขคฆจชซฎฏฐฑฒดตถทธบปพฟภศษส".indexOf(end)>=0;
            if(stop||"งญณนมยรลวฬ".indexOf(end)>=0){finalSound=true;rest=rest.substring(0,rest.length()-1);}
        }
        vowel+=rest;
        boolean shortVowel;
        switch(vowel){
            case "ะ":case "เาะ":case "แะ":case "โะ":shortVowel=true;stop=true;break;
            case "ั":case "ิ":case "ึ":case "ุ":case "เ็":shortVowel=true;if(!finalSound)stop=true;break;
            case "":if(!finalSound||(!stop&&mark==0))return -1;shortVowel=true;break;
            case "า":case "ี":case "ือ":case "ื":case "ู":case "ำ":case "อ":case "เ":case "แ":
            case "โ":case "ไ":case "ใ":case "เอ":case "เา":case "เีย":case "เือ":shortVowel=false;break;
            default:return -1;
        }
        if(mark==1)return low?2:1;
        if(mark==2)return low?3:2;
        if(mark==3||mark==4)return mid?mark:-1;
        if(!stop)return high?4:0;
        return low?(shortVowel?3:2):1;
    }
}
