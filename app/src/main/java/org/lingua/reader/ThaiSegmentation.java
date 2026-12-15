package org.lingua.reader;
import java.util.*;
/** Conservative offline segmentation. Search a lattice of ICU boundaries; never invent characters. */
final class ThaiSegmentation {
    static boolean thaiWord(String s){if(s.isEmpty())return false;for(int i=0;i<s.length();i++){char c=s.charAt(i);if(!(c>=0x0e01&&c<=0x0e3a||c>=0x0e40&&c<=0x0e4e)||c==0x0e2f||c==0x0e46)return false;}return true;}
    static List<int[]> segment(String s,List<Integer> b,Set<String> lex,Set<String> preferred){int n=b.size()-1;int[] next=new int[n+1];double[] cost=new double[n+1];for(int i=n-1;i>=0;i--){int a=b.get(i),z=b.get(i+1);next[i]=i+1;cost[i]=cost[i+1]+(thaiWord(s.substring(a,z))?1:0);for(int j=i+2;j<=n&&b.get(j)-a<=24&&j-i<=8;j++){String w=s.substring(a,b.get(j));if(!thaiWord(w))break;boolean p=preferred.contains(w);if(!p&&!lex.contains(w))continue; // discourage long accidental dictionary phrases
            double c=cost[j]+(p?0.65:0.95+0.32*(j-i-1));if(c+0.000001<cost[i]){cost[i]=c;next[i]=j;}}}List<int[]> out=new ArrayList<>();for(int i=0;i<n;i=next[i])out.add(new int[]{b.get(i),b.get(next[i])});return out;}
    static String annotated(String s,List<int[]> ranges){StringBuilder out=new StringBuilder();for(int[] r:ranges){if(out.length()>0)out.append('|');out.append(s,r[0],r[1]);}return out.toString();}
    static List<int[]> correction(String source,String marked){if(source.indexOf('|')>=0||marked.length()>source.length()*2+1||!marked.replace("|","").equals(source))return null;ArrayList<int[]> out=new ArrayList<>();int p=0;for(String part:marked.split("\\|",-1)){if(part.isEmpty())return null;int end=p+part.length();if(p>0){char c=source.charAt(p);int type=Character.getType(c);if(Character.isLowSurrogate(c)||type==Character.NON_SPACING_MARK||type==Character.COMBINING_SPACING_MARK||type==Character.ENCLOSING_MARK)return null;}out.add(new int[]{p,end});p=end;}return out;}
}
