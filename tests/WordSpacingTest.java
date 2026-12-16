package org.lingua.reader;
import java.util.*;
public class WordSpacingTest {
 public static void main(String[] args){int count=0;String[] words={"ทุก","เช้า","ฉัน","ตื่น","แต่","เช้า","เดิน","เล่น","สวน","สติ"};Random r=new Random(94);for(int k=0;k<2000;k++){StringBuilder p=new StringBuilder();List<int[]> ranges=new ArrayList<>();for(int i=0;i<1+r.nextInt(25);i++){if(i>0&&r.nextBoolean()){int a=p.length();p.append(" ");ranges.add(new int[]{a,p.length()});}int a=p.length();p.append(words[r.nextInt(words.length)]);ranges.add(new int[]{a,p.length()});}for(String mode:WordSpacing.MODES){WordSpacing map=new WordSpacing(p.toString(),ranges,mode);for(int i=0;i<=p.length();i++){if(map.source(map.start(i))!=i||map.source(map.end(i))!=i)throw new AssertionError("offset");}for(int[] a:ranges)if(!map.text.substring(map.start(a[0]),map.end(a[1])).equals(p.substring(a[0],a[1])))throw new AssertionError("token");if(mode.equals("Natural")&&!map.text.equals(p.toString()))throw new AssertionError("identity");count++;}}
 WordSpacing x=new WordSpacing("ก่า",Arrays.asList(new int[]{0,1},new int[]{1,3}),"Spaced");if(!x.text.equals("ก่า"))throw new AssertionError("combining mark");
 WordSpacing y=new WordSpacing("ภาษาไทย, English 😀",Arrays.asList(new int[]{0,4},new int[]{4,7},new int[]{7,8},new int[]{8,9},new int[]{9,16},new int[]{16,17},new int[]{17,19}),"Spaced");if(!y.text.equals("ภาษา ไทย, English 😀"))throw new AssertionError(y.text);
 WordSpacing bar=new WordSpacing("ภาษาไทย | ดี",Arrays.asList(new int[]{0,4},new int[]{4,7},new int[]{10,12}),"Bars",Collections.singletonMap(4," (language)"));
 assert bar.bars.cardinality()==1&&bar.bars.get(bar.start(4)-1);
 assert bar.source(bar.start(4))==4&&bar.tap(bar.start(4))==4;
 assert new WordSpacing("ก่า",Arrays.asList(new int[]{0,1},new int[]{1,3}),"Bars").bars.isEmpty();
 System.out.println(count+" generated spacing/offset cases plus 2 edge cases passed");}
}
