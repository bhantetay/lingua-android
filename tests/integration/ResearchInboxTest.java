package org.lingua.reader;

import java.util.*;
import org.json.*;

public class ResearchInboxTest {
    private static void check(boolean result){if(!result)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        JSONObject word=new JSONObject().put("word","ให้").put("source","Thai").put("target","English")
            .put("meaning","give\nlet").put("preferredMeaning","let").put("researchId","one").put("context","private text");
        JSONObject extra=new JSONObject(word.toString()).put("researchId","two").put("meaning","allow");
        List<ReaderMeanings> list=ReaderMeanings.ranked(Arrays.asList(word,extra),"");
        check(list.size()==3&&list.get(0).meaning.equals("let")&&list.get(2).entry==extra);
        check(ReaderMeanings.ranked(Arrays.asList(word,extra),"give money").get(0).meaning.equals("give"));
        ResearchBatch.Issue first=new ResearchBatch.Issue(word,"A",Collections.emptyList());
        ResearchBatch.Issue second=new ResearchBatch.Issue(extra,"B",Collections.emptyList());
        ResearchBatch.Issue third=new ResearchBatch.Issue(new JSONObject().put("word","ไป"),"A",Collections.emptyList());
        List<List<ResearchBatch.Issue>> groups=ResearchInbox.groups(Arrays.asList(first,third,second));
        check(groups.size()==2&&groups.get(0).equals(Arrays.asList(first,second)));
        List<String> keys=ResearchProgress.keys(ResearchBatch.table(Collections.singletonList(word),false));
        check(keys.size()==2);
        JSONObject a=new JSONObject().put("keys",new JSONArray(keys)).put("delivery","first");
        Set<String> none=Collections.emptySet(),all=new HashSet<>(keys);
        check(ResearchInbox.state(a,all,none).equals("Awaiting results"));
        check(ResearchInbox.state(a.put("action","Share opened"),all,none).equals("Prepared"));
        check(ResearchInbox.state(a.put("received",true),all,none).equals("Ready to review"));
        check(ResearchInbox.state(a,Collections.singleton(keys.get(1)),Collections.singleton(keys.get(0))).equals("Partially imported"));
        check(ResearchInbox.state(a,none,all).equals("Imported"));
        check(ResearchInbox.state(new JSONObject(a.toString()).put("closed",true),none,none).equals("Closed"));
        JSONObject queued=new JSONObject(a.toString());
        JSONArray history=new JSONArray().put(queued);
        ResearchInbox.applied(history,Collections.singleton(keys.get(0)));
        check(ResearchProgress.pending(history).equals(Collections.singleton(keys.get(1))));
        check(ResearchInbox.state(queued,all,none).equals("Partially imported"));
        ResearchInbox.applied(history,all);
        check(ResearchProgress.pending(history).isEmpty());
        check(ResearchInbox.state(queued,all,none).equals("Imported"));
        check(ResearchInbox.active(queued,all).isEmpty());
        JSONObject b=new JSONObject().put("delivery","second");
        JSONArray log=new JSONArray().put(b).put(a);
        check(ResearchInbox.active(a,Collections.singleton(keys.get(1))).equals(keys.subList(1,2)));
        String prompt=ResearchInbox.rebuild(new JSONArray().put(extra).put(word),keys,StudyProfile.THAI,ResearchLevel.STANDARD,ResearchStandard.OFFLINE);
        check(prompt.contains("ให้")&&prompt.contains("T"+keys.get(0).substring(1))&&prompt.contains("T"+keys.get(1).substring(1))&&!prompt.contains("private text"));
        check(!ResearchInbox.close(log,"")&&!ResearchInbox.close(log,"missing"));
        check(ResearchInbox.close(log,"first")&&!ResearchInbox.close(log,"first"));
        check(!b.has("closed")&&ResearchInbox.active(a,new HashSet<>(keys)).isEmpty());
        System.out.println("Grouped issues, receipt dismissal, archived batch recovery and multiple meanings passed");
    }
}
