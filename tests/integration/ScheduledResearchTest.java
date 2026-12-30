package org.lingua.reader;

import java.util.*;
import org.json.*;
import java.io.IOException;

public class ScheduledResearchTest {
    static final String BOOK="private_demo_sheet_id_123456";
    static final Set<String> NONE=Collections.emptySet();
    static void exercise(StudyProfile p,String word)throws Exception{
        JSONObject e=ResearchDashboardTest.entry(p.from,word).put("target",p.to);
        JSONArray all=new JSONArray().put(e);
        JSONArray ids=DictionarySync.all(all,p),base=DictionarySync.rows(all,ids,p);
        String standard=p.editorial(p.standard()+"\nCUSTOM-RESEARCH-RULE");
        for(ResearchLevel depth:ResearchLevel.values())for(int mode=0;mode<3;mode++){
            ScheduledResearch config=new ScheduledResearch(1,2,depth,false,mode);
            assert ScheduledResearch.parse(config.settings()).settings().equals(config.settings());
            String trial=config.build(p,BOOK,standard,true,"","","","",NONE,"").instructions;
            assert trial.contains("READ ONLY")&&!trial.contains("Append only")&&!trial.contains("Only fill currently");
            ScheduledResearch.Plan plan=config.build(p,BOOK,standard,false,all.toString(),base.toString(),ids.toString(),"[]",NONE,"{}");
            String text=plan.instructions;
            assert text.contains(p.label())&&text.contains("from="+p.from+" and to="+p.to)&&text.contains("/"+BOOK+"/edit");
            assert text.contains("CUSTOM-RESEARCH-RULE")&&text.contains("Research prompt")&&text.contains("Every 2 hours")&&text.contains("at most 2 ");
            assert text.contains("Polishing is off")&&text.contains(depth.label)&&text.contains("W0-1")&&text.contains("Family ID");
            assert text.contains(depth.prefix+ResearchBatch.key(e,ResearchFile.revision(e),0).substring(1));
            assert !text.contains("PRIVATE BOOK")&&!text.contains(e.getString("researchId"))&&!text.contains("No writes unless"):p.id;
            assert text.contains("READ ONLY")== (mode==0);
            assert text.contains("Append only in Research results")== (mode==1);
            assert text.contains("Only fill currently blank")== (mode==2);
            assert text.contains("spoken and literary Sinhala")==p.sinhala();
            assert text.contains("Pāli evidence")==p.pali();
            if(p.from.equals("es"))assert text.contains("verb conjugation")&&!text.contains("Sinhala")&&!text.contains("For Thai");
            if(depth!=ResearchLevel.QUICK){
                assert text.contains("originSource")&&text.contains("regionalUsage")&&text.contains("synonyms")&&text.contains("antonyms");
                if(p.thai())assert text.contains("Isan");
            }
            if(mode!=1){assert plan.tickets.length()==0;continue;}
            assert plan.tickets.length()==1;
            String batch=plan.tickets.keys().next(),tickets=plan.tickets.toString();
            assert text.contains(batch);
            assert config.build(p,BOOK,standard,false,all.toString(),base.toString(),ids.toString(),"[]",NONE,tickets).instructions.equals(text);
            JSONObject w=ResearchJsonTest.word(e).put("from",p.from).put("to",p.to);
            w.getJSONArray("meanings").getJSONObject(0).put("key",plan.tickets.getString(batch));
            JSONArray row=new JSONArray().put(batch).put(word).put(new JSONObject().put("words",new JSONArray().put(w)).toString());
            JSONArray rows=new JSONArray().put(new JSONArray(Arrays.asList(ResearchDelivery.HEADER))).put(row);
            ScheduledResearch.Incoming delivered=ScheduledResearch.collect(p,BOOK,tickets,rows,all,new JSONArray(),NONE);
            assert delivered.events.size()==1&&delivered.errors==0;
            JSONArray edited=new JSONArray(all.toString());
            edited.getJSONObject(0).put("meaning","personal change");
            assert ScheduledResearch.collect(p,BOOK,tickets,rows,edited,new JSONArray(),NONE).errors==1;
            try{
                config.build(p,BOOK,standard,false,edited.toString(),base.toString(),ids.toString(),"[]",NONE,"{}");
                throw new AssertionError("Unsent edit included");
            }catch(IOException expected){}
            if(depth==ResearchLevel.STANDARD&&p.original()){
                ResearchBatch.Result result=ResearchBatch.review(delivered.replies.get(batch),all);
                assert result.changes.size()==1:result.issues.get(0).reason;
            }
            assert ScheduledResearch.collect(p,BOOK,tickets,rows,all,new JSONArray(delivered.events),NONE).events.isEmpty();
            assert ScheduledResearch.collect(p,BOOK,tickets,rows,all,new JSONArray(),Collections.singleton(word)).errors==1;
            assert ScheduledResearch.collect(p,BOOK,tickets,rows.put(row),all,new JSONArray(),NONE).errors==1;
            assert ScheduledResearch.collect(p,BOOK,"{}",rows,all,new JSONArray(),NONE).events.isEmpty();
        }
        ScheduledResearch manual=ScheduledResearch.parse("bad");
        assert manual.mode==0&&!manual.polish;
        for(String id:new String[]{"",BOOK+"?token=secret"})try{
            manual.build(p,id,standard,true,"","","","",NONE,"");throw new AssertionError();
        }catch(IOException expected){}
        e.put("researchStatus","Reviewed");
        base=DictionarySync.rows(all,ids,p);
        try{manual.build(p,BOOK,standard,false,all.toString(),base.toString(),ids.toString(),"[]",NONE,"{}");throw new AssertionError();}
        catch(IOException expected){}
        assert new ScheduledResearch(0,0,ResearchLevel.STANDARD,true,0).build(p,BOOK,standard,false,all.toString(),base.toString(),ids.toString(),"[]",NONE,"{}")
            .instructions.contains("zero active Not researched");
    }
    public static void main(String[] args)throws Exception{
        exercise(StudyProfile.THAI,"อ่าน");
        exercise(new StudyProfile("si","en"),"කියවන්න");
        exercise(new StudyProfile("pi","en"),"dhamma");
        exercise(new StudyProfile("es","fr"),"leer");
        exercise(new StudyProfile("de","en"),"lesen");
        exercise(new StudyProfile("th","fr"),"อ่าน");
    }
}
