package org.lingua.reader;

import static org.lingua.reader.ResearchHome.Action.*;

public class ResearchHomeTest {
    public static void main(String[] args){
        assert ResearchHome.next(0,0,0,0,0,0,0).action==READ;
        ResearchHome next=ResearchHome.next(464,460,0,0,0,0,0);
        assert next.action==CREATE&&next.title.equals("4 words left to explore");
        assert ResearchHome.next(3,2,0,0,0,0,0).title.startsWith("1 word left");
        assert ResearchHome.next(4,4,0,0,0,0,0).action==PERSONAL;
        assert ResearchHome.next(464,460,2,0,0,0,0).action==WAIT;
        assert ResearchHome.next(464,460,2,1,0,0,0).action==RESULTS;
        assert ResearchHome.next(464,460,2,1,3,2,0).action==CHANGES;
        assert ResearchHome.next(0,0,0,0,1,1,0).action==CHANGES;
        assert ResearchHome.next(2,1,1,0,1,1,1).button.equals("Compare meanings");
        ResearchHome queue=ResearchHome.next(477,472,5,8,0,0,0);
        assert queue.hint.contains("8 replies for 5 words")&&queue.button.equals("Review all replies");
        assert ResearchHome.replies(1,1).equals("1 reply for 1 word");
        assert ResearchHome.next(464,464,0,1,0,0,0).action==RESULTS;
    }
}
