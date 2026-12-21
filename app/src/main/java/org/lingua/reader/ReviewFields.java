package org.lingua.reader;

import java.net.URI;

/** Reading order for the optional sections of a single research proposal. */
final class ReviewFields {
    private ReviewFields() {}
    static final String[][] SENSE_GROUPS={
        {"Dictionary comparison","usageDistinction","relatedEntries","researchNotes"},
        {"Usage & grammar","usage","grammar","equivalence","literalMeaning"},
        {IdeaComparison.TITLE,"breakdown"},
        {"Word forms and family","family"},
        {"Synonyms and antonyms","distinction","antonyms"}
    };
    static final String[][] EXAMPLES={
        {"example","exampleReading","exampleTranslation","exampleSource"},
        {"example2","reading2","translation2","source2"},
        {"example3","reading3","translation3","source3"}
    };
    // The saved entry and both sides of research review use the same display fields.
    static String exampleText(org.json.JSONObject sense,String[] keys,int column){
        String value=sense.optString(keys[column]);
        return column==1?LearnerReading.display(sense.optString(keys[0]),value):value;
    }
    static final String[][] WORD_GROUPS={
        {"Origin & regional usage","etymology","region","regionalUsage","centralThai"},
        {"Sources","references","originSource"}
    };

    static void toggleAll(java.util.List<ResearchFile.Proposal> changes,java.util.Set<Integer> selected){
        if(selected.size()==changes.size())selected.clear();
        else for(ResearchFile.Proposal change:changes)selected.add(change.index);
    }

    // Only compact standalone web addresses. Keep free-form citations intact.
    static String sourceHost(String value){
        try{
            URI uri=URI.create(value);
            if("https".equalsIgnoreCase(uri.getScheme())&&uri.getUserInfo()==null&&uri.getHost()!=null)
                return uri.getHost();
        }catch(IllegalArgumentException ignored){}
        return "";
    }
}
