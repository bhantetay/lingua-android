package org.lingua.reader;
import java.util.*;
/** Display-only spaces. All persistence and linguistic operations use the original offsets. */
final class WordSpacing {
    static final String[] MODES={"Natural","Subtle","Spaced","Bars"};
    final BitSet bars=new BitSet();
    final String text; private final int[] starts,ends,raw;
    WordSpacing(String source,List<int[]> ranges,String mode){this(source,ranges,mode,Collections.emptyMap());}
    WordSpacing(String source,List<int[]> ranges,String mode,Map<Integer,String> glosses){
        int n=source.length(); starts=new int[n+1];ends=new int[n+1];boolean[] split=new boolean[n+1];
        if(!"Natural".equals(mode))for(int i=1;i<ranges.size();i++){
            int[] left=ranges.get(i-1),right=ranges.get(i);int p=right[0];
            if(p>0&&p<n&&left[1]==p&&thaiWord(source,left)&&thaiWord(source,right)&&!combining(source.charAt(p)))split[p]=true;
        }
        StringBuilder out=new StringBuilder(n+32);int extra=0;for(String gloss:glosses.values())extra+=gloss.length();
        int[] reverse=new int[2*n+1+extra];
        for(int i=0;i<=n;i++){
            ends[i]=out.length();reverse[out.length()]=i;
            String gloss=glosses.get(i);
            if(gloss!=null){out.append(gloss);Arrays.fill(reverse,ends[i],out.length()+1,i);}
            if(split[i]){if("Bars".equals(mode))bars.set(out.length());out.append("Spaced".equals(mode)?' ':'\u2009');reverse[out.length()]=i;}
            starts[i]=out.length();if(i<n){out.append(source.charAt(i));reverse[out.length()]=i+1;}
        }
        text=out.toString();raw=Arrays.copyOf(reverse,text.length()+1);
    }
    private static boolean combining(char c){int t=Character.getType(c);return t==Character.NON_SPACING_MARK||t==Character.COMBINING_SPACING_MARK||t==Character.ENCLOSING_MARK||Character.isLowSurrogate(c);}
    private static boolean thaiWord(String s,int[] r){if(r[0]<0||r[1]>s.length()||r[0]>=r[1])return false;boolean letter=false;for(int i=r[0];i<r[1];i++){char c=s.charAt(i);if(c<0x0e00||c>0x0e7f||(!Character.isLetter(c)&&!combining(c)))return false;letter|=Character.isLetter(c);}return letter;}
    int start(int i){return starts[Math.max(0,Math.min(i,starts.length-1))];}
    int end(int i){return ends[Math.max(0,Math.min(i,ends.length-1))];}
    // A gloss belongs to the preceding token. Copy and anchor boundaries still use source().
    int tap(int display){
        int i=source(display);
        return i>0&&display>=end(i)&&display<start(i)&&start(i)-end(i)>1?i-1:i;
    }
    // Offsets already mapped to the original. Never send a broken UTF-16 pair.
    static String selection(String source,int start,int end){
        if(start<0||end<=start||end>source.length())return "";
        if(Character.isLowSurrogate(source.charAt(start))||Character.isHighSurrogate(source.charAt(end-1)))return "";
        return source.substring(start,end);
    }
    int source(int i){return raw[Math.max(0,Math.min(i,raw.length-1))];}
}
