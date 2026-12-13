package org.lingua.reader;
import java.util.*;
public class ReadingIntelligenceTest {
 public static void main(String[] args){int count=0;for(int total=1;total<=250;total++)for(int at=0;at<total;at++)for(int ahead=0;ahead<=12;ahead++){int[] a=ReadingIntelligence.ahead(at,total,ahead);if(a.length!=Math.min(total-at,ahead+1)||a[0]!=at||a[a.length-1]>=total)throw new AssertionError("prefetch");for(int i=1;i<a.length;i++)if(a[i]!=a[i-1]+1)throw new AssertionError();count++;}System.out.println("Prefetch bounds: "+count+" cases");
 String text="ฉันเข้าใจภาษาไทย";List<Integer> b=Arrays.asList(0,3,7,9,13,16); // use actual component lengths below
 ArrayList<Integer> bounds=new ArrayList<>();bounds.add(0);int n=0;for(String w:new String[]{"ฉัน","เข้า","ใจ","ภาษา","ไทย"}){n+=w.length();bounds.add(n);}List<int[]> merged=ReadingIntelligence.merge(text,bounds,Arrays.asList("เข้าใจ","ภาษาไทย"));if(merged.size()!=3||!text.substring(merged.get(1)[0],merged.get(1)[1]).equals("เข้าใจ")||!text.substring(merged.get(2)[0],merged.get(2)[1]).equals("ภาษาไทย"))throw new AssertionError("Thai merge");
 Random r=new Random(11);for(int i=0;i<1000;i++){StringBuilder t=new StringBuilder();for(int j=0;j<1+r.nextInt(300);j++)t.append(j%3==0?"😀":"ก");String s=t.toString();int max=2+r.nextInt(30);StringBuilder reassembled=new StringBuilder();for(int[] c:ReadingIntelligence.chunks(s,Arrays.asList(0,s.length()),max)){String piece=s.substring(c[0],c[1]);if(piece.length()>max||Character.isLowSurrogate(piece.charAt(0))||Character.isHighSurrogate(piece.charAt(piece.length()-1)))throw new AssertionError("chunk");reassembled.append(piece);}if(!s.contentEquals(reassembled))throw new AssertionError("lost text");}System.out.println("Speech chunks: 1,000 cases; Thai merge example passed");
 }
}
