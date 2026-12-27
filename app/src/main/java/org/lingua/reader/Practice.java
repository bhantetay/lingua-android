package org.lingua.reader;

import java.util.*;

final class Practice {
    static int streak(long today,long last,int count){
        if(count<=0||today<last||today-last>1)return 1;
        return today==last?count:count+1;
    }
    static int columns(int width,int size){
        int target=size==0?100:size==1?158:216;
        return Math.max(1,Math.min(6,(width+16)/target));
    }
    static String gap(String line,String word,boolean joined){
        if(word.isEmpty()||line.length()>600||word.length()>90||line.contains("____"))return "";
        int i=line.indexOf(word),end=i+word.length();
        if(i<0||word.equals(line)||line.indexOf(word,end)>=0)return "";
        if(i>0&&!joined&&Character.isLetterOrDigit(line.codePointBefore(i)))return "";
        if(end<line.length()){
            int next=line.codePointAt(end),type=Character.getType(next);
            if(!joined&&Character.isLetterOrDigit(next)||type==Character.NON_SPACING_MARK||
                type==Character.COMBINING_SPACING_MARK||next==0x200d)return "";
        }
        return line.substring(0,i)+"____"+line.substring(end);
    }
    static final class Item {
        final String word,meaning,line,translation,reading,question;
        Item(String w,String m,String l,String t,String r,boolean joined){
            word=w;meaning=m;line=l;translation=t;reading=r;question=gap(l,w,joined);
        }
    }
    static List<Item> distinct(List<Item> pool,int limit){
        List<Item> result=new ArrayList<>();
        Set<String> words=new HashSet<>(),meanings=new HashSet<>();
        for(Item i:pool){
            String w=i.word.trim().toLowerCase(Locale.ROOT),m=i.meaning.trim().toLowerCase(Locale.ROOT);
            if(w.isEmpty()||m.isEmpty()||words.contains(w)||meanings.contains(m))continue;
            words.add(w);meanings.add(m);result.add(i);
            if(result.size()==limit)break;
        }
        return result;
    }

    /** Session data survives a configuration change without holding the Activity or any Views. */
    static final class Round {
        final String pair;
        final boolean gaps,listen;
        final List<Item> pool=new ArrayList<>(),eligible=new ArrayList<>(),questions=new ArrayList<>(),options=new ArrayList<>();
        final Set<Item> missed=new HashSet<>(),matched=new HashSet<>(),rejected=new HashSet<>();
        int position;
        boolean revealed;
        Item chosen;
        Round(String pair,boolean gaps,boolean listen){this.pair=pair;this.gaps=gaps;this.listen=listen;}
        void add(Item item){
            pool.add(item);
            if(!gaps||listen||!item.question.isEmpty()&&!item.translation.trim().isEmpty())eligible.add(item);
        }
        List<Item> choices(Item item){
            List<Item> candidates=new ArrayList<>();
            candidates.add(item);
            for(Item other:pool)if(listen||!item.line.contains(other.word))candidates.add(other);
            return distinct(candidates,4);
        }
        void start(boolean retry){
            List<Item> candidates=new ArrayList<>(retry?missed:eligible);
            // A single missed pair needs a second choice. The previous round already
            // guaranteed distinct words and meanings, even for a filtered dictionary.
            if(!gaps&&retry&&candidates.size()==1){
                List<Item> partners=new ArrayList<>(questions);
                partners.removeAll(missed);
                if(!partners.isEmpty())candidates.add(partners.get(new Random().nextInt(partners.size())));
            }
            Collections.shuffle(candidates);
            if(gaps)candidates.removeIf(item->pool.stream().noneMatch(other->
                !other.word.equalsIgnoreCase(item.word)&&!other.meaning.equalsIgnoreCase(item.meaning)&&
                (listen||!item.line.contains(other.word))));
            questions.clear();questions.addAll(distinct(candidates,gaps?8:5));
            missed.clear();matched.clear();rejected.clear();chosen=null;position=0;revealed=false;
            options.clear();
            if(questions.size()<(gaps?1:2)){questions.clear();return;}
            if(gaps)pickOptions();
            else{
                options.addAll(questions);Collections.shuffle(options);
                if(options.equals(questions))Collections.rotate(options,1);
            }
        }
        void pickOptions(){
            revealed=false;rejected.clear();options.clear();
            Collections.shuffle(pool);options.addAll(choices(questions.get(position)));
            Collections.shuffle(options);
        }
        boolean answer(Item option){
            Item target=questions.get(position);
            if(option==target){revealed=true;return true;}
            rejected.add(option);missed.add(target);return false;
        }
        boolean pair(Item meaning){
            if(chosen==null||matched.contains(meaning))return false;
            if(chosen!=meaning){missed.add(chosen);return false;}
            matched.add(chosen);chosen=null;position++;return true;
        }
    }
}
