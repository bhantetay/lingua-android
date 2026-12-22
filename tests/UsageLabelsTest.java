package org.lingua.reader;
import java.util.*;
public class UsageLabelsTest {
    public static void main(String[] args){
        String raw="[Formal] [Religious] Spoken at a ceremony.";
        Set<UsageLabels> labels=UsageLabels.read(raw);
        assert labels.size()==2;
        assert UsageLabels.format(labels,UsageLabels.strip(raw,null)).equals(raw);
        assert UsageLabels.strip("[old note] formal",null).equals("[old note] formal");
        assert UsageLabels.read("Avoid formal occasions. [Formal]").isEmpty();
        assert UsageLabels.read("[formal] [Formal]").size()==1;
        for(UsageLabels kind:UsageLabels.values()){
            assert UsageLabels.RULES.contains(kind.label);
            assert UsageLabels.read("["+kind.label+"]").contains(kind);
        }
    }
}
