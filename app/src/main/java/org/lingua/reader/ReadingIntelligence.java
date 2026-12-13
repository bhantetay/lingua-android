package org.lingua.reader;

import java.util.*;

/** Pure helpers; all offsets are UTF-16 offsets into the original string. */
final class ReadingIntelligence {
    static int[] ahead(int at,int total,int lookAhead){
        if(total<=0||at<0||at>=total)return new int[0];
        int[] a=new int[Math.min(total-at,Math.max(0,lookAhead)+1)];
        for(int i=0;i<a.length;i++)a[i]=at+i;return a;
    }
    // Merge known multi-word expressions only at ICU boundaries. Unknown words retain ICU segmentation.
    static List<int[]> merge(String text,List<Integer> boundaries,Collection<String> expressions){
        HashSet<String> known=new HashSet<>(expressions);int max=0;for(String s:known)max=Math.max(max,s.length());
        ArrayList<int[]> result=new ArrayList<>();
        for(int i=0;i+1<boundaries.size();){int a=boundaries.get(i),best=i+1;
            for(int j=i+2;j<boundaries.size()&&boundaries.get(j)-a<=max;j++)if(known.contains(text.substring(a,boundaries.get(j))))best=j;
            result.add(new int[]{a,boundaries.get(best)});i=best;
        }return result;
    }
    static List<int[]> chunks(String text,List<Integer> boundaries,int max){
        if(max<2)throw new IllegalArgumentException("max");ArrayList<int[]> out=new ArrayList<>();
        for(int i=0;i+1<boundaries.size();i++){int a=boundaries.get(i),z=boundaries.get(i+1);while(a<z){int end=Math.min(z,a+max);if(end<z&&Character.isHighSurrogate(text.charAt(end-1)))end--;if(end<=a)end=Math.min(z,a+2);if(!text.substring(a,end).trim().isEmpty())out.add(new int[]{a,end});a=end;}}return out;
    }
    static final String[][] THAI={
        {"ภาษาไทย","phaa-sǎa thai"},{"คำศัพท์","kham-sàp"},{"ความหมาย","khwaam-mǎai"},{"เข้าใจ","khâo jai"},{"เดินเล่น","doen lên"},{"ทุกวัน","thúk wan"},{"หน้าต่าง","nâa tàang"},{"เรื่องสั้น","rûeang sân"},{"ทีละนิด","thii lá nít"},{"มั่นใจ","mân jai"},{"ความสุข","khwaam sùk"},{"ความสงบ","khwaam sà-ngòp"},{"การฝึก","kaan fùek"},{"จิตใจ","jìt jai"},{"สติ","sà-tì"},{"สมาธิ","sà-maa-thí"},{"ปัญญา","pan-yaa"},{"พระพุทธเจ้า","phrá phút-thá jâo"},{"ทำสมาธิ","tham sà-maa-thí"},{"เจริญสติ","jà-roen sà-tì"},{"ทุกเช้า","thúk cháo"},{"วันนี้","wan níi"},{"ขอบคุณ","khɔ̀ɔp khun"},{"ไม่เป็นไร","mâi pen rai"},{"อย่างไรก็ตาม","yàang rai kɔ̂ɔ taam"},{"เพราะฉะนั้น","phrɔ́ chà-nán"},{"นอกจากนี้","nɔ̂ɔk càak níi"},{"หนังสือ","nǎng-sǔe"}};
    static String pronunciation(String word){for(String[] e:THAI)if(e[0].equals(word))return e[1];return "";}
}
