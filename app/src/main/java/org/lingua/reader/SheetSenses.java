package org.lingua.reader;

import java.util.*;
import org.json.*;

/** Separate additional meanings for linked words from edits to known rows. */
final class SheetSenses {
    private static final int LAST=DictionarySync.HEADER.length-1;
    final JSONArray existing=new JSONArray(),added=new JSONArray();
    private final Map<String,Integer> positions=new HashMap<>();
    SheetSenses(JSONArray base,JSONArray remote)throws Exception{
        if(remote==null||remote.length()==0)throw new DictionarySync.Conflict("The Dictionary tab is empty.");
        Set<String> known=new HashSet<>();
        for(int i=1;i<base.length();i++)known.add(base.getJSONArray(i).getString(LAST));
        existing.put(remote.getJSONArray(0));
        for(int i=1;i<remote.length();i++){
            JSONArray r=remote.getJSONArray(i);
            String key=r.optString(LAST);
            if(!key.matches("W[0-9]{1,3}-[1-9][0-9]{0,3}")||positions.put(key,i+1)!=null)
                throw new DictionarySync.Conflict("Check the Sense ID in row "+(i+1)+".");
            if(known.remove(key))existing.put(r);else added.put(r);
        }
        if(!known.isEmpty())throw new DictionarySync.Conflict("Missing Sense ID "+known.iterator().next()+". Restore that row in Sheets.");
    }
    // Work exclusively on the candidate copy. Align by stable slots even after sorting.
    void append(JSONArray copy,JSONArray ids,JSONArray observed,JSONArray changes)throws Exception{
        if(added.length()==0)return;
        Map<String,JSONObject> entries=new HashMap<>();
        for(int i=0;i<copy.length();i++){
            JSONObject e=copy.getJSONObject(i);
            entries.put(e.optString("researchId"),e);
        }
        Map<String,JSONArray> parents=new HashMap<>();
        for(int i=1;i<observed.length();i++){
            JSONArray r=observed.getJSONArray(i);
            parents.put(r.getString(LAST),r);
        }
        List<JSONArray> rows=new ArrayList<>();
        for(int i=0;i<added.length();i++)rows.add(added.getJSONArray(i));
        rows.sort(Comparator.comparingInt((JSONArray r)->Integer.parseInt(r.optString(LAST).split("-")[1]))
            .thenComparingInt(r->Integer.parseInt(r.optString(LAST).substring(1).split("-")[0])));
        StudyProfile pair=new StudyProfile(observed.getJSONArray(0).getString(0),observed.getJSONArray(0).getString(2));
        Set<String> words=new HashSet<>();
        for(JSONObject item:entries.values())if(pair.includes(item))words.add(PersonalLexicon.spelling(item.optString("word")));
        JSONArray checks=new JSONArray().put("");
        for(JSONArray row:rows)checks.put(row);
        DictionarySync.checkNewReadings(checks,1);
        for(JSONArray r:rows){
            String key=r.getString(LAST),prefix=key.split("-")[0];
            int index=Integer.parseInt(prefix.substring(1)),slot=Integer.parseInt(key.split("-")[1]);
            String where="Row "+positions.get(key)+" · ";
            JSONArray parent=parents.get(prefix+"-1");
            JSONObject e=entries.get(ids.optString(index));
            if(index>=DictionarySync.WORD_SLOTS)throw new DictionarySync.Conflict(where+"word ID exceeds the available slots.");
            if(!prefix.equals("W"+index))throw new DictionarySync.Conflict(where+"check the Sense ID "+key+".");
            if(slot==1&&(index>=ids.length()||ids.optString(index).equals("reserved:"+index))&&parent==null){
                String word=r.optString(0);
                if(!r.optString(LAST-1).matches("F[0-9]{1,3}")||
                        word.isEmpty()||word.length()>180||!word.equals(PersonalLexicon.spelling(word))||
                        (pair.thai()&&!ThaiReading.thai(word))||!words.add(word))
                    throw new DictionarySync.Conflict(where+"check the new headword or duplicate.");
                String id=UUID.randomUUID().toString();
                e=new JSONObject().put("source",pair.source).put("target",pair.target).put("researchId",id)
                    .put("word",word).put("meaning","").put("context","");
                for(int c=1;c<DictionarySync.FIELDS.length;c++)if((DictionarySync.shared(c)||DictionarySync.evidence(c))&&!r.optString(c).isEmpty())
                    e.put(DictionarySync.FIELDS[c],r.optString(c));
                // External batches can skip numbers. Reserve the unused slots only
                // on the candidate copy so future phone additions never reuse them.
                while(ids.length()<index)ids.put("retired:"+ids.length());
                ids.put(index,id);copy.put(e);entries.put(id,e);parents.put(key,r);parent=r;
            }
            if(parent==null||e==null)
                throw new DictionarySync.Conflict(where+"missing or retired word. Check "+prefix+"-1.");
            if(!r.optString(0).equals(e.optString("word")))
                throw new DictionarySync.Conflict(where+"headword differs from "+prefix+"-1.");
            if(!r.optString(LAST-1).equals(parent.optString(LAST-1)))
                throw new DictionarySync.Conflict(where+"family differs from "+prefix+"-1.");
            List<String> meanings=PersonalLexicon.meanings(e.getString("meaning"));
            if(slot!=meanings.size()+1)throw new DictionarySync.Conflict(where+"expected the next meaning of "+prefix+".");
            String meaning=r.optString(2),status=r.optString(16);
            if(!PersonalLexicon.validMeaning(meaning)||!meaning.equals(PersonalLexicon.spelling(meaning))||
                    !status.matches("Researched|Not researched"))
                throw new DictionarySync.Conflict(where+"check the translation and research status.");
            JSONObject detail=new JSONObject();
            for(int c=0;c<DictionarySync.FIELDS.length;c++){
                String value=r.optString(c),field=DictionarySync.FIELDS[c];
                if(!(r.get(c) instanceof String)||value.trim().startsWith("=")||value.length()>DictionarySync.limit(c)||
                        (!value.isEmpty()&&field.toLowerCase(Locale.ROOT).contains("source")&&!value.startsWith("https://")))
                    throw new DictionarySync.Conflict(where+"check "+DictionarySync.HEADER[c]+".");
                if(c==3&&pair.pali())DictionarySync.checkPali(value,where+DictionarySync.HEADER[c]);
                if(c==1&&slot>1){
                    // A different sense may have its own pronunciation. Keep the
                    // original headword reading and any manual override intact.
                    if(!value.isEmpty()&&!value.equals(parent.optString(c)))detail.put("senseReading",value);
                }else if(DictionarySync.evidence(c)){
                    if(!value.equals(e.optString(field)))detail.put(field,value);
                }else if(DictionarySync.shared(c)){
                    if(!value.isEmpty()&&!value.equals(parent.optString(c)))
                        throw new DictionarySync.Conflict(where+"check "+DictionarySync.HEADER[c]+" against the first meaning.");
                }else if(c!=2&&c!=16&&!value.isEmpty())detail.put(field,value);
            }
            if(meanings.contains(meaning)){
                String qualifier=EntryText.qualifier(r.optString(18));
                if(qualifier.isEmpty())throw new DictionarySync.Conflict(where+"add a qualifier to distinguish this meaning.");
                detail.put("sheetGloss",meaning).put("sheetQualifier",qualifier);
                detail.remove("qualifier");
                meaning+=" ["+qualifier+"]";
            }
            if(!PersonalLexicon.validMeaning(meaning)||meanings.contains(meaning)||ResearchFile.detail(e,meaning).length()>0)
                throw new DictionarySync.Conflict(where+"duplicate meaning. Check the qualifier.");
            JSONObject before=new JSONObject(e.toString());
            if(!e.has("senseDetails"))e.put("senseDetails",new JSONObject());
            e.getJSONObject("senseDetails").put(meaning,detail);
            JSONArray done=new JSONArray();
            for(String m:meanings)if(ResearchProgress.done(e,m))done.put(m);
            if(status.equals("Researched"))done.put(meaning);
            meanings.add(meaning);
            e.put("meaning",String.join("\n",meanings)).put("researchedSenses",done)
                .put("researchStatus",done.length()>0?"Research received":"Needs research");
            JSONObject prior=new JSONObject();
            for(String f:new String[]{"researchStatus","researchedSenses"})if(before.has(f))prior.put(f,before.get(f));
            changes.put(new JSONArray().put(key).put(prior).put(meaning).put(-1));
            observed.put(r);
        }
    }
    static void undo(JSONObject entry,JSONArray edit)throws Exception{
        List<String> meanings=PersonalLexicon.meanings(entry.getString("meaning"));
        String m=edit.getString(2);
        if(!meanings.remove(m)||meanings.isEmpty())throw new DictionarySync.Conflict();
        entry.put("meaning",String.join("\n",meanings));
        entry.getJSONObject("senseDetails").remove(m);
        for(String f:new String[]{"researchStatus","researchedSenses"})entry.put(f,edit.getJSONObject(1).opt(f));
    }
}
