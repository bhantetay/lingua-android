package org.lingua.reader;

/** One next action, computed from word groups, open deliveries and the separate Sheets queue. */
final class ResearchHome {
    enum Action { READ, CREATE, WAIT, RESULTS, CHANGES, PERSONAL }
    final Action action;
    final String tag,title,hint,button,icon;
    private ResearchHome(Action action,String tag,String title,String hint,String button,String icon){
        this.action=action;this.tag=tag;this.title=title;this.hint=hint;this.button=button;this.icon=icon;
    }
    private static String words(int n){return n+(n==1?" word":" words");}
    static String replies(int count,int wordCount){
        return count+(count==1?" reply":" replies")+(wordCount==0?"":" for "+words(wordCount));
    }
    static ResearchHome next(int total,int complete,int batchWords,int ready,int changes,int changedWords,int conflicts){
        if(changes>0&&conflicts>0){
            String text=changes==1?"One word changed on both your phone and Google Sheets.":
                "Check "+changes+" changes. "+conflicts+(conflicts==1?" has":" have")+" edits on both sides.";
            return new ResearchHome(Action.CHANGES,"Sync conflict",changes==1?"Choose a meaning":"Compare your edits",
                text,changes==1?"Compare meanings":"Review changes","arrow-up-down");
        }
        if(changes>0){
            String count=changes+(changes==1?" change":" changes");
            return new ResearchHome(Action.CHANGES,"Ready for review","Changes from Sheets",
                "Check "+count+(changedWords>0?" across "+words(changedWords):"")+" before saving.","Review changes","list-checks");
        }
        if(ready>0)return new ResearchHome(Action.RESULTS,"Ready for review","Your research is ready",
            "Check "+replies(ready,batchWords)+" from Sheets before saving.",ready==1?"Review reply":"Review all replies","list-checks");
        if(batchWords>0)return new ResearchHome(Action.WAIT,"In progress","Continue when ready",
            words(batchWords)+" in this batch. You can leave this page while you wait.","View batch","clock");
        if(total==0)return new ResearchHome(Action.READ,"Next up","Save your first word",
            "Save a word while reading to start your research.","Open Read","book");
        if(complete>=total)return new ResearchHome(Action.PERSONAL,"Complete","You’re up to date",
            "New words you save while reading will appear here.","View dictionary","book");
        int count=total-complete;
        return new ResearchHome(Action.CREATE,"Next up",words(count)+" left to explore",
            count<=5?"One short batch will bring you up to date.":"Choose words and prepare a prompt for ChatGPT.","Create batch","plus");
    }
}
