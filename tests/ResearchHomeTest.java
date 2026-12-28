package org.lingua.reader;

import static org.lingua.reader.ResearchHome.Action.*;

public class ResearchHomeTest {
    public static void main(String[] args){
        assert ResearchHome.next(0,0,0,false,0,0,0).action==READ;
        ResearchHome next=ResearchHome.next(464,460,0,false,0,0,0);
        assert next.action==CREATE&&next.title.equals("4 words left to explore");
        assert ResearchHome.next(3,2,0,false,0,0,0).title.startsWith("1 word left");
        assert ResearchHome.next(4,4,0,false,0,0,0).action==PERSONAL;
        assert ResearchHome.next(464,460,2,false,0,0,0).action==WAIT;
        assert ResearchHome.next(464,460,2,true,0,0,0).action==RESULTS;
        assert ResearchHome.next(464,460,2,true,3,2,0).action==CHANGES;
        assert ResearchHome.next(0,0,0,false,1,1,0).action==CHANGES;
        assert ResearchHome.next(2,1,1,false,1,1,1).button.equals("Compare meanings");
        assert ResearchHome.next(464,464,0,true,0,0,0).action==RESULTS;
    }
}
