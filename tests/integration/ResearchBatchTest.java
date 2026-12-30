package org.lingua.reader;

import java.util.*;
import java.io.IOException;
import org.json.*;

public class ResearchBatchTest {
    static void reject(String data,JSONArray entries)throws Exception{
        ResearchBatch.Result result=ResearchBatch.review(data,entries);
        assert result.changes.isEmpty()&&result.issues.size()==1;
    }
    static void checkKhong(String[] template)throws Exception{
        JSONObject saved=new JSONObject().put("researchId",UUID.randomUUID().toString()).put("word","ของ")
            .put("source","th").put("target","en").put("meaning","thing\nof").put("classification","Noun")
            .put("senseDetails",new JSONObject().put("of",new JSONObject().put("role","Preposition")));
        JSONArray entries=new JSONArray().put(saved);
        String[] rows=new String[2];
        for(int i=0;i<2;i++){
            String[] v=template.clone();
            v[0]=ResearchBatch.key(saved,ResearchFile.revision(saved),i);
            v[1]="ของ";v[4]=i==0?"of":"belong to";v[5]=i==0?"Preposition":"Verb";
            v[6]="Definition "+i;v[7]="Example usage";v[8]="khǎawng";v[15]="Replace";
            for(int k:new int[]{9,23,27}){
                v[k]="ของ "+i+" "+k;v[k+1]="reading "+k;v[k+2]="Test "+v[4]+" "+k;
            }
            rows[i]=ResearchLevel.STANDARD.project(String.join("\t",v));
        }
        for(String reply:new String[]{rows[0]+"\n"+rows[1],rows[1]+"\n"+rows[0]}){
            ResearchBatch.Result result=ResearchBatch.review(reply,entries);
            assert result.issues.isEmpty()&&result.changes.size()==1:result.issues.get(0).reason;
            JSONObject after=result.changes.get(0).after;
            assert after.getString("meaning").equals("of\nbelong to")&&after.getString("preferredMeaning").equals("of");
            assert ResearchFile.role(after,"of").equals("Preposition")&&ResearchFile.role(after,"belong to").equals("Verb");
            assert ResearchFile.detail(after,"of").getString("definition").equals("Definition 0");
            assert ResearchFile.detail(after,"belong to").getString("example3").equals("ของ 1 27");
            assert !after.getJSONObject("senseDetails").has("thing");
        }
        reject(rows[0],entries);
        reject(rows[0]+"\n"+rows[1].replace("belong to","of"),entries);
        JSONObject swapped=ResearchBatch.review(rows[0]+"\n"+rows[1].replace("belong to","thing"),entries).changes.get(0).after;
        assert swapped.getString("meaning").equals("of\nthing");
        JSONObject single=ResearchBatch.review(rows[0]+"\n"+rows[1].replace("Replace","Remove"),entries).changes.get(0).after;
        assert single.getString("meaning").equals("of")&&ResearchFile.detail(single,"of").getString("definition").equals("Definition 0");
        assert saved.getString("meaning").equals("thing\nof");
        System.out.println("ของ replacement, reverse order, swap, removal and duplicate checks passed");
    }
    public static void main(String[] args)throws Exception{
        JSONObject word=new JSONObject().put("researchId",UUID.randomUUID().toString()).put("word","อ่าน")
            .put("source","th").put("target","en").put("meaning","read\nstudy")
            .put("notes","PRIVATE").put("context","BOOK อ่าน text");
        JSONArray entries=new JSONArray().put(word);
        String table=ResearchBatch.table(Collections.singletonList(word),false);
        assert !table.contains("PRIVATE")&&!table.contains("BOOK");
        String blind=ResearchLevel.withoutTranslations(table);
        for(ResearchLevel level:ResearchLevel.values()){
            String prompt=level.prompt("rules",blind);
            assert !prompt.contains("\tread\t")&&!prompt.contains("\tstudy\t")&&prompt.contains("อ่าน");
        }
        assert NoteSections.split("First sentence. Second sentence; example\nNext").size()==4;
        assert ResearchBatch.table(Collections.singletonList(word),true).contains("BOOK");
        String[] lines=ResearchBatch.lines(table);
        assert lines.length==3;
        assert ResearchBatch.isTable(table);
        assert ResearchBatch.isTable(ResearchBatch.LEGACY_HEADER+"\r\nrow");
        assert !ResearchBatch.isTable(ResearchBatch.HEADER.replace('\t',',')+"\nrow");
        assert !ResearchBatch.isTable(ResearchBatch.HEADER+"\tUnknown\nrow");
        Set<String> senseFields=new HashSet<>(Collections.singleton("definition"));
        for(String[] group:ReviewFields.SENSE_GROUPS)senseFields.addAll(Arrays.asList(group).subList(1,group.length));
        for(String[] example:ReviewFields.EXAMPLES)Collections.addAll(senseFields,example);
        assert senseFields.equals(new HashSet<>(Arrays.asList(ResearchFile.SENSE)));
        Set<String> wordFields=new HashSet<>(Arrays.asList("pronunciation","classification"));
        for(String[] group:ReviewFields.WORD_GROUPS)wordFields.addAll(Arrays.asList(group).subList(1,group.length));
        assert wordFields.equals(new HashSet<>(Arrays.asList(ResearchFile.WORD)));
        assert ReviewFields.sourceHost("https://example.org/a/b").equals("example.org");
        assert ReviewFields.sourceHost("https://example.org@other.org/").isEmpty();
        assert ReviewFields.sourceHost("Source https://example.org/").isEmpty();
        assert ReviewFields.sourceHost("file:///data").isEmpty();
        for(String[] keys:ReviewFields.EXAMPLES){
            String raw="/rɯ̌ː pʰûːt ŋâːj ŋâːj kʰɯː dɔ̀ːk bîa tʰîː kɤ̀ːt tɕàːk dɔ̀ːk bîa/";
            JSONObject sentence=new JSONObject().put(keys[0],"หรือพูดง่ายๆ คือ ดอกเบี้ยที่เกิดจากดอกเบี้ย")
                .put(keys[1],raw).put(keys[2],"Or, to put it simply, interest earned on interest.")
                .put(keys[3],"https://example.org/");
            assert ReviewFields.exampleText(sentence,keys,1).equals("rǔue phûut ngâai ngâai khuue dàawk bîa thîi kòoet jàak dàawk bîa");
            for(int col:new int[]{0,2,3})assert ReviewFields.exampleText(sentence,keys,col).equals(sentence.getString(keys[col]));
            assert sentence.getString(keys[1]).equals(raw);
            sentence.put(keys[0],"English");
            assert ReviewFields.exampleText(sentence,keys,1).equals(raw);
        }
        assert ResearchBatch.review(table,entries).skipped==2;
        String[] cells=lines[1].split("\t");
        assert cells.length==36;
        assert ResearchBatch.HEADER.split("\t").length==ResearchBatch.WIDTH;
        assert ResearchFile.SENSE.length==ResearchFile.LABELS.length;
        assert ResearchFile.WORD.length==ResearchFile.NAMES.length;
        assert ResearchStandard.OFFLINE.length()>10000;
        assert ResearchStandard.OFFLINE.contains("six short Thai frames");
        assert ResearchStandard.contract().contains(ResearchBatch.WIDTH+" fields");
        assert ResearchStandard.instructions(ResearchStandard.OFFLINE,"Focus").contains("Pali");
        try{ResearchStandard.fromRows(new JSONArray());throw new AssertionError("Accepted missing standard");}
        catch(IOException expected){}
        cells[5]="Verb";cells[6]="Interpret written words.";cells[9]="อ่าน";cells[10]="àan";
        cells[13]="การอ่าน (kaan-àan) reading";cells[15]="Ready";
        String old=String.join("\t",Arrays.copyOf(cells,16));
        assert ResearchBatch.review(ResearchBatch.LEGACY_HEADER+"\n"+old,entries).changes.size()==1;
        assert ResearchSheets.decode(new JSONArray().put(new JSONArray(Arrays.asList(ResearchBatch.LEGACY_HEADER.split("\t")))).put(new JSONArray(Arrays.asList(old.split("\t"))))).endsWith(old);
        reject(String.join("\t",cells),entries);
        cells[8]="àan";cells[11]="read";cells[12]="https://example.org/first";
        for(int i=16;i<cells.length;i++)cells[i]="test "+i;
        cells[26]="https://example.org/second";cells[30]="https://example.org/third";cells[31]="https://example.org/origin";
        cells[35]="written material";
        cells[13]="Action noun ~ การอ่าน ~ gaan-àan ~ reading ~ the activity ~ https://example.org/form";
        cells[18]="Synonym ~ ศึกษา ~ sùek-sǎa ~ study ~ deliberate learning ~ https://example.org/syn";
        cells[19]="Opposite ~ เขียน ~ khǐan ~ write ~ producing text ~ https://example.org/opposite";
        String ready=String.join("\t",cells);
        String quick=ResearchLevel.QUICK.project(ready);
        for(ResearchLevel level:ResearchLevel.values()){
            assert level.instructions(ResearchStandard.OFFLINE,"").contains("without brackets");
            assert level.project(ResearchBatch.HEADER).contains("Sense qualifier");
        }
        JSONObject fast=ResearchBatch.review(quick,entries).changes.get(0).after;
        assert ResearchFile.detail(fast,cells[4]).getString("qualifier").equals(cells[35]);
        assert ResearchBatch.review(quick.replace("written material\t",""),entries).changes.size()==1;
        reject(quick+"\textra",entries);
        String[] standard=cells.clone();
        standard[9]="ฉันอ่านหนังสือ";standard[10]="chǎn àan nǎng-sǔue";standard[11]="I read books.";
        standard[23]="อ่านที่บ้าน";standard[24]="àan thîi bâan";standard[25]="Read at home.";
        standard[27]="เขาอ่านทุกวัน";standard[28]="khǎo àan thúk wan";standard[29]="They read every day.";
        standard[33]="Source formulation ~ English wording ~ Sense-specific contrast";
        String compact=ResearchLevel.STANDARD.project(String.join("\t",standard).replace("\t-\tàan","\tordinary usage\tàan"));
        assert ResearchBatch.isTable(ResearchLevel.STANDARD.project(lines[0])+"\n"+compact);
        assert compact.split("\t").length==28;
        assert ResearchLevel.STANDARD.project(lines[0]).endsWith(IdeaComparison.TITLE);
        for(ResearchLevel level:ResearchLevel.values()){
            String rules=level.instructions("Older saved prompt","");
            assert rules.contains(ResearchStandard.IMAGE_EXAMPLE);
            assert rules.contains(ResearchStandard.IMAGERY);
            assert rules.indexOf(ResearchStandard.IMAGERY)==rules.lastIndexOf(ResearchStandard.IMAGERY);
        }
        assert ResearchStandard.OFFLINE.contains(ResearchStandard.IDEAS);
        assert ResearchLevel.STANDARD.instructions("custom","").contains(ResearchStandard.IDEAS);
        assert !ResearchLevel.QUICK.instructions(ResearchStandard.OFFLINE,"").contains(ResearchStandard.IDEAS);
        for(int i:new int[]{9,10,11,12,23,24,25,26,27,28,29,30})reject(compact.replace("\t"+standard[i]+"\t","\t-\t"),entries);
        reject(compact.replace(standard[27],standard[9]+"!"),entries);
        reject(compact.replace(standard[23],"ที่บ้าน"),entries);
        reject(compact.replace(standard[29],"They study every day."),entries);
        reject(compact.replace(standard[26],"https://bad host/"),entries);
        reject(compact.replace(standard[33],"not a comparison"),entries);
        assert ResearchBatch.review(compact.replace(standard[33],"-"),entries).changes.size()==1;
        assert ResearchLevel.STANDARD.instructions(ResearchStandard.OFFLINE,"").contains("Negative or Opposite");
        assert !ResearchLevel.QUICK.instructions(ResearchStandard.OFFLINE,"").contains("Negative or Opposite");
        String negative="Negative ~ ไม่อ่าน ~ mâi àan ~ not read ~ negative ~ https://example.org/neg";
        String both=WordRelations.enrich("antonyms",cells[19],cells[19]+" || "+negative);
        assert WordRelations.parse("antonyms",both).size()==2;
        assert WordRelations.enrich("antonyms",both,negative).equals(both);
        reject(compact.replace(cells[19],both+" || "+negative),entries);
        reject(compact.replace("Synonym ~","Noun ~"),entries);
        String legacy=String.join("\t",Arrays.copyOf(compact.split("\t"),16));
        reject(legacy,entries);
        assert ResearchBatch.review("S"+legacy.substring(1),entries).changes.size()==1;
        String legacyStandard=String.join("\t",Arrays.copyOf(compact.split("\t"),19));
        reject(legacyStandard,entries);
        assert ResearchBatch.review("S"+legacyStandard.substring(1),entries).changes.size()==1;
        reject(compact.replace("https://example.org/form","-"),entries);
        reject(compact.replace("https://example.org/form","file:///bad"),entries);
        reject(compact.replace(cells[12],"-"),entries);
        reject(compact.replace("\tread\t","\tof\t").replace("of\thttps","our home\thttps"),entries);
        reject(compact.replace("Ready","Remove"),entries);
        String deleteSecond=compact.replace(cells[0].substring(1),lines[2].split("\t")[0].substring(1)).replace("Ready","Remove");
        String why="Duplicate of the first meaning.";
        String definition=deleteSecond.split("\t")[6];
        ResearchFile.Proposal removal=ResearchBatch.review(compact+"\n"+deleteSecond.replace(definition,why),entries).changes.get(0);
        assert removal.after.getString("meaning").equals("read")&&!removal.after.toString().contains(why);
        assert removal.removals.size()==1&&why.equals(removal.removals.get("study"));
        reject(compact+"\n"+deleteSecond.replace(definition,"-"),entries);
        assert ResearchBatch.review(compact.replace("Ready","Replace"),entries).changes.size()==1;
        JSONObject base=ResearchBatch.review(compact,entries).changes.get(0).after;
        assert ResearchFile.detail(base,"read").getString("breakdown").equals(standard[33]);
        assert ResearchFile.detail(base,"read").getString("example3").equals(standard[27]);
        JSONObject earlier=ResearchBatch.review("S"+legacyStandard.substring(1),entries).changes.get(0).after;
        String freshKey="T"+ResearchBatch.key(earlier,ResearchFile.revision(earlier),0).substring(1);
        String reordered=compact.replace(compact.substring(0,21),freshKey).replace(standard[9],"TEMP").replace(standard[23],standard[9]).replace("TEMP",standard[23]);
        JSONObject refreshed=ResearchBatch.review(reordered,new JSONArray().put(earlier)).changes.get(0).after;
        assert ResearchFile.detail(refreshed,"read").getString("example").equals(standard[23]);
        assert ResearchFile.detail(refreshed,"read").getString("example2").equals(standard[9]);
        checkKhong(standard);
        JSONObject applied=new JSONObject(base.toString()).put("researchStatus","Research received");
        ResearchBatch.Result replay=ResearchBatch.review(compact,new JSONArray().put(applied),entries);
        assert replay.imported.size()==1&&replay.issues.isEmpty()&&replay.changes.isEmpty();
        String[] expanded=cells.clone();
        expanded[0]=ResearchBatch.key(base,ResearchFile.revision(base),0);
        expanded[25]="read";expanded[29]="read";expanded[4]="read";expanded[5]="Noun";expanded[6]="replacement";expanded[8]="new";
        expanded[9]="replacement";expanded[35]="replacement";
        String deep=ResearchLevel.DEEP.project(String.join("\t",expanded));
        JSONObject filled=ResearchBatch.review(deep,new JSONArray().put(base)).changes.get(0).after;
        assert filled.getString("meaning").equals(base.getString("meaning"));
        assert filled.getString("pronunciation").equals(cells[8]);
        assert ResearchFile.evidence(filled,cells[4],"etymology").equals(cells[16]);
        assert ResearchFile.evidence(filled,"study","etymology").isEmpty();
        JSONObject original=ResearchFile.detail(base,cells[4]),updated=ResearchFile.detail(filled,cells[4]);
        for(String k:JSONObject.getNames(original))assert original.get(k).equals(updated.get(k)):k;
        assert updated.getString("family").equals(cells[13]);
        assert ResearchFile.role(filled,cells[4]).equals(cells[5]);
        reject(ready.replace(cells[26],"-"),entries);
        reject(ready.replace(cells[31],"-"),entries);
        ResearchBatch.Result result=ResearchBatch.review("```tsv\n"+lines[0]+"\n"+lines[2]+"\n"+ready+"\n```",entries);
        assert result.pending.size()==1&&result.pending.get(0).meaning.equals("study");
        assert result.skipped==1&&result.changes.size()==1;
        JSONObject next=new JSONObject(word.toString()).put("word","เขียน").put("meaning","write")
            .put("researchId",UUID.randomUUID().toString());
        JSONArray mixed=new JSONArray().put(word).put(next);
        String nextKey=ResearchBatch.table(Collections.singletonList(next),false).split("\n")[1].split("\t")[0];
        String valid=ready.replace(cells[0],nextKey).replace("อ่าน","เขียน").replace("\tread\t","\twrite\t");
        String second=ready.replace(cells[0],lines[2].split("\t")[0]);
        String reply="Worked for 11m 15s\n\n```tsv\n"+lines[0]+"\n"+ready+"\n"+valid+"\n"+second+"\n```\n\nSources and commentary";
        for(String wrapped:new String[]{reply,reply.replace("\n","\r\n"),reply.replace('\t','\u2003'),
                reply.replace("```tsv","").replace("```",""),reply.replace(ready+"\n",ready+"\n"+ready+"\n")}){
            ResearchBatch.Result partial=ResearchBatch.review(wrapped,mixed);
            assert partial.changes.size()==1&&partial.changes.get(0).index==1;
            assert partial.issues.size()==1&&partial.issues.get(0).word.equals("อ่าน");
            assert partial.issues.get(0).saved.equals("read · study");
            assert partial.issues.get(0).proposed.contains("read · read");
            Set<Integer> accepted=new HashSet<>();
            ReviewFields.toggleAll(partial.changes,accepted);
            assert accepted.equals(Collections.singleton(1));
            assert word.getString("meaning").equals("read\nstudy")&&!next.has("classification");
        }
        ResearchBatch.Issue conflict=ResearchBatch.review(reply,mixed).issues.get(0);
        assert conflict.index==0&&conflict.corrections.size()==2;
        conflict.corrections.get(2).put("translation","study");
        ResearchBatch.Result retry=new ResearchBatch.Result();
        retry.compare(0,word,conflict.corrections);
        assert retry.changes.size()==1&&retry.issues.isEmpty();
        String corrected=second.replace("\tread\t","\tstudy\t");
        assert ResearchBatch.review(reply.replace(second,corrected),mixed).changes.size()==2;
        assert ResearchBatch.review(reply.replace(second,corrected.replace("\tàan\t","\tother\t")),mixed).issues.size()==1;
        assert ResearchBatch.review(reply.replace(second,second+"\textra"),mixed).changes.size()==1;
        assert ResearchBatch.review(reply.replace(second,second.replace(cells[26],"-")),mixed).issues.size()==1;
        assert ResearchBatch.review(ready+"\n"+second,entries).issues.size()==1;
        try{ResearchBatch.review("No table here",entries);throw new AssertionError();}catch(IOException expected){}
        try{ResearchBatch.resultLines(String.join("\n",Collections.nCopies(5001,nextKey+"\tword")));throw new AssertionError();}catch(IOException expected){}
        JSONObject proposed=result.changes.get(0).after;
        assert ResearchStandard.withQualifiers("Custom").contains("actively seeking uses outside the proposed boundary");
        assert ResearchStandard.withQualifiers(ResearchStandard.OFFLINE).equals(ResearchStandard.OFFLINE);
        String custom="Lingua is my personal research tag.\n";
        String beforeRename=ResearchStandard.OFFLINE.replace("SerenReader","Lingua");
        assert ResearchStandard.withQualifiers(custom+beforeRename).equals(custom+ResearchStandard.OFFLINE);
        String oldRules=ResearchJson.RULES.replace("SerenReader","Lingua");
        String restored=ResearchStandard.withQualifiers(beforeRename+"\n"+oldRules);
        for(ResearchLevel level:ResearchLevel.values())
            assert level.instructions(restored,"").equals(level.instructions(ResearchStandard.OFFLINE,""));
        assert ResearchFile.detail(proposed,"read").getString("qualifier").equals("written material");
        assert !ResearchFile.detail(proposed,"study").has("qualifier");
        String previous=String.join("\t",Arrays.copyOf(cells,35));
        assert ResearchBatch.isTable(ResearchBatch.PREVIOUS_HEADER+"\n"+previous);
        assert ResearchBatch.review(previous,entries).changes.size()==1;
        assert ResearchSheets.decode(new JSONArray().put(new JSONArray(Arrays.asList(ResearchBatch.PREVIOUS_HEADER.split("\t")))).put(new JSONArray(Arrays.asList(previous.split("\t"))))).endsWith(previous);
        String again=ResearchBatch.table(Collections.singletonList(proposed),false);
        assert again.split("\n")[1].endsWith("\twritten material");
        String revised=ready.replace(cells[0],ResearchProgress.keys(again).get(0));
        JSONArray prior=new JSONArray().put(proposed);
        assert ResearchBatch.review(revised.replace("written material","-"),prior).changes.isEmpty();
        JSONObject removed=ResearchBatch.review(revised.replace("written material","REMOVE"),prior).changes.get(0).after;
        assert !ResearchFile.detail(removed,"read").has("qualifier");
        assert ResearchFile.detail(proposed,"read").has("qualifier");
        assert ResearchProgress.done(proposed,"read");
        assert !ResearchProgress.done(proposed,"study");
        List<JSONObject> part=Collections.singletonList(proposed);
        String fresh=ResearchBatch.table(part,false,ResearchProgress.NEW,Collections.emptySet());
        assert fresh.split("\n").length==2&&fresh.contains("\tstudy\t");
        String complete=ResearchBatch.table(part,false,ResearchProgress.DONE,Collections.emptySet());
        assert complete.split("\n").length==2&&complete.contains("\tread\t");
        assert ResearchProgress.keys(fresh).size()==1;
        JSONObject event=new JSONObject().put("keys",new JSONArray(ResearchProgress.keys(fresh)));
        JSONArray history=new JSONArray().put(event);
        assert ResearchBatch.table(part,false,0,ResearchProgress.pending(history)).equals(ResearchBatch.HEADER);
        history.put(new JSONObject(event.toString())).put(new JSONObject().put("action","Imported"));
        ResearchProgress.closeAll(history);
        assert ResearchProgress.pending(history).isEmpty();
        assert history.length()==3&&event.has("keys")&&!history.getJSONObject(2).has("closed");
        JSONArray nextBatch=new JSONArray(history.toString()).put(new JSONObject().put("keys",event.getJSONArray("keys")));
        assert ResearchProgress.pending(nextBatch).size()==1;
        assert ResearchBatch.table(part,false,0,ResearchProgress.pending(history)).equals(fresh);
        String noun=second.replace("\tread\tVerb\t","\tstudy\tNoun\t");
        JSONObject roles=ResearchBatch.review(ready+"\n"+noun,entries).changes.get(0).after;
        assert ResearchFile.role(roles,"study").equals("Noun");
        assert ResearchFile.role(roles,"read").equals("Verb");
        assert ResearchBatch.table(Collections.singletonList(roles),false).contains("\tstudy\tNoun\t");
        assert ResearchFile.parse(ResearchFile.write(Collections.singletonList(roles),false),new JSONArray().put(roles)).isEmpty();
        ResearchProgress.mark(roles,"Research received");
        roles.put("researchStatus","Research received");
        JSONObject edited=new JSONObject(roles.toString());
        ResearchFile.detail(edited,"study").put("definition","Changed manually");
        ResearchProgress.edited(roles,edited);
        assert ResearchProgress.done(edited,"read");
        assert !ResearchProgress.done(edited,"study");
        List<ResearchFile.Proposal> review=Arrays.asList(result.changes.get(0),
            new ResearchFile.Proposal(14,word,proposed),new ResearchFile.Proposal(42,word,proposed));
        Set<Integer> selected=new HashSet<>(Collections.singleton(14));
        ReviewFields.toggleAll(review,selected);
        assert selected.equals(new HashSet<>(Arrays.asList(0,14,42)));
        ReviewFields.toggleAll(review,selected);
        assert selected.isEmpty();
        ReviewFields.toggleAll(review,selected);
        assert selected.size()==3;
        assert proposed.getString("notes").equals("PRIVATE")&&!word.has("classification");
        assert ResearchFile.detail(proposed,"read").getString("family").equals(cells[13]);
        assert ResearchFile.detail(proposed,"read").getString("exampleReading").equals("àan");
        JSONObject details=ResearchFile.detail(proposed,"read");
        assert details.getString("exampleSource").equals(cells[12]);
        for(int j=0;j<ResearchBatch.EXTRA.length;j++){
            String key=ResearchBatch.EXTRA[j];
            assert cells[16+j].equals(details.optString(key,proposed.optString(key))):key;
        }
        assert !ResearchFile.revision(word).equals(ResearchFile.revision(proposed));
        for(boolean csv:new boolean[]{true,false}){
            String file=ResearchFile.write(Collections.singletonList(proposed),csv);
            assert ResearchFile.parse(file,new JSONArray().put(proposed)).isEmpty();
        }
        assert proposed.getString("meaning").equals("read\nstudy");
        reject(ready+"\n"+ready,entries);
        reject(ready.replace("อ่าน","other"),entries);
        reject(ready+"\textra",entries);
        assert ResearchSheets.decode(new JSONArray().put(new JSONArray(Arrays.asList(lines[0].split("\t")))).put(new JSONArray(Arrays.asList(cells)))).equals(lines[0]+"\n"+ready);
        assert ResearchSheets.id("https://example.org/spreadsheets/d/aaaaaaaaaaaaaaaaaaaa").isEmpty();
        assert ResearchSheets.id("https://docs.google.com/spreadsheets/d/aaaaaaaaaaaaaaaaaaaa/edit#gid=11").equals("aaaaaaaaaaaaaaaaaaaa");
        word.put("context","changed");
        assert ResearchBatch.review(ready,entries).changes.isEmpty();
        word.put("word","=test");
        assert ResearchBatch.table(Collections.singletonList(word),false).contains("'=test");
        System.out.println("Batch and Sheets checks passed");
    }
}
